package com.egxgio.sinanuncios;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Lista de bloqueo con bloqueo por sufijo: "ads.doubleclick.net" cae si
 * "doubleclick.net" está en la lista. Carga la lista actualizada de
 * almacenamiento interno si existe; si no, la embebida en assets.
 */
public final class BlockList {
    private static final BlockList INSTANCE = new BlockList();
    public static final String UPDATED_FILE = "blocklist-updated.txt";
    // v4.1: la lista ligera descargada vive en su propio archivo.
    // Antes la semanal con bloqueo completo apagado escribía la
    // ligera encima del archivo grande, y al volver a encender el
    // completo la lista "grande" ya era la chica.
    public static final String LIGHT_UPDATED_FILE = "blocklist-light-updated.txt";
    public static final String SECURITY_FILE = "security-updated.txt";
    public static final String CASINO_FILE = "casino-updated.txt";

    private volatile Set<String> domains = Collections.emptySet();
    private volatile Set<String> securityDomains = Collections.emptySet();
    private volatile Set<String> casinoDomains = Collections.emptySet();
    private volatile boolean securityLoaded = false;
    private volatile boolean casinoLoaded = false;
    private volatile boolean securityEnabled = true;
    private volatile boolean antiBypassEnabled = true;
    private volatile Set<String> userWhitelist = Collections.emptySet();
    private volatile Set<String> userBlocked = Collections.emptySet();
    private volatile Set<String> learned = Collections.emptySet();
    private volatile boolean loaded = false;
    private volatile String source = "embebida";

    // Dominios que nunca se bloquean (conectividad del sistema).
    private static final Set<String> WHITELIST = new HashSet<>();
    static {
        WHITELIST.add("connectivitycheck.gstatic.com");
        WHITELIST.add("clients3.google.com");
        WHITELIST.add("dns.google");
        WHITELIST.add("one.one.one.one");
    }

    private BlockList() {}

    public static BlockList get() {
        return INSTANCE;
    }

    private volatile boolean loadingAsync = false;

    /** Carga en segundo plano: abrir la app nunca espera a las listas.
     *  Mientras carga, isBlocked responde con lo que haya (vacío al
     *  principio = pasa todo, fail-open: internet nunca se corta).
     *  Si algo truena, la app abre igual. */
    public void loadAsync(Context ctx, Runnable done) {
        if (loaded && !domains.isEmpty()) {
            if (done != null) done.run();
            return;
        }
        synchronized (this) {
            if (loadingAsync) return;
            loadingAsync = true;
        }
        final Context app = ctx.getApplicationContext();
        new Thread(() -> {
            try { load(app); } catch (Throwable ignored) {}
            loadingAsync = false;
            if (done != null) {
                try { done.run(); } catch (Throwable ignored) {}
            }
        }, "egx-blocklist-load").start();
    }

    public synchronized void load(Context ctx) {
        // Caché en memoria: la pantalla de Ajustes llama load() cada
        // segundo al refrescar; ya cargado, esto no relee disco ni
        // casino/seguridad. Los cambios de ajustes llegan por
        // reloadWhitelist() desde Prefs y las listas nuevas por
        // reload() desde ListUpdater, que invalidan la caché.
        try {
            if (loaded && !domains.isEmpty()) {
                loadSecurity(ctx);
                loadCasino(ctx);
                return;
            }
            reloadWhitelist(ctx);
            loadSecurity(ctx);
            loadCasino(ctx);
            domains = loadMerged(ctx);
        } catch (Throwable ignored) {
            // Fail-open: sin lista se deja pasar todo, jamás sin
            // internet ni app que no abre por una lista corrupta.
            if (domains == null) domains = Collections.emptySet();
        }
        loaded = true;
    }

    /** Lista anti-phishing/minería: actualizada si existe, si no la embebida.
     *  Se lee una sola vez por proceso (antes Ajustes la releía cada
     *  segundo y se trababa); reload() la refresca tras actualizar. */
    public synchronized void loadSecurity(Context ctx) {
        if (securityLoaded) return;
        Set<String> set = readFile(ctx, SECURITY_FILE);
        // Piso al cargar: un archivo truncado no reemplaza la semilla.
        if (set.size() < 5000) set = readAsset(ctx, "security-blocklist.txt");
        // Truncada pero mayor que la semilla: se usa (mejor que
        // nada, fail-open) y se pide re-descarga ya.
        if (NetPolicy.loadedListSuspicious(set.size(),
                Prefs.securityListMax(ctx))) {
            Prefs.markListUpdateDue(ctx, Prefs.fullBlockOn(ctx));
        }
        securityDomains = set;
        securityLoaded = true;
    }

    /** Casinos conocidos: semilla embebida + lista descargada si existe.
     *  Una sola vez por proceso (antes se releía de disco en cada
     *  load(), o sea cada segundo en Ajustes); reload() la refresca
     *  tras actualizar listas. */
    public synchronized void loadCasino(Context ctx) {
        if (casinoLoaded) return;
        Set<String> set = new HashSet<>(readAsset(ctx, "casino-blocklist.txt"));
        Set<String> downloaded = readFile(ctx, CASINO_FILE);
        set.addAll(downloaded);
        if (NetPolicy.loadedListSuspicious(downloaded.size(),
                Prefs.casinoListMax(ctx))) {
            Prefs.markListUpdateDue(ctx, Prefs.fullBlockOn(ctx));
        }
        casinoDomains = set;
        casinoLoaded = true;
    }

    public int casinoSize() { return casinoDomains.size(); }

    public int learnedSize() { return learned.size(); }

    public int securitySize() {
        return securityDomains.size();
    }

    /** Recarga tras actualizar listas en línea: invalida las cachés
     *  de casino/seguridad para que lean los archivos nuevos. */
    public synchronized void reload(Context ctx) {
        try {
            reloadWhitelist(ctx);
            domains = loadMerged(ctx);
            securityLoaded = false;
            casinoLoaded = false;
            loadSecurity(ctx);
            loadCasino(ctx);
        } catch (Throwable ignored) {}
        loaded = true;
    }

    /** Embebida completa (base + suplementarias), para medir la
     *  unión real que queda activa al aceptar una actualización. */
    static Set<String> embeddedDomains(Context ctx) {
        Set<String> set = new HashSet<>(readAsset(ctx, "blocklist.txt"));
        set.addAll(readAsset(ctx, "extra-blocklist.txt"));
        set.addAll(readAsset(ctx, "navblok-blocklist.txt"));
        return set;
    }

    /**
     * Regresión 97% -> 15%: una lista actualizada chica/corrupta jamás
     * debe reemplazar la embebida que ya daba 97%. La activa es la unión
     * embebida + actualizada útil + suplementaria, nunca menor.
     */
    private Set<String> loadMerged(Context ctx) {
        Set<String> merged = embeddedDomains(ctx);
        // Con Bloqueo completo apagado se usa la ligera (embebida +
        // ligera descargada en su propio archivo), al instante y sin
        // tocar jamás el archivo grande. Con completo encendido, la
        // unión embebida + grande descargada: nunca menor que la
        // embebida buena, aunque la descargada venga chica/corrupta.
        boolean full = Prefs.fullBlockOn(ctx);
        Set<String> updated = readFile(ctx, full ? UPDATED_FILE : LIGHT_UPDATED_FILE);
        if (NetPolicy.loadedListSuspicious(updated.size(),
                Prefs.listMaxDomainCount(ctx, full))) {
            // Archivo truncado tras una actualización buena: la
            // unión con la embebida protege mientras tanto, pero
            // toca re-descargar ya, no en una semana.
            Prefs.markListUpdateDue(ctx, full);
        }
        if (NetPolicy.updatedListUsable(updated.size(), merged.size())) {
            merged.addAll(updated);
            source = full ? "embebida + actualizada"
                    : "ligera embebida + ligera actualizada";
        } else {
            source = full
                    ? (updated.isEmpty() ? "embebida"
                            : "embebida (actualizada descartada por chica)")
                    : "ligera embebida (bloqueo completo apagado)";
        }
        return merged;
    }

    public String source() { return source; }

    public static void reloadWhitelist(Context ctx) {
        try {
            INSTANCE.userWhitelist = Prefs.whitelist(ctx);
            INSTANCE.userBlocked = Prefs.userBlocked(ctx);
            INSTANCE.securityEnabled = Prefs.securityOn(ctx);
            INSTANCE.antiBypassEnabled = Prefs.antiBypassOn(ctx);
            INSTANCE.learned = Prefs.learned(ctx);
        } catch (Throwable ignored) {}
    }

    private Set<String> readFile(Context ctx, String name) {
        File f = new File(ctx.getFilesDir(), name);
        if (!f.exists()) return Collections.emptySet();
        try (InputStream in = new FileInputStream(f)) {
            return readLines(in);
        } catch (Exception ignored) {
            return Collections.emptySet();
        }
    }

    static Set<String> readAsset(Context ctx, String name) {
        try (InputStream in = ctx.getAssets().open(name)) {
            return readLines(in);
        } catch (Exception ignored) {
            return Collections.emptySet();
        }
    }

    private static Set<String> readLines(InputStream in) throws Exception {
        Set<String> set = new HashSet<>();
        // Lector acotado por línea: un archivo corrupto sin saltos
        // de línea no se carga entero en memoria (OOM al abrir).
        // Línea mayor de 512 bytes se descarta hasta el salto.
        try (java.io.BufferedInputStream bin =
                     new java.io.BufferedInputStream(in)) {
            byte[] buf = new byte[512];
            int len = 0;
            boolean overlong = false;
            int lines = 0;
            int b;
            while ((b = bin.read()) != -1) {
                if (b == '\n') {
                    if (++lines > 2000000) break;
                    if (!overlong && len > 0) {
                        String line = new String(buf, 0, len,
                                StandardCharsets.UTF_8)
                                .trim().toLowerCase(Locale.ROOT);
                        if (!line.isEmpty() && !line.startsWith("#")) {
                            // Normalizar al cargar: mayúsculas, *. o
                            // punto final ya no quedan entradas
                            // muertas, y un sufijo público en disco
                            // no tumba medio internet.
                            String d = Prefs.normalize(line);
                            if (d != null && !NetPolicy
                                    .isPublicSuffixOrSharedHosting(d)) {
                                set.add(d);
                            }
                        }
                    }
                    len = 0;
                    overlong = false;
                    if (set.size() > 1600000) break;
                } else if (b != '\r') {
                    if (len < buf.length) buf[len++] = (byte) b;
                    else overlong = true;
                }
            }
            // Última línea sin salto final también cuenta.
            if (!overlong && len > 0 && set.size() <= 1600000) {
                String line = new String(buf, 0, len,
                        StandardCharsets.UTF_8)
                        .trim().toLowerCase(Locale.ROOT);
                if (!line.isEmpty() && !line.startsWith("#")) {
                    String d = Prefs.normalize(line);
                    if (d != null && !NetPolicy
                            .isPublicSuffixOrSharedHosting(d)) {
                        set.add(d);
                    }
                }
            }
        }
        return set;
    }

    /** Foto de dominios activos para medir solape al actualizar. */
    public Set<String> domainsSnapshot() {
        return new HashSet<>(domains);
    }

    /** ¿El destino CNAME cae por lista? Para cloaking DNS. */
    public boolean isBlockedTarget(String domain) {
        return isBlocked(domain);
    }

    public int size() {
        return domains.size();
    }

    public boolean isBlocked(String domain) {
        Set<String> set = domains;
        if (domain == null) return false;
        String d = domain.toLowerCase(Locale.ROOT);
        if (d.endsWith(".")) d = d.substring(0, d.length() - 1);
        // Precedencia v4.1 (lo exacto del usuario manda sobre lo
        // heredado por sufijo):
        // 1. Lista blanca EXACTA del usuario: pasa siempre, gana a la
        //    lista general y a un bloqueo exacto anterior (fail-open:
        //    permitir es la salida segura si quedó en ambas listas).
        if (userWhitelist.contains(d)) return false;
        // 2. Bloqueo EXACTO del usuario: cae aunque un padre esté en
        //    lista blanca por sufijo (antes permitir "ejemplo.com"
        //    deshacía en silencio el bloqueo de "ads.ejemplo.com").
        //    Solo lo frena una raíz protegida, salvo anuncios de
        //    Draftea, que caen igual que siempre.
        if (userBlocked.contains(d)) {
            return V3Policy.isDrafteaAdDomain(d)
                    || !V3Policy.isProtectedDomain(d);
        }
        boolean userOk = matchesSuffix(d, userWhitelist);
        // Anti-salto DoH: gana a la lista blanca del sistema (dns.google,
        // one.one.one.one) pero nunca a la lista blanca del usuario.
        if (NetPolicy.shouldBlockDohBypass(antiBypassEnabled, d, userOk)) return true;
        if (matchesSuffix(d, WHITELIST) || userOk) return false;
        // v3.8: anuncios/rastreo de Draftea caen aunque su núcleo
        // esté protegido (Edgar: quitar sus anuncios, que abra).
        if (V3Policy.isDrafteaAdDomain(d)) return true;
        // v3.7 candado total: una raíz protegida (bancos, redes,
        // gobierno, núcleo de Draftea) jamás se bloquea, aunque la
        // lista grande descargada la trajera.
        if (V3Policy.isProtectedDomain(d)) return false;
        // Lo que el usuario bloqueó tocando el Registro (por sufijo)
        // cae igual que la lista.
        if (matchesSuffix(d, userBlocked)) return true;
        // Casino también por DNS aunque el merge de listas no haya
        // ocurrido (descarga gambling fallida / cambio de modo).
        if (matchesSuffix(d, casinoDomains)) return true;
        if (matchesSuffix(d, set)) return true;
        if (matchesSuffix(d, learned)) return true;
        return V3Policy.shouldBlockSecurity(securityEnabled, d,
                matchesSuffix(d, securityDomains));
    }

    /** Entrada EXACTA en alguna lista (para subdominios first-party
     *  de rastreo: metrics.sitio.com en lista cae aunque sea del
     *  mismo registrable; el padre heredado no). */
    public boolean isExactListed(String domain) {
        if (domain == null) return false;
        String d = domain.toLowerCase(Locale.ROOT);
        if (d.endsWith(".")) d = d.substring(0, d.length() - 1);
        if (userWhitelist.contains(d) || matchesSuffix(d, userWhitelist)) {
            return false;
        }
        if (V3Policy.isProtectedDomain(d)
                && !V3Policy.isDrafteaAdDomain(d)) return false;
        return domains.contains(d) || casinoDomains.contains(d)
                || securityDomains.contains(d) || learned.contains(d)
                || userBlocked.contains(d)
                || V3Policy.isDrafteaAdDomain(d);
    }

    /** ¿Es un casino/apuestas conocido? Para bloquear también la
     *  página principal en el navegador. Respeta lista blanca del
     *  usuario y raíces protegidas (Draftea abre, no cae aquí). */
    public boolean isCasinoBlocked(String domain) {
        if (domain == null) return false;
        String d = domain.toLowerCase(Locale.ROOT);
        if (d.endsWith(".")) d = d.substring(0, d.length() - 1);
        if (userWhitelist.contains(d)) return false;
        // Bloqueo exacto del usuario gana a lista blanca del padre,
        // igual que en isBlocked().
        if (userBlocked.contains(d)) return !V3Policy.isProtectedDomain(d);
        if (matchesSuffix(d, userWhitelist)) return false;
        if (V3Policy.isProtectedDomain(d)) return false;
        return matchesSuffix(d, casinoDomains);
    }

    /** ¿Cae por la lista de seguridad (phishing/minería)? Para
     *  peticiones de Service Worker fuera del WebView. Respeta el
     *  interruptor, la lista blanca y las raíces protegidas. */
    public boolean isSecurityBlocked(String domain) {
        if (domain == null || !securityEnabled) return false;
        String d = domain.toLowerCase(Locale.ROOT);
        if (d.endsWith(".")) d = d.substring(0, d.length() - 1);
        if (userWhitelist.contains(d) || matchesSuffix(d, userWhitelist)) {
            return false;
        }
        if (V3Policy.isProtectedDomain(d)
                && !V3Policy.isDrafteaAdDomain(d)) return false;
        return matchesSuffix(d, securityDomains);
    }

    /** ¿El usuario bloqueó este dominio desde el Registro? Efectivo:
     *  exacto gana a lista blanca del padre; lista blanca exacta
     *  gana a bloqueo por sufijo. */
    public boolean isUserBlocked(String domain) {
        if (domain == null) return false;
        String d = domain.toLowerCase(Locale.ROOT);
        if (d.endsWith(".")) d = d.substring(0, d.length() - 1);
        if (userWhitelist.contains(d)) return false;
        return matchesSuffix(d, userBlocked);
    }

    /** ¿El usuario permitió este dominio (lista blanca)? Efectivo:
     *  si lo bloqueó exacto, ya no cuenta como permitido aunque un
     *  padre esté en lista blanca. */
    public boolean isUserAllowed(String domain) {
        if (domain == null) return false;
        String d = domain.toLowerCase(Locale.ROOT);
        if (d.endsWith(".")) d = d.substring(0, d.length() - 1);
        if (userWhitelist.contains(d)) return true;
        if (userBlocked.contains(d)) return false;
        return matchesSuffix(d, userWhitelist);
    }

    /** ¿El dominio o alguno de sus padres está en el conjunto? */
    static boolean matchesSuffix(String d, Set<String> set) {
        String cur = d;
        while (true) {
            if (set.contains(cur)) return true;
            int dot = cur.indexOf('.');
            if (dot < 0) return false;
            cur = cur.substring(dot + 1);
            if (!cur.contains(".")) return set.contains(cur);
        }
    }
}
