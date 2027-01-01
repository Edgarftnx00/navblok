package com.egxgio.sinanuncios;

import java.util.Locale;

/**
 * Tamaño de letra para cifras que deben verse COMPLETAS en una línea.
 *
 * v3.9: el autoSize de Android con ancho wrap_content no encogía la
 * cifra en el HONOR de Edgar y, con elipsis activada, mostraba
 * "15,7…" en Semana/Total. La solución es determinista: el tamaño
 * se elige por la longitud del texto ya formateado (con comas) y
 * nunca se usa elipsis en números.
 *
 * v4.1: magnitudes grandes (1,000,000 y más, hasta billones) con
 * escalones extra para que tampoco se corten en columna, héroe,
 * escudo ni widget.
 *
 * Anchos de referencia (dp): columna de estadística ≈ 96 dp libres
 * en una pantalla de 360 dp; cifra héroe ≈ 300 dp; escudo del
 * navegador 76 dp; widget ≈ 152 dp libres (180 − padding). Una
 * cifra en negrita mide ≈ 0.58 × tamaño por carácter (la coma,
 * menos), así que estos tamaños caben con margen.
 */
public final class NumberFit {
    private NumberFit() {}

    /** Con letra grande del sistema, el sp elegido se divide entre
     *  fontScale para que el tamaño efectivo en dp sea el calculado
     *  y la cifra no se corte (antes se recortaba desde ~1.5). */
    public static float scaledForFontScale(int sp, float fontScale) {
        float fs = fontScale > 0 ? fontScale : 1f;
        if (fs <= 1f) return sp;
        return Math.max(8f, sp / fs);
    }

    /** Cifra completa con comas: 1000000 -> "1,000,000". */
    public static String format(long value) {
        return String.format(Locale.US, "%,d", value);
    }

    /** Columnas Hoy/Semana/Total de Registro. */
    public static int statTextSizeSp(int textLength) {
        if (textLength <= 3) return 26;   // 301
        if (textLength <= 5) return 23;   // 9,999
        if (textLength <= 6) return 21;   // 15,764
        if (textLength <= 7) return 19;   // 100,000
        if (textLength <= 9) return 15;   // 1,000,000
        if (textLength <= 11) return 13;  // 100,000,000
        if (textLength <= 13) return 11;  // 10,000,000,000
        if (textLength <= 15) return 9;   // 1,000,000,000,000
        if (textLength <= 17) return 9;
        return 8;
    }

    /** Cifra grande de Inicio (ancho completo de la tarjeta). */
    public static int heroTextSizeSp(int textLength) {
        if (textLength <= 5) return 48; // 7,254 completo sin empujar la tarjeta
        if (textLength <= 7) return 44;   // 100,000
        if (textLength <= 9) return 40;   // 1,000,000
        if (textLength <= 11) return 34;  // 100,000,000
        if (textLength <= 13) return 30;
        if (textLength <= 15) return 26;  // 1,000,000,000,000
        if (textLength <= 17) return 23;
        return 20;
    }

    /** Escudo del navegador: "escudo 1,234" en una píldora de 76 dp. */
    public static int shieldTextSizeSp(int textLength) {
        if (textLength <= 6) return 13;   // escudo 999
        if (textLength <= 8) return 12;   // escudo 15,764
        if (textLength <= 10) return 11;  // escudo 100,000
        if (textLength <= 12) return 10;  // escudo 1,000,000
        if (textLength <= 14) return 9;
        return 8;
    }

    /** Contador del widget (v4.1): completo también con millones. */
    public static int widgetTextSizeSp(int textLength) {
        if (textLength <= 3) return 30;   // 301
        if (textLength <= 5) return 28;   // 9,999
        if (textLength <= 7) return 24;   // 100,000
        if (textLength <= 9) return 20;   // 1,000,000
        if (textLength <= 11) return 17;  // 100,000,000
        if (textLength <= 13) return 14;
        if (textLength <= 15) return 12;
        return 10;
    }
}
