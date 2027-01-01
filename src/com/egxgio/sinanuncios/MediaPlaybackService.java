package com.egxgio.sinanuncios;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.media.session.MediaSession;
import android.os.PowerManager;

/**
 * v4.3: mantiene vivo el proceso mientras un video del navegador
 * sigue sonando en segundo plano o con la pantalla apagada.
 * Servicio en primer plano tipo mediaPlayback con notificación
 * visible (título genérico en modo privado) y botón Detener.
 * No reproduce nada por sí mismo: el video sigue en el WebView;
 * este servicio solo evita que Android mate la app y sostiene un
 * WakeLock parcial mientras suena. Al pausar/terminar el video o
 * volver a la app, MainActivity lo detiene y todo se libera.
 */
public class MediaPlaybackService extends Service {
    static final String ACTION_START =
            "com.egxgio.sinanuncios.MEDIA_START";
    static final String ACTION_STOP =
            "com.egxgio.sinanuncios.MEDIA_STOP";
    static final String ACTION_BACKGROUND =
            "com.egxgio.sinanuncios.MEDIA_BACKGROUND";
    static final String ACTION_FOREGROUND =
            "com.egxgio.sinanuncios.MEDIA_FOREGROUND";
    private static final String CHANNEL_ID = "navshield-video";
    private static final int NOTIF_ID = 4301;

    /** Lo pone MainActivity: pausa el video y apaga el segundo plano. */
    static volatile Runnable onStopRequested;

    /** Sesión de medios de MainActivity: el aviso se comporta como
     *  el de un reproductor (MagicOS lo respeta y no mata la app). */
    static volatile MediaSession.Token sessionToken;

    private static volatile boolean running = false;
    private PowerManager.WakeLock wakeLock;
    private String lastTitle = "Video en segundo plano";

    static boolean isRunning() { return running; }

    static boolean start(Context ctx, String title) {
        Intent intent = new Intent(ctx, MediaPlaybackService.class);
        intent.setAction(ACTION_START);
        intent.putExtra("title", title == null ? "" : title);
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                ctx.startForegroundService(intent);
            } else {
                ctx.startService(intent);
            }
            return true;
        } catch (Exception ignored) {
            // Si Android no deja arrancar el servicio, el video puede
            // pausarse al salir: nunca se tumba la app por esto.
            return false;
        }
    }

    /** WakeLock solo en segundo plano/pantalla apagada, no en la app. */
    static void setBackground(Context ctx, boolean background) {
        // No crear el servicio solo para decirle "primer plano":
        // quedaba un servicio fantasma en cada apertura.
        if (!background && !running) return;
        Intent intent = new Intent(ctx, MediaPlaybackService.class);
        intent.setAction(background ? ACTION_BACKGROUND : ACTION_FOREGROUND);
        try {
            if (background && Build.VERSION.SDK_INT >= 26) {
                ctx.startForegroundService(intent);
            } else {
                ctx.startService(intent);
            }
        } catch (Exception ignored) {}
    }

    static void stop(Context ctx) {
        running = false;
        try {
            ctx.stopService(new Intent(ctx, MediaPlaybackService.class));
        } catch (Exception ignored) {}
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_STOP.equals(action)) {
            Runnable stop = onStopRequested;
            if (stop != null) {
                try { stop.run(); } catch (Exception ignored) {}
            }
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_FOREGROUND.equals(action)) {
            releaseWakeLock();
            return START_NOT_STICKY;
        }
        running = true;
        String title = intent == null ? "" : intent.getStringExtra("title");
        if (title == null || title.trim().isEmpty()) {
            title = lastTitle;
        }
        title = title.trim();
        if (title.length() > 80) title = title.substring(0, 80);
        lastTitle = title;
        Notification notification = buildNotification(title.trim());
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NOTIF_ID, notification);
            }
        } catch (Exception e) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_BACKGROUND.equals(action)) acquireWakeLock();
        return START_NOT_STICKY;
    }

    private Notification buildNotification(String title) {
        NotificationManager nm =
                (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Video en segundo plano",
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription(
                    "Aviso mientras un video del navegador sigue sonando");
            nm.createNotificationChannel(channel);
        }
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
        Intent stop = new Intent(this, MediaPlaybackService.class);
        stop.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(this, 1, stop,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        builder.setSmallIcon(R.drawable.ic_stat_blok)
                .setContentTitle(title)
                .setContentText("NavShield Pro · sigue sonando sin anuncios")
                .setContentIntent(openPi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .addAction(android.R.drawable.ic_media_pause,
                        "Detener", stopPi);
        MediaSession.Token token = sessionToken;
        if (token != null && Build.VERSION.SDK_INT >= 21) {
            try {
                builder.setStyle(new Notification.MediaStyle()
                        .setMediaSession(token)
                        .setShowActionsInCompactView(0));
            } catch (Exception ignored) {}
        }
        return builder.build();
    }

    private void acquireWakeLock() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) return;
            PowerManager pm =
                    (PowerManager) getSystemService(POWER_SERVICE);
            if (pm == null) return;
            wakeLock = pm.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "NavShieldPro:video-segundo-plano");
            wakeLock.setReferenceCounted(false);
            // Tope de seguridad: nunca despierto para siempre aunque
            // algo falle; un video largo cabe de sobra.
            wakeLock.acquire(4L * 60 * 60 * 1000);
        } catch (Exception ignored) {}
    }

    private void releaseWakeLock() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        } catch (Exception ignored) {}
        wakeLock = null;
    }

    @Override
    public void onDestroy() {
        running = false;
        releaseWakeLock();
        super.onDestroy();
    }
}
