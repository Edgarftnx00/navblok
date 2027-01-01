package com.egxgio.sinanuncios;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Decisiones puras de las novedades v4.3 elegidas por Edgar. */
final class FeaturePolicy {
    private FeaturePolicy() {}

    // ---------- Historial ----------
    static List<String[]> filterEntries(List<String[]> entries, String query) {
        List<String[]> out = new ArrayList<>();
        if (entries == null) return out;
        String q = normalizeSearch(query);
        for (String[] e : entries) {
            if (e == null || e.length < 2) continue;
            if (q.isEmpty() || normalizeSearch(e[0] + " " + e[1]).contains(q)) {
                out.add(e);
            }
        }
        return out;
    }

    private static String normalizeSearch(String s) {
        if (s == null) return "";
        String n = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
        return n.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
    }

    // ---------- Modo noche programado ----------
    static int clampMinuteOfDay(int minute) {
        return Math.max(0, Math.min(1439, minute));
    }

    static boolean nightScheduleActive(boolean enabled, int startMinute,
                                       int endMinute, int nowMinute) {
        if (!enabled) return false;
        int start = clampMinuteOfDay(startMinute);
        int end = clampMinuteOfDay(endMinute);
        int now = clampMinuteOfDay(nowMinute);
        if (start == end) return false; // horario vacío: no oscurecer todo el día
        if (start < end) return now >= start && now < end;
        return now >= start || now < end; // cruza medianoche
    }

    static String minuteLabel(int minute) {
        int m = clampMinuteOfDay(minute);
        return String.format(Locale.US, "%02d:%02d", m / 60, m % 60);
    }

    // ---------- Captura de página completa ----------
    static final int MAX_CAPTURE_WIDTH = 1600;
    static final int MAX_CAPTURE_HEIGHT = 14000;
    // 10 MP (~40 MB ARGB): 18 MP congelaba/agotaba gama baja.
    static final long MAX_CAPTURE_PIXELS = 10000000L;

    /** [ancho, alto] seguros para bitmap, con la proporción real
     *  de la página (antes se estiraba al recortar por separado). */
    static int[] captureSize(int contentWidth, int contentHeight) {
        int cw = Math.max(1, contentWidth);
        int ch = Math.max(1, contentHeight);
        double scale = Math.min(1.0, Math.min(
                (double) MAX_CAPTURE_WIDTH / cw,
                (double) MAX_CAPTURE_HEIGHT / ch));
        if ((double) cw * ch * scale * scale > MAX_CAPTURE_PIXELS) {
            scale = Math.sqrt((double) MAX_CAPTURE_PIXELS / ((double) cw * ch));
        }
        int w = Math.max(1, (int) Math.round(cw * scale));
        int h = Math.max(1, (int) Math.round(ch * scale));
        return new int[]{w, h};
    }

    static String captureFileName(long nowMs) {
        return "NavShieldPro-pagina-" + Math.max(0, nowMs) + ".png";
    }

    // ---------- Aviso de página falsa antes de contraseña ----------
    static final class Risk {
        final int score;
        final List<String> reasons;
        Risk(int score, List<String> reasons) {
            this.score = score;
            this.reasons = reasons;
        }
        boolean warn() { return score >= 40; }
    }

    private static final String[] BRANDS = {
            "google", "youtube", "facebook", "instagram", "whatsapp",
            "bbva", "banamex", "banorte", "santander", "hsbc",
            "scotiabank", "mercadolibre", "mercadopago", "paypal",
            "netflix", "spotify", "amazon", "apple", "microsoft",
            "tiktok", "draftea", "coppel", "liverpool", "telcel",
            "cetesdirecto", "nu", "klar", "hey", "sat", "imss", "gob"};
    private static final String[] OFFICIAL_ROOTS = {
            "google.com", "youtube.com", "facebook.com", "instagram.com",
            "whatsapp.com", "whatsapp.net", "bbva.mx", "bbva.com", "bbva.com.mx",
            "google.com.mx", "google.com", "youtube.com.mx",
            "banamex.com", "citibanamex.com", "banorte.com",
            "santander.com.mx", "santander.com", "hsbc.com.mx", "hsbc.com",
            "scotiabank.com.mx", "scotiabank.com", "mercadolibre.com.mx",
            "mercadopago.com.mx", "mercadolibre.com", "mercadopago.com",
            "paypal.com", "paypal.com.mx", "netflix.com",
            "spotify.com", "amazon.com", "amazon.com.mx", "amazon.co.uk",
            "amazon.es", "apple.com", "apple.com.mx",
            "microsoft.com", "live.com", "outlook.com", "tiktok.com",
            "draftea.mx", "draftea.com", "coppel.com", "liverpool.com.mx",
            "telcel.com", "cetesdirecto.com", "nu.com.mx", "klar.mx",
            "heybanco.com", "sat.gob.mx", "imss.gob.mx", "gob.mx"};

    static Risk passwordRisk(String url) {
        List<String> reasons = new ArrayList<>();
        int score = 0;
        if (url == null) return new Risk(0, reasons);
        String lower = url.trim().toLowerCase(Locale.ROOT);
        String host = NetPolicy.browserHost(url);
        if (host == null) return new Risk(0, reasons);
        host = host.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://")) {
            score += 45;
            reasons.add("No tiene candado seguro (http)");
        }
        if (host.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
            score += 45;
            reasons.add("Usa una dirección IP en vez de nombre de sitio");
        }
        if (host.contains("xn--")) {
            score += 45;
            reasons.add("El nombre usa caracteres especiales disfrazados");
        }
        try {
            java.net.URI uri = new java.net.URI(url.trim());
            if (uri.getUserInfo() != null) {
                score += 50;
                reasons.add("La dirección esconde el sitio real antes de @");
            }
        } catch (Exception ignored) {}
        if (!isOfficialRoot(host)) {
            String compact = host.replace("-", "").replace(".", "");
            for (String brand : BRANDS) {
                if (brand.length() >= 4 && compact.contains(brand)) {
                    score += 55;
                    reasons.add("Se parece a " + brand
                            + ", pero no es su dominio oficial");
                    break;
                }
            }
            if (score < 55) {
                String main = mainLabel(host);
                for (String brand : BRANDS) {
                    if (brand.length() >= 5
                            && editDistance(main, brand) == 1) {
                        score += 55;
                        reasons.add("El nombre se parece mucho a " + brand);
                        break;
                    }
                }
            }
        }
        String[] labels = host.split("\\.");
        if (labels.length >= 5) {
            score += 15;
            reasons.add("El dominio es muy largo y confuso");
        }
        if (host.matches(".*\\.(zip|mov|top|xyz|click|loan|work|support)$")) {
            score += 20;
            reasons.add("Termina en un dominio poco común para bancos o cuentas");
        }
        if ((host.contains("seguro") || host.contains("verifica")
                || host.contains("actualiza") || host.contains("soporte")
                || host.contains("login") || host.contains("acceso"))
                && !isOfficialRoot(host)) {
            score += 15;
            reasons.add("Usa palabras de urgencia o acceso en el dominio");
        }
        return new Risk(Math.min(100, score), reasons);
    }

    private static boolean isOfficialRoot(String host) {
        for (String root : OFFICIAL_ROOTS) {
            if (host.equals(root) || host.endsWith("." + root)) return true;
        }
        return false;
    }

    private static String mainLabel(String host) {
        String[] labels = host.split("\\.");
        if (labels.length >= 3 && labels[labels.length - 2].length() <= 3
                && labels[labels.length - 1].length() == 2) {
            return labels[labels.length - 3].replace("-", "");
        }
        return labels.length >= 2
                ? labels[labels.length - 2].replace("-", "") : host;
    }

    private static int editDistance(String a, String b) {
        int[] prev = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int[] cur = new int[b.length() + 1];
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1),
                        prev[j - 1] + cost);
            }
            prev = cur;
        }
        return prev[b.length()];
    }
}
