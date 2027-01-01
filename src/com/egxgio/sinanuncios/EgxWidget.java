package com.egxgio.sinanuncios;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.util.TypedValue;
import android.widget.RemoteViews;

import java.util.Calendar;

/**
 * Widget simple: estado del bloqueador y bloqueados de hoy. Tocar
 * abre la app.
 *
 * v4.1: la cifra se calcula por fecha en cada render (Stats ya
 * devuelve 0 si el día guardado no es hoy, así tras medianoche no
 * se muestra la cifra de ayer), el número va completo con
 * NumberFit, y el widget se refresca al recibir el broadcast de
 * actualización (APPWIDGET_UPDATE, el que ya existía), cambios de
 * fecha/hora/zona y una alarma propia justo después de medianoche.
 * El núcleo sigue pudiendo forzarlo con refresh().
 */
public class EgxWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager manager,
                         int[] appWidgetIds) {
        for (int id : appWidgetIds) {
            manager.updateAppWidget(id, buildViews(context));
        }
        scheduleMidnightRefresh(context);
    }

    @Override
    public void onEnabled(Context context) {
        scheduleMidnightRefresh(context);
    }

    @Override
    public void onDisabled(Context context) {
        try {
            AlarmManager alarms = (AlarmManager) context
                    .getSystemService(Context.ALARM_SERVICE);
            if (alarms != null) alarms.cancel(midnightIntent(context));
        } catch (Exception ignored) {}
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (Intent.ACTION_DATE_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            // Cambió el día (o la hora/zona): re-render por fecha y
            // reprograma la alarma de medianoche.
            refresh(context);
            scheduleMidnightRefresh(context);
            return;
        }
        // APPWIDGET_UPDATE y demás: comportamiento normal, que ya
        // re-renderiza con la fecha de hoy.
        super.onReceive(context, intent);
    }

    private static RemoteViews buildViews(Context ctx) {
        RemoteViews views = new RemoteViews(ctx.getPackageName(),
                R.layout.widget_egx);
        boolean on = AdBlockVpnService.running && !AdBlockVpnService.paused;
        // Estado honesto tras muerte del proceso: deseado guardado,
        // no solo estáticos (antes decía Apagado estando encendido,
        // o quedaba el último "Bloqueando" tras actualizar).
        int restore = NetPolicy.restoreAction(Prefs.desiredState(ctx),
                Prefs.pauseUntil(ctx), System.currentTimeMillis());
        views.setTextViewText(R.id.widget_estado,
                AdBlockVpnService.paused
                        || restore == NetPolicy.DESIRED_PAUSED ? "En pausa"
                        : (on ? "Bloqueando"
                        : (Prefs.isWaitingForNetwork(ctx)
                                ? "Esperando red"
                                : (restore == NetPolicy.DESIRED_ON
                                        && Prefs.autoStart(ctx)
                                        && android.net.VpnService
                                                .prepare(ctx) == null
                                        ? "Encendiendo…"
                                        : "Apagado · toca para encender"))));
        // Fecha al renderizar: si ya pasó medianoche, hoy es 0 y no
        // se arrastra la cifra de ayer. Número completo (NumberFit),
        // sin elipsis, también con 1,000,000+.
        String counter = NumberFit.format(Stats.todayCount(ctx));
        views.setTextViewText(R.id.widget_contador, counter);
        views.setTextViewTextSize(R.id.widget_contador,
                TypedValue.COMPLEX_UNIT_SP,
                NumberFit.scaledForFontScale(
                        NumberFit.widgetTextSizeSp(counter.length()),
                        ctx.getResources().getConfiguration().fontScale));
        Intent open = new Intent(ctx, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(ctx, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, pi);
        return views;
    }

    public static void refresh(Context ctx) {
        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(ctx);
            int[] ids = manager.getAppWidgetIds(
                    new ComponentName(ctx, EgxWidget.class));
            for (int id : ids) manager.updateAppWidget(id, buildViews(ctx));
        } catch (Exception ignored) {}
    }

    private static PendingIntent midnightIntent(Context ctx) {
        Intent update = new Intent(ctx, EgxWidget.class)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
        try {
            AppWidgetManager manager = AppWidgetManager.getInstance(ctx);
            update.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS,
                    manager.getAppWidgetIds(
                            new ComponentName(ctx, EgxWidget.class)));
        } catch (Exception ignored) {}
        return PendingIntent.getBroadcast(ctx, 4101, update,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Alarma inexacta justo después de medianoche para que la cifra
     *  pase a 0 sola, sin esperar el refresco periódico del sistema. */
    private static void scheduleMidnightRefresh(Context ctx) {
        try {
            AlarmManager alarms = (AlarmManager) ctx
                    .getSystemService(Context.ALARM_SERVICE);
            if (alarms == null) return;
            // Próxima medianoche con Calendar: días de 23/25 h
            // (cambio de horario) no se calculan como 24 h fijas.
            Calendar next = Calendar.getInstance();
            next.add(Calendar.DAY_OF_YEAR, 1);
            next.set(Calendar.HOUR_OF_DAY, 0);
            next.set(Calendar.MINUTE, 1);
            next.set(Calendar.SECOND, 0);
            next.set(Calendar.MILLISECOND, 0);
            long at = next.getTimeInMillis();
            try {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC, at,
                        midnightIntent(ctx));
            } catch (Exception e) {
                alarms.set(AlarmManager.RTC, at, midnightIntent(ctx));
            }
        } catch (Exception ignored) {}
    }
}
