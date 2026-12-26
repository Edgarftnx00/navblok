package com.egxgio.sinanuncios;

/**
 * Qué se puede hacer al tocar un dominio del Registro (v4.0):
 * bloquearlo o permitirlo al instante, con confirmación clara.
 * Clase pura para probarla en JVM.
 *
 * v4.1: el núcleo de una raíz protegida (bancos, redes, Draftea)
 * no se toca, pero un subdominio de anuncios/rastreo bajo esa raíz
 * (ads.google.com, sdk.draftea.mx…) sí se puede bloquear/permitir
 * sin tumbar el sitio principal.
 */
final class DomainActionPolicy {
    static final int OFFER_BLOCK = 0;    // hoy pasa: ofrecer Bloquear
    static final int OFFER_ALLOW = 1;    // hoy cae: ofrecer Permitir
    static final int PROTECTED = 2;      // núcleo protegido: no se toca

    private DomainActionPolicy() {}

    /**
     * protectedDomain gana siempre (bancos, redes, núcleo de Draftea:
     * bloquearlos rompería apps que Edgar usa). Si hoy está bloqueado
     * se ofrece permitir; si hoy pasa, bloquear.
     */
    static int offer(boolean currentlyBlocked, boolean protectedDomain) {
        if (protectedDomain) return PROTECTED;
        return currentlyBlocked ? OFFER_ALLOW : OFFER_BLOCK;
    }

    static String stateLabel(boolean currentlyBlocked, boolean protectedDomain,
                             boolean userBlocked, boolean userAllowed) {
        if (protectedDomain) {
            return "Este sitio está protegido: NavShield Pro nunca lo bloquea "
                    + "para no romper tus apps.";
        }
        if (userBlocked) return "Tú lo bloqueaste desde el Registro.";
        if (userAllowed) return "Tú lo permitiste desde el Registro.";
        return currentlyBlocked
                ? "Hoy está bloqueado por las listas de NavShield Pro."
                : "Hoy está permitido: pasa sin bloqueo.";
    }

    /** ¿Este dominio es intocable? Solo el núcleo protegido; un
     *  subdominio de rastreo bajo la raíz no lo es. */
    static boolean isActionProtected(String domain) {
        return V3Policy.isProtectedDomain(domain);
    }

    /** Oferta según el dominio real (v4.1). */
    static int offerForDomain(String domain, boolean currentlyBlocked) {
        return offer(currentlyBlocked, isActionProtected(domain));
    }

    /** Etiqueta según el dominio real (v4.1): aclara que bloquear el
     *  rastreo no tumba el sitio principal protegido. */
    static String stateLabelForDomain(String domain,
                                      boolean currentlyBlocked,
                                      boolean userBlocked,
                                      boolean userAllowed) {
        String base = stateLabel(currentlyBlocked,
                isActionProtected(domain), userBlocked, userAllowed);
        if (!userBlocked && !userAllowed
                && V3Policy.isProtectedTrackingSubdomain(domain)) {
            return base + " Es un subdominio de anuncios/rastreo de un "
                    + "sitio protegido: bloquearlo no tumba el sitio "
                    + "principal.";
        }
        return base;
    }
}
