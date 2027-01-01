package com.egxgio.sinanuncios;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Formato puro de cuentas; el texto solo existe en memoria tras desbloquear. */
final class PasswordVaultPolicy {
    static final int MAX_ENTRIES = 200;
    static final int MAX_SITE = 120;
    static final int MAX_USER = 160;
    static final int MAX_PASSWORD = 256;

    static final class Entry {
        final String id;
        final String site;
        final String user;
        final String password;
        Entry(String id, String site, String user, String password) {
            this.id = id;
            this.site = site;
            this.user = user;
            this.password = password;
        }
    }

    private PasswordVaultPolicy() {}

    static String clean(String s, int max) {
        if (s == null) return "";
        String out = s.replace('\u0000', ' ').trim();
        return out.length() > max ? out.substring(0, max) : out;
    }

    static boolean valid(String site, String user, String password) {
        return !clean(site, MAX_SITE).isEmpty()
                && !clean(user, MAX_USER).isEmpty()
                && password != null && !password.isEmpty()
                && password.length() <= MAX_PASSWORD;
    }

    static String encode(List<Entry> entries) {
        StringBuilder sb = new StringBuilder("NSPV1\n");
        if (entries != null) {
            int n = Math.min(entries.size(), MAX_ENTRIES);
            for (int i = 0; i < n; i++) {
                Entry e = entries.get(i);
                if (e == null || !valid(e.site, e.user, e.password)) continue;
                sb.append(field(e.id)).append('\t')
                        .append(field(clean(e.site, MAX_SITE))).append('\t')
                        .append(field(clean(e.user, MAX_USER))).append('\t')
                        .append(field(e.password)).append('\n');
            }
        }
        return sb.toString();
    }

    static List<Entry> decode(String plain) {
        List<Entry> out = new ArrayList<>();
        if (plain == null || !plain.startsWith("NSPV1\n")) return out;
        for (String line : plain.substring(6).split("\n")) {
            if (line.isEmpty() || out.size() >= MAX_ENTRIES) continue;
            String[] parts = line.split("\t", -1);
            if (parts.length != 4) continue;
            try {
                Entry e = new Entry(unfield(parts[0]), unfield(parts[1]),
                        unfield(parts[2]), unfield(parts[3]));
                if (valid(e.site, e.user, e.password)) out.add(e);
            } catch (Exception ignored) {
                // Línea dañada: se ignora, no se inventa una cuenta.
            }
        }
        return out;
    }

    private static String field(String s) {
        return Base64.getEncoder().encodeToString(
                (s == null ? "" : s).getBytes(StandardCharsets.UTF_8));
    }

    private static String unfield(String s) {
        return new String(Base64.getDecoder().decode(s),
                StandardCharsets.UTF_8);
    }
}
