package com.egxgio.sinanuncios;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Decisiones puras de conectividad (sin Android) para poder probarlas en JVM.
 * Regla central: NavShield Pro nunca debe dejar al teléfono sin internet en silencio.
 */
final class NetPolicy {
    static final int DESIRED_OFF = 0;
    static final int DESIRED_ON = 1;
    static final int DESIRED_PAUSED = 2;

    private NetPolicy() {}

    /**
     * Qué hacer cuando el sistema reinicia el servicio sin acción (proceso
     * matado por el fabricante): respetar lo último que pidió el usuario.
     * Devuelve DESIRED_ON, DESIRED_PAUSED o DESIRED_OFF.
     */
    static int restoreAction(int desired, long pauseUntilMs, long nowMs) {
        if (desired == DESIRED_ON) return DESIRED_ON;
        if (desired == DESIRED_PAUSED) {
            // Pausa legítima = 5 min. Un valor corrupto o reloj
            // movido no deja el bloqueador en pausa eterna.
            long maxPause = nowMs + 15L * 60 * 1000;
            return pauseUntilMs > nowMs && pauseUntilMs <= maxPause
                    ? DESIRED_PAUSED : DESIRED_ON;
        }
        return DESIRED_OFF;
    }

    /** Sonda de recuperación desde esperando-red: basta que
     *  responda el DNS plano o, si está encendido, el cifrado. */
    static boolean waitingProbeOk(boolean plainOk, boolean dohOn,
                                  boolean dohOk) {
        return plainOk || (dohOn && dohOk);
    }

    /** Backoff esperando red: 30 s, 1, 2, 5 min con tope. */
    static long waitingBackoffMs(int attempt) {
        long[] steps = {30000, 60000, 120000, 300000};
        int i = Math.max(1, Math.min(attempt, steps.length));
        return steps[i - 1];
    }

    /** Reintentos de listas: máximo 4 y luego al semanal. */
    static boolean listRetryAllowed(int attemptsSoFar) {
        return attemptsSoFar < 4;
    }

    /** Reconstruir el túnel solo si hay cambio real de red con el filtro activo. */
    static boolean shouldRebuildTunnel(boolean active, long oldNetwork, long newNetwork) {
        return active && newNetwork != 0 && oldNetwork != 0 && oldNetwork != newNetwork;
    }

    /**
     * Orden de servidores DNS a intentar: primero los elegidos por el
     * usuario y, si todos fallan, respaldos conocidos. Así un DNS caído
     * no deja al teléfono sin resolver nombres.
     */
    static List<String> upstreamOrder(String[] chosen, String[] fallbacks) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        if (chosen != null) {
            for (String s : chosen) if (s != null && !s.isEmpty()) out.add(s);
        }
        if (fallbacks != null) {
            for (String s : fallbacks) if (s != null && !s.isEmpty()) out.add(s);
        }
        return new ArrayList<>(out);
    }

    /**
     * ¿Avisar por DNS privado? Solo el modo estricto (servidor/hostname
     * especificado) se salta el filtro: Android manda las consultas cifradas
     * a ese servidor en vez de al DNS de la VPN local. En Automático
     * (opportunistic) isPrivateDnsActive() puede ser true, pero Android
     * intenta DoT contra el DNS de la propia VPN y si no responde cae a
     * DNS normal dentro del túnel, así que el bloqueo sigue funcionando
     * y NO se debe avisar. Desactivado tampoco avisa.
     * mode: valor de Settings.Global "private_dns_mode"
     * ("off"/"opportunistic"/"hostname", puede ser null en Android viejo).
     * serverName: LinkProperties.getPrivateDnsServerName() (no nulo = estricto).
     */
    static boolean shouldWarnPrivateDns(String mode, String serverName) {
        if (mode != null) {
            String m = mode.trim().toLowerCase(java.util.Locale.US);
            if (m.equals("hostname")) return true;
            if (m.equals("opportunistic") || m.equals("off")) return false;
        }
        return serverName != null && !serverName.trim().isEmpty();
    }

    // ---------- Anti-salto DoH de navegadores ----------
    // Un navegador con "DNS seguro" en automático puede resolver por
    // DNS-over-HTTPS contra estos nombres y saltarse el filtro local.
    // Bloquear SOLO el nombre
    // del endpoint DoH hace que el navegador caiga al DNS del sistema,
    // que sí pasa por NavShield Pro. No se bloquean los servicios raíz:
    // google.com, cloudflare.com, quad9.net u opendns.com siguen vivos.
    static final String[] DOH_DOMAINS = {
            "dns.google",
            "cloudflare-dns.com",
            "dns.quad9.net",
            "doh.opendns.com",
            "dns.nextdns.io", "dns10.quad9.net", "dns.adguard.com",
            "doh.cleanbrowsing.org",
            "dns.adguard-dns.com",
            "doh.mullvad.net",
            "dns.controld.com",
            "doh.dns.sb",
            "dns.alidns.com",
            "doh.pub",
            // v4.3 vc43: endpoints DoH reales que faltaban; solo el
            // nombre del endpoint cae, nunca la raíz del servicio.
            "dns11.quad9.net", "doh.familyshield.opendns.com",
            "family-filter-dns.cleanbrowsing.org",
            "adult-filter-dns.cleanbrowsing.org",
            "dns.mullvad.net", "dns.yandex.com", "doh.libredns.gr",
            "wikimedia-dns.org", "protective.joindns4.eu",
            "unfiltered.joindns4.eu", "zero.dns0.eu", "kids.dns0.eu",
            "open.dns0.eu", "dns.pub", "doh.ffmuc.net",
            "one.one.one.one"};

    static boolean isDohDomain(String domain) {
        if (domain == null) return false;
        String d = domain.trim().toLowerCase(java.util.Locale.US);
        if (d.endsWith(".")) d = d.substring(0, d.length() - 1);
        for (String doh : DOH_DOMAINS) {
            if (d.equals(doh) || d.endsWith("." + doh)) return true;
        }
        return false;
    }

    /** Anti-salto activo y sin lista blanca del usuario = bloquear DoH. */
    static boolean shouldBlockDohBypass(boolean enabled, String domain,
                                        boolean userWhitelisted) {
        return enabled && !userWhitelisted && isDohDomain(domain);
    }

    // Anti-salto v2 por IP: un navegador puede llegar al DoH por IP en
    // caché sin preguntar el nombre. Solo IPs públicas y estables de
    // servicios DNS conocidos; el túnel rutea únicamente estas /32 y
    // /128 y corta TCP/UDP 443 hacia ellas. Nunca tráfico general y
    // nunca el DNS 53 protegido que usa NavShield Pro para reenviar.
    static final String[] DOH_IPS_V4 = {
            "8.8.8.8", "8.8.4.4",                 // Google
            "1.1.1.1", "1.0.0.1",                 // Cloudflare
            "9.9.9.9", "149.112.112.112", "9.9.9.10", // Quad9
            "208.67.222.222", "208.67.220.220",   // OpenDNS
            "45.90.28.0", "45.90.30.0",           // NextDNS anycast
            "94.140.14.14", "94.140.15.15",       // AdGuard
            "185.228.168.9", "185.228.169.9",     // CleanBrowsing
            "194.242.2.2",                        // Mullvad
            "76.76.2.0", "76.76.10.0",            // Control D
            "223.5.5.5", "223.6.6.6",             // AliDNS
            "185.222.222.222", "45.11.45.11",     // DNS.SB
            "1.12.12.12", "120.53.53.53"};        // Tencent
    static final String[] DOH_IPS_V6 = {
            "2001:4860:4860::8888", "2001:4860:4860::8844",
            "2606:4700:4700::1111", "2606:4700:4700::1001",
            "2620:fe::fe", "2620:fe::9",
            "2620:119:35::35", "2620:119:53::53",
            "2a10:50c0::ad1:ff", "2a10:50c0::ad2:ff"};

    static boolean isDohIp(String ip) {
        if (ip == null) return false;
        String v = ip.trim().toLowerCase(java.util.Locale.US);
        for (String x : DOH_IPS_V4) if (x.equals(v)) return true;
        for (String x : DOH_IPS_V6) if (expandV6(x).equals(expandV6(v))) return true;
        return false;
    }

    static String expandV6(String ip) {
        if (ip == null || !ip.contains(":")) return ip == null ? "" : ip;
        String[] halves = ip.split("::", -1);
        java.util.List<String> groups = new java.util.ArrayList<>();
        if (halves.length == 2) {
            String[] left = halves[0].isEmpty() ? new String[0] : halves[0].split(":");
            String[] right = halves[1].isEmpty() ? new String[0] : halves[1].split(":");
            for (String g : left) groups.add(g);
            for (int i = groups.size() + right.length; i < 8; i++) groups.add("0");
            for (String g : right) groups.add(g);
        } else {
            for (String g : ip.split(":")) groups.add(g);
        }
        StringBuilder out = new StringBuilder();
        for (String g : groups) {
            if (out.length() > 0) out.append(':');
            try { out.append(Integer.toHexString(Integer.parseInt(g, 16))); }
            catch (Exception e) { out.append(g); }
        }
        return out.toString();
    }

    /**
     * RST solo con anti-salto ENCENDIDO: DNS-TCP 53/853 o HTTPS 443
     * hacia IP DNS/DoH conocida. Con anti-salto apagado ese tráfico
     * ni siquiera se rutea al túnel (pasa fuera, como pidió el
     * usuario al apagarlo); antes el 53/853 se cortaba igual.
     * Excepción: el DNS falso de NavShield Pro (10.0.0.1 / fd00::1) es
     * nuestro propio túnel: su TCP se rechaza rápido siempre para
     * que el sistema caiga a DNS normal dentro del túnel, sin colgar.
     */
    static boolean shouldRstTcp(String dstIp, int dstPort, boolean antiBypass) {
        if ("10.0.0.1".equals(dstIp) || "fd00::1".equalsIgnoreCase(dstIp)) return true;
        if (!antiBypass) return false;
        if (dstPort == 53 || dstPort == 853) return isDohIp(dstIp);
        return dstPort == 443 && isDohIp(dstIp);
    }

    // Salud DNS por TIEMPO sostenido sin un solo éxito (v3.7): antes
    // bastaban 15 consultas fallidas en ráfaga (segundos con señal
    // débil) para reconstruir y luego apagar el bloqueador solo, y ya
    // no volvía. Ahora: reconstruir a los 30 s seguidos sin éxito y
    // apagar limpio (fail-open) recién a los 60 s seguidos. Un solo
    // éxito reinicia la cuenta; sin red real nunca se apaga por esto,
    // porque al volver la red el filtro sigue vivo.
    static final long DNS_REBUILD_AFTER_MS = 30000;
    static final long DNS_FAILOPEN_AFTER_MS = 60000;

    /** 0 = seguir, 1 = reconstruir túnel, 2 = apagar limpio (fail-open). */
    static int dnsHealthAction(long failureSinceMs, long nowMs,
                               boolean alreadyRebuilt, boolean hasNetwork) {
        if (!hasNetwork || failureSinceMs <= 0) return 0;
        long sustained = nowMs - failureSinceMs;
        if (sustained >= DNS_FAILOPEN_AFTER_MS) return 2;
        if (sustained >= DNS_REBUILD_AFTER_MS && !alreadyRebuilt) return 1;
        return 0;
    }

    /** Descartar QUIC/DoH UDP 443 solo hacia IP DoH conocida. */
    static boolean shouldDropUdp443(String dstIp, int dstPort, boolean antiBypass) {
        return antiBypass && dstPort == 443 && isDohIp(dstIp);
    }

    /** La lista activa nunca debe quedar por debajo de la embebida buena. */
    static boolean updatedListUsable(int updatedSize, int embeddedSize) {
        return updatedSize >= 50000 && updatedSize >= embeddedSize / 2;
    }

    /** v4.3 vc43: lista EN DISCO mucho menor que la mayor buena
     *  conocida = truncada/corrupta tras una actualización buena.
     *  No se borra (fail-open), pero toca re-descargar ya, no
     *  esperar la semana. Umbral 90%: el archivo principal incluye
     *  casino y el conteo guardado no, por eso no es 97%. */
    static boolean loadedListSuspicious(int loadedSize, int maxHistorical) {
        if (maxHistorical <= 0 || loadedSize <= 0) return false;
        return loadedSize * 100L < maxHistorical * 90L;
    }

    /** Bytes estimados de escribir la lista (dominio + salto). */
    static long estimatedListBytes(java.util.List<String> sorted) {
        long bytes = 0;
        if (sorted != null) {
            for (String d : sorted) bytes += (d == null ? 0 : d.length()) + 1;
        }
        return bytes;
    }

    /** ¿Cabe la lista sin llenar el disco a cero a mitad? El
     *  temporal coexiste con la lista buena: hace falta el tamaño
     *  real + 1 MB de margen, no un fijo menor que el archivo. */
    static boolean listSpaceOk(long usableBytes, long estimatedBytes) {
        return usableBytes >= estimatedBytes + 1024L * 1024L;
    }

    /** Tope de dominios del usuario (lista blanca/bloqueados): sin
     *  tope, cada alta reescribe un conjunto enorme y Ajustes crea
     *  miles de filas. Lo ya guardado nunca se borra por esto. */
    static boolean canAddUserDomain(int currentSize, boolean alreadyPresent,
                                    int cap) {
        return alreadyPresent || currentSize < cap;
    }

    /** Consulta coalescida al completar el worker: 0 responder,
     *  1 SERVFAIL (llegó en la generación nueva y su respuesta ya
     *  no viene: que la app reintente ya, no tras su timeout),
     *  2 descartar (su túnel ya no existe). */
    static int coalescedWaiterAction(int waiterGen, int completerGen,
                                     int currentGen, boolean active) {
        if (!active || waiterGen != currentGen) return 2;
        return waiterGen == completerGen ? 0 : 1;
    }

    /** v4.3 vc43: decisión para peticiones de un Service Worker,
     *  que no pasan por shouldInterceptRequest del WebView. Misma
     *  regla que en página: seguridad siempre; principal solo
     *  casino/usuario; first-party solo exacto; el resto por lista. */
    static boolean shouldBlockServiceWorkerRequest(String url,
            boolean isMainFrame, String originHost, boolean inList,
            boolean exactListed, boolean active, boolean casinoHost,
            boolean userBlockedHost, boolean securityHost) {
        String host = browserHost(url);
        if (host == null) return false;
        if (securityHost) return true;
        if (!active) return false;
        if (isMainFrame) return casinoHost || userBlockedHost;
        if (isFirstParty(originHost, host)) return exactListed;
        return inList || isAdUrlPath(url);
    }

    /** Una fuente que responde pero trae 0 dominios NO cuenta como
     *  buena: un portal cautivo o una página de error con HTTP 200
     *  no debe inflar el conteo de fuentes OK. */
    static boolean sourceCountsAsOk(int domainsFromSource) {
        return domainsFromSource > 0;
    }

    /** Una fuente principal con un puñado de dominios no es una
     *  fuente buena: puede ser portal cautivo, error con HTTP 200 o
     *  una respuesta recortada. El mínimo lo pone cada fuente. */
    static boolean sourceCountsAsOk(int domainsFromSource, int minimum) {
        return domainsFromSource >= Math.max(1, minimum);
    }

    /** Solape mínimo con la lista anterior: mismo tamaño pero otros
     *  dominios (fuente comprometida o error de formato) no reemplaza
     *  la lista buena. Sin anterior comparable, no se exige. */
    static boolean listCompositionOk(java.util.Set<String> fresh,
                                     java.util.Set<String> previous) {
        if (fresh == null || fresh.isEmpty()) return false;
        if (previous == null || previous.isEmpty()) return true;
        int smaller = Math.min(fresh.size(), previous.size());
        int common = 0;
        java.util.Set<String> probe = fresh.size() <= previous.size()
                ? fresh : previous;
        java.util.Set<String> other = probe == fresh ? previous : fresh;
        for (String d : probe) if (other.contains(d)) common++;
        return common * 100L >= smaller * 55L;
    }

    /**
     * ¿Aceptar la lista recién descargada? (v3.7, endurecido v4.1)
     * newSize se mide SIN casino (el casino se guarda aparte y no
     * debe tapar que las fuentes de anuncios vinieron chicas).
     * En modo completo se exigen al menos 2 de las 3 fuentes
     * principales con dominios de verdad.
     * Anti-encogimiento ACUMULATIVO: se compara contra el máximo
     * histórico del modo (y contra la anterior), no solo contra la
     * última; la nueva no puede bajar del ~97% de ese activo bueno.
     * Única excepción: si la unión con la embebida (que es lo que
     * de verdad queda activo) sí alcanza el 97%, se acepta, porque
     * el usuario no pierde cobertura. Comparar solo contra la
     * anterior permitía encoger 10% cada semana para siempre.
     * previousComparableSize/maxHistoricalSize = 0 si no hay anterior
     * comparable (primera vez o cambio de modo a propósito).
     * unionWithEmbeddedSize = |embebida ∪ nueva|, 0 si no se midió.
     */
    static boolean shouldAcceptUpdatedList(boolean full, int newSize,
                                           int previousComparableSize,
                                           int mainSourcesOk,
                                           int mainSourcesTotal,
                                           int maxHistoricalSize,
                                           int unionWithEmbeddedSize) {
        if (newSize < 50000) return false;
        // Tope plausible: una lista inflada con basura no debe
        // envenenar el máximo histórico ni agotar memoria.
        if (newSize > (full ? 1500000 : 450000)) return false;
        if (mainSourcesTotal > 0
                && mainSourcesOk < Math.min(2, mainSourcesTotal)) return false;
        int floor = Math.max(previousComparableSize, maxHistoricalSize);
        if (floor > 0 && newSize < floor * 97L / 100L
                && unionWithEmbeddedSize < floor * 97L / 100L) return false;
        // Anti-envenenamiento por adición: crecer >25% de golpe no
        // pasa (inflaría el máximo histórico y bloquearía legítimos).
        if (floor > 0 && newSize > floor * 125L / 100L + 10000) return false;
        return true;
    }

    /** Compatibilidad con la firma v3.7 (piso 90% de la anterior).
     *  La ruta real de ListUpdater usa la firma nueva con máximo
     *  histórico y unión embebida (piso ~97%). */
    static boolean shouldAcceptUpdatedList(boolean full, int newSize,
                                           int previousComparableSize,
                                           int mainSourcesOk,
                                           int mainSourcesTotal) {
        if (newSize < 50000) return false;
        if (full && mainSourcesTotal > 0
                && mainSourcesOk < Math.min(2, mainSourcesTotal)) return false;
        if (previousComparableSize > 0
                && newSize < previousComparableSize * 9L / 10L) return false;
        return true;
    }

    /**
     * Listas auxiliares (casino/seguridad): tampoco se reemplaza la
     * buena por una versión mucho menor. Piso: 90% del mayor entre
     * la activa y el máximo histórico (se deja algo de aire porque
     * estas listas sí pueden encoger legítimamente un poco; lo que
     * se corta es la descarga truncada o vacía). Sin anterior buena
     * (0) basta el umbral absoluto que revise el llamador.
     */
    static boolean shouldReplaceAuxList(int newSize, int currentSize,
                                        int maxHistoricalSize) {
        if (newSize > 600000) return false;
        int floor = Math.max(currentSize, maxHistoricalSize);
        if (floor <= 0) return newSize > 0;
        if (newSize > floor * 150L / 100L + 5000) return false;
        return newSize >= floor * 9L / 10L;
    }

    // ---------- Navegador integrado (gratuito, sin pagos) ----------

    /**
     * Convierte lo que escribe el usuario en una URL: si parece dirección
     * (sin espacios y con punto) se abre como sitio con https; si no, se
     * busca. Devuelve null si no escribió nada.
     */
    static String normalizeBrowserInput(String raw) {
        return normalizeBrowserInput(raw, 0);
    }

    /** Buscadores: 0 DuckDuckGo, 1 Google, 2 Bing. Otro valor = DuckDuckGo. */
    static int clampSearchEngine(int index) {
        return (index >= 0 && index <= 2) ? index : 0;
    }

    static String searchUrl(int engineIndex, String query) {
        String base;
        switch (clampSearchEngine(engineIndex)) {
            case 1: base = "https://www.google.com/search?q="; break;
            case 2: base = "https://www.bing.com/search?q="; break;
            default: base = "https://duckduckgo.com/?q="; break;
        }
        try {
            return base + java.net.URLEncoder.encode(
                    query == null ? "" : query.trim(), "UTF-8");
        } catch (Exception e) {
            return base;
        }
    }

    static String normalizeBrowserInput(String raw, int engineIndex) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.isEmpty()) return null;
        String lower = s.toLowerCase(java.util.Locale.US);
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            // URL pegada con espacios/controles o sin host real no se
            // abre tal cual: se busca, no se inyecta en el navegador.
            if (s.contains(" ") || browserHost(s) == null) {
                return searchUrl(engineIndex, s);
            }
            String upgraded = httpsUpgradeUrl(s);
            return upgraded != null ? upgraded : s;
        }
        // //dominio.com/ruta: esquema relativo a la página, es un sitio.
        if (s.startsWith("//")) s = s.substring(2);
        if (s.isEmpty()) return searchUrl(engineIndex, raw.trim());
        // Host:puerto y host local sin esquema: localhost:8080,
        // 192.168.1.1:8080/admin, dominio.com:8443. Sin esto la
        // barra los mandaba al buscador por el ':'.
        String hostPort = hostPortInput(s);
        if (hostPort != null) return hostPort;
        // Esquemas peligrosos escritos en la barra (javascript:,
        // intent:, file:, data:) se buscan como texto, no se abren.
        int colon = s.indexOf(':');
        int slash = s.indexOf('/');
        if (colon > 0 && (slash < 0 || colon < slash)
                && s.substring(0, colon).matches("[A-Za-z][A-Za-z0-9+.-]*")
                && !s.substring(0, colon).contains(".")) {
            return searchUrl(engineIndex, s);
        }
        // dominio.com. (punto final de DNS) es el mismo sitio.
        String noTrail = stripTrailingDotHost(s);
        boolean looksLikeHost = !noTrail.contains(" ")
                && noTrail.contains(".")
                && !noTrail.startsWith(".") && !noTrail.endsWith(".")
                && browserHost("https://" + noTrail) != null;
        if (looksLikeHost) {
            String host = browserHost("https://" + noTrail);
            // IP/nombre local va por http (no tiene certificado);
            // host público siempre https.
            return (isPrivateOrLocalHost(host) ? "http://" : "https://")
                    + noTrail;
        }
        return searchUrl(engineIndex, s);
    }

    /** Quita el punto final del host (dominio.com./ruta -> sin punto). */
    private static String stripTrailingDotHost(String s) {
        int slash = s.indexOf('/');
        String head = slash < 0 ? s : s.substring(0, slash);
        String tail = slash < 0 ? "" : s.substring(slash);
        int colon = head.lastIndexOf(':');
        String host = colon > 0 ? head.substring(0, colon) : head;
        String port = colon > 0 ? head.substring(colon) : "";
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        return host + port + tail;
    }

    /** localhost[:puerto][/ruta], IP[:puerto] o dominio:puerto sin
     *  esquema. null si no es eso (sigue el camino normal). */
    private static String hostPortInput(String s) {
        if (s.contains(" ")) return null;
        int slash = s.indexOf('/');
        String head = slash < 0 ? s : s.substring(0, slash);
        String tail = slash < 0 ? "" : s.substring(slash);
        String host = head;
        String port = "";
        int colon = head.lastIndexOf(':');
        if (colon > 0) {
            String p = head.substring(colon + 1);
            if (!p.matches("[0-9]{1,5}")) return null;
            int portNum;
            try { portNum = Integer.parseInt(p); }
            catch (Exception e) { return null; }
            if (portNum < 1 || portNum > 65535) return null;
            host = head.substring(0, colon);
            port = ":" + p;
        }
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        String h = host.toLowerCase(java.util.Locale.US);
        boolean local = h.equals("localhost") || h.endsWith(".localhost")
                || isLocalName(h) || isPrivateOrLocalHost(h);
        boolean ip = parseIpv4(h) != null;
        if (local || ip) {
            // Local siempre http; IP pública con puerto, https.
            String scheme = isPrivateOrLocalHost(h) || isLocalName(h)
                    ? "http://" : "https://";
            return scheme + host + port + tail;
        }
        if (!port.isEmpty() && h.contains(".")
                && browserHost("https://" + host + port) != null) {
            return "https://" + host + port + tail;
        }
        return null;
    }

    // ---- Modo privado del navegador ----
    // En privado no se guarda nada: sin caché en disco ni almacenamiento
    // web, y al salir se borran cookies, historial, caché y formularios.
    static boolean browserSavesData(boolean privateMode) {
        return !privateMode;
    }

    /** DOM storage (localStorage) encendido también en incógnito:
     *  apagarlo rompía sitios que lo necesitan para funcionar y no
     *  daba privacidad real, porque al entrar/salir de incógnito se
     *  destruyen pestañas y se borran cookies/datos. Efímero de
     *  sesión, no apagado. */
    static boolean domStorageEnabled(boolean privateMode) {
        return true;
    }

    static boolean clearBrowserDataOnExit(boolean privateMode) {
        return privateMode;
    }

    /** Host de una URL en minúsculas, o null si no es http/https.
     *  v4.3 vc43: URI.getHost() devuelve null con guión bajo, IDN,
     *  %XX o punto final, y Chromium sí carga esas formas: el
     *  interceptador dejaba pasar todo sin juzgar. Respaldo manual
     *  que extrae la autoridad y normaliza a un host juzgable. */
    static String browserHost(String url) {
        if (url == null) return null;
        String u = url.trim();
        try {
            java.net.URI uri = new java.net.URI(u);
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.equalsIgnoreCase("http")
                    || scheme.equalsIgnoreCase("https"))) return null;
            String host = uri.getHost();
            if (host != null) {
                host = host.toLowerCase(java.util.Locale.US);
                if (host.endsWith(".")) {
                    host = host.substring(0, host.length() - 1);
                }
                return host.isEmpty() ? null : host;
            }
        } catch (Exception ignored) {
            // Sigue al respaldo manual: una URL rara no debe pasar
            // sin juicio si su autoridad sí se puede leer.
        }
        return manualAuthorityHost(u);
    }

    /** Autoridad leída a mano para hosts que URI no acepta. */
    private static String manualAuthorityHost(String u) {
        // URL con espacios/controles/markup no es URL válida: se
        // busca como texto, no se abre (regresión vc43 cazada por
        // la suite: "https://ejemplo.com/a b").
        for (int i = 0; i < u.length(); i++) {
            char c = u.charAt(i);
            if (c <= 0x20 || c == 0x7F || c == '<' || c == '>'
                    || c == '"' || c == '`' || c == '{' || c == '}'
                    || c == '|' || c == '^' || c == '\\') return null;
        }
        try {
            int schemeEnd = u.indexOf("://");
            if (schemeEnd <= 0) return null;
            String scheme = u.substring(0, schemeEnd)
                    .toLowerCase(java.util.Locale.US);
            if (!scheme.equals("http") && !scheme.equals("https")) {
                return null;
            }
            String rest = u.substring(schemeEnd + 3);
            int end = rest.length();
            for (char sep : new char[]{'/', '?', '#'}) {
                int i = rest.indexOf(sep);
                if (i >= 0 && i < end) end = i;
            }
            String authority = rest.substring(0, end);
            int at = authority.lastIndexOf('@');
            if (at >= 0) authority = authority.substring(at + 1);
            String host;
            if (authority.startsWith("[")) {
                int close = authority.indexOf(']');
                if (close < 0) return null;
                host = authority.substring(1, close);
            } else {
                int colon = authority.indexOf(':');
                host = colon >= 0 ? authority.substring(0, colon)
                        : authority;
            }
            host = decodeHostPercent(host);
            if (host == null || host.isEmpty() || host.length() > 253) {
                return null;
            }
            // IDN a punycode, etiqueta por etiqueta; el guión bajo
            // se conserva (Chromium lo carga y la lista lo juzga).
            StringBuilder sb = new StringBuilder();
            for (String label : host.split("\\.", -1)) {
                if (label.isEmpty()) continue;
                if (sb.length() > 0) sb.append('.');
                boolean ascii = true;
                for (int i = 0; i < label.length(); i++) {
                    if (label.charAt(i) > 127) { ascii = false; break; }
                }
                sb.append(ascii ? label
                        : java.net.IDN.toASCII(label));
            }
            String out = sb.toString()
                    .toLowerCase(java.util.Locale.US);
            return out.isEmpty() ? null : out;
        } catch (Exception e) {
            return null;
        }
    }

    /** Decodifica %XX del host una vez; null si viene roto. */
    private static String decodeHostPercent(String host) {
        if (!host.contains("%")) return host;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < host.length(); i++) {
            char c = host.charAt(i);
            if (c == '%') {
                if (i + 2 >= host.length()) return null;
                int hi = Character.digit(host.charAt(i + 1), 16);
                int lo = Character.digit(host.charAt(i + 2), 16);
                if (hi < 0 || lo < 0) return null;
                sb.append((char) (hi * 16 + lo));
                i += 2;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * Decisión de bloqueo dentro del navegador: se bloquean subrecursos
     * (anuncios/rastreo) cuyo dominio está en la lista, pero no la
     * página principal que el usuario pidió abrir (salvo casinos
     * conocidos, v3.7) ni esquemas internos
     * (data:, blob:, about:), para no romper la navegación.
     */
    static boolean shouldBlockBrowserRequest(String url, boolean isMainFrame,
                                             boolean hostInBlocklist) {
        return shouldBlockBrowserRequest(url, isMainFrame, hostInBlocklist,
                false, false);
    }

    /**
     * v3.7: en pausa el navegador tampoco bloquea (la pausa es para
     * que el sitio roto cargue). La página principal solo se bloquea
     * si es un casino/apuestas conocido; cualquier otro sitio que el
     * usuario pidió abrir carga, y solo caen sus anuncios/rastreo.
     */
    static boolean shouldBlockBrowserRequest(String url, boolean isMainFrame,
                                             boolean hostInBlocklist,
                                             boolean paused, boolean casinoHost) {
        return shouldBlockBrowserRequest(url, isMainFrame, hostInBlocklist,
                paused, casinoHost, false);
    }

    /**
     * v4.0: un sitio que el usuario bloqueó tocando el Registro
     * también se bloquea como página principal en el navegador,
     * igual que un casino conocido. En pausa nada se bloquea.
     */
    static boolean shouldBlockBrowserRequest(String url, boolean isMainFrame,
                                             boolean hostInBlocklist,
                                             boolean paused, boolean casinoHost,
                                             boolean userBlockedHost) {
        if (paused || browserHost(url) == null) return false;
        if (isMainFrame) return casinoHost || userBlockedHost;
        return hostInBlocklist || isAdUrlPath(url);
    }

    /** Igual que la firma anterior, pero la lista de seguridad
     *  también bloquea la página principal en el navegador. La app
     *  se excluye de su propia VPN: sin esto, un enlace phishing
     *  abierto dentro del navegador cargaba normal. */
    static boolean shouldBlockBrowserRequest(String url, boolean isMainFrame,
                                             boolean hostInBlocklist,
                                             boolean paused, boolean casinoHost,
                                             boolean userBlockedHost,
                                             boolean securityHost) {
        if (browserHost(url) == null) return false;
        if (securityHost) return true;
        return shouldBlockBrowserRequest(url, isMainFrame, hostInBlocklist,
                paused, casinoHost, userBlockedHost);
    }

    /**
     * v4.3 bloqueo fuerte: rutas de anuncios/rastreo muy concretas
     * aunque el dominio sea el del propio sitio (solo subrecursos,
     * nunca la página principal). Patrones estrechos para no tumbar
     * contenido bueno: nada de "/ads/" a secas ni dominios de video.
     */
    static boolean isAdUrlPath(String url) {
        if (url == null) return false;
        String host = browserHost(url);
        if (host == null) return false;
        String rawPath;
        String query;
        try {
            java.net.URI uri = new java.net.URI(url.trim());
            rawPath = uri.getRawPath() == null ? "" : uri.getRawPath();
            query = uri.getRawQuery() == null ? ""
                    : uri.getRawQuery().toLowerCase(java.util.Locale.ROOT);
        } catch (Exception e) {
            return false;
        }
        // Segmentos exactos de ruta, decodificando %XX una vez y
        // colapsando //: /%70agead/, //pagead//x y /pagead (sin barra
        // final) caen; /adviewer-guia o ?next=/pagead/ no. Un token
        // heartbeat/videoplayback en la query ya no exime anuncios.
        java.util.List<String> seg = new java.util.ArrayList<>();
        for (String part : rawPath.split("/")) {
            if (part.isEmpty()) continue;
            seg.add(decodePathSegment(part)
                    .toLowerCase(java.util.Locale.ROOT));
            if (seg.size() > 64) break;
        }
        boolean adSegment = false;
        boolean liveSegment = false;
        for (int i = 0; i < seg.size(); i++) {
            String x = seg.get(i);
            String next = i + 1 < seg.size() ? seg.get(i + 1) : "";
            if (x.equals("pagead") || x.equals("adserver")
                    || x.equals("adsbygoogle")
                    || x.equals("adsbygoogle.js")
                    || x.equals("adview") || x.startsWith("adview.")
                    || x.equals("popads") || x.equals("banner_ads")
                    || x.equals("ad_banner")
                    || x.equals("get_midroll_info")
                    // v4.3 vc43: manifiesto de anuncio de video en
                    // el mismo dominio (segmento exacto, no tumba
                    // artículos tipo /preroll-guia).
                    || x.equals("vast") || x.equals("vast.xml")
                    || x.equals("vmap") || x.equals("vmap.xml")
                    || x.equals("preroll") || x.equals("preroll.mp4")
                    || x.equals("midroll") || x.equals("postroll")
                    || x.equals("adbreak")
                    || (x.equals("api") && next.equals("stats")
                        && i + 2 < seg.size()
                        && (seg.get(i + 2).equals("ads")
                            || seg.get(i + 2).equals("atr")))
                    || (x.equals("pcs") && next.equals("activeview"))) {
                adSegment = true;
            }
            if (x.equals("ad_break") || x.equals("heartbeat")
                    || x.equals("videoplayback")) {
                liveSegment = true;
            }
        }
        // CDN de video real nunca cae por ruta (sufijo de host).
        if (host.equals("googlevideo.com")
                || host.endsWith(".googlevideo.com")) return false;
        if (adSegment) return true;
        // Endpoints vivos del reproductor: nunca caen por ruta.
        if (liveSegment) return false;
        // Redes de anuncios por host real, no por mención en la URL.
        String[] adHosts = {"doubleclick.net", "googlesyndication.com",
                "googleadservices.com", "amazon-adsystem.com",
                "propellerads.com", "popads.net"};
        for (String adHost : adHosts) {
            if (host.equals(adHost) || host.endsWith("." + adHost)) {
                return true;
            }
        }
        return query.startsWith("adformat=")
                || query.contains("&adformat=");
    }

    /** Decodifica %XX una vez (con tope); lo demás queda igual. */
    private static String decodePathSegment(String part) {
        if (part == null || part.indexOf('%') < 0) return part == null ? "" : part;
        StringBuilder out = new StringBuilder(Math.min(part.length(), 256));
        for (int i = 0; i < part.length() && out.length() < 256; i++) {
            char c = part.charAt(i);
            if (c == '%' && i + 2 < part.length()) {
                int hi = Character.digit(part.charAt(i + 1), 16);
                int lo = Character.digit(part.charAt(i + 2), 16);
                if (hi >= 0 && lo >= 0) {
                    out.append((char) (hi * 16 + lo));
                    i += 2;
                    continue;
                }
            }
            out.append(c);
        }
        return out.toString();
    }

    // ---------- Pausa desde la notificación (v4.0) ----------

    /** Botón de la notificación permanente según el estado. */
    static String notificationPauseLabel(boolean paused) {
        return paused ? "Reanudar" : "Pausar 5 min";
    }

    /** Acción que dispara ese botón. */
    static String notificationPauseAction(boolean paused) {
        return paused ? "com.egxgio.sinanuncios.RESUME"
                : "com.egxgio.sinanuncios.PAUSE";
    }

    /** Minutos que faltan de pausa, redondeado hacia arriba (mínimo 1). */
    static int pauseRemainingMinutes(long pauseUntilMs, long nowMs) {
        long left = pauseUntilMs - nowMs;
        if (left <= 0) return 0;
        return (int) Math.max(1, (left + 59999) / 60000);
    }

    // ---------- Descargas: solo archivo directo y público ----------

    static final int DOWNLOAD_DIRECT = 0;   // mp4/webm directo: se descarga
    static final int DOWNLOAD_SOCIAL = 1;   // red social sin archivo directo
    static final int DOWNLOAD_INVALID = 2;  // no es enlace válido de video

    /**
     * Qué hacer con un enlace pegado en Descargar. Solo se descarga cuando
     * la URL apunta directo a un archivo mp4/webm público. Enlaces de
     * Instagram/TikTok/Facebook/X sin archivo directo NO se raspan ni se
     * saltan protecciones: se le avisa al usuario en simple.
     */
    static int downloadDecision(String url) {
        if (directVideoFileName(url) != null) return DOWNLOAD_DIRECT;
        String host = browserHost(url);
        if (host == null) return DOWNLOAD_INVALID;
        String[] social = {"instagram.com", "tiktok.com", "facebook.com",
                "fb.watch", "twitter.com", "x.com", "youtube.com", "youtu.be"};
        for (String domain : social) {
            if (host.equals(domain) || host.endsWith("." + domain)) {
                return DOWNLOAD_SOCIAL;
            }
        }
        return DOWNLOAD_INVALID;
    }

    /**
     * Nombre limpio para guardar un video directo, o null si la URL no es
     * http/https con ruta terminada en .mp4 o .webm. Sin rutas, sin
     * caracteres raros, con la extensión correcta.
     */
    static String directVideoFileName(String url) {
        if (url == null || browserHost(url) == null) return null;
        String path;
        try {
            path = new java.net.URI(url.trim()).getPath();
        } catch (Exception e) {
            return null;
        }
        if (path == null) return null;
        String lower = path.toLowerCase(java.util.Locale.US);
        String ext = lower.endsWith(".mp4") ? ".mp4"
                : (lower.endsWith(".webm") ? ".webm" : null);
        if (ext == null) return null;
        String name = path.substring(path.lastIndexOf('/') + 1,
                path.length() - ext.length());
        try {
            name = java.net.URLDecoder.decode(name, "UTF-8");
        } catch (Exception ignored) {}
        name = name.replaceAll("[^A-Za-z0-9._-]", "-")
                .replaceAll("-+", "-")
                .replaceAll("^[-.]+|[-.]+$", "");
        if (name.isEmpty()) name = "navblok-video";
        if (name.length() > 60) name = name.substring(0, 60);
        return name + ext;
    }

    /**
     * Primera URL http/https dentro de un texto compartido desde otra app
     * (suele venir con título y hashtags alrededor). Limpia puntuación
     * final típica. Devuelve null si no hay enlace.
     */
    static String extractFirstUrl(String text) {
        if (text == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("https?://[^\\s<>\"']+", java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(text);
        if (!m.find()) return null;
        String url = m.group();
        while (!url.isEmpty() && ".,;:!?)]}\u00bb".indexOf(url.charAt(url.length() - 1)) >= 0) {
            url = url.substring(0, url.length() - 1);
        }
        return url.isEmpty() ? null : url;
    }

    // ---------- Endurecimiento v4.3 (testeo duro) ----------

    /** Esquemas que una página puede abrir en otra app. Todo lo demás
     *  (intent://, file://, content://, javascript:, data:) se frena:
     *  una página no debe lanzar componentes ni leer archivos locales
     *  con solo navegar. */
    static boolean externalSchemeAllowed(String scheme) {
        if (scheme == null) return false;
        String s = scheme.trim().toLowerCase(java.util.Locale.US);
        return s.equals("tel") || s.equals("mailto") || s.equals("sms")
                || s.equals("smsto") || s.equals("geo")
                || s.equals("market") || s.equals("whatsapp")
                || s.equals("tg") || s.equals("bitcoin");
    }

    /** Nombre de descarga seguro: sin rutas ni caracteres raros. */
    static String safeDownloadFileName(String raw) {
        String name = raw == null ? "" : raw.trim();
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (slash >= 0) name = name.substring(slash + 1);
        name = name.replaceAll("[^A-Za-z0-9._-]", "-")
                .replaceAll("-+", "-")
                .replaceAll("^[-.]+", "");
        if (name.isEmpty() || name.equals(".") || name.equals("..")) {
            return "navshield-descarga";
        }
        if (name.length() > 120) {
            int dot = name.lastIndexOf('.');
            String ext = dot > 0 && name.length() - dot <= 10
                    ? name.substring(dot) : "";
            name = name.substring(0, 120 - ext.length()) + ext;
        }
        return name;
    }

    private static int questionEnd(byte[] dns) {
        if (dns == null || dns.length < 13) return -1;
        int pos = 12;
        while (pos < dns.length) {
            int labelLen = dns[pos] & 0xFF;
            if (labelLen == 0) break;
            if (labelLen > 63 || pos + 1 + labelLen > dns.length) return -1;
            pos += 1 + labelLen;
        }
        if (pos >= dns.length || pos + 5 > dns.length) return -1;
        return pos + 5;
    }

    /** Consulta DNS creíble: QR=0, opcode 0, una pregunta bien formada. */
    static boolean isValidDnsQuery(byte[] dns) {
        if (dns == null || dns.length < 13) return false;
        if ((dns[2] & 0x80) != 0) return false;          // no es respuesta
        if ((dns[2] & 0x78) != 0) return false;          // opcode estándar
        int qd = ((dns[4] & 0xFF) << 8) | (dns[5] & 0xFF);
        return qd == 1 && questionEnd(dns) > 0;
    }

    /**
     * La respuesta debe ser DE ESTA consulta: mismo ID, QR=1 y misma
     * pregunta (nombre sin importar mayúsculas + tipo/clase). Sin esto,
     * una respuesta falsa con el ID adivinado envenenaba la caché y
     * mandaba al usuario a otra IP.
     */
    static boolean dnsResponseMatchesQuery(byte[] query, byte[] resp) {
        if (!isValidDnsQuery(query) || resp == null || resp.length < 13) {
            return false;
        }
        if ((resp[2] & 0x80) == 0) return false;
        if (query[0] != resp[0] || query[1] != resp[1]) return false;
        int qEnd = questionEnd(query);
        int rEnd = questionEnd(resp);
        if (qEnd < 0 || rEnd < 0 || qEnd != rEnd) return false;
        for (int i = 12; i < qEnd - 4; i++) {
            int a = query[i] & 0xFF, b = resp[i] & 0xFF;
            if (a >= 'A' && a <= 'Z') a += 32;
            if (b >= 'A' && b <= 'Z') b += 32;
            if (a != b) return false;
        }
        for (int i = qEnd - 4; i < qEnd; i++) {
            if (query[i] != resp[i]) return false;
        }
        return true;
    }


    // ---------- Ataques v4.3: sufijos, red local y descargas ----------

    // Sufijos públicos y hosting compartido conocidos: una entrada
    // así en una lista externa tumbaría miles de sitios ajenos por
    // bloqueo de sufijo (github.io, co.uk, com.mx...). Lista mínima
    // embebida, sin descargar la PSL completa.
    private static final String[] PUBLIC_SUFFIXES = {
            "com.mx", "gob.mx", "edu.mx", "org.mx", "net.mx", "com.br",
            "com.ar", "com.co", "co.uk", "org.uk", "ac.uk", "com.es",
            "com.au", "net.au", "org.au", "co.jp", "com.cn", "com.tw",
            "com.hk", "com.sg", "co.in", "com.in", "co.kr", "com.tr",
            "github.io", "gitlab.io", "appspot.com", "s3.amazonaws.com",
            "amazonaws.com", "netlify.app", "vercel.app", "herokuapp.com",
            "wordpress.com", "blogspot.com", "firebaseapp.com",
            "web.app", "pages.dev", "workers.dev", "r2.dev",
            "azurewebsites.net", "cloudfront.net", "githubusercontent.com",
            "gitlabusercontent.com", "surge.sh", "glitch.me",
            "replit.dev", "repl.co", "ngrok.io", "ngrok-free.app"};

    static boolean isPublicSuffixOrSharedHosting(String domain) {
        if (domain == null) return true;
        String d = domain.trim().toLowerCase(java.util.Locale.US);
        if (d.startsWith("*.")) d = d.substring(2);
        if (d.endsWith(".")) d = d.substring(0, d.length() - 1);
        if (d.isEmpty() || !d.contains(".")) return true;
        for (String s : PUBLIC_SUFFIXES) if (d.equals(s)) return true;
        return false;
    }

    /** Etiquetas del sufijo público (0 si no es sufijo conocido). */
    static int publicSuffixLabels(String domain) {
        if (domain == null) return 0;
        String d = domain.trim().toLowerCase(java.util.Locale.US);
        if (d.endsWith(".")) d = d.substring(0, d.length() - 1);
        int best = 0;
        for (String s : PUBLIC_SUFFIXES) {
            if (d.equals(s) || d.endsWith("." + s)) {
                best = Math.max(best, s.split("\\.").length);
            }
        }
        return best;
    }

    /** Nombres de red local: no deben filtrarse al DNS público. */
    static boolean isLocalName(String domain) {
        if (domain == null) return false;
        String d = domain.trim().toLowerCase(java.util.Locale.US);
        if (d.endsWith(".")) d = d.substring(0, d.length() - 1);
        if (d.isEmpty()) return false;
        if (d.contains(":")) return false; // IPv6, no nombre local
        if (!d.contains(".")) return true; // una etiqueta: red casera
        String[] suffixes = {".local", ".home", ".lan", ".internal",
                ".intranet", ".corp", ".home.arpa", ".localdomain",
                ".in-addr.arpa", ".ip6.arpa", ".alt", ".onion", ".test",
                ".invalid", ".example"};
        for (String s : suffixes) if (d.endsWith(s)) return true;
        return d.equals("localhost") || d.endsWith(".localhost")
                || d.equals("home.arpa");
    }

    /** Host IP privada/local/link-local o nombre local. */
    static boolean isPrivateOrLocalHost(String host) {
        if (host == null) return false;
        String h = host.trim().toLowerCase(java.util.Locale.US);
        if (h.startsWith("[") && h.endsWith("]")) {
            h = h.substring(1, h.length() - 1);
        }
        if (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        if (isLocalName(h)) return true;
        int[] v4 = parseIpv4(h);
        // v4.3 vc43: formas inet_aton que Chromium resuelve igual
        // (0177.0.0.1 octal, 127.1, 192.168.257) también son LAN.
        if (v4 == null) v4 = parseInetAton(h);
        if (v4 != null) {
            return v4[0] == 10 || v4[0] == 127 || v4[0] == 0
                    || (v4[0] == 172 && v4[1] >= 16 && v4[1] <= 31)
                    || (v4[0] == 192 && v4[1] == 168)
                    || (v4[0] == 169 && v4[1] == 254)
                    || (v4[0] == 100 && v4[1] >= 64 && v4[1] <= 127)
                    || v4[0] >= 224;
        }
        if (h.contains(":")) {
            // Cola IPv4 punteada (::ffff:192.168.1.1): convertir a
            // dos grupos hex para que expandV6 la entienda.
            int lastColon = h.lastIndexOf(':');
            int[] tail = parseIpv4(h.substring(lastColon + 1));
            if (tail != null) {
                h = h.substring(0, lastColon + 1)
                        + Integer.toHexString((tail[0] << 8) | tail[1])
                        + ":" + Integer.toHexString((tail[2] << 8) | tail[3]);
            }
            String x = expandV6(h);
            String[] g = x.split(":");
            if (g.length == 8) {
                // IPv4 mapeada ::ffff:a.b.c.d y NAT64 64:ff9b::a.b.c.d:
                // manda la IPv4 escondida (anti-rebinding vc40).
                boolean mapped = g[0].equals("0") && g[1].equals("0")
                        && g[2].equals("0") && g[3].equals("0")
                        && g[4].equals("0") && g[5].equals("ffff");
                boolean nat64 = g[0].equals("64") && g[1].equals("ff9b")
                        && g[2].equals("0") && g[3].equals("0")
                        && g[4].equals("0") && g[5].equals("0");
                if (mapped || nat64) {
                    return isPrivateOrLocalHost(embeddedV4(g[6], g[7]));
                }
                // 6to4 2002:AABB:CCDD:: esconde la IPv4 en g[1],g[2].
                if (g[0].equals("2002")) {
                    return isPrivateOrLocalHost(embeddedV4(g[1], g[2]));
                }
                // Teredo 2001:0::/32: túnel, no se confía como público.
                if (g[0].equals("2001") && g[1].equals("0")) return true;
            }
            return x.equals("0:0:0:0:0:0:0:1") || x.equals("0:0:0:0:0:0:0:0")
                    || x.startsWith("fe8") || x.startsWith("fe9")
                    || x.startsWith("fea") || x.startsWith("feb")
                    || x.startsWith("fc") || x.startsWith("fd")
                    || x.startsWith("ff");
        }
        return false;
    }

    private static String embeddedV4(String hiHex, String loHex) {
        try {
            int hi = Integer.parseInt(hiHex, 16);
            int lo = Integer.parseInt(loHex, 16);
            return (hi >> 8) + "." + (hi & 0xFF) + "."
                    + (lo >> 8) + "." + (lo & 0xFF);
        } catch (Exception e) {
            return "";
        }
    }

    private static int[] parseIpv4(String h) {
        String[] parts = h.split("\\.", -1);
        if (parts.length != 4) return null;
        int[] out = new int[4];
        for (int i = 0; i < 4; i++) {
            if (parts[i].isEmpty() || parts[i].length() > 3) return null;
            for (char c : parts[i].toCharArray()) {
                if (c < '0' || c > '9') return null;
            }
            try { out[i] = Integer.parseInt(parts[i]); }
            catch (Exception e) { return null; }
            if (out[i] > 255) return null;
        }
        return out;
    }

    /** IPv4 en forma inet_aton: 1-4 partes decimal/octal(0)/hex(0x),
     *  la última rellena los bytes que faltan. Null si no es eso. */
    private static int[] parseInetAton(String h) {
        try {
            String[] parts = h.split("\\.", -1);
            if (parts.length < 1 || parts.length > 4) return null;
            long[] vals = new long[parts.length];
            for (int i = 0; i < parts.length; i++) {
                String p = parts[i];
                if (p.isEmpty() || p.length() > 10) return null;
                int radix = 10;
                String digits = p;
                if (p.startsWith("0x") || p.startsWith("0X")) {
                    radix = 16; digits = p.substring(2);
                } else if (p.length() > 1 && p.startsWith("0")) {
                    radix = 8; digits = p.substring(1);
                }
                if (digits.isEmpty()) { vals[i] = 0; continue; }
                vals[i] = Long.parseLong(digits, radix);
                if (vals[i] < 0) return null;
            }
            // Cada parte salvo la última es un byte; la última
            // rellena los bytes restantes.
            int n = parts.length;
            for (int i = 0; i < n - 1; i++) {
                if (vals[i] > 255) return null;
            }
            long lastMax = (1L << (8 * (5 - n))) - 1;
            if (vals[n - 1] > lastMax) return null;
            long addr = 0;
            for (int i = 0; i < n - 1; i++) {
                addr |= vals[i] << (8 * (3 - i));
            }
            addr |= vals[n - 1];
            return new int[]{(int) (addr >> 24) & 0xFF,
                    (int) (addr >> 16) & 0xFF,
                    (int) (addr >> 8) & 0xFF, (int) addr & 0xFF};
        } catch (Exception e) {
            return null;
        }
    }

    /** Una página pública no debe tocar la red local (router,
     *  impresora, servicios caseros) con subrecursos. Si el usuario
     *  abrió él mismo una dirección local como página principal,
     *  sus subrecursos locales sí pasan. */
    static boolean shouldBlockLocalSubresource(String mainUrl,
                                               String requestUrl,
                                               boolean isMainFrame) {
        if (isMainFrame) return false;
        String reqHost = browserHost(requestUrl);
        if (reqHost == null || !isPrivateOrLocalHost(reqHost)) return false;
        return shouldBlockLocalSubresourceHost(
                browserHost(mainUrl), requestUrl, isMainFrame);
    }

    /** Igual, con el host principal ya conocido. El interceptador
     *  corre en hilo fondo y NO puede llamar WebView.getUrl()
     *  (checkThread tumba el proceso): el host lo guarda la UI. */
    static boolean shouldBlockLocalSubresourceHost(String mainHost,
                                               String requestUrl,
                                               boolean isMainFrame) {
        if (isMainFrame) return false;
        String reqHost = browserHost(requestUrl);
        if (reqHost == null || !isPrivateOrLocalHost(reqHost)) return false;
        return mainHost == null || !isPrivateOrLocalHost(mainHost);
    }

    /** Archivo que puede ejecutar/instalar algo: pedir confirmación. */
    static boolean isDangerousDownload(String fileName, String mimeType) {
        String name = fileName == null ? ""
                : fileName.trim().toLowerCase(java.util.Locale.US);
        String[] exts = {".apk", ".xapk", ".apks", ".exe", ".msi", ".bat",
                ".cmd", ".sh", ".jar", ".dex", ".so", ".dmg", ".pkg",
                ".deb", ".rpm", ".scr", ".com", ".ps1", ".vbs", ".js",
                ".html", ".htm", ".svg",
                // v4.3 vc43: más formatos que ejecutan/instalan.
                ".hta", ".lnk", ".url", ".wsf", ".jse", ".vbe", ".reg",
                ".iso", ".img", ".crx", ".xpi", ".mobileconfig"};
        for (String e : exts) if (name.endsWith(e)) return true;
        String mime = mimeType == null ? ""
                : mimeType.trim().toLowerCase(java.util.Locale.US);
        return mime.contains("android.package-archive")
                || mime.contains("x-msdownload")
                || mime.contains("x-sh")
                || mime.equals("text/html")
                || mime.equals("image/svg+xml");
    }

    /** Subir http a https en todo host público: cleartext solo
     *  queda para red local (localhost/IP privada, sin certificado).
     *  Un sitio público solo-http fallará en https con aviso claro
     *  en vez de viajar sin cifrar en silencio. */
    static String httpsUpgradeUrl(String url) {
        if (url == null) return null;
        String u = url.trim();
        if (!u.toLowerCase(java.util.Locale.US).startsWith("http://")) {
            return null;
        }
        String host = browserHost(u);
        if (host == null || isPrivateOrLocalHost(host)) return null;
        return "https://" + u.substring(7);
    }

    /** Redirección de descarga de listas: solo https y solo hosts
     *  de las fuentes conocidas (una fuente comprometida no manda
     *  a bajar la lista desde cualquier servidor). */
    static boolean listRedirectAllowed(String url) {
        String host = browserHost(url);
        if (host == null || url == null
                || !url.trim().toLowerCase(java.util.Locale.US)
                        .startsWith("https://")) return false;
        String[] allowed = {"small.oisd.nl", "big.oisd.nl", "oisd.nl",
                "raw.githubusercontent.com", "github.com",
                "objects.githubusercontent.com",
                "adguardteam.github.io", "phishing.army"};
        for (String a : allowed) {
            if (host.equals(a) || host.endsWith("." + a)) return true;
        }
        return false;
    }

    /** Regla AdGuard de dominio puro; null si es excepción, tiene
     *  modificadores/ruta o no es regla de dominio. Las excepciones
     *  @@ se recogen aparte con adguardExceptionDomain(). */
    static String adguardBlockDomain(String line) {
        if (line == null) return null;
        String s = line.trim().toLowerCase(java.util.Locale.US);
        if (!s.startsWith("||") || s.startsWith("@@")) return null;
        int cut = s.indexOf('^');
        if (cut < 3) return null;
        String rest = s.substring(cut + 1);
        if (!rest.isEmpty()) return null; // modificadores: no adivinar
        String d = s.substring(2, cut);
        if (d.contains("/") || d.contains("*") || d.contains(":")) {
            return null;
        }
        return Prefs.normalize(d);
    }

    static String adguardExceptionDomain(String line) {
        if (line == null) return null;
        String s = line.trim().toLowerCase(java.util.Locale.US);
        if (!s.startsWith("@@||")) return null;
        int cut = s.indexOf('^');
        if (cut < 5) return null;
        String rest = s.substring(cut + 1);
        if (!rest.isEmpty() && !rest.startsWith("$")) return null;
        String d = s.substring(4, cut);
        if (d.contains("/") || d.contains("*") || d.contains(":")) {
            return null;
        }
        return Prefs.normalize(d);
    }

    static int dnsRcode(byte[] resp) {
        return resp == null || resp.length < 4 ? -1 : resp[3] & 0x0F;
    }

    private static int u16at(byte[] b, int off) {
        return ((b[off] & 0xFF) << 8) | (b[off + 1] & 0xFF);
    }

    /** Nombre DNS en un offset, siguiendo punteros de compresión
     *  con tope de saltos (un puntero en círculo no cuelga). */
    static String dnsNameAt(byte[] msg, int off) {
        if (msg == null || off < 0 || off >= msg.length) return null;
        StringBuilder out = new StringBuilder();
        int pos = off;
        int jumps = 0;
        while (pos < msg.length) {
            int len = msg[pos] & 0xFF;
            if (len == 0) break;
            if ((len & 0xC0) == 0xC0) {
                if (pos + 1 >= msg.length || ++jumps > 8) return null;
                pos = ((len & 0x3F) << 8) | (msg[pos + 1] & 0xFF);
                continue;
            }
            if (len > 63 || pos + 1 + len > msg.length) return null;
            if (out.length() > 0) out.append('.');
            for (int i = 0; i < len; i++) {
                out.append((char) (msg[pos + 1 + i] & 0xFF));
            }
            pos += 1 + len;
            if (out.length() > 253) return null;
        }
        return out.length() == 0 ? null
                : out.toString().toLowerCase(java.util.Locale.US);
    }

    private static int dnsNameEnd(byte[] msg, int off) {
        int pos = off;
        while (pos < msg.length) {
            int len = msg[pos] & 0xFF;
            if (len == 0) return pos + 1;
            if ((len & 0xC0) == 0xC0) return pos + 2;
            if (len > 63 || pos + 1 + len > msg.length) return -1;
            pos += 1 + len;
        }
        return -1;
    }

    /**
     * Revisa la sección de respuestas: CNAME hacia un dominio
     * bloqueado (cloaking: metrics.sitio.com -> tracker.net) y
     * A/AAAA privadas para un nombre público (rebinding contra la
     * LAN) se frenan. Nombres locales y lista blanca del usuario
     * no se tocan aquí; quien llama ya decidió el qname.
     */
    static boolean dnsAnswerIsDangerous(byte[] query, byte[] resp,
                                        java.util.Set<String> blocked) {
        if (!dnsResponseMatchesQuery(query, resp)) return true;
        String qname = dnsNameAt(query, 12);
        if (qname == null || isLocalName(qname)) return false;
        int qEnd = questionEnd(resp);
        if (qEnd < 0) return true;
        int answers = u16at(resp, 6);
        int pos = qEnd;
        for (int i = 0; i < answers; i++) {
            int nameEnd = dnsNameEnd(resp, pos);
            if (nameEnd < 0 || nameEnd + 10 > resp.length) return true;
            int type = u16at(resp, nameEnd);
            int rdLen = u16at(resp, nameEnd + 8);
            int rd = nameEnd + 10;
            if (rd + rdLen > resp.length) return true;
            if (type == 5) { // CNAME
                String target = dnsNameAt(resp, rd);
                if (target != null && blocked != null
                        && BlockList.matchesSuffix(target, blocked)) {
                    return true;
                }
                if (target != null && isLocalName(target)) return true;
            } else if (type == 1 && rdLen == 4) { // A
                String ip = (resp[rd] & 0xFF) + "." + (resp[rd + 1] & 0xFF)
                        + "." + (resp[rd + 2] & 0xFF) + "."
                        + (resp[rd + 3] & 0xFF);
                if (isPrivateOrLocalHost(ip)) return true;
            } else if (type == 28 && rdLen == 16) { // AAAA
                StringBuilder ip = new StringBuilder();
                for (int g = 0; g < 16; g += 2) {
                    if (ip.length() > 0) ip.append(':');
                    ip.append(Integer.toHexString(u16at(resp, rd + g)));
                }
                if (isPrivateOrLocalHost(ip.toString())) return true;
            }
            pos = rd + rdLen;
        }
        return false;
    }

    /** Destinos CNAME de la respuesta (para cloaking). */
    static java.util.List<String> dnsAnswerCnameTargets(byte[] resp) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (resp == null || resp.length < 13) return out;
        int qEnd = questionEnd(resp);
        if (qEnd < 0) return out;
        int answers = u16at(resp, 6);
        int pos = qEnd;
        for (int i = 0; i < answers; i++) {
            int nameEnd = dnsNameEnd(resp, pos);
            if (nameEnd < 0 || nameEnd + 10 > resp.length) break;
            int type = u16at(resp, nameEnd);
            int rdLen = u16at(resp, nameEnd + 8);
            int rd = nameEnd + 10;
            if (rd + rdLen > resp.length) break;
            if (type == 5) {
                String target = dnsNameAt(resp, rd);
                if (target != null) out.add(target);
            } else if ((type == 64 || type == 65) && rdLen > 2) {
                // SVCB/HTTPS: el TargetName puede esconder un tracker
                // (cloaking moderno) en AliasMode (prioridad 0) y
                // también en modo servicio (prioridad > 0, con hints
                // y ECH el navegador ni pregunta por ese nombre).
                // "." o vacío es el propio nombre: no es destino.
                String target = dnsNameAt(resp, rd + 2);
                if (target != null && !target.isEmpty()
                        && !target.equals(".")) out.add(target);
            }
            pos = rd + rdLen;
        }
        return out;
    }

    /** ¿Alguna IP de la respuesta es privada/local? Revisa Answer,
     *  Authority y Additional, A/AAAA y hints SVCB/HTTPS (vc40).
     *  Respuesta malformada con registros anunciados = peligrosa
     *  (antes un registro roto escondía los siguientes). */
    static boolean dnsAnswerHasPrivateIp(byte[] resp) {
        if (resp == null || resp.length < 13) return false;
        if ((resp[2] & 0x02) != 0) return false; // truncada: reintento TCP
        int qEnd = questionEnd(resp);
        if (qEnd < 0) return false;
        int total = u16at(resp, 6) + u16at(resp, 8) + u16at(resp, 10);
        int pos = qEnd;
        for (int i = 0; i < total; i++) {
            int nameEnd = dnsNameEnd(resp, pos);
            if (nameEnd < 0 || nameEnd + 10 > resp.length) return true;
            int type = u16at(resp, nameEnd);
            int rdLen = u16at(resp, nameEnd + 8);
            int rd = nameEnd + 10;
            if (rd + rdLen > resp.length) return true;
            if (type == 1 && rdLen == 4) {
                if (isPrivateOrLocalHost(ipv4At(resp, rd))) return true;
            } else if (type == 28 && rdLen == 16) {
                if (isPrivateOrLocalHost(ipv6At(resp, rd))) return true;
            } else if ((type == 64 || type == 65) && rdLen > 3) {
                if (svcbHintHasPrivateIp(resp, rd, rd + rdLen)) return true;
            }
            pos = rd + rdLen;
        }
        return false;
    }

    private static String ipv4At(byte[] b, int off) {
        return (b[off] & 0xFF) + "." + (b[off + 1] & 0xFF) + "."
                + (b[off + 2] & 0xFF) + "." + (b[off + 3] & 0xFF);
    }

    private static String ipv6At(byte[] b, int off) {
        StringBuilder ip = new StringBuilder();
        for (int g = 0; g < 16; g += 2) {
            if (ip.length() > 0) ip.append(':');
            ip.append(Integer.toHexString(u16at(b, off + g)));
        }
        return ip.toString();
    }

    /** Params SVCB/HTTPS: clave 4 = ipv4hint, clave 6 = ipv6hint. */
    private static boolean svcbHintHasPrivateIp(byte[] resp, int rd,
                                                int end) {
        int pos = dnsNameEnd(resp, rd + 2); // prioridad + TargetName
        if (pos < 0 || pos > end) return true;
        while (pos + 4 <= end) {
            int key = u16at(resp, pos);
            int len = u16at(resp, pos + 2);
            int val = pos + 4;
            if (val + len > end) return true;
            if (key == 4) {
                for (int o = val; o + 4 <= val + len; o += 4) {
                    if (isPrivateOrLocalHost(ipv4At(resp, o))) return true;
                }
            } else if (key == 6) {
                for (int o = val; o + 16 <= val + len; o += 16) {
                    if (isPrivateOrLocalHost(ipv6At(resp, o))) return true;
                }
            }
            pos = val + len;
        }
        return false;
    }

    /** TTL mínimo de las respuestas, o -1 si no parsea. */
    static long dnsMinTtlSeconds(byte[] resp) {
        if (resp == null || resp.length < 13) return -1;
        int qEnd = questionEnd(resp);
        if (qEnd < 0) return -1;
        int answers = u16at(resp, 6);
        if (answers <= 0) return -1;
        long min = Long.MAX_VALUE;
        int pos = qEnd;
        for (int i = 0; i < answers; i++) {
            int nameEnd = dnsNameEnd(resp, pos);
            if (nameEnd < 0 || nameEnd + 10 > resp.length) return -1;
            long ttl = ((long) u16at(resp, nameEnd + 4) << 16)
                    | u16at(resp, nameEnd + 6);
            int rdLen = u16at(resp, nameEnd + 8);
            min = Math.min(min, ttl);
            pos = nameEnd + 10 + rdLen;
            if (pos > resp.length) return -1;
        }
        return min == Long.MAX_VALUE ? -1 : min;
    }

    /** Respuesta de error DNS (SERVFAIL=2) en vez de dejar la consulta colgada. */
    static byte[] buildErrorResponse(byte[] query, int rcode) {
        if (query == null || query.length < 12) return new byte[0];
        int pos = 12;
        while (pos < query.length && query[pos] != 0) {
            int step = (query[pos] & 0xFF) + 1;
            if (step > 64 || pos + step > query.length) break;
            pos += step;
        }
        int questionEnd = Math.min(query.length, pos + 1 + 4);
        byte[] resp = new byte[questionEnd];
        System.arraycopy(query, 0, resp, 0, questionEnd);
        resp[2] = (byte) 0x81;                       // respuesta + recursión deseada
        resp[3] = (byte) (0x80 | (rcode & 0x0F));    // recursión disponible + rcode
        resp[4] = 0; resp[5] = 1;                    // QDCOUNT = 1
        resp[6] = 0; resp[7] = 0;                    // ANCOUNT = 0
        resp[8] = 0; resp[9] = 0;                    // NSCOUNT = 0
        resp[10] = 0; resp[11] = 0;                  // ARCOUNT = 0
        return resp;
    }

    // ---------- Correcciones navegador v4.3 vc39 ----------

    /** Dominio registrable aproximado (sufijo público + 1 etiqueta).
     *  IP/localhost/nombre de una etiqueta: él mismo. */
    static String registrableDomain(String host) {
        if (host == null) return null;
        String h = host.trim().toLowerCase(java.util.Locale.US);
        if (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        if (h.isEmpty() || !h.contains(".") || parseIpv4(h) != null
                || h.contains(":")) {
            return h.isEmpty() ? null : h;
        }
        String[] labels = h.split("\\.");
        int rootLabels = publicSuffixLabels(h) > 0
                ? publicSuffixLabels(h) + 1 : 2;
        if (labels.length <= rootLabels) return h;
        StringBuilder out = new StringBuilder();
        for (int i = labels.length - rootLabels; i < labels.length; i++) {
            if (out.length() > 0) out.append('.');
            out.append(labels[i]);
        }
        return out.toString();
    }

    /** Subrecurso del mismo dominio registrable que la página
     *  principal: es el propio sitio, no un tercero. */
    static boolean isFirstParty(String mainHost, String requestHost) {
        if (mainHost == null || requestHost == null) return false;
        String a = registrableDomain(mainHost);
        String b = registrableDomain(requestHost);
        return a != null && a.equals(b);
    }

    /** Cleartext (http) solo red local; https siempre. */
    static boolean cleartextAllowed(String url) {
        if (url == null) return false;
        String u = url.trim().toLowerCase(java.util.Locale.US);
        if (u.startsWith("https://")) return true;
        if (!u.startsWith("http://")) return false;
        String host = browserHost(url);
        return host != null && isPrivateOrLocalHost(host);
    }

    /** Fallback web de un intent:// (S.browser_fallback_url), solo
     *  http/https con host real. null si no hay o es peligroso. */
    static String intentFallbackUrl(String url) {
        if (url == null) return null;
        String marker = "S.browser_fallback_url=";
        int at = url.indexOf(marker);
        if (at < 0) return null;
        String rest = url.substring(at + marker.length());
        int end = rest.length();
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (c == ';' || c == '#') { end = i; break; }
        }
        String encoded = rest.substring(0, end);
        String decoded;
        try {
            decoded = java.net.URLDecoder.decode(encoded, "UTF-8");
        } catch (Exception e) {
            return null;
        }
        if (browserHost(decoded) == null) return null;
        String upgraded = httpsUpgradeUrl(decoded);
        return upgraded != null ? upgraded : decoded;
    }

    /** Host envuelto en *.translate.goog (bet365-com.translate.goog
     *  -> bet365.com; -- es guión real, - es punto). null si no es. */
    static String translateGoogWrappedHost(String host) {
        if (host == null) return null;
        String h = host.trim().toLowerCase(java.util.Locale.US);
        String suffix = ".translate.goog";
        if (!h.endsWith(suffix)) return null;
        String label = h.substring(0, h.length() - suffix.length());
        if (label.isEmpty() || label.contains(".")) return null;
        String decoded = label.replace("--", "\u0001")
                .replace("-", ".").replace("\u0001", "-");
        return browserHost("https://" + decoded) == null ? null : decoded;
    }

    /** Apps externas solo desde la página principal y con gesto. */
    static boolean externalAppAllowed(boolean isMainFrame,
                                      boolean hasGesture) {
        return isMainFrame && hasGesture;
    }

    /** UA sin la marca "; wv" de WebView: algunos sitios sirven
     *  versión rota o bloquean al verla. Derivado del default. */
    static String userAgentWithoutWv(String ua) {
        if (ua == null) return null;
        return ua.replace("; wv)", ")").replace("; wv;", ";")
                .replace(" wv)", ")");
    }

    /** Recursos web concedibles sin diálogo: solo el ID protegido
     *  de DRM. Cámara/micrófono nunca se conceden aquí. */
    static String[] grantableWebResources(String[] resources) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (resources != null) {
            for (String r : resources) {
                if ("android.webkit.resource.PROTECTED_MEDIA_ID"
                        .equals(r)) {
                    out.add(r);
                }
            }
        }
        return out.toArray(new String[0]);
    }

    /** Aviso por error HTTP solo página principal y >=400; el
     *  cuerpo que mandó el sitio (su 404 útil) no se pisa. */
    static boolean shouldWarnHttpError(boolean isMainFrame, int status) {
        return isMainFrame && status >= 400;
    }

    /** Generación de navegación vigente: un error viejo no pisa
     *  la navegación nueva ni una pestaña de fondo. */
    static boolean browserErrorStillCurrent(int errorGeneration,
                                            int currentGeneration,
                                            boolean isActiveTab) {
        return isActiveTab && errorGeneration == currentGeneration;
    }
}
