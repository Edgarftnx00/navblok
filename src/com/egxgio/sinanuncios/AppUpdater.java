package com.egxgio.sinanuncios;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Revisa si hay una versión nueva de NavShield Pro en GitHub Releases
 * (Edgarftnx00/navblok, API pública, sin cuenta). Nunca instala solo:
 * avisa y el usuario decide descargar e instalar.
 *
 * v4.1: la descarga se verifica antes de llegar al instalador
 * (tamaño esperado de Content-Length, que el APK parsea con
 * PackageManager, mismo paquete y versión mayor). Si algo falla,
 * el parcial se borra y se pide reintentar: una descarga truncada
 * o corrupta jamás se abre en el instalador.
 */
public final class AppUpdater {
    static final String CURRENT_VERSION = "4.3";
    private static final String API_URL =
            "https://api.github.com/repos/Edgarftnx00/navblok/releases/latest";
    private static final AtomicBoolean BUSY = new AtomicBoolean(false);
    private static final AtomicBoolean DOWNLOADING =
            new AtomicBoolean(false);

    /** Mensaje único cuando la descarga no pasa la verificación. */
    public static final String RETRY_MESSAGE =
            "La descarga quedó incompleta o dañada y no se instaló. "
                    + "Revisa tu internet y toca Reintentar.";

    public interface Callback {
        /** latestTag/apkUrl nulos si no hay novedad o falló la revisión. */
        void done(boolean checked, String latestTag, String apkUrl);
    }

    public interface Progress {
        /** 0-100, o -1 si el servidor no dijo el tamaño. */
        void percent(int percent);
    }

    private AppUpdater() {}

    /** Versión real instalada (versionName), nunca una constante vieja. */
    public static String currentVersion(Context ctx) {
        try {
            String v = ctx.getPackageManager()
                    .getPackageInfo(ctx.getPackageName(), 0).versionName;
            if (v != null && !v.trim().isEmpty()) return v.trim();
        } catch (Exception ignored) {}
        return CURRENT_VERSION;
    }

    /** Revisión en segundo plano; callback en hilo de trabajo. */
    public static void checkAsync(final Context ctx, final Callback cb) {
        if (!BUSY.compareAndSet(false, true)) {
            if (cb != null) cb.done(false, null, null);
            return;
        }
        final Context app = ctx.getApplicationContext();
        Thread t = new Thread(() -> {
            String tag = null, apk = null;
            boolean checked = false;
            try {
                String json = fetch(API_URL);
                tag = V3Policy.releaseTag(json);
                apk = V3Policy.releaseApkUrl(json, tag);
                checked = tag != null;
                if (checked) {
                    Prefs.setUpdateInfo(app, System.currentTimeMillis(),
                            tag, apk == null ? "" : apk);
                }
            } catch (Exception ignored) {
                // Sin red o GitHub caído: se avisa simple, nada se rompe.
            } finally {
                BUSY.set(false);
            }
            if (cb != null) cb.done(checked, tag, apk);
        }, "navblok-update-check");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Verifica un APK ya descargado antes de abrir el instalador.
     * Devuelve null si está completo y es una versión mayor de
     * NavShield Pro; si no, borra el archivo parcial y devuelve el mensaje
     * de reintentar. expectedBytes = Content-Length (<=0 si no se sabe).
     */
    public static String verifyDownloadedApk(Context ctx, File apk,
                                             long expectedBytes) {
        String archiveVersion = null;
        int archiveCode = 0;
        int installedCode = 0;
        boolean parsed = false;
        boolean samePackage = false;
        boolean sameSigner = false;
        try {
            if (apk != null && apk.isFile()) {
                int flags = Build.VERSION.SDK_INT >= 28
                        ? PackageManager.GET_SIGNING_CERTIFICATES
                        : PackageManager.GET_SIGNATURES;
                PackageInfo info = ctx.getPackageManager()
                        .getPackageArchiveInfo(apk.getAbsolutePath(), flags);
                if (info != null) {
                    parsed = true;
                    archiveVersion = info.versionName;
                    archiveCode = info.versionCode;
                    samePackage = ctx.getPackageName()
                            .equals(info.packageName);
                    // Tampoco una versión igual/menor por versionCode,
                    // aunque el versionName dijera otra cosa.
                    if (samePackage) {
                        PackageInfo installed = ctx.getPackageManager()
                                .getPackageInfo(ctx.getPackageName(), flags);
                        sameSigner = sameSigner(installed, info);
                        installedCode = installed.versionCode;
                    }
                }
            }
        } catch (Exception ignored) {
            parsed = false;
        }
        long actual = apk == null ? 0 : apk.length();
        int verdict = V3Policy.apkDownloadVerdict(expectedBytes, actual,
                archiveVersion, currentVersion(ctx), samePackage, parsed,
                sameSigner, archiveCode, installedCode);
        if (verdict == V3Policy.APK_OK) return null;
        if (apk != null) {
            //noinspection ResultOfMethodCallIgnored
            apk.delete();
        }
        return RETRY_MESSAGE;
    }

    /**
     * Descarga el APK de actualización a caché y lo deja listo para
     * el instalador solo si pasa verifyDownloadedApk. Descarga a un
     * ".part" para que un parcial nunca se confunda con el APK bueno.
     * Llamar fuera del hilo principal. Lanza IOException con
     * RETRY_MESSAGE si la descarga quedó truncada/corrupta.
     */
    public static File downloadUpdate(Context ctx, String apkUrl,
                                      Progress progress) throws IOException {
        if (!DOWNLOADING.compareAndSet(false, true)) {
            throw new IOException(RETRY_MESSAGE);
        }
        try {
            return downloadUpdateLocked(ctx, apkUrl, progress);
        } finally {
            DOWNLOADING.set(false);
        }
    }

    private static File downloadUpdateLocked(Context ctx, String apkUrl,
                                      Progress progress) throws IOException {
        if (apkUrl == null
                || !apkUrl.startsWith("https://github.com/Edgarftnx00/"
                        + "navblok/releases/download/")
                || !apkUrl.endsWith("/NavShieldPro.apk")) {
            throw new IOException(RETRY_MESSAGE);
        }
        File part = new File(ctx.getCacheDir(), "NavShieldPro.apk.part");
        File dest = new File(ctx.getCacheDir(), "NavShieldPro.apk");
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(apkUrl).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(60000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "NavShieldPro/4.3 (Android)");
            if (conn.getResponseCode() != 200) {
                throw new IOException(RETRY_MESSAGE);
            }
            long total = conn.getContentLengthLong();
            // Tope duro: un APK de NavShield Pro pesa ~1 MB; nada de
            // llenar la caché con una descarga gigante o infinita.
            if (total > 32L * 1024 * 1024) {
                throw new IOException(RETRY_MESSAGE);
            }
            long need = total > 0 ? total + 1024 * 1024 : 4L * 1024 * 1024;
            if (ctx.getCacheDir().getUsableSpace() < need) {
                throw new IOException("No hay espacio libre para "
                        + "descargar la actualización. Libera espacio "
                        + "y toca Reintentar.");
            }
            long done = 0;
            int lastPercent = -2;
            try (InputStream in = conn.getInputStream();
                 FileOutputStream out = new FileOutputStream(part)) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    done += n;
                    if (done > 32L * 1024 * 1024) {
                        throw new IOException(RETRY_MESSAGE);
                    }
                    if (total > 0 && done > total) {
                        throw new IOException(RETRY_MESSAGE);
                    }
                    int percent = V3Policy.downloadPercent(done, total);
                    if (progress != null && percent != lastPercent) {
                        lastPercent = percent;
                        progress.percent(percent);
                    }
                }
                out.flush();
            }
            if (!V3Policy.downloadComplete(done, total)) {
                //noinspection ResultOfMethodCallIgnored
                part.delete();
                throw new IOException(RETRY_MESSAGE);
            }
            String error = verifyDownloadedApk(ctx, part, total);
            if (error != null) throw new IOException(error);
            // Verificado: recién ahora toma el nombre del instalador.
            //noinspection ResultOfMethodCallIgnored
            dest.delete();
            if (!part.renameTo(dest)) {
                //noinspection ResultOfMethodCallIgnored
                part.delete();
                throw new IOException(RETRY_MESSAGE);
            }
            return dest;
        } catch (IOException e) {
            //noinspection ResultOfMethodCallIgnored
            part.delete();
            throw e;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static java.util.Set<String> signerDigests(PackageInfo info) {
        java.util.Set<String> out = new java.util.HashSet<>();
        try {
            Signature[] sigs = null;
            if (Build.VERSION.SDK_INT >= 28
                    && info.signingInfo != null) {
                sigs = info.signingInfo.getApkContentsSigners();
            } else {
                sigs = info.signatures;
            }
            if (sigs != null) {
                java.security.MessageDigest md =
                        java.security.MessageDigest.getInstance("SHA-256");
                for (Signature s : sigs) {
                    byte[] digest = md.digest(s.toByteArray());
                    StringBuilder hex = new StringBuilder();
                    for (byte b : digest) {
                        hex.append(String.format(Locale.US, "%02x", b));
                    }
                    out.add(hex.toString());
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    private static boolean sameSigner(PackageInfo installed,
                                      PackageInfo archive) {
        java.util.Set<String> a = signerDigests(installed);
        java.util.Set<String> b = signerDigests(archive);
        return !a.isEmpty() && a.equals(b);
    }

    private static String fetch(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(15000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("User-Agent", "NavShieldPro/4.3 (Android)");
        if (conn.getResponseCode() != 200) {
            throw new Exception("HTTP " + conn.getResponseCode());
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                conn.getInputStream(), StandardCharsets.UTF_8))) {
            char[] buf = new char[8192];
            int n;
            while ((n = br.read(buf)) > 0) {
                sb.append(buf, 0, n);
                if (sb.length() > 512 * 1024) {
                    throw new Exception("respuesta demasiado grande");
                }
            }
        } finally {
            conn.disconnect();
        }
        return sb.toString();
    }
}
