package com.egxgio.sinanuncios;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Gestor local opcional de contraseñas.
 * Solo guarda ciphertext AES-GCM en preferencias privadas; la llave
 * vive en Android Keystore y nunca sale del teléfono. La pantalla
 * exige huella/PIN/patrón del teléfono antes de descifrar/mostrar.
 * No hay nube, sincronización ni autocompletado en esta versión.
 */
final class PasswordVault {
    private static final String PREFS = "navshield_vault";
    private static final String KEY_ALIAS = "navshield_password_vault_v1";
    private static final String ENABLED = "enabled";
    private static final String CIPHERTEXT = "ciphertext_v1";

    private PasswordVault() {}

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean enabled(Context ctx) {
        try { return prefs(ctx).getBoolean(ENABLED, false); } catch (Throwable ignored) { return false; }
    }

    static void setEnabled(Context ctx, boolean on) {
        prefs(ctx).edit().putBoolean(ENABLED, on).apply();
    }

    static boolean hasCiphertext(Context ctx) {
        String v; try { v = prefs(ctx).getString(CIPHERTEXT, ""); } catch (Throwable ignored) { v = ""; }
        return v != null && !v.isEmpty();
    }

    static List<PasswordVaultPolicy.Entry> load(Context ctx) throws Exception {
        String stored; try { stored = prefs(ctx).getString(CIPHERTEXT, ""); } catch (Throwable ignored) { stored = ""; }
        if (stored == null || stored.isEmpty()) return new ArrayList<>();
        if (stored.length() > 1000000) {
            throw new IllegalStateException("vault dañado");
        }
        byte[] all = Base64.decode(stored, Base64.NO_WRAP);
        if (all.length <= 12) throw new IllegalStateException("vault dañado");
        byte[] iv = new byte[12];
        System.arraycopy(all, 0, iv, 0, iv.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
        byte[] plain = cipher.doFinal(all, iv.length, all.length - iv.length);
        return PasswordVaultPolicy.decode(
                new String(plain, StandardCharsets.UTF_8));
    }

    static void save(Context ctx, List<PasswordVaultPolicy.Entry> entries)
            throws Exception {
        byte[] plain = PasswordVaultPolicy.encode(entries)
                .getBytes(StandardCharsets.UTF_8);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key());
        byte[] iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(plain);
        byte[] all = new byte[iv.length + encrypted.length];
        System.arraycopy(iv, 0, all, 0, iv.length);
        System.arraycopy(encrypted, 0, all, iv.length, encrypted.length);
        boolean ok = prefs(ctx).edit()
                .putBoolean(ENABLED, true)
                .putString(CIPHERTEXT,
                        Base64.encodeToString(all, Base64.NO_WRAP))
                .commit();
        if (!ok) throw new IllegalStateException("no se pudo guardar");
    }

    static void erase(Context ctx) {
        prefs(ctx).edit().clear().commit();
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            if (ks.containsAlias(KEY_ALIAS)) ks.deleteEntry(KEY_ALIAS);
        } catch (Exception ignored) {}
    }

    private static SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) {
            KeyStore.Entry entry = ks.getEntry(KEY_ALIAS, null);
            if (entry instanceof KeyStore.SecretKeyEntry) {
                return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
            }
        }
        KeyGenerator generator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }
}
