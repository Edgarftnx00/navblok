package com.egxgio.sinanuncios;

import java.util.List;
import java.util.Locale;

/**
 * Página de inicio del navegador NavShield Pro (v4.2.1): buscador grande,
 * sitios top con logo, anclados con el logo de cada página y
 * estadísticas de protección, en negro/dorado.
 *
 * Clase pura (sin Android) para probarla en JVM: recibe las cifras
 * reales de la app y devuelve el HTML. Los enlaces son https y pasan
 * por el mismo filtro del navegador (casino/phishing/usuario) porque
 * se cargan en la pestaña activa. La búsqueda usa el buscador que
 * Edgar eligió en Ajustes; si escribe un sitio (con punto y sin
 * espacios) se abre directo, igual que en la barra de arriba.
 */
final class BrowserHomePolicy {

    /** Nombre, dirección y letra del mosaico. */
    static final String[][] TOP_SITES = {
            {"YouTube", "https://www.youtube.com", "Y"},
            {"Facebook", "https://www.facebook.com", "F"},
            {"Instagram", "https://www.instagram.com", "I"},
            {"Wikipedia", "https://es.wikipedia.org", "W"},
            {"TikTok", "https://www.tiktok.com", "T"},
            {"Amazon", "https://www.amazon.com.mx", "A"},
            {"Temu", "https://www.temu.com", "T"},
            {"Spotify", "https://open.spotify.com", "S"},
    };

    /** Logo final: escudo dorado con AD tachado sobre negro. */
    static final String LOGO_SVG = "<svg viewBox='0 0 108 108' width='44' height='44' aria-label='Logo NavShield Pro'><path fill='#E3AC2E' d='M54 17C66 20.5 76 23 85 26.5V51C85 70 72.5 84.5 54 93 35.5 84.5 23 70 23 51V26.5C32 23 42 20.5 54 17Z'/><path fill='#0B0B0E' d='M54 23.5C64 26.3 72 28.4 79 31V51C79 66.5 69 78.5 54 86 39 78.5 29 66.5 29 51V31C36 28.4 44 26.3 54 23.5Z'/><path fill='#F7F1DF' fill-rule='evenodd' d='M33.5 67 41 41.5h5.5L54 67h-5.7l-1.9-6.5h-5.3L39.2 67ZM43.8 47.8 45.3 55h-3.1ZM57 41.5h6c7 0 11.5 5.3 11.5 12.7S70 67 63 67h-6ZM62.2 47.2v14.1h.8c3.6 0 5.9-2.9 5.9-7.1s-2.3-7-5.9-7Z'/><path fill='#0B0B0E' d='M37.5 29.5 82 74l-8.5 8.5L29 38Z'/><path fill='#E3AC2E' d='M37.5 32.8 78.7 74l-5.2 5.2L32.3 38Z'/><path fill='#F6D67C' d='M37.5 32.8 78.7 74l-2.3 2.3L35.2 35.1Z'/></svg>";

    /**
     * Logos de Sitios top dibujados por código (SVG propio, sin
     * archivos de marca ajenos): forma y color reconocibles de cada
     * sitio sobre el mosaico oscuro. Mismo orden que TOP_SITES.
     */
    static final String[] SITE_LOGOS = {
        // YouTube: rojo con triángulo de reproducción blanco
        "<svg viewBox='0 0 58 58' aria-label='Logo YouTube'><rect width='58' height='58' fill='#FF0000'/><path fill='#fff' d='M24 18l16 11-16 11z'/></svg>",
        // Facebook: azul con la f blanca
        "<svg viewBox='0 0 58 58' aria-label='Logo Facebook'><rect width='58' height='58' fill='#1877F2'/><text x='29' y='50' text-anchor='middle' font-family='sans-serif' font-size='46' font-weight='700' fill='#fff'>f</text></svg>",
        // Instagram: degradado con cámara blanca
        "<svg viewBox='0 0 58 58' aria-label='Logo Instagram'><defs><linearGradient id='ig' x1='0' y1='1' x2='1' y2='0'><stop offset='0' stop-color='#FEDA75'/><stop offset='.45' stop-color='#FA7E1E'/><stop offset='.7' stop-color='#D62976'/><stop offset='1' stop-color='#4F5BD5'/></linearGradient></defs><rect width='58' height='58' fill='url(#ig)'/><rect x='13' y='13' width='32' height='32' rx='10' fill='none' stroke='#fff' stroke-width='3.4'/><circle cx='29' cy='29' r='8' fill='none' stroke='#fff' stroke-width='3.4'/><circle cx='40' cy='18' r='2.6' fill='#fff'/></svg>",
        // Wikipedia: W serif negra sobre blanco
        "<svg viewBox='0 0 58 58' aria-label='Logo Wikipedia'><rect width='58' height='58' fill='#fff'/><text x='29' y='42' text-anchor='middle' font-family='serif' font-size='34' fill='#111'>W</text></svg>",
        // TikTok: nota con sombra cian y magenta sobre negro
        "<svg viewBox='0 0 58 58' aria-label='Logo TikTok'><rect width='58' height='58' fill='#000'/><g fill='#25F4EE' transform='translate(-2.4,1.6)'><circle cx='21' cy='41' r='7.5'/><rect x='26.5' y='13' width='5' height='28'/><path d='M31.5 13q11 1.5 13 13-6.5-6.5-13-6.5z'/></g><g fill='#FE2C55' transform='translate(2.4,-1.2)'><circle cx='21' cy='41' r='7.5'/><rect x='26.5' y='13' width='5' height='28'/><path d='M31.5 13q11 1.5 13 13-6.5-6.5-13-6.5z'/></g><g fill='#fff'><circle cx='21' cy='41' r='7.5'/><rect x='26.5' y='13' width='5' height='28'/><path d='M31.5 13q11 1.5 13 13-6.5-6.5-13-6.5z'/></g></svg>",
        // Amazon: a blanca con la flecha naranja debajo
        "<svg viewBox='0 0 58 58' aria-label='Logo Amazon'><rect width='58' height='58' fill='#131921'/><text x='29' y='38' text-anchor='middle' font-family='sans-serif' font-size='34' font-weight='700' fill='#fff'>a</text><path d='M13 43q16 9 30-2' fill='none' stroke='#FF9900' stroke-width='3.4' stroke-linecap='round'/><path fill='#FF9900' d='M40 36l5 4-6.5 2z'/></svg>",
        // Temu: naranja con su nombre en blanco
        "<svg viewBox='0 0 58 58' aria-label='Logo Temu'><rect width='58' height='58' fill='#FB7701'/><text x='29' y='35' text-anchor='middle' font-family='sans-serif' font-size='15' font-weight='800' letter-spacing='1' fill='#fff'>TEMU</text></svg>",
        // Spotify: verde con las ondas negras
        "<svg viewBox='0 0 58 58' aria-label='Logo Spotify'><rect width='58' height='58' fill='#1DB954'/><g fill='none' stroke='#111' stroke-width='4.2' stroke-linecap='round'><path d='M15 23q14-6 28 0'/><path d='M17.5 31q11.5-5 23 0'/><path d='M20 39q9-4 18 0'/></g></svg>",
    };

    /** Logo (favicon) de la página anclada: el de su propio dominio. */
    static String faviconUrl(String url) {
        if (url == null) return "";
        int schemeEnd = url.indexOf("://");
        if (schemeEnd <= 0) return "";
        String scheme = url.substring(0, schemeEnd).toLowerCase(Locale.US);
        // Solo https: pedir el logo por http filtra qué sitio tienes
        // guardado a quien vea la red.
        if (!scheme.equals("https")) return "";
        String rest = url.substring(schemeEnd + 3);
        int slash = rest.indexOf('/');
        String host = slash < 0 ? rest : rest.substring(0, slash);
        int at = host.lastIndexOf('@');
        if (at >= 0) host = host.substring(at + 1);
        if (host.isEmpty() || host.indexOf(' ') >= 0
                || host.indexOf('\'') >= 0 || host.indexOf('"') >= 0) {
            return "";
        }
        return scheme + "://" + host + "/favicon.ico";
    }

    /** Letra de respaldo si la página no da logo. */
    static String fallbackLetter(String title, String url) {
        String source = title == null ? "" : title.trim();
        if (source.isEmpty()) {
            String host = NetPolicy.browserHost(url);
            source = host == null ? "" : host.replaceFirst("^www\\.", "");
        }
        for (int i = 0; i < source.length(); i++) {
            char c = source.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                return String.valueOf(Character.toUpperCase(c));
            }
        }
        return "?";
    }

    static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("'", "&#39;")
                .replace("\"", "&quot;");
    }

    private BrowserHomePolicy() {}

    /** Destino del formulario de búsqueda según el buscador elegido. */
    static String searchAction(int engineIndex) {
        switch (NetPolicy.clampSearchEngine(engineIndex)) {
            case 1: return "https://www.google.com/search";
            case 2: return "https://www.bing.com/search";
            default: return "https://duckduckgo.com/";
        }
    }

    /**
     * URL que se puede enseñar en la barra/tarjetas: solo sitios web
     * reales. Las páginas internas (inicio, lector, errores) se cargan
     * con base about:blank y esa dirección NUNCA debe verse: se
     * devuelve vacío para que se vea el texto guía.
     */
    static String displayUrl(String url) {
        if (url == null) return "";
        String u = url.trim();
        if (NetPolicy.browserHost(u) == null) return "";
        // Nunca enseñar usuario:clave en la barra/capturas, ni
        // controles bidi/zero-width que disfracen el host visual.
        int schemeEnd = u.indexOf("://");
        if (schemeEnd >= 0) {
            int authStart = schemeEnd + 3;
            int authEnd = u.length();
            for (int i = authStart; i < u.length(); i++) {
                char ch = u.charAt(i);
                if (ch == '/' || ch == '?' || ch == '#') { authEnd = i; break; }
            }
            int at = u.lastIndexOf('@', authEnd - 1);
            if (at >= authStart) {
                u = u.substring(0, authStart) + u.substring(at + 1);
            }
        }
        StringBuilder clean = new StringBuilder(u.length());
        for (int i = 0; i < u.length(); i++) {
            char ch = u.charAt(i);
            if (ch < 0x20 || ch == 0x7F
                    || (ch >= 0x200B && ch <= 0x200F)
                    || (ch >= 0x202A && ch <= 0x202E)
                    || (ch >= 0x2066 && ch <= 0x2069)
                    || ch == 0xFEFF) continue;
            clean.append(ch);
        }
        return clean.toString();
    }

    static String fmt(long n) {
        return String.format(Locale.US, "%,d", Math.max(0, n));
    }

    /**
     * HTML completo de la página de inicio.
     * total/today: bloqueados reales de toda la app (Stats).
     * session: bloqueados en esta sesión del navegador.
     */
    static String homeHtml(long total, long today, long session,
                           boolean privateMode, int engineIndex) {
        return homeHtml(total, today, session, privateMode, engineIndex,
                null);
    }

    /**
     * pinned: favoritos/anclados [titulo,url] del usuario (null o
     * vacío = sin tarjeta). Cada uno muestra el logo real de su
     * página (favicon de su dominio) y, si no carga, la letra.
     */
    static String homeHtml(long total, long today, long session,
                           boolean privateMode, int engineIndex,
                           List<String[]> pinned) {
        StringBuilder sites = new StringBuilder();
        for (int i = 0; i < TOP_SITES.length; i++) {
            String[] site = TOP_SITES[i];
            sites.append("<a class='site' href='").append(site[1])
                    .append("'><span class='tile'>").append(SITE_LOGOS[i])
                    .append("</span><span class='name'>").append(site[0])
                    .append("</span></a>");
        }
        StringBuilder pinnedCard = new StringBuilder();
        if (pinned != null && !pinned.isEmpty()) {
            pinnedCard.append("<div class='card'><h2>Anclados</h2>"
                    + "<div class='grid'>");
            int shown = 0;
            for (String[] entry : pinned) {
                if (entry == null || entry.length < 2
                        || shown >= 12) continue;
                // Un favorito guardado con esquema raro no se pinta
                // como enlace (javascript:, intent:, data:).
                if (NetPolicy.browserHost(entry[1]) == null) continue;
                String title = entry[0] == null || entry[0].trim().isEmpty()
                        ? entry[1] : entry[0].trim();
                String favicon = faviconUrl(entry[1]);
                pinnedCard.append("<a class='site' href='")
                        .append(esc(entry[1]))
                        .append("'><span class='tile pinned'>")
                        .append(esc(fallbackLetter(title, entry[1])));
                if (!favicon.isEmpty()) {
                    pinnedCard.append("<img alt='' src='")
                            .append(esc(favicon))
                            .append("' onerror='this.remove()'>");
                }
                pinnedCard.append("</span><span class='name'>")
                        .append(esc(title)).append("</span></a>");
                shown++;
            }
            pinnedCard.append("</div></div>");
        }
        return "<html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,"
                + " initial-scale=1'>"
                + "<style>"
                + "*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}"
                + "body{margin:0;background:#0B0B0E;color:#fff;"
                + "font-family:sans-serif;padding:26px 18px 140px}"
                + ".brand{display:flex;align-items:center;gap:12px;"
                + "margin:2px 2px 20px}"
                + ".logo{width:56px;height:56px;border-radius:16px;"
                + "background:#0B0B0E;border:1px solid #8A6D1F;"
                + "display:flex;align-items:center;justify-content:center}"
                + ".wordmark{font-size:25px;font-weight:800;letter-spacing:.2px}"
                + ".wordmark b{color:#D4AF37}"
                + ".tagline{color:#B9B9C0;font-size:13px;margin-top:2px}"
                + ".search{display:flex;align-items:center;gap:8px;"
                + "background:#26262E;border:1px solid #454552;"
                + "border-radius:999px;padding:6px 8px 6px 14px;"
                + "box-shadow:0 10px 28px rgba(0,0,0,.45)}"
                + ".search .lens{color:#F2D57E;font-size:19px}"
                + ".search input{flex:1;min-width:0;background:transparent;"
                + "border:0;outline:0;color:#fff;font-size:14px;padding:12px 0}"
                + ".search input::placeholder{color:#9A9AA4}"
                + ".search button{background:#D4AF37;color:#111;border:0;"
                + "border-radius:999px;font-size:15px;font-weight:700;"
                + "padding:12px 14px;flex:none}"
                + ".card{background:linear-gradient(160deg,#202027,#151519);"
                + "border:1px solid #34343B;border-radius:28px;"
                + "padding:20px;margin-top:18px;"
                + "box-shadow:0 8px 24px rgba(0,0,0,.35)}"
                + ".card h2{margin:0 0 16px;font-size:18px;font-weight:700}"
                + ".grid{display:grid;grid-template-columns:repeat(4,1fr);"
                + "gap:18px 8px}"
                + ".site{display:flex;flex-direction:column;align-items:center;"
                + "gap:8px;text-decoration:none;color:#E8E8EC}"
                + ".tile{width:58px;height:58px;border-radius:18px;"
                + "background:#2E2E36;border:1px solid #454552;"
                + "display:flex;align-items:center;justify-content:center;"
                + "font-size:24px;font-weight:800;color:#F2D57E;"
                + "overflow:hidden;position:relative}"
                + ".tile svg{display:block;width:58px;height:58px}"
                + ".tile.pinned img{position:absolute;inset:0;width:100%;"
                + "height:100%;object-fit:contain;background:#fff;"
                + "padding:9px}"
                + ".site:active .tile{background:#3A2F10;border-color:#D4AF37}"
                + ".name{font-size:12px;color:#C9C9D1;text-align:center;"
                + "max-width:78px;white-space:nowrap;overflow:hidden;"
                + "text-overflow:ellipsis}"
                + ".stats{display:grid;grid-template-columns:1fr 1fr;gap:12px}"
                + ".stat{border-radius:20px;padding:16px 12px;text-align:center}"
                + ".stat.gold{background:#2A2110;border:1px solid #6B5716}"
                + ".stat.dark{background:#1E1E24;border:1px solid #34343B}"
                + ".num{font-size:34px;font-weight:800;line-height:1.1;"
                + "word-break:break-all}"
                + ".stat.gold .num{color:#F2D57E}"
                + ".lbl{color:#B9B9C0;font-size:12px;margin-top:6px;"
                + "line-height:1.35}"
                + ".savings{margin-top:12px;background:#1E1E24;"
                + "border:1px solid #34343B;border-radius:20px;"
                + "padding:14px 16px;color:#E8E8EC;font-size:14px;"
                + "line-height:1.7}"
                + ".savings b{color:#F2D57E}"
                + ".private{margin-top:18px;background:#2A2110;"
                + "border:1px solid #8A6D1F;border-radius:20px;"
                + "padding:14px 16px;color:#F2D57E;font-size:14px;"
                + "line-height:1.5}"
                + ".foot{margin-top:24px;text-align:center;color:#8E8E96;"
                + "font-size:12px;line-height:1.6}"
                + "</style></head><body>"
                + "<div class='brand'><div class='logo'>" + LOGO_SVG + "</div><div>"
                + "<div class='wordmark'>NavShield <b>Pro</b></div>"
                + "<div class='tagline'>Bloquea anuncios y rastreadores</div></div></div>"
                + "<form class='search' method='get' action='"
                + searchAction(engineIndex) + "' "
                + "onsubmit='return navshieldGo(this)'>"
                + "<span class='lens'><svg width='20' height='20' viewBox='0 0 24 24' fill='none' stroke='#F2D57E' stroke-width='2' stroke-linecap='round'><circle cx='10.6' cy='10.6' r='6.4'/><path d='M15.4 15.4 20.4 20.4'/></svg></span>"
                + "<input name='q' type='search' autocomplete='off' "
                + "placeholder='Busca o escribe un sitio'>"
                + "<button type='submit'>Buscar</button></form>"
                + (privateMode
                    ? "<div class='private'><b>Incógnito "
                      + "encendido.</b> No se guarda historial ni "
                      + "Registro. Al salir se borran cookies, caché "
                      + "y datos de esta sesión. Descargas y capturas "
                      + "que guardes sí quedan en el teléfono.</div>"
                    : "")
                + "<div class='card'><h2>Sitios top</h2>"
                + "<div class='grid'>" + sites + "</div></div>"
                + pinnedCard
                + "<div class='card'><h2>Estadísticas de protección</h2>"
                + "<div class='stats'>"
                + "<div class='stat gold'><div class='num'>"
                + fmt(total) + "</div><div class='lbl'>Anuncios y "
                + "rastreadores bloqueados en total</div></div>"
                + "<div class='stat dark'><div class='num'>"
                + fmt(today) + "</div><div class='lbl'>Bloqueados "
                + "hoy en todo tu teléfono</div></div></div>"
                + "<div class='savings'>"
                + "Datos ahorrados <b>"
                + SavingsPolicy.formatData(total) + "</b> (estimado)<br>"
                + "Tiempo ahorrado <b>"
                + SavingsPolicy.formatTime(total) + "</b> (estimado)<br>"
                + "En esta sesión del navegador: <b>"
                + fmt(session) + "</b> bloqueados</div></div>"
                + "<div class='foot'>NavShield Pro · gratis, sin pagos ni "
                + "anuncios propios<br>Proyecto de Edgar Giovani "
                + "Escamilla (@_egxgio)</div>"
                + "<script>function navshieldGo(f){"
                + "var s=f.q.value.trim();if(!s)return false;"
                + "if(/^[a-z][a-z0-9+.-]*:/i.test(s)"
                + "&&!/^https?:\\/\\//i.test(s))return true;"
                + "if(/^https?:\\/\\//i.test(s)){location.href=s;"
                + "return false;}"
                + "if(s.indexOf('//')===0)s=s.substring(2);"
                + "var hostPart=s.split('/')[0];"
                + "if(/^(localhost|127\\.\\d+\\.\\d+\\.\\d+|"
                + "192\\.168\\.\\d+\\.\\d+|10\\.\\d+\\.\\d+\\.\\d+)"
                + "(:\\d+)?$/i.test(hostPart))"
                + "{location.href='http://'+s;return false;}"
                + "if(s.indexOf(' ')<0&&s.indexOf('.')>0"
                + "&&s.charAt(0)!='.')"
                + "{var clean=s.replace(/\\.(\\/|$)/,'$1');"
                + "location.href='https://'+clean;return false;}"
                + "return true;}</script>"
                + "</body></html>";
    }

    // ---------- Atrás/recargar vc39 ----------
    static final int BACK_NONE = 0;
    static final int BACK_GO_BACK = 1;
    static final int BACK_HOME = 2;

    /** Página interna (inicio/lector/error, base about:blank). */
    static boolean isInternalUrl(String url) {
        return NetPolicy.browserHost(url) == null;
    }

    /** Atrás: si el destino sería una página interna vacía
     *  (about:blank sin contenido al volver), ir a inicio en vez
     *  de caer en blanco. Estando ya en interna sin historial
     *  real detrás, quedarse en inicio. */
    static int backAction(String currentUrl, String previousUrl,
                          boolean canGoBack) {
        return backAction(currentUrl, previousUrl, canGoBack, false);
    }

    static int backAction(String currentUrl, String previousUrl,
                          boolean canGoBack, boolean atHome) {
        // Ya en Inicio: Atrás sale, no oscila Inicio <-> página.
        if (atHome) return BACK_NONE;
        if (!canGoBack) {
            return isInternalUrl(currentUrl) ? BACK_HOME : BACK_NONE;
        }
        if (isInternalUrl(previousUrl)) return BACK_HOME;
        return BACK_GO_BACK;
    }

    /** Recargar en inicio recarga inicio (no about:blank). */
    static boolean reloadIsHome(String currentUrl) {
        return isInternalUrl(currentUrl);
    }
}
