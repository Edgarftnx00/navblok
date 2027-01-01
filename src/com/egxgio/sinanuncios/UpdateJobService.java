package com.egxgio.sinanuncios;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;

/** Actualización automática semanal de listas, solo con red disponible. */
public class UpdateJobService extends JobService {
    private static final int JOB_ID = 2001;
    private static final int RETRY_JOB_ID = 2002;

    public static void schedule(Context ctx) {
        try {
            JobScheduler js = ctx.getSystemService(JobScheduler.class);
            if (js == null) return;
            // Reprogramar reinicia el temporizador semanal: solo si
            // no existe o si la definición guardada es vieja (sin
            // solo-WiFi); si no, el cambio nunca llega a quien ya
            // tenía el job persistido.
            JobInfo pending = js.getPendingJob(JOB_ID);
            if (pending != null
                    && pending.getNetworkType()
                            == JobInfo.NETWORK_TYPE_UNMETERED
                    && pending.isPeriodic()) return;
            if (pending != null) js.cancel(JOB_ID);
            JobInfo job = new JobInfo.Builder(JOB_ID,
                    new ComponentName(ctx, UpdateJobService.class))
                    .setPeriodic(ListUpdater.WEEK_MS)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED)
                    .setPersisted(true)
                    .build();
            js.schedule(job);
        } catch (Exception ignored) {}
    }

    /** Reintento silencioso tras un fallo: 15 min, solo con red. */
    public static void scheduleRetry(Context ctx) {
        try {
            int attempts = Prefs.listRetryCount(ctx) + 1;
            if (!NetPolicy.listRetryAllowed(attempts - 1)) return;
            Prefs.setListRetryCount(ctx, attempts);
            JobScheduler js = ctx.getSystemService(JobScheduler.class);
            if (js == null) return;
            android.os.PersistableBundle extras =
                    new android.os.PersistableBundle();
            extras.putBoolean("retry", true);
            JobInfo job = new JobInfo.Builder(RETRY_JOB_ID,
                    new ComponentName(ctx, UpdateJobService.class))
                    .setMinimumLatency(15L * 60 * 1000)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED)
                    .setPersisted(true)
                    .setExtras(extras)
                    .build();
            js.schedule(job);
        } catch (Exception ignored) {}
    }

    @Override
    public boolean onStartJob(JobParameters params) {
        boolean retry = params != null && params.getExtras() != null
                && params.getExtras().getBoolean("retry", false);
        if (!retry && !ListUpdater.dueWeekly(this)) return false;
        ListUpdater.updateAsync(this, (ok, msg) -> {
            // v4.1: el widget se re-renderiza por fecha tras el trabajo.
            EgxWidget.refresh(this);
            // ListUpdater ya agendó su reintento con tope: no pedir
            // además reprogramar este job (duplicaba descargas).
            jobFinished(params, false);
        });
        return true; // trabajo asíncrono en curso
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        // La descarga en curso termina sola y su reintento ya está
        // agendado con tope; no duplicar con reschedule del sistema.
        return false;
    }
}
