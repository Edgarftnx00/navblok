package com.egxgio.sinanuncios;

/**
 * Decisiones puras de video del navegador (v4.3): pantalla flotante
 * (picture-in-picture) y reproducción en segundo plano / pantalla
 * apagada. Sin Android, para probarlas en JVM.
 */
final class VideoPolicy {
    private VideoPolicy() {}

    /** PiP existe desde Android 8 (API 26), nuestro mínimo. */
    static boolean pipSupported(int sdk) {
        return sdk >= 26;
    }

    /**
     * Al salir de la app (Home / recientes) se entra a flotante solo
     * si el complemento está encendido, estamos en el navegador y hay
     * un video reproduciéndose de verdad. Nunca en otra pestaña de
     * la app ni con el video en pausa.
     */
    static boolean shouldEnterPip(boolean enabled, boolean inBrowser,
                                  boolean videoPlaying, int sdk) {
        return enabled && inBrowser && videoPlaying && pipSupported(sdk);
    }

    /**
     * Con la pantalla apagada o la app en segundo plano, el video
     * sigue sonando solo si el complemento está encendido y hay un
     * video reproduciéndose. Si el usuario pausó, nada se mantiene
     * despierto (sin gasto de batería en vano).
     */
    static boolean shouldKeepPlayingInBackground(boolean enabled,
                                                 boolean videoPlaying) {
        return enabled && videoPlaying;
    }

    /**
     * Relación de aspecto para la ventana flotante, recortada al
     * rango que Android acepta (1:2.39 a 2.39:1). Sin medidas
     * válidas, 16:9.
     */
    static float pipAspectRatio(int width, int height) {
        if (width <= 0 || height <= 0) return 16f / 9f;
        float ratio = (float) width / (float) height;
        float min = 1f / 2.39f;
        float max = 2.39f;
        if (ratio < min) return min;
        if (ratio > max) return max;
        return ratio;
    }

    /**
     * v4.3 corregido: PiP automático del sistema (Android 12+) solo
     * si el complemento está encendido, estamos en el navegador, hay
     * video sonando y el teléfono permite PiP a la app. Antes se
     * dejaba apagado y se confiaba en onUserLeaveHint, que en
     * MagicOS no bastó: el video no flotaba.
     */
    static boolean shouldAutoEnterPip(boolean enabled, boolean inBrowser,
                                      boolean videoPlaying, int sdk,
                                      boolean pipAllowed) {
        return enabled && inBrowser && videoPlaying && sdk >= 31
                && pipAllowed;
    }

    /**
     * v4.3 corregido: el servicio de segundo plano arranca en cuanto
     * el video suena, con la app todavía en primer plano. Arrancarlo
     * al salir/apagar pantalla es tarde: Android 12+ puede negarlo
     * desde segundo plano y el video se pausaba.
     */
    static boolean shouldStartMediaService(boolean enabled,
                                           boolean videoPlaying) {
        return enabled && videoPlaying;
    }

    /** Numerador/denominador enteros (x100) para Rational de Android. */
    static int[] pipAspectParts(int width, int height) {
        float ratio = pipAspectRatio(width, height);
        return new int[]{Math.round(ratio * 100f), 100};
    }

    // ---------- Foco de audio vc39: nunca robarlo en primer plano ----------
    // Valores de AudioManager: GAIN=1, LOSS=-1, LOSS_TRANSIENT=-2,
    // LOSS_TRANSIENT_CAN_DUCK=-3.
    static final int FOCUS_IGNORE = 0;
    static final int FOCUS_PAUSE = 1;
    static final int FOCUS_RESUME = 2;
    static final int FOCUS_REMEMBER = 3;

    /** Pedir foco solo al pasar a segundo plano sonando. En primer
     *  plano el foco es del WebView: pedírselo lo pausaba (YouTube
     *  se pausaba solo). */
    static boolean shouldRequestAudioFocus(boolean enabled,
                                           boolean videoPlaying,
                                           boolean inBackground) {
        return enabled && videoPlaying && inBackground;
    }

    /** Qué hacer ante un cambio de foco. Pérdida transitoria corta
     *  (aviso, asistente) no pausa por nuestra mano: se recuerda y
     *  al volver el foco (GAIN) se reanuda si estaba sonando.
     *  Pérdida permanente (otra app/llamada larga) sí pausa. */
    static int audioFocusAction(int change, boolean wasPlaying) {
        if (change == 1) return wasPlaying ? FOCUS_RESUME : FOCUS_IGNORE;
        if (change == -1) return FOCUS_PAUSE;
        if (change == -2 || change == -3) {
            return wasPlaying ? FOCUS_REMEMBER : FOCUS_IGNORE;
        }
        return FOCUS_IGNORE;
    }

    /** Solo actuar en transiciones play/pausa, no en cada aviso
     *  repetido del puente (rectángulo/tamaño). */
    static boolean videoTransition(boolean wasPlaying, boolean playing) {
        return wasPlaying != playing;
    }

    /** Cubo de tokens del puente JS: máx. 4 avisos/s por pestaña. */
    static boolean bridgeCallAllowed(long windowStartMs, int countInWindow,
                                     long nowMs) {
        if (nowMs - windowStartMs >= 1000) return true;
        return countInWindow < 4;
    }
}
