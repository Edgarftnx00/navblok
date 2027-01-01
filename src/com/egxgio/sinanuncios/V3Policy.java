package com.egxgio.sinanuncios;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Decisiones puras de v3.0 (sin Android) para probarlas en JVM. */
final class V3Policy {
    private V3Policy() {}

    // ---------- Actualización desde GitHub ----------
    static int[] parseVersion(String v) {
        if (v == null) return new int[0];
        String s = v.trim().toLowerCase(Locale.US);
        if (s.startsWith("v")) s = s.substring(1);
        int cut = s.length();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (!(Character.isDigit(c) || c == '.')) { cut = i; break; }
        }
        s = s.substring(0, cut);
        if (s.isEmpty()) return new int[0];
        String[] parts = s.split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try { out[i] = Integer.parseInt(parts[i]); }
            catch (Exception e) { return new int[0]; }
        }
        return out;
    }

    /** >0 si a es más nueva que b, 0 iguales, <0 si a es más vieja. */
    static int compareVersions(String a, String b) {
        int[] x = parseVersion(a), y = parseVersion(b);
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int xi = i < x.length ? x[i] : 0;
            int yi = i < y.length ? y[i] : 0;
            if (xi != yi) return xi > yi ? 1 : -1;
        }
        return 0;
    }

    static boolean isNewer(String latest, String current) {
        return parseVersion(latest).length > 0
                && compareVersions(latest, current) > 0;
    }

    /** tag_name del JSON de GitHub Releases, o null. */
    static String releaseTag(String json) {
        if (json == null) return null;
        Matcher m = Pattern.compile("\"tag_name\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    /** URL exacta del APK del release de Edgar, o null. No basta
     *  "un .apk en github.com": debe ser NavShieldPro.apk del repo
     *  Edgarftnx00/navblok y de la misma versión del tag. */
    static String releaseApkUrl(String json) {
        return releaseApkUrl(json, releaseTag(json));
    }

    static String releaseApkUrl(String json, String tag) {
        if (json == null || tag == null) return null;
        int[] parts = parseVersion(tag);
        if (parts.length == 0) return null;
        StringBuilder clean = new StringBuilder("v");
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) clean.append('.');
            clean.append(parts[i]);
        }
        String prefix = "https://github.com/Edgarftnx00/navblok/"
                + "releases/download/" + clean + "/";
        Matcher m = Pattern.compile(
                "\"browser_download_url\"\\s*:\\s*\"([^\"]+\\.apk)\"",
                Pattern.CASE_INSENSITIVE).matcher(json);
        while (m.find()) {
            String url = m.group(1).replace("\\/", "/");
            if (url.equals(prefix + "NavShieldPro.apk")) return url;
        }
        return null;
    }

    /** Estado UI: 0 sin novedad, 1 descargar APK, 2 abrir release. */
    static int updateUiState(String latest, String current, String apkUrl) {
        if (!isNewer(latest, current)) return 0;
        return apkUrl != null && apkUrl.startsWith(
                "https://github.com/Edgarftnx00/navblok/releases/download/")
                && apkUrl.endsWith("/NavShieldPro.apk") ? 1 : 2;
    }

    /** URL pública del release, solo con tag de versión válido. */
    static String releasePageUrl(String tag) {
        int[] parts = parseVersion(tag);
        if (parts.length == 0) return null;
        // Solo la versión limpia entra a la URL (nada de rutas
        // inyectadas en el tag).
        StringBuilder t = new StringBuilder("v");
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) t.append('.');
            t.append(parts[i]);
        }
        return "https://github.com/Edgarftnx00/navblok/releases/tag/" + t;
    }

    /** Porcentaje de descarga 0-100, -1 si no se sabe el tamaño. */
    static int downloadPercent(long done, long total) {
        if (total <= 0) return -1;
        if (done <= 0) return 0;
        return (int) Math.min(100, done * 100 / total);
    }

    /** Tamaño mínimo creíble del APK de NavShield Pro. */
    static final long MIN_APK_BYTES = 100000L;
    static final int APK_OK = 0;
    static final int APK_TRUNCATED = 1;
    static final int APK_CORRUPT = 2;
    static final int APK_NOT_NEWER = 3;
    static final int APK_WRONG_PACKAGE = 4;

    /** Descarga completa: si el servidor dijo el tamaño, debe coincidir
     *  exacto; sin tamaño, al menos debe ser un APK creíble. */
    static boolean downloadComplete(long done, long total) {
        return total > 0 ? done == total : done >= MIN_APK_BYTES;
    }

    /**
     * Veredicto antes de abrir el instalador (v4.1): una descarga
     * truncada/corrupta, de otro paquete o que no sea más nueva jamás
     * llega al instalador. archiveParsed = PackageManager pudo leer
     * el APK descargado (getPackageArchiveInfo != null).
     */
    static int apkDownloadVerdict(long expectedBytes, long actualBytes,
                                  String archiveVersion,
                                  String currentVersion,
                                  boolean samePackage,
                                  boolean archiveParsed) {
        return apkDownloadVerdict(expectedBytes, actualBytes,
                archiveVersion, currentVersion, samePackage,
                archiveParsed, true);
    }

    /** Igual, exigiendo además la misma firma que la app instalada:
     *  un APK de otro firmante no llega ni al instalador. */
    static int apkDownloadVerdict(long expectedBytes, long actualBytes,
                                  String archiveVersion,
                                  String currentVersion,
                                  boolean samePackage,
                                  boolean archiveParsed,
                                  boolean sameSigner) {
        if (actualBytes < MIN_APK_BYTES
                || (expectedBytes > 0 && actualBytes != expectedBytes)) {
            return APK_TRUNCATED;
        }
        if (!archiveParsed) return APK_CORRUPT;
        if (!samePackage || !sameSigner) return APK_WRONG_PACKAGE;
        if (!isNewer(archiveVersion, currentVersion)) return APK_NOT_NEWER;
        return APK_OK;
    }

    /** Igual, pero el versionCode manda: un hotfix con el mismo
     *  versionName y código mayor sí es actualización; nombre mayor
     *  con código igual/menor no se ofrece al instalador. */
    static int apkDownloadVerdict(long expectedBytes, long actualBytes,
                                  String archiveVersion,
                                  String currentVersion,
                                  boolean samePackage,
                                  boolean archiveParsed,
                                  boolean sameSigner,
                                  int archiveCode, int installedCode) {
        if (actualBytes < MIN_APK_BYTES
                || (expectedBytes > 0 && actualBytes != expectedBytes)) {
            return APK_TRUNCATED;
        }
        if (!archiveParsed) return APK_CORRUPT;
        if (!samePackage || !sameSigner) return APK_WRONG_PACKAGE;
        if (archiveCode > 0 && installedCode > 0) {
            return archiveCode > installedCode ? APK_OK : APK_NOT_NEWER;
        }
        return isNewer(archiveVersion, currentVersion)
                ? APK_OK : APK_NOT_NEWER;
    }

    /** Milisegundos hasta la próxima medianoche local (widget, v4.1). */
    static long msUntilMidnight(int hour, int minute, int second, int ms) {
        long elapsed = (((long) Math.max(0, Math.min(23, hour)) * 60
                + Math.max(0, Math.min(59, minute))) * 60
                + Math.max(0, Math.min(59, second))) * 1000
                + Math.max(0, Math.min(999, ms));
        long left = 24L * 60 * 60 * 1000 - elapsed;
        return left <= 0 ? 24L * 60 * 60 * 1000 : left;
    }

    /** Revisar actualizaciones como máximo una vez al día en automático. */
    static boolean updateCheckDue(long lastCheckMs, long nowMs) {
        // Reloj movido: una fecha futura no bloquea la revisión.
        return lastCheckMs <= 0 || lastCheckMs > nowMs
                || nowMs - lastCheckMs >= 24L * 60 * 60 * 1000;
    }

    // ---------- DNS cifrado (DoH) ----------
    /** Endpoint DoH según el servidor elegido; null si índice raro. */
    static String dohUrl(int dnsIndex) {
        switch (dnsIndex) {
            case 0: return "https://1.1.1.1/dns-query";
            case 1: return "https://8.8.8.8/dns-query";
            case 2: return "https://9.9.9.9/dns-query";
            default: return null;
        }
    }

    /** Tras un fallo DoH se espera 5 min antes de reintentar: el
     *  respaldo DNS normal mantiene internet sin pagar timeouts en
     *  cada consulta. */
    static boolean dohRetryAllowed(long lastFailureMs, long nowMs) {
        return lastFailureMs <= 0 || nowMs - lastFailureMs >= 5L * 60 * 1000;
    }

    /** Respuesta DoH válida solo si es DNS, trae el mismo ID y es respuesta. */
    static boolean validDnsResponse(byte[] resp, int wantId) {
        if (resp == null || resp.length < 12) return false;
        if (wantId >= 0 && (((resp[0] & 0xFF) << 8) | (resp[1] & 0xFF)) != wantId) {
            return false;
        }
        return (resp[2] & 0x80) != 0;
    }

    // ---------- Anti-phishing / anti-minería ----------
    // Raíces que jamás se bloquean aunque una lista externa las traiga:
    // bancos, redes, correo, gobierno y servicios que Edgar usa.
    private static final String[] PROTECTED = {
            "google.com", "youtube.com", "whatsapp.com", "whatsapp.net",
            "instagram.com", "facebook.com", "fbcdn.net", "tiktok.com",
            "bbva.mx", "banamex.com", "banorte.com", "santander.com.mx",
            "hsbc.com.mx", "scotiabank.com.mx", "mercadolibre.com.mx",
            "mercadopago.com.mx", "github.com", "microsoft.com", "apple.com",
            "amazon.com", "amazon.com.mx", "paypal.com", "netflix.com",
            "spotify.com", "x.com", "twitter.com", "telegram.org",
            "gob.mx", "unam.mx", "live.com", "outlook.com", "yahoo.com",
            "wikipedia.org", "duckduckgo.com", "bing.com", "cloudflare.com",
            "temu.com", "coppel.com", "walmart.com.mx", "telcel.com",
            "steampowered.com", "epicgames.com", "roblox.com", "honor.com",
            "scdn.co", "ytimg.com", "gstatic.com", "googleapis.com",
            "nu.com.mx", "citibanamex.com", "banxico.org.mx", "sat.gob.mx",
            // v3.7: CDN/servicios reales que faltaban.
            // v3.8: Draftea abre (Edgar pidió quitar SUS ANUNCIOS, no
            // tumbarla): el núcleo sigue protegido contra la lista de
            // casinos, pero sus subdominios de anuncios/rastreo caen
            // por isDrafteaAdDomain() antes que este candado.
            "googlevideo.com", "cdninstagram.com", "google.com.mx",
            "bbva.com", "bbva.com.mx", "banorte.com.mx",
            "draftea.mx", "draftea.com", "draftea.me",
            // v4.1: raíces que faltaban. Ojo: proteger la raíz NO
            // protege sus subdominios de anuncios/rastreo (ver
            // TRACKING_LABELS): ads./analytics./sdk. de cualquiera de
            // estas raíces pueden caer por lista o por el usuario.
            // Bancos y finanzas MX comunes:
            "banbajio.com.mx", "banbajio.com", "bancoppel.com",
            "bancoppel.com.mx", "inbursa.com", "bancoazteca.com.mx",
            "afirme.com", "banregio.com", "multiva.com.mx",
            "vepormas.com.mx", "vepormas.com", "banjercito.com.mx",
            "bancomext.com", "nafin.com", "heybanco.com", "klar.mx",
            "storicard.com", "albo.mx", "cetesdirecto.com",
            "santander.com", "hsbc.com", "scotiabank.com",
            "banamex.com.mx", "infonavit.org.mx", "cfe.mx",
            // iCloud / Apple y Office / Microsoft 365:
            "icloud.com", "icloud.com.cn", "me.com",
            "office.com", "office365.com", "microsoft365.com",
            "onedrive.com", "sharepoint.com", "microsoftonline.com",
            "windows.com", "xbox.com", "skype.com", "linkedin.com",
            // Twitch, Discord y redes/servicios comunes:
            "twitch.tv", "twitchcdn.net", "jtvnw.net",
            "discord.com", "discord.gg", "discordapp.com",
            "discord.media", "discordcdn.com",
            "reddit.com", "redd.it", "pinterest.com", "snapchat.com",
            "zoom.us", "dropbox.com", "notion.so", "proton.me",
            "gmail.com", "googlemail.com", "youtu.be", "fb.com",
            "messenger.com", "meta.com", "threads.net",
            "disneyplus.com", "primevideo.com", "max.com",
            "hbomax.com", "crunchyroll.com", "gitlab.com",
            "bitbucket.org",
            // Comercio y telecom MX:
            "liverpool.com.mx", "elektra.com.mx", "soriana.com",
            "chedraui.com.mx", "oxxo.com", "totalplay.com.mx",
            "izzi.mx", "megacable.com.mx", "att.com.mx",
            "movistar.com.mx", "telmex.com"};

    static String[] protectedRoots() { return PROTECTED.clone(); }

    // v4.1: etiquetas de subdominio de anuncios/rastreo. Un
    // subdominio así bajo una raíz protegida NO queda protegido:
    // ads.google.com, analytics.google.com, ads.youtube.com,
    // ads.tiktok.com o sdk./events./collect./telemetry. de Draftea
    // pueden bloquearse (por lista, aprendizaje o el usuario) sin
    // tumbar el núcleo (www./api./app./mail. siguen protegidos).
    // No bloquear por sí solo: solo quita el candado; quien bloquea
    // es la lista, el aprendizaje o el usuario.
    private static final String[] TRACKING_LABELS = {
            "ads", "ad", "adserver", "adservice", "adservices",
            "adnetwork", "adtech", "adtrack", "adsystem", "adsense",
            "admob", "adwords", "pagead", "pageads", "bannerads",
            "analytics", "tracking", "tracker", "track", "metrics",
            "banner", "banners", "marketing", "telemetry", "collect",
            "collector", "events", "event", "sdk", "pixel", "beacon",
            "click", "clicks", "clickads", "cpc", "popunder", "popads",
            "promo-ads", "promo", "doubleclick", "measurement",
            "attribution", "retargeting", "remarketing", "conversion",
            "conversions", "audience", "crashlytics", "logging",
            "log", "logs", "business-api", "marketing-api", "ads-api",
            "tagmanager", "impression", "impressions", "udcm",
            // En español, como los nombran servicios de MX:
            "anuncios", "anuncio", "publicidad", "rastreo",
            "metricas", "telemetria", "eventos"};

    /** ¿La etiqueta es de anuncios/rastreo? Acepta ads2, ad-server,
     *  api-adservices, books-analytics-events. */
    static boolean isTrackingLabel(String label) {
        if (label == null) return false;
        String l = label.toLowerCase(Locale.US);
        int end = l.length();
        while (end > 0 && Character.isDigit(l.charAt(end - 1))) end--;
        String base = l.substring(0, end);
        for (String t : TRACKING_LABELS) {
            if (base.equals(t) || base.startsWith(t + "-")
                    || base.endsWith("-" + t)) return true;
        }
        return false;
    }

    private static String normalizeDomain(String domain) {
        if (domain == null) return null;
        String d = domain.trim().toLowerCase(Locale.US);
        if (d.startsWith("*.")) d = d.substring(2);
        if (d.startsWith(".")) d = d.substring(1);
        if (d.endsWith(".")) d = d.substring(0, d.length() - 1);
        return d.isEmpty() ? null : d;
    }

    /** Raíz protegida más larga que contiene al dominio, o null. */
    static String protectedRootOf(String domain) {
        String d = normalizeDomain(domain);
        if (d == null) return null;
        String best = null;
        for (String root : PROTECTED) {
            if ((d.equals(root) || d.endsWith("." + root))
                    && (best == null || root.length() > best.length())) {
                best = root;
            }
        }
        return best;
    }

    /** Subdominio de anuncios/rastreo bajo una raíz protegida:
     *  no está protegido y puede bloquearse sin tumbar el núcleo. */
    static boolean isProtectedTrackingSubdomain(String domain) {
        String d = normalizeDomain(domain);
        String root = protectedRootOf(d);
        if (d == null || root == null || d.equals(root)) return false;
        String sub = d.substring(0, d.length() - root.length() - 1);
        for (String label : sub.split("\\.")) {
            if (isTrackingLabel(label)) return true;
        }
        return false;
    }

    // v3.8/v4.1: subdominios de anuncios/rastreo de Draftea. El
    // núcleo (draftea.mx, www., api., app.) abre; estos caen igual
    // que cualquier dominio de anuncios, incluidos los no obvios
    // sdk./events./collect./telemetry. Los anuncios de terceros que
    // use (AppLovin, DoubleClick, Unity Ads, etc.) ya caen por la
    // lista principal. Anuncios propios servidos desde el dominio
    // principal no se pueden quitar por DNS sin tumbar la app.
    private static final String[] DRAFTEA_ROOTS = {
            "draftea.mx", "draftea.com", "draftea.me"};

    static boolean isDrafteaAdDomain(String domain) {
        String d = normalizeDomain(domain);
        if (d == null) return false;
        for (String root : DRAFTEA_ROOTS) {
            if (!d.endsWith("." + root)) continue;
            String sub = d.substring(0, d.length() - root.length() - 1);
            for (String label : sub.split("\\.")) {
                if (isTrackingLabel(label)) return true;
            }
        }
        return false;
    }

    /**
     * Candado de raíces (v4.1): la raíz y su núcleo (www., api.,
     * app., mail., web., open.…) jamás se bloquean; un subdominio
     * de anuncios/rastreo bajo esa raíz NO está protegido.
     */
    static boolean isProtectedDomain(String domain) {
        return protectedRootOf(domain) != null
                && !isProtectedTrackingSubdomain(domain);
    }

    /**
     * ¿Bloquear por seguridad? Solo con el interruptor encendido, dominio
     * en la lista de seguridad y nunca una raíz protegida. La lista blanca
     * del usuario se revisa antes en BlockList.
     */
    static boolean shouldBlockSecurity(boolean enabled, String domain,
                                       boolean inSecurityList) {
        return enabled && inSecurityList && !isProtectedDomain(domain);
    }

    // ---------- Favoritos e historial ----------
    // Formato guardado: una línea por entrada "titulo\turl", reciente primero.
    static String cleanField(String s, int max) {
        if (s == null) return "";
        String out = s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim();
        return out.length() > max ? out.substring(0, max) : out;
    }

    static boolean isSavableUrl(String url) {
        return NetPolicy.browserHost(url) != null;
    }

    /** Agrega al frente sin duplicar URL; recorta al máximo. Devuelve texto guardado. */
    /** URL guardable sin usuario:clave ni parámetros secretos. */
    static String sanitizedSavedUrl(String url) {
        if (url == null) return null;
        String clean = url.trim();
        int schemeEnd = clean.indexOf("://");
        if (schemeEnd >= 0) {
            // Userinfo solo en la autoridad (antes de / ? #) y con el
            // ÚLTIMO @: un @ en query/fragmento no cambia el sitio
            // guardado, y una clave con @ no deja resto guardado.
            int authStart = schemeEnd + 3;
            int authEnd = clean.length();
            for (int i = authStart; i < clean.length(); i++) {
                char ch = clean.charAt(i);
                if (ch == '/' || ch == '?' || ch == '#') { authEnd = i; break; }
            }
            int at = clean.lastIndexOf('@', authEnd - 1);
            if (at >= authStart) {
                clean = clean.substring(0, authStart)
                        + clean.substring(at + 1);
            }
        }
        if (!isSavableUrl(clean)) return null;
        int hash = clean.indexOf('#');
        if (hash >= 0) clean = clean.substring(0, hash);
        int q = clean.indexOf('?');
        if (q >= 0) {
            String base = clean.substring(0, q);
            StringBuilder kept = new StringBuilder();
            for (String pair : clean.substring(q + 1).split("&")) {
                String key = pair.split("=", 2)[0]
                        .toLowerCase(java.util.Locale.US);
                if (key.contains("token") || key.contains("key")
                        || key.contains("auth") || key.contains("session")
                        || key.contains("password")
                        || key.contains("secret")
                        || key.contains("credential")
                        || key.equals("code") || key.equals("otp")
                        || key.equals("reset") || key.equals("sig")) {
                    continue;
                }
                if (kept.length() > 0) kept.append('&');
                kept.append(pair);
            }
            clean = kept.length() > 0 ? base + "?" + kept : base;
        }
        // Larga de verdad: no guardar truncada (reabriría otra cosa).
        return clean.length() > 2000 ? null : clean;
    }

    static boolean hasExactEntry(String stored, String url) {
        if (url == null) return false;
        for (String[] e : parseEntries(stored)) {
            if (e[1].equals(url)) return true;
        }
        return false;
    }

    static String addEntry(String stored, String title, String url, int max) {
        String cleanUrl = sanitizedSavedUrl(url);
        if (cleanUrl == null) return stored == null ? "" : stored;
        cleanUrl = cleanField(cleanUrl, 2000);
        String cleanTitle = cleanField(
                title == null || title.trim().isEmpty()
                        ? NetPolicy.browserHost(url) : title, 80);
        List<String> lines = new ArrayList<>();
        lines.add(cleanTitle + "\t" + cleanUrl);
        for (String[] e : parseEntries(stored)) {
            if (!e[1].equals(cleanUrl) && lines.size() < max) {
                lines.add(e[0] + "\t" + e[1]);
            }
        }
        return join(lines);
    }

    static String removeEntry(String stored, String url) {
        List<String> lines = new ArrayList<>();
        for (String[] e : parseEntries(stored)) {
            if (!e[1].equals(url)) lines.add(e[0] + "\t" + e[1]);
        }
        return join(lines);
    }

    /** Entradas [titulo,url] válidas; líneas corruptas se ignoran. */
    static List<String[]> parseEntries(String stored) {
        List<String[]> out = new ArrayList<>();
        if (stored == null || stored.isEmpty()) return out;
        // Tope ante datos corruptos/enormes: historial real <=100,
        // favoritos <=100; leer MBs en hilo principal congela.
        if (stored.length() > 400000) stored = stored.substring(0, 400000);
        for (String line : stored.split("\n")) {
            if (out.size() >= 500) break;
            int tab = line.indexOf('\t');
            if (tab <= 0 || tab >= line.length() - 1) continue;
            String title = line.substring(0, tab).trim();
            String url = line.substring(tab + 1).trim();
            if (isSavableUrl(url)) out.add(new String[]{title, url});
        }
        return out;
    }

    private static String join(List<String> lines) {
        StringBuilder sb = new StringBuilder();
        for (String l : lines) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(l);
        }
        return sb.toString();
    }

    /** En modo privado no se guarda historial ni favoritos nuevos. */
    static boolean shouldRecordHistory(boolean privateMode, String url) {
        return !privateMode && isSavableUrl(url);
    }
}
