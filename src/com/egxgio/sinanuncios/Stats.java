package com.egxgio.sinanuncios;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Contadores en memoria con guardado espaciado (no escribir disco en cada bloqueo). */
public final class Stats {
    private static final String PREFS = "stats";
    private static final int MAX_LAST = 30;
    private static final long FLUSH_MS = 20000; // throttle real vc40: antes commit cada ~2 s con tráfico

    private static boolean loaded = false;
    private static String day = "";
    private static int today = 0;
    private static int total = 0;
    private static String last = "";
    private static String lastDomain = "";
    private static long lastFlush = 0;
    private static boolean dirty = false;
    // Debounce real (v4.1): antes solo se guardaba si llegaba OTRO
    // bloqueo pasados 2 s; una ráfaga seguida de silencio se perdía
    // si el fabricante mataba el proceso. Ahora el primer cambio
    // agenda un guardado que se ejecuta solo, llegue o no otro
    // evento, fuera del hilo que lo pidió y sin escribir por evento.
    // Ese mismo guardado refresca el widget (contador al día sin
    // costo por bloqueo).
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
        synchronized (Stats.class) {
            flushScheduled = false;
            ctx = appCtx;
        }
        if (ctx == null) return;
        // commit() fuera del hilo principal y del hilo lector DNS.
        new Thread(() -> {
            flush(ctx);
            EgxWidget.refresh(ctx);
        }, "egx-stats-flush").start();
    };

    private static void scheduleFlush(Context ctx) {
        synchronized (Stats.class) {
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
            synchronized (Stats.class) { flushScheduled = false; }
            final Context c = ctx.getApplicationContext();
            new Thread(() -> flush(c), "egx-flush-fallback").start();
        }
    }
    /** Conteo por día "yyyy-MM-dd" -> bloqueados, últimos 7 días. */
    private static final Map<String, Integer> BY_DAY = new HashMap<>();
    /** Conteo por dominio bloqueado, para el top. */
    private static final Map<String, Integer> BY_DOMAIN = new HashMap<>();
    /** Última vez visto por dominio: el top caduca a las 24 h,
     *  igual que el Registro (antes era permanente). */
    private static final Map<String, Long> BY_DOMAIN_AT = new HashMap<>();
    static final long DOMAIN_RETENTION_MS = 24L * 60 * 60 * 1000;

    private Stats() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static String dayStr(Date d) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d);
    }

    private static synchronized void ensureLoaded(Context ctx) {
        if (loaded) return;
        // Datos viejos con otro tipo no deben tumbar el arranque.
        try {
            SharedPreferences p = prefs(ctx);
            day = safeString(p, "day");
            today = Math.max(0, safeInt(p, "today"));
            total = Math.max(0, safeInt(p, "total"));
            last = safeString(p, "last");
            parseMap(safeString(p, "by_day"), BY_DAY);
            parseMap(safeString(p, "by_domain"), BY_DOMAIN);
            parseLongMap(safeString(p, "by_domain_at"), BY_DOMAIN_AT);
            pruneOldDomains(System.currentTimeMillis());
        } catch (Throwable ignored) {}
        loaded = true;
    }

    private static String safeString(SharedPreferences p, String k) {
        try { String v = p.getString(k, ""); return v == null ? "" : v; }
        catch (Throwable ignored) { return ""; }
    }
    private static int safeInt(SharedPreferences p, String k) {
        try { return p.getInt(k, 0); }
        catch (Throwable ignored) { return 0; }
    }

    private static void parseMap(String s, Map<String, Integer> out) {
        if (s == null || s.isEmpty()) return;
        if (s.length() > 200000) s = s.substring(0, 200000);
        for (String part : s.split(";")) {
            if (out.size() >= 500) break;
            int eq = part.lastIndexOf('=');
            if (eq <= 0) continue;
            try {
                out.put(part.substring(0, eq),
                        Math.max(0, Integer.parseInt(part.substring(eq + 1))));
            } catch (NumberFormatException ignored) {}
        }
    }

    private static void parseLongMap(String s, Map<String, Long> out) {
        if (s == null || s.isEmpty()) return;
        if (s.length() > 200000) s = s.substring(0, 200000);
        for (String part : s.split(";")) {
            if (out.size() >= 500) break;
            int eq = part.lastIndexOf('=');
            if (eq <= 0) continue;
            try {
                out.put(part.substring(0, eq),
                        Long.parseLong(part.substring(eq + 1)));
            } catch (NumberFormatException ignored) {}
        }
    }

    private static String serializeLongMap(Map<String, Long> map) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Long> e : map.entrySet()) {
            if (sb.length() > 0) sb.append(';');
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    /** Fuera dominios sin verse en 24 h (o sin fecha tras migrar
     *  solo si ya pasó un día desde que se les puso fecha). */
    private static void pruneOldDomains(long now) {
        long cutoff = now - DOMAIN_RETENTION_MS;
        BY_DOMAIN.keySet().removeIf(d -> {
            Long at = BY_DOMAIN_AT.get(d);
            return at != null && (at < cutoff || at > now + 5L * 60 * 1000);
        });
        BY_DOMAIN_AT.keySet().retainAll(BY_DOMAIN.keySet());
        // Migración: dominios viejos sin fecha reciben fecha de hoy
        // y caducan en 24 h si no vuelven a bloquearse.
        for (String d : BY_DOMAIN.keySet()) {
            if (!BY_DOMAIN_AT.containsKey(d)) BY_DOMAIN_AT.put(d, now);
        }
    }

    private static String serializeMap(Map<String, Integer> map) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            if (sb.length() > 0) sb.append(';');
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    public static synchronized void recordBlocked(Context ctx, String domain) {
        if (domain == null || ctx == null) return;
        // Privado: el bloqueo funciona, pero no se guarda ni el
        // dominio ni el conteo (y el ahorro, que sale de este total,
        // tampoco crece). Vale para DNS y para el navegador, que
        // registran por aquí.
        if (Prefs.isPrivateBrowsing(ctx)) return;
        domain = domain.replace(';', '_').replace('=', '_').replace('\n', '_');
        ensureLoaded(ctx);
        String t = dayStr(new Date());
        if (!t.equals(day)) { day = t; today = 0; }
        today = saturatingInc(today);
        total = saturatingInc(total);
        Integer dc = BY_DAY.get(t);
        BY_DAY.put(t, dc == null ? 1 : saturatingInc(dc));
        pruneDays();
        Integer c = BY_DOMAIN.get(domain);
        BY_DOMAIN.put(domain, c == null ? 1 : saturatingInc(c));
        BY_DOMAIN_AT.put(domain, System.currentTimeMillis());
        if (BY_DOMAIN.size() > 400) pruneDomains();
        if (!domain.equals(lastDomain)) {
            lastDomain = domain;
            String time = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
            StringBuilder sb = new StringBuilder(time + "  " + domain);
            if (!last.isEmpty()) {
                String[] lines = last.split("\n");
                for (int i = 0; i < lines.length && i < MAX_LAST - 1; i++) {
                    sb.append('\n').append(lines[i]);
                }
            }
            last = sb.toString();
        }
        dirty = true;
        // Nada de disco en el hilo lector: se agenda el guardado
        // (debounce) y se ejecuta aunque no llegue otro bloqueo.
        scheduleFlush(ctx);
    }

    /** +1 sin desbordar: un valor corrupto en MAX no pasa a
     *  negativo ni se reinicia el contador al recargar. */
    static int saturatingInc(int v) {
        return v >= Integer.MAX_VALUE ? Integer.MAX_VALUE : v + 1;
    }

    private static void pruneDays() {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -7);
        String cutoff = dayStr(cal.getTime());
        // Fechas futuras (reloj adelantado y corregido, viaje con
        // cambio de día hacia atrás) tampoco quedan para siempre
        // inflando la semana: se tolera mañana, no más.
        Calendar future = Calendar.getInstance();
        future.add(Calendar.DAY_OF_YEAR, 1);
        String maxDay = dayStr(future.getTime());
        BY_DAY.keySet().removeIf(d -> d.compareTo(cutoff) <= 0
                || d.compareTo(maxDay) > 0);
    }

    private static void pruneDomains() {
        List<Map.Entry<String, Integer>> list = new ArrayList<>(BY_DOMAIN.entrySet());
        list.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        BY_DOMAIN.clear();
        for (int i = 0; i < Math.min(100, list.size()); i++) {
            BY_DOMAIN.put(list.get(i).getKey(), list.get(i).getValue());
        }
        BY_DOMAIN_AT.keySet().retainAll(BY_DOMAIN.keySet());
    }

    public static synchronized void flush(Context ctx) {
        if (!loaded || !dirty) return;
        boolean saved = prefs(ctx).edit()
                .putString("day", day)
                .putInt("today", today)
                .putInt("total", total)
                .putString("last", last)
                .putString("by_day", serializeMap(BY_DAY))
                .putString("by_domain", serializeMap(BY_DOMAIN))
                .putString("by_domain_at", serializeLongMap(BY_DOMAIN_AT))
                // commit (no apply), v3.7: si HONOR mata el proceso, el
                // contador ya quedó en disco y no retrocede al abrir.
                .commit();
        if (!saved) return; // disco lleno: no dar por guardado
        dirty = false;
        lastFlush = System.currentTimeMillis();
    }

    /** Pone en cero contadores y estadísticas. No toca ajustes ni listas. */
    public static synchronized void reset(Context ctx) {
        Handler h = handler();
        if (h != null) h.removeCallbacks(SCHEDULED_FLUSH);
        flushScheduled = false;
        ensureLoaded(ctx);
        day = dayStr(new Date());
        today = 0;
        total = 0;
        last = "";
        lastDomain = "";
        BY_DAY.clear();
        BY_DOMAIN.clear();
        BY_DOMAIN_AT.clear();
        dirty = true;
        flush(ctx);
        EgxWidget.refresh(ctx);
    }

    /** Borra dominios del Registro/top sin tocar contadores. */
    public static synchronized void clearDomainHistory(Context ctx) {
        ensureLoaded(ctx);
        BY_DOMAIN.clear();
        BY_DOMAIN_AT.clear();
        last = "";
        lastDomain = "";
        dirty = true;
        flush(ctx);
    }

    public static synchronized int todayCount(Context ctx) {
        ensureLoaded(ctx);
        return dayStr(new Date()).equals(day) ? today : 0;
    }

    public static synchronized int weekCount(Context ctx) {
        ensureLoaded(ctx);
        pruneDays();
        long sum = 0;
        for (int v : BY_DAY.values()) sum += Math.max(0, v);
        return (int) Math.min(Integer.MAX_VALUE, sum);
    }

    public static synchronized int totalCount(Context ctx) {
        ensureLoaded(ctx);
        return total;
    }

    public static synchronized String lastBlocked(Context ctx) {
        ensureLoaded(ctx);
        return last;
    }

    /** Top dominios bloqueados, "dominio ×N" por línea. */
    public static synchronized String topBlocked(Context ctx, int max) {
        StringBuilder sb = new StringBuilder();
        for (String[] pair : topBlockedPairs(ctx, max)) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(pair[0]).append("  ×").append(pair[1]);
        }
        return sb.toString();
    }

    /** Top en pares [dominio, conteo] para filas alineadas (v3.7). */
    public static synchronized List<String[]> topBlockedPairs(Context ctx, int max) {
        ensureLoaded(ctx);
        pruneOldDomains(System.currentTimeMillis());
        List<Map.Entry<String, Integer>> list = new ArrayList<>(BY_DOMAIN.entrySet());
        list.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        List<String[]> out = new ArrayList<>();
        for (int i = 0; i < Math.min(max, list.size()); i++) {
            out.add(new String[]{list.get(i).getKey(),
                    String.valueOf(list.get(i).getValue())});
        }
        return out;
    }
}
