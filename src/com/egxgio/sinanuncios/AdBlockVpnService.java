package com.egxgio.sinanuncios;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.VpnService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * VPN local que solo intercepta consultas DNS (UDP 53).
 * - Dominios de anuncios/rastreadores: respuesta NXDOMAIN inmediata.
 * - El resto: se reenvía a 1.1.1.1 (respaldo 8.8.8.8) por un socket
 *   protegido con protect() para que no entre de nuevo a la VPN.
 * El resto del tráfico del teléfono NO pasa por esta VPN.
 */
public class AdBlockVpnService extends VpnService {
    public static final String ACTION_START = "com.egxgio.sinanuncios.START";
    public static final String ACTION_STOP = "com.egxgio.sinanuncios.STOP";
    public static final String ACTION_PAUSE = "com.egxgio.sinanuncios.PAUSE";
    public static final String ACTION_RESUME = "com.egxgio.sinanuncios.RESUME";
    public static final String ACTION_RESTART = "com.egxgio.sinanuncios.RESTART";
    public static volatile boolean running = false;
    public static volatile boolean paused = false;
    /** true si Android tiene "Bloquear conexiones sin VPN" para NavShield Pro. */
    public static volatile boolean lockdownEnabled = false;
    public static volatile boolean alwaysOnEnabled = false;
    public static final long PAUSE_MS = 5L * 60 * 1000;

    private static final String CHANNEL_ID = "egx_vpn";
    private static final int NOTIF_ID = 1;

    private ParcelFileDescriptor tun;
    private Thread loopThread;
    private ExecutorService workers;
    private BlockList blockList;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable resumeRunnable = this::resumeFromPause;
    private volatile boolean active = false;
    // Modo paso (lockdown): el túnel sigue levantado pero NO filtra.
    // Con "Bloquear conexiones sin VPN" activo, soltar el túnel en
    // pausa/espera deja al teléfono sin internet (Android bloquea
    // todo lo que no pase por la VPN), así que se mantiene el túnel
    // reenviando DNS sin bloquear hasta reanudar o apagar a mano.
    // Límite honesto: nuestro túnel solo rutea DNS, así que con
    // lockdown el resto del tráfico sigue bloqueado por Android
    // hasta que el usuario apague esa opción en Ajustes; el modo
    // paso evita empeorarlo soltando también el DNS.
    private volatile boolean passthrough = false;
    private volatile long currentNetworkHandle = 0;
    private volatile boolean currentNetworkValidated = false;
    private volatile long lastAppliedNetworkHandle = 0;
    private volatile boolean hasUnderlyingNetwork = false;
    private final Object networkLock = new Object();
    private ConnectivityManager.NetworkCallback networkCallback;
    private final Runnable rebuildRunnable = this::rebuildTunnel;
    private final Runnable watchdogRunnable = this::watchdog;
    // Salud DNS por tiempo sostenido sin éxito (v3.7, ver NetPolicy).
    private volatile long dnsFailureSince = 0;
    private volatile boolean healthRebuilt = false;
    // Reconstrucción POR SALUD: no reinicia la cuenta de fallas,
    // si no el fail-open de 60 s era inalcanzable.
    private volatile boolean healthRebuildInProgress = false;
    // Esperando red: túnel suelto (internet normal, fail-open) pero el
    // servicio sigue vivo y el bloqueador vuelve solo al regresar la red.
    private volatile boolean waitingForNetwork = false;
    private volatile boolean networkWasLost = false;
    private volatile boolean loopDead = false;
    private volatile long nextRetryAt = 0;
    private int waitingRetries = 0;
    private final Runnable retryRunnable = this::retryFromWaiting;
    private volatile FileOutputStream tunOut;
    private final Object writeLock = new Object();
    // Generación del túnel: respuestas de un túnel viejo (rebuild,
    // loop atascado) no se escriben en el túnel nuevo.
    private volatile int tunGeneration = 0;
    // Heartbeat del loop lector: cuándo empezó a procesar el paquete
    // actual (0 = libre/esperando en read, que es lo normal en reposo).
    private volatile long processingSince = 0;
    private volatile long lastLoopHeartbeat = 0;
    private final Set<DatagramSocket> openSockets =
            Collections.newSetFromMap(new ConcurrentHashMap<>());
    // Registro/contador fuera del hilo lector: una cola acotada en
    // serie; si se llena, se pierde registro, nunca latencia DNS.
    private final ExecutorService recorder = new ThreadPoolExecutor(
            1, 1, 30, TimeUnit.SECONDS, new ArrayBlockingQueue<>(1024),
            r -> { Thread t = new Thread(r, "egx-recorder"); t.setDaemon(true); return t; },
            new ThreadPoolExecutor.DiscardPolicy());
    // Caché DNS corta en memoria para respuestas buenas: repetir la
    // misma pregunta no vuelve a salir a internet. Nunca en privado.
    private static final long DNS_CACHE_MS = 60000;
    private static final int DNS_CACHE_MAX = 512;
    private static final class CacheEntry {
        final byte[] response;
        final long expiresAt;
        final long storedAt;
        CacheEntry(byte[] response, long expiresAt) {
            this.response = response;
            this.expiresAt = expiresAt;
            this.storedAt = System.currentTimeMillis();
        }
    }
    // Consultas idénticas en vuelo se juntan: una avalancha de la
    // misma pregunta no agota los workers ni deja SERVFAIL a las
    // apps buenas.
    private static final class Pending {
        final byte[] dns;
        final DnsResponder responder;
        final int gen;
        Pending(byte[] dns, DnsResponder responder, int gen) {
            this.dns = dns; this.responder = responder; this.gen = gen;
        }
    }
    private final ConcurrentHashMap<String, java.util.List<Pending>>
            inFlight = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, CacheEntry> dnsCache =
            new ConcurrentHashMap<>();
    // Último upstream que respondió bien: se prueba primero para no
    // gastar timeouts en serie contra servidores caídos.
    private volatile String lastGoodUpstream = null;
    private volatile long lastDohFailureMs = 0;
    // DNS públicos conocidos: solo se interceptan con anti-salto
    // encendido; apagado, ese tráfico pasa fuera del túnel.
    private static final String[] KNOWN_DNS_V4 = {
            "8.8.8.8", "8.8.4.4", "1.1.1.1", "1.0.0.1", "9.9.9.9", "149.112.112.112"};
    private static final String[] KNOWN_DNS_V6 = {
            "2001:4860:4860::8888", "2001:4860:4860::8844",
            "2606:4700:4700::1111", "2606:4700:4700::1001"};

    /** Publica esperando-red y lockdown para MainActivity/widget. */
    private void publishState() {
        refreshLockdown();
        Prefs.setWaitingForNetwork(this, waitingForNetwork);
        Prefs.setLockdownEnabled(this, lockdownEnabled);
        Prefs.setAlwaysOnEnabled(this, alwaysOnEnabled);
    }

    private void refreshLockdown() {
        try {
            lockdownEnabled = Build.VERSION.SDK_INT >= 29 && isLockdownEnabled();
            alwaysOnEnabled = Build.VERSION.SDK_INT >= 29 && isAlwaysOn();
        } catch (Throwable ignored) {
            // API no disponible: se conserva el último valor conocido.
        }
    }

    /** running = filtrando de verdad. En modo paso el túnel sigue
     *  levantado pero running es false, para que pantalla/widget
     *  muestren pausa/esperando-red y no "Bloqueando". */
    private void setPassthrough(boolean v) {
        passthrough = v;
        running = active && !v;
    }

    private void setWaiting(boolean v) {
        waitingForNetwork = v;
        Prefs.setWaitingForNetwork(this, v);
    }

    /** La ventana de fallas DNS no sobrevive a pausa/reanudar/
     *  reconstrucción/cambio de red: si no, al volver ya nacía
     *  "sostenida" y reconstruía o soltaba el túnel de inmediato. */
    private void resetDnsHealth() {
        dnsFailureSince = 0;
        healthRebuilt = false;
    }

    private boolean isMeteredNetwork() {
        try {
            android.net.ConnectivityManager cm = getSystemService(
                    android.net.ConnectivityManager.class);
            return cm == null || cm.isActiveNetworkMetered()
                    || cm.getRestrictBackgroundStatus()
                            == android.net.ConnectivityManager
                                    .RESTRICT_BACKGROUND_STATUS_ENABLED;
        } catch (Throwable ignored) {
            return true; // ante duda, no gastar datos
        }
    }

    private void scheduleWatchdog() {
        handler.removeCallbacks(watchdogRunnable);
        handler.postDelayed(watchdogRunnable, 15000);
    }

    private void scheduleRetry(long delayMs) {
        handler.removeCallbacks(retryRunnable);
        nextRetryAt = System.currentTimeMillis() + delayMs;
        handler.postDelayed(retryRunnable, delayMs);
    }

    private void recordAsync(Runnable r) {
        try { recorder.execute(r); } catch (RejectedExecutionException ignored) {}
    }

    /** Vacía la cola de registro y guarda contador/Registro ya.
     *  Se llama al pausar, apagar, soltar el túnel y onDestroy. */
    private void flushStatsLog() {
        // Barrera que nunca se descarta: con la cola llena, submit()
        // con DiscardPolicy la tiraba y se esperaban 700 ms en vano
        // guardando antes que los registros encolados.
        java.util.concurrent.CountDownLatch barrier =
                new java.util.concurrent.CountDownLatch(1);
        try {
            // DiscardPolicy no avisa: si la cola está llena la
            // barrera se tiraría y esperar sería en vano.
            if (((ThreadPoolExecutor) recorder).getQueue().size() < 1000) {
                recorder.execute(barrier::countDown);
                barrier.await(400, TimeUnit.MILLISECONDS);
            }
        } catch (RejectedExecutionException e) {
            // Cola llena: los registros viejos ya se descartan por
            // diseño; guardar lo que ya entró sin esperar.
        } catch (Exception ignored) {}
        Stats.flush(this);
        QueryLog.flush(this);
    }

    private android.app.PendingIntent pauseAlarmIntent() {
        Intent i = new Intent(this, AdBlockVpnService.class)
                .setAction(ACTION_RESUME);
        return android.app.PendingIntent.getForegroundService(this, 4102, i,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT
                        | android.app.PendingIntent.FLAG_IMMUTABLE);
    }

    private void schedulePauseAlarm(long atMs) {
        try {
            android.app.AlarmManager alarms = (android.app.AlarmManager)
                    getSystemService(Context.ALARM_SERVICE);
            if (alarms != null) {
                // RTC_WAKEUP: Handler.postDelayed se congela en
                // deep sleep y la pausa de 5 min duraba mucho más.
                alarms.setAndAllowWhileIdle(
                        android.app.AlarmManager.RTC_WAKEUP, atMs,
                        pauseAlarmIntent());
            }
        } catch (Throwable ignored) {}
    }

    private void cancelPauseAlarm() {
        try {
            android.app.AlarmManager alarms = (android.app.AlarmManager)
                    getSystemService(Context.ALARM_SERVICE);
            if (alarms != null) alarms.cancel(pauseAlarmIntent());
        } catch (Throwable ignored) {}
    }

    private void resumeFromPause() {
        handler.removeCallbacks(resumeRunnable);
        cancelPauseAlarm();
        paused = false;
        Prefs.setDesiredState(this, NetPolicy.DESIRED_ON, 0);
        resetDnsHealth();
        if (active) {
            // Túnel en modo paso por lockdown: solo vuelve a filtrar.
            setPassthrough(false);
            setWaiting(false);
        } else if (!startVpn()) {
            enterWaitingForNetwork();
            return;
        }
        publishState();
        updateNotification();
        EgxWidget.refresh(this);
        scheduleWatchdog();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        blockList = BlockList.get();
        // En segundo plano: cargar listas aquí retrasaba
        // startForeground y Android podía matar el proceso.
        // Mientras carga, el DNS pasa normal (fail-open).
        blockList.loadAsync(this, null);
        setWaiting(false);
        publishState();
        registerNetworkCallback();
    }

    /**
     * Vigila cambios de red real (WiFi/datos, sin contar la propia VPN).
     * Se prefiere la red validada (NET_CAPABILITY_VALIDATED: internet
     * comprobado, sin portal cautivo) y la red por defecto del
     * sistema; antes cualquier red que aparecía —un WiFi sin
     * internet— se fijaba como subyacente y el DNS moría ahí.
     * Al cambiar de red se reconstruye el túnel: en varios
     * fabricantes el túnel viejo queda apuntando a la red anterior.
     */
    private void registerNetworkCallback() {
        try {
            ConnectivityManager cm = getSystemService(ConnectivityManager.class);
            if (cm == null) return;
            NetworkRequest req = new NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                    .build();
            networkCallback = new ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(Network network) {
                    onNetworkMaybeChanged();
                }
                @Override public void onCapabilitiesChanged(
                        Network network, NetworkCapabilities caps) {
                    // Validación ganada/perdida (portal cautivo que se
                    // resuelve o WiFi que se queda sin internet).
                    onNetworkMaybeChanged();
                }
                @Override public void onLost(Network network) {
                    onNetworkMaybeChanged();
                }
            };
            // Estado inicial sin esperar al primer aviso del sistema.
            refreshUnderlyingNetwork();
            cm.registerNetworkCallback(req, networkCallback, handler);
        } catch (Exception ignored) {
            networkCallback = null;
        }
    }

    /** Recomputa la mejor red; si cambió (o su validación), actúa. */
    private void onNetworkMaybeChanged() {
        long prevHandle = currentNetworkHandle;
        boolean prevValidated = currentNetworkValidated;
        boolean wasLost = networkWasLost;
        boolean has = refreshUnderlyingNetwork();
        if (!has) {
            // Otra red puede seguir viva; refresh ya lo comprobó.
            // Sin red real no se apaga nada: el filtro espera.
            networkWasLost = true;
            return;
        }
        networkWasLost = false;
        boolean changed = prevHandle != currentNetworkHandle;
        boolean validationChanged = prevValidated != currentNetworkValidated;
        if (changed || validationChanged || wasLost) {
            resetDnsHealth();
            if (changed) dnsCache.clear();
        }
        if (waitingForNetwork) {
            scheduleRetry(700);
        } else if (active && (changed || wasLost)
                && NetPolicy.shouldRebuildTunnel(
                        true, prevHandle, currentNetworkHandle)) {
            handler.removeCallbacks(rebuildRunnable);
            handler.postDelayed(rebuildRunnable, 700);
        } else if (active && wasLost) {
            // Volvió la misma red tras perderse: el túnel viejo
            // puede estar muerto aunque el handle sea el mismo.
            handler.removeCallbacks(rebuildRunnable);
            handler.postDelayed(rebuildRunnable, 700);
        }
    }

    /**
     * Elige la mejor red real ahora mismo y la fija como subyacente:
     * validada manda, luego la red por defecto del sistema. Una red
     * sin validar solo se usa si no hay otra (fail-open: mejor
     * intentar que responder SERVFAIL a todo).
     */
    private boolean refreshUnderlyingNetwork() {
        synchronized (networkLock) {
            try {
                ConnectivityManager cm =
                        getSystemService(ConnectivityManager.class);
                if (cm != null) {
                    Network activeNet = null;
                    try { activeNet = cm.getActiveNetwork(); }
                    catch (Exception ignored) {}
                    Network best = null;
                    boolean bestValidated = false;
                    int bestScore = -1;
                    for (Network n : cm.getAllNetworks()) {
                        NetworkCapabilities caps = cm.getNetworkCapabilities(n);
                        if (caps == null
                                || !caps.hasCapability(
                                        NetworkCapabilities.NET_CAPABILITY_INTERNET)
                                || !caps.hasCapability(
                                        NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) {
                            continue;
                        }
                        boolean validated = caps.hasCapability(
                                NetworkCapabilities.NET_CAPABILITY_VALIDATED);
                        int score = (validated ? 4 : 0)
                                + (n.equals(activeNet) ? 2 : 0);
                        if (score > bestScore) {
                            bestScore = score;
                            best = n;
                            bestValidated = validated;
                        }
                    }
                    if (best != null) {
                        currentNetworkHandle = best.getNetworkHandle();
                        currentNetworkValidated = bestValidated;
                        hasUnderlyingNetwork = true;
                        if (lastAppliedNetworkHandle != currentNetworkHandle) {
                            lastAppliedNetworkHandle = currentNetworkHandle;
                            try { setUnderlyingNetworks(new Network[]{best}); }
                            catch (Exception ignored) {}
                        }
                        return true;
                    }
                }
            } catch (Exception ignored) {}
            hasUnderlyingNetwork = false;
            currentNetworkValidated = false;
            return false;
        }
    }

    private void unregisterNetworkCallback() {
        if (networkCallback == null) return;
        try {
            ConnectivityManager cm = getSystemService(ConnectivityManager.class);
            if (cm != null) cm.unregisterNetworkCallback(networkCallback);
        } catch (Exception ignored) {}
        networkCallback = null;
    }

    /** Reconstruye el túnel tras un cambio de red, sin apagar el servicio. */
    private synchronized void rebuildTunnel() {
        if (!healthRebuildInProgress) resetDnsHealth();
        dnsCache.clear();
        if (paused) {
            // Solo el túnel en modo paso (lockdown) se reconstruye;
            // en pausa normal no hay túnel que reconstruir.
            if (active && passthrough) {
                stopTunOnly();
                if (startVpn()) setPassthrough(true);
                publishState();
                updateNotification();
            }
            return;
        }
        if (!active) return;
        stopTunOnly();
        if (!startVpn()) {
            enterWaitingForNetwork();
        } else {
            publishState();
            updateNotification();
            EgxWidget.refresh(this);
        }
    }

    /**
     * Falla transitoria (señal débil, cambio de red, arranque que no
     * pudo levantar el túnel): NO guardar apagado ni morir. El
     * servicio sigue en primer plano, avisa "esperando red" y
     * reintenta solo cada 30 s y en cuanto vuelva una red.
     * Sin lockdown se suelta el túnel (internet normal, fail-open).
     * Con lockdown soltarlo dejaría sin internet, así que el túnel
     * se mantiene en modo paso (sin filtrar) hasta que el DNS
     * responda y vuelva el filtrado.
     */
    private void enterWaitingForNetwork() {
        if (paused) return;
        // Una orden APAGAR posterior manda: no resucitar el túnel.
        if (Prefs.desiredState(this) != NetPolicy.DESIRED_ON) return;
        setWaiting(true);
        resetDnsHealth();
        refreshLockdown();
        if (lockdownEnabled) {
            if (active) {
                setPassthrough(true);
            } else if (startVpn()) {
                setPassthrough(true);
            }
            // Si ni el modo paso pudo levantarse, se reintenta igual;
            // el aviso de lockdown ya dice qué apagar en Ajustes.
        } else {
            stopTunOnly();
        }
        publishState();
        updateNotification();
        EgxWidget.refresh(this);
        scheduleRetry(waitingBackoffMs());
        scheduleWatchdog();
    }

    /** Backoff de espera: 30 s, 1, 2 y 5 min (tope). Portal
     *  cautivo/WiFi sin internet no despierta la radio cada 30 s
     *  durante días; al cambiar de red hay reintento inmediato. */
    private long waitingBackoffMs() {
        waitingRetries = Math.min(waitingRetries + 1, 4);
        return NetPolicy.waitingBackoffMs(waitingRetries);
    }

    /** Reintento desde espera: primero probar que el DNS responde de
     *  verdad; solo entonces volver a filtrar. */
    private void retryFromWaiting() {
        if (!waitingForNetwork || paused) return;
        nextRetryAt = 0;
        if (Prefs.desiredState(this) != NetPolicy.DESIRED_ON) {
            setWaiting(false);
            if (passthrough) stopTunOnly();
            publishState();
            return;
        }
        new Thread(() -> {
            boolean dnsOk = refreshUnderlyingNetwork();
            if (dnsOk) dnsOk = probeUpstreamDns();
            final boolean ok = dnsOk;
            handler.post(() -> {
                if (!waitingForNetwork || paused) return;
                if (Prefs.desiredState(this) != NetPolicy.DESIRED_ON) {
                    setWaiting(false);
                    if (passthrough) stopTunOnly();
                    publishState();
                    return;
                }
                if (ok) {
                    synchronized (AdBlockVpnService.this) {
                        boolean up = active || startVpn();
                        if (up) {
                            setPassthrough(false);
                            setWaiting(false);
                            waitingRetries = 0;
                            resetDnsHealth();
                            publishState();
                            updateNotification();
                            EgxWidget.refresh(this);
                            scheduleWatchdog();
                            return;
                        }
                    }
                }
                // Sigue esperando: reintento en 30 s, sin guardar
                // apagado y sin soltar el modo paso si hay lockdown.
                if (lockdownEnabled && !active && startVpn()) {
                    setPassthrough(true);
                }
                publishState();
                scheduleRetry(waitingBackoffMs());
            });
        }, "egx-dns-probe").start();
    }

    /** Upstreams en orden: el último que respondió bien, primero. */
    private java.util.List<String> orderedUpstreams() {
        java.util.List<String> upstreams = NetPolicy.upstreamOrder(
                Prefs.dnsServers(this),
                new String[]{"1.1.1.1", "8.8.8.8", "9.9.9.9"});
        String good = lastGoodUpstream;
        if (good != null && upstreams.remove(good)) {
            upstreams.add(0, good);
        }
        return upstreams;
    }

    /** Pregunta directa (fuera del túnel) a los DNS de respaldo. */
    private boolean probeUpstreamDns() {
        byte[] query = buildProbeQuery();
        for (String upstream : orderedUpstreams()) {
            DatagramSocket socket = null;
            try {
                socket = new DatagramSocket();
                if (!protect(socket)) continue;
                socket.setSoTimeout(700);
                InetAddress addr = InetAddress.getByName(upstream);
                socket.connect(addr, 53);
                socket.send(new DatagramPacket(query, query.length, addr, 53));
                byte[] buf = new byte[512];
                DatagramPacket resp = new DatagramPacket(buf, buf.length);
                socket.receive(resp);
                byte[] out = new byte[resp.getLength()];
                System.arraycopy(buf, 0, out, 0, resp.getLength());
                if (NetPolicy.dnsResponseMatchesQuery(query, out)
                        && NetPolicy.dnsRcode(out) == 0
                        && out.length >= 8 && u16(out, 6) > 0) {
                    lastGoodUpstream = upstream;
                    return true;
                }
            } catch (Exception ignored) {
            } finally {
                if (socket != null) socket.close();
            }
        }
        // Red que bloquea UDP/53 a resolvers públicos pero deja
        // HTTPS: si el DNS cifrado responde, la red sirve igual y
        // el filtro debe volver (antes esperaba para siempre).
        boolean dohOk = false;
        if (Prefs.dohOn(this)) {
            byte[] dohQuery = buildProbeQuery();
            byte[] doh = forwardDoh(dohQuery, u16(dohQuery, 0));
            dohOk = doh != null && NetPolicy.dnsRcode(doh) == 0
                    && doh.length >= 8 && u16(doh, 6) > 0;
        }
        return NetPolicy.waitingProbeOk(false, Prefs.dohOn(this), dohOk);
    }

    private static byte[] buildProbeQuery() {
        // Consulta A de example.com con ID aleatorio: uno fijo era
        // falsificable por la red local hostil.
        String[] labels = {"example", "com"};
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int id = new java.security.SecureRandom().nextInt(65536);
        out.write(id >> 8); out.write(id & 0xFF);
        out.write(0x01); out.write(0x00);
        out.write(0); out.write(1);
        out.write(0); out.write(0); out.write(0); out.write(0);
        out.write(0); out.write(0);
        for (String label : labels) {
            out.write(label.length());
            for (char c : label.toCharArray()) out.write(c);
        }
        out.write(0); out.write(0); out.write(1); out.write(0); out.write(1);
        return out.toByteArray();
    }

    /**
     * Watchdog cada 15 s: detecta loop muerto Y loop atascado
     * (heartbeat: lleva >10 s procesando un solo paquete), pausa
     * vencida sin reanudar y reintento de espera perdido. Revive el
     * túnel o entra en esperando-red; nunca deja DNS muerto en
     * silencio ni guarda apagado por una falla transitoria.
     */
    private void watchdog() {
        long now = System.currentTimeMillis();
        int desired = Prefs.desiredState(this);
        if (paused && desired == NetPolicy.DESIRED_PAUSED
                && Prefs.pauseUntil(this) > 0
                && now >= Prefs.pauseUntil(this)) {
            resumeFromPause();
            return;
        }
        if (waitingForNetwork && desired == NetPolicy.DESIRED_ON
                && nextRetryAt > 0 && now > nextRetryAt + 5000) {
            handler.post(retryRunnable);
        }
        // Salud DNS aunque no llegue tráfico nuevo: sin esto, con
        // pocas consultas el fail-open nunca se evaluaba.
        if (active && !paused && !waitingForNetwork && !passthrough
                && desired == NetPolicy.DESIRED_ON
                && dnsFailureSince > 0) {
            int action = NetPolicy.dnsHealthAction(
                    dnsFailureSince, now, healthRebuilt,
                    hasUnderlyingNetwork);
            if (action == 1) {
                healthRebuilt = true;
                healthRebuildInProgress = true;
                handler.post(rebuildRunnable);
            } else if (action == 2) {
                handler.post(this::enterWaitingForNetwork);
            }
        }
        boolean stuck = active && processingSince > 0
                && now - processingSince > 10000;
        boolean dead = active && (loopDead || loopThread == null
                || !loopThread.isAlive());
        if (stuck || dead) {
            synchronized (this) {
                boolean stillStuck = active && processingSince > 0
                        && System.currentTimeMillis() - processingSince > 10000;
                boolean stillDead = active && (loopDead || loopThread == null
                        || !loopThread.isAlive());
                if (stillStuck || stillDead) {
                    boolean wasPassthrough = passthrough;
                    stopTunOnly();
                    resetDnsHealth();
                    if (paused) {
                        if (wasPassthrough && startVpn()) setPassthrough(true);
                        publishState();
                        updateNotification();
                    } else if (desired == NetPolicy.DESIRED_ON) {
                        if (!startVpn()) {
                            enterWaitingForNetwork();
                            return;
                        }
                        setWaiting(false);
                        publishState();
                        updateNotification();
                        EgxWidget.refresh(this);
                    }
                }
            }
        }
        if (active || paused || waitingForNetwork
                || desired != NetPolicy.DESIRED_OFF) {
            scheduleWatchdog();
        }
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        // Memoria baja: la caché DNS se suelta; la lista y el
        // túnel se quedan (fail-open nunca depende de la caché).
        try {
            if (level >= TRIM_MEMORY_RUNNING_LOW) dnsCache.clear();
        } catch (Throwable ignored) {}
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        refreshLockdown();
        // Siempre primer plano primero: si nos lanzaron con
        // startForegroundService y tardamos, Android mata el proceso.
        try { startForeground(NOTIF_ID, buildNotification()); }
        catch (Throwable ignored) {}
        if (ACTION_STOP.equals(action)) {
            // APAGAR (también en espera): cancela todo y guarda OFF.
            // Es orden explícita del usuario: ni con lockdown se
            // mantiene el túnel; el aviso ya le dijo qué apagar en
            // Ajustes si no quiere quedarse sin internet.
            Prefs.setDesiredState(this, NetPolicy.DESIRED_OFF, 0);
            handler.removeCallbacks(retryRunnable);
            handler.removeCallbacks(resumeRunnable);
            handler.removeCallbacks(rebuildRunnable);
            handler.removeCallbacks(watchdogRunnable);
            nextRetryAt = 0;
            paused = false;
            setPassthrough(false);
            setWaiting(false);
            resetDnsHealth();
            stopVpn();
            publishState();
            EgxWidget.refresh(this);
            stopSelf();
            return START_NOT_STICKY;
        }
        // Sin acción: el sistema reinició el servicio tras matar el proceso.
        // Respetar lo último que pidió el usuario, nunca encender de la nada.
        if (action == null) {
            int restore = NetPolicy.restoreAction(
                    Prefs.desiredState(this), Prefs.pauseUntil(this),
                    System.currentTimeMillis());
            if (restore == NetPolicy.DESIRED_OFF) {
                setWaiting(false);
                stopVpn();
                publishState();
                EgxWidget.refresh(this);
                stopSelf();
                return START_NOT_STICKY;
            }
            if (restore == NetPolicy.DESIRED_PAUSED) {
                paused = true;
                resetDnsHealth();
                // Con lockdown, pausa sin túnel = sin internet: modo paso.
                if (lockdownEnabled && !active && startVpn()) {
                    setPassthrough(true);
                }
                long remaining = Prefs.pauseUntil(this) - System.currentTimeMillis();
                handler.removeCallbacks(resumeRunnable);
                handler.postDelayed(resumeRunnable, Math.max(1000, remaining));
                publishState();
                updateNotification();
                EgxWidget.refresh(this);
                scheduleWatchdog();
                return START_STICKY;
            }
            action = ACTION_START;
        }
        if (ACTION_PAUSE.equals(action)) {
            // Pausar sin estar encendido no debe encenderlo al reanudar.
            if (active || paused || waitingForNetwork) {
                pauseVpn();
            } else {
                setWaiting(false);
                publishState();
                stopForeground(true);
                stopSelf();
                return START_NOT_STICKY;
            }
        } else if (ACTION_RESUME.equals(action)) {
            if (paused) {
                resumeFromPause();
            } else if (waitingForNetwork) {
                // RESUME en espera NO mata el reintento: si el deseado
                // sigue ON, se reintenta ya y se sigue esperando.
                if (Prefs.desiredState(this) == NetPolicy.DESIRED_ON) {
                    handler.removeCallbacks(retryRunnable);
                    nextRetryAt = System.currentTimeMillis();
                    handler.post(retryRunnable);
                    publishState();
                } else {
                    setWaiting(false);
                    if (passthrough) stopTunOnly();
                    publishState();
                    stopForeground(true);
                    stopSelf();
                    return START_NOT_STICKY;
                }
            } else if (!active) {
                // Servicio fresco (proceso matado en pausa): el
                // estático paused nace false y el deseado guardado
                // sigue PAUSED. Decidir por restoreAction igual que
                // el arranque sin acción: pausa vencida reanuda,
                // pausa vigente se restaura, apagado se respeta.
                int restore = NetPolicy.restoreAction(
                        Prefs.desiredState(this), Prefs.pauseUntil(this),
                        System.currentTimeMillis());
                if (restore == NetPolicy.DESIRED_ON) {
                    resumeFromPause();
                } else if (restore == NetPolicy.DESIRED_PAUSED) {
                    paused = true;
                    resetDnsHealth();
                    if (lockdownEnabled && startVpn()) {
                        setPassthrough(true);
                    }
                    long remaining = Math.min(15L * 60 * 1000,
                            Math.max(1000, Prefs.pauseUntil(this)
                                    - System.currentTimeMillis()));
                    handler.removeCallbacks(resumeRunnable);
                    handler.postDelayed(resumeRunnable, remaining);
                    schedulePauseAlarm(Prefs.pauseUntil(this));
                } else {
                    publishState();
                    stopForeground(true);
                    stopSelf();
                    return START_NOT_STICKY;
                }
            }
            else if (active && passthrough
                    && Prefs.desiredState(this) == NetPolicy.DESIRED_ON) {
                // Túnel vivo en modo paso huérfano: volver a filtrar,
                // si no Inicio se queda en "Encendiendo…" eterno.
                setPassthrough(false);
                setWaiting(false);
            }
            // Si ya está activo y filtrando, RESUME no hace nada.
        } else if (ACTION_RESTART.equals(action)) {
            // Aplicar cambios (apps excluidas, anti-salto). En pausa
            // sigue en pausa; en espera reintenta ya.
            if (paused) {
                if (active && passthrough) rebuildTunnel();
            } else if (waitingForNetwork) {
                handler.removeCallbacks(retryRunnable);
                nextRetryAt = System.currentTimeMillis();
                handler.post(retryRunnable);
            } else if (active) {
                rebuildTunnel();
            } else if (Prefs.desiredState(this) == NetPolicy.DESIRED_ON) {
                resetDnsHealth();
                if (!startVpn()) enterWaitingForNetwork();
            } else if (Prefs.desiredState(this) == NetPolicy.DESIRED_PAUSED) {
                paused = true;
                long remaining = Math.min(15L * 60 * 1000,
                        Math.max(1000, Prefs.pauseUntil(this)
                                - System.currentTimeMillis()));
                handler.removeCallbacks(resumeRunnable);
                handler.postDelayed(resumeRunnable, remaining);
            } else {
                publishState();
                stopForeground(true);
                stopSelf();
                return START_NOT_STICKY;
            }
        } else if (!ACTION_START.equals(action)
                && NetPolicy.restoreAction(Prefs.desiredState(this),
                        Prefs.pauseUntil(this), System.currentTimeMillis())
                        != NetPolicy.DESIRED_ON) {
            // Arranque por always-on del sistema (acción
            // android.net.VpnService) u otra desconocida: respetar
            // pausa/apagado guardados, no cancelar la pausa ni
            // re-guardar ON peleando con Pausar/APAGAR del usuario.
            int restore = NetPolicy.restoreAction(
                    Prefs.desiredState(this), Prefs.pauseUntil(this),
                    System.currentTimeMillis());
            if (restore == NetPolicy.DESIRED_PAUSED) {
                paused = true;
                if (lockdownEnabled && !active && startVpn()) {
                    setPassthrough(true);
                }
                long remaining = Math.min(15L * 60 * 1000,
                        Math.max(1000, Prefs.pauseUntil(this)
                                - System.currentTimeMillis()));
                handler.removeCallbacks(resumeRunnable);
                handler.postDelayed(resumeRunnable, remaining);
            } else {
                setWaiting(false);
                stopVpn();
                publishState();
                EgxWidget.refresh(this);
                stopSelf();
                return START_NOT_STICKY;
            }
        } else {
            // ENCENDER (ACTION_START): limpia
            // espera/pausa y reintenta YA. Si el túnel no levanta,
            // entra en esperando-red SIN guardar apagado: el
            // arranque inicial fallido no apaga el bloqueador.
            Prefs.setDesiredState(this, NetPolicy.DESIRED_ON, 0);
            handler.removeCallbacks(resumeRunnable);
            handler.removeCallbacks(retryRunnable);
            nextRetryAt = 0;
            paused = false;
            setWaiting(false);
            resetDnsHealth();
            if (active) {
                setPassthrough(false);
            } else if (!startVpn()) {
                enterWaitingForNetwork();
            }
        }
        scheduleWatchdog();
        UpdateJobService.schedule(this);
        if (Prefs.desiredState(this) != NetPolicy.DESIRED_OFF
                && ListUpdater.dueWeekly(this)
                && !isMeteredNetwork()) {
            // Automática solo sin datos medidos/roaming: las
            // listas completas son decenas de MB. Manual sí.
            ListUpdater.updateAsync(this, null);
        }
        publishState();
        updateNotification();
        EgxWidget.refresh(this);
        return START_STICKY;
    }

    /**
     * Pausa 5 minutos y se reanuda solo. Sin lockdown suelta el
     * túnel (internet normal). Con lockdown lo mantiene en modo
     * paso (sin filtrar), porque soltarlo dejaría sin internet.
     * Contador/Registro se guardan al pausar, no se pierde la ráfaga.
     */
    private void pauseVpn() {
        if (paused && Prefs.desiredState(this)
                == NetPolicy.DESIRED_PAUSED) return; // doble toque
        paused = true;
        Prefs.setDesiredState(this, NetPolicy.DESIRED_PAUSED,
                System.currentTimeMillis() + PAUSE_MS);
        resetDnsHealth();
        handler.removeCallbacks(retryRunnable);
        nextRetryAt = 0;
        setWaiting(false);
        refreshLockdown();
        if (lockdownEnabled) {
            if (active) {
                setPassthrough(true);
            } else if (startVpn()) {
                setPassthrough(true);
            }
        } else {
            stopTunOnly();
        }
        flushStatsLog();
        handler.removeCallbacks(resumeRunnable);
        handler.postDelayed(resumeRunnable, PAUSE_MS);
        schedulePauseAlarm(Prefs.pauseUntil(this));
        publishState();
        updateNotification();
        EgxWidget.refresh(this);
        scheduleWatchdog();
    }

    private void updateNotification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) nm.notify(NOTIF_ID, buildNotification());
    }

    @Override
    public void onRevoke() {
        Prefs.setDesiredState(this, NetPolicy.DESIRED_OFF, 0);
        handler.removeCallbacks(retryRunnable);
        handler.removeCallbacks(resumeRunnable);
        handler.removeCallbacks(rebuildRunnable);
        handler.removeCallbacks(watchdogRunnable);
        nextRetryAt = 0;
        paused = false;
        setPassthrough(false);
        setWaiting(false);
        resetDnsHealth();
        stopVpn();
        publishState();
        EgxWidget.refresh(this);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(retryRunnable);
        handler.removeCallbacks(resumeRunnable);
        handler.removeCallbacks(rebuildRunnable);
        handler.removeCallbacks(watchdogRunnable);
        nextRetryAt = 0;
        unregisterNetworkCallback();
        // flushStatsLog dentro de stopTunOnly: la ráfaga reciente del
        // contador/Registro no se pierde al morir el servicio.
        stopVpn();
        // Sin fuga de hilo por instancia: el recorder muere con el
        // servicio (antes cada ENCENDER/APAGAR dejaba uno vivo).
        try { recorder.shutdown(); } catch (Throwable ignored) {}
        setWaiting(false);
        publishState();
        // El widget no debe quedarse diciendo "Bloqueando" apagado.
        EgxWidget.refresh(this);
        super.onDestroy();
    }

    private synchronized boolean startVpn() {
        if (active) return true;
        Builder builder = new Builder();
        builder.setSession("NavShield Pro");
        builder.setMtu(8192); // respuestas DNS grandes sin fragmentar
        // IPv4: el DNS falso es 10.0.0.1 y solo esa ruta entra a la VPN.
        builder.addAddress("10.0.0.2", 32);
        builder.addDnsServer("10.0.0.1");
        builder.addRoute("10.0.0.1", 32);
        // Anti-salto ENCENDIDO: rutear IPs DNS/DoH conocidas para
        // interceptarlas. APAGADO: ninguna de esas rutas entra al
        // túnel y ese tráfico pasa fuera, como pidió el usuario
        // (antes las IPs DNS conocidas se ruteaban igual).
        boolean antiBypass = Prefs.antiBypassOn(this);
        if (antiBypass) {
            for (String ip : KNOWN_DNS_V4) {
                try { builder.addRoute(ip, 32); } catch (Exception ignored) {}
            }
            for (String ip : NetPolicy.DOH_IPS_V4) {
                try { builder.addRoute(ip, 32); } catch (Exception ignored) {}
            }
        }
        // IPv6: equivalente, para que el DNS v6 no se escape.
        try {
            builder.addAddress("fd00::2", 128);
            builder.addDnsServer("fd00::1");
            builder.addRoute("fd00::1", 128);
            if (antiBypass) {
                for (String ip : KNOWN_DNS_V6) {
                    try { builder.addRoute(ip, 128); } catch (Exception ignored) {}
                }
                for (String ip : NetPolicy.DOH_IPS_V6) {
                    try { builder.addRoute(ip, 128); } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {
        }
        builder.setBlocking(true);
        // Apps excluidas del filtro: su DNS no entra a la VPN.
        for (String pkg : Prefs.excludedApps(this)) {
            try { builder.addDisallowedApplication(pkg); } catch (Exception ignored) {}
        }
        try { builder.addDisallowedApplication(getPackageName()); } catch (Exception ignored) {}
        try {
            tun = builder.establish();
        } catch (Exception e) {
            tun = null;
        }
        if (tun == null) {
            active = false;
            running = false;
            return false;
        }
        active = true;
        running = true;
        setPassthrough(false);
        loopDead = false;
        processingSince = 0;
        lastLoopHeartbeat = System.currentTimeMillis();
        if (!healthRebuildInProgress) resetDnsHealth();
        healthRebuildInProgress = false;
        final int gen = ++tunGeneration;
        // Pool acotado: una avalancha de consultas no crea miles de hilos/sockets.
        workers = new ThreadPoolExecutor(8, 32, 30, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(256),
                r -> { Thread t = new Thread(r, "egx-dns-worker"); t.setDaemon(true); return t; });
        tunOut = new FileOutputStream(tun.getFileDescriptor());
        final ParcelFileDescriptor myTun = tun;
        loopThread = new Thread(() -> readLoop(myTun, gen), "egx-dns-loop");
        loopThread.start();
        // Fijar la mejor red (validada) como subyacente del túnel nuevo.
        lastAppliedNetworkHandle = 0;
        refreshUnderlyingNetwork();
        return true;
    }

    private synchronized void stopTunOnly() {
        active = false;
        running = false;
        setPassthrough(false);
        processingSince = 0;
        tunGeneration++;
        // Consultas coalescidas del túnel viejo fuera: si no, una
        // consulta de la generación nueva se unía a la lista vieja
        // y se perdía en silencio al completar el worker viejo.
        inFlight.clear();
        lastAppliedNetworkHandle = 0;
        if (workers != null) { workers.shutdownNow(); workers = null; }
        for (DatagramSocket sk : openSockets) sk.close();
        openSockets.clear();
        tunOut = null;
        ParcelFileDescriptor old = tun;
        tun = null;
        if (old != null) {
            try { old.close(); } catch (IOException ignored) {}
        }
        flushStatsLog();
    }

    private synchronized void stopVpn() {
        handler.removeCallbacks(resumeRunnable);
        handler.removeCallbacks(rebuildRunnable);
        handler.removeCallbacks(watchdogRunnable);
        handler.removeCallbacks(retryRunnable);
        nextRetryAt = 0;
        paused = false;
        setPassthrough(false);
        setWaiting(false);
        stopTunOnly();
        stopForeground(true);
    }

    private Notification buildNotification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "NavShield Pro bloqueador de anuncios", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Aviso mientras el bloqueador está encendido");
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        // v4.0: pausa/reanudar desde la notificación permanente.
        // getForegroundService (no getService): con la app en segundo
        // plano, un PendingIntent de servicio normal puede no llegar
        // en Android nuevo y el botón parecía muerto.
        Intent stop = new Intent(this, AdBlockVpnService.class).setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getForegroundService(this, 1, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent pause = new Intent(this, AdBlockVpnService.class)
                .setAction(NetPolicy.notificationPauseAction(paused));
        PendingIntent pausePi = PendingIntent.getForegroundService(this, 2, pause,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        int pauseLeft = NetPolicy.pauseRemainingMinutes(
                Prefs.pauseUntil(this), System.currentTimeMillis());
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        return b.setContentTitle(paused
                        ? "NavShield Pro en pausa"
                        : waitingForNetwork
                        ? "NavShield Pro esperando red"
                        : "NavShield Pro bloqueando")
                .setContentText(lockdownEnabled
                        ? "Ojo: apaga \u201cBloquear conexiones sin VPN\u201d en Ajustes \u2192 VPN o te quedas sin internet al apagar NavShield Pro"
                        : paused
                        ? "Vuelve solo en " + Math.max(1, pauseLeft)
                                + (pauseLeft == 1 ? " minuto" : " minutos")
                                + " · toca Reanudar para seguir ya"
                        : waitingForNetwork
                        ? "La señal falló: tu internet sigue normal y el bloqueador vuelve solo"
                        : "Quitando anuncios de tus apps")
                .setSmallIcon(R.drawable.ic_stat_blok)
                .setContentIntent(openPi)
                .addAction(paused
                                ? android.R.drawable.ic_media_play
                                : android.R.drawable.ic_media_pause,
                        NetPolicy.notificationPauseLabel(paused), pausePi)
                .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Apagar", stopPi)
                .setOngoing(true)
                .build();
    }

    // ---------- Loop de lectura del TUN ----------

    private void readLoop(ParcelFileDescriptor myTun, int gen) {
        byte[] buffer = new byte[32767];
        try (FileInputStream in = new FileInputStream(myTun.getFileDescriptor())) {
            while (active && gen == tunGeneration) {
                int len = in.read(buffer);
                lastLoopHeartbeat = System.currentTimeMillis();
                if (len <= 0) {
                    if (len < 0) break;
                    continue;
                }
                byte[] packet = new byte[len];
                System.arraycopy(buffer, 0, packet, 0, len);
                // Heartbeat para el watchdog: si procesar un paquete
                // tarda >10 s, el loop está atascado (no solo muerto).
                processingSince = System.currentTimeMillis();
                try { handlePacket(packet, gen); }
                catch (Throwable ignored) { /* un paquete raro no mata el DNS */ }
                finally { processingSince = 0; }
            }
        } catch (IOException ignored) {
            // TUN cerrado al apagar: salida normal.
        } finally {
            // Si el loop murió con el túnel supuestamente activo, es un
            // túnel zombie: el DNS quedaría muerto. El watchdog lo revive
            // o entra en esperando-red; nunca dejarlo así en silencio.
            if (active && tun == myTun) {
                loopDead = true;
                handler.removeCallbacks(watchdogRunnable);
                handler.post(watchdogRunnable);
            }
        }
    }

    private void handlePacket(byte[] packet, int gen) {
        if (packet.length < 1) return;
        int version = (packet[0] >> 4) & 0xF;
        if (version == 4) handleIpv4(packet, gen);
        else if (version == 6) handleIpv6(packet, gen);
    }

    private void handleIpv4(byte[] p, int gen) {
        if (p.length < 28) return;
        int ihl = (p[0] & 0xF) * 4;
        if (ihl < 20 || p.length < ihl + 8) return;
        // Fragmentos IP no se procesan: el segundo fragmento no trae
        // puertos y reensamblar aquí sería una vía de evasión.
        int frag = u16(p, 6);
        if ((frag & 0x3FFF) != 0) return;
        int proto = p[9] & 0xFF;
        if (proto == 6) {
            if (p.length >= ihl + 4 && NetPolicy.shouldRstTcp(
                    ipv4String(p, 16), u16(p, ihl + 2), Prefs.antiBypassOn(this))) {
                handleTcpRst4(p, ihl, gen);
            }
            return;
        }
        if (proto != 17) return; // solo UDP
        int totalLen = u16(p, 2);
        if (totalLen < ihl + 8 || totalLen > p.length) return;
        int udpLen = u16(p, ihl + 4);
        if (udpLen < 8 || ihl + udpLen > totalLen) return;
        totalLen = ihl + udpLen;
        int srcPort = u16(p, ihl);
        int dstPort = u16(p, ihl + 2);
        if (dstPort != 53) {
            // QUIC/DoH UDP 443 a IP DoH conocida: descartar solo con
            // anti-salto encendido (con apagado ni se rutea aquí).
            return;
        }
        int dnsOff = ihl + 8;
        int dnsLen = totalLen - dnsOff;
        if (dnsLen < 12) return;
        byte[] dns = new byte[dnsLen];
        System.arraycopy(p, dnsOff, dns, 0, dnsLen);
        byte[] srcIp = new byte[4];
        byte[] dstIp = new byte[4];
        System.arraycopy(p, 12, srcIp, 0, 4);
        System.arraycopy(p, 16, dstIp, 0, 4);
        processDns(dns, (responseDns) -> {
            byte[] out = buildIpv4Udp(dstIp, srcIp, 53, srcPort, responseDns);
            writeTun(out, gen);
        }, gen);
    }

    private void handleIpv6(byte[] p, int gen) {
        if (p.length < 48) return;
        int nh = p[6] & 0xFF;
        if (nh == 6) {
            if (p.length >= 44 && NetPolicy.shouldRstTcp(
                    ipv6String(p, 24), u16(p, 42), Prefs.antiBypassOn(this))) {
                handleTcpRst6(p, gen);
            }
            return;
        }
        if (nh != 17) return; // next header UDP (sin extensiones)
        int payloadLen = u16(p, 4);
        if (40 + payloadLen > p.length) return;
        int totalLen = 40 + payloadLen;
        if (totalLen < 48) return;
        int udpLen6 = u16(p, 44);
        if (udpLen6 < 8 || 40 + udpLen6 > totalLen) return;
        totalLen = 40 + udpLen6;
        int srcPort = u16(p, 40);
        int dstPort = u16(p, 42);
        if (dstPort != 53) return; // UDP 443 DoH: descartado si anti-salto
        int dnsOff = 48;
        int dnsLen = totalLen - dnsOff;
        if (dnsLen < 12) return;
        byte[] dns = new byte[dnsLen];
        System.arraycopy(p, dnsOff, dns, 0, dnsLen);
        byte[] srcIp = new byte[16];
        byte[] dstIp = new byte[16];
        System.arraycopy(p, 8, srcIp, 0, 16);
        System.arraycopy(p, 24, dstIp, 0, 16);
        processDns(dns, (responseDns) -> {
            byte[] out = buildIpv6Udp(dstIp, srcIp, 53, srcPort, responseDns);
            writeTun(out, gen);
        }, gen);
    }

    private interface DnsResponder {
        void respond(byte[] dnsResponse);
    }

    private void processDns(byte[] dns, DnsResponder responder, int gen) {
        // Paquete que no es consulta estándar: error rápido, no se
        // reenvía ni se registra (antes una "respuesta" metida al
        // túnel salía igual hacia el DNS de respaldo).
        if (!NetPolicy.isValidDnsQuery(dns)) {
            responder.respond(NetPolicy.buildErrorResponse(dns, 1));
            return;
        }
        boolean privateMode = Prefs.isPrivateBrowsing(this);
        if (privateMode && !dnsCache.isEmpty()) dnsCache.clear();
        // Nombres de red local no salen al DNS público (fuga de
        // nombres caseros): localhost responde local y el resto
        // de sufijos locales no existe fuera de la LAN.
        String earlyDomain = parseQuestionName(dns);
        if (earlyDomain != null && NetPolicy.isLocalName(earlyDomain)) {
            responder.respond(localNameResponse(dns, earlyDomain));
            return;
        }
        // Modo paso (lockdown en pausa/espera): reenviar sin filtrar,
        // sin registrar y sin caché. Internet primero.
        if (passthrough) {
            forwardAsync(dns, responder, gen, null, false);
            return;
        }
        String domain = parseQuestionName(dns);
        if (domain != null && blockList.isBlocked(domain)) {
            responder.respond(buildNxDomain(dns));
            // Privado: bloquea igual, pero no se guarda dominio ni
            // conteo (ni ahorro). El registro va fuera del hilo
            // lector y el widget se refresca con el debounce de Stats.
            if (!privateMode) {
                recordAsync(() -> {
                    QueryLog.record(this, domain, true);
                    Stats.recordBlocked(this, domain);
                });
            }
            return;
        }
        if (domain != null && !privateMode) {
            recordAsync(() -> {
                QueryLog.record(this, domain, false);
                try { Prefs.observeAllowed(this, domain); }
                catch (Throwable ignored) {}
            });
        }
        // Caché corta de respuestas buenas (nunca en privado).
        String cacheKey = null;
        if (domain != null && !privateMode) {
            int typeClass = parseQuestionTypeClass(dns);
            // DO/CD (DNSSEC) no se cachea: la respuesta depende de
            // esos flags. RD sí forma parte de la clave.
            boolean dnssecFlags = dns.length >= 4
                    && ((dns[3] & 0x10) != 0 || (dns[2] & 0x01) == 0);
            // Con OPT/additional (DO, ECS...) la respuesta depende
            // de opciones que la clave no captura: no cachear.
            if (dns.length >= 12 && u16(dns, 10) > 0) dnssecFlags = true;
            if (typeClass >= 0 && !dnssecFlags) {
                cacheKey = domain.toLowerCase(java.util.Locale.US)
                        + "|" + typeClass + "|" + (dns[2] & 0x01);
                CacheEntry hit = dnsCache.get(cacheKey);
                if (hit != null) {
                    long nowHit = System.currentTimeMillis();
                    if (hit.expiresAt > nowHit) {
                        byte[] out = hit.response.clone();
                        if (dns.length >= 2 && out.length >= 2) {
                            out[0] = dns[0];
                            out[1] = dns[1];
                        }
                        decrementTtls(out,
                                (nowHit - hit.storedAt) / 1000);
                        responder.respond(out);
                        return;
                    }
                    dnsCache.remove(cacheKey, hit);
                }
            }
        }
        forwardAsync(dns, responder, gen, cacheKey, !privateMode);
    }

    /** Respuesta local para localhost / nombres de LAN. */
    private static byte[] localNameResponse(byte[] dns, String domain) {
        int typeClass = parseQuestionTypeClass(dns);
        int type = typeClass < 0 ? 1 : typeClass >> 16;
        boolean localhost = domain.equals("localhost")
                || domain.endsWith(".localhost");
        if (!localhost || (type != 1 && type != 28)) {
            return buildNxDomain(dns);
        }
        byte[] question = NetPolicy.buildErrorResponse(dns, 0);
        int rdLen = type == 1 ? 4 : 16;
        byte[] out = new byte[question.length + 12 + rdLen];
        System.arraycopy(question, 0, out, 0, question.length);
        out[6] = 0; out[7] = 1; // ANCOUNT
        int pos = question.length;
        out[pos] = (byte) 0xC0; out[pos + 1] = 0x0C;
        out[pos + 2] = (byte) (type >> 8); out[pos + 3] = (byte) type;
        out[pos + 4] = 0; out[pos + 5] = 1; // IN
        out[pos + 8] = 0; out[pos + 9] = 60; // TTL 60
        out[pos + 10] = (byte) (rdLen >> 8);
        out[pos + 11] = (byte) rdLen;
        if (type == 1) out[pos + 12] = 127;
        if (type == 1) out[pos + 15] = 1;
        if (type == 28) out[pos + 27] = 1;
        return out;
    }

    private static void decrementTtls(byte[] resp, long ageSeconds) {
        if (ageSeconds <= 0 || resp == null || resp.length < 13) return;
        int pos = 12;
        while (pos < resp.length && resp[pos] != 0) {
            pos += (resp[pos] & 0xFF) + 1;
        }
        pos += 5;
        int answers = u16(resp, 6);
        for (int i = 0; i < answers && pos < resp.length; i++) {
            int nameEnd = pos;
            int len = resp[nameEnd] & 0xFF;
            if ((len & 0xC0) == 0xC0) nameEnd += 2;
            else {
                while (nameEnd < resp.length && resp[nameEnd] != 0) {
                    nameEnd += (resp[nameEnd] & 0xFF) + 1;
                }
                nameEnd++;
            }
            if (nameEnd + 10 > resp.length) return;
            long ttl = ((long) u16(resp, nameEnd + 4) << 16)
                    | u16(resp, nameEnd + 6);
            ttl = Math.max(0, ttl - ageSeconds);
            resp[nameEnd + 4] = (byte) (ttl >> 24);
            resp[nameEnd + 5] = (byte) (ttl >> 16);
            resp[nameEnd + 6] = (byte) (ttl >> 8);
            resp[nameEnd + 7] = (byte) ttl;
            pos = nameEnd + 10 + u16(resp, nameEnd + 8);
        }
    }

    /** Reenvía en un worker; nunca frena el hilo lector. */
    private void forwardAsync(byte[] dns, DnsResponder responder, int gen,
                              String cacheKey, boolean useCache) {
        // Sin red real no hay a quién preguntar: responder error rápido
        // en vez de dejar cada app esperando hasta agotar su timeout.
        if (!hasUnderlyingNetwork && !refreshUnderlyingNetwork()) {
            responder.respond(NetPolicy.buildErrorResponse(dns, 2));
            return;
        }
        ExecutorService w = workers;
        if (w == null || w.isShutdown()) {
            responder.respond(NetPolicy.buildErrorResponse(dns, 2));
            return;
        }
        java.util.List<Pending> myWaiting = null;
        // Coalescencia: la misma pregunta ya en vuelo espera la
        // misma respuesta (con su propio ID), sin gastar worker.
        if (useCache && cacheKey != null) {
            java.util.List<Pending> waiting = inFlight.get(cacheKey);
            if (waiting != null) {
                synchronized (waiting) {
                    if (inFlight.get(cacheKey) == waiting) {
                        // Tope por clave: inundar la misma consulta
                        // no acumula memoria sin cota; el exceso
                        // recibe SERVFAIL y la app reintenta.
                        if (waiting.size() >= 64) {
                            responder.respond(
                                    NetPolicy.buildErrorResponse(dns, 2));
                        } else {
                            waiting.add(new Pending(dns, responder, gen));
                        }
                        return;
                    }
                }
            }
            java.util.List<Pending> mine =
                    Collections.synchronizedList(new java.util.ArrayList<>());
            if (inFlight.putIfAbsent(cacheKey, mine) != null) {
                forwardAsync(dns, responder, gen, cacheKey, useCache);
                return;
            }
            myWaiting = mine;
        }
        final java.util.List<Pending> myWaitingFinal = myWaiting;
        try {
            w.execute(() -> {
                byte[] response = forwardDns(dns);
                // CNAME cloaking y rebinding: la respuesta se juzga,
                // no solo la pregunta.
                if (response != null && !passthrough) {
                    String qname = parseQuestionName(dns);
                    boolean dangerous = qname != null
                            && !NetPolicy.isLocalName(qname)
                            && NetPolicy.dnsAnswerHasPrivateIp(response);
                    if (!dangerous && qname != null
                            && !blockList.isUserAllowed(qname)
                            && !V3Policy.isProtectedDomain(qname)) {
                        for (String target
                                : NetPolicy.dnsAnswerCnameTargets(response)) {
                            if (NetPolicy.isLocalName(target)
                                    || blockList.isBlocked(target)) {
                                dangerous = true;
                                break;
                            }
                        }
                    }
                    if (dangerous) response = buildNxDomain(dns);
                }
                // Respuesta gigante: truncada (TC) en vez de paquete
                // corrupto que el cliente reintenta en bucle.
                if (response != null && response.length > 8000) {
                    byte[] truncated =
                            NetPolicy.buildErrorResponse(dns, 0);
                    if (truncated.length >= 3) truncated[2] |= 0x02;
                    response = truncated;
                }
                if (response != null) {
                    if (useCache && cacheKey != null
                            && gen == tunGeneration
                            && !Prefs.isPrivateBrowsing(this)
                            && isCacheable(response)) {
                        if (dnsCache.size() >= DNS_CACHE_MAX) {
                            long nowMs = System.currentTimeMillis();
                            dnsCache.entrySet().removeIf(
                                    e -> e.getValue().expiresAt <= nowMs);
                            if (dnsCache.size() >= DNS_CACHE_MAX) dnsCache.clear();
                        }
                        long ttlSec = NetPolicy.dnsMinTtlSeconds(response);
                        long cacheMs = ttlSec < 0 ? DNS_CACHE_MS
                                : Math.min(DNS_CACHE_MS, ttlSec * 1000);
                        if (cacheMs > 0) {
                            dnsCache.put(cacheKey, new CacheEntry(
                                    response.clone(),
                                    System.currentTimeMillis() + cacheMs));
                        }
                    }
                    if (!passthrough && !paused && !waitingForNetwork
                            && gen == tunGeneration) {
                        dnsFailureSince = 0;
                        healthRebuilt = false;
                    }
                } else if (hasUnderlyingNetwork && !passthrough && !paused
                        && !waitingForNetwork && gen == tunGeneration) {
                    // Tiempo sostenido sin éxito, no ráfaga de consultas:
                    // con señal débil unas cuantas fallas seguidas ya no
                    // apagan el bloqueador en automático.
                    long nowMs = System.currentTimeMillis();
                    if (dnsFailureSince == 0) dnsFailureSince = nowMs;
                    int action = NetPolicy.dnsHealthAction(
                            dnsFailureSince, nowMs, healthRebuilt, true);
                    if (action == 1) {
                        healthRebuilt = true;
                        healthRebuildInProgress = true;
                        handler.removeCallbacks(rebuildRunnable);
                        handler.post(rebuildRunnable);
                    } else if (action == 2) {
                        // Fail-open sin guardar apagado: suelta el túnel
                        // (o modo paso con lockdown) y vuelve solo.
                        handler.post(this::enterWaitingForNetwork);
                    }
                }
                java.util.List<Pending> waiting = null;
                if (cacheKey != null && myWaitingFinal != null
                        && inFlight.remove(cacheKey, myWaitingFinal)) {
                    waiting = myWaitingFinal;
                }
                if (active && gen == tunGeneration) {
                    // Fail-open: si ningún DNS respondió, error
                    // inmediato, nunca una consulta colgada.
                    responder.respond(response != null
                            ? response
                            : NetPolicy.buildErrorResponse(dns, 2));
                }
                if (waiting != null) {
                    synchronized (waiting) {
                        for (Pending pending : waiting) {
                            int action = NetPolicy.coalescedWaiterAction(
                                    pending.gen, gen, tunGeneration,
                                    active);
                            if (action == 2) continue;
                            if (action == 1) {
                                // Llegó ya en el túnel nuevo pero se
                                // unió a la lista vieja: SERVFAIL ya
                                // para que la app reintente, no tras
                                // agotar su propio timeout.
                                pending.responder.respond(
                                        NetPolicy.buildErrorResponse(
                                                pending.dns, 2));
                                continue;
                            }
                            if (response == null) {
                                pending.responder.respond(
                                        NetPolicy.buildErrorResponse(
                                                pending.dns, 2));
                            } else {
                                byte[] copy = response.clone();
                                if (pending.dns.length >= 2
                                        && copy.length >= 2) {
                                    copy[0] = pending.dns[0];
                                    copy[1] = pending.dns[1];
                                }
                                pending.responder.respond(copy);
                            }
                        }
                    }
                }
            });
        } catch (RejectedExecutionException ignored) {
            if (cacheKey != null && myWaitingFinal != null) {
                inFlight.remove(cacheKey, myWaitingFinal);
            }
            responder.respond(NetPolicy.buildErrorResponse(dns, 2));
        }
    }

    /** Solo respuestas buenas: sin error, con respuestas, sin truncar. */
    private static boolean isCacheable(byte[] resp) {
        return resp != null && resp.length >= 12
                && (resp[2] & 0x80) != 0          // es respuesta (QR)
                && (resp[2] & 0x02) == 0          // no truncada (TC)
                && (resp[3] & 0x0F) == 0          // rcode 0
                && u16(resp, 6) > 0;              // ANCOUNT > 0
    }

    /** Tipo+clase de la primera pregunta, o -1 si no parsea. */
    static int parseQuestionTypeClass(byte[] dns) {
        if (dns == null || dns.length < 13 || u16(dns, 4) < 1) return -1;
        int pos = 12;
        while (pos < dns.length) {
            int labelLen = dns[pos] & 0xFF;
            if (labelLen == 0) break;
            if ((labelLen & 0xC0) != 0) return -1;
            pos += 1 + labelLen;
        }
        if (pos + 5 > dns.length) return -1;
        return (u16(dns, pos + 1) << 16) | u16(dns, pos + 3);
    }

    private byte[] forwardDns(byte[] dns) {
        int wantId = dns.length >= 2 ? u16(dns, 0) : -1;
        // DNS cifrado (DoH) encendido por defecto: el proveedor no ve
        // los sitios buscados. Si falla, DNS normal al instante y se
        // deja de intentar DoH 5 minutos (fail-open, sin timeouts en
        // cada consulta): nunca sin internet.
        if (Prefs.dohOn(this) && V3Policy.dohRetryAllowed(
                lastDohFailureMs, System.currentTimeMillis())) {
            byte[] doh = forwardDoh(dns, wantId);
            if (doh != null && NetPolicy.dnsRcode(doh) != 2
                    && NetPolicy.dnsRcode(doh) != 5) {
                lastDohFailureMs = 0;
                return doh;
            }
            // SERVFAIL/REFUSED por DoH: respaldo solo para esta
            // consulta, sin degradar todo a DNS en claro 5 minutos.
            // Solo el fallo de transporte/TLS marca la ventana.
            if (doh == null) {
                lastDohFailureMs = System.currentTimeMillis();
            }
        }
        // Upstream sano primero y presupuesto total acotado: no se
        // gastan 4×900 ms en serie si uno responde; si el sano cayó,
        // los demás comparten un tope de ~2 s en total.
        long deadline = System.currentTimeMillis() + 2000;
        for (String upstream : orderedUpstreams()) {
            long remaining = deadline - System.currentTimeMillis();
            if (remaining < 200) break;
            DatagramSocket socket = null;
            try {
                socket = new DatagramSocket();
                if (!protect(socket)) continue;
                openSockets.add(socket);
                socket.setSoTimeout((int) Math.min(800, remaining));
                InetAddress addr = InetAddress.getByName(upstream);
                // Conectado: el sistema descarta respuestas de otro
                // origen/puerto (suplantación DNS desde la red local).
                socket.connect(addr, 53);
                socket.send(new DatagramPacket(dns, dns.length, addr, 53));
                long tryDeadline = System.currentTimeMillis()
                        + Math.min(800, remaining);
                while (System.currentTimeMillis() < tryDeadline) {
                    byte[] buf = new byte[8192];
                    DatagramPacket resp = new DatagramPacket(buf, buf.length);
                    socket.receive(resp);
                    if (resp.getLength() < 12) continue;
                    byte[] out = new byte[resp.getLength()];
                    System.arraycopy(buf, 0, out, 0, resp.getLength());
                    // Debe responder a ESTA pregunta (ID + nombre +
                    // tipo): si no, no entra ni a la caché.
                    if (!NetPolicy.dnsResponseMatchesQuery(dns, out)) {
                        continue;
                    }
                    // Respuesta truncada (TC): repetir por TCP, el cliente no puede
                    // hacer DNS/TCP contra el DNS falso porque solo interceptamos UDP.
                    if ((out[2] & 0x02) != 0) {
                        byte[] tcp = forwardDnsTcp(dns, upstream);
                        if (tcp != null) {
                            lastGoodUpstream = upstream;
                            return tcp;
                        }
                        continue;
                    }
                    // SERVFAIL/REFUSED de este upstream: probar el
                    // siguiente, no contar como éxito de salud.
                    int rcode = NetPolicy.dnsRcode(out);
                    if (rcode == 2 || rcode == 5) break;
                    lastGoodUpstream = upstream;
                    return out;
                }
            } catch (Exception ignored) {
                // probar el siguiente DNS
            } finally {
                if (socket != null) { openSockets.remove(socket); socket.close(); }
            }
        }
        return null;
    }

    /** DoH: la consulta viaja cifrada por HTTPS al servidor elegido. */
    private byte[] forwardDoh(byte[] dns, int wantId) {
        String url = V3Policy.dohUrl(Prefs.dnsIndex(this));
        if (url == null) return null;
        java.net.HttpURLConnection conn = null;
        try {
            conn = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(700);
            conn.setReadTimeout(900);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/dns-message");
            conn.setRequestProperty("Accept", "application/dns-message");
            try (java.io.OutputStream out = conn.getOutputStream()) {
                out.write(dns);
                out.flush();
            }
            if (conn.getResponseCode() != 200) return null;
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            try (java.io.InputStream in = conn.getInputStream()) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                    if (bos.size() > 65535) return null;
                }
            }
            byte[] resp = bos.toByteArray();
            return NetPolicy.dnsResponseMatchesQuery(dns, resp) ? resp : null;
        } catch (Exception ignored) {
            return null; // respaldo: DNS normal en forwardDns
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private byte[] forwardDnsTcp(byte[] dns, String upstream) {
        Socket socket = null;
        try {
            socket = new Socket();
            if (!protect(socket)) return null;
            socket.connect(new InetSocketAddress(upstream, 53), 2500);
            socket.setSoTimeout(900);
            java.io.OutputStream out = socket.getOutputStream();
            out.write((dns.length >> 8) & 0xFF);
            out.write(dns.length & 0xFF);
            out.write(dns);
            out.flush();
            java.io.InputStream in = socket.getInputStream();
            int hi = in.read(), lo = in.read();
            if (hi < 0 || lo < 0) return null;
            int len = (hi << 8) | lo;
            if (len < 12 || len > 65535) return null;
            byte[] resp = new byte[len];
            int off = 0;
            while (off < len) {
                int n = in.read(resp, off, len - off);
                if (n < 0) return null;
                off += n;
            }
            return NetPolicy.dnsResponseMatchesQuery(dns, resp)
                    ? resp : null;
        } catch (Exception ignored) {
            return null;
        } finally {
            if (socket != null) {
                try { socket.close(); } catch (IOException ignored) {}
            }
        }
    }

    // RST para TCP hacia DNS conocidos (DoH 443 / DNS-TCP 53): falla rápido y
    // la app cae al DNS del sistema, que sí pasa por el filtro.
    private void handleTcpRst4(byte[] p, int ihl, int gen) {
        if (p.length < ihl + 20) return;
        int srcPort = u16(p, ihl), dstPort = u16(p, ihl + 2);
        long seq = ((long) u16(p, ihl + 4) << 16) | u16(p, ihl + 6);
        int flags = p[ihl + 13] & 0xFF;
        int tcpHeaderLen = ((p[ihl + 12] >> 4) & 0xF) * 4;
        int payloadLen = Math.max(0,
                u16(p, 2) - ihl - Math.max(20, tcpHeaderLen));
        if ((flags & 0x04) != 0) return; // ya es RST
        byte[] srcIp = new byte[4], dstIp = new byte[4];
        System.arraycopy(p, 12, srcIp, 0, 4);
        System.arraycopy(p, 16, dstIp, 0, 4);
        byte[] out = new byte[40];
        out[0] = 0x45;
        put16(out, 2, 40);
        out[8] = 64;
        out[9] = 6;
        System.arraycopy(dstIp, 0, out, 12, 4);
        System.arraycopy(srcIp, 0, out, 16, 4);
        put16(out, 10, checksum(out, 0, 20));
        put16(out, 20, dstPort);
        put16(out, 22, srcPort);
        // SEQ en 24..27 = 0; ACK en 28..31 = seq + SYN + payload.
        long ack = seq + ((flags & 0x02) != 0 ? 1 : 0) + payloadLen;
        out[28] = (byte) (ack >> 24); out[29] = (byte) (ack >> 16);
        out[30] = (byte) (ack >> 8); out[31] = (byte) ack;
        out[32] = 0x50; // data offset 5
        out[33] = 0x14; // RST + ACK
        put16(out, 36, tcpChecksum4(dstIp, srcIp, out, 20, 20));
        writeTun(out, gen);
    }

    private void handleTcpRst6(byte[] p, int gen) {
        if (p.length < 60) return;
        int srcPort = u16(p, 40), dstPort = u16(p, 42);
        long seq = ((long) u16(p, 44) << 16) | u16(p, 46);
        int flags = p[53] & 0xFF;
        int tcpHeaderLen6 = ((p[52] >> 4) & 0xF) * 4;
        int payloadLen6 = Math.max(0,
                u16(p, 4) - Math.max(20, tcpHeaderLen6));
        if ((flags & 0x04) != 0) return;
        byte[] srcIp = new byte[16], dstIp = new byte[16];
        System.arraycopy(p, 8, srcIp, 0, 16);
        System.arraycopy(p, 24, dstIp, 0, 16);
        byte[] out = new byte[60];
        out[0] = 0x60;
        put16(out, 4, 20);
        out[6] = 6;
        out[7] = 64;
        System.arraycopy(dstIp, 0, out, 8, 16);
        System.arraycopy(srcIp, 0, out, 24, 16);
        put16(out, 40, dstPort);
        put16(out, 42, srcPort);
        long ack = seq + ((flags & 0x02) != 0 ? 1 : 0) + payloadLen6;
        out[48] = (byte) (ack >> 24); out[49] = (byte) (ack >> 16);
        out[50] = (byte) (ack >> 8); out[51] = (byte) ack;
        out[52] = 0x50;
        out[53] = 0x14;
        long sum = 0;
        for (int i = 0; i < 16; i += 2) sum += u16(dstIp, i) + u16(srcIp, i);
        sum += 20 + 6;
        for (int i = 40; i < 60; i += 2) sum += u16(out, i);
        while ((sum >> 16) != 0) sum = (sum & 0xFFFF) + (sum >> 16);
        put16(out, 56, (int) (~sum & 0xFFFF));
        writeTun(out, gen);
    }

    private static int tcpChecksum4(byte[] srcIp, byte[] dstIp, byte[] seg, int off, int len) {
        long sum = 0;
        for (int i = 0; i < 4; i += 2) sum += u16(srcIp, i) + u16(dstIp, i);
        sum += 6 + len;
        for (int i = off; i < off + len; i += 2) {
            int v = (seg[i] & 0xFF) << 8;
            if (i + 1 < off + len) v |= seg[i + 1] & 0xFF;
            sum += v;
        }
        while ((sum >> 16) != 0) sum = (sum & 0xFFFF) + (sum >> 16);
        return (int) (~sum & 0xFFFF);
    }

    private static String ipv4String(byte[] p, int off) {
        return (p[off] & 0xFF) + "." + (p[off + 1] & 0xFF) + "."
                + (p[off + 2] & 0xFF) + "." + (p[off + 3] & 0xFF);
    }

    private static String ipv6String(byte[] p, int off) {
        try {
            byte[] ip = new byte[16];
            System.arraycopy(p, off, ip, 0, 16);
            return InetAddress.getByAddress(ip).getHostAddress()
                    .toLowerCase(java.util.Locale.US);
        } catch (Exception e) {
            return "";
        }
    }

    private void writeTun(byte[] packet, int gen) {
        synchronized (writeLock) {
            // Re-chequear dentro del lock: entre el chequeo y la
            // captura del stream, una reconstrucción podía cambiar
            // el túnel y la respuesta vieja entraba al nuevo.
            if (gen != tunGeneration || !active) return;
            FileOutputStream out = tunOut;
            if (out == null) return;
            try {
                out.write(packet);
                out.flush();
            } catch (IOException ignored) {
            }
        }
    }

    // ---------- DNS ----------

    /** Lee el nombre de la primera pregunta DNS. Devuelve null si no
     *  parsea o si trae caracteres que un dominio real no trae
     *  (una app maliciosa podía meter |, =, comas o saltos y corromper
     *  Registro, candidatos y estadísticas; y nombres enormes). */
    static String parseQuestionName(byte[] dns) {
        if (dns == null || dns.length < 13) return null;
        int qd = u16(dns, 4);
        if (qd < 1) return null;
        StringBuilder sb = new StringBuilder();
        int pos = 12;
        while (pos < dns.length) {
            int labelLen = dns[pos] & 0xFF;
            if (labelLen == 0) break;
            if (labelLen > 63) return null; // compresión no válida en pregunta
            pos++;
            if (pos + labelLen > dns.length) return null;
            if (sb.length() > 0) sb.append('.');
            for (int i = 0; i < labelLen; i++) {
                int c = dns[pos + i] & 0xFF;
                boolean ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                        || (c >= '0' && c <= '9') || c == '-' || c == '_';
                if (!ok) return null;
                sb.append((char) c);
            }
            if (sb.length() > 253) return null;
            pos += labelLen;
        }
        if (pos >= dns.length || pos + 5 > dns.length) return null;
        return sb.length() == 0 ? null : sb.toString();
    }

    /** Respuesta NXDOMAIN conservando ID y pregunta original. */
    static byte[] buildNxDomain(byte[] query) {
        return NetPolicy.buildErrorResponse(query, 3);
    }

    // ---------- Construcción de paquetes ----------

    private static byte[] buildIpv4Udp(byte[] srcIp, byte[] dstIp, int srcPort, int dstPort, byte[] payload) {
        int udpLen = 8 + payload.length;
        int totalLen = 20 + udpLen;
        byte[] p = new byte[totalLen];
        p[0] = 0x45;
        put16(p, 2, totalLen);
        p[8] = 64;              // TTL
        p[9] = 17;              // UDP
        System.arraycopy(srcIp, 0, p, 12, 4);
        System.arraycopy(dstIp, 0, p, 16, 4);
        put16(p, 10, checksum(p, 0, 20));
        put16(p, 20, srcPort);
        put16(p, 22, dstPort);
        put16(p, 24, udpLen);
        put16(p, 26, 0);        // checksum UDP opcional en IPv4
        System.arraycopy(payload, 0, p, 28, payload.length);
        return p;
    }

    private static byte[] buildIpv6Udp(byte[] srcIp, byte[] dstIp, int srcPort, int dstPort, byte[] payload) {
        int udpLen = 8 + payload.length;
        byte[] p = new byte[40 + udpLen];
        p[0] = 0x60;
        put16(p, 4, udpLen);
        p[6] = 17;              // UDP
        p[7] = 64;              // hop limit
        System.arraycopy(srcIp, 0, p, 8, 16);
        System.arraycopy(dstIp, 0, p, 24, 16);
        put16(p, 40, srcPort);
        put16(p, 42, dstPort);
        put16(p, 44, udpLen);
        System.arraycopy(payload, 0, p, 48, payload.length);
        // Checksum UDP obligatorio en IPv6 (pseudo-header + UDP)
        long sum = 0;
        for (int i = 0; i < 16; i += 2) sum += u16(srcIp, i) + u16(dstIp, i);
        sum += udpLen + 17;
        for (int i = 40; i < p.length; i += 2) {
            int v = (p[i] & 0xFF) << 8;
            if (i + 1 < p.length) v |= p[i + 1] & 0xFF;
            sum += v;
        }
        while ((sum >> 16) != 0) sum = (sum & 0xFFFF) + (sum >> 16);
        int csum = (int) (~sum & 0xFFFF);
        if (csum == 0) csum = 0xFFFF;
        put16(p, 46, csum);
        return p;
    }

    private static int checksum(byte[] data, int off, int len) {
        long sum = 0;
        for (int i = off; i < off + len; i += 2) {
            int v = (data[i] & 0xFF) << 8;
            if (i + 1 < off + len) v |= data[i + 1] & 0xFF;
            sum += v;
        }
        while ((sum >> 16) != 0) sum = (sum & 0xFFFF) + (sum >> 16);
        return (int) (~sum & 0xFFFF);
    }

    private static int u16(byte[] b, int off) {
        return ((b[off] & 0xFF) << 8) | (b[off + 1] & 0xFF);
    }

    private static void put16(byte[] b, int off, int v) {
        b[off] = (byte) (v >> 8);
        b[off + 1] = (byte) v;
    }
}
