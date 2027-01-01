package com.egxgio.sinanuncios;

/**
 * Complementos propios del navegador NavShield Pro (sin tienda, sin extensiones
 * de otros navegadores, sin código remoto): scripts fijos escritos en la app que se
 * inyectan en la página abierta. Todo va en try/catch y es reversible:
 * apagar el interruptor quita el estilo inyectado.
 * Clase pura (sin Android) para probarla en JVM.
 */
final class BrowserAddons {
    private BrowserAddons() {}

    // ---------- Velocidad de video ----------
    static final double[] VIDEO_SPEEDS = {1.0, 1.5, 2.0};
    static final String[] VIDEO_SPEED_LABELS = {"1x", "1.5x", "2x"};

    static int clampVideoSpeedIndex(int index) {
        return (index >= 0 && index < VIDEO_SPEEDS.length) ? index : 0;
    }

    /** Solo velocidades conocidas; cualquier otra cae a 1x. */
    static double clampVideoSpeed(double rate) {
        for (double allowed : VIDEO_SPEEDS) {
            if (Math.abs(rate - allowed) < 0.001) return allowed;
        }
        return 1.0;
    }

    // ---------- Scripts fijos ----------

    private static String styleScript(String id, String css) {
        // css e id son constantes de la app, nunca texto del usuario.
        // Aun así se escapan comillas/barras: los selectores CSS llevan
        // comillas simples y sin escapar romperían la cadena JS.
        String safeCss = css.replace("\\", "\\\\").replace("'", "\\'");
        return "(function(){try{var old=document.getElementById('" + id + "');"
                + "if(old)old.remove();"
                + "var s=document.createElement('style');s.id='" + id + "';"
                + "s.textContent='" + safeCss + "';"
                + "(document.head||document.documentElement).appendChild(s);"
                + "return 'ok';}catch(e){return 'error';}})()";
    }

    private static String removeStyleScript(String id) {
        return "(function(){try{var old=document.getElementById('" + id + "');"
                + "if(old)old.remove();return 'ok';}catch(e){return 'error';}})()";
    }

    /**
     * Modo oscuro en páginas: invierte colores con filtro CSS y vuelve a
     * invertir imágenes/video para que no se vean en negativo. Reversible.
     */
    static String darkModeScript(boolean on) {
        if (!on) return removeStyleScript("navblok-dark");
        return styleScript("navblok-dark",
                "html{filter:invert(1) hue-rotate(180deg)!important;"
                + "background:#111!important}"
                + "img,video,canvas,iframe,picture,svg{"
                + "filter:invert(1) hue-rotate(180deg)!important}");
    }

    /**
     * Quitar huecos de anuncios: oculta contenedores de anuncios muy
     * conocidos por selectores seguros. No usa comodines amplios tipo
     * [class*='ad'] para no esconder contenido bueno (header, shadow…).
     */
    static String hideAdGapsScript(boolean on) {
        if (!on) return removeStyleScript("navblok-hide-ads");
        return styleScript("navblok-hide-ads",
                "ins.adsbygoogle,.adsbygoogle,"
                + "[id^='div-gpt-ad'],[id^='google_ads_'],"
                + "iframe[src*='doubleclick.net'],"
                + "iframe[src*='googlesyndication.com'],"
                + "[class~='ad-banner'],[class~='adsbox'],"
                + "[class~='advertisement'],[data-ad-slot],"
                + "[aria-label='Advertisement'],"
                + "[class~='ad-container'],[class~='ad-wrapper'],"
                + "[class~='ad-slot'],[class~='ads-container'],"
                + "[id^='ad-container'],[id^='ad-wrapper'],"
                + "[data-google-query-id],[data-ad-client],"
                + "iframe[src*='amazon-adsystem.com'],"
                + "iframe[src*='adnxs.com'],"
                + "iframe[src*='criteo.com'],"
                + "iframe[src*='taboola.com'],"
                + "iframe[src*='outbrain.com'],"
                // v4.3 bloqueo fuerte: reproductores y redes conocidas,
                // siempre selectores concretos (nada de [class*='ad']).
                + ".ytp-ad-overlay-container,.ytp-ad-image-overlay,"
                + ".ytp-ad-module,.ytp-ad-player-overlay,"
                + ".ytp-ad-action-interstitial,.ytp-ad-progress-list,"
                + ".video-ads,#companion-ad,ytm-companion-ad-renderer,"
                + "ytm-promoted-video-renderer,"
                + "ytm-promoted-sparkles-web-renderer,"
                + "#player-ads,#masthead-ad,ytd-ad-slot-renderer,"
                + "ytd-banner-promo-renderer,ytd-in-feed-ad-layout-renderer,"
                + "ytd-display-ad-renderer,ytd-promoted-sparkles-web-renderer,"
                + "[class~='ad'],[class~='ads'],[class~='banner-ad'],"
                + "[class~='ad-banner-top'],[id^='ad-slot'],"
                + "iframe[src*='adservice'],iframe[src*='popads'],"
                + "iframe[src*='propellerads'],iframe[src*='mgid.com'],"
                + "iframe[src*='adsterra'],[data-ad-format],[data-adunit]"
                + ""
                + "{display:none!important;height:0!important;"
                + "min-height:0!important;margin:0!important;"
                + "padding:0!important}");
    }


    /**
     * Quitar avisos de cookies (v4.0, corregido v4.1): esconde los
     * banners de consentimiento conocidos y los avisos flotantes que
     * hablan de cookies con botones de aceptar/rechazar. Solo esconde:
     * NUNCA pulsa Aceptar (ni ningún botón) por el usuario.
     * Reversible de verdad: apagarlo restaura lo escondido, quita las
     * marcas __navblokCookieHidden y devuelve el overflow original,
     * así volver a encenderlo en la misma página esconde otra vez.
     * No esconde modales legítimos: si hay campo de contraseña/correo,
     * texto de iniciar sesión, o es un diálogo centrado (role=dialog /
     * aria-modal) sin pinta clara de banner de cookies, se respeta.
     */
    static String cookieConsentScript(boolean on) {
        if (!on) {
            return "(function(){try{var st=window.__navblokCookies;"
                    + "if(st){if(st.obs)st.obs.disconnect();"
                    + "if(st.timer)clearInterval(st.timer);"
                    + "if(st.restore)st.restore();"
                    + "try{document.documentElement.style.overflow="
                    + "st.htmlOverflow||'';}catch(e){}"
                    + "try{if(document.body)document.body.style.overflow="
                    + "st.bodyOverflow||'';}catch(e){}"
                    + "window.__navblokCookies=null;}"
                    + "var old=document.getElementById('navblok-cookies');"
                    + "if(old)old.remove();"
                    + "return 'off';}catch(e){return 'error';}})()";
        }
        // Solo selectores de banners conocidos; nada amplio tipo
        // [aria-label*='cookie'] que pudiera tapar botones o modales
        // legítimos de privacidad que el usuario abrió a propósito.
        String css = "#onetrust-banner-sdk,#onetrust-consent-sdk,"
                + ".onetrust-pc-dark-filter,#qc-cmp2-container,"
                + ".qc-cmp2-container,.fc-consent-root,#didomi-host,"
                + ".didomi-popup-container,#CybotCookiebotDialog,"
                + "#cookiebot,.cookie-consent,#cookie-consent,"
                + ".cookie-banner,#cookie-banner,.cc-window,.cc-banner,"
                + "#gdpr-banner,.gdpr-banner,#consent-banner,"
                + ".consent-banner,[id*='cookie-consent'],"
                + "[class*='cookie-consent'],[id*='consent-banner'],"
                + "[class*='consent-banner']"
                + "{display:none!important}";
        String style = styleScript("navblok-cookies", css);
        String watcher = "(function(){try{"
            + "if(window.__navblokCookies){"
            + "if(window.__navblokCookies.sweep)"
            + "window.__navblokCookies.sweep();return 'on';}"
            + "var hidden=[];"
            + "var htmlOverflow=document.documentElement.style.overflow||'';"
            + "var bodyOverflow=(document.body"
            + "?document.body.style.overflow:'')||'';"
            + "function restore(){for(var i=0;i<hidden.length;i++){try{"
            + "hidden[i].el.style.display=hidden[i].display;"
            + "delete hidden[i].el.__navblokCookieHidden;}catch(e){}}"
            + "hidden=[];}"
            + "var WORDS=/(cookie|cookies|consentimiento)/i;"
            // Acción típica de banner; 'privacidad'/'configurar' a
            // secas no bastan (podría ser un modal legítimo).
            + "var ACT=/(aceptar|accept|rechazar|reject|allow all|"
            + "accept all|aceptar todo|solo necesarias|necessary only|"
            + "permitir cookies|allow cookies|gestionar cookies|"
            + "manage cookies)/i;"
            + "var LOGIN=/(iniciar sesi|sign in|log ?in|contrase|"
            + "password|crear cuenta|create account)/i;"
            + "function looksLikeBanner(el){try{"
            + "var cs=window.getComputedStyle(el);"
            + "if(cs.display==='none'||cs.visibility==='hidden')return false;"
            + "if(cs.position!=='fixed'&&cs.position!=='sticky'"
            + "&&cs.position!=='absolute')return false;"
            + "var r=el.getBoundingClientRect();"
            + "if(r.width<200||r.height<40)return false;"
            + "if(r.height>window.innerHeight*0.55)return false;"
            // Banner típico: pegado arriba/abajo o casi todo el ancho.
            // Un modal centrado legítimo no cumple esto.
            + "var atEdge=r.top<=8"
            + "||r.bottom>=window.innerHeight-8"
            + "||r.width>=window.innerWidth*0.92;"
            + "if(!atEdge)return false;"
            // Nunca tocar login/registro ni diálogos modales.
            + "if(el.querySelector('input[type=password],"
            + "input[type=email],input[type=tel]'))return false;"
            + "var role=(el.getAttribute&&el.getAttribute('role'))||'';"
            + "var modal=(el.getAttribute"
            + "&&el.getAttribute('aria-modal'))==='true';"
            + "var ident=((el.id||'')+' '+(el.className||'')).toLowerCase();"
            + "var cookieIdent=/(cookie|consent|gdpr)/.test(ident);"
            + "if((role==='dialog'||role==='alertdialog'||modal)"
            + "&&!cookieIdent)return false;"
            + "if(el.children&&el.children.length>14)return false;"
            + "var t=(el.textContent||'').slice(0,900);"
            + "if(t.length<20||t.length>750)return false;"
            + "if(!WORDS.test(t)||!ACT.test(t))return false;"
            + "if(LOGIN.test(t))return false;"
            + "var btns=el.querySelectorAll('button,a,[role=button]');"
            + "return btns.length>0&&btns.length<=8;}catch(e){return false;}}"
            + "var lastSweep=0;var sweeps=0;"
            + "function sweep(){try{var now=Date.now();"
            + "if(now-lastSweep<900)return;lastSweep=now;sweeps++;"
            // Salida temprana: ya se escondió el banner conocido por
            // CSS y van varias pasadas sin nada nuevo: no barrer todo
            // el DOM otra vez (coste en páginas con video).
            + "try{if(hidden.length>0&&sweeps>3)return;"
            + "if(sweeps>8&&!document.querySelector("
            + "'#onetrust-banner-sdk,#CybotCookiebotDialog,#didomi-host,"
            + ".fc-consent-root,#qc-cmp2-container,.cookie-banner,"
            + "#cookie-banner,.cc-window'))return;}catch(e){}"
            + "var nodes=document.querySelectorAll('div,section,aside,footer');"
            + "var hid=false;"
            + "var cap=Math.min(nodes.length,600);"
            + "for(var i=0;i<cap;i++){var el=nodes[i];"
            + "if(el.__navblokCookieHidden)continue;"
            + "if(looksLikeBanner(el)){"
            + "hidden.push({el:el,display:el.style.display||''});"
            + "el.__navblokCookieHidden=true;"
            + "el.style.setProperty('display','none','important');"
            + "hid=true;}}"
            // Banner conocido escondido por CSS: también liberar el
            // scroll que el banner había bloqueado.
            + "try{if(document.querySelector('#onetrust-banner-sdk,"
            + "#CybotCookiebotDialog,#didomi-host,.fc-consent-root,"
            + "#qc-cmp2-container,.cookie-banner,#cookie-banner,"
            + ".cc-window'))hid=true;}catch(e){}"
            + "if(hid){try{document.documentElement.style.overflow='auto';"
            + "if(document.body)document.body.style.overflow='auto';"
            + "}catch(e){}}"
            + "}catch(e){}}"
            + "sweep();"
            + "var obs=null;"
            + "try{obs=new MutationObserver(function(){sweep();});"
            + "obs.observe(document.documentElement,"
            + "{childList:true,subtree:true});}catch(e){}"
            + "var timer=setInterval(sweep,3000);"
            + "setTimeout(function(){clearInterval(timer);},20000);"
            + "window.__navblokCookies={obs:obs,timer:timer,"
            + "restore:restore,sweep:sweep,"
            + "htmlOverflow:htmlOverflow,bodyOverflow:bodyOverflow};"
            + "return 'on';}catch(e){return 'error';}})()";
        return style + ";" + watcher;
    }

    /** Incógnito: sin Service Workers ni Cache Storage nuevos
     *  (quedarían en el almacén compartido tras salir). */
    static String privateHardeningScript() {
        return "(function(){try{"
            + "if(navigator.serviceWorker){"
            + "navigator.serviceWorker.register=function(){"
            + "return Promise.reject(new Error('private'));};}"
            + "if(window.caches){caches.open=function(){"
            + "return Promise.reject(new Error('private'));};}"
            + "return 'on';}catch(e){return 'error';}})()";
    }

    /** Aplica los interruptores persistentes al cargar cada página. */
    static String applyOnLoadScript(boolean darkMode, boolean hideAdGaps) {
        return applyOnLoadScript(darkMode, hideAdGaps, true);
    }

    static String applyOnLoadScript(boolean darkMode, boolean hideAdGaps,
                                    boolean fastAds) {
        return applyOnLoadScript(darkMode, hideAdGaps, fastAds, true);
    }

    static String applyOnLoadScript(boolean darkMode, boolean hideAdGaps,
                                    boolean fastAds, boolean cookieConsent) {
        return applyOnLoadScript(darkMode, hideAdGaps, fastAds,
                cookieConsent, true);
    }

    static String applyOnLoadScript(boolean darkMode, boolean hideAdGaps,
                                    boolean fastAds, boolean cookieConsent,
                                    boolean strongAds) {
        return applyOnLoadScript(darkMode, hideAdGaps, fastAds,
                cookieConsent, strongAds, "");
    }

    static String applyOnLoadScript(boolean darkMode, boolean hideAdGaps,
                                    boolean fastAds, boolean cookieConsent,
                                    boolean strongAds, String bridgeNonce) {
        return privacyHardeningScript() + ";" + darkModeScript(darkMode)
                + ";" + hideAdGapsScript(hideAdGaps)
                + ";" + fastAdsScript(fastAds)
                + ";" + cookieConsentScript(cookieConsent)
                + ";" + strongAdsScript(strongAds)
                + ";" + playerAdsScript(strongAds)
                + ";" + backgroundPlayScript(false, true)
                + ";" + videoWatcherScript(bridgeNonce)
                + ";" + passwordWarningScript(bridgeNonce);
    }


    /**
     * Endurecimiento de privacidad del navegador (v4.3 ataques):
     * - WebRTC apagado: sin cámara/micrófono web, una página no
     *   necesita RTCPeerConnection y este puede filtrar IP local.
     * - Portapapeles: la página no lee ni sobrescribe sin gesto.
     * - Minería: globales de mineros conocidos fuera y workers con
     *   nombre de minero no arrancan. No promete frenar todo
     *   cryptojacking (la lista NoCoin bloquea dominios); es una
     *   red extra sin romper páginas normales.
     * - Huella: se reduce lo obvio (hardwareConcurrency redondeado
     *   y deviceMemory fuera) sin fingir anonimato total.
     */
    static String privacyHardeningScript() {
        return "(function(){try{"
            + "if(window.__navblokPrivacy)return 'on';"
            + "window.__navblokPrivacy=true;"
            + "try{Object.defineProperty(window,'RTCPeerConnection',"
            + "{configurable:true,get:function(){return undefined;}});"
            + "Object.defineProperty(window,'webkitRTCPeerConnection',"
            + "{configurable:true,get:function(){return undefined;}});"
            + "if(navigator.mediaDevices){"
            + "navigator.mediaDevices.getUserMedia=function(){"
            + "return Promise.reject(new Error('denied'));};"
            + "navigator.mediaDevices.enumerateDevices=function(){"
            + "return Promise.resolve([]);};}}catch(e){}"
            + "try{if(navigator.clipboard){"
            + "navigator.clipboard.read=function(){"
            + "return Promise.reject(new Error('denied'));};"
            + "navigator.clipboard.readText=function(){"
            + "return Promise.reject(new Error('denied'));};"
            + "var wt=navigator.clipboard.writeText"
            + "?navigator.clipboard.writeText.bind(navigator.clipboard)"
            + ":null;"
            + "if(wt)navigator.clipboard.writeText=function(t){"
            + "if(!(navigator.userActivation"
            + "&&navigator.userActivation.isActive))"
            + "return Promise.reject(new Error('denied'));"
            + "return wt(t);};}}catch(e){}"
            + "try{['CoinHive','CoinImp','CryptoLoot','deepMiner',"
            + "'JSEcoin','miner','_miner'].forEach(function(k){"
            + "try{Object.defineProperty(window,k,{configurable:true,"
            + "get:function(){return undefined;},"
            + "set:function(){}});}catch(e){}});"
            + "var OW=window.Worker;"
            + "if(OW){window.Worker=function(u,o){"
            + "var s=String(u||'').toLowerCase();"
            + "if(/(coinhive|cryptoloot|coinimp|jsecoin|miner|"
            + "cryptonight|webminer)/.test(s))"
            + "throw new Error('blocked');"
            + "return new OW(u,o);};"
            + "window.Worker.prototype=OW.prototype;}}catch(e){}"
            + "try{Object.defineProperty(navigator,'hardwareConcurrency',"
            + "{configurable:true,get:function(){return 4;}});"
            + "Object.defineProperty(navigator,'deviceMemory',"
            + "{configurable:true,get:function(){return undefined;}});"
            + "}catch(e){}"
            + "return 'on';}catch(e){return 'error';}})()";
    }

    /**
     * Aviso antes de contraseña (v4.3): avisa a la app cuando un
     * campo de contraseña recibe foco o se intenta enviar. No lee ni
     * manda el valor escrito; la app decide con la URL real de la
     * pestaña si el sitio parece falso.
     */
    static String passwordWarningScript() {
        return passwordWarningScript("");
    }

    static String passwordWarningScript(String nonce) {
        String n = nonce == null ? "" : nonce;
        return "(function(){try{var NB_NONCE='" + n + "';"
            + "if(window.__navblokPasswordWarn)return 'on';" 
            + "function hit(ev){try{var t=ev.target;"
            + "if(t&&t.type&&String(t.type).toLowerCase()==='password'"
            + "&&window.NavShieldSecurity"
            + "&&NavShieldSecurity.onPasswordField)"
            + "NavShieldSecurity.onPasswordField(NB_NONCE);}catch(e){}}"
            + "document.addEventListener('focusin',hit,true);" 
            + "document.addEventListener('submit',function(ev){try{"
            + "if(ev.target&&ev.target.querySelector"
            + "&&ev.target.querySelector('input[type=password]')"
            + "&&window.NavShieldSecurity"
            + "&&NavShieldSecurity.onPasswordField)"
            + "NavShieldSecurity.onPasswordField(NB_NONCE);}catch(e){}},true);" 
            + "window.__navblokPasswordWarn=true;return 'on';"
            + "}catch(e){return 'error';}})()";
    }

    /**
     * Scripts tempranos (v4.3): se inyectan al empezar a cargar la
     * página, antes de que el reproductor pida sus datos. Sin esto,
     * la limpieza de anuncios del reproductor y el truco de
     * visibilidad llegaban tarde (la página ya había recibido los
     * anuncios y ya había pausado al salir de la app).
     */
    static String earlyScript(boolean strongAds) {
        return earlyScript(strongAds, "");
    }

    static String earlyScript(boolean strongAds, String bridgeNonce) {
        // Contraseña también temprano: en página lenta el aviso
        // llegaba tras onPageFinished, ya con la clave escrita.
        // Bloqueo fuerte también temprano (idempotente): entre
        // onPageStarted y onPageFinished la página creaba
        // iframes/popunder/prefetch sin vigilante.
        return privacyHardeningScript() + ";" + playerAdsScript(strongAds)
                + ";" + strongAdsScript(strongAds)
                + ";" + backgroundPlayScript(false, true)
                + ";" + videoWatcherScript(bridgeNonce)
                + ";" + passwordWarningScript(bridgeNonce);
    }

    /**
     * Anuncios del reproductor web (v4.3, bloqueo dentro del dominio):
     * los anuncios de video no vienen de otro dominio, vienen en los
     * datos del propio reproductor (adPlacements / playerAds /
     * adSlots). Este script propio los retira de esos datos antes de
     * que el reproductor los use: en los datos iniciales de la página
     * y en las respuestas del reproductor que la página pide después.
     * Nunca toca los datos del video (streamingData/videoDetails).
     * Si algo no se entiende, se deja tal cual: el video manda y la
     * red de seguridad (silencio + 8x + Saltar) sigue detrás.
     * Apagarlo deja de limpiar desde ese momento; lo ya cargado se
     * limpia al recargar, como en cualquier bloqueador de página.
     */
    static String playerAdsScript(boolean on) {
        if (!on) {
            return "(function(){try{window.__navblokPruneOff=true;"
                    + "return 'off';}catch(e){return 'error';}})()";
        }
        return "(function(){try{"
            + "window.__navblokPruneOff=false;"
            + "if(window.__navblokPrune){"
            + "try{window.__navblokPrune.prune("
            + "window.ytInitialPlayerResponse,0);}catch(e){}"
            + "return 'on';}"
            + "var KEYS={adPlacements:1,playerAds:1,adSlots:1,"
            + "adBreakHeartbeatParams:1,playerAdParams:1,"
            + "adBreakParams:1,companionAds:1,adParams:1,"
            + "adBreakServiceParams:1,adPlacementRenderer:1,"
            + "instreamVideoAdRenderer:1,linearAdSequenceRenderer:1};"
            + "function prune(o,d){try{"
            + "if(!o||typeof o!=='object'||d>24)return o;"
            + "if(Array.isArray(o)){for(var i=0;i<o.length;i++)"
            + "prune(o[i],d+1);return o;}"
            + "for(var k in o){if(KEYS[k]){try{delete o[k];}catch(e){}}"
            + "else if((k==='player_response'||k==='playerResponse')"
            + "&&typeof o[k]==='string'){try{var parsed=JSON.parse(o[k]);"
            + "prune(parsed,d+1);o[k]=JSON.stringify(parsed);}catch(e){}}"
            + "else prune(o[k],d+1);}"
            + "return o;}catch(e){return o;}}"
            // Solo el endpoint player: podar next/browse/search
            // tocaba datos de navegación y podía pausar/romper.
            + "function isPlayerUrl(url){return /\\/youtubei\\/v1\\/"
            + "player(\\?|\\/|$)/.test(url||'');}"
            + "function isJsonResponse(resp){try{var ct='';"
            + "if(resp&&resp.headers&&resp.headers.get)"
            + "ct=resp.headers.get('content-type')||'';"
            + "return /json/i.test(ct);}catch(e){return false;}}"
            + "function pruneText(txt){try{var data=JSON.parse(txt);"
            + "prune(data,0);return JSON.stringify(data);}"
            + "catch(e){return txt;}}"
            // Datos iniciales: atrapar la asignación y limpiar antes
            // de que el reproductor los lea.
            + "function trap(name){try{var cur=window[name];"
            + "if(cur)prune(cur,0);"
            + "Object.defineProperty(window,name,{configurable:true,"
            + "enumerable:true,get:function(){return cur;},"
            + "set:function(v){cur=window.__navblokPruneOff?v:prune(v,0);}});"
            + "}catch(e){}}"
            + "trap('ytInitialPlayerResponse');"
            + "try{if(window.ytplayer)prune(window.ytplayer,0);}catch(e){}"
            + "setTimeout(function(){try{prune("
            + "window.ytInitialPlayerResponse,0);"
            + "if(window.ytplayer)prune(window.ytplayer,0);}catch(e){}},300);"
            + "setTimeout(function(){try{prune("
            + "window.ytInitialPlayerResponse,0);"
            + "if(window.ytplayer)prune(window.ytplayer,0);}catch(e){}},1200);"
            // Respuestas del reproductor pedidas después (siguiente
            // video, autoplay): limpiar el JSON antes de entregarlo.
            + "if(window.fetch&&!window.__navblokFetchWrapped){"
            + "window.__navblokFetchWrapped=true;"
            + "var origFetch=window.fetch;"
            + "window.fetch=function(input,init){"
            + "var url='';try{url=(typeof input==='string')?input:"
            + "(input&&input.url)||'';}catch(e){}"
            + "var p=origFetch.apply(this,arguments);"
            + "if(window.__navblokPruneOff||!p||!p.then)return p;"
            + "if(!isPlayerUrl(url))return p;"
            + "return p.then(function(resp){try{"
            + "if(!resp||!resp.ok||!resp.clone)return resp;"
            + "if(!isJsonResponse(resp))return resp;"
            + "return resp.clone().text().then(function(txt){try{"
            + "var headers=new Headers(resp.headers);"
            + "headers.delete('content-length');"
            + "headers.delete('content-encoding');"
            + "return new Response(pruneText(txt),"
            + "{status:resp.status,statusText:resp.statusText,"
            + "headers:headers});"
            + "}catch(e){return resp;}})"
            + ".catch(function(){return resp;});"
            + "}catch(e){return resp;}});};}" 
            // El reproductor móvil también pide datos por XHR, no solo
            // fetch: sin esto el anuncio se colaba por esa puerta.
            + "if(window.XMLHttpRequest&&!window.__navblokXhrWrapped){"
            + "window.__navblokXhrWrapped=true;"
            + "var origOpen=XMLHttpRequest.prototype.open;"
            + "var origSend=XMLHttpRequest.prototype.send;"
            + "XMLHttpRequest.prototype.open=function(method,url){"
            + "try{this.__navblokUrl=String(url||'');}catch(e){}"
            + "return origOpen.apply(this,arguments);};"
            + "XMLHttpRequest.prototype.send=function(){"
            + "var xhr=this;"
            + "if(!window.__navblokPruneOff&&isPlayerUrl(xhr.__navblokUrl)){"
            + "try{var done=false;"
            + "var clean=function(){try{if(done||xhr.readyState!==4)return;"
            + "done=true;var type=xhr.responseType||'';"
            + "if(type!==''&&type!=='text'&&type!=='json')return;"
            + "var ct='';try{ct=xhr.getResponseHeader('content-type')"
            + "||'';}catch(e){}"
            + "if(type!=='json'&&!/json/i.test(ct))return;"
            + "var raw='';try{var dd=Object.getOwnPropertyDescriptor("
            + "XMLHttpRequest.prototype,'responseText');"
            + "raw=(dd&&dd.get?dd.get.call(xhr):'')||'';}catch(e){}" 
            + "if(!raw)return;var cleaned=pruneText(raw);"
            + "if(cleaned===raw)return;"
            + "xhr.__navblokCleanedText=cleaned;"
            + "if(type==='json'){try{xhr.__navblokCleanedResp="
            + "JSON.parse(cleaned);}catch(e){xhr.__navblokCleanedResp=null;}}"
            + "else xhr.__navblokCleanedResp=cleaned;" 
            + "}catch(e){}};"
            + "try{var proto=XMLHttpRequest.prototype;"
            + "var dText=Object.getOwnPropertyDescriptor(proto,'responseText');"
            + "var dResp=Object.getOwnPropertyDescriptor(proto,'response');"
            + "if(dText&&dText.get)Object.defineProperty(xhr,'responseText',"
            + "{configurable:true,get:function(){clean();"
            + "return xhr.__navblokCleanedText!==undefined"
            + "?xhr.__navblokCleanedText:dText.get.call(xhr);}});"
            + "if(dResp&&dResp.get)Object.defineProperty(xhr,'response',"
            + "{configurable:true,get:function(){clean();"
            + "return xhr.__navblokCleanedResp!==undefined"
            + "?xhr.__navblokCleanedResp:dResp.get.call(xhr);}});"
            + "}catch(e){}"
            + "xhr.addEventListener('readystatechange',clean,true);"
            + "xhr.addEventListener('load',clean,true);" 
            + "}catch(e){}}"
            + "return origSend.apply(this,arguments);};}"
            + "window.__navblokPrune={prune:prune};"
            + "return 'on';}catch(e){return 'error';}})()";
    }

    /**
     * Anuncios rapidísimos (solo navegador NavShield Pro, no apps oficiales):
     * vigila la página y, solo si hay marcas visibles de anuncio en un
     * reproductor web, silencia el video, lo pone a 8x y pulsa Saltar
     * cuando ese botón existe y está visible. Al terminar el anuncio
     * restaura velocidad, volumen y silencio originales; el video
     * normal nunca se acelera. Implementación propia, sin código de
     * otros proyectos. Apagarlo detiene el vigilante y restaura todo.
     */
    static String fastAdsScript(boolean on) {
        if (!on) {
            return "(function(){try{var st=window.__navblokFastAds;"
                    + "if(st){if(st.timer)clearInterval(st.timer);"
                    + "if(st.restoreAll)st.restoreAll();"
                    + "window.__navblokFastAds=null;}"
                    + "return 'off';}catch(e){return 'error';}})()";
        }
        return "(function(){try{"
            + "if(window.__navblokFastAds&&window.__navblokFastAds.timer)"
            + "return 'on';"
            + "var AD='.ytp-ad-player-overlay,.ytp-ad-text,"
            + ".ytp-ad-preview-text,.ytp-ad-simple-ad-badge,"
            + ".ytp-ad-badge,.ad-showing,.ad-interrupting';"
            + "var SKIP='.ytp-skip-ad-button,.ytp-ad-skip-button,"
            + ".ytp-ad-skip-button-modern,.ytp-ad-skip-button-slot,"
            + ".videoAdUiSkipButton,.ima-skip-button,"
            + "[class~=skip-ad-button],[class*=skip-ad],"
            + "button[aria-label*=Saltar],button[aria-label*=Skip]';"
            + "var touched=[];"
            + "function visible(el){try{if(!el)return false;"
            + "var r=el.getBoundingClientRect();"
            + "if(r.width<=0||r.height<=0)return false;"
            + "if(r.bottom<=0||r.right<=0"
            + "||r.top>=(window.innerHeight||0)"
            + "||r.left>=(window.innerWidth||0))return false;"
            + "var node=el;"
            + "while(node&&node!==document.documentElement){"
            + "var cs=window.getComputedStyle(node);"
            + "if(cs.display==='none'||cs.visibility==='hidden'"
            + "||cs.opacity==='0')return false;"
            + "node=node.parentElement;}"
            + "return true;}catch(e){return false;}}" 
            + "function anyVisible(sel){var n=document.querySelectorAll(sel);"
            + "for(var i=0;i<n.length;i++)if(visible(n[i]))return true;"
            + "return false;}"
            + "function restore(v){try{if(v&&v.__navblokOrig){"
            + "v.playbackRate=v.__navblokOrig.rate;"
            + "v.volume=v.__navblokOrig.volume;"
            + "v.muted=v.__navblokOrig.muted;"
            + "v.style.opacity=v.__navblokOrig.opacity||'';"
            + "v.__navblokOrig=null;}}catch(e){}}"
            + "function restoreAll(){for(var i=0;i<touched.length;i++)"
            + "restore(touched[i]);touched=[];}"
            // v3.7: el anuncio debe estar en el MISMO reproductor que
            // este video (clase de anuncio en un ancestro cercano o
            // marca/botón Saltar dentro de un contenedor del tamaño
            // del video). Antes cualquier anuncio en la página
            // aceleraba y silenciaba TODOS los videos.
            + "function playerRoot(v){var el=v;var vr=v.getBoundingClientRect();"
            + "var best=v.parentElement||v;"
            + "for(var i=0;i<12&&el;i++){"
            + "var c=' '+(el.className||'')+' ';"
            + "if(/html5-video-player|movie_player|video-player|player-container/"
            + ".test(c))return el;"
            + "if(i>0&&el.getBoundingClientRect){var r=el.getBoundingClientRect();"
            + "if(r.width>0&&r.width<=vr.width*1.35+40"
            + "&&r.height>0&&r.height<=vr.height*1.8+80)best=el;}"
            + "el=el.parentElement;}return best;}"
            // vc39: anuncio solo con marca VISIBLE en el propio
            // reproductor: clase ad-showing/ad-interrupting en un
            // ancestro del video, o marca/Saltar VISIBLE dentro de
            // su reproductor. Nodos ocultos (nuestros cosméticos
            // esconden marcas viejas) y texto en la raíz ya no
            // cuentan: eso aceleraba/silenciaba el video principal
            // y parecía que se pausaba solo. En duda, no tocar.
            + "function anyVisibleIn(root,sel){try{"
            + "var n=root.querySelectorAll(sel);"
            + "for(var i=0;i<n.length;i++)if(visible(n[i]))return true;"
            + "}catch(e){}return false;}"
            + "function adForVideo(v){var root=playerRoot(v);var el=v;"
            + "for(var i=0;i<12&&el;i++){"
            + "var c=' '+(el.className||'')+' ';"
            + "if(/[-_ ](ad-showing|ad-interrupting)[-_ ]/.test(c))"
            + "return true;"
            + "if(el===root)break;el=el.parentElement;}"
            + "if(anyVisibleIn(root,SKIP))return true;"
            + "return anyVisibleIn(root,"
            + "'.ytp-ad-player-overlay,.ytp-ad-text,"
            + ".ytp-ad-preview-text,.ytp-ad-simple-ad-badge,"
            + ".ytp-ad-badge');}"
            + "function clickSkipIn(root){try{"
            + "var btns=root.querySelectorAll(SKIP);"
            + "for(var i=0;i<btns.length;i++){"
            + "if(visible(btns[i])&&!btns[i].disabled){"
            + "try{btns[i].click();return true;}catch(e){}}}"
            + "}catch(e){}return false;}"
            + "function tick(){try{"
            // Sin video en la página no hay nada que acelerar.
            + "var videos=document.querySelectorAll('video');"
            + "if(!videos.length)return;"
            // Compañero Patrocinado junto al video: fuera.
            + "var comp=document.querySelectorAll("
            + "'.ytp-ad-action-interstitial,.ytp-ad-module,"
            + "ytm-companion-ad-renderer,#companion-ad');"
            + "for(var c2=0;c2<comp.length;c2++)try{"
            + "comp[c2].style.setProperty('display','none','important');"
            + "}catch(e){}"
            + "for(var j=0;j<videos.length;j++){var v=videos[j];"
            + "var vr=v.getBoundingClientRect();"
            + "if(vr.width<=0||vr.height<=0||!adForVideo(v)){"
            + "restore(v);continue;}"
            + "var root=playerRoot(v);"
            + "var closers=root.querySelectorAll("
            + "'.ytp-ad-overlay-close-button,.ytp-ad-overlay-close-container');"
            + "for(var c=0;c<closers.length;c++)if(visible(closers[c]))"
            + "{try{closers[c].click();}catch(e){}}"
            + "clickSkipIn(root);"
            + "if(!v.__navblokOrig){"
            + "v.__navblokOrig={rate:v.playbackRate||1,"
            + "volume:(typeof v.volume==='number'?v.volume:1),"
            + "muted:!!v.muted,opacity:v.style.opacity||''};"
            + "touched.push(v);}"
            // Si se coló: no se ve ni se escucha normal. Negro,
            // silencio y 8x hasta que caiga o se pueda saltar.
            + "v.muted=true;v.volume=0;v.style.opacity='0';"
            + "try{v.playbackRate=8;}catch(e){"
            + "try{v.playbackRate=4;}catch(e2){}}}"
            + "}catch(e){}}"
            + "var timer=setInterval(tick,350);tick();"
            + "try{document.addEventListener('play',function(){"
            + "setTimeout(tick,30);},true);}catch(e){}"
            + "window.__navblokFastAds={timer:timer,restoreAll:restoreAll};"
            + "return 'on';}catch(e){return 'error';}})()";
    }

    /** Velocidad para todos los videos HTML5 de la página. */
    static String videoSpeedScript(double rate) {
        double safe = clampVideoSpeed(rate);
        String rateText = safe == 1.0 ? "1" : (safe == 1.5 ? "1.5" : "2");
        return "(function(){try{var v=document.querySelectorAll('video');"
                + "for(var i=0;i<v.length;i++){v[i].playbackRate=" + rateText + ";}"
                + "return ''+v.length;}catch(e){return '0';}})()";
    }


    /**
     * Bloqueo fuerte del navegador (v4.3): además de la lista DNS y
     * los huecos escondidos, vigila la página y retira iframes y
     * contenedores de redes de anuncios conocidas que aparezcan
     * después de cargar, y frena ventanas emergentes (popunders):
     * window.open solo pasa si viene de un toque real en un enlace
     * hace menos de un segundo. Reversible al apagar: deja de vigilar
     * y devuelve window.open original (lo ya retirado no vuelve hasta
     * recargar, como en cualquier bloqueador cosmético).
     */
    static String strongAdsScript(boolean on) {
        if (!on) {
            return "(function(){try{var st=window.__navblokStrongAds;"
                    + "if(st){if(st.timer)clearInterval(st.timer);"
                    + "if(st.obs)st.obs.disconnect();"
                    + "if(st.tapHandler)try{document.removeEventListener("
                    + "'pointerdown',st.tapHandler,true);}catch(e){}"
                    + "if(st.origOpen)window.open=st.origOpen;"
                    + "window.__navblokStrongAds=null;}"
                    + "return 'off';}catch(e){return 'error';}})()";
        }
        return "(function(){try{"
            + "if(window.__navblokStrongAds)return 'on';"
            + "var ADSRC=/(doubleclick\\.net|googlesyndication\\.com|"
            + "googleadservices\\.com|amazon-adsystem\\.com|adnxs\\.com|"
            + "criteo\\.|taboola\\.com|outbrain\\.com|popads\\.|"
            + "propellerads\\.|adsterra\\.|mgid\\.com|exoclick\\.|"
            + "juicyads\\.|trafficjunky\\.)/i;"
            + "var SEL='ins.adsbygoogle,[id^=div-gpt-ad],"
            + "[data-ad-slot],[data-ad-client],.ytp-ad-overlay-container,"
            + ".ytp-ad-module,.ytp-ad-action-interstitial,.video-ads,"
            + "#companion-ad,ytm-companion-ad-renderer,"
            + "ytm-promoted-video-renderer,"
            + "ytm-promoted-sparkles-web-renderer,"
            + "#player-ads,#masthead-ad,ytd-ad-slot-renderer,"
            + "ytd-banner-promo-renderer,ytd-in-feed-ad-layout-renderer';"
            + "var lastSweep=0;"
            + "function adHost(u){try{return ADSRC.test("
            + "new URL(u,location.href).hostname);}catch(e){return false;}}"
            + "function sweep(){try{var now=Date.now();"
            + "if(now-lastSweep<700)return;lastSweep=now;"
            + "var fr=document.querySelectorAll('iframe');"
            + "for(var i=0;i<fr.length;i++){var src=fr[i].src||'';"
            + "if(adHost(src)){try{fr[i].remove();}catch(e){}}}"
            + "var lk=document.querySelectorAll('link[rel]');"
            + "for(var k=0;k<lk.length;k++){var rel="
            + "(lk[k].rel||'').toLowerCase();"
            + "if((rel.indexOf('prefetch')>=0||rel.indexOf('prerender')>=0"
            + "||rel.indexOf('preconnect')>=0"
            + "||rel.indexOf('dns-prefetch')>=0)&&adHost(lk[k].href||''))"
            + "{try{lk[k].remove();}catch(e){}}}"
            + "var nodes=document.querySelectorAll(SEL);"
            + "for(var j=0;j<nodes.length;j++){"
            + "try{nodes[j].style.setProperty('display','none','important');"
            + "}catch(e){}}"
            + "}catch(e){}}"
            + "var lastTap=0;"
            + "var tapHandler=function(ev){try{var t=ev.target;"
            + "if(t&&t.closest&&t.closest('a[href],button,input,"
            + "[role=button]'))lastTap=Date.now();}catch(e){}};"
            + "document.addEventListener('pointerdown',tapHandler,true);"
            + "var origOpen=window.open;"
            + "window.open=function(){"
            + "var gestured=false;try{gestured=!!(navigator.userActivation"
            + "&&navigator.userActivation.isActive);}catch(e){}"
            + "if((gestured||Date.now()-lastTap<1500)&&origOpen)"
            + "return origOpen.apply(window,arguments);"
            + "return null;};"
            + "var origWS=window.WebSocket;"
            + "if(origWS&&!window.__navblokWS){window.__navblokWS=true;"
            + "window.WebSocket=function(u,p){"
            + "if(adHost(String(u||'').replace(/^wss?:/i,'https:'))){"
            + "var dead={readyState:3,send:function(){},close:function(){},"
            + "addEventListener:function(){},removeEventListener:function(){}};"
            + "setTimeout(function(){try{if(dead.onclose)dead.onclose({});}"
            + "catch(e){}},0);return dead;}"
            + "return p!==undefined?new origWS(u,p):new origWS(u);};"
            + "window.WebSocket.prototype=origWS.prototype;"
            + "window.WebSocket.CONNECTING=0;window.WebSocket.OPEN=1;"
            + "window.WebSocket.CLOSING=2;window.WebSocket.CLOSED=3;}"
            + "sweep();"
            + "var obs=null;"
            + "try{obs=new MutationObserver(function(){sweep();});"
            + "obs.observe(document.documentElement,"
            + "{childList:true,subtree:true});}catch(e){}"
            + "var timer=setInterval(sweep,2000);"
            + "window.__navblokStrongAds={timer:timer,obs:obs,"
            + "origOpen:origOpen,tapHandler:tapHandler};"
            + "return 'on';}catch(e){return 'error';}})()";
    }

    /**
     * Vigilante de video (v4.3): avisa a la app (puente
     * NavShieldVideo) si hay un video reproduciéndose y su tamaño,
     * para la pantalla flotante y el segundo plano. Escucha los
     * eventos play/pause del video (aviso inmediato, no solo el
     * temporizador) y recuerda cuándo sonaba cada video, para poder
     * reanudarlo si la página lo pausa al salir de la app.
     * Solo lee el estado de los <video>; no manda nada fuera.
     */
    static String videoWatcherScript() {
        return videoWatcherScript("");
    }

    static String videoWatcherScript(String nonce) {
        String n = nonce == null ? "" : nonce;
        return "(function(){try{var NB_NONCE='" + n + "';"
            + "if(window.__navblokVideoWatch){" 
            + "if(window.__navblokVideoWatch.report)"
            + "window.__navblokVideoWatch.report();return 'on';}"
            + "var last='';"
            + "function report(){try{"
            + "var vs=document.querySelectorAll('video');"
            + "var playing=false,ended=false,w=0,h=0,best=null,bestArea=-1;"
            + "for(var i=0;i<vs.length;i++){var v=vs[i];"
            + "if(v.ended&&v.__navblokLastPlaying)ended=true;"
            + "var r0=v.getBoundingClientRect();"
            + "var audible=!v.muted&&(v.volume||0)>0;"
            + "var real=r0.width>=160&&r0.height>=90"
            + "&&(audible||v.__navblokUserPlayed);"
            + "if(real&&!v.paused&&!v.ended&&v.readyState>=2){"
            + "v.__navblokLastPlaying=Date.now();playing=true;ended=false;"
            + "var r=r0;"
            + "var area=Math.max(0,r.width)*Math.max(0,r.height);"
            + "if(area>bestArea){bestArea=area;best=v;}}}" 
            + "var l=0,t=0,ri=0,b=0;"
            + "if(best){w=best.videoWidth||best.clientWidth||0;"
            + "h=best.videoHeight||best.clientHeight||0;"
            + "var br=best.getBoundingClientRect();"
            + "l=Math.round(br.left);t=Math.round(br.top);"
            + "ri=Math.round(br.right);b=Math.round(br.bottom);}"
            + "var vw=Math.round(window.innerWidth||0);"
            + "var vh=Math.round(window.innerHeight||0);"
            + "var key=playing+'|'+ended+'|'+w+'x'+h+'|'+l+','+t+','+ri+','+b"
            + "+'|'+vw+'x'+vh;"
            + "if(key!==last){last=key;"
            + "if(window.NavShieldVideo&&NavShieldVideo.onVideoState)"
            + "NavShieldVideo.onVideoState(NB_NONCE,playing,ended,w,h,l,t,ri,b,vw,vh);}" 
            + "}catch(e){}}"
            + "try{document.addEventListener('pointerdown',function(ev){"
            + "try{var t=ev.target;"
            + "if(t&&t.tagName==='VIDEO')t.__navblokUserPlayed=true;"
            + "}catch(e){}},true);}catch(e){}"
            + "var evs=['play','playing','pause','ended','loadedmetadata'];" 
            + "for(var e2=0;e2<evs.length;e2++)try{"
            + "document.addEventListener(evs[e2],function(){"
            + "setTimeout(report,60);},true);}catch(e){}"
            + "var timer=setInterval(report,500);report();"
            + "window.__navblokVideoWatch={timer:timer,report:report};"
            + "return 'on';}catch(e){return 'error';}})()";
    }

    /**
     * Segundo plano (v4.3 corregido): el truco de visibilidad se
     * instala TEMPRANO (al cargar la página, desarmado) y solo se
     * arma cuando el usuario sale con un video sonando. Antes se
     * inyectaba al salir, cuando la página ya había recibido el
     * aviso de ocultarse y ya había pausado el video.
     * Armado: la página cree que sigue visible, los avisos de
     * ocultarse no llegan a sus escuchas, una pausa que la página
     * intente estando de verdad oculta se ignora, y si aun así el
     * video se pausa se reanuda solo. Desarmado (volver a la app o
     * tocar Detener, que desarma antes de pausar): todo normal.
     * installOnly=true instala sin armar ni desarmar.
     */
    static String backgroundPlayScript(boolean on) {
        return backgroundPlayScript(on, false);
    }

    static String backgroundPlayScript(boolean on, boolean installOnly) {
        String arm = installOnly ? ""
                : "window.__navblokBgArmed=" + (on ? "true" : "false") + ";";
        return "(function(){try{"
            + "if(!window.__navblokBgPlay){"
            + "window.__navblokBgArmed=false;"
            + "var proto=Object.getPrototypeOf(document);"
            + "var hiddenDesc=null,visDesc=null;"
            + "try{hiddenDesc=Object.getOwnPropertyDescriptor("
            + "proto,'hidden')||Object.getOwnPropertyDescriptor("
            + "Document.prototype,'hidden');}catch(e){}"
            + "try{visDesc=Object.getOwnPropertyDescriptor("
            + "proto,'visibilityState')"
            + "||Object.getOwnPropertyDescriptor("
            + "Document.prototype,'visibilityState');}catch(e){}"
            + "function realHidden(){try{"
            + "return hiddenDesc&&hiddenDesc.get"
            + "?!!hiddenDesc.get.call(document):false;"
            + "}catch(e){return false;}}"
            + "window.__navblokRealHidden=realHidden;"
            + "try{Object.defineProperty(document,'hidden',"
            + "{configurable:true,get:function(){"
            + "return window.__navblokBgArmed?false:realHidden();}});"
            + "}catch(e){}"
            + "try{Object.defineProperty(document,'visibilityState',"
            + "{configurable:true,get:function(){"
            + "if(window.__navblokBgArmed)return 'visible';"
            + "try{return visDesc&&visDesc.get"
            + "?visDesc.get.call(document):'visible';}"
            + "catch(e){return 'visible';}}});"
            + "}catch(e){}"
            + "try{var origHasFocus=document.hasFocus;"
            + "document.hasFocus=function(){"
            + "return window.__navblokBgArmed?true:"
            + "origHasFocus.call(document);};}catch(e){}"
            // Escuchas de la página: estando armado no reciben el
            // aviso de ocultarse. Las registradas antes de instalar
            // esto no se pueden envolver; para esas queda la
            // reanudación automática de abajo.
            + "try{var origAdd=EventTarget.prototype.addEventListener;"
            + "if(!window.__navblokAddWrapped){"
            + "window.__navblokAddWrapped=true;"
            + "EventTarget.prototype.addEventListener="
            + "function(type,listener,options){"
            + "if((type==='visibilitychange'||type==='pagehide'"
            + "||type==='blur'||type==='freeze')"
            + "&&typeof listener==='function'){"
            + "var wrapped=function(ev){"
            + "if(window.__navblokBgArmed)return;"
            + "return listener.call(this,ev);};"
            + "return origAdd.call(this,type,wrapped,options);}"
            + "return origAdd.apply(this,arguments);};}}catch(e){}"
            // Pausa intentada por la página estando de verdad oculta
            // y armado: se ignora. Detener desarma antes de pausar,
            // y en pantalla flotante la página no está oculta.
            + "try{var origPause=HTMLMediaElement.prototype.pause;"
            + "if(!window.__navblokPauseWrapped){"
            + "window.__navblokPauseWrapped=true;"
            + "HTMLMediaElement.prototype.pause=function(){"
            + "if(window.__navblokBgArmed&&realHidden()"
            + "&&this.__navblokLastPlaying"
            + "&&Date.now()-this.__navblokLastPlaying<180000)"
            + "return;"
            + "return origPause.apply(this,arguments);};}}catch(e){}"
            // Red de seguridad: si el video se pausó igual, reanudar.
            + "setInterval(function(){try{"
            + "if(!window.__navblokBgArmed)return;"
            + "var vs=document.querySelectorAll('video');"
            + "for(var i=0;i<vs.length;i++){var v=vs[i];"
            + "if(v.paused&&!v.ended&&v.readyState>=2"
            + "&&v.__navblokLastPlaying"
            + "&&Date.now()-v.__navblokLastPlaying<180000){"
            + "var pr=v.play();"
            + "if(pr&&pr.catch)pr.catch(function(){});}}"
            + "}catch(e){}},600);"
            + "window.__navblokBgPlay=true;}"
            + arm
            + "return 'on';}catch(e){return 'error';}})()";
    }

    /**
     * Pantalla flotante: la ventanita PiP muestra la actividad
     * completa reducida. Sin esto se veía casi toda negra (la página
     * entera encogida y el video fuera de cuadro, captura de Edgar).
     * Al entrar, el video que suena (o el más grande) ocupa toda la
     * ventanita con object-fit:contain y fondo negro; los ancestros
     * dejan de recortarlo. Al salir se quita todo y la página vuelve
     * a como estaba. No mueve el video en el DOM: moverlo reinicia
     * muchos reproductores.
     */
    static String pipModeScript(boolean on) {
        if (!on) {
            return "(function(){try{"
                    + "var old=document.getElementById('navblok-pip');"
                    + "if(old)old.remove();"
                    + "var marked=document.querySelectorAll("
                    + "'.__navblokPipVideo,.__navblokPipAncestor');"
                    + "for(var i=0;i<marked.length;i++){"
                    + "marked[i].classList.remove('__navblokPipVideo');"
                    + "marked[i].classList.remove('__navblokPipAncestor');}"
                    + "return 'off';}catch(e){return 'error';}})()";
        }
        String css = "html,body{background:#000!important;"
                + "overflow:hidden!important;margin:0!important;"
                + "padding:0!important}"
                + ".__navblokPipAncestor{overflow:visible!important;"
                + "transform:none!important;filter:none!important;"
                + "clip-path:none!important;contain:none!important;"
                + "background:#000!important}"
                + "video.__navblokPipVideo{position:fixed!important;"
                + "left:0!important;top:0!important;right:0!important;"
                + "bottom:0!important;width:100vw!important;"
                + "height:100vh!important;max-width:100vw!important;"
                + "max-height:100vh!important;object-fit:contain!important;"
                + "background:#000!important;z-index:2147483647!important;"
                + "margin:0!important;padding:0!important}";
        String style = styleScript("navblok-pip", css);
        String mark = "(function(){try{"
                + "var vs=document.querySelectorAll('video');"
                + "var best=null,bestArea=-1;"
                + "for(var i=0;i<vs.length;i++){var v=vs[i];"
                + "var r=v.getBoundingClientRect();"
                + "var area=Math.max(0,r.width)*Math.max(0,r.height);"
                + "if(!v.paused&&!v.ended)area+=100000000;"
                + "if(area>bestArea){bestArea=area;best=v;}}"
                + "if(!best)return 'novideo';"
                + "var old=document.querySelectorAll('.__navblokPipVideo');"
                + "for(var j=0;j<old.length;j++)"
                + "old[j].classList.remove('__navblokPipVideo');"
                + "best.classList.add('__navblokPipVideo');"
                + "var el=best.parentElement;"
                + "while(el){el.classList.add('__navblokPipAncestor');"
                + "el=el.parentElement;}"
                + "try{window.scrollTo(0,0);}catch(e){}"
                + "return 'on';}catch(e){return 'error';}})()";
        return style + ";" + mark;
    }

    // ---------- Traducir página ----------

    /**
     * URL del traductor web público de Google para la página actual, o
     * null si no es una página http/https. Límite honesto: la dirección
     * se manda a ese traductor; no traduce dentro de apps ni páginas con
     * sesión protegida.
     */
    static String translateUrl(String url) {
        if (NetPolicy.browserHost(url) == null) return null;
        try {
            // Sin fragmento ni parámetros con pinta de token/clave:
            // la URL completa viaja al traductor público.
            String clean = url.trim();
            // Sin usuario:clave@ : viaja al traductor público.
            int schemeEnd = clean.indexOf("://");
            if (schemeEnd >= 0) {
                int pathStart = clean.indexOf('/', schemeEnd + 3);
                int at = clean.indexOf('@', schemeEnd + 3);
                if (at >= 0 && (pathStart < 0 || at < pathStart)) {
                    clean = clean.substring(0, schemeEnd + 3)
                            + clean.substring(at + 1);
                }
            }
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
                            || key.contains("auth")
                            || key.contains("session")
                            || key.contains("password")
                            || key.contains("secret")
                            || key.contains("credential")
                            || key.contains("jwt")
                            || key.equals("sig") || key.equals("code")
                            || key.equals("otp") || key.equals("pwd")
                            || key.equals("reset")
                            || key.equals("signature")) continue;
                    if (kept.length() > 0) kept.append('&');
                    kept.append(pair);
                }
                clean = kept.length() > 0 ? base + "?" + kept : base;
            }
            return "https://translate.google.com/translate?sl=auto&tl=es&u="
                    + java.net.URLEncoder.encode(clean, "UTF-8");
        } catch (Exception e) {
            return null;
        }
    }

    // ---------- Lector limpio ----------

    /**
     * Extrae título y texto principal de la página ya cargada. Solo lee
     * texto del DOM (sin cargar scripts externos) y lo recorta para no
     * colgar la app en páginas enormes.
     */
    static String readerExtractScript() {
        return "(function(){try{"
                + "var title=(document.title||'').trim();"
                + "var nodes=document.querySelectorAll("
                + "'article p,main p,h1,h2,p,li');"
                + "var parts=[];var seen={};var total=0;"
                + "for(var i=0;i<nodes.length&&i<600&&total<20000;i++){" 
                + "var t=(nodes[i].innerText||nodes[i].textContent||'')"
                + ".replace(/\\s+/g,' ').trim();"
                + "if(t.length<40||seen[t])continue;"
                + "seen[t]=1;parts.push(t);total+=t.length;}"
                + "return title+'\\n\\n'+parts.join('\\n\\n');"
                + "}catch(e){return '';}})()";
    }

    /**
     * evaluateJavascript devuelve el texto como cadena JSON entre
     * comillas (o "null"). Esto lo convierte a texto normal sin librerías.
     */
    static String decodeJsStringResult(String result) {
        if (result == null) return "";
        String s = result.trim();
        if (s.equals("null") || s.length() < 2
                || s.charAt(0) != '"' || s.charAt(s.length() - 1) != '"') {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (int i = 1; i < s.length() - 1; i++) {
            char c = s.charAt(i);
            if (c != '\\' || i + 1 >= s.length() - 1) {
                out.append(c);
                continue;
            }
            char next = s.charAt(++i);
            switch (next) {
                case 'n': out.append('\n'); break;
                case 'r': out.append('\r'); break;
                case 't': out.append('\t'); break;
                case 'b': out.append('\b'); break;
                case 'f': out.append('\f'); break;
                case 'u':
                    if (i + 4 < s.length()) {
                        try {
                            out.append((char) Integer.parseInt(
                                    s.substring(i + 1, i + 5), 16));
                            i += 4;
                        } catch (Exception e) {
                            out.append('u');
                        }
                    } else {
                        out.append('u');
                    }
                    break;
                default: out.append(next); break;
            }
        }
        return out.toString();
    }

    /** Escapa texto de la página antes de meterlo en el lector. */
    static String escapeHtml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    /**
     * Página del lector limpio en negro/dorado. El título es la primera
     * línea del texto extraído; el resto son párrafos. Todo escapado.
     */
    static String readerHtml(String extracted) {
        String raw = extracted == null ? "" : extracted.trim();
        String title = "Lector limpio";
        String body = raw;
        int split = raw.indexOf("\n\n");
        if (split > 0 && split < 300) {
            title = raw.substring(0, split).trim();
            body = raw.substring(split + 2).trim();
        }
        if (title.isEmpty()) title = "Lector limpio";
        StringBuilder paragraphs = new StringBuilder();
        if (body.isEmpty()) {
            paragraphs.append("<p>No se encontró texto para leer en esta "
                    + "página. Vuelve atrás e inténtalo en un artículo.</p>");
        } else {
            for (String p : body.split("\n\n")) {
                String clean = p.trim();
                if (!clean.isEmpty()) {
                    paragraphs.append("<p>").append(escapeHtml(clean))
                            .append("</p>");
                }
            }
        }
        return "<html><head><meta name='viewport' "
                + "content='width=device-width, initial-scale=1'></head>"
                + "<body style='background:#0B0B0B;color:#F5F0E1;"
                + "font-family:serif;line-height:1.65;font-size:19px;"
                + "padding:28px 22px 48px'>"
                + "<p style='color:#D4AF37;font-family:sans-serif;"
                + "font-size:13px;letter-spacing:2px'>LECTOR LIMPIO · NavShield Pro</p>"
                + "<h1 style='color:#F2D57E;font-size:27px;line-height:1.3'>"
                + escapeHtml(title) + "</h1>"
                + paragraphs
                + "<p style='color:#8E8E8E;font-family:sans-serif;"
                + "font-size:14px'>Usa Atrás para volver a la página.</p>"
                + "</body></html>";
    }
}
