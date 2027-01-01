package com.egxgio.sinanuncios;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;

/**
 * Enciende el bloqueador al reiniciar, solo si Edgar activó el
 * arranque automático, el permiso VPN ya existe y el estado deseado
 * lo pide. v4.1: antes arrancaba aunque el usuario lo hubiera
 * apagado antes de reiniciar o estuviera en pausa vigente.
 * - Deseado APAGADO: no arrancar.
 * - Pausa vigente: no arrancar (la pausa se respeta tras reinicio).
 * - Pausa vencida o deseado ENCENDIDO: arrancar.
 * Nota: si la pausa sigue vigente al reiniciar, nadie reanuda solo
 * al vencer (no hay servicio vivo ni alarma); se reanuda al abrir
 * la app o tocar ENCENDER. Arrancar el servicio "en pausa" solo
 * para eso contradiría respetar la pausa sin tocar el túnel.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        boolean replaced = Intent.ACTION_MY_PACKAGE_REPLACED
                .equals(intent.getAction());
        if (!replaced && !Intent.ACTION_BOOT_COMPLETED
                .equals(intent.getAction())) return;
        // Tras instalar encima el proceso/túnel mueren: revivir si
        // estaba bloqueando (sin exigir arranque automático, que es
        // para reinicio) y refrescar el widget para que no mienta.
        if (replaced) EgxWidget.refresh(context);
        if (!replaced && !Prefs.autoStart(context)) return;
        int restore = NetPolicy.restoreAction(
                Prefs.desiredState(context), Prefs.pauseUntil(context),
                System.currentTimeMillis());
        if (restore != NetPolicy.DESIRED_ON) {
            // Apagado o pausa vigente: no arrancar y no dejar un
            // "esperando red" viejo publicado de antes del reinicio.
            Prefs.setWaitingForNetwork(context, false);
            if (restore == NetPolicy.DESIRED_PAUSED
                    && VpnService.prepare(context) == null) {
                // Pausa vigente tras reinicio/actualización: agendar
                // la reanudación para que no quede apagado al vencer.
                try {
                    long at = Math.min(
                            System.currentTimeMillis() + 15L * 60 * 1000,
                            Math.max(System.currentTimeMillis() + 1000,
                                    Prefs.pauseUntil(context)));
                    Intent resume = new Intent(context,
                            AdBlockVpnService.class)
                            .setAction(AdBlockVpnService.ACTION_RESUME);
                    android.app.PendingIntent pi = Build.VERSION.SDK_INT
                            >= Build.VERSION_CODES.O
                            ? android.app.PendingIntent.getForegroundService(
                                    context, 4102, resume,
                                    android.app.PendingIntent.FLAG_UPDATE_CURRENT
                                            | android.app.PendingIntent
                                                    .FLAG_IMMUTABLE)
                            : android.app.PendingIntent.getService(
                                    context, 4102, resume,
                                    android.app.PendingIntent.FLAG_UPDATE_CURRENT
                                            | android.app.PendingIntent
                                                    .FLAG_IMMUTABLE);
                    android.app.AlarmManager alarms =
                            (android.app.AlarmManager) context
                                    .getSystemService(Context.ALARM_SERVICE);
                    if (alarms != null) {
                        alarms.setAndAllowWhileIdle(
                                android.app.AlarmManager.RTC_WAKEUP, at, pi);
                    }
                } catch (Exception ignored) {}
            }
            return;
        }
        // Sin permiso VPN concedido no se puede arrancar en silencio.
        if (VpnService.prepare(context) != null) return;
        Intent start = new Intent(context, AdBlockVpnService.class)
                .setAction(AdBlockVpnService.ACTION_START);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(start);
            } else {
                context.startService(start);
            }
        } catch (Exception ignored) {
            // Algunos fabricantes restringen el arranque; la app sigue usable a mano.
        }
    }
}
