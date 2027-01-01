package com.egxgio.sinanuncios;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

/**
 * Registro de consultas DNS (últimas 100), guardado en el teléfono.
 * v3.7: antes vivía solo en memoria y "Actividad reciente" amanecía
 * vacía aunque hubiera cientos de bloqueos hoy (al matar el proceso
 * o instalar encima se perdía). Ahora se carga al arrancar y se
 * guarda espaciado, igual que Stats, sin escribir disco por consulta.
 */
public final class QueryLog {
    public static final class Entry {
        public final String time;
        public final String domain;
        public final boolean blocked;
        public final long atMs;
        Entry(String time, String domain, boolean blocked) {
            this(time, domain, blocked, System.currentTimeMillis());
        }
        Entry(String time, String domain, boolean blocked, long atMs) {
            this.time = time;
            this.domain = domain;
            this.blocked = blocked;
            this.atMs = atMs;
        }
    }
    // Retención corta: el Registro es historial DNS de todo el
    // teléfono; no se guarda más de 24 horas.
    static final long RETENTION_MS = 24L * 60 * 60 * 1000;

    private static final String PREFS = "querylog";
    private static final int MAX = 100;
    private static final long FLUSH_MS = 20000; // throttle real vc40
    private static final Deque<Entry> ENTRIES = new ArrayDeque<>();
    private static String lastKey = "";
    private static boolean loaded = false;
    private static boolean dirty = false;
    private static long lastFlush = 0;
    // Debounce real (v4.1), igual que Stats: el primer cambio agenda
    // un guardado que se ejecuta solo a los 2 s aunque no llegue
    // otra consulta; antes una ráfaga seguida de silencio se perdía
    // si mataban el proceso. Sin escribir a disco por evento y
    // fuera del hilo lector DNS.
    // Perezoso y protegido: crear el Handler al cargar la clase
    // rompería los tests JVM (stub de Android sin Looper).
    private static Handler handlerCache = null;
    private static Handler handler() {
        if (handlerCache == null) {
            try { handlerCache = new Handler(Looper.getMainLooper()); }
            catch (Throwable ignored) { return null; }
        }
        return handlerCache;
    }
    private static Context appCtx = null;
    private static boolean flushScheduled = false;
    private static final Runnable SCHEDULED_FLUSH = () -> {
        Context ctx;
        synchronized (QueryLog.class) {
            flushScheduled = false;
            ctx = appCtx;
        }
        if (ctx != null) {
            new Thread(() -> flush(ctx), "egx-log-flush").start();
        }
    };

    private static void scheduleFlush(Context ctx) {
        synchronized (QueryLog.class) {
            appCtx = ctx.getApplicationContext();
            if (flushScheduled) return;
            flushScheduled = true;
        }
        Handler h = handler();
        if (h != null) {
            h.postDelayed(SCHEDULED_FLUSH, FLUSH_MS);
        } else {
            // Sin Looper (no debería pasar en Android): guardar ya
            // en otro hilo en vez de perder la ráfaga.
            synchronized (QueryLog.class) { flushScheduled = false; }
            final Context c = ctx.getApplicationContext();
            new Thread(() -> flush(c), "egx-flush-fallback").start();
        }
    }

    private QueryLog() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
    private static String safeEntries(Context ctx) {
        try {
            String v = prefs(ctx).getString("entries", "");
            return v == null ? "" : v;
        } catch (Throwable ignored) { return ""; }
    }

    private static synchronized void ensureLoaded(Context ctx) {
        if (loaded || ctx == null) return;
        long now = System.currentTimeMillis();
        long cutoff = now - RETENTION_MS;
        for (Entry e : decode(safeEntries(ctx))) {
            // atMs 0 (formato viejo) o futuro: caducado, no eterno.
            if (e.atMs <= 0 || e.atMs < cutoff
                    || e.atMs > now + 5L * 60 * 1000) continue;
            ENTRIES.addLast(e);
            if (ENTRIES.size() >= MAX) break;
        }
        if (!ENTRIES.isEmpty()) {
            Entry first = ENTRIES.peekFirst();
            lastKey = first.domain + "|" + first.blocked;
        }
        loaded = true;
    }

    /** Texto guardado: una línea "HH:mm:ss|1|dominio" por entrada. */
    static String encode(List<Entry> entries) {
        StringBuilder sb = new StringBuilder();
        for (Entry e : entries) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(e.time).append('|').append(e.blocked ? '1' : '0')
                    .append('|').append(e.domain)
                    .append('|').append(e.atMs);
        }
        return sb.toString();
    }

    /** Lee el texto guardado; líneas corruptas se ignoran. */
    static List<Entry> decode(String stored) {
        List<Entry> out = new ArrayList<>();
        if (stored == null || stored.isEmpty()) return out;
        if (stored.length() > 60000) stored = stored.substring(0, 60000);
        for (String line : stored.split("\n")) {
            String[] parts = line.split("\\|", 4);
            if (parts.length < 3 || parts[2].trim().isEmpty()) continue;
            long at = 0;
            if (parts.length >= 4) {
                try { at = Long.parseLong(parts[3].trim()); }
                catch (Exception ignored) {}
            }
            out.add(new Entry(parts[0].trim(), parts[2].trim(),
                    "1".equals(parts[1].trim()), at));
            if (out.size() >= MAX) break;
        }
        return out;
    }

    public static synchronized void record(Context ctx, String domain,
                                           boolean blocked) {
        if (domain == null || ctx == null) return;
        // Privado deja cero rastro en el Registro (DNS y navegador
        // registran por aquí); el bloqueo sigue funcionando.
        if (Prefs.isPrivateBrowsing(ctx)) return;
        ensureLoaded(ctx);
        String key = domain + "|" + blocked;
        // Evita inundar el registro con la misma consulta repetida seguida.
        if (key.equals(lastKey) && !ENTRIES.isEmpty()) return;
        lastKey = key;
        String time = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
        ENTRIES.addFirst(new Entry(time, domain, blocked));
        long cutoff = System.currentTimeMillis() - RETENTION_MS;
        ENTRIES.removeIf(e -> e.atMs <= 0 || e.atMs < cutoff);
        while (ENTRIES.size() > MAX) ENTRIES.removeLast();
        dirty = true;
        scheduleFlush(ctx);
    }

    public static synchronized void flush(Context ctx) {
        if (ctx == null || !loaded || !dirty) return;
        // commit (no apply): si el fabricante mata el proceso justo
        // después, el registro ya quedó en disco.
        boolean saved = prefs(ctx).edit().putString("entries",
                encode(new ArrayList<>(ENTRIES))).commit();
        if (!saved) return; // disco lleno: seguir sucio y reintentar
        dirty = false;
        lastFlush = System.currentTimeMillis();
    }

    public static synchronized List<Entry> snapshot(Context ctx, String filter) {
        ensureLoaded(ctx);
        // Podar también al leer: el proceso del VPN vive días y la
        // promesa de 24 h no puede depender de reiniciar la app.
        long now = System.currentTimeMillis();
        long cutoff = now - RETENTION_MS;
        int before = ENTRIES.size();
        ENTRIES.removeIf(e -> e.atMs <= 0 || e.atMs < cutoff
                || e.atMs > now + 5L * 60 * 1000);
        if (ENTRIES.size() != before) { dirty = true; scheduleFlush(ctx); }
        List<Entry> out = new ArrayList<>();
        String f = filter == null ? "" : filter.trim().toLowerCase(Locale.ROOT);
        for (Entry e : ENTRIES) {
            if (f.isEmpty() || e.domain.toLowerCase(Locale.ROOT).contains(f)) out.add(e);
        }
        return out;
    }

    /** Borra memoria y disco (Reiniciar contador). */
    public static synchronized void clear(Context ctx) {
        Handler h = handler();
        if (h != null) h.removeCallbacks(SCHEDULED_FLUSH);
        flushScheduled = false;
        ENTRIES.clear();
        lastKey = "";
        dirty = false;
        loaded = true;
        if (ctx != null) prefs(ctx).edit().remove("entries").commit();
    }

    public static synchronized int size() {
        return ENTRIES.size();
    }
}
