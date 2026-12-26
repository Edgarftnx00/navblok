package com.egxgio.sinanuncios;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Actualiza las listas de bloqueo desde internet: OISD small + StevenBlack,
 * fusionadas con la lista suplementaria propia embebida. Si la descarga
 * falla, se conserva la lista anterior (embebida o última buena).
 */
public final class ListUpdater {
    private static final String URL_OISD = "https://small.oisd.nl/domainswild";
    // Bloqueo completo (v3.4): listas públicas grandes, descarga directa
    // del proyecto de cada una en el teléfono del usuario.
    private static final String URL_OISD_BIG = "https://big.oisd.nl/domainswild";
    private static final String URL_HAGEZI =
            "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/wildcard/ultimate.txt";
    private static final String URL_ADGUARD =
            "https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt";
    private static final String URL_STEVENBLACK =
            "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts";
    // Casinos y apuestas (v3.6): HaGeZi Ultimate NO incluye la lista
    // Gambling (es aparte); sin esto bet365/1xbet/codere.mx pasaban.
    // Medium = dominios de casino/apuestas conocidos (Top 1M/10M),
    // no la completa de 734k que pesaría demasiado en el teléfono.
    private static final String URL_GAMBLING =
            "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/wildcard/gambling.medium.txt";
    // Anti-phishing (Phishing Army) y anti-minería (NoCoin), gratis.
    private static final String URL_PHISHING =
            "https://phishing.army/download/phishing_army_blocklist.txt";
    private static final String URL_NOCOIN =
            "https://raw.githubusercontent.com/hoshsadiq/adblock-nocoin-list/master/hosts.txt";
    public static final long WEEK_MS = 7L * 24 * 60 * 60 * 1000;
    private static final AtomicBoolean BUSY = new AtomicBoolean(false);
    // v4.1: si el bloqueo completo se enciende mientras corre una
    // actualización ligera, esa corrida no basta: al terminar se
    // reintenta en completo dentro del mismo hilo (antes el segundo
    // updateAsync recibía "ya se está actualizando" y quedaba en
    // ligera diciendo que el completo estaba encendido).
    private static volatile boolean runningFull = false;
    private static final List<Callback> PENDING_CALLBACKS = new ArrayList<>();

    public interface Callback {
        void done(boolean ok, String message);
    }

    private ListUpdater() {}

    public static boolean isBusy() {
        return BUSY.get();
    }

    /** ¿Toca actualización automática semanal? Por modo: que la
     *  ligera se haya actualizado ayer no deja la grande vieja una
     *  semana más si el completo está encendido. Con espera de 24 h
     *  entre intentos automáticos para no descargar en cada
     *  encendido si falla. */
    public static boolean dueWeekly(Context ctx) {
        long now = System.currentTimeMillis();
        long last = Prefs.lastListUpdate(ctx, Prefs.fullBlockOn(ctx));
        if (last != 0 && now - last < WEEK_MS) return false;
        return now - Prefs.lastListAttempt(ctx) >= 24L * 60 * 60 * 1000;
    }

    /** Actualiza en segundo plano; el callback llega en el hilo de trabajo.
     *  Si ya hay una corriendo, el callback se encola y recibe el
     *  resultado final; si en el camino se encendió el bloqueo
     *  completo y la corrida era ligera, se repite en completo. */
    public static void updateAsync(final Context ctx, final Callback cb) {
        final Context app = ctx.getApplicationContext();
        synchronized (PENDING_CALLBACKS) {
            if (BUSY.get()) {
                if (cb != null) PENDING_CALLBACKS.add(cb);
                return;
            }
            BUSY.set(true);
        }
        Thread t = new Thread(() -> {
            String msg = "";
            boolean ok = false;
            try {
                // Máximo 2 vueltas: la pedida y, si el completo se
                // encendió durante una ligera, la completa. Sin
                // bucle infinito si el usuario alterna el interruptor.
                for (int vuelta = 0; vuelta < 2; vuelta++) {
                    runningFull = Prefs.fullBlockOn(app);
                    Prefs.setListAttempt(app, System.currentTimeMillis());
                    try {
                        int count = updateNow(app);
                        ok = true;
                        msg = "Listo: " + count + " sitios de anuncios en la lista.";
                    } catch (Exception e) {
                        ok = false;
                        msg = "No se pudo actualizar. Revisa tu internet; la lista anterior sigue funcionando.";
                    }
                    if (runningFull || !Prefs.fullBlockOn(app)) break;
                    // Se encendió el completo mientras corría la
                    // ligera: aplicar completo ahora, no quedarse en
                    // ligera diciendo que está encendido.
                }
            } catch (Throwable ignored) {
                // updateNow ya convierte sus fallos en mensaje; esto
                // solo evita dejar BUSY pegado ante un error raro.
                ok = false;
                msg = "No se pudo actualizar. Revisa tu internet; la lista anterior sigue funcionando.";
            }
            List<Callback> callbacks = new ArrayList<>();
            if (cb != null) callbacks.add(cb);
            synchronized (PENDING_CALLBACKS) {
                BUSY.set(false);
                callbacks.addAll(PENDING_CALLBACKS);
                PENDING_CALLBACKS.clear();
            }
            for (Callback c : callbacks) {
                try { c.done(ok, msg); } catch (Exception ignored) {}
            }
        }, "egx-list-update");
        t.setDaemon(true);
        t.start();
    }

    /** Descarga, fusiona y guarda. Devuelve total de dominios.
     *  La puerta de aceptación mide el tamaño SIN casino y contra
     *  el máximo histórico del modo; cada modo escribe su archivo. */
    static int updateNow(Context ctx) throws Exception {
        Set<String> domains = new HashSet<>();
        int sourcesOk = 0;
        int mainOk = 0;
        int mainTotal = 0;
        boolean full = Prefs.fullBlockOn(ctx);
        runningFull = full;
        // Una fuente con 0 dominios no cuenta OK (portal cautivo o
        // error con HTTP 200 no infla el conteo de fuentes buenas).
        if (full) {
            // Fuentes principales del modo completo: si la red está
            // mala y solo responde una, no se acepta el resultado
            // porque encogería la lista buena de ~645 mil.
            mainTotal = 3;
            try { Set<String> d = downloadWildcard(URL_OISD_BIG);
                if (NetPolicy.sourceCountsAsOk(d.size())) { domains.addAll(d); sourcesOk++; mainOk++; } } catch (Exception ignored) {}
            try { Set<String> d = downloadWildcard(URL_HAGEZI);
                if (NetPolicy.sourceCountsAsOk(d.size())) { domains.addAll(d); sourcesOk++; mainOk++; } } catch (Exception ignored) {}
            try { Set<String> d = downloadAdguard();
                if (NetPolicy.sourceCountsAsOk(d.size())) { domains.addAll(d); sourcesOk++; mainOk++; } } catch (Exception ignored) {}
        } else {
            mainTotal = 1;
            try { Set<String> d = downloadWildcard(URL_OISD);
                if (NetPolicy.sourceCountsAsOk(d.size())) { domains.addAll(d); sourcesOk++; mainOk++; } } catch (Exception ignored) {}
        }
        try { Set<String> d = downloadStevenBlack();
            if (NetPolicy.sourceCountsAsOk(d.size())) { domains.addAll(d); sourcesOk++; } } catch (Exception ignored) {}
        if (sourcesOk == 0) throw new Exception("sin fuentes disponibles");
        // Casinos/apuestas siempre (también en modo normal), pero no
        // cuenta como fuente de anuncios ni entra en la medición de
        // aceptación: si solo esta responde, no debe reemplazar la
        // lista buena anterior ni tapar una descarga de anuncios
        // chica. Se guarda aparte para bloquear también la página
        // principal en el navegador.
        Set<String> gambling = new HashSet<>();
        try { gambling = downloadWildcard(URL_GAMBLING); } catch (Exception ignored) {}
        domains.addAll(BlockList.readAsset(ctx, "extra-blocklist.txt"));
        domains.addAll(BlockList.readAsset(ctx, "navblok-blocklist.txt"));
        // Ninguna lista externa puede tumbar bancos/redes/gobierno:
        // fuera entradas que sean raíz protegida o padre de una.
        domains.removeIf(LearnPolicy::breaksProtectedRoot);
        Set<String> corePruned = prune(domains);
        // Puerta v4.1: tamaño sin casino, contra anterior del mismo
        // modo Y máximo histórico (anti-encogimiento acumulativo),
        // con la unión embebida como única excepción.
        int previous = Prefs.listDomainCount(ctx, full);
        int maxHistorical = Prefs.listMaxDomainCount(ctx, full);
        Set<String> union = BlockList.embeddedDomains(ctx);
        union.addAll(corePruned);
        if (!NetPolicy.shouldAcceptUpdatedList(full, corePruned.size(),
                previous, mainOk, mainTotal, maxHistorical, union.size())) {
            throw new Exception("descarga parcial (" + corePruned.size()
                    + "), se conserva la lista anterior");
        }
        // Ya aceptada, el casino sí entra al archivo del modo.
        Set<String> withCasino = new HashSet<>(corePruned);
        Set<String> gamblingClean = new HashSet<>(gambling);
        gamblingClean.removeIf(LearnPolicy::breaksProtectedRoot);
        withCasino.addAll(gamblingClean);
        Set<String> pruned = prune(withCasino);
        List<String> sorted = new ArrayList<>(pruned);
        Collections.sort(sorted);
        // Cada modo su archivo: la ligera jamás pisa la grande.
        writeSorted(ctx, full ? BlockList.UPDATED_FILE
                : BlockList.LIGHT_UPDATED_FILE, sorted);
        // Se registra el tamaño SIN casino, igual que se midió.
        Prefs.setListInfo(ctx, System.currentTimeMillis(), corePruned.size(), full);
        // Casinos aparte, solo si la descarga vino completa y no es
        // mucho menor que la buena; si no, se conserva la anterior
        // (o la semilla embebida).
        if (gambling.size() >= 1000) {
            try {
                Set<String> casinos = prune(gamblingClean);
                BlockList.get().loadCasino(ctx);
                if (NetPolicy.shouldReplaceAuxList(casinos.size(),
                        BlockList.get().casinoSize(),
                        Prefs.casinoListMax(ctx))) {
                    List<String> casinoSorted = new ArrayList<>(casinos);
                    Collections.sort(casinoSorted);
                    writeSorted(ctx, BlockList.CASINO_FILE, casinoSorted);
                    Prefs.recordCasinoListSize(ctx, casinos.size());
                }
            } catch (Exception ignored) {}
        }
        // Seguridad aparte: si esta descarga falla, se conserva la anterior
        // y la lista de anuncios ya quedó actualizada igual.
        try { updateSecurity(ctx); } catch (Exception ignored) {}
        BlockList.get().reload(ctx);
        return sorted.size();
    }

    /** Escribe la lista ordenada vía temporal + renombrado. */
    private static void writeSorted(Context ctx, String name,
                                    List<String> sorted) throws Exception {
        File tmp = new File(ctx.getFilesDir(), name + ".tmp");
        File dest = new File(ctx.getFilesDir(), name);
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            for (String d : sorted) {
                out.write(d.getBytes(StandardCharsets.UTF_8));
                out.write('\n');
            }
            out.flush();
        }
        if (!tmp.renameTo(dest)) {
            // rename puede fallar entre sistemas de archivos; copiar a mano.
            try (java.io.InputStream in = new java.io.FileInputStream(tmp);
                 FileOutputStream out = new FileOutputStream(dest)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }
    }

    /** Descarga anti-phishing + anti-minería, sin raíces protegidas.
     *  Una fuente con 0 dominios no cuenta OK y el resultado no
     *  reemplaza la lista buena si es mucho menor que ella. */
    static int updateSecurity(Context ctx) throws Exception {
        Set<String> domains = new HashSet<>();
        int ok = 0;
        try {
            int antes = domains.size();
            try (BufferedReader br = open(URL_PHISHING)) {
                String line;
                while ((line = br.readLine()) != null) {
                    line = line.trim().toLowerCase(Locale.ROOT);
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    String d = Prefs.normalize(line);
                    if (d != null && !V3Policy.isProtectedDomain(d)) domains.add(d);
                }
            }
            if (NetPolicy.sourceCountsAsOk(domains.size() - antes)) ok++;
        } catch (Exception ignored) {}
        try {
            int antes = domains.size();
            try (BufferedReader br = open(URL_NOCOIN)) {
                String line;
                while ((line = br.readLine()) != null) {
                    String[] parts = line.trim().toLowerCase(Locale.ROOT).split("\\s+");
                    if (parts.length >= 2 && (parts[0].equals("0.0.0.0")
                            || parts[0].equals("127.0.0.1"))) {
                        String d = Prefs.normalize(parts[1]);
                        if (d != null && !V3Policy.isProtectedDomain(d)) domains.add(d);
                    }
                }
            }
            if (NetPolicy.sourceCountsAsOk(domains.size() - antes)) ok++;
        } catch (Exception ignored) {}
        List<String> sorted = new ArrayList<>(prune(domains));
        Collections.sort(sorted);
        // Umbral absoluto + anti-encogimiento: una descarga truncada
        // o mucho menor que la buena no la reemplaza.
        BlockList.get().loadSecurity(ctx);
        if (ok == 0 || sorted.size() < 5000
                || !NetPolicy.shouldReplaceAuxList(sorted.size(),
                        BlockList.get().securitySize(),
                        Prefs.securityListMax(ctx))) {
            throw new Exception("seguridad incompleta: " + sorted.size());
        }
        writeSorted(ctx, BlockList.SECURITY_FILE, sorted);
        Prefs.recordSecurityListSize(ctx, sorted.size());
        return sorted.size();
    }

    private static BufferedReader open(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestProperty("User-Agent", "NavShield Pro/4.0 (Android)");
        if (conn.getResponseCode() != 200) {
            throw new Exception("HTTP " + conn.getResponseCode() + " en " + url);
        }
        return new BufferedReader(new InputStreamReader(
                conn.getInputStream(), StandardCharsets.UTF_8));
    }

    /** Wildcard "*.dominio" (OISD small/big, HaGeZi Ultimate). */
    static Set<String> downloadWildcard(String url) throws Exception {
        Set<String> out = new HashSet<>();
        try (BufferedReader br = open(url)) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim().toLowerCase(Locale.ROOT);
                if (line.startsWith("*.")) {
                    String d = Prefs.normalize(line.substring(2));
                    if (d != null) out.add(d);
                }
            }
        }
        return out;
    }

    /** StevenBlack hosts: líneas "0.0.0.0 dominio". */
    static Set<String> downloadStevenBlack() throws Exception {
        Set<String> out = new HashSet<>();
        try (BufferedReader br = open(URL_STEVENBLACK)) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim().toLowerCase(Locale.ROOT);
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] parts = line.split("\\s+");
                if (parts.length >= 2
                        && (parts[0].equals("0.0.0.0") || parts[0].equals("127.0.0.1"))) {
                    String d = Prefs.normalize(parts[1]);
                    if (d != null && !d.equals("localhost")) out.add(d);
                }
            }
        }
        return out;
    }

    /** AdGuard DNS filter: reglas "||dominio^" (solo dominios). */
    static Set<String> downloadAdguard() throws Exception {
        Set<String> out = new HashSet<>();
        try (BufferedReader br = open(URL_ADGUARD)) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim().toLowerCase(Locale.ROOT);
                if (!line.startsWith("||")) continue;
                int cut = line.indexOf('^');
                if (cut < 3) continue;
                String d = Prefs.normalize(line.substring(2, cut));
                if (d != null && d.contains(".")) out.add(d);
            }
        }
        return out;
    }

    /** Quita subdominios redundantes: si el padre ya bloquea, el hijo sobra. */
    static Set<String> prune(Set<String> domains) {
        Set<String> keep = new HashSet<>();
        for (String d : domains) {
            String cur = d;
            boolean redundant = false;
            while (true) {
                int dot = cur.indexOf('.');
                if (dot < 0) break;
                cur = cur.substring(dot + 1);
                if (!cur.contains(".")) break;
                if (domains.contains(cur)) { redundant = true; break; }
            }
            if (!redundant) keep.add(d);
        }
        return keep;
    }
}
