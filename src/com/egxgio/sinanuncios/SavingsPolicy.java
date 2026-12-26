package com.egxgio.sinanuncios;

import java.util.Locale;

/**
 * Estimación honesta de datos y tiempo ahorrados (v4.0).
 *
 * No se mide el tamaño real de cada anuncio (eso exigiría bajarlo,
 * justo lo que se evita). Se estima con valores conservadores por
 * petición bloqueada y la interfaz lo marca siempre como estimado:
 * 30 KB y 0.25 s por anuncio/rastreador bloqueado. Clase pura para
 * probarla en JVM.
 *
 * v4.1: formato claro en todas las magnitudes (KB con pocos
 * bloqueos, MB/GB/TB con muchos; "<1 min", horas y días) y sin
 * desbordar con conteos enormes.
 */
final class SavingsPolicy {
    static final long BYTES_PER_BLOCK = 30L * 1024L;
    static final double SECONDS_PER_BLOCK = 0.25;

    private SavingsPolicy() {}

    static long estimatedBytes(long blocked) {
        if (blocked <= 0) return 0;
        if (blocked > Long.MAX_VALUE / BYTES_PER_BLOCK) {
            return Long.MAX_VALUE;
        }
        return blocked * BYTES_PER_BLOCK;
    }

    static long estimatedSeconds(long blocked) {
        if (blocked <= 0) return 0;
        return Math.round(blocked * SECONDS_PER_BLOCK);
    }

    /** "0 MB", "30 KB", "2.9 MB", "462 MB", "1.4 GB", "2.7 TB". */
    static String formatData(long blocked) {
        if (blocked <= 0) return "0 MB";
        long bytes = estimatedBytes(blocked);
        double kb = bytes / 1024.0;
        if (kb < 1024.0) {
            return String.format(Locale.US, "%,d KB", Math.round(kb));
        }
        double mb = kb / 1024.0;
        if (mb < 10.0) return String.format(Locale.US, "%.1f MB", mb);
        if (mb < 1024.0) {
            return String.format(Locale.US, "%,d MB", Math.round(mb));
        }
        double gb = mb / 1024.0;
        if (gb < 1024.0) return String.format(Locale.US, "%.1f GB", gb);
        return String.format(Locale.US, "%.1f TB", gb / 1024.0);
    }

    /** "0 min", "<1 min", "8 min", "1 h 6 min", "2 h", "2 d 21 h". */
    static String formatTime(long blocked) {
        if (blocked <= 0) return "0 min";
        long minutes = Math.round(estimatedSeconds(blocked) / 60.0);
        if (minutes == 0) return "<1 min";
        if (minutes < 60) return minutes + " min";
        long hours = minutes / 60;
        long rest = minutes % 60;
        if (hours < 24) {
            return rest == 0 ? hours + " h" : hours + " h " + rest + " min";
        }
        long days = hours / 24;
        long restHours = hours % 24;
        return restHours == 0 ? days + " d"
                : days + " d " + restHours + " h";
    }
}
