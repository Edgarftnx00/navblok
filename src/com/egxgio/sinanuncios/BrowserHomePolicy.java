package com.egxgio.sinanuncios;

import java.util.Locale;

/**
 * Página de inicio del navegador NavShield Pro (v4.2): buscador grande,
 * sitios top y estadísticas de protección, en negro/dorado.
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

    private BrowserHomePolicy() {}

    /** Destino del formulario de búsqueda según el buscador elegido. */
    static String searchAction(int engineIndex) {
        switch (NetPolicy.clampSearchEngine(engineIndex)) {
            case 1: return "https://www.google.com/search";
            case 2: return "https://www.bing.com/search";
            default: return "https://duckduckgo.com/";
        }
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
        StringBuilder sites = new StringBuilder();
        for (String[] site : TOP_SITES) {
            sites.append("<a class='site' href='").append(site[1])
                    .append("'><span class='tile'>").append(site[2])
                    .append("</span><span class='name'>").append(site[0])
                    .append("</span></a>");
        }
        return "<html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,"
                + " initial-scale=1'>"
                + "<style>"
                + "*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}"
                + "body{margin:0;background:#0B0B0E;color:#fff;"
                + "font-family:sans-serif;padding:26px 18px 34px}"
                + ".brand{display:flex;align-items:center;gap:12px;"
                + "margin:2px 2px 20px}"
                + ".logo{width:56px;height:56px;border-radius:16px;"
                + "background:#0B0B0E;border:1px solid #8A6D1F;"
                + "display:flex;align-items:center;justify-content:center}"
                + ".wordmark{font-size:25px;font-weight:800;letter-spacing:.2px}"
                + ".wordmark b{color:#D4AF37}"
                + ".tagline{color:#B9B9C0;font-size:13px;margin-top:2px}"
                + ".search{display:flex;align-items:center;gap:10px;"
                + "background:#26262E;border:1px solid #454552;"
                + "border-radius:999px;padding:6px 8px 6px 20px;"
                + "box-shadow:0 10px 28px rgba(0,0,0,.45)}"
                + ".search .lens{color:#F2D57E;font-size:19px}"
                + ".search input{flex:1;min-width:0;background:transparent;"
                + "border:0;outline:0;color:#fff;font-size:16px;padding:12px 0}"
                + ".search input::placeholder{color:#9A9AA4}"
                + ".search button{background:#D4AF37;color:#111;border:0;"
                + "border-radius:999px;font-size:15px;font-weight:700;"
                + "padding:12px 18px}"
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
                + "font-size:24px;font-weight:800;color:#F2D57E}"
                + ".site:active .tile{background:#3A2F10;border-color:#D4AF37}"
                + ".name{font-size:12px;color:#C9C9D1;text-align:center}"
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
                + "<span class='lens'>🔎</span>"
                + "<input name='q' type='search' autocomplete='off' "
                + "placeholder='Busca o escribe un sitio'>"
                + "<button type='submit'>Buscar</button></form>"
                + (privateMode
                    ? "<div class='private'>🕶 <b>Modo privado "
                      + "encendido.</b> No se guarda historial. Al salir "
                      + "se borran cookies, caché y datos de esta "
                      + "sesión.</div>"
                    : "")
                + "<div class='card'><h2>Sitios top</h2>"
                + "<div class='grid'>" + sites + "</div></div>"
                + "<div class='card'><h2>Estadísticas de protección</h2>"
                + "<div class='stats'>"
                + "<div class='stat gold'><div class='num'>"
                + fmt(total) + "</div><div class='lbl'>Anuncios y "
                + "rastreadores bloqueados en total</div></div>"
                + "<div class='stat dark'><div class='num'>"
                + fmt(today) + "</div><div class='lbl'>Bloqueados "
                + "hoy en todo tu teléfono</div></div></div>"
                + "<div class='savings'>"
                + "💾 Datos ahorrados <b>"
                + SavingsPolicy.formatData(total) + "</b> (estimado)<br>"
                + "⏱ Tiempo ahorrado <b>"
                + SavingsPolicy.formatTime(total) + "</b> (estimado)<br>"
                + "🛡 En esta sesión del navegador: <b>"
                + fmt(session) + "</b> bloqueados</div></div>"
                + "<div class='foot'>NavShield Pro · gratis, sin pagos ni "
                + "anuncios propios<br>Proyecto de Edgar Giovani "
                + "Escamilla (@_egxgio)</div>"
                + "<script>function navshieldGo(f){"
                + "var s=f.q.value.trim();if(!s)return false;"
                + "if(/^https?:\\/\\//i.test(s)){location.href=s;"
                + "return false;}"
                + "if(s.indexOf(' ')<0&&s.indexOf('.')>0"
                + "&&s.charAt(0)!='.'"
                + "&&s.charAt(s.length-1)!='.')"
                + "{location.href='https://'+s;return false;}"
                + "return true;}</script>"
                + "</body></html>";
    }
}
