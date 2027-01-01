package com.egxgio.sinanuncios;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Ajustes del usuario: DNS, lista blanca, apps excluidas, arranque. */
public final class Prefs {
    private static final String NAME = "ajustes";

    public static final String[] DNS_NAMES = {"Cloudflare", "Google", "Quad9"};
    public static final String[][] DNS_SERVERS = {
            {"1.1.1.1", "1.0.0.1"},
            {"8.8.8.8", "8.8.4.4"},
            {"9.9.9.9", "149.112.112.112"}};

    private Prefs() {}

    private static SharedPreferences p(Context ctx) {
        return ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    // Lecturas a prueba de datos viejos: si una clave quedó guardada
    // con otro tipo en una versión anterior, SharedPreferences truena
    // con ClassCastException y la app no abría (splash y cierre).
    // Aquí cualquier lectura rara devuelve el valor por defecto.
    static boolean getBool(Context ctx, String key, boolean def) {
        try { return p(ctx).getBoolean(key, def); }
        catch (Throwable ignored) { return def; }
    }
    static int getIntSafe(Context ctx, String key, int def) {
        try { return p(ctx).getInt(key, def); }
        catch (Throwable ignored) { return def; }
    }
    static long getLongSafe(Context ctx, String key, long def) {
        try { return p(ctx).getLong(key, def); }
        catch (Throwable ignored) { return def; }
    }
    static String getStringSafe(Context ctx, String key, String def) {
        try {
            String v = p(ctx).getString(key, def);
            return v == null ? def : v;
        } catch (Throwable ignored) { return def; }
    }
    static Set<String> getSetSafe(Context ctx, String key) {
        try {
            Set<String> v = p(ctx).getStringSet(key, new HashSet<>());
            Set<String> out = new HashSet<>();
            if (v != null) for (String x : v) if (x != null) out.add(x);
            return out;
        } catch (Throwable ignored) { return new HashSet<>(); }
    }

    public static int dnsIndex(Context ctx) {
        int i = getIntSafe(ctx, "dns", 0);
        return (i >= 0 && i < DNS_NAMES.length) ? i : 0;
    }

    public static void setDnsIndex(Context ctx, int i) {
        p(ctx).edit().putInt("dns", i).apply();
    }

    public static String[] dnsServers(Context ctx) {
        return DNS_SERVERS[dnsIndex(ctx)];
    }

    // ---- Buscador del navegador integrado ----
    public static final String[] SEARCH_NAMES = {"DuckDuckGo", "Google", "Bing"};

    public static int searchIndex(Context ctx) {
        return NetPolicy.clampSearchEngine(getIntSafe(ctx, "search_engine", 0));
    }

    public static void setSearchIndex(Context ctx, int i) {
        p(ctx).edit().putInt("search_engine",
                NetPolicy.clampSearchEngine(i)).apply();
    }

    // ---- Complementos propios del navegador (interruptores) ----
    public static boolean addonDarkMode(Context ctx) {
        return getBool(ctx, "addon_dark", false);
    }

    public static void setAddonDarkMode(Context ctx, boolean on) {
        p(ctx).edit().putBoolean("addon_dark", on).apply();
    }

    public static boolean addonHideAdGaps(Context ctx) {
        return getBool(ctx, "addon_hide_gaps", false);
    }

    public static void setAddonHideAdGaps(Context ctx, boolean on) {
        p(ctx).edit().putBoolean("addon_hide_gaps", on).apply();
    }

    // Anuncios rapidísimos en el navegador (encendido por defecto)
    public static boolean addonFastAds(Context ctx) {
        return getBool(ctx, "addon_fast_ads", true);
    }

    public static void setAddonFastAds(Context ctx, boolean on) {
        p(ctx).edit().putBoolean("addon_fast_ads", on).apply();
    }

    // Quitar avisos de cookies en el navegador (encendido por defecto)
    public static boolean addonCookieConsent(Context ctx) {
        return getBool(ctx, "addon_cookie_consent", true);
    }

    public static void setAddonCookieConsent(Context ctx, boolean on) {
        p(ctx).edit().putBoolean("addon_cookie_consent", on).apply();
    }

    // v4.3: pantalla flotante + video en segundo plano (encendido
    // de fábrica: es lo que Edgar pidió; se puede apagar aquí).
    public static boolean addonBackgroundVideo(Context ctx) {
        return getBool(ctx, "addon_background_video", true);
    }

    public static void setAddonBackgroundVideo(Context ctx, boolean on) {
        p(ctx).edit().putBoolean("addon_background_video", on).apply();
    }

    // v4.3: bloqueo fuerte del navegador (popunders + cosmético
    // dinámico). Encendido de fábrica, gobernado por pausa/APAGAR.
    public static boolean addonStrongAds(Context ctx) {
        return getBool(ctx, "addon_strong_ads", true);
    }

    public static void setAddonStrongAds(Context ctx, boolean on) {
        p(ctx).edit().putBoolean("addon_strong_ads", on).apply();
    }

    public static int addonVideoSpeedIndex(Context ctx) {
        return BrowserAddons.clampVideoSpeedIndex(
                getIntSafe(ctx, "addon_video_speed", 0));
    }

    public static void setAddonVideoSpeedIndex(Context ctx, int i) {
        p(ctx).edit().putInt("addon_video_speed",
                BrowserAddons.clampVideoSpeedIndex(i)).apply();
    }

    // ---- Seguridad: anti-phishing y anti-minería (encendido por defecto) ----
    public static boolean securityOn(Context ctx) {
        return getBool(ctx, "security_on", true);
    }

    public static void setSecurityOn(Context ctx, boolean on) {
        p(ctx).edit().putBoolean("security_on", on).apply();
        BlockList.reloadWhitelist(ctx);
    }

    // ---- Anti-salto DoH de navegadores (encendido por defecto) ----
    public static boolean antiBypassOn(Context ctx) {
        return getBool(ctx, "anti_bypass_on", true);
    }

    public static void setAntiBypassOn(Context ctx, boolean on) {
        p(ctx).edit().putBoolean("anti_bypass_on", on).apply();
        BlockList.reloadWhitelist(ctx);
    }

    // ---- Bloqueo completo: listas grandes en línea (encendido) ----
    public static boolean fullBlockOn(Context ctx) {
        return getBool(ctx, "full_block_on", true);
    }
    public static void setFullBlockOn(Context ctx, boolean on) {
        p(ctx).edit().putBoolean("full_block_on", on).apply();
    }

    // ---- Estado compartido v4.1 (lo lee MainActivity) ----
    // Privado: mientras esté encendido no se guarda rastro alguno
    // (contador, Registro, ahorro derivado ni aprendizaje); el
    // bloqueo sigue funcionando igual, solo no se registra nada.
    public static void setPrivateBrowsing(Context ctx, boolean v) {
        // commit (no apply): si el proceso muere justo al entrar a
        // incógnito, el flag ya está en disco y al reabrir se limpia
        // el rastro. Se alterna rara vez; el coste es mínimo.
        p(ctx).edit().putBoolean("private_browsing", v).commit();
    }

    public static boolean isPrivateBrowsing(Context ctx) {
        return ctx != null && getBool(ctx, "private_browsing", false);
    }

    // Esperando red: el servicio lo publica en cada cambio de estado
    // para que la pantalla no diga "Bloqueando" ni "Apagado" cuando
    // en realidad está reintentando solo (fail-open, internet normal).
    public static void setWaitingForNetwork(Context ctx, boolean v) {
        if (ctx != null) p(ctx).edit().putBoolean("waiting_network", v).apply();
    }

    public static boolean isWaitingForNetwork(Context ctx) {
        return ctx != null && getBool(ctx, "waiting_network", false);
    }

    // "Bloquear conexiones sin VPN" de Android (lockdown), publicado
    // por el servicio con VpnService.isLockdownEnabled() cuando la
    // API lo permite; sirve para avisar y para no soltar el túnel
    // en pausa/espera dejando al teléfono sin internet.
    public static void setLockdownEnabled(Context ctx, boolean v) {
        if (ctx != null) p(ctx).edit().putBoolean("lockdown_enabled", v).apply();
    }

    public static boolean isLockdownEnabled(Context ctx) {
        return ctx != null && getBool(ctx, "lockdown_enabled", false);
    }

    // VPN siempre activa de Android, publicada por el servicio.
    public static void setAlwaysOnEnabled(Context ctx, boolean v) {
        if (ctx != null) p(ctx).edit().putBoolean("always_on_enabled", v).apply();
    }

    public static boolean isAlwaysOnEnabled(Context ctx) {
        return ctx != null && getBool(ctx, "always_on_enabled", false);
    }

    // Notificaciones: pedir una sola vez, no en cada arranque.
    public static boolean notifAsked(Context ctx) {
        return ctx != null && getBool(ctx, "notif_asked", false);
    }

    public static void setNotifAsked(Context ctx) {
        if (ctx != null) p(ctx).edit().putBoolean("notif_asked", true).apply();
    }

    // Reintentos de listas: tope para no descargar cada 15 min
    // para siempre si una fuente/disco falla de forma permanente.
    public static int listRetryCount(Context ctx) {
        return ctx == null ? 0 : getIntSafe(ctx, "list_retry_count", 0);
    }

    public static void setListRetryCount(Context ctx, int n) {
        if (ctx != null) p(ctx).edit()
                .putInt("list_retry_count", Math.max(0, n)).apply();
    }

    // Limpieza WebView pendiente (service workers de incógnito):
    // se completa al reabrir, antes de crear WebViews.
    public static boolean webViewCleanupPending(Context ctx) {
        return ctx != null && getBool(ctx, "webview_cleanup_pending", false);
    }

    public static void setWebViewCleanupPending(Context ctx, boolean v) {
        if (ctx != null) p(ctx).edit()
                .putBoolean("webview_cleanup_pending", v).commit();
    }

    // ---- Aprendizaje local (encendido; todo queda en el teléfono) ----
    public static boolean learnOn(Context ctx) {
        return getBool(ctx, "learn_on", true);
    }
    public static void setLearnOn(Context ctx, boolean on) {
        p(ctx).edit().putBoolean("learn_on", on).apply();
    }

    // Cachés en memoria del aprendizaje: observeAllowed() corre por
    // consulta permitida y antes copiaba conjuntos y re-parseaba el
    // texto de candidatos en cada una (latencia en el hilo DNS).
    // Se invalidan en cada mutación hecha desde esta clase.
    private static volatile java.util.Set<String> learnedCache = null;
    private static volatile java.util.Set<String> dismissedCache = null;
    private static volatile java.util.Map<String, Integer> candidatesCache = null;
    private static volatile java.util.Map<String, String> candidateDaysCache = null;

    /** Dominios aprendidos/auto-bloqueados o confirmados por el usuario. */
    public static java.util.Set<String> learned(Context ctx) {
        java.util.Set<String> c = learnedCache;
        if (c == null) {
            c = getSetSafe(ctx, "learned");
            learnedCache = c;
        }
        return new HashSet<>(c);
    }
    public static synchronized void addLearned(Context ctx, String domain) {
        String d = normalize(domain);
        if (d == null || NetPolicy.isPublicSuffixOrSharedHosting(d)) return;
        java.util.Set<String> s = learned(ctx);
        if (s.size() >= 5000 && !s.contains(d)) return;
        s.add(d);
        learnedCache = new HashSet<>(s);
        p(ctx).edit().putStringSet("learned", s).apply();
        BlockList.reloadWhitelist(ctx);
    }
    public static synchronized void removeLearned(Context ctx, String domain) {
        String d = normalize(domain);
        java.util.Set<String> s = learned(ctx);
        if (d != null) s.remove(d); s.remove(domain);
        learnedCache = new HashSet<>(s);
        p(ctx).edit().putStringSet("learned", s).apply();
        BlockList.reloadWhitelist(ctx);
    }
    public static synchronized void clearLearned(Context ctx) {
        learnedCache = new HashSet<>();
        candidatesCache = new java.util.HashMap<>();
        candidateDaysCache = new java.util.HashMap<>();
        p(ctx).edit().remove("learned").remove("candidates")
                .remove("candidates_days").commit();
        BlockList.reloadWhitelist(ctx);
    }
    /** Candidatos descartados por el usuario ("Permitir"): no reaparecen. */
    public static java.util.Set<String> dismissed(Context ctx) {
        java.util.Set<String> c = dismissedCache;
        if (c == null) {
            c = getSetSafe(ctx, "dismissed");
            dismissedCache = c;
        }
        return new HashSet<>(c);
    }
    public static synchronized void dismissCandidate(Context ctx, String domain) {
        String d = normalize(domain);
        if (d == null) return;
        java.util.Set<String> s = dismissed(ctx);
        if (s.size() >= 1000 && !s.contains(d)) return;
        s.add(d);
        dismissedCache = new HashSet<>(s);
        p(ctx).edit().putStringSet("dismissed", s).apply();
    }
    /** Conteo de candidatos "dominio=veces" separados por coma, tope 200.
     *  En disco también van primer/último día (candidates_days) para
     *  que una sola ráfaga no auto-bloquee y lo viejo caduque. */
    public static java.util.Map<String,Integer> candidates(Context ctx) {
        java.util.Map<String, Integer> c = candidatesCache;
        if (c == null) {
            c = new java.util.HashMap<>();
            String raw = getStringSafe(ctx, "candidates", "");
            if (raw.length() > 100000) raw = raw.substring(0, 100000);
            for (String e : raw.split(",")) {
                if (c.size() >= 500) break;
                int i = e.lastIndexOf('=');
                if (i > 0) try { c.put(e.substring(0,i), Integer.parseInt(e.substring(i+1))); }
                catch (Exception ignored) {}
            }
            candidatesCache = c;
        }
        return new java.util.HashMap<>(c);
    }

    private static String todayKey() {
        return new java.text.SimpleDateFormat("yyyyMMdd",
                java.util.Locale.US).format(new java.util.Date());
    }

    private static java.util.Map<String,String> candidateDays(Context ctx) {
        java.util.Map<String,String> c = candidateDaysCache;
        if (c == null) {
            c = new java.util.HashMap<>();
            String raw = getStringSafe(ctx, "candidates_days", "");
            if (raw.length() > 100000) raw = raw.substring(0, 100000);
            for (String e : raw.split(",")) {
                if (c.size() >= 500) break;
                int i = e.lastIndexOf('=');
                if (i > 0) c.put(e.substring(0, i), e.substring(i + 1));
            }
            candidateDaysCache = c;
        }
        return new java.util.HashMap<>(c);
    }
    /** Observa un dominio permitido; auto-bloquea solo lo obvio repetido. */
    public static synchronized void observeAllowed(Context ctx, String domain) {
        // Privado deja cero rastro: tampoco se aprende de lo navegado.
        if (isPrivateBrowsing(ctx)) return;
        if (!learnOn(ctx) || domain == null) return;
        if (LearnPolicy.score(domain) == 0) return;
        String d = domain.toLowerCase(java.util.Locale.US);
        if (learnedCache == null) learnedCache = getSetSafe(ctx, "learned");
        if (dismissedCache == null) dismissedCache = getSetSafe(ctx, "dismissed");
        if (learnedCache.contains(d) || dismissedCache.contains(d)) return;
        java.util.Map<String,Integer> m = candidates(ctx);
        java.util.Map<String,String> days = candidateDays(ctx);
        String today = todayKey();
        // Caducidad: candidatos sin verse en 30 días salen y dejan
        // sitio (200 basura ya no bloquean el aprendizaje siempre).
        try {
            long cutoff = Long.parseLong(new java.text.SimpleDateFormat(
                    "yyyyMMdd", java.util.Locale.US).format(
                    new java.util.Date(System.currentTimeMillis()
                            - 30L * 24 * 60 * 60 * 1000)));
            java.util.Iterator<java.util.Map.Entry<String,String>> it =
                    days.entrySet().iterator();
            while (it.hasNext()) {
                java.util.Map.Entry<String,String> e = it.next();
                String last = e.getValue().contains("-")
                        ? e.getValue().substring(
                                e.getValue().indexOf('-') + 1)
                        : e.getValue();
                try {
                    if (Long.parseLong(last) < cutoff) {
                        m.remove(e.getKey()); it.remove();
                    }
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
        int seen = m.containsKey(d) ? m.get(d) + 1 : 1;
        String span = days.get(d);
        String first = span == null ? today
                : (span.contains("-") ? span.substring(0, span.indexOf('-'))
                        : span);
        days.put(d, first + "-" + today);
        // Auto-bloqueo solo si se vio en días distintos: una página
        // no puede envenenarlo consultando 5 veces en una carga.
        if (LearnPolicy.shouldAutoBlock(d, seen) && !first.equals(today)) {
            m.remove(d); days.remove(d);
            saveCandidates(ctx, m); saveCandidateDays(ctx, days);
            addLearned(ctx, d); return;
        }
        if (m.size() >= 200 && !m.containsKey(d)) {
            // Desalojo del candidato más débil/viejo, no bloqueo total.
            String weakest = null; int weakestSeen = Integer.MAX_VALUE;
            for (java.util.Map.Entry<String,Integer> e : m.entrySet()) {
                if (e.getValue() < weakestSeen) {
                    weakestSeen = e.getValue(); weakest = e.getKey();
                }
            }
            if (weakest == null || weakestSeen > 3) return;
            m.remove(weakest); days.remove(weakest);
        }
        m.put(d, Math.min(seen, 999));
        // Cachés en memoria siempre; a disco solo al cruzar
        // umbrales o cada 10 repeticiones (antes: apply() por
        // cada observación en candidatos_days).
        candidateDaysCache = new java.util.HashMap<>(days);
        candidatesCache = new java.util.HashMap<>(m);
        if (seen <= 5 || seen % 10 == 0) {
            saveCandidates(ctx, m);
            saveCandidateDays(ctx, days);
        }
    }
    private static void saveCandidates(Context ctx, java.util.Map<String,Integer> m) {
        candidatesCache = new java.util.HashMap<>(m);
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<String,Integer> e : m.entrySet()) {
            if (sb.length() > 0) sb.append(',');
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        p(ctx).edit().putString("candidates", sb.toString()).apply();
    }
    private static void saveCandidateDays(Context ctx,
                                          java.util.Map<String,String> m) {
        candidateDaysCache = new java.util.HashMap<>(m);
        StringBuilder sb = new StringBuilder();
        for (java.util.Map.Entry<String,String> e : m.entrySet()) {
            if (sb.length() > 0) sb.append(',');
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        p(ctx).edit().putString("candidates_days", sb.toString()).apply();
    }

    public static synchronized void forgetCandidate(Context ctx, String domain) {
        String d = normalize(domain);
        java.util.Map<String,Integer> m = candidates(ctx);
        java.util.Map<String,String> days = candidateDays(ctx);
        if (d != null) { m.remove(d); days.remove(d); }
        m.remove(domain); days.remove(domain);
        saveCandidates(ctx, m); saveCandidateDays(ctx, days);
    }

    // ---- DNS cifrado DoH ----
    // Encendido por defecto en v4.3 para que el proveedor de internet
    // no vea los sitios buscados. Si DoH falla, AdBlockVpnService usa
    // DNS normal al instante (fail-open): nunca deja sin internet.
    // Quien ya lo apagó a propósito conserva su elección guardada.
    public static boolean dohOn(Context ctx) {
        return getBool(ctx, "doh_on", true);
    }

    public static void setDohOn(Context ctx, boolean on) {
        p(ctx).edit().putBoolean("doh_on", on).apply();
    }


    // ---- Modo noche programado para páginas ----
    public static boolean nightScheduleOn(Context ctx) {
        return getBool(ctx, "night_schedule_on", false);
    }
    public static void setNightScheduleOn(Context ctx, boolean on) {
        p(ctx).edit().putBoolean("night_schedule_on", on).apply();
    }
    public static int nightStartMinute(Context ctx) {
        return FeaturePolicy.clampMinuteOfDay(
                getIntSafe(ctx, "night_start_minute", 21 * 60));
    }
    public static int nightEndMinute(Context ctx) {
        return FeaturePolicy.clampMinuteOfDay(
                getIntSafe(ctx, "night_end_minute", 7 * 60));
    }
    public static void setNightSchedule(Context ctx, int start, int end) {
        p(ctx).edit()
                .putInt("night_start_minute",
                        FeaturePolicy.clampMinuteOfDay(start))
                .putInt("night_end_minute",
                        FeaturePolicy.clampMinuteOfDay(end))
                .apply();
    }
    public static boolean darkModeEffective(Context ctx) {
        if (addonDarkMode(ctx)) return true;
        java.util.Calendar c = java.util.Calendar.getInstance();
        int now = c.get(java.util.Calendar.HOUR_OF_DAY) * 60
                + c.get(java.util.Calendar.MINUTE);
        return FeaturePolicy.nightScheduleActive(nightScheduleOn(ctx),
                nightStartMinute(ctx), nightEndMinute(ctx), now);
    }

    // ---- Favoritos e historial del navegador ----
    public static String favorites(Context ctx) {
        return getStringSafe(ctx, "favorites", "");
    }

    public static void setFavorites(Context ctx, String stored) {
        p(ctx).edit().putString("favorites", stored).apply();
    }

    public static String history(Context ctx) {
        return getStringSafe(ctx, "history", "");
    }

    public static void setHistory(Context ctx, String stored) {
        p(ctx).edit().putString("history", stored).apply();
    }

    public static void clearHistory(Context ctx) {
        p(ctx).edit().remove("history").apply();
    }

    // ---- Actualización de la app desde GitHub ----
    public static long lastUpdateCheck(Context ctx) {
        return getLongSafe(ctx, "update_checked", 0);
    }

    public static String latestVersion(Context ctx) {
        return getStringSafe(ctx, "latest_version", "");
    }

    public static String latestApkUrl(Context ctx) {
        return getStringSafe(ctx, "latest_apk", "");
    }

    public static void setUpdateInfo(Context ctx, long when, String tag, String apk) {
        p(ctx).edit().putLong("update_checked", when)
                .putString("latest_version", tag == null ? "" : tag)
                .putString("latest_apk", apk == null ? "" : apk).apply();
    }

    // ---- Lista blanca del usuario ----
    public static Set<String> whitelist(Context ctx) {
        return getSetSafe(ctx, "whitelist");
    }

    public static boolean addWhitelist(Context ctx, String domain) {
        String d = normalize(domain);
        if (d == null || NetPolicy.isPublicSuffixOrSharedHosting(d)) {
            return false;
        }
        Set<String> s = whitelist(ctx);
        if (!NetPolicy.canAddUserDomain(s.size(), s.contains(d), 1000)) {
            return false;
        }
        s.add(d);
        boolean saved = p(ctx).edit().putStringSet("whitelist", s).commit();
        BlockList.reloadWhitelist(ctx);
        // No dar éxito falso con disco lleno: la UI avisa.
        return saved;
    }

    public static void removeWhitelist(Context ctx, String domain) {
        String d = normalize(domain);
        Set<String> s = whitelist(ctx);
        if (d != null) s.remove(d); s.remove(domain);
        p(ctx).edit().putStringSet("whitelist", s).commit();
        BlockList.reloadWhitelist(ctx);
    }

    // ---- Dominios bloqueados por el usuario desde el Registro (v4.0) ----
    public static Set<String> userBlocked(Context ctx) {
        return getSetSafe(ctx, "user_blocked");
    }

    public static boolean addUserBlocked(Context ctx, String domain) {
        String d = normalize(domain);
        if (d == null || NetPolicy.isPublicSuffixOrSharedHosting(d)) {
            return false;
        }
        Set<String> s = userBlocked(ctx);
        if (!NetPolicy.canAddUserDomain(s.size(), s.contains(d), 1000)) {
            return false;
        }
        s.add(d);
        boolean saved = p(ctx).edit().putStringSet("user_blocked", s).commit();
        BlockList.reloadWhitelist(ctx);
        return saved;
    }

    public static void removeUserBlocked(Context ctx, String domain) {
        String d = normalize(domain);
        Set<String> s = userBlocked(ctx);
        if (d != null) s.remove(d); s.remove(domain);
        p(ctx).edit().putStringSet("user_blocked", s).commit();
        BlockList.reloadWhitelist(ctx);
    }

    /** Normaliza un dominio escrito por el usuario; null si no parece dominio. */
    public static String normalize(String raw) {
        if (raw == null) return null;
        String d = raw.trim().toLowerCase(Locale.ROOT);
        if (d.startsWith("http://")) d = d.substring(7);
        if (d.startsWith("https://")) d = d.substring(8);
        int slash = d.indexOf('/');
        if (slash >= 0) d = d.substring(0, slash);
        if (d.startsWith("*.")) d = d.substring(2);
        if (d.endsWith(".")) d = d.substring(0, d.length() - 1);
        // Puerto pegado (ejemplo.com:8080) no es parte del dominio.
        int colon = d.indexOf(':');
        if (colon >= 0) d = d.substring(0, colon);
        if (!d.contains(".") || d.contains(" ") || d.length() < 4
                || d.length() > 253) return null;
        // Etiquetas válidas: 1-63, sin empezar/terminar en guion,
        // sin puntos dobles. Unicode se pasa a punycode, que es lo
        // que viaja en DNS (si no, la lista blanca nunca coincidía).
        String[] labels = d.split("\\.", -1);
        if (labels.length < 2) return null;
        StringBuilder out = new StringBuilder();
        for (String label : labels) {
            if (label.isEmpty() || label.length() > 63
                    || label.startsWith("-") || label.endsWith("-")) {
                return null;
            }
            String ascii;
            // Camino rápido: etiqueta ASCII válida no necesita IDN.
            // Llamar IDN.toASCII por cada etiqueta de cientos de
            // miles de dominios al abrir trababa el arranque (ANR/
            // cierre en splash). IDN solo para etiquetas no-ASCII.
            boolean plainAscii = true;
            for (char c : label.toCharArray()) {
                if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                        || c == '-' || c == '_')) { plainAscii = false; break; }
            }
            if (plainAscii) {
                ascii = label;
            } else {
                try {
                    ascii = java.net.IDN.toASCII(label,
                            java.net.IDN.ALLOW_UNASSIGNED);
                } catch (Exception e) {
                    return null;
                }
            }
            if (ascii.isEmpty() || ascii.length() > 63) return null;
            for (char c : ascii.toCharArray()) {
                if (!((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                        || c == '-' || c == '_')) return null;
            }
            if (out.length() > 0) out.append('.');
            out.append(ascii);
        }
        String result = out.toString();
        return result.length() <= 253 ? result : null;
    }

    // ---- Apps excluidas del filtro ----
    public static Set<String> excludedApps(Context ctx) {
        return getSetSafe(ctx, "excluded");
    }

    public static void setExcluded(Context ctx, String pkg, boolean excluded) {
        Set<String> s = excludedApps(ctx);
        if (excluded) s.add(pkg); else s.remove(pkg);
        p(ctx).edit().putStringSet("excluded", s).apply();
    }

    // ---- Estado deseado del bloqueador (sobrevive a que maten el proceso) ----
    public static int desiredState(Context ctx) {
        return getIntSafe(ctx, "desired_state", NetPolicy.DESIRED_OFF);
    }

    public static long pauseUntil(Context ctx) {
        return getLongSafe(ctx, "pause_until", 0);
    }

    public static void setDesiredState(Context ctx, int state, long pauseUntilMs) {
        p(ctx).edit()
                .putInt("desired_state", state)
                .putLong("pause_until", pauseUntilMs)
                .commit();
    }

    // ---- Arranque automático ----
    public static boolean autoStart(Context ctx) {
        return getBool(ctx, "autostart", false);
    }

    public static void setAutoStart(Context ctx, boolean on) {
        p(ctx).edit().putBoolean("autostart", on).apply();
    }

    // ---- Primera vez (guía corta para usuario nuevo) ----
    public static boolean welcomed(Context ctx) {
        return getBool(ctx, "welcomed", false);
    }

    public static void setWelcomed(Context ctx) {
        p(ctx).edit().putBoolean("welcomed", true).apply();
    }

    public static boolean vpnExplained(Context ctx) {
        return getBool(ctx, "vpn_explained", false);
    }

    public static void setVpnExplained(Context ctx) {
        p(ctx).edit().putBoolean("vpn_explained", true).apply();
    }

    // ---- Actualización de listas ----
    // v4.1: cada modo (completo/ligero) guarda su fecha, su tamaño y
    // su máximo histórico por separado. Antes la semanal en modo
    // ligero pisaba el registro (y el archivo) de la lista grande, y
    // el anti-encogimiento comparaba solo contra la última, así que
    // la lista podía encoger 10% cada semana sin que saltara nada.
    // Las claves viejas (list_updated/list_count/list_full) se siguen
    // escribiendo como "última de cualquier modo" y se leen como
    // respaldo para datos guardados por versiones anteriores.
    private static String modeSuffix(boolean full) {
        return full ? "_full" : "_light";
    }

    /** Fecha de la última actualización del modo actual. */
    public static long lastListUpdate(Context ctx) {
        return lastListUpdate(ctx, fullBlockOn(ctx));
    }

    public static long lastListUpdate(Context ctx, boolean full) {
        long v = getLongSafe(ctx, "list_updated" + modeSuffix(full), 0);
        if (v == 0 && listWasFull(ctx) == full) {
            v = getLongSafe(ctx, "list_updated", 0);
        }
        return v;
    }

    /** Tamaño (sin casino) de la última lista buena del modo actual. */
    public static int listDomainCount(Context ctx) {
        return listDomainCount(ctx, fullBlockOn(ctx));
    }

    public static int listDomainCount(Context ctx, boolean full) {
        int v = getIntSafe(ctx, "list_count" + modeSuffix(full), 0);
        if (v == 0 && listWasFull(ctx) == full) {
            v = getIntSafe(ctx, "list_count", 0);
        }
        return v;
    }

    /** Mayor tamaño bueno visto en ese modo: piso anti-encogimiento
     *  acumulativo (una descarga parcial repetida no va bajando el
     *  listón semana a semana). */
    public static int listMaxDomainCount(Context ctx, boolean full) {
        int v = getIntSafe(ctx, "list_max" + modeSuffix(full), 0);
        return Math.max(v, listDomainCount(ctx, full));
    }

    public static long lastListAttempt(Context ctx) {
        return getLongSafe(ctx, "list_attempt", 0);
    }

    public static void setListAttempt(Context ctx, long when) {
        p(ctx).edit().putLong("list_attempt", when).apply();
    }

    /** Último fallo de listas, solo para diagnóstico en Ajustes. */
    public static String lastListError(Context ctx) {
        return getStringSafe(ctx, "list_error", "");
    }

    public static void setLastListError(Context ctx, String error) {
        p(ctx).edit().putString("list_error",
                error == null ? "" : error).apply();
    }

    public static void setListInfo(Context ctx, long when, int count) {
        setListInfo(ctx, when, count, fullBlockOn(ctx));
    }

    /** Guarda también el modo: comparar tamaños solo dentro del mismo
     *  modo, para que bajar a lista ligera a propósito no se rechace.
     *  count es el tamaño SIN casino, igual que se mide al aceptar. */
    public static void setListInfo(Context ctx, long when, int count, boolean full) {
        int cap = full ? 1500000 : 450000;
        int safeCount = Math.max(0, Math.min(count, cap));
        int oldMax = listMaxDomainCount(ctx, full);
        // Máximo envenenado por una lista inflada vieja: si pasa el
        // tope plausible, se recorta para no rechazar todo futuro.
        if (oldMax > cap) oldMax = cap;
        int max = Math.max(oldMax, safeCount);
        count = safeCount;
        p(ctx).edit().putLong("list_updated", when).putInt("list_count", count)
                .putBoolean("list_full", full)
                .putLong("list_updated" + modeSuffix(full), when)
                .putInt("list_count" + modeSuffix(full), count)
                .putInt("list_max" + modeSuffix(full), max).apply();
    }

    /** Lista en disco sospechosa (truncada): que la actualización
     *  automática toque ya (el intento sigue frenado 6 h), en vez
     *  de esperar la semana con protección recortada en silencio. */
    public static void markListUpdateDue(Context ctx, boolean full) {
        p(ctx).edit().putLong("list_updated" + modeSuffix(full), 0)
                .apply();
    }

    public static boolean listWasFull(Context ctx) {
        return getBool(ctx, "list_full", true);
    }

    // Máximos históricos de las listas auxiliares (casino/seguridad):
    // tampoco se reemplazan por versiones mucho menores que la buena.
    public static int casinoListMax(Context ctx) {
        return getIntSafe(ctx, "casino_list_max", 0);
    }

    public static void recordCasinoListSize(Context ctx, int count) {
        int safe = Math.max(0, Math.min(count, 300000));
        if (safe > casinoListMax(ctx)) {
            p(ctx).edit().putInt("casino_list_max", safe).apply();
        }
    }

    public static int securityListMax(Context ctx) {
        return getIntSafe(ctx, "security_list_max", 0);
    }

    public static void recordSecurityListSize(Context ctx, int count) {
        int safe = Math.max(0, Math.min(count, 300000));
        if (safe > securityListMax(ctx)) {
            p(ctx).edit().putInt("security_list_max", safe).apply();
        }
    }
}
