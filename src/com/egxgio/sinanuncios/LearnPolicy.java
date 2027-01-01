package com.egxgio.sinanuncios;

import java.util.Locale;

/**
 * Aprendizaje local seguro (v3.4): detecta subdominios con pinta de
 * anuncio/rastreo vistos repetidos. Todo queda en el teléfono, nada se
 * manda a ningún servidor. Nunca raíces ni servicios conocidos: solo
 * subdominios obvios, y todo lo aprendido se puede borrar.
 *
 * v4.1: coherente con el candado de raíces. El núcleo protegido
 * (google.com, www.bbva.mx, api.draftea.mx…) jamás se aprende; un
 * subdominio de rastreo bajo esa raíz (ads.google.com,
 * sdk.draftea.mx…) sí puede ser candidato si hoy pasa, pero nunca
 * se aprende lo que ya está bloqueado (sería redundante).
 */
final class LearnPolicy {
    private LearnPolicy() {}

    // CDN/servicios de dispositivo: jamás candidatos aunque digan
    // "metrics" (romperlos deja sin actualizaciones/servicios al
    // teléfono). Las marcas con raíz protegida ya no van aquí: su
    // núcleo lo cubre V3Policy.isProtectedDomain y su rastreo sí
    // puede ser candidato.
    private static final String[] KNOWN = {
            "hicloud.", "honor.", "xiaomi.", "samsung.", "huawei.",
            "akamai", "cloudfront.", "fastly.",
            "gstatic.", "googleapis.", "ytimg.", "fbcdn.", "scdn.",
            "cdninstagram.", "googlevideo.", "jtvnw.", "twitchcdn.",
            "discordcdn."};

    private static final String[] STRONG = {
            "adserver", "adservice", "adservices", "popunder", "bannerads",
            "doubleclick", "adnetwork", "adtrack", "clickads", "adsystem"};
    private static final String[] WEAK = {
            "ads", "ad", "analytics", "tracking", "tracker", "telemetry",
            "metrics", "banner", "click", "cpc", "pixel", "beacon",
            "collect", "events", "sdk", "marketing", "anuncios",
            "publicidad", "rastreo"};

    // Sufijos de dos etiquetas: sitio.com.mx es raíz, no subdominio.
    private static final String[] TWO_LABEL_SUFFIX = {
            "com.mx", "gob.mx", "edu.mx", "org.mx", "net.mx",
            "com.br", "com.ar", "com.co", "co.uk", "com.es"};

    /** 0 = nada, 1 = candidato (preguntar), 2 = obvio (auto si se repite). */
    static int score(String domain) {
        return score(domain, false);
    }

    /**
     * Igual que score(domain), pero lo ya bloqueado no se aprende:
     * si una lista ya lo tumba, aprenderlo no aporta nada y solo
     * ensucia "Descubiertos".
     */
    static int score(String domain, boolean alreadyBlocked) {
        if (domain == null || alreadyBlocked) return 0;
        String d = domain.trim().toLowerCase(Locale.US);
        if (d.endsWith(".")) d = d.substring(0, d.length() - 1);
        String[] labels = d.split("\\.");
        if (labels.length < 3) return 0; // nunca raíces (ejemplo.com)
        // Raíz registrable real: sitio.com.mx y sitio.github.io son
        // raíces, no subdominios de rastreo. Solo se juzga lo que
        // cuelga DEBAJO de esa raíz.
        int suffixLabels = NetPolicy.publicSuffixLabels(d);
        int rootLabels = suffixLabels > 0 ? suffixLabels + 1 : 2;
        if (labels.length <= rootLabels) return 0;
        // Núcleo protegido jamás; su rastreo sí puede ser candidato.
        if (V3Policy.isProtectedDomain(d)) return 0;
        for (String k : KNOWN) if (d.contains(k)) return 0;
        // Solo se juzgan las etiquetas de subdominio (antes de la
        // raíz aproximada de dos etiquetas).
        int subCount = labels.length - rootLabels;
        for (int i = 0; i < subCount; i++) {
            for (String s : STRONG) if (labels[i].contains(s)) return 2;
        }
        for (int i = 0; i < subCount; i++) {
            String sub = labels[i];
            for (String w : WEAK) {
                if (sub.equals(w) || sub.startsWith(w + "-")
                        || sub.endsWith("-" + w)
                        || sub.startsWith(w) && sub.length() <= w.length() + 2) {
                    return 1;
                }
            }
            if (V3Policy.isTrackingLabel(sub)) return 1;
        }
        // "ads" pegado en cualquier etiqueta del subdominio: candidato.
        for (int i = 0; i < subCount; i++) {
            if (labels[i].contains("ads") || labels[i].contains("track")) {
                return 1;
            }
        }
        return 0;
    }

    /** Auto-bloqueo: patrón fuerte y visto al menos 5 veces. */
    static boolean shouldAutoBlock(String domain, int seen) {
        return shouldAutoBlock(domain, seen, false);
    }

    static boolean shouldAutoBlock(String domain, int seen,
                                   boolean alreadyBlocked) {
        return score(domain, alreadyBlocked) == 2 && seen >= 5;
    }

    /** Candidato para mostrar en "Descubiertos": patrón y visto 3+ veces. */
    static boolean isCandidate(String domain, int seen) {
        return isCandidate(domain, seen, false);
    }

    static boolean isCandidate(String domain, int seen,
                               boolean alreadyBlocked) {
        return score(domain, alreadyBlocked) >= 1 && seen >= 3;
    }

    /** ¿Una entrada de lista externa rompería una raíz protegida?
     *  True si la entrada ES una raíz protegida, un padre de ella o
     *  un subdominio de su núcleo (bloquearla tumbaría el servicio).
     *  Un subdominio de anuncios/rastreo de esa raíz sí se permite
     *  en la lista: ads.google.com / sdk.draftea.mx no rompen nada. */
    static boolean breaksProtectedRoot(String entry) {
        if (entry == null) return true;
        String e = entry.trim().toLowerCase(Locale.US);
        if (e.startsWith("*.")) e = e.substring(2);
        if (e.endsWith(".")) e = e.substring(0, e.length() - 1);
        if (e.isEmpty()) return true;
        // Sufijo público/hosting compartido: bloquearlo tumbaría
        // miles de sitios ajenos (co.uk, github.io, com.mx...).
        if (NetPolicy.isPublicSuffixOrSharedHosting(e)) return true;
        for (String root : V3Policy.protectedRoots()) {
            if (root.equals(e) || root.endsWith("." + e)) return true;
        }
        return V3Policy.isProtectedDomain(e);
    }
}
