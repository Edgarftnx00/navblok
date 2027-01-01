package com.egxgio.sinanuncios;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Tests de lógica en JVM (sin dispositivo): java LogicTest [ruta blocklist] */
public class LogicTest {
    static int pass = 0, fail = 0;

    static void check(String name, boolean ok) {
        if (ok) { pass++; } else { fail++; System.out.println("FAIL: " + name); }
    }

    static byte[] dnsQuery(String domain, int id) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        out.write(id >> 8); out.write(id & 0xFF);
        out.write(0x01); out.write(0x00);
        out.write(0); out.write(1);
        out.write(0); out.write(0); out.write(0); out.write(0); out.write(0); out.write(0);
        for (String label : domain.split("\\.")) {
            out.write(label.length());
            for (char c : label.toCharArray()) out.write(c);
        }
        out.write(0); out.write(0); out.write(1); out.write(0); out.write(1);
        return out.toByteArray();
    }

    public static void main(String[] args) throws Exception {
        // --- Estado deseado / reinicio del servicio ---
        check("apagado no se reenciende solo",
                NetPolicy.restoreAction(NetPolicy.DESIRED_OFF, 0, 1000) == NetPolicy.DESIRED_OFF);
        check("encendido se restaura",
                NetPolicy.restoreAction(NetPolicy.DESIRED_ON, 0, 1000) == NetPolicy.DESIRED_ON);
        check("pausa vigente sigue en pausa",
                NetPolicy.restoreAction(NetPolicy.DESIRED_PAUSED, 5000, 1000) == NetPolicy.DESIRED_PAUSED);
        check("pausa vencida reanuda",
                NetPolicy.restoreAction(NetPolicy.DESIRED_PAUSED, 500, 1000) == NetPolicy.DESIRED_ON);
        check("estado raro = apagado",
                NetPolicy.restoreAction(99, 0, 1000) == NetPolicy.DESIRED_OFF);

        // --- Cambio de red ---
        check("WiFi->datos reconstruye túnel",
                NetPolicy.shouldRebuildTunnel(true, 111, 222));
        check("misma red no reconstruye",
                !NetPolicy.shouldRebuildTunnel(true, 111, 111));
        check("apagado no reconstruye",
                !NetPolicy.shouldRebuildTunnel(false, 111, 222));
        check("primera red no reconstruye",
                !NetPolicy.shouldRebuildTunnel(true, 0, 222));
        check("sin red nueva no reconstruye",
                !NetPolicy.shouldRebuildTunnel(true, 111, 0));

        // --- Orden DNS con respaldos (fail-open) ---
        List<String> order = NetPolicy.upstreamOrder(
                new String[]{"9.9.9.9", "149.112.112.112"},
                new String[]{"1.1.1.1", "8.8.8.8", "9.9.9.9"});
        check("elegido primero, respaldos después, sin duplicados",
                order.equals(Arrays.asList("9.9.9.9", "149.112.112.112", "1.1.1.1", "8.8.8.8")));
        check("sin elegidos usa respaldos",
                NetPolicy.upstreamOrder(null, new String[]{"1.1.1.1"})
                        .equals(Arrays.asList("1.1.1.1")));
        check("nulos/vacíos ignorados",
                NetPolicy.upstreamOrder(new String[]{null, ""}, null).isEmpty());

        // --- Respuestas de error DNS ---
        byte[] q = dnsQuery("ejemplo.com", 0x1234);
        byte[] servfail = NetPolicy.buildErrorResponse(q, 2);
        check("SERVFAIL conserva ID", servfail[0] == 0x12 && servfail[1] == 0x34);
        check("SERVFAIL rcode=2", (servfail[3] & 0x0F) == 2);
        check("SERVFAIL es respuesta", (servfail[2] & 0x80) != 0);
        check("SERVFAIL sin respuestas", servfail[6] == 0 && servfail[7] == 0);
        byte[] nx = AdBlockVpnService.buildNxDomain(q);
        check("NXDOMAIN rcode=3", (nx[3] & 0x0F) == 3);
        check("parseo de dominio",
                "ads.ejemplo.com".equals(
                        AdBlockVpnService.parseQuestionName(dnsQuery("ads.ejemplo.com", 7))));
        check("paquete corrupto no crashea",
                NetPolicy.buildErrorResponse(new byte[]{1, 2, 3}, 2).length == 0);
        check("pregunta truncada no crashea",
                AdBlockVpnService.parseQuestionName(new byte[13]) == null);

        // --- Aviso de DNS privado: solo modo servidor/hostname ---
        check("automático activo no avisa",
                !NetPolicy.shouldWarnPrivateDns("opportunistic", null));
        check("automático con nombre residual no avisa",
                !NetPolicy.shouldWarnPrivateDns("opportunistic", "dns.ejemplo.com"));
        check("desactivado no avisa",
                !NetPolicy.shouldWarnPrivateDns("off", null));
        check("servidor especificado avisa",
                NetPolicy.shouldWarnPrivateDns("hostname", "dns.ejemplo.com"));
        check("servidor especificado avisa aunque falte nombre",
                NetPolicy.shouldWarnPrivateDns("hostname", null));
        check("sin modo pero nombre estricto avisa",
                NetPolicy.shouldWarnPrivateDns(null, "dns.ejemplo.com"));
        check("sin modo ni nombre no avisa",
                !NetPolicy.shouldWarnPrivateDns(null, null));
        check("nombre vacío no avisa",
                !NetPolicy.shouldWarnPrivateDns("", "  "));

        // --- Bloqueo por sufijo / falsos positivos ---
        Set<String> set = new HashSet<>(Arrays.asList("doubleclick.net", "ads.ejemplo.com"));
        check("subdominio bloqueado", BlockList.matchesSuffix("x.doubleclick.net", set));
        check("parecido no bloqueado", !BlockList.matchesSuffix("notdoubleclick.net", set));
        check("padre no bloqueado por hijo", !BlockList.matchesSuffix("ejemplo.com", set));

        // --- Lista real: raíces que nunca deben caer ---
        if (args.length > 0) {
            Set<String> real = new HashSet<>();
            for (String line : Files.readAllLines(Paths.get(args[0]))) {
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) real.add(line);
            }
            check("lista real grande", real.size() > 50000);
            String[] mustPass = {"whatsapp.net", "instagram.com", "facebook.com",
                    "tiktok.com", "google.com", "youtube.com", "mercadolibre.com.mx",
                    "bbva.mx", "banamex.com", "banorte.com", "github.com",
                    "connectivitycheck.gstatic.com"};
            for (String d : mustPass) {
                check("pasa " + d, !BlockList.matchesSuffix(d, real));
            }
            String[] mustBlock = {"doubleclick.net", "googleadservices.com"};
            for (String d : mustBlock) {
                check("bloquea " + d, BlockList.matchesSuffix(d, real));
            }
        }

        // --- Navegador integrado: dirección/búsqueda y bloqueo ---
        check("navegador: dominio se abre con https",
                "https://ejemplo.com".equals(
                        NetPolicy.normalizeBrowserInput("ejemplo.com")));
        check("navegador: URL completa se respeta",
                "https://ejemplo.com/pagina".equals(
                        NetPolicy.normalizeBrowserInput("https://ejemplo.com/pagina")));
        check("navegador: texto se busca",
                NetPolicy.normalizeBrowserInput("playeras oversize")
                        .startsWith("https://duckduckgo.com/?q="));
        check("navegador: vacío no navega",
                NetPolicy.normalizeBrowserInput("   ") == null);
        check("navegador: host en minúsculas",
                "ads.ejemplo.com".equals(
                        NetPolicy.browserHost("https://ADS.Ejemplo.com/x.js")));
        check("navegador: data no tiene host",
                NetPolicy.browserHost("data:text/html,hola") == null);
        check("navegador: subrecurso de anuncios se bloquea",
                NetPolicy.shouldBlockBrowserRequest(
                        "https://doubleclick.net/ad.js", false, true));
        check("navegador: página principal normal no se bloquea",
                !NetPolicy.shouldBlockBrowserRequest(
                        "https://doubleclick.net/", true, true));
        check("navegador: sitio bueno pasa",
                !NetPolicy.shouldBlockBrowserRequest(
                        "https://ejemplo.com/logo.png", false, false));
        check("navegador: blob interno pasa",
                !NetPolicy.shouldBlockBrowserRequest(
                        "blob:https://ejemplo.com/123", false, true));

        // --- Buscador a elegir y modo privado ---
        check("buscador: DuckDuckGo por defecto",
                NetPolicy.searchUrl(0, "hola mundo")
                        .startsWith("https://duckduckgo.com/?q=hola"));
        check("buscador: Google",
                NetPolicy.searchUrl(1, "hola mundo")
                        .startsWith("https://www.google.com/search?q=hola"));
        check("buscador: Bing",
                NetPolicy.searchUrl(2, "hola mundo")
                        .startsWith("https://www.bing.com/search?q=hola"));
        check("buscador: índice raro cae a DuckDuckGo",
                NetPolicy.clampSearchEngine(99) == 0
                        && NetPolicy.clampSearchEngine(-1) == 0);
        check("buscador: texto usa el buscador elegido",
                NetPolicy.normalizeBrowserInput("playeras oversize", 1)
                        .startsWith("https://www.google.com/search?q="));
        check("buscador: dominio no se busca aunque haya buscador",
                "https://ejemplo.com".equals(
                        NetPolicy.normalizeBrowserInput("ejemplo.com", 2)));
        check("privado: no guarda datos",
                !NetPolicy.browserSavesData(true));
        check("normal: sí guarda datos",
                NetPolicy.browserSavesData(false));
        check("privado: borra todo al salir",
                NetPolicy.clearBrowserDataOnExit(true));
        check("normal: no borra al salir",
                !NetPolicy.clearBrowserDataOnExit(false));

        // --- Descargar: solo archivo directo público ---
        check("descargar: mp4 directo",
                NetPolicy.downloadDecision("https://ejemplo.com/video.mp4")
                        == NetPolicy.DOWNLOAD_DIRECT);
        check("descargar: webm con parámetros",
                NetPolicy.downloadDecision("https://cdn.ejemplo.com/v.webm?token=abc")
                        == NetPolicy.DOWNLOAD_DIRECT);
        check("descargar: instagram sin archivo directo avisa",
                NetPolicy.downloadDecision("https://www.instagram.com/reel/ABC123/")
                        == NetPolicy.DOWNLOAD_SOCIAL);
        check("descargar: tiktok sin archivo directo avisa",
                NetPolicy.downloadDecision("https://www.tiktok.com/@alguien/video/123")
                        == NetPolicy.DOWNLOAD_SOCIAL);
        check("descargar: x sin archivo directo avisa",
                NetPolicy.downloadDecision("https://x.com/alguien/status/123")
                        == NetPolicy.DOWNLOAD_SOCIAL);
        check("descargar: página normal no es video",
                NetPolicy.downloadDecision("https://ejemplo.com/pagina")
                        == NetPolicy.DOWNLOAD_INVALID);
        check("descargar: texto no es enlace",
                NetPolicy.downloadDecision("hola mundo")
                        == NetPolicy.DOWNLOAD_INVALID);
        check("descargar: nombre limpio",
                "mi-video.mp4".equals(NetPolicy.directVideoFileName(
                        "https://ejemplo.com/mi%20video.mp4")));
        check("descargar: sin nombre usa navblok-video",
                "navblok-video.webm".equals(NetPolicy.directVideoFileName(
                        "https://ejemplo.com/.webm")));
        check("descargar: extensión falsa no pasa",
                NetPolicy.directVideoFileName(
                        "https://ejemplo.com/video.mp4.exe") == null);

        // --- Compartir desde otra app: extraer enlace ---
        check("compartir: enlace entre texto",
                "https://ejemplo.com/video.mp4".equals(NetPolicy.extractFirstUrl(
                        "Mira esto https://ejemplo.com/video.mp4 está bueno")));
        check("compartir: quita punto final",
                "https://ejemplo.com/v.webm".equals(NetPolicy.extractFirstUrl(
                        "Descarga: https://ejemplo.com/v.webm.")));
        check("compartir: primer enlace gana",
                "https://a.com/1.mp4".equals(NetPolicy.extractFirstUrl(
                        "https://a.com/1.mp4 y https://b.com/2.mp4")));
        check("compartir: sin enlace devuelve null",
                NetPolicy.extractFirstUrl("solo texto sin enlace") == null);
        check("compartir: enlace social se extrae para avisar",
                "https://www.tiktok.com/@x/video/1".equals(
                        NetPolicy.extractFirstUrl(
                                "video https://www.tiktok.com/@x/video/1 #fyp")));

        // --- Complementos propios del navegador ---
        check("complementos: modo oscuro inyecta estilo reversible",
                BrowserAddons.darkModeScript(true).contains("navblok-dark")
                        && BrowserAddons.darkModeScript(true).contains("invert(1)"));
        check("complementos: apagar modo oscuro quita el estilo",
                BrowserAddons.darkModeScript(false).contains("remove()")
                        && !BrowserAddons.darkModeScript(false).contains("invert"));
        check("complementos: huecos usa selectores seguros",
                BrowserAddons.hideAdGapsScript(true).contains("adsbygoogle")
                        && BrowserAddons.hideAdGapsScript(true)
                                .contains("div-gpt-ad")
                        && !BrowserAddons.hideAdGapsScript(true)
                                .contains("[class*='ad']"));
        check("complementos: comillas de selectores van escapadas en JS",
                BrowserAddons.hideAdGapsScript(true)
                        .contains("[id^=\\'div-gpt-ad\\']"));
        check("complementos: apagar huecos quita el estilo",
                BrowserAddons.hideAdGapsScript(false).contains("remove()"));
        check("complementos: aplicar al cargar combina interruptores",
                BrowserAddons.applyOnLoadScript(true, false)
                        .contains("navblok-dark"));
        check("complementos: velocidad 1.5x en el script",
                BrowserAddons.videoSpeedScript(1.5).contains("playbackRate=1.5"));
        check("complementos: velocidad rara cae a 1x",
                BrowserAddons.clampVideoSpeed(9.0) == 1.0
                        && BrowserAddons.videoSpeedScript(9.0)
                                .contains("playbackRate=1;"));
        check("complementos: índice de velocidad raro cae a 1x",
                BrowserAddons.clampVideoSpeedIndex(99) == 0
                        && BrowserAddons.clampVideoSpeedIndex(2) == 2);
        check("complementos: traducir codifica la URL",
                BrowserAddons.translateUrl("https://ejemplo.com/a%20b?x=1&y=2")
                        .startsWith("https://translate.google.com/translate")
                        && BrowserAddons.translateUrl(
                                "https://ejemplo.com/a%20b?x=1&y=2")
                                .contains("tl=es"));
        check("complementos: no traduce páginas internas",
                BrowserAddons.translateUrl("about:blank") == null
                        && BrowserAddons.translateUrl("data:text/html,x") == null
                        && BrowserAddons.translateUrl(null) == null);
        check("complementos: lector extrae sin scripts externos",
                BrowserAddons.readerExtractScript().contains("querySelectorAll")
                        && !BrowserAddons.readerExtractScript().contains("http"));
        check("complementos: decodifica resultado JS con saltos",
                "Hola\nmundo".equals(BrowserAddons.decodeJsStringResult(
                        "\"Hola\\nmundo\"")));
        check("complementos: decodifica unicode y comillas",
                "á \"sí\"".equals(BrowserAddons.decodeJsStringResult(
                        "\"\\u00e1 \\\"s\\u00ed\\\"\"")));
        check("complementos: resultado nulo o raro no crashea",
                BrowserAddons.decodeJsStringResult("null").isEmpty()
                        && BrowserAddons.decodeJsStringResult(null).isEmpty()
                        && BrowserAddons.decodeJsStringResult("42").isEmpty());
        check("complementos: lector escapa HTML de la página",
                BrowserAddons.readerHtml("Título <b>x</b>\n\n"
                        + "Texto con <script>alert(1)</script> y & símbolos.")
                        .contains("&lt;script&gt;")
                        && !BrowserAddons.readerHtml("T\n\n<script>x</script>")
                                .contains("<script>"));
        check("complementos: lector sin texto avisa en simple",
                BrowserAddons.readerHtml("")
                        .contains("No se encontró texto"));
        check("complementos: scripts van protegidos con try/catch",
                BrowserAddons.darkModeScript(true).contains("try{")
                        && BrowserAddons.videoSpeedScript(2.0).contains("catch")
                        && BrowserAddons.readerExtractScript().contains("catch"));


        // --- v3.0: actualización desde GitHub ---
        check("v3: 3.0 es más nueva que 2.7",
                V3Policy.isNewer("v3.0", "2.7"));
        check("v3: 2.6.1 no es más nueva que 3.0",
                !V3Policy.isNewer("v2.6.1", "3.0"));
        check("v3: misma versión no avisa",
                !V3Policy.isNewer("v3.0", "3.0"));
        check("v3: 3.0.1 gana a 3.0",
                V3Policy.compareVersions("3.0.1", "3.0") > 0);
        check("v3: versión rara no avisa",
                !V3Policy.isNewer("basura", "3.0")
                        && !V3Policy.isNewer(null, "3.0"));
        String releaseJson = "{\"tag_name\":\"v3.1\",\"assets\":[{"
                + "\"browser_download_url\":\"https://github.com/Edgarftnx00/"
                + "navblok/releases/download/v3.1/NavShieldPro.apk\"}]}";
        check("v3: lee tag del release",
                "v3.1".equals(V3Policy.releaseTag(releaseJson)));
        check("v3: lee APK del release solo de github.com",
                V3Policy.releaseApkUrl(releaseJson).endsWith("NavShieldPro.apk")
                        && V3Policy.releaseApkUrl(
                                "{\"browser_download_url\":\"https://malo.com/x.apk\"}")
                                == null);
        check("v3: JSON roto no crashea",
                V3Policy.releaseTag("{roto") == null
                        && V3Policy.releaseApkUrl(null) == null);
        // --- v3.3: botón de actualización visible y estados ---
        check("v3.3: con APK hay botón Descargar e instalar",
                V3Policy.updateUiState("v3.2", "3.1",
                        "https://github.com/Edgarftnx00/navblok/releases/"
                                + "download/v3.2/NavShieldPro.apk") == 1);
        check("v3.3: sin APK se abre página de descarga",
                V3Policy.updateUiState("v3.2", "3.1", "") == 2
                        && V3Policy.updateUiState("v3.2", "3.1",
                                "https://malo.com/x.apk") == 2);
        check("v3.3: misma versión no muestra botón",
                V3Policy.updateUiState("v3.3", "3.3",
                        "https://github.com/x/NavShieldPro.apk") == 0
                        && V3Policy.updateUiState(null, "3.3", null) == 0);
        check("v3.3: URL del release solo con tag válido",
                "https://github.com/Edgarftnx00/navblok/releases/tag/v3.2"
                        .equals(V3Policy.releasePageUrl("v3.2"))
                        && V3Policy.releasePageUrl("basura") == null
                        && V3Policy.releasePageUrl(null) == null);
        check("v3.3: progreso de descarga",
                V3Policy.downloadPercent(0, 1000) == 0
                        && V3Policy.downloadPercent(500, 1000) == 50
                        && V3Policy.downloadPercent(2000, 1000) == 100
                        && V3Policy.downloadPercent(10, 0) == -1);
        check("v3.3: 3.2 ya no avisa en 3.3 (sin aviso eterno)",
                !V3Policy.isNewer("v3.2", "3.3")
                        && V3Policy.isNewer("v3.4", "3.3"));
        check("v3: revisión automática máximo 1 vez al día",
                V3Policy.updateCheckDue(0, 1000)
                        && !V3Policy.updateCheckDue(1000, 1000 + 3600000)
                        && V3Policy.updateCheckDue(1000, 1000 + 86400000));

        // --- v3.0: DNS cifrado con respaldo ---
        check("v3: DoH Cloudflare/Google/Quad9",
                V3Policy.dohUrl(0).contains("1.1.1.1")
                        && V3Policy.dohUrl(1).contains("8.8.8.8")
                        && V3Policy.dohUrl(2).contains("9.9.9.9")
                        && V3Policy.dohUrl(99) == null);
        byte[] dohResp = NetPolicy.buildErrorResponse(q, 0);
        check("v3: respuesta DoH válida con mismo ID",
                V3Policy.validDnsResponse(dohResp, 0x1234));
        check("v3: respuesta DoH con otro ID se rechaza y cae a DNS normal",
                !V3Policy.validDnsResponse(dohResp, 0x9999)
                        && !V3Policy.validDnsResponse(new byte[3], 1)
                        && !V3Policy.validDnsResponse(null, 1));

        // --- v3.0: anti-phishing / anti-minería ---
        check("v3: seguridad bloquea phishing listado",
                V3Policy.shouldBlockSecurity(true, "banco-falso.example.com", true));
        check("v3: seguridad apagada no bloquea",
                !V3Policy.shouldBlockSecurity(false, "banco-falso.example.com", true));
        check("v3: bancos y redes protegidos nunca caen por seguridad",
                !V3Policy.shouldBlockSecurity(true, "bbva.mx", true)
                        && !V3Policy.shouldBlockSecurity(true, "www.banamex.com", true)
                        && !V3Policy.shouldBlockSecurity(true, "instagram.com", true)
                        && !V3Policy.shouldBlockSecurity(true, "web.whatsapp.com", true)
                        && !V3Policy.shouldBlockSecurity(true, "mercadolibre.com.mx", true));
        check("v3: parecido a banco no queda protegido por error",
                !V3Policy.isProtectedDomain("bbva-mx-seguro.example.com")
                        && V3Policy.shouldBlockSecurity(
                                true, "bbva-mx-seguro.example.com", true));
        if (args.length > 1) {
            Set<String> sec = new HashSet<>();
            for (String line : Files.readAllLines(Paths.get(args[1]))) {
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) sec.add(line);
            }
            check("v3: semilla de seguridad embebida real", sec.size() > 300);
            String[] mustPassSec = {"bbva.mx", "banamex.com", "banorte.com",
                    "instagram.com", "facebook.com", "whatsapp.com",
                    "tiktok.com", "google.com", "youtube.com", "github.com",
                    "mercadolibre.com.mx", "x.com"};
            boolean secClean = true;
            for (String good : mustPassSec) {
                if (BlockList.matchesSuffix(good, sec)
                        && V3Policy.shouldBlockSecurity(true, good, true)) {
                    secClean = false;
                }
            }
            check("v3: semilla no bloquea bancos ni redes", secClean);
        }

        // --- v3.0: favoritos e historial ---
        String fav = V3Policy.addEntry("", "Ejemplo", "https://ejemplo.com/", 100);
        fav = V3Policy.addEntry(fav, "Otro", "https://otro.com/pagina", 100);
        check("v3: favoritos reciente primero",
                V3Policy.parseEntries(fav).size() == 2
                        && V3Policy.parseEntries(fav).get(0)[1]
                                .equals("https://otro.com/pagina"));
        fav = V3Policy.addEntry(fav, "Ejemplo 2", "https://ejemplo.com/", 100);
        check("v3: favorito duplicado no se repite",
                V3Policy.parseEntries(fav).size() == 2
                        && V3Policy.parseEntries(fav).get(0)[0].equals("Ejemplo 2"));
        check("v3: quitar favorito",
                V3Policy.parseEntries(
                        V3Policy.removeEntry(fav, "https://ejemplo.com/")).size() == 1);
        check("v3: historial recorta al máximo",
                V3Policy.parseEntries(V3Policy.addEntry(
                        "A\thttps://a.com\nB\thttps://b.com",
                        "C", "https://c.com", 2)).size() == 2);
        check("v3: líneas corruptas de historial se ignoran",
                V3Policy.parseEntries("basura\nX\tno-es-url\nY\thttps://y.com")
                        .size() == 1);
        check("v3: modo privado no guarda historial",
                !V3Policy.shouldRecordHistory(true, "https://ejemplo.com")
                        && V3Policy.shouldRecordHistory(false, "https://ejemplo.com")
                        && !V3Policy.shouldRecordHistory(false, "about:blank"));
        check("v3: título con saltos no rompe el guardado",
                V3Policy.parseEntries(V3Policy.addEntry(
                        "", "Hola\nmundo\tx", "https://ejemplo.com", 10)).size() == 1);

        // --- REGRESIÓN Edgar: que no quite el internet ---
        check("regresión: apagar datos (sin red) responde error rápido, no cuelga",
                NetPolicy.buildErrorResponse(q, 2).length >= 12);
        check("regresión: encender datos / WiFi->datos reconstruye túnel",
                NetPolicy.shouldRebuildTunnel(true, 10, 20)
                        && NetPolicy.shouldRebuildTunnel(true, 20, 10));
        check("regresión: fail-open con respaldos DNS si el elegido cae",
                NetPolicy.upstreamOrder(new String[]{"1.1.1.1"},
                        new String[]{"8.8.8.8", "9.9.9.9"}).size() == 3);
        check("regresión: DNS privado Automático NO avisa, hostname sí",
                !NetPolicy.shouldWarnPrivateDns("opportunistic", null)
                        && NetPolicy.shouldWarnPrivateDns("hostname", "dns.x.com"));
        check("regresión: pausa vigente no se pierde y vencida reanuda",
                NetPolicy.restoreAction(NetPolicy.DESIRED_PAUSED, 9000, 1000)
                        == NetPolicy.DESIRED_PAUSED
                        && NetPolicy.restoreAction(NetPolicy.DESIRED_PAUSED, 500, 1000)
                        == NetPolicy.DESIRED_ON);
        check("regresión: apagado limpio no se reenciende solo",
                NetPolicy.restoreAction(NetPolicy.DESIRED_OFF, 0, 1000)
                        == NetPolicy.DESIRED_OFF);
        check("regresión: contador/NXDOMAIN conserva ID de la consulta",
                nx[0] == 0x12 && nx[1] == 0x34);
        check("regresión: navegador no bloquea página principal",
                !NetPolicy.shouldBlockBrowserRequest(
                        "https://ejemplo.com", true, true));
        check("regresión: descargar/compartir sigue solo directo público",
                NetPolicy.downloadDecision("https://cdn.ejemplo.com/v.mp4")
                        == NetPolicy.DOWNLOAD_DIRECT
                        && NetPolicy.downloadDecision(
                                "https://www.tiktok.com/@x/video/1")
                        == NetPolicy.DOWNLOAD_SOCIAL);
        check("regresión: modo privado no guarda y limpia al salir",
                !NetPolicy.browserSavesData(true)
                        && NetPolicy.clearBrowserDataOnExit(true)
                        && NetPolicy.browserSavesData(false));

        // --- v3.1: anti-salto DoH de Chrome (prueba 6% de Edgar) ---
        check("v3.1: dns.google es endpoint DoH",
                NetPolicy.isDohDomain("dns.google"));
        check("v3.1: mozilla/chrome.cloudflare-dns.com caen por sufijo",
                NetPolicy.isDohDomain("mozilla.cloudflare-dns.com")
                        && NetPolicy.isDohDomain("chrome.cloudflare-dns.com"));
        check("v3.1: quad9/opendns/nextdns DoH detectados",
                NetPolicy.isDohDomain("dns.quad9.net")
                        && NetPolicy.isDohDomain("doh.opendns.com")
                        && NetPolicy.isDohDomain("dns.nextdns.io"));
        check("v3.1: servicios raíz NO se bloquean",
                !NetPolicy.isDohDomain("google.com")
                        && !NetPolicy.isDohDomain("www.google.com")
                        && !NetPolicy.isDohDomain("cloudflare.com")
                        && !NetPolicy.isDohDomain("quad9.net")
                        && !NetPolicy.isDohDomain("opendns.com")
                        && !NetPolicy.isDohDomain("nextdns.io")
                        && !NetPolicy.isDohDomain("whatsapp.net")
                        && !NetPolicy.isDohDomain("bbva.mx"));
        check("v3.1: anti-salto respeta interruptor y lista blanca",
                NetPolicy.shouldBlockDohBypass(true, "dns.google", false)
                        && !NetPolicy.shouldBlockDohBypass(false, "dns.google", false)
                        && !NetPolicy.shouldBlockDohBypass(true, "dns.google", true));
        check("v3.1: navegador intercepta subrecurso DoH, no página principal",
                NetPolicy.shouldBlockBrowserRequest(
                        "https://dns.google/dns-query", false, true)
                        && !NetPolicy.shouldBlockBrowserRequest(
                                "https://dns.google/", true, true));

        // --- v3.2: anti-salto por IP + regresión lista 97% ---
        check("v3.2: IPs DoH conocidas detectadas v4/v6",
                NetPolicy.isDohIp("8.8.8.8") && NetPolicy.isDohIp("1.1.1.1")
                        && NetPolicy.isDohIp("208.67.222.222")
                        && NetPolicy.isDohIp("2620:fe::fe")
                        && NetPolicy.isDohIp("2620:00fe:0000:0000:0000:0000:0000:00fe"));
        check("v3.2: RST solo 443 a IP DoH con anti-salto, nunca general",
                NetPolicy.shouldRstTcp("8.8.8.8", 443, true)
                        && !NetPolicy.shouldRstTcp("8.8.8.8", 443, false)
                        && !NetPolicy.shouldRstTcp("142.250.80.46", 443, true)
                        && !NetPolicy.shouldRstTcp("8.8.8.8", 80, true));
        check("v3.2: UDP 443 DoH se descarta, DNS 53 protegido no se corta",
                NetPolicy.shouldDropUdp443("1.1.1.1", 443, true)
                        && !NetPolicy.shouldDropUdp443("1.1.1.1", 53, true)
                        && !NetPolicy.shouldDropUdp443("1.1.1.1", 443, false));
        check("v3.2: lista actualizada chica no reemplaza embebida 97%",
                !NetPolicy.updatedListUsable(2000, 114937)
                        && !NetPolicy.updatedListUsable(49999, 114937)
                        && NetPolicy.updatedListUsable(113322, 114937));
        check("v3.2: regresión internet/fail-open/cambio red/pausa",
                NetPolicy.buildErrorResponse(nx, 2).length >= 12
                        && NetPolicy.shouldRebuildTunnel(true, 1, 2)
                        && !NetPolicy.shouldRebuildTunnel(true, 2, 2)
                        && NetPolicy.restoreAction(NetPolicy.DESIRED_PAUSED,
                                9000, 1000) == NetPolicy.DESIRED_PAUSED);


        // --- v3.4: aprendizaje local seguro ---
        check("v3.4: subdominio obvio es fuerte",
                LearnPolicy.score("adserver.ejemplo-ads.com") == 2
                        && LearnPolicy.score("popunder.red-rara.net") == 2);
        check("v3.4: analytics repetido es candidato, no auto",
                LearnPolicy.isCandidate("analytics.sitio.com", 3)
                        && !LearnPolicy.shouldAutoBlock("analytics.sitio.com", 99));
        check("v3.4: auto solo obvio y 5+ veces",
                LearnPolicy.shouldAutoBlock("adserver.red-rara.com", 5)
                        && !LearnPolicy.shouldAutoBlock("adserver.red-rara.com", 4));
        // v4.1: el núcleo protegido nunca se aprende; su rastreo sí
        // puede ser candidato (casos nuevos al final).
        check("v3.4/v4.1: nunca raíces ni núcleo protegido",
                LearnPolicy.score("ejemplo.com") == 0
                        && LearnPolicy.score("www.google.com") == 0
                        && LearnPolicy.score("api.draftea.mx") == 0
                        && LearnPolicy.score("metrics.data.hicloud.com") == 0
                        && LearnPolicy.score("banner.gob.mx") == 0);
        check("v3.4: dominio normal no es candidato",
                LearnPolicy.score("www.noticias.com.mx") == 0
                        && LearnPolicy.score("api.clima.com") == 0
                        && LearnPolicy.score("correo.universidad.edu.mx") == 0);
        check("v3.4: lista externa no tumba raíces protegidas",
                LearnPolicy.breaksProtectedRoot("google.com")
                        && LearnPolicy.breaksProtectedRoot("com.mx")
                        && LearnPolicy.breaksProtectedRoot("bbva.mx")
                        && !LearnPolicy.breaksProtectedRoot("ads.doubleclick.net")
                        && !LearnPolicy.breaksProtectedRoot("metrics.data.hicloud.com"));
        check("v3.4: falsos positivos amplios protegidos",
                !LearnPolicy.breaksProtectedRoot("telemetry.ejemplo.com")
                        && V3Policy.isProtectedDomain("open.spotify.com")
                        && V3Policy.isProtectedDomain("www.youtube.com")
                        && V3Policy.isProtectedDomain("web.whatsapp.com")
                        && V3Policy.isProtectedDomain("www.banorte.com")
                        && V3Policy.isProtectedDomain("www.gob.mx")
                        && V3Policy.isProtectedDomain("www.honor.com"));


        // --- v3.4 fail-open absoluto (reporte: sin internet otra vez) ---
        check("v3.4: TCP al DNS falso se rechaza rápido, no cuelga",
                NetPolicy.shouldRstTcp("10.0.0.1", 53, true)
                        && NetPolicy.shouldRstTcp("10.0.0.1", 853, true)
                        && NetPolicy.shouldRstTcp("fd00::1", 853, false));
        check("v3.4: TCP normal jamás se corta",
                !NetPolicy.shouldRstTcp("142.250.80.46", 443, true)
                        && !NetPolicy.shouldRstTcp("142.250.80.46", 53, true)
                        && !NetPolicy.shouldRstTcp("10.0.0.2", 443, true));
        check("v3.4: salud DNS por tiempo sostenido (v3.7)",
                NetPolicy.dnsHealthAction(1000, 1000 + 29000, false, true) == 0
                && NetPolicy.dnsHealthAction(1000, 1000 + 30000, false, true) == 1
                && NetPolicy.dnsHealthAction(1000, 1000 + 45000, true, true) == 0
                && NetPolicy.dnsHealthAction(1000, 1000 + 60000, true, true) == 2);

        // --- v3.5: anuncios rapidísimos solo en navegador ---
        String fastOn = BrowserAddons.fastAdsScript(true);
        check("v3.5: detecta anuncio por marcas visibles",
                fastOn.contains("ad-showing")
                        && fastOn.contains(".ytp-ad-player-overlay")
                        && fastOn.contains("adForVideo(v)"));
        check("v3.5: silencia y acelera solo con anuncio activo",
                fastOn.contains("vr.width<=0||vr.height<=0||!adForVideo(v)")
                        && fastOn.contains("v.muted=true")
                        && fastOn.contains("v.playbackRate=8"));
        check("v3.5: pulsa Saltar solo visible y habilitado",
                fastOn.contains(".ytp-skip-ad-button")
                        && fastOn.contains("clickSkipIn(root)")
                        && fastOn.contains("visible(btns[i])&&!btns[i].disabled")
                        && fastOn.contains("btns[i].click()"));
        check("v3.5: restaura velocidad volumen y silencio",
                fastOn.contains("__navblokOrig")
                        && fastOn.contains("v.playbackRate=v.__navblokOrig.rate")
                        && fastOn.contains("v.volume=v.__navblokOrig.volume")
                        && fastOn.contains("v.muted=v.__navblokOrig.muted"));
        check("v3.5: vigilante idempotente y reversible al apagar",
                fastOn.contains("window.__navblokFastAds={timer:timer")
                        && fastOn.contains("setInterval(tick,350)")
                        && BrowserAddons.fastAdsScript(false)
                                .contains("clearInterval")
                        && BrowserAddons.fastAdsScript(false)
                                .contains("restoreAll()"));
        check("v3.5: se aplica al cargar y script protegido",
                BrowserAddons.applyOnLoadScript(false, false, true)
                        .contains("__navblokFastAds")
                        && !BrowserAddons.applyOnLoadScript(false, false, false)
                                .contains("setInterval(tick,350)")
                        && fastOn.contains("try{")
                        && fastOn.contains("catch(e)"));

        // --- v3.6: bloqueo máximo sin romper raíces ni internet ---
        String gaps36 = BrowserAddons.hideAdGapsScript(true);
        check("v3.6: cosméticos seguros ampliados",
                gaps36.contains("ad-container")
                        && gaps36.contains("data-google-query-id")
                        && gaps36.contains("amazon-adsystem.com")
                        && gaps36.contains("taboola.com")
                        && !gaps36.contains("[class*='ad']")
                        && BrowserAddons.hideAdGapsScript(false)
                                .contains("old.remove()"));
        check("v3.6: raíces protegidas no se rompen",
                LearnPolicy.breaksProtectedRoot("facebook.com")
                        && LearnPolicy.breaksProtectedRoot("google.com")
                        && !LearnPolicy.breaksProtectedRoot("ads.example.com"));

        // --- v3.6: casinos y apuestas ---
        // Semilla embebida en la lista propia: bloquea desde la
        // instalación; la lista grande Gambling se descarga al
        // actualizar. Draftea (app de Edgar) no va en la semilla.
        Set<String> ownList = new HashSet<>();
        for (String path : new String[]{"navblok-blocklist.txt",
                "assets/navblok-blocklist.txt"}) {
            try {
                for (String line : Files.readAllLines(Paths.get(path))) {
                    line = line.trim().toLowerCase();
                    if (!line.isEmpty() && !line.startsWith("#")) {
                        ownList.add(line);
                    }
                }
            } catch (Exception ignored) {}
        }
        check("v3.6 casino: semilla embebida presente",
                ownList.contains("caliente.mx")
                        && ownList.contains("codere.mx")
                        && ownList.contains("bet365.com")
                        && ownList.contains("1xbet.com")
                        && ownList.contains("stake.com"));
        check("v3.6 casino: bloqueo por sufijo de subdominios",
                BlockList.matchesSuffix("ads.bet365.com", ownList)
                        && BlockList.matchesSuffix("m.caliente.mx", ownList)
                        && !BlockList.matchesSuffix("ejemplo.com", ownList));
        check("v3.8: núcleo Draftea abre, sus anuncios caen en lista",
                !ownList.contains("draftea.mx")
                        && !ownList.contains("draftea.com")
                        && BlockList.matchesSuffix("ads.draftea.mx", ownList)
                        && BlockList.matchesSuffix("tracking.draftea.com", ownList)
                        && ownList.contains("applovin.com")
                        && ownList.contains("doubleclick.net"));
        boolean seedBreaksProtected = false;
        for (String d : ownList) {
            if (LearnPolicy.breaksProtectedRoot(d)) seedBreaksProtected = true;
        }
        check("v3.6 casino: semilla no rompe raíces protegidas",
                !seedBreaksProtected
                        && !V3Policy.isProtectedDomain("bet365.com"));

        // --- v3.7: errores de la auditoría + apagado automático ---
        check("v3.7: ráfaga con señal débil ya no apaga solo",
                NetPolicy.dnsHealthAction(5000, 5000 + 5000, false, true) == 0
                && NetPolicy.dnsHealthAction(5000, 5000 + 15000, false, true) == 0);
        check("v3.7: sin red no se apaga por salud DNS (vuelve solo)",
                NetPolicy.dnsHealthAction(1000, 1000 + 300000, true, false) == 0
                && NetPolicy.dnsHealthAction(0, 999999, false, true) == 0);
        check("v3.8: núcleo Draftea protegido (abre sin anuncios)",
                V3Policy.isProtectedDomain("draftea.mx")
                && V3Policy.isProtectedDomain("www.draftea.mx")
                && V3Policy.isProtectedDomain("api.draftea.com")
                && V3Policy.isProtectedDomain("draftea.me")
                && LearnPolicy.breaksProtectedRoot("draftea.mx"));
        check("v3.7: raíces/CDN que faltaban protegidas",
                V3Policy.isProtectedDomain("rr1.googlevideo.com")
                && V3Policy.isProtectedDomain("scontent.cdninstagram.com")
                && V3Policy.isProtectedDomain("www.google.com.mx")
                && V3Policy.isProtectedDomain("www.bbva.com")
                && V3Policy.isProtectedDomain("www.banorte.com.mx")
                && !V3Policy.isProtectedDomain("bet365.com"));
        check("v3.7: actualización parcial no encoge lista buena",
                !NetPolicy.shouldAcceptUpdatedList(true, 200000, 645852, 1, 3)
                && !NetPolicy.shouldAcceptUpdatedList(true, 400000, 645852, 3, 3)
                && NetPolicy.shouldAcceptUpdatedList(true, 600000, 645852, 2, 3)
                && NetPolicy.shouldAcceptUpdatedList(true, 645852, 645852, 3, 3));
        check("v3.7: primera vez y cambio de modo sí aceptan",
                NetPolicy.shouldAcceptUpdatedList(true, 500000, 0, 3, 3)
                && NetPolicy.shouldAcceptUpdatedList(false, 120000, 0, 1, 1)
                && !NetPolicy.shouldAcceptUpdatedList(false, 40000, 0, 1, 1));
        check("v3.7: pausa también pausa el navegador",
                !NetPolicy.shouldBlockBrowserRequest(
                        "https://doubleclick.net/ad.js", false, true, true, false)
                && !NetPolicy.shouldBlockBrowserRequest(
                        "https://bet365.com/", true, true, true, true));
        check("v3.7: casino principal bloqueado, sitio normal no",
                NetPolicy.shouldBlockBrowserRequest(
                        "https://www.bet365.com/", true, true, false, true)
                && !NetPolicy.shouldBlockBrowserRequest(
                        "https://ejemplo.com/", true, true, false, false)
                && NetPolicy.shouldBlockBrowserRequest(
                        "https://doubleclick.net/ad.js", false, true, false, false));
        // Registro persistente: ida y vuelta del texto guardado.
        java.util.List<QueryLog.Entry> sample = QueryLog.decode(
                "18:20:01|1|ads.ejemplo.com\n18:19:55|0|ejemplo.com\nbasura");
        check("v3.7: registro se guarda y se lee sin perder entradas",
                sample.size() == 2
                && sample.get(0).blocked
                && "ads.ejemplo.com".equals(sample.get(0).domain)
                && !sample.get(1).blocked
                && QueryLog.decode(QueryLog.encode(sample)).size() == 2);
        check("v3.7: rapidísimos sin atajo global de página",
                !fastOn.contains("globalAd")
                && fastOn.contains("adForVideo(v)")
                && fastOn.contains("getBoundingClientRect"));
        // Semilla de casinos embebida para el navegador.
        Set<String> casinoSeed = new HashSet<>();
        try {
            for (String line : Files.readAllLines(
                    Paths.get("assets/casino-blocklist.txt"))) {
                line = line.trim().toLowerCase();
                if (!line.isEmpty() && !line.startsWith("#")) casinoSeed.add(line);
            }
        } catch (Exception ignored) {}
        check("v3.7: semilla casino navegador sin Draftea",
                casinoSeed.contains("bet365.com")
                && casinoSeed.contains("caliente.mx")
                && !BlockList.matchesSuffix("draftea.mx", casinoSeed)
                && !BlockList.matchesSuffix("www.draftea.mx", casinoSeed));

        // --- v3.8: anuncios de Draftea fuera, Draftea abre ---
        check("v3.8: subdominios de anuncios de Draftea bloqueados",
                V3Policy.isDrafteaAdDomain("ads.draftea.mx")
                && V3Policy.isDrafteaAdDomain("tracking.draftea.com")
                && V3Policy.isDrafteaAdDomain("analytics.draftea.me")
                && V3Policy.isDrafteaAdDomain("ad-server.draftea.mx")
                && V3Policy.isDrafteaAdDomain("x.ads.draftea.mx"));
        check("v3.8: núcleo y servicios de Draftea no son anuncios",
                !V3Policy.isDrafteaAdDomain("draftea.mx")
                && !V3Policy.isDrafteaAdDomain("www.draftea.mx")
                && !V3Policy.isDrafteaAdDomain("api.draftea.com")
                && !V3Policy.isDrafteaAdDomain("app.draftea.mx")
                && !V3Policy.isDrafteaAdDomain("ads.ejemplo.com")
                && !V3Policy.isDrafteaAdDomain(null));
        check("v3.8: WhatsApp, bancos y Google siguen pasando",
                V3Policy.isProtectedDomain("web.whatsapp.com")
                && V3Policy.isProtectedDomain("www.bbva.mx")
                && V3Policy.isProtectedDomain("www.banorte.com")
                && V3Policy.isProtectedDomain("www.google.com")
                && !V3Policy.isDrafteaAdDomain("web.whatsapp.com"));
        check("v3.8: Draftea no es casino en el navegador (abre)",
                !BlockList.matchesSuffix("draftea.mx", casinoSeed)
                && !BlockList.matchesSuffix("www.draftea.mx", casinoSeed)
                && BlockList.matchesSuffix("www.caliente.mx", casinoSeed));

        // --- v3.9: cifras completas, nunca cortadas con elipsis ---
        // Ancho estimado en negrita: ~0.58 x tamaño por carácter.
        check("v3.9: 15,764 cabe completo en su columna",
                "15,764".length() * 0.58
                        * NumberFit.statTextSizeSp("15,764".length()) <= 96);
        check("v3.9: 100,000 cabe completo en su columna",
                "100,000".length() * 0.58
                        * NumberFit.statTextSizeSp("100,000".length()) <= 96);
        check("v3.9: 1,000,000 cabe completo en su columna",
                "1,000,000".length() * 0.58
                        * NumberFit.statTextSizeSp("1,000,000".length()) <= 96);
        check("v3.9: cifra chica se ve grande (301)",
                NumberFit.statTextSizeSp(3) >= 24
                && NumberFit.heroTextSizeSp(3) == 48);
        check("v3.9: héroe 100,000 y 1,000,000 caben en la tarjeta",
                "100,000".length() * 0.58
                        * NumberFit.heroTextSizeSp(7) <= 300
                && "1,000,000".length() * 0.58
                        * NumberFit.heroTextSizeSp(9) <= 300);
        check("v3.9: escudo navegador 15,764 y 100,000 caben",
                NumberFit.shieldTextSizeSp(8) <= 12
                && NumberFit.shieldTextSizeSp(10) <= 11);
        check("v3.9: a más dígitos, letra igual o menor (nunca mayor)",
                NumberFit.statTextSizeSp(3) >= NumberFit.statTextSizeSp(6)
                && NumberFit.statTextSizeSp(6) >= NumberFit.statTextSizeSp(7)
                && NumberFit.statTextSizeSp(7) >= NumberFit.statTextSizeSp(9)
                && NumberFit.heroTextSizeSp(5) >= NumberFit.heroTextSizeSp(9));


        // --- v4.0: 1, 4, 6, 7, 10 + interfaz nueva ---
        // 1. Avisos de cookies: esconde, no acepta por el usuario.
        String cookiesOn = BrowserAddons.cookieConsentScript(true);
        check("v4.0 cookies: esconde banners conocidos",
                cookiesOn.contains("onetrust-banner-sdk")
                && cookiesOn.contains("qc-cmp2-container")
                && cookiesOn.contains("CybotCookiebotDialog")
                && cookiesOn.contains("cookie-consent"));
        check("v4.0 cookies: detecta aviso flotante por texto",
                cookiesOn.contains("consentimiento")
                && cookiesOn.contains("aceptar")
                && cookiesOn.contains("position")
                && cookiesOn.contains("MutationObserver"));
        check("v4.0 cookies: nunca pulsa Aceptar",
                !cookiesOn.contains(".click()"));
        check("v4.0 cookies: apagar restaura lo escondido",
                BrowserAddons.cookieConsentScript(false).contains("restore")
                && BrowserAddons.cookieConsentScript(false)
                        .contains("old.remove()"));
        check("v4.0 cookies: va en los complementos al cargar",
                BrowserAddons.applyOnLoadScript(false, false, false, true)
                        .contains("navblok-cookies")
                && !BrowserAddons.applyOnLoadScript(false, false, false, false)
                        .contains("#onetrust-banner-sdk"));

        // 4. Tocar un dominio del Registro: bloquear/permitir.
        check("v4.0 dominio: permitido ofrece bloquear",
                DomainActionPolicy.offer(false, false)
                        == DomainActionPolicy.OFFER_BLOCK);
        check("v4.0 dominio: bloqueado ofrece permitir",
                DomainActionPolicy.offer(true, false)
                        == DomainActionPolicy.OFFER_ALLOW);
        check("v4.0 dominio: raíz protegida no se toca",
                DomainActionPolicy.offer(false, true)
                        == DomainActionPolicy.PROTECTED
                && DomainActionPolicy.stateLabel(false, true, false, false)
                        .contains("protegido"));
        check("v4.0 dominio: bloqueado por ti se puede deshacer/permitir",
                DomainActionPolicy.stateLabel(true, false, true, false)
                        .contains("Tú lo bloqueaste")
                && NetPolicy.shouldBlockBrowserRequest(
                        "https://ejemplo.com/", true, false, false, false, true)
                && !NetPolicy.shouldBlockBrowserRequest(
                        "https://ejemplo.com/", true, false, true, false, true));

        // 6. Datos y tiempo ahorrados (estimado honesto).
        check("v4.0 ahorro: cero bloqueos = cero",
                SavingsPolicy.estimatedBytes(0) == 0
                && "0 MB".equals(SavingsPolicy.formatData(0))
                && "0 min".equals(SavingsPolicy.formatTime(0)));
        check("v4.0 ahorro: 15,764 bloqueos estimado razonable",
                "462 MB".equals(SavingsPolicy.formatData(15764))
                && "1 h 6 min".equals(SavingsPolicy.formatTime(15764)));
        check("v4.0 ahorro: cifras grandes en GB y horas",
                SavingsPolicy.formatData(100000).endsWith("GB")
                && SavingsPolicy.formatTime(100000).contains("h")
                && SavingsPolicy.estimatedBytes(-5) == 0);

        // 7. Pestañas/pantalla completa/archivos: la decisión de
        // bloqueo sigue igual en cada pestaña y en pausa no bloquea.
        check("v4.0 pestañas: subrecurso bloqueado, principal no",
                NetPolicy.shouldBlockBrowserRequest(
                        "https://doubleclick.net/ad.js", false, true,
                        false, false, false)
                && !NetPolicy.shouldBlockBrowserRequest(
                        "https://ejemplo.com/", true, true,
                        false, false, false));

        // 10. Pausa desde la notificación.
        check("v4.0 notificación: botón Pausar 5 min / Reanudar",
                "Pausar 5 min".equals(NetPolicy.notificationPauseLabel(false))
                && "Reanudar".equals(NetPolicy.notificationPauseLabel(true))
                && NetPolicy.notificationPauseAction(false).endsWith(".PAUSE")
                && NetPolicy.notificationPauseAction(true).endsWith(".RESUME"));
        check("v4.0 notificación: minutos restantes de pausa",
                NetPolicy.pauseRemainingMinutes(1000 + 5 * 60000, 1000) == 5
                && NetPolicy.pauseRemainingMinutes(1000 + 30000, 1000) == 1
                && NetPolicy.pauseRemainingMinutes(1000, 2000) == 0);

        // Regresión: Draftea abre, casinos caen, raíces protegidas.
        check("v4.0 regresión: Draftea abre y sus anuncios caen",
                V3Policy.isProtectedDomain("www.draftea.mx")
                && V3Policy.isDrafteaAdDomain("ads.draftea.mx")
                && !V3Policy.isProtectedDomain("bet365.com")
                && V3Policy.isProtectedDomain("web.whatsapp.com"));


        // --- v4.1: candado de raíces vs subdominios de rastreo ---
        check("v4.1: rastreo bajo raíz protegida no queda protegido",
                !V3Policy.isProtectedDomain("ads.google.com")
                && !V3Policy.isProtectedDomain("analytics.google.com")
                && !V3Policy.isProtectedDomain("ads.youtube.com")
                && !V3Policy.isProtectedDomain("ads.tiktok.com")
                && V3Policy.isProtectedTrackingSubdomain("ads.google.com"));
        check("v4.1: núcleo de esas raíces sigue protegido",
                V3Policy.isProtectedDomain("google.com")
                && V3Policy.isProtectedDomain("www.google.com")
                && V3Policy.isProtectedDomain("www.youtube.com")
                && V3Policy.isProtectedDomain("www.tiktok.com")
                && V3Policy.isProtectedDomain("web.whatsapp.com")
                && V3Policy.isProtectedDomain("www.bbva.mx"));
        boolean allLabelsFall = true;
        for (String label : new String[]{"ads", "analytics", "tracking",
                "tracker", "metrics", "banner", "marketing", "telemetry",
                "collect", "events", "sdk", "adserver", "pixel"}) {
            if (V3Policy.isProtectedDomain(label + ".google.com")) {
                allLabelsFall = false;
            }
        }
        check("v4.1: todas las etiquetas de rastreo caen bajo google.com",
                allLabelsFall);
        check("v4.1: Draftea rastreo no obvio cae en sus 3 raíces",
                V3Policy.isDrafteaAdDomain("sdk.draftea.mx")
                && V3Policy.isDrafteaAdDomain("events.draftea.com")
                && V3Policy.isDrafteaAdDomain("collect.draftea.me")
                && V3Policy.isDrafteaAdDomain("telemetry.draftea.mx")
                && V3Policy.isDrafteaAdDomain("anuncios.draftea.mx")
                && !V3Policy.isProtectedDomain("sdk.draftea.mx"));
        check("v4.1: núcleo Draftea protegido y no es anuncio",
                V3Policy.isProtectedDomain("draftea.mx")
                && V3Policy.isProtectedDomain("www.draftea.mx")
                && V3Policy.isProtectedDomain("api.draftea.com")
                && V3Policy.isProtectedDomain("app.draftea.me")
                && !V3Policy.isDrafteaAdDomain("api.draftea.mx"));
        check("v4.1: raíces nuevas protegidas (bancos MX/iCloud/365/Twitch/Discord)",
                V3Policy.isProtectedDomain("www.banbajio.com.mx")
                && V3Policy.isProtectedDomain("www.inbursa.com")
                && V3Policy.isProtectedDomain("www.bancoazteca.com.mx")
                && V3Policy.isProtectedDomain("www.icloud.com")
                && V3Policy.isProtectedDomain("www.office365.com")
                && V3Policy.isProtectedDomain("empresa.sharepoint.com")
                && V3Policy.isProtectedDomain("www.twitch.tv")
                && V3Policy.isProtectedDomain("discord.com")
                && V3Policy.isProtectedDomain("www.reddit.com"));
        check("v4.1: rastreo bajo raíces nuevas tampoco se protege",
                !V3Policy.isProtectedDomain("ads.icloud.com")
                && !V3Policy.isProtectedDomain("analytics.twitch.tv")
                && !V3Policy.isProtectedDomain("sdk.discord.com")
                && !V3Policy.isProtectedDomain("events.reddit.com")
                && !V3Policy.isProtectedDomain("business-api.tiktok.com")
                && !V3Policy.isProtectedDomain("api-adservices.apple.com")
                && !V3Policy.isProtectedDomain(
                        "books-analytics-events.apple.com")
                && !V3Policy.isProtectedDomain("log.fc.yahoo.com")
                && !V3Policy.isProtectedDomain("udcm.yahoo.com"));
        check("v4.1: etiqueta de rastreo precisa (login/admin/api no)",
                V3Policy.isTrackingLabel("ads2")
                && V3Policy.isTrackingLabel("ad-server")
                && !V3Policy.isTrackingLabel("login")
                && !V3Policy.isTrackingLabel("admin")
                && !V3Policy.isTrackingLabel("api")
                && !V3Policy.isTrackingLabel("www"));
        check("v4.1: lista externa puede traer rastreo, no el núcleo",
                LearnPolicy.breaksProtectedRoot("google.com")
                && LearnPolicy.breaksProtectedRoot("www.google.com")
                && LearnPolicy.breaksProtectedRoot("api.draftea.mx")
                && !LearnPolicy.breaksProtectedRoot("ads.google.com")
                && !LearnPolicy.breaksProtectedRoot("sdk.draftea.mx")
                && !LearnPolicy.breaksProtectedRoot("analytics.twitch.tv"));
        check("v4.1: seguridad bloquea rastreo listado, no el núcleo",
                V3Policy.shouldBlockSecurity(true, "ads.google.com", true)
                && !V3Policy.shouldBlockSecurity(true, "www.google.com", true)
                && !V3Policy.shouldBlockSecurity(true, "api.draftea.mx", true));
        check("v4.1 dominio: rastreo bajo raíz se puede bloquear/permitir",
                DomainActionPolicy.offerForDomain("ads.google.com", false)
                        == DomainActionPolicy.OFFER_BLOCK
                && DomainActionPolicy.offerForDomain("ads.google.com", true)
                        == DomainActionPolicy.OFFER_ALLOW
                && DomainActionPolicy.offerForDomain("sdk.draftea.mx", false)
                        == DomainActionPolicy.OFFER_BLOCK);
        check("v4.1 dominio: núcleo protegido sigue intocable",
                DomainActionPolicy.offerForDomain("www.google.com", false)
                        == DomainActionPolicy.PROTECTED
                && DomainActionPolicy.offerForDomain("api.draftea.mx", false)
                        == DomainActionPolicy.PROTECTED
                && DomainActionPolicy.stateLabelForDomain(
                        "www.bbva.mx", false, false, false)
                        .contains("protegido")
                && DomainActionPolicy.stateLabelForDomain(
                        "ads.google.com", false, false, false)
                        .contains("subdominio de anuncios/rastreo"));
        check("v4.1 aprendizaje: rastreo bajo raíz es candidato",
                LearnPolicy.score("ads.google.com") == 1
                && LearnPolicy.score("analytics.spotify.com") == 1
                && LearnPolicy.score("tracking.bbva.mx") == 1
                && LearnPolicy.score("sdk.draftea.mx") == 1
                && LearnPolicy.isCandidate("ads.google.com", 3));
        check("v4.1 aprendizaje: ni núcleo ni ya bloqueados se aprenden",
                LearnPolicy.score("google.com") == 0
                && LearnPolicy.score("www.google.com") == 0
                && LearnPolicy.score("api.draftea.mx") == 0
                && LearnPolicy.score("ads.google.com", true) == 0
                && !LearnPolicy.isCandidate("ads.google.com", 99, true)
                && !LearnPolicy.shouldAutoBlock(
                        "adserver.ejemplo.com", 99, true));
        check("v4.1 aprendizaje: collect/events/sdk genéricos candidatos",
                LearnPolicy.score("collect.sitio.com") == 1
                && LearnPolicy.score("events.sitio.com") == 1
                && LearnPolicy.score("sdk.sitio.com") == 1
                && LearnPolicy.score("sitio.com.mx") == 0
                && LearnPolicy.score("ads.sitio.com.mx") == 1);

        // --- v4.1: cifras grandes completas y ahorro consistente ---
        check("v4.1: formato completo con comas",
                "1,000,000".equals(NumberFit.format(1000000))
                && "100,000,000".equals(NumberFit.format(100000000))
                && "0".equals(NumberFit.format(0)));
        check("v4.1: 1,000,000+ cabe completo en su columna",
                "1,000,000".length() * 0.58
                        * NumberFit.statTextSizeSp(9) <= 96
                && "100,000,000".length() * 0.58
                        * NumberFit.statTextSizeSp(11) <= 96
                && "10,000,000,000".length() * 0.58
                        * NumberFit.statTextSizeSp(13) <= 96
                && "1,000,000,000,000".length() * 0.58
                        * NumberFit.statTextSizeSp(15) <= 96);
        check("v4.1: 1,000,000+ cabe en héroe, escudo y widget",
                "1,000,000".length() * 0.58
                        * NumberFit.heroTextSizeSp(9) <= 300
                && "1,000,000,000,000".length() * 0.58
                        * NumberFit.heroTextSizeSp(15) <= 300
                && 12 * 0.58 * NumberFit.shieldTextSizeSp(12) <= 76
                && "1,000,000".length() * 0.58
                        * NumberFit.widgetTextSizeSp(9) <= 152
                && NumberFit.widgetTextSizeSp(3)
                        >= NumberFit.widgetTextSizeSp(9)
                && NumberFit.widgetTextSizeSp(9)
                        >= NumberFit.widgetTextSizeSp(15));
        check("v4.1 ahorro: 30 KB y 0.25 s por bloqueo, formato claro",
                SavingsPolicy.estimatedBytes(1) == 30L * 1024L
                && SavingsPolicy.estimatedSeconds(4) == 1
                && "30 KB".equals(SavingsPolicy.formatData(1))
                && "2.9 MB".equals(SavingsPolicy.formatData(100))
                && "<1 min".equals(SavingsPolicy.formatTime(1)));
        check("v4.1 ahorro: magnitudes grandes sin cortarse ni desbordar",
                "28.6 GB".equals(SavingsPolicy.formatData(1000000))
                && "2 d 21 h".equals(SavingsPolicy.formatTime(1000000))
                && SavingsPolicy.formatData(100000000L).endsWith("TB")
                && SavingsPolicy.estimatedBytes(Long.MAX_VALUE)
                        == Long.MAX_VALUE);

        // --- v4.1: actualización verificada antes del instalador ---
        check("v4.1: comparación de versiones numérica",
                V3Policy.isNewer("v4.10", "4.9")
                && V3Policy.isNewer("10.0", "9.9")
                && V3Policy.isNewer("v4.1", "4.0")
                && !V3Policy.isNewer("4.1", "4.1.0")
                && !V3Policy.isNewer("4.0", "4.1"));
        check("v4.1: descarga completa solo con tamaño exacto",
                V3Policy.downloadComplete(500000, 500000)
                && !V3Policy.downloadComplete(499999, 500000)
                && !V3Policy.downloadComplete(500001, 500000)
                && V3Policy.downloadComplete(500000, -1)
                && !V3Policy.downloadComplete(999, -1));
        check("v4.1: APK íntegro y más nuevo pasa al instalador",
                V3Policy.apkDownloadVerdict(500000, 500000,
                        "4.1", "4.0", true, true) == V3Policy.APK_OK);
        check("v4.1: APK truncado/corrupto/viejo/ajeno no se instala",
                V3Policy.apkDownloadVerdict(500000, 400000,
                        "4.1", "4.0", true, true) == V3Policy.APK_TRUNCATED
                && V3Policy.apkDownloadVerdict(500000, 500000,
                        null, "4.0", false, false) == V3Policy.APK_CORRUPT
                && V3Policy.apkDownloadVerdict(500000, 500000,
                        "4.0", "4.0", true, true) == V3Policy.APK_NOT_NEWER
                && V3Policy.apkDownloadVerdict(500000, 500000,
                        "9.9", "4.0", false, true)
                        == V3Policy.APK_WRONG_PACKAGE);
        check("v4.1 widget: refresco tras medianoche calculado por hora",
                V3Policy.msUntilMidnight(23, 59, 0, 0) == 60000
                && V3Policy.msUntilMidnight(0, 0, 0, 0) == 86400000
                && V3Policy.msUntilMidnight(12, 0, 0, 0) == 43200000);
        check("v4.1 regresión: bancos/redes protegidos, casinos no",
                V3Policy.isProtectedDomain("www.banamex.com")
                && V3Policy.isProtectedDomain("web.whatsapp.com")
                && V3Policy.isProtectedDomain("open.spotify.com")
                && !V3Policy.isProtectedDomain("bet365.com")
                && !V3Policy.isProtectedDomain("ads.doubleclick.net"));

        // --- v4.2: página de inicio del navegador ---
        String home = BrowserHomePolicy.homeHtml(15764, 301, 42, false, 0);
        check("v4.2 inicio: buscador grande con el elegido",
                home.contains("Busca o escribe un sitio")
                && home.contains("action='https://duckduckgo.com/'")
                && BrowserHomePolicy.homeHtml(0, 0, 0, false, 1)
                        .contains("action='https://www.google.com/search'")
                && BrowserHomePolicy.homeHtml(0, 0, 0, false, 99)
                        .contains("action='https://duckduckgo.com/'"));
        check("v4.2 inicio: sitios top completos y https",
                BrowserHomePolicy.TOP_SITES.length == 8
                && home.contains("Sitios top")
                && home.contains("https://www.youtube.com")
                && home.contains("https://www.facebook.com")
                && home.contains("https://www.instagram.com")
                && home.contains("https://es.wikipedia.org")
                && home.contains("https://www.tiktok.com")
                && home.contains("https://www.amazon.com.mx")
                && home.contains("https://www.temu.com")
                && home.contains("https://open.spotify.com"));
        check("v4.2 inicio: estadísticas reales sin cortarse",
                home.contains("Estadísticas de protección")
                && home.contains("15,764") && home.contains(">301<")
                && home.contains("462 MB") && home.contains("1 h 6 min")
                && home.contains(">42</b> bloqueados")
                && BrowserHomePolicy.homeHtml(1000000, 100000, 0, false, 0)
                        .contains("1,000,000"));
        check("v4.3 barra limpia: about:blank nunca se enseña",
                BrowserHomePolicy.displayUrl("about:blank").isEmpty()
                && BrowserHomePolicy.displayUrl(null).isEmpty()
                && BrowserHomePolicy.displayUrl("data:text/html,x")
                        .isEmpty()
                && BrowserHomePolicy.displayUrl(
                        "https://www.youtube.com").equals(
                        "https://www.youtube.com")
                && !home.contains("about:blank")
                && home.contains("padding:26px 18px 140px"));
        check("v4.2 inicio: privado avisa, normal no",
                BrowserHomePolicy.homeHtml(0, 0, 0, true, 0)
                        .contains("Incógnito")
                && !home.contains("Incógnito encendido"));
        check("v4.2 inicio: marca y crédito, sin marcas ajenas",
                home.contains("NavShield <b>Pro</b>")
                && home.contains("Edgar Giovani Escamilla (@_egxgio)"));

        check("v4.2 inicio: logo AD tachado negro/dorado",
                home.contains("aria-label='Logo NavShield Pro'")
                && home.contains("#E3AC2E") && home.contains("#0B0B0E"));

        // --- v4.2.1: logos en Sitios top y anclados con logo ---
        check("v4.2.1 sitios top: logo de cada sitio, sin letras",
                BrowserHomePolicy.SITE_LOGOS.length == 8
                && home.contains("aria-label='Logo YouTube'")
                && home.contains("aria-label='Logo Facebook'")
                && home.contains("aria-label='Logo Instagram'")
                && home.contains("aria-label='Logo Wikipedia'")
                && home.contains("aria-label='Logo TikTok'")
                && home.contains("aria-label='Logo Amazon'")
                && home.contains("aria-label='Logo Temu'")
                && home.contains("aria-label='Logo Spotify'")
                && !home.contains("<span class='tile'>Y</span>"));
        java.util.List<String[]> pinned = java.util.Arrays.asList(
                new String[]{"Ejemplo", "https://www.ejemplo.com/pagina"},
                new String[]{"<b>Raro</b>", "https://raro.mx/x?a=1&b=2"});
        String homePinned = BrowserHomePolicy.homeHtml(
                15764, 301, 42, false, 0, pinned);
        check("v4.2.1 anclados: logo de la página con letra de respaldo",
                homePinned.contains("Anclados")
                && homePinned.contains(
                        "src='https://www.ejemplo.com/favicon.ico'")
                && homePinned.contains("onerror='this.remove()'")
                && homePinned.contains(">E<img")
                && !home.contains("Anclados"));
        check("v4.2.1 anclados: título y enlace escapados",
                homePinned.contains("&lt;b&gt;Raro&lt;/b&gt;")
                && homePinned.contains("a=1&amp;b=2")
                && !homePinned.contains("<b>Raro</b>"));
        check("v4.2.1 favicon: solo http/https y dominio propio",
                BrowserHomePolicy.faviconUrl("https://sub.sitio.mx/a/b")
                        .equals("https://sub.sitio.mx/favicon.ico")
                && BrowserHomePolicy.faviconUrl("http://sitio.mx")
                        .isEmpty()
                && BrowserHomePolicy.faviconUrl("javascript:alert(1)")
                        .isEmpty()
                && BrowserHomePolicy.faviconUrl(null).isEmpty()
                && BrowserHomePolicy.fallbackLetter("", "https://www.marca.com")
                        .equals("M")
                && BrowserHomePolicy.fallbackLetter("  tiktok", null)
                        .equals("T"));

        // --- v4.3: video flotante, segundo plano, bloqueo fuerte ---
        check("v4.3 PiP: solo con video sonando en el navegador",
                VideoPolicy.shouldEnterPip(true, true, true, 34)
                && !VideoPolicy.shouldEnterPip(true, true, false, 34)
                && !VideoPolicy.shouldEnterPip(true, false, true, 34)
                && !VideoPolicy.shouldEnterPip(false, true, true, 34)
                && !VideoPolicy.shouldEnterPip(true, true, true, 25));
        check("v4.3 segundo plano: solo si suena y está encendido",
                VideoPolicy.shouldKeepPlayingInBackground(true, true)
                && !VideoPolicy.shouldKeepPlayingInBackground(true, false)
                && !VideoPolicy.shouldKeepPlayingInBackground(false, true));
        check("v4.3 PiP: aspecto 16:9, vertical y recorte Android",
                Math.abs(VideoPolicy.pipAspectRatio(1920, 1080) - 16f / 9f) < 0.01f
                && Math.abs(VideoPolicy.pipAspectRatio(0, 0) - 16f / 9f) < 0.01f
                && VideoPolicy.pipAspectRatio(100, 1000) >= 1f / 2.39f - 0.001f
                && VideoPolicy.pipAspectRatio(4000, 100) <= 2.39f + 0.001f
                && VideoPolicy.pipAspectParts(1920, 1080)[0] == 178);
        String strongOn = BrowserAddons.strongAdsScript(true);
        check("v4.3 bloqueo fuerte: retira iframes de anuncios",
                strongOn.contains("doubleclick")
                && strongOn.contains("fr[i].remove()")
                && strongOn.contains("MutationObserver"));
        check("v4.3 bloqueo fuerte: popunder sin toque no abre",
                strongOn.contains("window.open=function()")
                && strongOn.contains("lastTap") && strongOn.contains("userActivation")
                && strongOn.contains("return null"));
        check("v4.3 bloqueo fuerte: apagar restaura window.open",
                BrowserAddons.strongAdsScript(false)
                        .contains("window.open=st.origOpen")
                && BrowserAddons.applyOnLoadScript(
                        false, false, false, false, true)
                        .contains("__navblokStrongAds")
                && !BrowserAddons.applyOnLoadScript(
                        false, false, false, false, false)
                        .contains("lastTap"));
        check("v4.3 cosmético: reproductor y redes, sin comodín amplio",
                BrowserAddons.hideAdGapsScript(true)
                        .contains("ytp-ad-overlay-container")
                && BrowserAddons.hideAdGapsScript(true)
                        .contains("ytd-ad-slot-renderer")
                && !BrowserAddons.hideAdGapsScript(true)
                        .contains("[class*='ad']"));
        check("v4.3 anuncios rapidísimos: cierra superpuestos",
                BrowserAddons.fastAdsScript(true)
                        .contains("ytp-ad-overlay-close-button"));
        check("v4.3 rutas de anuncio caen, video y principal no",
                NetPolicy.isAdUrlPath(
                        "https://sitio.mx/pagead/js/adsbygoogle.js")
                && NetPolicy.isAdUrlPath(
                        "https://googleads.g.doubleclick.net/pagead/id")
                && !NetPolicy.isAdUrlPath(
                        "https://rr1.googlevideo.com/videoplayback?id=1")
                && !NetPolicy.isAdUrlPath("https://sitio.mx/noticias/ads")
                && NetPolicy.shouldBlockBrowserRequest(
                        "https://sitio.mx/pagead/x.js",
                        false, false, false, false, false)
                && !NetPolicy.shouldBlockBrowserRequest(
                        "https://sitio.mx/pagead/x.js",
                        true, false, false, false, false)
                && !NetPolicy.shouldBlockBrowserRequest(
                        "https://sitio.mx/pagead/x.js",
                        false, false, true, false, false));
        check("v4.3 vigilante de video avisa al puente",
                BrowserAddons.videoWatcherScript()
                        .contains("NavShieldVideo.onVideoState")
                && BrowserAddons.videoWatcherScript()
                        .contains("videoWidth"));
        check("v4.3 segundo plano: armado temprano y reversible",
                BrowserAddons.backgroundPlayScript(true)
                        .contains("__navblokBgArmed=true")
                && BrowserAddons.backgroundPlayScript(true)
                        .contains("visibilityState")
                && BrowserAddons.backgroundPlayScript(false)
                        .contains("__navblokBgArmed=false")
                && BrowserAddons.backgroundPlayScript(false, true)
                        .contains("__navblokBgPlay")
                && !BrowserAddons.backgroundPlayScript(false, true)
                        .contains("__navblokBgArmed=true")
                && BrowserAddons.backgroundPlayScript(true)
                        .contains("v.play()")
                && BrowserAddons.backgroundPlayScript(true)
                        .contains("HTMLMediaElement.prototype.pause"));
        check("v4.3 PiP automático solo con video, navegador y permiso",
                VideoPolicy.shouldAutoEnterPip(true, true, true, 34, true)
                && !VideoPolicy.shouldAutoEnterPip(true, true, true, 34, false)
                && !VideoPolicy.shouldAutoEnterPip(true, false, true, 34, true)
                && !VideoPolicy.shouldAutoEnterPip(true, true, false, 34, true)
                && !VideoPolicy.shouldAutoEnterPip(false, true, true, 34, true)
                && !VideoPolicy.shouldAutoEnterPip(true, true, true, 30, true));
        check("v4.3 servicio arranca al sonar, no al salir",
                VideoPolicy.shouldStartMediaService(true, true)
                && !VideoPolicy.shouldStartMediaService(true, false)
                && !VideoPolicy.shouldStartMediaService(false, true));
        String prune = BrowserAddons.playerAdsScript(true);
        check("v4.3 anuncios del reproductor: limpia datos, no el video",
                prune.contains("adPlacements")
                && prune.contains("playerAds")
                && prune.contains("adSlots")
                && prune.contains("ytInitialPlayerResponse")
                && prune.contains("youtubei")
                && !prune.contains("delete o[streamingData]")
                && BrowserAddons.playerAdsScript(false)
                        .contains("__navblokPruneOff=true")
                && BrowserAddons.earlyScript(true).contains("adPlacements")
                && BrowserAddons.earlyScript(true)
                        .contains("__navblokBgPlay")
                && BrowserAddons.earlyScript(true)
                        .contains("NavShieldVideo.onVideoState"));
        check("v4.3 rutas de anuncio del reproductor caen, video no",
                NetPolicy.isAdUrlPath(
                        "https://www.youtube.com/api/stats/ads?x=1")
                && NetPolicy.isAdUrlPath(
                        "https://www.youtube.com/get_midroll_info")
                && NetPolicy.isAdUrlPath(
                        "https://googleads.g.doubleclick.net/pagead/id")
                && !NetPolicy.isAdUrlPath(
                        "https://www.youtube.com/youtubei/v1/player?key=1")
                && !NetPolicy.isAdUrlPath(
                        "https://rr2.googlevideo.com/videoplayback?expire=1")
                && !NetPolicy.shouldBlockBrowserRequest(
                        "https://www.youtube.com/api/stats/ads",
                        true, false, false, false, false)
                && !NetPolicy.shouldBlockBrowserRequest(
                        "https://www.youtube.com/api/stats/ads",
                        false, false, true, false, false));
        check("v4.3 Saltar por texto y compañero Patrocinado fuera",
BrowserAddons.fastAdsScript(true)
                        .contains("button[aria-label*=Saltar]")
                && BrowserAddons.fastAdsScript(true)
                        .contains("ytm-companion-ad-renderer")
                && BrowserAddons.strongAdsScript(true)
                        .contains("ytm-promoted-video-renderer")
                && BrowserAddons.hideAdGapsScript(true)
                        .contains(".ytp-ad-module"));
        check("v4.3 vigilante escucha play/pause al instante",
                BrowserAddons.videoWatcherScript().contains("'play'")
                && BrowserAddons.videoWatcherScript()
                        .contains("__navblokLastPlaying")
                && BrowserAddons.videoWatcherScript()
                        .contains("readyState>=2"));

        // --- Testeo duro 2026-12-26 (ataques) ---
        byte[] query = dnsQuery("banco.ejemplo.mx", 0x1234);
        byte[] goodResp = query.clone();
        goodResp[2] = (byte) 0x81; goodResp[3] = (byte) 0x80;
        byte[] wrongName = dnsQuery("malo.ejemplo.mx", 0x1234);
        wrongName[2] = (byte) 0x81; wrongName[3] = (byte) 0x80;
        byte[] wrongId = goodResp.clone(); wrongId[1] = 0x35;
        check("ataque DNS: respuesta de otra pregunta no entra",
                NetPolicy.dnsResponseMatchesQuery(query, goodResp)
                && !NetPolicy.dnsResponseMatchesQuery(query, wrongName)
                && !NetPolicy.dnsResponseMatchesQuery(query, wrongId)
                && !NetPolicy.dnsResponseMatchesQuery(query, query));
        byte[] respAsQuery = goodResp.clone();
        check("ataque DNS: respuesta metida al túnel no es consulta",
                NetPolicy.isValidDnsQuery(query)
                && !NetPolicy.isValidDnsQuery(respAsQuery)
                && !NetPolicy.isValidDnsQuery(new byte[20]));
        check("ataque DNS: nombre con caracteres raros se rechaza",
                AdBlockVpnService.parseQuestionName(
                        dnsQuery("a|b=c,ejemplo.com", 7)) == null
                && AdBlockVpnService.parseQuestionName(
                        dnsQuery("ads.ejemplo.com", 7)) != null);
        check("ataque navegador: esquemas peligrosos frenados",
                NetPolicy.externalSchemeAllowed("tel")
                && NetPolicy.externalSchemeAllowed("mailto")
                && !NetPolicy.externalSchemeAllowed("intent")
                && !NetPolicy.externalSchemeAllowed("file")
                && !NetPolicy.externalSchemeAllowed("content")
                && !NetPolicy.externalSchemeAllowed("javascript")
                && !NetPolicy.externalSchemeAllowed(null));
        check("ataque descarga: nombre sin rutas",
                NetPolicy.safeDownloadFileName("../../etc/passwd")
                        .equals("passwd")
                && NetPolicy.safeDownloadFileName("..\\..\\evil.apk")
                        .equals("evil.apk")
                && NetPolicy.safeDownloadFileName("")
                        .equals("navshield-descarga")
                && NetPolicy.safeDownloadFileName("foto final (1).jpg")
                        .equals("foto-final-1-.jpg"));
        check("dominio normalize estricto y punycode",
                Prefs.normalize("ejemplo.com:8080").equals("ejemplo.com")
                && Prefs.normalize("a..b.com") == null
                && Prefs.normalize("-malo.com") == null
                && Prefs.normalize("banco@evil.com") == null
                && Prefs.normalize("niño.mx") != null
                && Prefs.normalize("niño.mx").startsWith("xn--"));
        check("ruta anuncio: mención en URL no bloquea, host real sí",
                !NetPolicy.isAdUrlPath(
                        "https://noticias.mx/nota?u=doubleclick.net")
                && NetPolicy.isAdUrlPath(
                        "https://googleads.g.doubleclick.net/pagead/id")
                && NetPolicy.isAdUrlPath(
                        "https://evilgooglevideo.com/pagead/x")
                && !NetPolicy.isAdUrlPath(
                        "https://rr1.googlevideo.com/pagead/x"));
        check("release URL sin rutas inyectadas",
                V3Policy.releasePageUrl("v4.3/../../evil")
                        .endsWith("/tag/v4.3")
                && V3Policy.releasePageUrl("basura") == null);
        check("scripts JS con freno de batería",
                BrowserAddons.strongAdsScript(true)
                        .contains("now-lastSweep<700")
                && BrowserAddons.fastAdsScript(true)
                        .contains("if(!videos.length)return;"));


        // --- Ideas elegidas v4.3: historial, incógnito, DoH ---
        java.util.List<String[]> hist = V3Policy.parseEntries(
                "Banco\t https://bbva.mx\n".replace(" ", "")
                + "Música\thttps://spotify.com\n"
                + "Noticias\thttps://noticias.mx");
        check("historial: buscador con acentos y borrado uno por uno",
                FeaturePolicy.filterEntries(hist, "musica").size() == 1
                && FeaturePolicy.filterEntries(hist, "bbva").size() == 1
                && FeaturePolicy.filterEntries(hist, "").size() == 3
                && V3Policy.parseEntries(V3Policy.removeEntry(
                        "Banco\thttps://bbva.mx\nMúsica\thttps://spotify.com",
                        "https://bbva.mx")).size() == 1);
        check("incógnito: no guarda historial ni favoritos nuevos",
                !V3Policy.shouldRecordHistory(true, "https://ejemplo.com")
                && V3Policy.shouldRecordHistory(false, "https://ejemplo.com")
                && !NetPolicy.browserSavesData(true)
                && NetPolicy.browserSavesData(false));
        check("DoH: endpoint cifrado y respaldo fail-open con espera",
                "https://1.1.1.1/dns-query".equals(V3Policy.dohUrl(0))
                && V3Policy.dohUrl(99) == null
                && V3Policy.dohRetryAllowed(0, 1000)
                && !V3Policy.dohRetryAllowed(1000, 1000 + 60000)
                && V3Policy.dohRetryAllowed(1000, 1000 + 300000));

        // --- Captura completa, noche y contraseña falsa ---
        int[] cap = FeaturePolicy.captureSize(1080, 50000);
        int[] capSmall = FeaturePolicy.captureSize(0, 0);
        check("captura completa: tamaño seguro sin reventar memoria",
                cap[1] <= FeaturePolicy.MAX_CAPTURE_HEIGHT
                && Math.abs((double) cap[0] / cap[1] - 1080.0 / 50000) < 0.01
                && (long) cap[0] * cap[1] <= FeaturePolicy.MAX_CAPTURE_PIXELS
                && capSmall[0] == 1 && capSmall[1] == 1
                && FeaturePolicy.captureFileName(123).endsWith(".png"));
        check("modo noche programado cruza medianoche",
                FeaturePolicy.nightScheduleActive(true, 21 * 60, 7 * 60, 23 * 60)
                && FeaturePolicy.nightScheduleActive(true, 21 * 60, 7 * 60, 6 * 60)
                && !FeaturePolicy.nightScheduleActive(true, 21 * 60, 7 * 60, 12 * 60)
                && !FeaturePolicy.nightScheduleActive(false, 21 * 60, 7 * 60, 23 * 60)
                && !FeaturePolicy.nightScheduleActive(true, 600, 600, 600)
                && "07:05".equals(FeaturePolicy.minuteLabel(425)));
        check("aviso contraseña: oficial no avisa, falso sí",
                !FeaturePolicy.passwordRisk("https://www.bbva.mx/login").warn()
                && !FeaturePolicy.passwordRisk("https://accounts.google.com").warn()
                && FeaturePolicy.passwordRisk("https://bbva-seguro.example.com").warn()
                && FeaturePolicy.passwordRisk("http://ejemplo.com/login").warn()
                && FeaturePolicy.passwordRisk("https://192.168.1.1/login").warn()
                && FeaturePolicy.passwordRisk(
                        "https://google.com@evil.example/login").warn()
                && FeaturePolicy.passwordRisk(
                        "https://xn--gogle-2ya.example/login").warn());
        String pwScript = BrowserAddons.passwordWarningScript();
        check("aviso contraseña: script no lee el valor escrito",
                pwScript.contains("input[type=password]")
                && pwScript.contains("NavShieldSecurity.onPasswordField")
                && !pwScript.contains(".value"));

        // --- Bóveda local: formato y validación ---
        java.util.List<PasswordVaultPolicy.Entry> vault =
                new java.util.ArrayList<>();
        vault.add(new PasswordVaultPolicy.Entry("1", "banco", "edgar",
                "clave con espacios y ñ"));
        String encodedVault = PasswordVaultPolicy.encode(vault);
        java.util.List<PasswordVaultPolicy.Entry> decodedVault =
                PasswordVaultPolicy.decode(encodedVault);
        check("contraseñas: formato ida y vuelta, inválidas fuera",
                decodedVault.size() == 1
                && decodedVault.get(0).password.equals("clave con espacios y ñ")
                && PasswordVaultPolicy.decode("basura").isEmpty()
                && !PasswordVaultPolicy.valid("", "u", "p")
                && !PasswordVaultPolicy.valid("s", "u", "")
                && PasswordVaultPolicy.valid("s", "u", "p"));

        // --- Categorías reales: páginas/apps/juegos/videos/Seekee ---
        Set<String> own = new HashSet<>();
        java.nio.file.Path ownPath = Paths.get("assets/navblok-blocklist.txt");
        if (Files.exists(ownPath)) {
            for (String line : Files.readAllLines(ownPath)) {
                line = line.trim();
                if (!line.isEmpty() && !line.startsWith("#")) own.add(line);
            }
        }
        String[] adDomains = {"applovin.com", "unityads.unity3d.com",
                "doubleclick.net", "googlesyndication.com", "popads.net",
                "propellerads.com", "exoclick.com", "juicyads.com",
                "mgid.com", "taboola.com", "outbrain.com", "criteo.com",
                "appodeal.com", "vungle.com", "chartboost.com",
                "adcolony.com", "mintegral.com", "pangleglobal.com",
                "inmobi.com", "smaato.com", "pubmatic.com", "openx.net",
                "smartadserver.com", "teads.tv", "trafficjunky.net",
                "adsterra.com", "ironsrc.com", "monetag.com"};
        boolean adsCovered = own.size() > 100;
        for (String d : adDomains) {
            if (!BlockList.matchesSuffix(d, own)
                    && !BlockList.matchesSuffix("ads." + d, own)) {
                // La lista grande embebida cubre varias; la propia
                // debe cubrir al menos las agregadas para películas.
                if (d.equals("adsterra.com") || d.equals("ironsrc.com")
                        || d.equals("monetag.com")
                        || d.equals("trafficjunky.net")) adsCovered = false;
            }
        }
        check("categorías: redes de juegos/películas en lista propia",
                adsCovered);
        check("categorías: legítimos protegidos no caen",
                V3Policy.isProtectedDomain("web.whatsapp.com")
                && V3Policy.isProtectedDomain("www.instagram.com")
                && V3Policy.isProtectedDomain("www.bbva.mx")
                && V3Policy.isProtectedDomain("www.gob.mx")
                && V3Policy.isProtectedDomain("open.spotify.com")
                && V3Policy.isProtectedDomain("www.youtube.com")
                && !V3Policy.isProtectedDomain("ads.youtube.com"));
        check("Seekee: mismo dominio no se finge separable por DNS",
                !BlockList.matchesSuffix("pelicula.example", own)
                && BlockList.matchesSuffix("adsterra.com", own));

        // --- Inventario de complementos ---
        check("complementos: oscuro/huecos/cookies/lector/traductor",
                BrowserAddons.darkModeScript(true).contains("navblok-dark")
                && BrowserAddons.darkModeScript(false).contains("old.remove()")
                && BrowserAddons.hideAdGapsScript(true).contains("adsbygoogle")
                && BrowserAddons.cookieConsentScript(true)
                        .contains("__navblokCookies")
                && BrowserAddons.readerExtractScript().length() > 20
                && BrowserAddons.translateUrl("https://ejemplo.com/a")
                        .contains("translate.google.com")
                && BrowserAddons.videoSpeedScript(1.5).contains("1.5")
                && BrowserAddons.pipModeScript(true).contains("100vw")
                && BrowserAddons.pipModeScript(false).length() > 20);


        // --- Más ataques v4.3 (2026-12-26 noche) ---
        check("ataque URL: javascript/intent/file se buscan, no se abren",
                NetPolicy.normalizeBrowserInput("javascript:alert(1)")
                        .startsWith("https://duckduckgo.com/")
                && NetPolicy.normalizeBrowserInput("intent://evil#Intent")
                        .startsWith("https://duckduckgo.com/")
                && NetPolicy.normalizeBrowserInput("file:///etc/passwd")
                        .startsWith("https://duckduckgo.com/")
                && NetPolicy.normalizeBrowserInput(
                        "https://ejemplo.com/a b")
                        .startsWith("https://duckduckgo.com/")
                && NetPolicy.normalizeBrowserInput(
                        "https://ejemplo.com/?q=<script>")
                        .startsWith("https://duckduckgo.com/"));
        String xssHome = BrowserHomePolicy.homeHtml(1, 1, 1, false, 0,
                Arrays.asList(new String[]{
                        "<script>alert(1)</script>",
                        "https://ejemplo.com/?a=1&b=2"},
                        new String[]{"malo", "javascript:alert(1)"}));
        check("ataque XSS: títulos/favoritos escapados y esquema fuera",
                !xssHome.contains("<script>alert(1)</script>")
                && xssHome.contains("&lt;script&gt;")
                && !xssHome.contains("javascript:alert")
                && BrowserAddons.readerHtml(
                        "<img src=x onerror=alert(1)>\n\nTexto")
                        .contains("&lt;img")
                && BrowserAddons.escapeHtml("\"><svg>")
                        .equals("&quot;&gt;&lt;svg&gt;"));
        check("ataque sufijos: lista no tumba co.uk/github.io/com.mx",
                NetPolicy.isPublicSuffixOrSharedHosting("co.uk")
                && NetPolicy.isPublicSuffixOrSharedHosting("github.io")
                && NetPolicy.isPublicSuffixOrSharedHosting("com.mx")
                && LearnPolicy.breaksProtectedRoot("github.io")
                && LearnPolicy.breaksProtectedRoot("com.mx")
                && !LearnPolicy.breaksProtectedRoot("ads.ejemplo.com")
                && LearnPolicy.score("adserver.github.io") == 0
                && LearnPolicy.score("www.adnetwork.com.mx") == 0
                && LearnPolicy.score("adserver.ejemplo.com.mx") == 2);
        check("ataque red local: página pública no toca router/LAN",
                NetPolicy.isLocalName("router.local")
                && NetPolicy.isLocalName("impresora")
                && NetPolicy.isPrivateOrLocalHost("192.168.1.1")
                && NetPolicy.isPrivateOrLocalHost("10.0.0.5")
                && NetPolicy.isPrivateOrLocalHost("::1")
                && !NetPolicy.isPrivateOrLocalHost("8.8.8.8")
                && NetPolicy.shouldBlockLocalSubresource(
                        "https://noticias.mx/", "http://192.168.1.1/admin",
                        false)
                && !NetPolicy.shouldBlockLocalSubresource(
                        "http://192.168.1.1/", "http://192.168.1.1/app.js",
                        false)
                && !NetPolicy.shouldBlockLocalSubresource(
                        "https://noticias.mx/", "http://192.168.1.1/",
                        true)
                && NetPolicy.shouldBlockLocalSubresourceHost(
                        "noticias.mx", "http://192.168.1.1/admin", false)
                && NetPolicy.shouldBlockLocalSubresourceHost(
                        null, "http://192.168.1.1/admin", false)
                && !NetPolicy.shouldBlockLocalSubresourceHost(
                        "192.168.1.1", "http://192.168.1.1/app.js",
                        false));
        // Respuesta DNS con CNAME a rastreador y A privada.
        byte[] qCname = dnsQuery("metrics.sitio.com", 0x2222);
        java.io.ByteArrayOutputStream respOut =
                new java.io.ByteArrayOutputStream();
        respOut.write(qCname, 0, qCname.length);
        byte[] respHead = respOut.toByteArray();
        respHead[2] = (byte) 0x81; respHead[3] = (byte) 0x80;
        respHead[6] = 0; respHead[7] = 2;
        java.io.ByteArrayOutputStream full =
                new java.io.ByteArrayOutputStream();
        full.write(respHead, 0, respHead.length);
        // CNAME metrics.sitio.com -> tracker.doubleclick.net
        full.write(0xC0); full.write(0x0C);
        full.write(0); full.write(5); full.write(0); full.write(1);
        full.write(0); full.write(0); full.write(0); full.write(60);
        byte[] target = new byte[]{7,'t','r','a','c','k','e','r',
                11,'d','o','u','b','l','e','c','l','i','c','k',
                3,'n','e','t',0};
        full.write(0); full.write(target.length);
        full.write(target, 0, target.length);
        // A tracker... -> 192.168.1.50 (rebinding)
        full.write(0xC0); full.write(0x0C);
        full.write(0); full.write(1); full.write(0); full.write(1);
        full.write(0); full.write(0); full.write(0); full.write(30);
        full.write(0); full.write(4);
        full.write(192); full.write(168); full.write(1); full.write(50);
        byte[] evilResp = full.toByteArray();
        check("ataque DNS: CNAME cloaking y rebinding detectados",
                NetPolicy.dnsAnswerCnameTargets(evilResp)
                        .contains("tracker.doubleclick.net")
                && NetPolicy.dnsAnswerHasPrivateIp(evilResp)
                && NetPolicy.dnsAnswerIsDangerous(qCname, evilResp,
                        new HashSet<>(Arrays.asList("doubleclick.net")))
                && NetPolicy.dnsMinTtlSeconds(evilResp) == 30);
        check("ataque listas: composición, umbrales y AdGuard",
                NetPolicy.sourceCountsAsOk(1, 20000) == false
                && NetPolicy.sourceCountsAsOk(20000, 20000)
                && !NetPolicy.listCompositionOk(
                        new HashSet<>(Arrays.asList("a.com", "b.com")),
                        new HashSet<>(Arrays.asList("x.com", "y.com")))
                && NetPolicy.listCompositionOk(
                        new HashSet<>(Arrays.asList("a.com", "b.com", "c.com")),
                        new HashSet<>(Arrays.asList("a.com", "b.com", "d.com")))
                && "ads.ejemplo.com".equals(
                        NetPolicy.adguardBlockDomain("||ads.ejemplo.com^"))
                && NetPolicy.adguardBlockDomain(
                        "||ejemplo.com/ruta^") == null
                && NetPolicy.adguardBlockDomain(
                        "||ejemplo.com^$badfilter") == null
                && "ejemplo.com".equals(NetPolicy.adguardExceptionDomain(
                        "@@||ejemplo.com^"))
                && NetPolicy.listRedirectAllowed(
                        "https://raw.githubusercontent.com/x/y")
                && !NetPolicy.listRedirectAllowed("https://evil.example/x")
                && !NetPolicy.listRedirectAllowed(
                        "http://small.oisd.nl/domainswild"));
        check("ataque descarga/downgrade/favicon/traductor",
                NetPolicy.isDangerousDownload("app.apk", "")
                && NetPolicy.isDangerousDownload("x", "text/html")
                && !NetPolicy.isDangerousDownload("foto.jpg", "image/jpeg")
                && "https://www.bbva.mx/login".equals(
                        NetPolicy.httpsUpgradeUrl("http://www.bbva.mx/login"))
                && "https://ejemplo.com/".equals(
                        NetPolicy.httpsUpgradeUrl("http://ejemplo.com/"))
                && NetPolicy.httpsUpgradeUrl(
                        "http://192.168.1.1/admin") == null
                && NetPolicy.httpsUpgradeUrl(
                        "http://localhost:8080/") == null
                && BrowserHomePolicy.faviconUrl("http://ejemplo.com/")
                        .isEmpty()
                && !BrowserAddons.translateUrl(
                        "https://ejemplo.com/a?token=secreto&x=1#frag")
                        .contains("secreto"));
        String releaseJson44 = "{\"tag_name\":\"v4.4\",\"assets\":["
                + "{\"browser_download_url\":\"https://github.com/otro/"
                + "repo/releases/download/v4.4/NavShieldPro.apk\"},"
                + "{\"browser_download_url\":\"https://github.com/"
                + "Edgarftnx00/navblok/releases/download/v4.4/"
                + "NavShieldPro.apk\"}]}";
        check("ataque actualizador: repo/asset/firma exactos",
                "https://github.com/Edgarftnx00/navblok/releases/"
                        .concat("download/v4.4/NavShieldPro.apk")
                        .equals(V3Policy.releaseApkUrl(releaseJson44, "v4.4"))
                && V3Policy.apkDownloadVerdict(200000, 200000,
                        "4.4", "4.3", true, true, false)
                        == V3Policy.APK_WRONG_PACKAGE
                && V3Policy.apkDownloadVerdict(200000, 200000,
                        "4.4", "4.3", true, true, true)
                        == V3Policy.APK_OK);
        String privacy = BrowserAddons.privacyHardeningScript();
        check("ataque WebRTC/portapapeles/minería/huella",
                privacy.contains("RTCPeerConnection")
                && privacy.contains("clipboard.read")
                && privacy.contains("CoinHive")
                && privacy.contains("hardwareConcurrency")
                && BrowserAddons.earlyScript(true)
                        .contains("__navblokPrivacy"));
        check("ataque navegador: seguridad bloquea principal",
                NetPolicy.shouldBlockBrowserRequest(
                        "https://phishing.example/", true, false,
                        true, false, false, true)
                && !NetPolicy.shouldBlockBrowserRequest(
                        "https://ejemplo.com/", true, false,
                        true, false, false, false));

        check("arranque fail-safe: normalize rapido y punycode",
                "ads.ejemplo-1.com".equals(
                        Prefs.normalize("ADS.Ejemplo-1.com."))
                && Prefs.normalize("münchen.de") != null
                && Prefs.normalize("münchen.de").startsWith("xn--")
                && Prefs.normalize("malo dominio.com") == null);
        check("arranque fail-safe: sin lista cargada pasa todo",
                !BlockList.get().isBlocked("ads.doubleclick.net")
                || BlockList.get().size() > 0);


        // --- vc39: video se pausaba solo + navegador ---
        check("vc39 foco audio: nunca en primer plano, solo fondo",
                !VideoPolicy.shouldRequestAudioFocus(true, true, false)
                && VideoPolicy.shouldRequestAudioFocus(true, true, true)
                && !VideoPolicy.shouldRequestAudioFocus(true, false, true)
                && !VideoPolicy.shouldRequestAudioFocus(false, true, true));
        check("vc39 foco audio: transitoria no pausa, GAIN reanuda",
                VideoPolicy.audioFocusAction(-2, true)
                        == VideoPolicy.FOCUS_REMEMBER
                && VideoPolicy.audioFocusAction(-3, true)
                        == VideoPolicy.FOCUS_REMEMBER
                && VideoPolicy.audioFocusAction(1, true)
                        == VideoPolicy.FOCUS_RESUME
                && VideoPolicy.audioFocusAction(1, false)
                        == VideoPolicy.FOCUS_IGNORE
                && VideoPolicy.audioFocusAction(-1, true)
                        == VideoPolicy.FOCUS_PAUSE);
        check("vc39 video: solo transiciones, puente 4/s",
                VideoPolicy.videoTransition(false, true)
                && VideoPolicy.videoTransition(true, false)
                && !VideoPolicy.videoTransition(true, true)
                && VideoPolicy.bridgeCallAllowed(1000, 3, 1500)
                && !VideoPolicy.bridgeCallAllowed(1000, 4, 1500)
                && VideoPolicy.bridgeCallAllowed(1000, 4, 2000));
        String fast39 = BrowserAddons.fastAdsScript(true);
        check("vc39 fastAds: marca visible en su reproductor, sin texto raíz",
                fast39.contains("ad-showing|ad-interrupting")
                && fast39.contains("anyVisibleIn(root,SKIP)")
                && !fast39.contains("innerText")
                && !fast39.contains("root.querySelector(AD)")
                && fast39.contains("setInterval(tick,350)"));
        check("vc39 ad_break/heartbeat del reproductor no caen",
                !NetPolicy.isAdUrlPath(
                        "https://www.youtube.com/youtubei/v1/player/ad_break?x=1")
                && !NetPolicy.isAdUrlPath(
                        "https://www.youtube.com/api/stats/heartbeat?x=1")
                && !NetPolicy.isAdUrlPath(
                        "https://www.youtube.com/ad_break?x=1")
                && NetPolicy.isAdUrlPath(
                        "https://www.youtube.com/api/stats/ads?x=1"));
        String prune39 = BrowserAddons.playerAdsScript(true);
        check("vc39 poda solo endpoint player y solo JSON",
                prune39.contains("player(\\?|\\/|$)")
                && !prune39.contains("browse")
                && !prune39.contains("ytInitialData")
                && prune39.contains("isJsonResponse(resp)")
                && prune39.contains("getResponseHeader('content-type')"));
        check("vc39 cookies sweep salida temprana y timer bajo",
                BrowserAddons.cookieConsentScript(true)
                        .contains("sweeps>3")
                && BrowserAddons.cookieConsentScript(true)
                        .contains("setInterval(sweep,3000)"));
        check("vc39 http publico sube, cleartext solo local",
                "https://sitio.mx/a".equals(
                        NetPolicy.httpsUpgradeUrl("http://sitio.mx/a"))
                && NetPolicy.cleartextAllowed("http://192.168.0.1/")
                && NetPolicy.cleartextAllowed("http://localhost:8080/")
                && !NetPolicy.cleartextAllowed("http://sitio.mx/")
                && NetPolicy.cleartextAllowed("https://sitio.mx/"));
        check("vc39 intent fallback web, peligroso fuera",
                "https://ejemplo.com/app".equals(NetPolicy.intentFallbackUrl(
                        "intent://x#Intent;scheme=app;"
                        + "S.browser_fallback_url="
                        + "https%3A%2F%2Fejemplo.com%2Fapp;end"))
                && NetPolicy.intentFallbackUrl(
                        "intent://x#Intent;S.browser_fallback_url="
                        + "javascript%3Aalert(1);end") == null
                && NetPolicy.intentFallbackUrl("intent://x") == null
                && NetPolicy.externalAppAllowed(true, true)
                && !NetPolicy.externalAppAllowed(true, false)
                && !NetPolicy.externalAppAllowed(false, true));
        check("vc39 first-party mismo registrable exento de lista",
                NetPolicy.isFirstParty("www.youtube.com",
                        "music.youtube.com")
                && NetPolicy.isFirstParty("sitio.com.mx",
                        "cdn.sitio.com.mx")
                && !NetPolicy.isFirstParty("sitio.com.mx",
                        "otro.com.mx")
                && !NetPolicy.isFirstParty("www.youtube.com",
                        "rr1.googlevideo.com")
                && "sitio.com.mx".equals(
                        NetPolicy.registrableDomain("a.b.sitio.com.mx")));
        check("vc39 UA sin wv, DRM solo, error HTTP aviso",
                "Mozilla/5.0 (Linux; Android 14; HONOR) AppleWebKit/537.36"
                        .equals(NetPolicy.userAgentWithoutWv(
                                "Mozilla/5.0 (Linux; Android 14; HONOR; wv) "
                                + "AppleWebKit/537.36"))
                && NetPolicy.grantableWebResources(new String[]{
                        "android.webkit.resource.PROTECTED_MEDIA_ID",
                        "android.webkit.resource.AUDIO_CAPTURE"}).length == 1
                && NetPolicy.grantableWebResources(new String[]{
                        "android.webkit.resource.VIDEO_CAPTURE"}).length == 0
                && NetPolicy.shouldWarnHttpError(true, 404)
                && !NetPolicy.shouldWarnHttpError(false, 404)
                && !NetPolicy.shouldWarnHttpError(true, 200));
        check("vc39 barra: //dominio, dominio., localhost:puerto, IP local",
                "https://ejemplo.com/ruta".equals(
                        NetPolicy.normalizeBrowserInput("//ejemplo.com/ruta"))
                && "https://ejemplo.com".equals(
                        NetPolicy.normalizeBrowserInput("ejemplo.com."))
                && "http://localhost:8080/admin".equals(
                        NetPolicy.normalizeBrowserInput("localhost:8080/admin"))
                && "http://192.168.1.1:8080".equals(
                        NetPolicy.normalizeBrowserInput("192.168.1.1:8080"))
                && "http://192.168.1.1".equals(
                        NetPolicy.normalizeBrowserInput("192.168.1.1"))
                && "https://ejemplo.com:8443".equals(
                        NetPolicy.normalizeBrowserInput("ejemplo.com:8443")));
        check("vc39 atras a interna va a inicio, recargar inicio",
                BrowserHomePolicy.backAction(
                        "https://ejemplo.com", "about:blank", true)
                        == BrowserHomePolicy.BACK_HOME
                && BrowserHomePolicy.backAction(
                        "https://ejemplo.com", "https://otro.com", true)
                        == BrowserHomePolicy.BACK_GO_BACK
                && BrowserHomePolicy.backAction(
                        "about:blank", null, false)
                        == BrowserHomePolicy.BACK_HOME
                && BrowserHomePolicy.reloadIsHome("about:blank")
                && !BrowserHomePolicy.reloadIsHome("https://ejemplo.com"));
        check("vc39 error navegador: generacion y fondo no pisan",
                NetPolicy.browserErrorStillCurrent(3, 3, true)
                && !NetPolicy.browserErrorStillCurrent(3, 4, true)
                && !NetPolicy.browserErrorStillCurrent(3, 3, false));
        check("vc39 incognito DOM storage efimero encendido",
                NetPolicy.domStorageEnabled(true)
                && NetPolicy.domStorageEnabled(false)
                && !NetPolicy.browserSavesData(true));


        // --- vc40 revisión domingo ---
        check("vc40 rebinding formas IP escondidas",
                NetPolicy.isPrivateOrLocalHost("::ffff:c0a8:101")
                && NetPolicy.isPrivateOrLocalHost("::ffff:192.168.1.1")
                && NetPolicy.isPrivateOrLocalHost("64:ff9b::c0a8:101")
                && NetPolicy.isPrivateOrLocalHost("2002:c0a8:101::")
                && !NetPolicy.isPrivateOrLocalHost("::ffff:808:808")
                && !NetPolicy.isPrivateOrLocalHost("2606:4700:4700::1111"));
        check("vc40 nombres locales no salen",
                NetPolicy.isLocalName("router.home.arpa")
                && NetPolicy.isLocalName("1.1.168.192.in-addr.arpa")
                && NetPolicy.isLocalName("algo.onion")
                && NetPolicy.isLocalName("x.test"));
        check("vc40 translate.goog decodifica casino",
                "bet365.com".equals(NetPolicy.translateGoogWrappedHost(
                        "bet365-com.translate.goog"))
                && "mi-sitio.com".equals(NetPolicy.translateGoogWrappedHost(
                        "mi--sitio-com.translate.goog"))
                && NetPolicy.translateGoogWrappedHost("ejemplo.com") == null);
        check("vc40 traductor sin usuario ni secretos",
                !BrowserAddons.translateUrl(
                        "https://user:clave@ejemplo.com/a?code=123&otp=9&x=1")
                        .contains("clave")
                && !BrowserAddons.translateUrl(
                        "https://ejemplo.com/a?code=123&x=1")
                        .contains("123"));
        check("vc40 listas no crecen de golpe",
                !NetPolicy.shouldAcceptUpdatedList(true, 900000,
                        645852, 3, 3, 645852, 900000)
                && NetPolicy.shouldAcceptUpdatedList(true, 660000,
                        645852, 3, 3, 645852, 660000)
                && !NetPolicy.shouldReplaceAuxList(200000, 50000, 50000)
                && NetPolicy.shouldReplaceAuxList(55000, 50000, 50000));
        check("vc40 atras en inicio sale sin oscilar",
                BrowserHomePolicy.backAction("about:blank",
                        "https://ejemplo.com", true, true)
                        == BrowserHomePolicy.BACK_NONE
                && BrowserHomePolicy.backAction("about:blank",
                        "https://ejemplo.com", true, false)
                        == BrowserHomePolicy.BACK_GO_BACK);
        check("vc40 historial sin secretos ni truncado",
                "https://ejemplo.com/a?x=1".equals(
                        V3Policy.sanitizedSavedUrl(
                                "https://u:p@ejemplo.com/a?token=t&x=1#f"))
                && V3Policy.sanitizedSavedUrl(
                        "https://ejemplo.com/" + "a".repeat(2100)) == null
                && V3Policy.hasExactEntry(
                        "T\thttps://ejemplo.com/a",
                        "https://ejemplo.com/a")
                && !V3Policy.hasExactEntry(
                        "T\thttps://ejemplo.com/abc",
                        "https://ejemplo.com/a"));
        check("vc40 puentes con nonce y contraseña temprana",
                BrowserAddons.videoWatcherScript("abc123")
                        .contains("NB_NONCE='abc123'")
                && BrowserAddons.videoWatcherScript("abc123")
                        .contains("onVideoState(NB_NONCE,playing,ended")
                && BrowserAddons.earlyScript(true, "abc123")
                        .contains("onPasswordField(NB_NONCE)")
                && BrowserAddons.privateHardeningScript()
                        .contains("serviceWorker.register"));
        check("vc40 video mudo de fondo no cuenta",
                BrowserAddons.videoWatcherScript("n")
                        .contains("audible||v.__navblokUserPlayed")
                && BrowserAddons.videoWatcherScript("n")
                        .contains("r0.width>=160"));
        check("vc40 bancos oficiales por pais no falsos",
                !FeaturePolicy.passwordRisk("https://www.bbva.com.mx/")
                        .warn()
                && !FeaturePolicy.passwordRisk(
                        "https://www.mercadolibre.com/").warn()
                && !FeaturePolicy.passwordRisk(
                        "https://www.amazon.co.uk/").warn());
        check("vc40 fetch reproductor con catch y XHR getter",
                BrowserAddons.playerAdsScript(true)
                        .contains(".catch(function(){return resp;})")
                && BrowserAddons.playerAdsScript(true)
                        .contains("__navblokCleanedText"));


        // --- vc41 lunes: entradas raras, evasiones, límites ---
        check("vc41 historial @ en query no cambia sitio ni filtra clave",
                "https://example.com/?u=@evil.com/".equals(
                        V3Policy.sanitizedSavedUrl(
                                "https://example.com/?u=@evil.com/"))
                && "https://example.com/".equals(
                        V3Policy.sanitizedSavedUrl(
                                "https://user:p@ss@example.com/"))
                && "https://example.com/a".equals(
                        V3Policy.sanitizedSavedUrl(
                                "https://example.com/a#@evil.com")));
        check("vc41 barra sin credenciales ni bidi",
                "https://banco.mx/cuenta".equals(
                        BrowserHomePolicy.displayUrl(
                                "https://user:clave@banco.mx/cuenta"))
                && !BrowserHomePolicy.displayUrl(
                        "https://banco.mx/\u202Etxt").contains("\u202E"));
        check("vc41 pausa corrupta no es eterna",
                NetPolicy.restoreAction(NetPolicy.DESIRED_PAUSED,
                        Long.MAX_VALUE, 1000) == NetPolicy.DESIRED_ON
                && NetPolicy.restoreAction(NetPolicy.DESIRED_PAUSED,
                        1000 + 5 * 60 * 1000, 1000)
                        == NetPolicy.DESIRED_PAUSED);
        check("vc41 ruta anuncio por segmentos exactos",
                NetPolicy.isAdUrlPath("https://sitio.mx/pagead/x.js?heartbeat=1")
                && NetPolicy.isAdUrlPath("https://sitio.mx/%70agead/x.js")
                && NetPolicy.isAdUrlPath("https://sitio.mx//pagead//x")
                && NetPolicy.isAdUrlPath("https://sitio.mx/pagead")
                && NetPolicy.isAdUrlPath("https://sitio.mx/adserver")
                && !NetPolicy.isAdUrlPath("https://sitio.mx/adviewer-guia")
                && !NetPolicy.isAdUrlPath("https://sitio.mx/popads-explicado")
                && !NetPolicy.isAdUrlPath("https://sitio.mx/compartir?next=/pagead/")
                && !NetPolicy.isAdUrlPath("https://sitio.mx/adventure/admin/address")
                && !NetPolicy.isAdUrlPath("https://www.youtube.com/api/stats/heartbeat"));
        check("vc41 actualizador versionCode manda",
                V3Policy.apkDownloadVerdict(500000, 500000, "4.3", "4.3",
                        true, true, true, 41, 40) == V3Policy.APK_OK
                && V3Policy.apkDownloadVerdict(500000, 500000, "4.4", "4.3",
                        true, true, true, 40, 40)
                        == V3Policy.APK_NOT_NEWER);
        check("vc41 letra grande no corta cifras",
                NumberFit.scaledForFontScale(21, 1.5f) == 14f
                && NumberFit.scaledForFontScale(48, 1f) == 48f
                && NumberFit.scaledForFontScale(9, 2f) == 8f);
        check("vc41 bloqueo fuerte temprano y websocket por host",
                BrowserAddons.earlyScript(true)
                        .contains("__navblokStrongAds")
                && BrowserAddons.strongAdsScript(true)
                        .contains("new URL(u,location.href).hostname")
                && BrowserAddons.strongAdsScript(true)
                        .contains("__navblokWS")
                && BrowserAddons.strongAdsScript(true)
                        .contains("dns-prefetch"));
        check("vc41 parsers con tope ante datos enormes",
                V3Policy.parseEntries("T\thttps://ejemplo.com/\n"
                        .repeat(2000)).size() <= 500
                && QueryLog.decode("x".repeat(200000)).size() <= 100);
        check("vc41 first-party etiqueta fuerte",
                LearnPolicy.score("adserver.sitio.mx") == 2
                && LearnPolicy.score("analytics.sitio.mx") != 2);

        // --- vc42 martes: datos, tiempo/energía, usuario nuevo ---
        check("vc42 backoff esperando red con tope",
                NetPolicy.waitingBackoffMs(1) == 30000
                && NetPolicy.waitingBackoffMs(2) == 60000
                && NetPolicy.waitingBackoffMs(4) == 300000
                && NetPolicy.waitingBackoffMs(99) == 300000
                && NetPolicy.waitingBackoffMs(0) == 30000);
        check("vc42 reintentos de listas con tope",
                NetPolicy.listRetryAllowed(0)
                && NetPolicy.listRetryAllowed(3)
                && !NetPolicy.listRetryAllowed(4));
        check("vc42 pestaña guardada sin token ni clave",
                "https://ejemplo.com/restablecer".equals(
                        V3Policy.sanitizedSavedUrl(
                                "https://u:p@ejemplo.com/restablecer?token=abc"))
                && V3Policy.sanitizedSavedUrl(
                        "javascript:alert(1)") == null);
        check("vc42 registro retencion 24h y top caduca",
                QueryLog.RETENTION_MS == 24L * 60 * 60 * 1000
                && Stats.DOMAIN_RETENTION_MS == QueryLog.RETENTION_MS);
        check("vc42 pausa reloj atrasado no dura dias",
                NetPolicy.restoreAction(NetPolicy.DESIRED_PAUSED,
                        1000 + 24L * 60 * 60 * 1000, 1000)
                        == NetPolicy.DESIRED_ON);
        check("vc42 enlace entrante solo http con host",
                NetPolicy.browserHost("https://ejemplo.com/x") != null
                && NetPolicy.browserHost("javascript:alert(1)") == null
                && NetPolicy.browserHost("file:///etc/passwd") == null);

        // --- vc43 miércoles: SW, host raro, SVCB, datos, concurrencia ---
        check("vc43 host raro se juzga (guion bajo/IDN/%XX/punto)",
                "ads_x.doubleclick.net".equals(NetPolicy.browserHost(
                        "https://ads_x.doubleclick.net/x.js"))
                && "xn--mnchen-3ya.de".equals(NetPolicy.browserHost(
                        "https://m\u00fcnchen.de/"))
                && "ads.doubleclick.net".equals(NetPolicy.browserHost(
                        "https://%61ds.doubleclick.net/"))
                && "127.0.0.1".equals(NetPolicy.browserHost(
                        "https://127.0.0.1./"))
                && "tracker.net".equals(NetPolicy.browserHost(
                        "https://sitio.com@tracker.net/"))
                && NetPolicy.browserHost("data:text/html,x") == null
                && NetPolicy.browserHost("blob:https://sitio.com/x") == null);
        check("vc43 service worker misma regla que pagina",
                NetPolicy.shouldBlockServiceWorkerRequest(
                        "https://tracker.net/x", false, "sitio.com",
                        true, false, true, false, false, false)
                && !NetPolicy.shouldBlockServiceWorkerRequest(
                        "https://cdn.sitio.com/x", false, "sitio.com",
                        true, false, true, false, false, false)
                && NetPolicy.shouldBlockServiceWorkerRequest(
                        "https://metrics.sitio.com/x", false, "sitio.com",
                        true, true, true, false, false, false)
                && !NetPolicy.shouldBlockServiceWorkerRequest(
                        "https://tracker.net/x", false, "sitio.com",
                        true, false, false, false, false, false)
                && NetPolicy.shouldBlockServiceWorkerRequest(
                        "https://phishing.net/", true, "sitio.com",
                        false, false, false, false, false, true)
                && !NetPolicy.shouldBlockServiceWorkerRequest(
                        "https://draftea.mx/", true, null,
                        true, false, true, false, false, false));
        // Respuesta HTTPS tipo 65 prioridad 1 -> tracker (cloaking).
        byte[] qSvcb = dnsQuery("sitio.com", 0x3333);
        java.io.ByteArrayOutputStream svcbOut =
                new java.io.ByteArrayOutputStream();
        svcbOut.write(qSvcb, 0, qSvcb.length);
        byte[] svcbHead = svcbOut.toByteArray();
        svcbHead[2] = (byte) 0x81; svcbHead[3] = (byte) 0x80;
        svcbHead[6] = 0; svcbHead[7] = 1;
        java.io.ByteArrayOutputStream svcbFull =
                new java.io.ByteArrayOutputStream();
        svcbFull.write(svcbHead, 0, svcbHead.length);
        svcbFull.write(0xC0); svcbFull.write(0x0C);
        svcbFull.write(0); svcbFull.write(65); svcbFull.write(0);
        svcbFull.write(1);
        svcbFull.write(0); svcbFull.write(0); svcbFull.write(0);
        svcbFull.write(60);
        byte[] svcbTarget = new byte[]{7,'t','r','a','c','k','e','r',
                3,'n','e','t',0};
        svcbFull.write(0); svcbFull.write(2 + svcbTarget.length);
        svcbFull.write(0); svcbFull.write(1); // prioridad 1
        svcbFull.write(svcbTarget, 0, svcbTarget.length);
        check("vc43 SVCB prioridad mayor que cero juzga destino",
                NetPolicy.dnsAnswerCnameTargets(svcbFull.toByteArray())
                        .contains("tracker.net"));
        check("vc43 IP inet_aton local se reconoce",
                NetPolicy.isPrivateOrLocalHost("0177.0.0.1")
                && NetPolicy.isPrivateOrLocalHost("127.1")
                && NetPolicy.isPrivateOrLocalHost("192.168.257")
                && NetPolicy.isPrivateOrLocalHost("10.1")
                && NetPolicy.isPrivateOrLocalHost("127.0.0.1.")
                && !NetPolicy.isPrivateOrLocalHost("8.8.8.8")
                && !NetPolicy.isPrivateOrLocalHost("1.2.3.4")
                && !NetPolicy.isPrivateOrLocalHost("ejemplo.com"));
        check("vc43 rutas VAST y descargas peligrosas nuevas",
                NetPolicy.isAdUrlPath("https://sitio.com/vast.xml")
                && NetPolicy.isAdUrlPath("https://sitio.com/video/preroll.mp4")
                && NetPolicy.isAdUrlPath("https://sitio.com/ads/vmap")
                && !NetPolicy.isAdUrlPath(
                        "https://sitio.com/noticias/preroll-guia")
                && NetPolicy.isDangerousDownload("x.hta", null)
                && NetPolicy.isDangerousDownload("x.iso", null)
                && NetPolicy.isDangerousDownload("x.lnk", null)
                && !NetPolicy.isDangerousDownload("x.pdf", null));
        check("vc43 DoH nuevos caen y raices pasan",
                NetPolicy.isDohDomain("dns11.quad9.net")
                && NetPolicy.isDohDomain("dns.mullvad.net")
                && NetPolicy.isDohDomain("base.dns.mullvad.net")
                && NetPolicy.isDohDomain("dns.yandex.com")
                && !NetPolicy.isDohDomain("quad9.net")
                && !NetPolicy.isDohDomain("mullvad.net")
                && !NetPolicy.isDohDomain("yandex.com")
                && !NetPolicy.shouldBlockDohBypass(true,
                        "dns.mullvad.net", true));
        check("vc43 lista truncada en disco sospechosa",
                NetPolicy.loadedListSuspicious(60000, 645000)
                && !NetPolicy.loadedListSuspicious(630000, 645000)
                && !NetPolicy.loadedListSuspicious(60000, 0)
                && NetPolicy.loadedListSuspicious(6000, 100000));
        check("vc43 espacio real de lista y tope usuario",
                NetPolicy.estimatedListBytes(
                        Arrays.asList("a.com", "bb.com")) == 13
                && NetPolicy.listSpaceOk(13 + 1024L * 1024L, 13)
                && !NetPolicy.listSpaceOk(9L * 1024 * 1024,
                        12L * 1024 * 1024)
                && NetPolicy.canAddUserDomain(999, false, 1000)
                && !NetPolicy.canAddUserDomain(1000, false, 1000)
                && NetPolicy.canAddUserDomain(1000, true, 1000));
        check("vc43 coalescencia y contador sin desborde",
                NetPolicy.coalescedWaiterAction(5, 5, 5, true) == 0
                && NetPolicy.coalescedWaiterAction(6, 5, 6, true) == 1
                && NetPolicy.coalescedWaiterAction(5, 5, 6, true) == 2
                && NetPolicy.coalescedWaiterAction(5, 5, 5, false) == 2
                && Stats.saturatingInc(Integer.MAX_VALUE)
                        == Integer.MAX_VALUE
                && Stats.saturatingInc(41) == 42);

        // Cierre v4.3: RESUME con servicio fresco (proceso matado
        // en pausa) decide por restoreAction, no por el estático.
        check("cierre RESUME fresco: pausa vencida reanuda, vigente espera, apagado respeta",
                NetPolicy.restoreAction(NetPolicy.DESIRED_PAUSED, 500, 1000)
                        == NetPolicy.DESIRED_ON
                && NetPolicy.restoreAction(NetPolicy.DESIRED_PAUSED, 5000, 1000)
                        == NetPolicy.DESIRED_PAUSED
                && NetPolicy.restoreAction(NetPolicy.DESIRED_OFF, 500, 1000)
                        == NetPolicy.DESIRED_OFF
                && NetPolicy.restoreAction(NetPolicy.DESIRED_ON, 0, 1000)
                        == NetPolicy.DESIRED_ON);
        check("cierre sonda esperando-red acepta DNS cifrado",
                NetPolicy.waitingProbeOk(true, false, false)
                && NetPolicy.waitingProbeOk(false, true, true)
                && !NetPolicy.waitingProbeOk(false, false, true)
                && !NetPolicy.waitingProbeOk(false, true, false));

        System.out.println("Tests: " + pass + " pass / " + fail + " fail");
        if (fail > 0) System.exit(1);
    }
}
