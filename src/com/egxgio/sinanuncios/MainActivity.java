package com.egxgio.sinanuncios;

import android.app.Activity;
import android.app.AppOpsManager;
import android.app.PictureInPictureParams;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.widget.GridLayout;
import android.util.Rational;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.ProgressBar;
import android.widget.Toast;
import android.net.Uri;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.GeolocationPermissions;
import android.webkit.PermissionRequest;
import android.webkit.SslErrorHandler;
import android.webkit.URLUtil;
import android.webkit.WebResourceError;
import android.webkit.WebStorage;
import android.webkit.WebViewDatabase;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.HttpAuthHandler;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ServiceWorkerClient;
import android.webkit.ServiceWorkerController;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

public class MainActivity extends Activity {
    private static final int REQ_VPN = 100;
    private static final int REQ_NOTIF = 101;
    private static final int REQ_VOICE = 102;
    private static final int REQ_FILE = 103;
    private static final int REQ_VAULT_AUTH = 104;

    private static final int GOLD = Color.parseColor("#D4AF37");
    private static final int GOLD_LIGHT = Color.parseColor("#F2D57E");
    private static final int GOLD_DARK = Color.parseColor("#A67C1A");
    // v4.2: superficies oscuras tipo app de tienda, suaves y con aire;
    // negro/dorado NavShield Pro, dorado solo como acento.
    private static final int BG = Color.parseColor("#0B0B0E");
    private static final int DARK_CARD = Color.parseColor("#1A1A1F");
    private static final int SURFACE_2 = Color.parseColor("#26262E");
    private static final int CARD_STROKE = Color.parseColor("#34343B");
    private static final int GRAY_TEXT = Color.parseColor("#B9B9C0");
    private static final int GOLD_SOFT = Color.parseColor("#3A2F10");
    private static final int GREEN = Color.parseColor("#57D977");
    private static final int AMBER = Color.parseColor("#FFB300");
    private static final int RED = Color.parseColor("#FF6B60");

    private Button toggleButton;
    private View toggleRing;
    private TextView toggleHint;
    private Button pauseButton;
    private LinearLayout statusChip;
    private View statusDot;
    private TextView statusText;
    private TextView todayText;
    private TextView totalText;
    private TextView savingsHomeText;
    private LinearLayout warnCard;
    private TextView warnText;
    private Button warnButton;
    private LinearLayout updateCard;
    private TextView updateText;
    private Button updateAppButton;
    private Button updateReleaseButton;
    private ProgressBar updateProgress;
    private TextView settingsUpdateText;
    private Button settingsUpdateButton;
    private Button settingsReleaseButton;
    private ProgressBar settingsUpdateProgress;
    private boolean updateDownloading = false;
    private boolean pendingUpdateAfterPermission = false;
    private String currentPageTitle = "";
    private LinearLayout batteryCard;
    private TextView batteryHint;
    private Button batteryButton;

    private ScrollView mainScroll;
    private LinearLayout homeSection;
    private LinearLayout browserSection;
    private boolean browserBuilt = false;
    private String lastTopBuilt = null;
    private String lastLogBuilt = null;
    private String lastListsBuilt = null;
    private View appHeader;
    private View appSubtitle;
    private LinearLayout logSection;
    private LinearLayout settingsSection;
    private Button tabHome;
    private Button tabBrowser;
    private Button tabLog;
    private Button tabSettings;
    // v4.0: pestañas de verdad. webView apunta siempre a la activa.
    private static final int MAX_BROWSER_TABS = 12;
    private static final class BrowserTab {
        WebView view;
        String title = "";
        // Bloqueados en esta pestaña/sitio actual (atómico: el
        // interceptador corre en otro hilo y no se pierden incrementos).
        final AtomicInteger blocked = new AtomicInteger(0);
        volatile String currentHost = null; // lo escribe UI, lo lee el interceptador
        String pendingUrl = null; // pestaña restaurada aún sin cargar
        String lastUrl = null; // última URL real (recuperar si muere el motor)
        int navGeneration = 0; // sube en cada navegación principal
        boolean errorPageShown = false;
        long lastHttpErrorToastMs = 0;
        // Cubo de tokens puentes JS: máx. 4 avisos/s por pestaña.
        long bridgeWindowStartMs = 0;
        int bridgeCountInWindow = 0;
        // v4.3 pestañas tarjeta: vista previa chica y logo del sitio.
        // En privado nunca se capturan ni se muestran.
        Bitmap thumb = null;
        Bitmap favicon = null;
        boolean atHome = false;
        // Nonce de puentes JS: solo lo conoce el script inyectado
        // en el frame principal; un iframe no puede suplantarlo.
        final String bridgeNonce = java.util.UUID.randomUUID()
                .toString().replace("-", "");
        // Orígenes visitados en incógnito (limpiar SW/cachés al salir).
        final java.util.Set<String> privateOrigins =
                new java.util.HashSet<>();
        boolean lastPageBlocked = false;
        volatile String userAllowedLocalHost = null;
    }
    private final List<BrowserTab> browserTabs = new ArrayList<>();
    private int activeTabIndex = 0;
    private FrameLayout webContainer;
    private Button tabsButtonTop;
    private Button tabsButtonBottom;
    private View customView;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private ValueCallback<Uri[]> fileChooserCallback;
    private WebView webView;
    private EditText urlInput;
    private TextView browserCountText;
    private TextView browserLockText;
    private TextView browserShieldText;
    private Button browserStarButton;
    private Button browserBackButton;
    private Button browserForwardButton;
    private ProgressBar browserProgress;
    // Bloqueados en la sesión del navegador (atómico, ver arriba).
    private final AtomicInteger browserBlocked = new AtomicInteger(0);
    private BrowserTab customViewTab = null;
    private int orientationBeforeFullscreen =
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
    private Uri cameraPhotoUri = null;
    private String lastCopiedPassword = null;
    private long lastUpdateCheckAttemptMs = 0;
    // true mientras el proceso sigue vivo en privado (p. ej. rotación):
    // distingue "proceso muerto en privado" de recrear la actividad.
    private static boolean privateSessionAliveInProcess = false;
    private AlertDialog addonsDialog;
    private boolean privateMode = false;
    private boolean downloadDialogShowing = false;
    private int faviconGeneration = 0;
    private final java.util.concurrent.Semaphore faviconSlots =
            new java.util.concurrent.Semaphore(4);
    private final java.util.List<AlertDialog> vaultChildDialogs =
            new ArrayList<>();
    private int currentTab = 0;
    // v4.3 video: estado que reporta la página (puente JS) y barras
    // que se esconden en pantalla flotante.
    private volatile boolean videoPlaying = false;
    private volatile int videoWidth = 0;
    private volatile int videoHeight = 0;
    // Rectángulo real del video en píxeles CSS y tamaño del viewport:
    // el origen de PiP debe ser el video, no todo el navegador alto
    // (eso dejaba la ventanita negra en la captura de Edgar).
    private volatile int videoRectLeft = 0;
    private volatile int videoRectTop = 0;
    private volatile int videoRectRight = 0;
    private volatile int videoRectBottom = 0;
    private volatile int videoViewportWidth = 0;
    private volatile int videoViewportHeight = 0;
    private volatile long lastVideoBridgeMs = 0;
    private long lastPermissionDialogMs = 0;
    private long lastGeolocationToastMs = 0;
    private final java.util.Set<String> deniedWebOrigins =
            new java.util.HashSet<>();
    private boolean voicePrivacyWarned = false;
    private boolean translatePrivacyWarned = false;
    private boolean updateCheckInFlight = false;
    private final java.util.Set<String> passwordWarnedHosts =
            new java.util.HashSet<>();
    private boolean passwordWarningShowing = false;
    private Runnable pendingVaultAction = null;
    private boolean vaultUnlocked = false;
    private long vaultUnlockedUntilMs = 0;
    private AlertDialog vaultDialog = null;
    private boolean lastDarkEffective = false;
    private boolean privateTransition = false;
    private boolean privateModeVoiceConfirmed = false;
    private volatile long lastChromePostMs = 0;
    private boolean focusResumeWanted = false;
    private volatile Boolean securityOnCache = null;
    private volatile long securityOnCacheMs = 0;
    private volatile long securityStampCheckedMs = 0;
    private volatile boolean securityReloadInFlight = false;
    private final java.util.Set<String> faviconInFlight =
            java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    private int backgroundResumeAttempts = 0;
    private final Runnable applyExcludedApps = () -> {
        if (AdBlockVpnService.running) {
            sendServiceAction(AdBlockVpnService.ACTION_RESTART);
        }
    };
    private boolean backgroundVideoActive = false;
    private boolean mediaServiceStarted = false;
    private MediaSession mediaSession = null;
    private AudioFocusRequest audioFocusRequest = null;
    private LinearLayout tabsBar;
    private LinearLayout browserTopBar;
    private LinearLayout browserBottomBar;

    private TextView statToday;
    private TextView savingsDataText;
    private TextView savingsTimeText;
    private LinearLayout undoCard;
    private TextView undoText;
    private Runnable undoAction;
    private TextView statWeek;
    private TextView statTotal;
    private LinearLayout topBox;
    private LinearLayout logBox;
    // v4.3 Registro limpio: detalle técnico oculto hasta abrirlo.
    private LinearLayout logDetailBox;
    private Button logDetailButton;
    private boolean logDetailOpen = false;
    private TextView logSummaryText;
    private EditText logSearch;

    private TextView listInfoText;
    private Button updateButton;
    private LinearLayout whitelistBox;
    private LinearLayout discoveredBox;
    private EditText whitelistInput;
    private LinearLayout dnsBox;
    private LinearLayout searchBox;
    private Switch autoStartSwitch;
    private LinearLayout appsBox;
    private boolean appsLoaded = false;

    private String lastUiState = "";
    private long lastReviveAttemptMs = 0;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresher = new Runnable() {
        @Override public void run() {
            try {
                boolean darkNow = Prefs.darkModeEffective(MainActivity.this);
                if (darkNow != lastDarkEffective) {
                    lastDarkEffective = darkNow;
                    applyAddonsToAllTabs();
                }
                refresh();
                // "Encendiendo…" nunca pegado: si el servicio no
                // levantó al primer intento, se reintenta cada 4 s
                // mientras la app esté abierta y siga deseado ON.
                long nowMs = System.currentTimeMillis();
                if (!AdBlockVpnService.running
                        && !AdBlockVpnService.paused
                        && Prefs.desiredState(MainActivity.this)
                                == NetPolicy.DESIRED_ON
                        && nowMs - lastReviveAttemptMs >= 4000) {
                    lastReviveAttemptMs = nowMs;
                    reviveBlockerIfNeeded();
                }
            } catch (Throwable ignored) {
                // Un refresco fallido nunca tumba la app.
            }
            handler.postDelayed(this, 1000);
        }
    };
    // Pausa transitoria (buffer, anuncio, cambio de video) no apaga
    // servicio ni WakeLock al instante.
    private final Runnable pendingVideoStop = () -> {
        if (!videoPlaying && !backgroundVideoActive) {
            stopMediaService();
            abandonAudioFocus();
            if (mediaSession != null) {
                try { mediaSession.setActive(false); } catch (Throwable ignored) {}
            }
            BrowserTab active = activeTab();
            if (active != null) {
                try {
                    active.view.evaluateJavascript(
                            BrowserAddons.backgroundPlayScript(false), null);
                } catch (Throwable ignored) {}
            }
            updatePipParams();
            updateMediaSession();
        }
    };
    // Con pantalla apagada, reintentar play desde la app unos
    // segundos: si MagicOS pausó el WebView pese al truco, esto lo
    // revive sin que Edgar tenga que volver a entrar.
    private final Runnable backgroundResume = new Runnable() {
        @Override public void run() {
            if (!backgroundVideoActive) return;
            BrowserTab active = activeTab();
            if (active != null) {
                try {
                    active.view.evaluateJavascript(
                            BrowserAddons.backgroundPlayScript(true)
                            + ";(function(){try{var vs=document"
                            + ".querySelectorAll('video');"
                            + "for(var i=0;i<vs.length;i++){var v=vs[i];"
                            + "if(v.paused&&!v.ended&&v.readyState>=2"
                            + "&&v.__navblokLastPlaying"
                            + "&&Date.now()-v.__navblokLastPlaying<180000){"
                            + "var p=v.play();"
                            + "if(p&&p.catch)p.catch(function(){});}}"
                            + "}catch(e){}})()", null);
                } catch (Throwable ignored) {}
            }
            if (++backgroundResumeAttempts < 20) {
                handler.postDelayed(this, 2000);
            }
        }
    };

    private boolean activityAlive() {
        return !isFinishing() && !isDestroyed();
    }

    /** Máx. 4 avisos/s por pestaña entre los dos puentes JS. */
    private boolean bridgeCallAllowed(BrowserTab tab) {
        if (tab == null) return false;
        long now = System.currentTimeMillis();
        synchronized (tab) {
            if (!VideoPolicy.bridgeCallAllowed(
                    tab.bridgeWindowStartMs, tab.bridgeCountInWindow, now)) {
                return false;
            }
            if (now - tab.bridgeWindowStartMs >= 1000) {
                tab.bridgeWindowStartMs = now;
                tab.bridgeCountInWindow = 1;
            } else {
                tab.bridgeCountInWindow++;
            }
            return true;
        }
    }

    /** Carga subiendo http público a https (cleartext solo local). */
    private void loadTabUrl(BrowserTab tab, String url) {
        if (tab == null || tab.view == null || url == null) return;
        String upgraded = NetPolicy.httpsUpgradeUrl(url);
        String target = upgraded != null ? upgraded : url;
        tab.navGeneration++;
        tab.errorPageShown = false;
        String targetHost = NetPolicy.browserHost(target);
        if (targetHost != null) {
            tab.lastUrl = target;
            // Carga pedida por la app/usuario: su LAN sí puede abrir.
            // Una redirección de página pública a la LAN, no.
            tab.userAllowedLocalHost = NetPolicy
                    .isPrivateOrLocalHost(targetHost) ? targetHost : null;
        }
        try { tab.view.loadUrl(target); } catch (Throwable ignored) {}
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Pantalla completa controlada por nosotros: sin esto, en algunos
        // HONOR el contenido queda bajo la barra de estado y el título se corta.
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            getWindow().setStatusBarColor(Color.BLACK);
            getWindow().setNavigationBarColor(Color.BLACK);
        }
        try { WebView.enableSlowWholeDocumentDraw(); }
        catch (Throwable ignored) {}
        // Arranque fail-safe (v4.3 vc36): las listas cargan en segundo
        // plano. Antes se cargaban aquí, en el hilo principal y antes
        // del primer frame, normalizando cientos de miles de dominios:
        // en el HONOR la app se quedaba en splash y se cerraba.
        BlockList.get().loadAsync(this, () -> runOnUiThread(() -> {
            lastUiState = "";
            try { refresh(); } catch (Throwable ignored) {}
        }));
        // v4.1 privado de verdad: si el proceso murió en modo privado,
        // el flag quedó en true. Antes de crear ningún WebView ni
        // mostrar nada se limpia la sesión que quedó y se apaga el flag.
        // Si solo se recreó la actividad (rotación), el proceso sigue
        // vivo y se sigue en privado sin borrar.
        boolean wasPrivate = false;
        try { wasPrivate = Prefs.isPrivateBrowsing(this); }
        catch (Throwable ignored) {}
        if (wasPrivate && !privateSessionAliveInProcess) {
            // Primero el directorio (antes de inicializar el WebView
            // con CookieManager/WebStorage), luego el resto.
            try { deleteWebViewDataDirs(); } catch (Throwable ignored) {}
            try { clearBrowserData(); } catch (Throwable ignored) {}
            try { Prefs.setPrivateBrowsing(this, false); }
            catch (Throwable ignored) {}
        } else if (!wasPrivate && Prefs.webViewCleanupPending(this)) {
            // Service workers/Cache Storage de incógnito o de
            // "Borrar datos" que el JS no alcanzó (otros orígenes):
            // borrar el directorio antes de crear WebViews.
            try { deleteWebViewDataDirs(); } catch (Throwable ignored) {}
            try { clearBrowserData(); } catch (Throwable ignored) {}
            try { Prefs.setWebViewCleanupPending(this, false); }
            catch (Throwable ignored) {}
        } else if (wasPrivate) {
            privateMode = true;
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
        try { lastUpdateCheckAttemptMs = Prefs.lastUpdateCheck(this); }
        catch (Throwable ignored) {}
        // Guardia de Service Workers antes de crear WebViews: sus
        // fetch no pasan por shouldInterceptRequest (ver método).
        installServiceWorkerGuard();
        // Si algo opcional truena al construir, la app abre igual con
        // una pantalla mínima en vez de cerrarse en el splash.
        try {
            setContentView(buildUi());
        } catch (Throwable t) {
            try { setContentView(buildFallbackUi()); }
            catch (Throwable ignored) {}
        }
        try { UpdateJobService.schedule(this); } catch (Throwable ignored) {}
        try {
            if (V3Policy.updateCheckDue(Prefs.lastUpdateCheck(this),
                    System.currentTimeMillis())) {
                checkAppUpdate(false);
            }
        } catch (Throwable ignored) {}
        try {
            if (!Prefs.welcomed(this)) showWelcome();
            else requestNotificationsIfNeeded();
        } catch (Throwable ignored) {}
        handleIncomingIntent(getIntent());
    }

    private void requestNotificationsIfNeeded() {
        try {
            if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(
                            "android.permission.POST_NOTIFICATIONS")
                            != PackageManager.PERMISSION_GRANTED) {
                if (Prefs.notifAsked(this)) return;
                // Marcar como pedido solo cuando el sistema responde:
                // si el proceso muere con el diálogo abierto, se
                // vuelve a pedir en la siguiente apertura.
                Toast.makeText(this, "El aviso permanente te deja "
                        + "pausar o apagar sin abrir la app",
                        Toast.LENGTH_LONG).show();
                requestPermissions(new String[]{
                        "android.permission.POST_NOTIFICATIONS"}, REQ_NOTIF);
            }
        } catch (Throwable ignored) {}
    }

    /** Pantalla mínima si la interfaz completa falló al abrir. */
    private View buildFallbackUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(24), dp(48), dp(24), dp(24));
        TextView title = text("NavShield Pro", 26, GOLD, true);
        root.addView(title);
        TextView msg = text("Algo falló al abrir, pero tu internet "
                + "sigue normal. Toca Reintentar.", 16, Color.WHITE, false);
        msg.setPadding(0, dp(16), 0, dp(24));
        root.addView(msg);
        Button retry = goldButton("Reintentar");
        retry.setOnClickListener(v -> recreate());
        root.addView(retry);
        return root;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIncomingIntent(intent);
    }

    /** Enlace abierto/compartido desde otra app: solo http/https
     *  con host real, en pestaña nueva. Esquemas raros nunca. */
    private void handleIncomingIntent(Intent intent) {
        try {
            if (intent == null) return;
            String raw = null;
            if (Intent.ACTION_VIEW.equals(intent.getAction())
                    && intent.getData() != null) {
                raw = intent.getData().toString();
            } else if (Intent.ACTION_SEND.equals(intent.getAction())) {
                CharSequence shared = intent.getCharSequenceExtra(
                        Intent.EXTRA_TEXT);
                if (shared != null) {
                    String text = shared.toString();
                    if (text.length() > 4000) {
                        text = text.substring(0, 4000);
                    }
                    for (String token : text.split("\\s+")) {
                        if (token.startsWith("http://")
                                || token.startsWith("https://")) {
                            raw = token;
                            break;
                        }
                    }
                    if (raw == null && !text.trim().isEmpty()) {
                        raw = text.trim();
                    }
                }
            }
            if (raw == null || raw.length() > 2000) return;
            String url = NetPolicy.normalizeBrowserInput(
                    raw, Prefs.searchIndex(this));
            if (url == null || NetPolicy.browserHost(url) == null) return;
            final String target = url;
            handler.postDelayed(() -> {
                try {
                    showTab(1);
                    if (newBrowserTab(target) == null) {
                        loadTabUrl(activeTab(), target);
                    }
                } catch (Throwable ignored) {}
            }, 300);
        } catch (Throwable ignored) {}
    }

    @Override
    public void onBackPressed() {
        try {
            if (customView != null) {
                hideCustomView();
                return;
            }
            if (currentTab == 1 && browserBack()) return;
        } catch (Throwable ignored) {}
        super.onBackPressed();
    }

    /** Atrás sin caer en about:blank vacío: a inicio. */
    private boolean browserBack() {
        if (webView == null) return false;
        try {
            String current = webView.getUrl();
            String previous = null;
            boolean can = webView.canGoBack();
            if (can) {
                android.webkit.WebBackForwardList list =
                        webView.copyBackForwardList();
                int idx = list == null ? -1 : list.getCurrentIndex();
                if (list != null && idx > 0
                        && list.getItemAtIndex(idx - 1) != null) {
                    previous = list.getItemAtIndex(idx - 1).getUrl();
                }
            }
            BrowserTab tabNow = activeTab();
            int action = BrowserHomePolicy.backAction(current, previous, can,
                    tabNow != null && tabNow.atHome);
            if (action == BrowserHomePolicy.BACK_GO_BACK) {
                webView.goBack();
                return true;
            }
            if (action == BrowserHomePolicy.BACK_HOME) {
                if (!BrowserHomePolicy.isInternalUrl(current) || can) {
                    loadBrowserHome();
                }
                return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    /** Recargar: en inicio recarga inicio, no about:blank. */
    private void reloadBrowser() {
        try {
            if (webView == null) return;
            if (BrowserHomePolicy.reloadIsHome(webView.getUrl())) {
                loadBrowserHome();
            } else {
                webView.reload();
            }
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Volvió a la app: se desarma el segundo plano. El servicio
        // sigue solo si el video sigue sonando (arrancó al sonar).
        boolean wasBackground = backgroundVideoActive;
        backgroundVideoActive = false;
        // En primer plano el foco de audio es del WebView: soltar
        // el nuestro para no pausarle el video.
        abandonAudioFocus();
        focusResumeWanted = false;
        handler.removeCallbacks(backgroundResume);
        MediaPlaybackService.setBackground(this, false);
        BrowserTab resumed = activeTab();
        if (resumed != null) {
            try {
                resumed.view.evaluateJavascript(
                        BrowserAddons.backgroundPlayScript(false), null);
            } catch (Throwable ignored) {}
        }
        if (!videoPlaying && !wasBackground) stopMediaService();
        if (!videoPlaying && wasBackground) {
            handler.removeCallbacks(pendingVideoStop);
            handler.postDelayed(pendingVideoStop, 2500);
        }
        EgxWidget.refresh(this);
        reviveBlockerIfNeeded();
        boolean darkNow = Prefs.darkModeEffective(this);
        if (darkNow != lastDarkEffective) {
            lastDarkEffective = darkNow;
            applyAddonsToAllTabs();
        }
        lastUiState = "";
        handler.removeCallbacks(refresher);
        handler.post(refresher);
        // Solo la pestaña activa se reanuda; las de fondo siguen
        // pausadas (onPause por WebView; pauseTimers es global y
        // pausaría también la activa, por eso no se usa).
        BrowserTab active = activeTab();
        if (active != null) {
            try { active.view.onResume(); } catch (Throwable ignored) {}
        }
        refreshUpdateCard();
        // v4.1: revisar actualización también al volver a primer plano
        // (con la app abierta), como máximo una vez por hora.
        long nowMs = System.currentTimeMillis();
        if (nowMs - lastUpdateCheckAttemptMs >= 60L * 60 * 1000) {
            checkAppUpdate(false);
        }
        // Volvió de dar el permiso de instalar: sigue solo, un toque basta.
        if (pendingUpdateAfterPermission && Build.VERSION.SDK_INT >= 26
                && getPackageManager().canRequestPackageInstalls()) {
            pendingUpdateAfterPermission = false;
            downloadAndInstallUpdate();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Bóveda: salir de la app la bloquea ya, no a los 2 minutos.
        vaultUnlocked = false;
        vaultUnlockedUntilMs = 0;
        if (vaultDialog != null && vaultDialog.isShowing()) {
            vaultDialog.dismiss();
        }
        for (AlertDialog d : new ArrayList<>(vaultChildDialogs)) {
            try { if (d.isShowing()) d.dismiss(); } catch (Throwable ignored) {}
        }
        vaultChildDialogs.clear();
        // Primero el video: armar segundo plano ANTES de guardar y
        // capturar. Antes esto iba al final de onPause y la página ya
        // había recibido el aviso de ocultarse y pausado (pantalla
        // apagada sin sonido en el HONOR de Edgar).
        BrowserTab active = activeTab();
        boolean inPip = Build.VERSION.SDK_INT >= 26
                && isInPictureInPictureMode();
        boolean keep = active != null
                && VideoPolicy.shouldKeepPlayingInBackground(
                        Prefs.addonBackgroundVideo(this), videoPlaying);
        if (keep) startBackgroundVideo(active);
        // Guardar contador y registro ya: si HONOR mata la app, nada
        // retrocede ni se pierde.
        Stats.flush(this);
        QueryLog.flush(this);
        if (!keep && !inPip) captureTabThumb(activeTab());
        saveTabsState();
        EgxWidget.refresh(this);
        handler.removeCallbacks(refresher);
        // La pestaña activa NO se pausa si sigue sonando: segundo
        // plano / pantalla apagada con servicio y aviso. Las demás sí.
        for (BrowserTab t : browserTabs) {
            if ((keep || inPip) && t == active) continue;
            try { t.view.onPause(); } catch (Throwable ignored) {}
        }
    }

    /** Puente JS: la página avisa si hay video sonando y su tamaño.
     *  Cada pestaña tiene el suyo: una pestaña de fondo (o un iframe
     *  de anuncios) no puede encender el servicio ni el flotante de
     *  la pestaña activa. Avisos repetidos se espacian. */
    public class VideoBridge {
        private final BrowserTab tab;
        VideoBridge(BrowserTab tab) { this.tab = tab; }
        @JavascriptInterface
        public void onVideoState(String nonce, boolean playing,
                                 boolean ended, int width, int height,
                                 int left, int top, int right, int bottom,
                                 int viewportWidth, int viewportHeight) {
            if (nonce == null || !nonce.equals(tab.bridgeNonce)) return;
            if (!bridgeCallAllowed(tab)) return;
            long now = System.currentTimeMillis();
            if (playing == videoPlaying
                    && now - lastVideoBridgeMs < 200) return;
            lastVideoBridgeMs = now;
            runOnUiThread(() -> {
                if (tab != activeTab()) return;
                boolean wasPlaying = videoPlaying;
                videoPlaying = playing;
                if (ended && !playing) {
                    // Terminó (también en fondo): no dejar servicio
                    // ni WakeLock hasta el tope de 4 horas.
                    backgroundVideoActive = false;
                    handler.removeCallbacks(pendingVideoStop);
                    handler.postDelayed(pendingVideoStop, 1500);
                }
                if (width >= 16 && width <= 7680) videoWidth = width;
                if (height >= 16 && height <= 7680) videoHeight = height;
                if (right > left && bottom > top
                        && viewportWidth > 0 && viewportHeight > 0
                        && viewportWidth <= 10000
                        && viewportHeight <= 10000) {
                    videoRectLeft = left;
                    videoRectTop = top;
                    videoRectRight = right;
                    videoRectBottom = bottom;
                    videoViewportWidth = viewportWidth;
                    videoViewportHeight = viewportHeight;
                }
                onVideoStateChanged(wasPlaying);
            });
        }
    }

    /** Puente JS de contraseña: no recibe el valor, solo el aviso. */
    public class SecurityBridge {
        private final BrowserTab tab;
        SecurityBridge(BrowserTab tab) { this.tab = tab; }
        @JavascriptInterface
        public void onPasswordField(String nonce) {
            if (nonce == null || !nonce.equals(tab.bridgeNonce)) return;
            if (!bridgeCallAllowed(tab)) return;
            runOnUiThread(() -> {
                if (tab == activeTab()) maybeWarnPasswordPage(tab);
            });
        }
    }

    private void maybeWarnPasswordPage(BrowserTab tab) {
        String host = null;
        try {
            if (tab == null || passwordWarningShowing || !activityAlive()) {
                return;
            }
            String url = tab.view == null ? null : tab.view.getUrl();
            host = NetPolicy.browserHost(url);
            if (host == null || passwordWarnedHosts.contains(host)) return;
            FeaturePolicy.Risk risk = FeaturePolicy.passwordRisk(url);
            if (!risk.warn()) return;
            passwordWarnedHosts.add(host);
            passwordWarningShowing = true;
            final String warnedHost = host;
            StringBuilder msg = new StringBuilder();
            msg.append("Antes de meter tu contraseña, revisa: ")
                    .append(host).append("\n\n");
            for (String reason : risk.reasons) {
                msg.append("• ").append(reason).append("\n");
            }
            msg.append("\nSi esperabas tu banco o una red social, mejor ")
                    .append("sal y entra desde su app oficial o escribiendo ")
                    .append("tú la dirección.");
            new AlertDialog.Builder(this)
                    .setTitle("Esta página podría ser falsa")
                    .setMessage(msg.toString())
                    .setNegativeButton("Seguir aquí", (d, w) ->
                            passwordWarningShowing = false)
                    .setPositiveButton("Salir de la página", (d, w) -> {
                        passwordWarningShowing = false;
                        if (!browserBack()) loadBrowserHome();
                    })
                    .setOnCancelListener(d ->
                            passwordWarningShowing = false)
                    .setOnDismissListener(d ->
                            passwordWarningShowing = false)
                    .show();
        } catch (Throwable ignored) {
            // Sin diálogo no queda el aviso trabado para siempre.
            passwordWarningShowing = false;
            if (host != null) passwordWarnedHosts.remove(host);
        }
    }

    /**
     * v4.3 corregido: en cuanto el video suena (app en primer plano)
     * se prepara todo: parámetros PiP con entrada automática, sesión
     * de medios, foco de audio y servicio en primer plano. Antes todo
     * se intentaba al salir/apagar la pantalla, cuando Android puede
     * negar el servicio y MagicOS pausa el WebView: por eso en el
     * HONOR de Edgar ni flotaba ni seguía sonando.
     */
    private void onVideoStateChanged(boolean wasPlaying) {
        boolean enabled = Prefs.addonBackgroundVideo(this);
        updatePipParams();
        updateMediaSession();
        // Solo transiciones play/pausa: avisos repetidos de tamaño
        // no rearrancan servicio ni tocan el foco de audio.
        if (!VideoPolicy.videoTransition(wasPlaying, videoPlaying)) {
            return;
        }
        if (VideoPolicy.shouldStartMediaService(enabled, videoPlaying)) {
            handler.removeCallbacks(pendingVideoStop);
            // NUNCA pedir foco de audio en primer plano: se lo
            // robaba al WebView y Chromium pausaba el video solo
            // (YouTube). El foco se pide solo al pasar a segundo
            // plano (startBackgroundVideo).
            if (!mediaServiceStarted) startMediaService();
            BrowserTab active = activeTab();
            if (active != null) {
                try {
                    active.view.evaluateJavascript(
                            BrowserAddons.backgroundPlayScript(true), null);
                } catch (Throwable ignored) {}
            }
        } else if (!videoPlaying) {
            if (backgroundVideoActive) {
                return;
            }
            handler.removeCallbacks(pendingVideoStop);
            handler.postDelayed(pendingVideoStop, 2500);
        }
    }

    /** Apaga todo el estado de video (cerrar pestaña, privado, etc.). */
    private void resetVideoState() {
        videoPlaying = false;
        videoWidth = 0;
        videoHeight = 0;
        videoRectLeft = videoRectTop = videoRectRight = videoRectBottom = 0;
        videoViewportWidth = videoViewportHeight = 0;
        backgroundVideoActive = false;
        handler.removeCallbacks(pendingVideoStop);
        handler.removeCallbacks(backgroundResume);
        stopMediaService();
        abandonAudioFocus();
        if (mediaSession != null) {
            try { mediaSession.setActive(false); } catch (Throwable ignored) {}
        }
        updatePipParams();
        updateMediaSession();
    }

    private void startMediaService() {
        if (mediaServiceStarted) return;
        MediaPlaybackService.onStopRequested = () -> runOnUiThread(() -> {
            // Desarmar ANTES de pausar: si no, la reanudación
            // automática volvería a darle play.
            backgroundVideoActive = false;
            handler.removeCallbacks(backgroundResume);
            handler.removeCallbacks(pendingVideoStop);
            BrowserTab active = activeTab();
            if (active != null) {
                try {
                    active.view.evaluateJavascript(
                            BrowserAddons.backgroundPlayScript(false)
                            + ";(function(){try{var vs=document"
                            + ".querySelectorAll('video');"
                            + "for(var i=0;i<vs.length;i++)vs[i].pause();"
                            + "}catch(e){}})()", null);
                } catch (Throwable ignored) {}
            }
            videoPlaying = false;
            stopMediaService();
            abandonAudioFocus();
            if (mediaSession != null) {
                try { mediaSession.setActive(false); }
                catch (Throwable ignored) {}
            }
            updatePipParams();
            updateMediaSession();
        });
        // En privado el aviso nunca dice qué video es.
        String title = privateMode ? "Video en segundo plano"
                : (currentPageTitle == null || currentPageTitle.isEmpty()
                        ? "Video en segundo plano" : currentPageTitle);
        MediaPlaybackService.sessionToken = mediaSessionToken();
        mediaServiceStarted = MediaPlaybackService.start(this, title);
    }

    private void stopMediaService() {
        if (!mediaServiceStarted && !backgroundVideoActive) {
            MediaPlaybackService.stop(this);
            return;
        }
        mediaServiceStarted = false;
        MediaPlaybackService.stop(this);
    }

    private void startBackgroundVideo(BrowserTab active) {
        backgroundVideoActive = true;
        try {
            active.view.evaluateJavascript(
                    BrowserAddons.backgroundPlayScript(true), null);
        } catch (Throwable ignored) {}
        // El servicio ya arrancó al sonar el video; esto solo lo
        // reafirma con el título actual por si algo lo detuvo.
        if (!mediaServiceStarted || !MediaPlaybackService.isRunning()) {
            mediaServiceStarted = false;
            startMediaService();
        }
        // Ahora sí, en segundo plano: foco de audio para seguir
        // sonando. En primer plano nunca (pausaba el WebView).
        boolean inPipNow = Build.VERSION.SDK_INT >= 26
                && isInPictureInPictureMode();
        if (!inPipNow && VideoPolicy.shouldRequestAudioFocus(
                Prefs.addonBackgroundVideo(this), videoPlaying, true)) {
            requestAudioFocus();
        }
        // WakeLock solo ahora que sí está en segundo plano.
        MediaPlaybackService.setBackground(this, true);
        backgroundResumeAttempts = 0;
        handler.removeCallbacks(backgroundResume);
        handler.postDelayed(backgroundResume, 700);
    }

    private void stopBackgroundVideo() {
        backgroundVideoActive = false;
        abandonAudioFocus();
        focusResumeWanted = false;
        handler.removeCallbacks(backgroundResume);
        MediaPlaybackService.setBackground(this, false);
        stopMediaService();
        BrowserTab active = activeTab();
        if (active != null) {
            try {
                active.view.evaluateJavascript(
                        BrowserAddons.backgroundPlayScript(false), null);
            } catch (Throwable ignored) {}
        }
    }

    // ---------- Sesión de medios y foco de audio ----------

    private MediaSession.Token mediaSessionToken() {
        ensureMediaSession();
        return mediaSession == null ? null : mediaSession.getSessionToken();
    }

    private void ensureMediaSession() {
        if (mediaSession != null) return;
        try {
            mediaSession = new MediaSession(this, "NavShieldProVideo");
            mediaSession.setCallback(new MediaSession.Callback() {
                @Override public void onPause() { pausePageVideo(); }
                @Override public void onStop() { pausePageVideo(); }
                @Override public void onPlay() {
                    BrowserTab active = activeTab();
                    if (active != null) {
                        try {
                            active.view.evaluateJavascript(
                                    "(function(){try{var v=document"
                                    + ".querySelector('video');"
                                    + "if(v)v.play();}catch(e){}})()",
                                    null);
                        } catch (Throwable ignored) {}
                    }
                }
            }, handler);
            mediaSession.setActive(videoPlaying || backgroundVideoActive);
        } catch (Throwable ignored) {
            mediaSession = null;
        }
    }

    private void pausePageVideo() {
        Runnable stop = MediaPlaybackService.onStopRequested;
        if (stop != null) {
            stop.run();
            return;
        }
        backgroundVideoActive = false;
        BrowserTab active = activeTab();
        if (active != null) {
            try {
                active.view.evaluateJavascript(
                        BrowserAddons.backgroundPlayScript(false)
                        + ";(function(){try{var vs=document"
                        + ".querySelectorAll('video');"
                        + "for(var i=0;i<vs.length;i++)vs[i].pause();"
                        + "}catch(e){}})()", null);
            } catch (Throwable ignored) {}
        }
        videoPlaying = false;
        stopMediaService();
    }

    private void updateMediaSession() {
        ensureMediaSession();
        if (mediaSession == null) return;
        try {
            mediaSession.setActive(videoPlaying || backgroundVideoActive);
            String title = privateMode ? "Video en segundo plano"
                    : (currentPageTitle == null
                            || currentPageTitle.isEmpty()
                            ? "Video en segundo plano" : currentPageTitle);
            mediaSession.setMetadata(new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST,
                            "NavShield Pro")
                    .build());
            mediaSession.setPlaybackState(new PlaybackState.Builder()
                    .setState(videoPlaying
                                    ? PlaybackState.STATE_PLAYING
                                    : PlaybackState.STATE_PAUSED,
                            PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                    .setActions(PlaybackState.ACTION_PLAY
                            | PlaybackState.ACTION_PAUSE
                            | PlaybackState.ACTION_STOP)
                    .build());
        } catch (Throwable ignored) {}
    }

    private void resumePageVideo() {
        BrowserTab active = activeTab();
        if (active == null || active.view == null) return;
        try {
            active.view.evaluateJavascript(
                    "(function(){try{var v=document"
                    + ".querySelector('video');"
                    + "if(v&&v.paused&&!v.ended){var p=v.play();"
                    + "if(p&&p.catch)p.catch(function(){});}}catch(e){}})()",
                    null);
        } catch (Throwable ignored) {}
    }

    private void requestAudioFocus() {
        try {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (am == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                if (audioFocusRequest == null) {
                    audioFocusRequest = new AudioFocusRequest.Builder(
                            AudioManager.AUDIOFOCUS_GAIN)
                            .setAudioAttributes(new AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(
                                            AudioAttributes.CONTENT_TYPE_MOVIE)
                                    .build())
                            .setOnAudioFocusChangeListener(change -> {
                                boolean was = videoPlaying
                                        || backgroundVideoActive
                                        || focusResumeWanted;
                                int action = VideoPolicy.audioFocusAction(
                                        change, was);
                                if (action == VideoPolicy.FOCUS_PAUSE) {
                                    focusResumeWanted = false;
                                    runOnUiThread(this::pausePageVideo);
                                } else if (action
                                        == VideoPolicy.FOCUS_REMEMBER) {
                                    // Pérdida transitoria corta: no
                                    // pausar por nuestra mano; si el
                                    // sistema pausó, al volver el
                                    // foco se reanuda.
                                    focusResumeWanted = true;
                                } else if (action
                                        == VideoPolicy.FOCUS_RESUME) {
                                    focusResumeWanted = false;
                                    runOnUiThread(this::resumePageVideo);
                                }
                            }, handler)
                            .build();
                }
                am.requestAudioFocus(audioFocusRequest);
            } else {
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC,
                        AudioManager.AUDIOFOCUS_GAIN);
            }
        } catch (Throwable ignored) {}
    }

    private void abandonAudioFocus() {
        try {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (am == null) return;
            if (Build.VERSION.SDK_INT >= 26 && audioFocusRequest != null) {
                am.abandonAudioFocusRequest(audioFocusRequest);
            } else if (Build.VERSION.SDK_INT < 26) {
                am.abandonAudioFocus(null);
            }
        } catch (Throwable ignored) {}
    }

    // ---------- Pantalla flotante (PiP) ----------

    /** ¿El teléfono permite pantalla flotante a NavShield Pro? */
    private boolean pipAllowed() {
        if (Build.VERSION.SDK_INT < 26) return false;
        try {
            AppOpsManager ops = (AppOpsManager)
                    getSystemService(APP_OPS_SERVICE);
            if (ops == null) return true;
            int mode = ops.checkOpNoThrow(
                    AppOpsManager.OPSTR_PICTURE_IN_PICTURE,
                    android.os.Process.myUid(), getPackageName());
            // DEFAULT también permite en muchos teléfonos; solo el
            // apagado explícito del usuario es IGNORED.
            return mode != AppOpsManager.MODE_IGNORED;
        } catch (Exception e) {
            return true;
        }
    }

    /** Guía simple al ajuste de pantalla flotante del teléfono. */
    private void showPipPermissionGuide() {
        new AlertDialog.Builder(this)
                .setTitle("Falta un permiso del teléfono")
                .setMessage("Tu teléfono tiene apagada la pantalla "
                        + "flotante para NavShield Pro. Toca Abrir "
                        + "ajuste, enciende «Permitir pantalla en "
                        + "imagen» (o «Pantalla flotante») y vuelve: "
                        + "el video flotará al salir de la app.")
                .setPositiveButton("Abrir ajuste", (d, w) -> {
                    try {
                        Intent intent = new Intent(
                                "android.settings.PICTURE_IN_PICTURE_SETTINGS");
                        intent.setData(Uri.parse(
                                "package:" + getPackageName()));
                        startActivity(intent);
                    } catch (Exception e) {
                        try {
                            Intent fallback = new Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                            fallback.setData(Uri.parse(
                                    "package:" + getPackageName()));
                            startActivity(fallback);
                        } catch (Throwable ignored) {
                            Toast.makeText(this, "Busca NavShield Pro en "
                                    + "Ajustes, Apps, y enciende la "
                                    + "pantalla flotante",
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                })
                .setNegativeButton("Ahora no", null)
                .show();
    }

    private PictureInPictureParams buildPipParams(boolean autoEnter) {
        int aspectW = videoWidth;
        int aspectH = videoHeight;
        if (videoRectRight > videoRectLeft
                && videoRectBottom > videoRectTop) {
            aspectW = videoRectRight - videoRectLeft;
            aspectH = videoRectBottom - videoRectTop;
        }
        int[] parts = VideoPolicy.pipAspectParts(aspectW, aspectH);
        PictureInPictureParams.Builder builder =
                new PictureInPictureParams.Builder()
                        .setAspectRatio(new Rational(parts[0], parts[1]));
        if (Build.VERSION.SDK_INT >= 31) {
            builder.setAutoEnterEnabled(autoEnter);
            builder.setSeamlessResizeEnabled(true);
        }
        // Rectángulo de origen = el VIDEO en pantalla, convertido de
        // píxeles CSS a píxeles reales del WebView. Antes era todo el
        // contenedor alto del navegador y la ventanita salía negra.
        try {
            BrowserTab active = activeTab();
            if (active != null && active.view.getWidth() > 0
                    && active.view.getHeight() > 0
                    && videoViewportWidth > 0
                    && videoViewportHeight > 0
                    && videoRectRight > videoRectLeft
                    && videoRectBottom > videoRectTop) {
                int[] loc = new int[2];
                active.view.getLocationOnScreen(loc);
                float sx = active.view.getWidth()
                        / (float) videoViewportWidth;
                float sy = active.view.getHeight()
                        / (float) videoViewportHeight;
                Rect rect = new Rect(
                        loc[0] + Math.round(videoRectLeft * sx),
                        loc[1] + Math.round(videoRectTop * sy),
                        loc[0] + Math.round(videoRectRight * sx),
                        loc[1] + Math.round(videoRectBottom * sy));
                Rect bounds = new Rect(loc[0], loc[1],
                        loc[0] + active.view.getWidth(),
                        loc[1] + active.view.getHeight());
                if (rect.intersect(bounds) && rect.width() >= 40
                        && rect.height() >= 40) {
                    builder.setSourceRectHint(rect);
                }
            }
        } catch (Throwable ignored) {}
        return builder.build();
    }

    /** Deja PiP listo (o apagado) según video, pestaña y permiso. */
    private void updatePipParams() {
        if (Build.VERSION.SDK_INT < 26) return;
        try {
            boolean auto = VideoPolicy.shouldAutoEnterPip(
                    Prefs.addonBackgroundVideo(this), currentTab == 1,
                    videoPlaying, Build.VERSION.SDK_INT, pipAllowed());
            setPictureInPictureParams(buildPipParams(auto));
        } catch (Throwable ignored) {}
    }

    /**
     * Al salir con Home/recientes: en Android 12+ entra solo el
     * sistema (auto-enter ya preparado); antes, a mano aquí.
     */
    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (Build.VERSION.SDK_INT >= 31) return;
        if (VideoPolicy.shouldEnterPip(
                Prefs.addonBackgroundVideo(this), currentTab == 1,
                videoPlaying, Build.VERSION.SDK_INT) && pipAllowed()) {
            enterVideoPip();
        }
    }

    private boolean enterVideoPip() {
        if (Build.VERSION.SDK_INT < 26) return false;
        if (!pipAllowed()) {
            showPipPermissionGuide();
            return true; // ya se guió al usuario; no es un error seco
        }
        try {
            // A mano desde el menú entra aunque la detección de video
            // haya fallado: el usuario lo pidió explícitamente.
            BrowserTab active = activeTab();
            if (active != null) {
                try {
                    active.view.evaluateJavascript(
                            BrowserAddons.pipModeScript(true), null);
                } catch (Throwable ignored) {}
            }
            boolean entered =
                    enterPictureInPictureMode(buildPipParams(false));
            if (!entered && active != null) {
                try {
                    active.view.evaluateJavascript(
                            BrowserAddons.pipModeScript(false), null);
                } catch (Throwable ignored) {}
            }
            return entered;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean inPip,
            android.content.res.Configuration newConfig) {
        super.onPictureInPictureModeChanged(inPip, newConfig);
        // En flotante solo se ve el video: fuera barras y pestañas,
        // sin rellenos de barra de estado y con la página recortada
        // al video por CSS (pipModeScript).
        int vis = inPip ? View.GONE : View.VISIBLE;
        if (browserTopBar != null) browserTopBar.setVisibility(vis);
        if (browserBottomBar != null) browserBottomBar.setVisibility(vis);
        if (tabsBar != null) tabsBar.setVisibility(vis);
        if (mainScroll != null && inPip) mainScroll.setVisibility(View.GONE);
        if (browserSection != null) {
            browserSection.setVisibility(View.VISIBLE);
            if (inPip) browserSection.setPadding(0, 0, 0, 0);
            else browserSection.requestApplyInsets();
        }
        if (browserProgress != null && inPip) {
            browserProgress.setVisibility(View.GONE);
        }
        BrowserTab active = activeTab();
        if (active != null) {
            try { active.view.onResume(); } catch (Throwable ignored) {}
            active.view.setBackgroundColor(Color.BLACK);
            if (inPip) {
                // En flotante se ve: no hace falta truco de fondo
                // hasta que se apague la pantalla (onPause lo arma).
                backgroundVideoActive = false;
                handler.removeCallbacks(backgroundResume);
                MediaPlaybackService.setBackground(this, false);
                try {
                    active.view.evaluateJavascript(
                            BrowserAddons.pipModeScript(true), null);
                } catch (Throwable ignored) {}
                // El reproductor puede reemplazar el <video> al
                // cambiar de tamaño: remarcar dos veces.
                handler.postDelayed(() -> {
                    try {
                        active.view.evaluateJavascript(
                                BrowserAddons.pipModeScript(true), null);
                    } catch (Throwable ignored) {}
                }, 350);
                handler.postDelayed(() -> {
                    try {
                        active.view.evaluateJavascript(
                                BrowserAddons.pipModeScript(true), null);
                    } catch (Throwable ignored) {}
                }, 1100);
            } else {
                try {
                    active.view.evaluateJavascript(
                            BrowserAddons.pipModeScript(false), null);
                } catch (Throwable ignored) {}
                if (currentTab != 1 && mainScroll != null) {
                    mainScroll.setVisibility(View.VISIBLE);
                    browserSection.setVisibility(View.GONE);
                }
            }
        }
        if (!inPip) updatePipParams();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        // Memoria baja: soltar logos/miniaturas antes de que el
        // sistema mate el proceso entero (con el túnel dentro).
        try {
            if (level >= TRIM_MEMORY_RUNNING_LOW) {
                clearFaviconCache();
                for (BrowserTab t : browserTabs) {
                    if (t != null && t.thumb != null
                            && browserTabs.indexOf(t) != activeTabIndex) {
                        // Sin recycle(): la tarjeta de pestañas
                        // puede estar mostrándola.
                        t.thumb = null;
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onDestroy() {
        try { handler.removeCallbacksAndMessages(null); }
        catch (Throwable ignored) {}
        try { hideCustomView(); } catch (Throwable ignored) {}
        if (fileChooserCallback != null) {
            try { fileChooserCallback.onReceiveValue(null); }
            catch (Throwable ignored) {}
            fileChooserCallback = null;
        }
        cameraPhotoUri = null;
        // Contraseña copiada: si la actividad muere antes de los
        // 60 s, limpiarla aquí y no dejarla en el portapapeles.
        try {
            if (lastCopiedPassword != null) {
                android.content.ClipboardManager cm =
                        (android.content.ClipboardManager)
                                getSystemService(CLIPBOARD_SERVICE);
                if (cm != null && cm.hasPrimaryClip()
                        && cm.getPrimaryClip() != null
                        && cm.getPrimaryClip().getItemCount() > 0
                        && lastCopiedPassword.equals(String.valueOf(
                                cm.getPrimaryClip().getItemAt(0)
                                        .coerceToText(this)))) {
                    cm.setPrimaryClip(android.content.ClipData
                            .newPlainText("", ""));
                }
                lastCopiedPassword = null;
            }
        } catch (Throwable ignored) {}
        // Salir de la app en modo privado: no queda rastro en el navegador.
        // En rotación (configuración) no se borra: la sesión sigue.
        try {
            if (NetPolicy.clearBrowserDataOnExit(privateMode)
                    && !isChangingConfigurations()) {
                clearServiceWorkersViaJs();
                clearBrowserData();
                Prefs.setPrivateBrowsing(this, false);
                Prefs.setWebViewCleanupPending(this, true);
                privateSessionAliveInProcess = false;
                getWindow().clearFlags(
                        WindowManager.LayoutParams.FLAG_SECURE);
            }
        } catch (Throwable ignored) {}
        try { stopMediaService(); } catch (Throwable ignored) {}
        abandonAudioFocus();
        if (mediaSession != null) {
            try {
                mediaSession.setActive(false);
                mediaSession.release();
            } catch (Throwable ignored) {}
            mediaSession = null;
        }
        // Estáticos del servicio de medios fuera: sin fugas a la
        // actividad muerta ni título de video retenido.
        MediaPlaybackService.onStopRequested = null;
        MediaPlaybackService.sessionToken = null;
        securityHosts = null;
        securityHostsStamp = -1;
        securityOnCache = null;
        deniedWebOrigins.clear();
        passwordWarnedHosts.clear();
        passwordWarningShowing = false;
        clearFaviconCache();
        if (vaultDialog != null) {
            try { vaultDialog.dismiss(); } catch (Throwable ignored) {}
            vaultDialog = null;
        }
        if (addonsDialog != null) {
            try { addonsDialog.dismiss(); } catch (Throwable ignored) {}
            addonsDialog = null;
        }
        destroyAllTabs();
        webView = null;
        browserBuilt = false;
        super.onDestroy();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private TextView text(String s, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        // Tipografía de tienda: medium para títulos, regular para texto,
        // cifras tabulares para que los números no bailen.
        t.setTypeface(Typeface.create(
                bold ? "sans-serif-medium" : "sans-serif",
                bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setLetterSpacing(0.01f);
        t.setFontFeatureSettings("tnum");
        return t;
    }

    /** Ícono propio (vector por código) a la izquierda de un texto/botón. */
    private void setLeftIcon(TextView t, String kind, int color, int sizeDp) {
        t.setCompoundDrawables(Icons.icon(this, kind, color, sizeDp),
                null, null, null);
        t.setCompoundDrawablePadding(dp(8));
    }

    /** Ícono propio arriba del texto (pestañas y accesos rápidos). */
    private void setTopIcon(TextView t, String kind, int color, int sizeDp) {
        t.setCompoundDrawables(null,
                Icons.icon(this, kind, color, sizeDp), null, null);
        t.setCompoundDrawablePadding(dp(3));
    }

    /** Fondo redondeado reutilizable para tarjetas, chips y campos. */
    private GradientDrawable rounded(int fill, int radiusDp, int stroke, int strokeDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fill);
        bg.setCornerRadius(dp(radiusDp));
        if (strokeDp > 0) bg.setStroke(dp(strokeDp), stroke);
        return bg;
    }

    /** Fondo de tarjeta v4.2: degradado oscuro suave, esquinas grandes. */
    private GradientDrawable cardBackground() {
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{Color.parseColor("#202027"),
                        Color.parseColor("#141418")});
        bg.setCornerRadius(dp(28));
        bg.setStroke(dp(1), CARD_STROKE);
        return bg;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(20), dp(20), dp(20), dp(20));
        c.setBackground(cardBackground());
        // Sin elevación: la sombra se dibujaba sobre la tarjeta
        // vecina al desplazar y se veía encimado.
        c.setElevation(0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14);
        c.setLayoutParams(lp);
        return c;
    }

    /** Encabezado de tarjeta: ícono propio en círculo dorado + título. */
    private View cardTitle(String kind, String title) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(rounded(GOLD_SOFT, 999, Color.TRANSPARENT, 0));
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(Icons.icon(this, kind, GOLD_LIGHT, 22));
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(
                dp(22), dp(22), Gravity.CENTER);
        badge.addView(icon, iconLp);
        row.addView(badge, new LinearLayout.LayoutParams(dp(40), dp(40)));
        TextView t = text(title, 17, Color.WHITE, true);
        t.setPadding(dp(12), 0, 0, 0);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(t, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    /**
     * Tarjeta desplegable cerrada (Ajustes limpio, pedido de Edgar):
     * a la vista solo título + resumen corto + flecha; el contenido
     * se abre al tocar. Nada de listas largas a la vista.
     */
    private void makeCollapsible(LinearLayout card, String summary,
                                 Runnable onFirstOpen) {
        if (card.getChildCount() < 2) return;
        View title = card.getChildAt(0);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setVisibility(View.GONE);
        while (card.getChildCount() > 1) {
            View child = card.getChildAt(1);
            card.removeViewAt(1);
            body.addView(child);
        }
        TextView summaryText = hint(summary);
        ImageView chevron = new ImageView(this);
        chevron.setImageDrawable(Icons.icon(this, "chevronDown",
                GOLD_LIGHT, 22));
        chevron.setContentDescription("Abrir sección");
        if (title instanceof LinearLayout) {
            ((LinearLayout) title).addView(chevron,
                    new LinearLayout.LayoutParams(dp(28), dp(28)));
        }
        card.addView(summaryText);
        card.addView(body);
        final boolean[] open = {false};
        final boolean[] openedOnce = {false};
        View.OnClickListener toggle = v -> {
            open[0] = !open[0];
            body.setVisibility(open[0] ? View.VISIBLE : View.GONE);
            summaryText.setVisibility(open[0] ? View.GONE : View.VISIBLE);
            chevron.setImageDrawable(Icons.icon(this,
                    open[0] ? "chevronUp" : "chevronDown", GOLD_LIGHT, 22));
            chevron.setContentDescription(
                    open[0] ? "Cerrar sección" : "Abrir sección");
            title.setContentDescription(summary
                    + (open[0] ? ". Toca para cerrar"
                            : ". Toca para abrir"));
            if (open[0] && !openedOnce[0]) {
                openedOnce[0] = true;
                if (onFirstOpen != null) onFirstOpen.run();
            }
        };
        title.setOnClickListener(toggle);
        summaryText.setOnClickListener(toggle);
        title.setMinimumHeight(dp(52));
        title.setFocusable(true);
        title.setContentDescription(summary + ". Toca para abrir");
    }

    private void makeCollapsible(LinearLayout card, String summary) {
        makeCollapsible(card, summary, null);
    }

    /** Título grande de sección, como en las apps de tienda. */
    private View screenTitle(String title, String subtitle) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(4), dp(22), dp(4), dp(2));
        box.addView(text(title, 24, Color.WHITE, true));
        TextView sub = text(subtitle, 13, GRAY_TEXT, false);
        sub.setMaxLines(2);
        sub.setEllipsize(TextUtils.TruncateAt.END);
        sub.setLineSpacing(dp(2), 1.0f);
        sub.setPadding(0, dp(3), 0, 0);
        box.addView(sub);
        return box;
    }

    private TextView hint(String s) {
        TextView t = text(s, 14, GRAY_TEXT, false);
        t.setPadding(0, dp(6), 0, 0);
        t.setLineSpacing(dp(4), 1.08f);
        return t;
    }

    private void styleInput(EditText input) {
        input.setHintTextColor(Color.parseColor("#8E8E8E"));
        input.setTextColor(Color.WHITE);
        input.setTextSize(15);
        input.setSingleLine(true);
        input.setMinHeight(dp(56));
        input.setPadding(dp(20), dp(10), dp(20), dp(10));
        input.setBackground(rounded(SURFACE_2, 999, CARD_STROKE, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        input.setLayoutParams(lp);
    }

    private void styleSwitch(Switch sw) {
        int[][] states = {{android.R.attr.state_checked}, {}};
        sw.setThumbTintList(new ColorStateList(states,
                new int[]{GOLD, Color.parseColor("#9E9E9E")}));
        sw.setTrackTintList(new ColorStateList(states,
                new int[]{Color.parseColor("#6B5716"), Color.parseColor("#3A3A3A")}));
        sw.setMinHeight(dp(52));
    }

    private Button goldButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(16);
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(GOLD_LIGHT);
        b.setMinHeight(dp(52));
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        b.setSingleLine(true);
        fitButtonText(b, 12, 16);
        GradientDrawable bg = rounded(SURFACE_2, 999, CARD_STROKE, 1);
        GradientDrawable mask = rounded(Color.WHITE, 999, Color.WHITE, 0);
        b.setBackground(new RippleDrawable(
                ColorStateList.valueOf(Color.parseColor("#55D4AF37")), bg, mask));
        b.setStateListAnimator(null);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        b.setLayoutParams(lp);
        return b;
    }

    /**
     * v4.2.1: el texto de un botón nunca se parte a mitad de palabra
     * ("Navegad/or"): sin ancho mínimo ni relleno grande de Button,
     * y la letra se achica sola hasta caber en su línea.
     */
    private void fitButtonText(Button b, int minSp, int maxSp) {
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setIncludeFontPadding(false);
        b.setEllipsize(null);
        b.setAutoSizeTextTypeUniformWithConfiguration(
                minSp, maxSp, 1, TypedValue.COMPLEX_UNIT_SP);
    }

    /** Texto de una línea que se achica solo: nada partido ni cortado
     *  con fuente grande o pantallas angostas. */
    private void fitSingleLineText(TextView t, int minSp, int maxSp) {
        t.setSingleLine(true);
        t.setEllipsize(null);
        t.setIncludeFontPadding(false);
        t.setAutoSizeTextTypeUniformWithConfiguration(
                minSp, maxSp, 1, TypedValue.COMPLEX_UNIT_SP);
    }

    private String fmt(int n) {
        return String.format(Locale.US, "%,d", n);
    }

    /** Número completo en una línea (v3.9). Sin elipsis y sin depender
     *  del autoSize: el tamaño se elige por la longitud del texto
     *  (NumberFit), así 15,764 y 100,000+ se ven enteros siempre.
     *  El autoSize con ancho wrap_content ponía "15,7…" en el HONOR. */
    private void autoSizeNumber(TextView t, int minSp, int maxSp) {
        t.setSingleLine(true);
        t.setEllipsize(null);
        t.setIncludeFontPadding(false);
        t.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    /** Pone un número con el tamaño que cabe completo en su caja. */
    private void setStatNumber(TextView t, int value) {
        if (t == null) return;
        String txt = fmt(value);
        t.setTextSize(NumberFit.scaledForFontScale(
                NumberFit.statTextSizeSp(txt.length()),
                getResources().getConfiguration().fontScale));
        t.setText(txt);
    }

    private void setHeroNumber(TextView t, int value) {
        if (t == null) return;
        String txt = fmt(value);
        t.setTextSize(NumberFit.scaledForFontScale(
                NumberFit.heroTextSizeSp(txt.length()),
                getResources().getConfiguration().fontScale));
        t.setText(txt);
    }

    private View buildUi() {
        // Estructura: contenido con scroll arriba, pestañas discretas abajo.
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(BG);

        ScrollView scroll = new ScrollView(this);
        mainScroll = scroll;
        // Nada encimado al desplazar: el contenido se recorta a su
        // caja y las tarjetas no se dibujan sobre las vecinas.
        scroll.setClipChildren(true);
        scroll.setClipToPadding(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(12), dp(20), dp(20));
        scroll.addView(root);
        outer.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Encabezado: escudo + nombre, como una marca.
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, dp(8), 0, 0);
        FrameLayout logoBox = new FrameLayout(this);
        // Caja negra: el escudo dorado resalta (identidad negro/dorado).
        logoBox.setBackground(rounded(BG, 16,
                Color.parseColor("#8A6D1F"), 1));
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher_foreground);
        logo.setContentDescription("Logo de NavShield Pro");
        FrameLayout.LayoutParams logoLp = new FrameLayout.LayoutParams(
                dp(48), dp(48));
        logoLp.gravity = Gravity.CENTER;
        logoBox.addView(logo, logoLp);
        header.addView(logoBox, new LinearLayout.LayoutParams(dp(54), dp(54)));
        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.HORIZONTAL);
        titleBox.setGravity(Gravity.CENTER_VERTICAL);
        titleBox.setPadding(dp(12), 0, 0, 0);
        TextView titleNav = text("NavShield", 25, Color.WHITE, true);
        titleNav.setIncludeFontPadding(false);
        titleBox.addView(titleNav);
        TextView titleBlok = text(" Pro", 25, GOLD, true);
        titleBlok.setIncludeFontPadding(false);
        titleBox.addView(titleBlok);
        header.addView(titleBox, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView versionChip = text("v" + AppUpdater.currentVersion(this),
                12, GOLD_LIGHT, true);
        versionChip.setGravity(Gravity.CENTER);
        versionChip.setPadding(dp(12), dp(5), dp(12), dp(5));
        versionChip.setBackground(rounded(GOLD_SOFT, 999, Color.TRANSPARENT, 0));
        header.addView(versionChip);
        appHeader = header;
        root.addView(header);

        TextView subtitle = text("Bloqueador de anuncios para todo el teléfono",
                13, GRAY_TEXT, false);
        subtitle.setPadding(dp(66), dp(2), 0, 0);
        appSubtitle = subtitle;
        root.addView(subtitle);

        homeSection = buildHome();
        logSection = buildLog();
        settingsSection = buildSettings();
        root.addView(homeSection);
        root.addView(logSection);
        root.addView(settingsSection);

        // El navegador va fuera del scroll: la página usa toda la pantalla.
        // Se construye recién al abrir su pestaña: crear WebViews y
        // restaurar páginas antes del primer frame trababa el arranque.
        browserSection = new LinearLayout(this);
        browserSection.setOrientation(LinearLayout.VERTICAL);
        browserSection.setBackgroundColor(BG);
        browserSection.setVisibility(View.GONE);
        outer.addView(browserSection, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Pestañas abajo: acceso secundario, sin competir con Inicio.
        LinearLayout tabs = new LinearLayout(this);
        tabsBar = tabs;
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setBackground(rounded(Color.parseColor("#17171C"), 999,
                CARD_STROKE, 1));
        tabs.setElevation(0);
        tabs.setPadding(dp(8), dp(6), dp(8), dp(6));
        LinearLayout.LayoutParams tabsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        tabsLp.leftMargin = dp(14);
        tabsLp.rightMargin = dp(14);
        tabsLp.topMargin = dp(6);
        tabsLp.bottomMargin = dp(10);
        tabs.setLayoutParams(tabsLp);
        tabHome = tabButton("home", "Inicio", 0);
        tabBrowser = tabButton("compass", "Navegador", 1);
        tabLog = tabButton("list", "Registro", 2);
        tabSettings = tabButton("gear", "Ajustes", 3);
        tabs.addView(tabHome);
        tabs.addView(tabBrowser);
        tabs.addView(tabLog);
        tabs.addView(tabSettings);
        outer.addView(tabs);

        // Respetar barra de estado y de navegación en pantallas altas:
        // el título nunca queda bajo el reloj ni las pestañas bajo los gestos.
        outer.setOnApplyWindowInsetsListener((v, insets) -> {
            int top, bottom, left, right;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                        WindowInsets.Type.systemBars()
                                | WindowInsets.Type.displayCutout());
                // Teclado: la barra inferior sube con él en vez de
                // quedar tapada (adjustResize + inset IME).
                int ime = insets.getInsets(
                        WindowInsets.Type.ime()).bottom;
                top = bars.top; bottom = Math.max(bars.bottom, ime);
                left = bars.left; right = bars.right;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
                left = insets.getSystemWindowInsetLeft();
                right = insets.getSystemWindowInsetRight();
            }
            root.setPadding(dp(20) + left, dp(12) + top, dp(20) + right, dp(20));
            browserSection.setPadding(left, top, right, 0);
            tabs.setPadding(dp(8), dp(6), dp(8), dp(6));
            LinearLayout.LayoutParams tLp =
                    (LinearLayout.LayoutParams) tabs.getLayoutParams();
            tLp.leftMargin = dp(14) + left;
            tLp.rightMargin = dp(14) + right;
            tLp.bottomMargin = dp(10) + bottom;
            tabs.setLayoutParams(tLp);
            return Build.VERSION.SDK_INT >= 30
                    ? WindowInsets.CONSUMED : insets.consumeSystemWindowInsets();
        });

        showTab(0);
        refresh();
        return outer;
    }

    private Button tabButton(String kind, String label, final int tab) {
        Button b = new Button(this);
        b.setText(label);
        b.setTag(kind);
        setTopIcon(b, kind, GRAY_TEXT, 22);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setLineSpacing(dp(3), 1.0f);
        b.setMinHeight(dp(64));
        b.setMaxLines(2);
        b.setPadding(dp(2), dp(6), dp(2), dp(6));
        fitButtonText(b, 9, 12);
        b.setStateListAnimator(null);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(3);
        lp.rightMargin = dp(3);
        b.setLayoutParams(lp);
        b.setOnClickListener(v -> showTab(tab));
        return b;
    }

    private void styleTab(Button b, boolean selected) {
        GradientDrawable bg;
        bg = rounded(selected ? GOLD_SOFT : Color.TRANSPARENT, 999,
                Color.TRANSPARENT, 0);
        GradientDrawable mask = rounded(Color.WHITE, 999, Color.WHITE, 0);
        b.setBackground(new RippleDrawable(
                ColorStateList.valueOf(Color.parseColor("#44D4AF37")), bg, mask));
        b.setTextColor(selected ? GOLD_LIGHT : GRAY_TEXT);
        b.setTypeface(Typeface.create("sans-serif-medium",
                selected ? Typeface.BOLD : Typeface.NORMAL));
        setTopIcon(b, (String) b.getTag(),
                selected ? GOLD_LIGHT : GRAY_TEXT, 22);
        b.setSelected(selected);
        if (Build.VERSION.SDK_INT >= 30) {
            b.setStateDescription(selected ? "Seleccionado" : "No seleccionado");
        }
    }

    private void ensureBrowser() {
        if (browserBuilt) return;
        preloadSecurityHosts();
        try {
            LinearLayout browser = buildBrowser();
            browserSection.addView(browser,
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.MATCH_PARENT));
            // Construido solo tras éxito completo: si algo truena
            // a mitad, Reintentar vuelve a intentarlo de verdad.
            browserBuilt = true;
            preloadSecurityHosts();
        } catch (Throwable t) {
            browserBuilt = false;
            destroyAllTabs();
            webView = null;
            try { browserSection.removeAllViews(); }
            catch (Throwable ignored) {}
            if (!activityAlive()) return;
            TextView msg = text("El navegador no pudo abrir en este "
                    + "teléfono. El bloqueador sigue funcionando.",
                    16, Color.WHITE, false);
            msg.setPadding(dp(24), dp(48), dp(24), dp(24));
            browserSection.addView(msg);
            Button retryBrowser = goldButton("Reintentar");
            retryBrowser.setOnClickListener(v -> {
                try { browserSection.removeAllViews(); }
                catch (Throwable ignored) {}
                destroyAllTabs();
                webView = null;
                browserBuilt = false;
                ensureBrowser();
            });
            browserSection.addView(retryBrowser);
        }
    }

    private void showTab(int tab) {
        if (tab == 1) ensureBrowser();
        currentTab = tab;
        mainScroll.setVisibility(tab == 1 ? View.GONE : View.VISIBLE);
        browserSection.setVisibility(tab == 1 ? View.VISIBLE : View.GONE);
        // Un solo título: la marca vive en Inicio; Registro y
        // Ajustes llevan el suyo, sin duplicar "NavShield Pro".
        if (appHeader != null) {
            appHeader.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        }
        if (appSubtitle != null) {
            appSubtitle.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        }
        homeSection.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        logSection.setVisibility(tab == 2 ? View.VISIBLE : View.GONE);
        settingsSection.setVisibility(tab == 3 ? View.VISIBLE : View.GONE);
        styleTab(tabHome, tab == 0);
        styleTab(tabBrowser, tab == 1);
        styleTab(tabLog, tab == 2);
        styleTab(tabSettings, tab == 3);
        if (tab == 3) {
            // v4.1: Ajustes nunca viejo en la misma sesión.
            buildWhitelist();
            buildDiscovered();
            // Apps excluidas carga recién al abrir su sección.
        }
        // Cada pestaña abre arriba: sin restos de la posición
        // anterior encimados con el encabezado.
        if (mainScroll != null) mainScroll.scrollTo(0, 0);
        lastUiState = "";
        try { refresh(); } catch (Throwable ignored) {}
        try { updatePipParams(); } catch (Throwable ignored) {}
    }

    // ---------- Inicio: estado, botón grande, pausa y contador. Nada más. ----------
    private LinearLayout buildHome() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        // Estado en una píldora con punto de color: verde bloqueando,
        // ámbar en pausa, gris apagado. Se entiende de un vistazo.
        statusChip = new LinearLayout(this);
        statusChip.setOrientation(LinearLayout.HORIZONTAL);
        statusChip.setGravity(Gravity.CENTER_VERTICAL);
        statusChip.setPadding(dp(16), dp(9), dp(16), dp(9));
        statusDot = new View(this);
        GradientDrawable dotBg = new GradientDrawable();
        dotBg.setShape(GradientDrawable.OVAL);
        dotBg.setColor(GRAY_TEXT);
        statusDot.setBackground(dotBg);
        statusChip.addView(statusDot,
                new LinearLayout.LayoutParams(dp(10), dp(10)));
        statusText = text("Apagado", 17, Color.WHITE, true);
        statusText.setPadding(dp(8), 0, 0, 0);
        statusChip.addView(statusText);
        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setGravity(Gravity.CENTER);
        chipRow.setPadding(0, dp(12), 0, dp(10));
        chipRow.addView(statusChip, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        root.addView(chipRow);

        // Botón principal con anillo exterior y sombra; se hunde al tocarlo.
        FrameLayout toggleWrap = new FrameLayout(this);
        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(dp(218), dp(218));
        wrapLp.gravity = Gravity.CENTER_HORIZONTAL;
        toggleWrap.setLayoutParams(wrapLp);
        toggleRing = new View(this);
        toggleWrap.addView(toggleRing, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        toggleButton = new Button(this);
        toggleButton.setTextSize(23);
        toggleButton.setGravity(Gravity.CENTER);
        toggleButton.setSingleLine(true);
        toggleButton.setPadding(0, 0, 0, 0);
        toggleButton.setMinWidth(0);
        toggleButton.setMinHeight(0);
        fitButtonText(toggleButton, 18, 23);
        toggleButton.setTypeface(Typeface.DEFAULT_BOLD);
        toggleButton.setAllCaps(false);
        toggleButton.setStateListAnimator(null);
        toggleButton.setElevation(0);
        FrameLayout.LayoutParams btnLp = new FrameLayout.LayoutParams(dp(186), dp(186));
        btnLp.gravity = Gravity.CENTER;
        toggleButton.setLayoutParams(btnLp);
        toggleButton.setOnClickListener(v -> onToggle());
        toggleButton.setOnTouchListener((v, e) -> {
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90).start();
            } else if (e.getAction() == MotionEvent.ACTION_UP
                    || e.getAction() == MotionEvent.ACTION_CANCEL) {
                v.animate().scaleX(1f).scaleY(1f).setDuration(140).start();
            }
            return false;
        });
        toggleWrap.addView(toggleButton);
        root.addView(toggleWrap);

        toggleHint = text("Toca el botón para empezar a bloquear",
                13, GRAY_TEXT, false);
        toggleHint.setGravity(Gravity.CENTER);
        toggleHint.setPadding(0, dp(10), 0, 0);
        root.addView(toggleHint);

        pauseButton = goldButton("Pausar 5 minutos");
        setLeftIcon(pauseButton, "pause", GOLD_LIGHT, 20);
        pauseButton.setVisibility(View.GONE);
        pauseButton.setOnClickListener(v -> {
            boolean wasPaused = AdBlockVpnService.paused;
            // v4.1 lockdown: pausar con "bloquear sin VPN" dejaría el
            // teléfono sin internet; se explica y no se pausa.
            if (!wasPaused && (Prefs.isLockdownEnabled(this)
                    || AdBlockVpnService.lockdownEnabled)) {
                Toast.makeText(this, "Con bloqueo sin VPN activado, "
                        + "pausar te dejaría sin internet. Apágalo en "
                        + "Ajustes \u2192 VPN \u2192 NavShield Pro.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            sendServiceAction(wasPaused
                    ? AdBlockVpnService.ACTION_RESUME
                    : AdBlockVpnService.ACTION_PAUSE);
            handler.postDelayed(this::refresh, 400);
            // v4.1: la pausa gobierna el navegador. Al pausar (y al
            // reanudar) se recarga la página abierta para que el sitio
            // que se rompía se arregle solo, sin complementos que
            // rompen mientras dura la pausa.
            handler.postDelayed(() -> {
                try {
                    applyAddonsToAllTabs();
                    if (webView != null && NetPolicy.browserHost(
                            webView.getUrl()) != null) {
                        reloadBrowser();
                    }
                } catch (Throwable ignored) {}
            }, 700);
        });
        root.addView(pauseButton);

        // Novedad de la app ARRIBA del contador: botón visible sin buscar.
        updateCard = card();
        updateCard.setVisibility(View.GONE);
        updateCard.addView(cardTitle("update", "Actualización disponible"));
        updateText = hint("");
        updateCard.addView(updateText);
        updateAppButton = goldButton("Descargar e instalar");
        setLeftIcon(updateAppButton, "download", GOLD_LIGHT, 20);
        updateAppButton.setOnClickListener(v -> downloadAndInstallUpdate());
        updateCard.addView(updateAppButton);
        updateProgress = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        updateProgress.setMax(100);
        updateProgress.setVisibility(View.GONE);
        updateCard.addView(updateProgress);
        updateReleaseButton = goldButton("Ver en GitHub");
        updateReleaseButton.setOnClickListener(v -> openReleasePage());
        updateCard.addView(updateReleaseButton);
        root.addView(updateCard);

        // Estadística principal limpia: escudo, cifra grande completa
        // y etiqueta clara, como un panel de protección profesional.
        LinearLayout counterCard = card();
        LinearLayout.LayoutParams counterLp =
                (LinearLayout.LayoutParams) counterCard.getLayoutParams();
        counterLp.topMargin = dp(14);
        TextView shieldLabel = text("ANUNCIOS Y RASTREADORES BLOQUEADOS",
                11, GOLD, true);
        setLeftIcon(shieldLabel, "shieldCheck", GOLD, 16);
        shieldLabel.setGravity(Gravity.CENTER);
        fitSingleLineText(shieldLabel, 9, 11);
        counterCard.addView(shieldLabel);
        todayText = text("0", 48, Color.WHITE, true);
        todayText.setGravity(Gravity.CENTER);
        todayText.setPadding(0, dp(6), 0, 0);
        autoSizeNumber(todayText, 28, 48);
        counterCard.addView(todayText);
        TextView todayLabel = text("hoy", 13, GRAY_TEXT, false);
        todayLabel.setGravity(Gravity.CENTER);
        counterCard.addView(todayLabel);
        View divider = new View(this);
        divider.setBackgroundColor(CARD_STROKE);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        divLp.topMargin = dp(10);
        divLp.bottomMargin = dp(10);
        counterCard.addView(divider, divLp);
        totalText = text("En total: 0", 14, GRAY_TEXT, false);
        totalText.setGravity(Gravity.CENTER);
        counterCard.addView(totalText);
        savingsHomeText = text("", 13, GOLD_LIGHT, true);
        savingsHomeText.setGravity(Gravity.CENTER);
        fitSingleLineText(savingsHomeText, 10, 13);
        savingsHomeText.setPadding(0, dp(8), 0, 0);
        counterCard.addView(savingsHomeText);
        root.addView(counterCard);

        // Accesos rápidos tipo tienda de apps.
        LinearLayout quick = new LinearLayout(this);
        quick.setOrientation(LinearLayout.HORIZONTAL);
        quick.setPadding(0, dp(12), 0, 0);
        String[][] quickItems = {{"compass", "Navegador", "1"},
                {"list", "Registro", "2"}, {"shieldCheck", "Seguridad", "3"}};
        for (String[] item : quickItems) {
            Button q = goldButton(item[1]);
            setTopIcon(q, item[0], GOLD_LIGHT, 26);
            q.setTextSize(13);
            q.setSingleLine(false);
            q.setMaxLines(2);
            q.setLineSpacing(dp(3), 1.0f);
            q.setPadding(dp(4), dp(10), dp(4), dp(10));
            fitButtonText(q, 9, 13);
            q.setMinHeight(dp(64));
            q.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(Color.parseColor("#55D4AF37")),
                    cardBackground(),
                    rounded(Color.WHITE, 28, Color.WHITE, 0)));
            LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            qLp.topMargin = 0;
            qLp.leftMargin = dp(4);
            qLp.rightMargin = dp(4);
            q.setLayoutParams(qLp);
            final int target = Integer.parseInt(item[2]);
            q.setOnClickListener(v -> showTab(target));
            quick.addView(q);
        }
        root.addView(quick);

        // Avisos solo cuando importan, en tarjeta ámbar amable con acción.
        warnCard = card();
        warnCard.setBackground(rounded(Color.parseColor("#241B08"), 20,
                Color.parseColor("#8A6D1F"), 1));
        warnCard.setVisibility(View.GONE);
        warnText = text("", 14, Color.parseColor("#FFD54F"), true);
        warnText.setLineSpacing(dp(3), 1.05f);
        warnCard.addView(warnText);
        warnButton = goldButton("Abrir ajustes de red");
        warnButton.setOnClickListener(v -> {
            if ("dns".equals(v.getTag())) openPrivateDnsSettings();
            else openVpnOrNetworkSettings();
        });
        warnCard.addView(warnButton);
        root.addView(warnCard);

        batteryCard = card();
        batteryCard.setVisibility(View.GONE);
        batteryCard.addView(cardTitle("battery", "Que no se cierre sola"));
        batteryHint = hint("Tu teléfono puede cerrar la app sola. "
                + "Permite que siga trabajando para que no deje de bloquear.");
        batteryCard.addView(batteryHint);
        batteryButton = goldButton("Permitir que siga trabajando");
        batteryButton.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())));
            } catch (Throwable ignored) {
                try {
                    startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                } catch (Exception ignored2) {}
            }
        });
        batteryCard.addView(batteryButton);
        root.addView(batteryCard);
        return root;
    }

    // ---------- Navegador integrado: gratis, sin pagos, sin anuncios ----------
    private Button navButton(String label, String description) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(17);
        b.setAllCaps(false);
        b.setTextColor(GOLD_LIGHT);
        b.setContentDescription(description);
        b.setStateListAnimator(null);
        GradientDrawable bg = rounded(SURFACE_2, 12, CARD_STROKE, 1);
        GradientDrawable mask = rounded(Color.WHITE, 12, Color.WHITE, 0);
        b.setBackground(new RippleDrawable(
                ColorStateList.valueOf(Color.parseColor("#55D4AF37")), bg, mask));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(52), dp(52));
        lp.rightMargin = dp(6);
        b.setLayoutParams(lp);
        return b;
    }

    /** Botón icono compacto del navegador, ícono propio sin emojis. */
    private Button browserIconButton(String kind, String description, float sizeSp) {
        Button b = new Button(this);
        b.setTag(kind);
        setTopIcon(b, kind, Color.WHITE, 23);
        b.setTextSize(sizeSp);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setContentDescription(description);
        b.setStateListAnimator(null);
        b.setMinWidth(0);
        b.setMinHeight(0);
        b.setPadding(0, 0, 0, 0);
        GradientDrawable mask = rounded(Color.WHITE, 24, Color.WHITE, 0);
        b.setBackground(new RippleDrawable(
                ColorStateList.valueOf(Color.parseColor("#44D4AF37")),
                rounded(Color.TRANSPARENT, 24, Color.TRANSPARENT, 0), mask));
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        return b;
    }

    private final Runnable pendingSaveTabs = () -> {
        try { saveTabsState(); } catch (Throwable ignored) {}
    };
    private final Runnable pendingChrome = () -> {
        try {
            updateBrowserChrome(webView == null ? "" : webView.getUrl());
        } catch (Throwable ignored) {}
    };

    /** Guardar pestañas con debounce: título/fin de carga/cambio
     *  de pestaña no escriben preferencias en ráfaga. */
    private void saveTabsStateDebounced() {
        handler.removeCallbacks(pendingSaveTabs);
        handler.postDelayed(pendingSaveTabs, 800);
    }

    private void updateBrowserChromeDebounced() {
        handler.removeCallbacks(pendingChrome);
        handler.postDelayed(pendingChrome, 300);
    }

    private void updateBrowserChrome(String url) {
            try {
        String u = BrowserHomePolicy.displayUrl(url);
        if (browserLockText != null) {
            browserLockText.setText("");
            setLeftIcon(browserLockText,
                    privateMode ? "eyeOff"
                    : u.startsWith("https://") ? "lock"
                    : u.startsWith("http://") ? "warning" : "search",
                    privateMode ? GOLD_LIGHT : GRAY_TEXT, 18);
            browserLockText.setCompoundDrawablePadding(0);
            browserLockText.setContentDescription(privateMode
                    ? "Incógnito encendido"
                    : u.startsWith("https://") ? "Conexión segura"
                    : u.startsWith("http://") ? "Conexión no segura"
                    : "Página de inicio");
        }
        BrowserTab tabNow = activeTab();
        int tabBlocked = tabNow == null ? 0 : tabNow.blocked.get();
        if (browserShieldText != null) {
            // Escudo = esta pestaña/sitio; la sesión va en el menú.
            String shieldTxt = fmt(tabBlocked);
            browserShieldText.setTextSize(NumberFit.scaledForFontScale(
                    NumberFit.shieldTextSizeSp(shieldTxt.length()),
                    getResources().getConfiguration().fontScale));
            browserShieldText.setText(shieldTxt);
            browserShieldText.setContentDescription("Escudo NavShield Pro: "
                    + fmt(tabBlocked) + " bloqueados en esta pestaña, "
                    + fmt(browserBlocked.get()) + " en la sesión");
        }
        if (browserCountText != null) {
            browserCountText.setText(fmt(tabBlocked)
                    + " en esta pestaña · " + fmt(browserBlocked.get())
                    + " en la sesión del navegador");
        }
        if (browserStarButton != null) {
            boolean fav = !u.isEmpty() && V3Policy.hasExactEntry(
                    Prefs.favorites(this),
                    V3Policy.sanitizedSavedUrl(u));
            setTopIcon(browserStarButton, fav ? "starFill" : "star",
                    fav ? GOLD : Color.WHITE, 23);
        }
        if (browserBackButton != null && webView != null) {
            boolean can = webView.canGoBack();
            browserBackButton.setEnabled(can);
            browserBackButton.setAlpha(can ? 1f : 0.35f);
        }
        if (browserForwardButton != null && webView != null) {
            boolean can = webView.canGoForward();
            browserForwardButton.setEnabled(can);
            browserForwardButton.setAlpha(can ? 1f : 0.35f);
        }
        int tabCount = Math.max(1, browserTabs.size());
        String tabLabel = String.valueOf(tabCount);
        String tabDesc = "Pestañas: " + tabCount
                + (tabCount == 1 ? " abierta" : " abiertas");
        if (tabsButtonTop != null) {
            tabsButtonTop.setText(tabLabel);
            tabsButtonTop.setContentDescription(tabDesc);
        }
        if (tabsButtonBottom != null) {
            tabsButtonBottom.setText(tabLabel);
            tabsButtonBottom.setContentDescription(tabDesc);
        }
    
            } catch (Throwable ignored) {
                // Fail-safe: una falla de la página nunca cierra la app.
                
            }
        }

    private void showBrowserMenu() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.parseColor("#1E1E20"));
        box.setPadding(dp(8), dp(10), dp(8), dp(10));
        browserCountText = text("", 13, GOLD_LIGHT, true);
        browserCountText.setPadding(dp(16), dp(6), dp(16), dp(10));
        box.addView(browserCountText);
        updateBrowserChrome(webView == null ? "" : webView.getUrl());
        ScrollView menuScroll = new ScrollView(this);
        menuScroll.addView(box);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(menuScroll).create();
        String[][] items = {
                {"puzzle", "Complementos de NavShield Pro"},
                {"pip", "Pantalla flotante"},
                {"eyeOff", privateMode ? "Incógnito: encendido" : "Incógnito: apagado"},
                {"star", "Guardar favorito"},
                {"starFill", "Favoritos"},
                {"history", "Historial"},
                {"camera", "Captura de página completa"},
                {"key", "Contraseñas"},
                {"update", "Recargar"},
                {"trash", "Borrar datos del navegador"}};
        for (int i = 0; i < items.length; i++) {
            final int which = i;
            Button row = new Button(this);
            row.setText(items[i][1]);
            setLeftIcon(row, items[i][0], GOLD_LIGHT, 21);
            row.setTextSize(16);
            row.setSingleLine(true);
            fitButtonText(row, 13, 16);
            row.setAllCaps(false);
            row.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            row.setTextColor(Color.WHITE);
            row.setStateListAnimator(null);
            row.setMinHeight(dp(52));
            row.setPadding(dp(16), 0, dp(16), 0);
            GradientDrawable mask = rounded(Color.WHITE, 12, Color.WHITE, 0);
            row.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(Color.parseColor("#33D4AF37")),
                    rounded(Color.TRANSPARENT, 12, Color.TRANSPARENT, 0), mask));
            row.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));
            row.setOnClickListener(v -> {
                dialog.dismiss();
                if (which == 0) showAddons();
                else if (which == 1) {
                    if (!enterVideoPip()) {
                        Toast.makeText(this, "Tu teléfono no dejó "
                                + "abrir la pantalla flotante. Pon un "
                                + "video y vuelve a intentarlo",
                                Toast.LENGTH_LONG).show();
                    }
                }
                else if (which == 2) setPrivateMode(!privateMode);
                else if (which == 3) saveFavorite();
                else if (which == 4) showSavedList(true);
                else if (which == 5) showSavedList(false);
                else if (which == 6) captureFullPage();
                else if (which == 7) openPasswordVault();
                else if (which == 8) reloadBrowser();
                else confirmClearBrowserData();
            });
            box.addView(row);
        }
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    rounded(Color.parseColor("#1E1E20"), 20, CARD_STROKE, 1));
            android.view.WindowManager.LayoutParams lp =
                    dialog.getWindow().getAttributes();
            lp.gravity = Gravity.BOTTOM;
            lp.width = android.view.WindowManager.LayoutParams.MATCH_PARENT;
            dialog.getWindow().setAttributes(lp);
        }
    }

    // ---------- Pestañas de verdad (v4.0) ----------

    private BrowserTab activeTab() {
        if (browserTabs.isEmpty()) return null;
        if (activeTabIndex < 0 || activeTabIndex >= browserTabs.size()) {
            activeTabIndex = 0;
        }
        return browserTabs.get(activeTabIndex);
    }

    /** Crea una pestaña nueva y la deja activa. url null = inicio.
     *  Devuelve null si ya hay MAX_BROWSER_TABS (con aviso). */
    private BrowserTab newBrowserTab(String url) {
        try {
            if (!activityAlive()) return null;
            if (browserTabs.size() >= MAX_BROWSER_TABS) {
                Toast.makeText(this, "Ya tienes " + MAX_BROWSER_TABS
                        + " pestañas abiertas. Cierra una para abrir otra.",
                        Toast.LENGTH_LONG).show();
                return null;
            }
            BrowserTab tab = new BrowserTab();
            tab.view = createWebView(tab);
            browserTabs.add(tab);
            switchToTab(browserTabs.size() - 1);
            if (url == null || url.isEmpty()) loadBrowserHome();
            else loadTabUrl(tab, url);
            saveTabsStateDebounced();
            return tab;
        } catch (Throwable ignored) {
            return null;
        }
    }

    // ---------- Pestañas que sobreviven a la muerte del proceso ----------
    // Solo pestañas normales (http/https) con su título; las privadas
    // NUNCA se guardan ni se restauran.
    private SharedPreferences tabsPrefs() {
        return getSharedPreferences("navblok_tabs", MODE_PRIVATE);
    }

    private void saveTabsState() {
            try {
        if (privateMode) return;
        StringBuilder urls = new StringBuilder();
        StringBuilder titles = new StringBuilder();
        int activeSaved = 0;
        int saved = 0;
        for (int i = 0; i < browserTabs.size(); i++) {
            BrowserTab t = browserTabs.get(i);
            String url = t.view == null ? null : t.view.getUrl();
            if (url == null || NetPolicy.browserHost(url) == null) {
                url = t.pendingUrl != null ? t.pendingUrl : t.lastUrl;
            }
            if (url == null || NetPolicy.browserHost(url) == null) continue;
            // Sin tokens ni usuario:clave en disco, igual que
            // historial/favoritos: una pestaña de restablecer
            // contraseña no debe persistir su token.
            url = V3Policy.sanitizedSavedUrl(url);
            if (url == null) continue;
            if (i == activeTabIndex) activeSaved = saved;
            if (urls.length() > 0) { urls.append('\n'); titles.append('\n'); }
            urls.append(url.replace("\n", ""));
            String cleanTitle = (t.title == null ? "" : t.title)
                    .replace("\n", " ").replace("\t", " ");
            if (cleanTitle.length() > 120) {
                cleanTitle = cleanTitle.substring(0, 120);
            }
            titles.append(cleanTitle);
            saved++;
        }
        tabsPrefs().edit()
                .putString("urls", urls.toString())
                .putString("titles", titles.toString())
                .putInt("active", activeSaved)
                .apply();
    
            } catch (Throwable ignored) {
                // Fail-safe: una falla de la página nunca cierra la app.
                
            }
        }

    /** Restaura pestañas normales guardadas. true si restauró alguna.
     *  Solo carga la activa; las demás cargan al tocarlas. */
    private boolean restoreSavedTabs() {
        if (privateMode) return false;
        String raw;
        try { raw = tabsPrefs().getString("urls", ""); }
        catch (Throwable ignored) { return false; }
        if (raw == null) raw = "";
        if (raw.length() > 30000) raw = raw.substring(0, 30000);
        if (raw.trim().isEmpty()) return false;
        String[] urls = raw.split("\n");
        String[] titles;
        try {
            String t = tabsPrefs().getString("titles", "");
            titles = (t == null ? "" : t).split("\n", -1);
        } catch (Throwable ignored) { titles = new String[0]; }
        int restored = 0;
        for (int i = 0; i < urls.length && restored < MAX_BROWSER_TABS; i++) {
            String url = urls[i].trim();
            if (NetPolicy.browserHost(url) == null) continue;
            BrowserTab tab = new BrowserTab();
            try { tab.view = createWebView(tab); }
            catch (Throwable t) { continue; }
            tab.pendingUrl = url;
            tab.title = i < titles.length ? titles[i] : "";
            browserTabs.add(tab);
            restored++;
        }
        if (restored == 0) return false;
        int active;
        try { active = tabsPrefs().getInt("active", 0); }
        catch (Throwable ignored) { active = 0; }
        if (active < 0 || active >= browserTabs.size()) active = 0;
        switchToTab(active);
        return true;
    }

    private void switchToTab(int index) {
        try {
            if (!activityAlive()) return;
            if (index < 0 || index >= browserTabs.size()) return;
            BrowserTab previous = activeTab();
            if (previous != null && previous != browserTabs.get(index)) {
                resetVideoState();
                captureTabThumb(previous);
                try { previous.view.onPause(); } catch (Throwable ignored) {}
            }
            activeTabIndex = index;
            BrowserTab tab = browserTabs.get(index);
            webView = tab.view;
            currentPageTitle = tab.title;
            if (webContainer != null && tab.view != null) {
                webContainer.removeAllViews();
                if (tab.view.getParent() != null) {
                    ((ViewGroup) tab.view.getParent()).removeView(tab.view);
                }
                webContainer.addView(tab.view, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT));
            }
            try { tab.view.onResume(); } catch (Throwable ignored) {}
            // Pestaña restaurada o recuperada: carga al abrirla,
            // nunca blanco para siempre.
            if (tab.pendingUrl != null && tab.view.getUrl() == null) {
                String pending = tab.pendingUrl;
                tab.pendingUrl = null;
                loadTabUrl(tab, pending);
            }
            String url = tab.view.getUrl();
            if (url == null) url = tab.pendingUrl;
            if (urlInput != null) {
                urlInput.setText(BrowserHomePolicy.displayUrl(url));
            }
            updateBrowserChrome(url == null ? "" : url);
            saveTabsStateDebounced();
        } catch (Throwable ignored) {}
    }

    private void closeBrowserTab(int index) {
        if (index < 0 || index >= browserTabs.size()) return;
        // Si esa pestaña estaba en pantalla completa, salir primero:
        // nunca queda una vista huérfana sobre la app.
        if (customView != null && customViewTab == browserTabs.get(index)) {
            hideCustomView();
        }
        if (index == activeTabIndex) resetVideoState();
        BrowserTab removed = browserTabs.remove(index);
        destroyTabView(removed);
        if (browserTabs.isEmpty()) {
            activeTabIndex = 0;
            newBrowserTab(null);
            saveTabsState();
            return;
        }
        if (activeTabIndex >= browserTabs.size()) {
            activeTabIndex = browserTabs.size() - 1;
        } else if (index < activeTabIndex) {
            activeTabIndex--;
        }
        switchToTab(activeTabIndex);
    }

    /**
     * Vista previa chica de la pestaña para su tarjeta (v4.3).
     * Solo la pestaña visible se puede capturar; las demás guardan
     * la última captura. En privado nunca se captura nada.
     * Memoria cuidada: 360 px de ancho, una por pestaña (máx. 12).
     */
    private void captureTabThumb(BrowserTab tab) {
        if (tab == null || privateMode) return;
        try {
            WebView view = tab.view;
            if (view == null || view.getWidth() <= 0
                    || view.getHeight() <= 0
                    || view.getParent() == null) return;
            int w = 360;
            int h = Math.max(200, Math.min(560,
                    Math.round(360f * view.getHeight() / view.getWidth())));
            Bitmap bitmap = Bitmap.createBitmap(w, h,
                    Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(bitmap);
            canvas.drawColor(BG);
            canvas.scale((float) w / view.getWidth(),
                    (float) w / view.getWidth());
            view.draw(canvas);
            Bitmap old = tab.thumb;
            tab.thumb = bitmap;
            if (old != null && old != bitmap && !old.isRecycled()) {
                old.recycle();
            }
        } catch (Throwable ignored) {
            // Sin vista previa queda el logo/letra de respaldo.
        }
    }

    /**
     * Pestañas en tarjetas con vista previa (v4.3), como el
     * navegador que la gente ya conoce: dos por fila, logo y título
     * arriba, imagen de la página, dominio abajo y cerrar en la
     * esquina. La abierta lleva borde dorado. En privado no se
     * muestra título, dominio ni imagen: solo «Pestaña privada».
     */
    private void showBrowserTabs() {
        captureTabThumb(activeTab());
        ScrollView scroll = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(16), dp(16), dp(18));
        scroll.addView(box);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(scroll).create();

        TextView heading = text("Pestañas", 22, Color.WHITE, true);
        box.addView(heading);
        TextView count = text(browserTabs.size() == 1
                ? "1 pestaña abierta"
                : browserTabs.size() + " pestañas abiertas",
                13, GRAY_TEXT, false);
        count.setPadding(0, dp(3), 0, dp(12));
        box.addView(count);

        Button newTab = goldButton("Nueva pestaña");
        setLeftIcon(newTab, "plus", Color.BLACK, 20);
        newTab.setTextColor(Color.BLACK);
        newTab.setBackground(new RippleDrawable(
                ColorStateList.valueOf(Color.parseColor("#55000000")),
                rounded(GOLD, 999, GOLD, 0),
                rounded(Color.WHITE, 999, Color.WHITE, 0)));
        newTab.setOnClickListener(v -> {
            dialog.dismiss();
            newBrowserTab(null);
            showTab(1);
        });
        box.addView(newTab);

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(2);
        grid.setPadding(0, dp(8), 0, 0);
        box.addView(grid);
        int screenW = dp(Math.max(1,
                getResources().getConfiguration().screenWidthDp));
        int cardW = Math.max(dp(130),
                (screenW - dp(16) * 2 - dp(10) - dp(8)) / 2);

        for (int i = 0; i < browserTabs.size(); i++) {
            final int index = i;
            BrowserTab tab = browserTabs.get(i);
            String url = tab.view.getUrl();
            if (url == null) url = tab.pendingUrl;
            String host = NetPolicy.browserHost(url);
            boolean active = index == activeTabIndex;

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(10), dp(8), dp(6), dp(10));
            card.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(Color.parseColor("#44D4AF37")),
                    rounded(active ? GOLD_SOFT : SURFACE_2, 20,
                            active ? GOLD : CARD_STROKE, active ? 2 : 1),
                    rounded(Color.WHITE, 20, Color.WHITE, 0)));
            GridLayout.LayoutParams cardLp = new GridLayout.LayoutParams();
            cardLp.width = cardW;
            cardLp.height = GridLayout.LayoutParams.WRAP_CONTENT;
            cardLp.setMargins(i % 2 == 0 ? 0 : dp(5), dp(10),
                    i % 2 == 0 ? dp(5) : 0, 0);
            card.setLayoutParams(cardLp);

            // Encabezado: logo del sitio (o letra), título y cerrar.
            LinearLayout header = new LinearLayout(this);
            header.setOrientation(LinearLayout.HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            if (privateMode) {
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(
                        Icons.icon(this, "eyeOff", GOLD_LIGHT, 20));
                header.addView(icon,
                        new LinearLayout.LayoutParams(dp(20), dp(20)));
            } else if (tab.favicon != null && !tab.favicon.isRecycled()) {
                ImageView icon = new ImageView(this);
                icon.setImageBitmap(tab.favicon);
                header.addView(icon,
                        new LinearLayout.LayoutParams(dp(20), dp(20)));
            } else {
                TextView letter = text(BrowserHomePolicy.fallbackLetter(
                        tab.title, url), 13, GOLD_LIGHT, true);
                letter.setGravity(Gravity.CENTER);
                letter.setBackground(rounded(GOLD_SOFT, 999,
                        GOLD_DARK, 1));
                header.addView(letter,
                        new LinearLayout.LayoutParams(dp(24), dp(24)));
            }
            String title = privateMode ? "Pestaña incógnito"
                    : (tab.title == null || tab.title.isEmpty()
                            ? (host == null ? "Página de inicio" : host)
                            : tab.title);
            TextView titleView = text(title, 13, Color.WHITE, true);
            titleView.setSingleLine(true);
            titleView.setEllipsize(TextUtils.TruncateAt.END);
            titleView.setPadding(dp(7), 0, dp(2), 0);
            header.addView(titleView, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            Button close = browserIconButton("close",
                    "Cerrar pestaña " + title, 16);
            close.setLayoutParams(new LinearLayout.LayoutParams(
                    dp(48), dp(48)));
            close.setOnClickListener(v -> {
                closeBrowserTab(index);
                dialog.dismiss();
                // Como el navegador conocido: cerrar y seguir viendo
                // las demás tarjetas, no salir a la página.
                showBrowserTabs();
            });
            header.addView(close);
            card.addView(header);

            // Vista previa de la página (nunca en privado).
            FrameLayout preview = new FrameLayout(this);
            preview.setBackground(rounded(BG, 14, CARD_STROKE, 1));
            LinearLayout.LayoutParams previewLp =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            dp(150));
            previewLp.topMargin = dp(8);
            previewLp.rightMargin = dp(4);
            preview.setLayoutParams(previewLp);
            if (!privateMode && tab.thumb != null
                    && !tab.thumb.isRecycled()) {
                ImageView image = new ImageView(this);
                image.setImageBitmap(tab.thumb);
                image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                preview.addView(image, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT));
            } else {
                ImageView icon = new ImageView(this);
                icon.setImageDrawable(Icons.icon(this,
                        privateMode ? "eyeOff" : "globe",
                        GOLD_DARK, 44));
                FrameLayout.LayoutParams iconLp =
                        new FrameLayout.LayoutParams(dp(44), dp(44));
                iconLp.gravity = Gravity.CENTER;
                preview.addView(icon, iconLp);
            }
            card.addView(preview);

            TextView domain = text(privateMode
                    ? "Incógnito: sin historial ni rastro"
                    : (host == null ? "NavShield Pro" : host),
                    12, GRAY_TEXT, false);
            domain.setSingleLine(true);
            domain.setEllipsize(TextUtils.TruncateAt.END);
            domain.setPadding(0, dp(8), dp(4), 0);
            card.addView(domain);
            if (active) {
                TextView openNow = text("Abierta ahora", 11,
                        GOLD_LIGHT, true);
                openNow.setPadding(0, dp(4), 0, 0);
                card.addView(openNow);
            }
            card.setContentDescription(title + ". Toca para abrirla");
            card.setOnClickListener(v -> {
                dialog.dismiss();
                switchToTab(index);
                showTab(1);
            });
            grid.addView(card);
        }
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    rounded(Color.parseColor("#1E1E22"), 28, CARD_STROKE, 1));
            android.view.WindowManager.LayoutParams lp =
                    dialog.getWindow().getAttributes();
            lp.gravity = Gravity.BOTTOM;
            lp.width = android.view.WindowManager.LayoutParams.MATCH_PARENT;
            lp.height = (int) (dp(Math.max(1, getResources()
                    .getConfiguration().screenHeightDp)) * 0.92f);
            dialog.getWindow().setAttributes(lp);
        }
    }

    private void startVoiceSearch() {
        if (!privateMode && !voicePrivacyWarned) {
            new AlertDialog.Builder(this)
                    .setTitle("Buscar por voz")
                    .setMessage("Tu voz la escucha el reconocedor de "
                            + "tu teléfono (puede ser de Google o del "
                            + "fabricante), no NavShield Pro. ¿Seguir?")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Seguir", (d, w) -> {
                        voicePrivacyWarned = true;
                        startVoiceSearch();
                    })
                    .show();
            return;
        }
        if (privateMode && !privateModeVoiceConfirmed) {
            new AlertDialog.Builder(this)
                    .setTitle("Voz en incógnito")
                    .setMessage("Tu voz la escucha el reconocedor de tu "
                            + "teléfono y puede salir de incógnito. "
                            + "¿Seguir?")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Seguir", (d, w) -> {
                        privateModeVoiceConfirmed = true;
                        startVoiceSearch();
                    })
                    .show();
            return;
        }
        privateModeVoiceConfirmed = false;
        try {
            Intent intent = new Intent(
                    android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "es-MX");
            intent.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,
                    "Di qué quieres buscar");
            startActivityForResult(intent, REQ_VOICE);
        } catch (Throwable ignored) {
            Toast.makeText(this, "Tu teléfono no tiene búsqueda por voz",
                    Toast.LENGTH_SHORT).show();
        }
    }

    /** ¿El bloqueador gobierna el navegador ahora? Apagado o en pausa
     *  NO bloquea anuncios/casino/usuario (la seguridad anti-phishing
     *  se mantiene siempre, ver shouldInterceptRequest). */
    private boolean browserBlockingActive() {
        return AdBlockVpnService.running && !AdBlockVpnService.paused;
    }

    // Lista de seguridad (phishing/minería) leída aparte para poder
    // aplicarla también a la página principal y con el bloqueador
    // apagado/en pausa, sin confundirla con la lista de anuncios.
    // Se recarga si el archivo actualizado cambia en disco.
    private static volatile java.util.Set<String> securityHosts = null;
    private static volatile long securityHostsStamp = -1;

    private boolean cachedSecurityOn() {
        long now = System.currentTimeMillis();
        Boolean cached = securityOnCache;
        if (cached == null || now - securityOnCacheMs >= 30000) {
            boolean on = Prefs.securityOn(this);
            securityOnCache = on;
            securityOnCacheMs = now;
            return on;
        }
        return cached;
    }

    /** Precarga fuera del camino caliente (al abrir navegador). */
    private void preloadSecurityHosts() {
        if (securityHosts != null || securityReloadInFlight) return;
        securityReloadInFlight = true;
        new Thread(() -> {
            try {
                java.io.File updated = new java.io.File(getFilesDir(),
                        BlockList.SECURITY_FILE);
                java.util.Set<String> set = loadSecurityHosts(updated);
                securityHosts = set;
                securityHostsStamp = updated.exists()
                        ? updated.lastModified() : 0;
                securityStampCheckedMs = System.currentTimeMillis();
            } catch (Throwable ignored) {
            } finally {
                securityReloadInFlight = false;
            }
        }, "navshield-security-preload").start();
    }

    private boolean isSecurityHost(String host) {
            try {
        if (host == null || !cachedSecurityOn()) return false;
        if (V3Policy.isProtectedDomain(host)) return false;
        if (BlockList.get().isUserAllowed(host)) return false;
        java.util.Set<String> set = securityHosts;
        if (set == null) {
            // Aún cargando fuera del camino caliente: fail-open
            // breve en vez de leer disco en cada petición.
            preloadSecurityHosts();
            return false;
        }
        // Sello del archivo como máximo cada 30 s y recarga en
        // hilo fondo: shouldInterceptRequest no toca disco.
        long now = System.currentTimeMillis();
        if (now - securityStampCheckedMs >= 30000
                && !securityReloadInFlight) {
            securityStampCheckedMs = now;
            securityReloadInFlight = true;
            new Thread(() -> {
                try {
                    java.io.File updated = new java.io.File(
                            getFilesDir(), BlockList.SECURITY_FILE);
                    long stamp = updated.exists()
                            ? updated.lastModified() : 0;
                    if (stamp != securityHostsStamp) {
                        securityHosts = loadSecurityHosts(updated);
                        securityHostsStamp = stamp;
                    }
                } catch (Throwable ignored) {
                } finally {
                    securityReloadInFlight = false;
                }
            }, "navshield-security-reload").start();
        }
        String cur = host;
        while (true) {
            if (set.contains(cur)) return true;
            int dot = cur.indexOf('.');
            if (dot < 0) return false;
            cur = cur.substring(dot + 1);
            if (!cur.contains(".")) return set.contains(cur);
        }
            } catch (Throwable ignored) {
                return false;
            }
        }

    private java.util.Set<String> loadSecurityHosts(java.io.File updated) {
        java.util.Set<String> set = new java.util.HashSet<>();
        // Igual que el núcleo: actualizada si es usable, si no la
        // embebida; una lista chica/corrupta no debilita la seguridad.
        if (updated.exists() && updated.length() > 0) {
            readSecurityLines(set, updated, false);
        }
        if (set.size() < 100) {
            set.clear();
            readSecurityLines(set, null, true);
        }
        return set;
    }

    private void readSecurityLines(java.util.Set<String> set,
                                   java.io.File file, boolean asset) {
        java.io.InputStream in = null;
        try {
            in = asset ? getAssets().open("security-blocklist.txt")
                    : new java.io.FileInputStream(file);
            java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(in, "UTF-8"));
            String line;
            while ((line = reader.readLine()) != null) {
                String d = line.trim().toLowerCase(Locale.US);
                if (d.isEmpty() || d.startsWith("#")) continue;
                String[] parts = d.split("\\s+");
                if (parts.length >= 2 && (parts[0].equals("0.0.0.0")
                        || parts[0].equals("127.0.0.1"))) {
                    d = parts[1];
                } else {
                    d = parts[0];
                }
                if (d.contains(".")
                        && !NetPolicy.isPublicSuffixOrSharedHosting(d)) {
                    set.add(d);
                }
            }
            reader.close();
        } catch (Throwable ignored) {
            // Sin lista legible no se inventa un bloqueo de seguridad.
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) {}
        }
    }

    /** Página de bloqueo clara (negro/dorado) con opción de volver. */
    private WebResourceResponse blockedPageResponse(String heading,
                                                    String host,
                                                    String detail) {
        String safeHost = BrowserAddons.escapeHtml(host == null ? "" : host);
        String page = "<html><head><meta name='viewport' "
                + "content='width=device-width, initial-scale=1'>"
                + "</head><body style='background:#0B0B0B;color:#fff;"
                + "font-family:sans-serif;text-align:center;"
                + "padding:64px 28px'>"
                + "<div><svg width='64' height='64' viewBox='0 0 24 24' fill='none' stroke='#D4AF37' stroke-width='1.7' stroke-linecap='round' stroke-linejoin='round'><path d='M12 3c3 1.4 5.6 2.1 8 2.6V11.5c0 5.3-3.4 8.1-8 9.7-4.6-1.6-8-4.4-8-9.7V5.6C6.4 5.1 9 4.4 12 3z'/><path d='M8.6 12.2 11 14.6l4.6-5'/></svg></div>"
                + "<h1 style='color:#F2D57E'>" + heading + "</h1>"
                + "<p style='color:#F2D57E;word-break:break-all'>"
                + safeHost + "</p>"
                + "<p style='color:#C9C9C9;line-height:1.55'>" + detail
                + "</p>"
                + "<button onclick='history.back()' style='background:#D4AF37;"
                + "color:#000;border:0;border-radius:999px;"
                + "padding:14px 30px;font-size:16px;font-weight:700'>"
                + "Volver</button>"
                + "<p style='color:#8E8E96;font-size:13px'>Si no vuelve, "
                + "usa el botón Atrás de NavShield Pro.</p>"
                + "</body></html>";
        return new WebResourceResponse("text/html", "utf-8",
                new java.io.ByteArrayInputStream(page.getBytes(
                        java.nio.charset.StandardCharsets.UTF_8)));
    }

    /** Error visible en español (red/SSL), nunca página en blanco. */
    private void showBrowserError(BrowserTab tab, String url,
                                  String heading, String detail) {
        showBrowserError(tab, url, heading, detail,
                tab == null ? -1 : tab.navGeneration);
    }

    private void showBrowserError(BrowserTab tab, String url,
                                  String heading, String detail,
                                  int generation) {
        if (tab == null || tab.errorPageShown || !activityAlive()) return;
        if (!NetPolicy.browserErrorStillCurrent(generation,
                tab.navGeneration, tab == activeTab())) {
            // Fondo o navegación nueva: no pisar su página. La de
            // fondo reintenta al abrirla (pendingUrl), no blanco.
            if (tab != activeTab() && url != null
                    && NetPolicy.browserHost(url) != null) {
                tab.pendingUrl = url;
                tab.lastUrl = url;
            }
            return;
        }
        tab.errorPageShown = true;
        String retry = "";
        if (url != null && NetPolicy.browserHost(url) != null) {
            String upgraded = NetPolicy.httpsUpgradeUrl(url);
            String target = upgraded != null ? upgraded : url;
            String jsUrl = target.replace("\\", "\\\\")
                    .replace("'", "\\'");
            retry = "<button onclick=\"location.href='" + jsUrl + "'\" "
                    + "style='background:#D4AF37;color:#000;border:0;"
                    + "border-radius:999px;padding:14px 30px;"
                    + "font-size:16px;font-weight:700;margin:6px'>"
                    + "Reintentar</button>";
        }
        String page = "<html><head><meta name='viewport' "
                + "content='width=device-width, initial-scale=1'></head>"
                + "<body style='background:#0B0B0B;color:#fff;"
                + "font-family:sans-serif;text-align:center;"
                + "padding:64px 28px'>"
                + "<div><svg width='64' height='64' viewBox='0 0 24 24' fill='none' stroke='#D4AF37' stroke-width='1.7' stroke-linecap='round' stroke-linejoin='round'><path d='M12 4.4 21 19.6H3z'/><path d='M12 10v4.6'/><circle cx='12' cy='17.2' r='0.6' fill='#D4AF37'/></svg></div>"
                + "<h1 style='color:#F2D57E'>" + heading + "</h1>"
                + "<p style='color:#C9C9C9;line-height:1.55'>" + detail
                + "</p>" + retry
                + "<button onclick='history.back()' style='background:#2A2A30;"
                + "color:#fff;border:1px solid #34343B;border-radius:999px;"
                + "padding:14px 30px;font-size:16px;margin:6px'>"
                + "Volver</button></body></html>";
        try {
            tab.view.loadDataWithBaseURL("about:blank", page,
                    "text/html", "utf-8", null);
        } catch (Throwable ignored) {}
    }

    private String networkErrorDetail(int code) {
        if (code == WebViewClient.ERROR_HOST_LOOKUP) {
            return "No se encontró el sitio. Revisa tu internet o que "
                    + "la dirección esté bien escrita.";
        }
        if (code == WebViewClient.ERROR_TIMEOUT) {
            return "El sitio tardó demasiado en responder. "
                    + "Revisa tu conexión e inténtalo otra vez.";
        }
        if (code == WebViewClient.ERROR_CONNECT
                || code == WebViewClient.ERROR_IO) {
            return "No se pudo conectar con el sitio. "
                    + "Revisa tu internet e inténtalo otra vez.";
        }
        if (code == WebViewClient.ERROR_FAILED_SSL_HANDSHAKE) {
            return "La conexión segura con el sitio falló. "
                    + "No se cargó para protegerte.";
        }
        if (code == WebViewClient.ERROR_REDIRECT_LOOP) {
            return "El sitio redirige en círculo y no carga.";
        }
        return "La página no pudo cargar. Revisa tu internet "
                + "e inténtalo otra vez.";
    }

    /** Crea el WebView de una pestaña con todo conectado (v4.0/v4.1). */
    private WebView createWebView(final BrowserTab tab) {
        WebView view = new WebView(this);
        WebSettings ws = view.getSettings();
        ws.setJavaScriptEnabled(true);
        // DOM storage efímero encendido también en incógnito:
        // apagarlo rompía sitios; se borra al entrar/salir.
        ws.setDomStorageEnabled(NetPolicy.domStorageEnabled(privateMode));
        ws.setDatabaseEnabled(NetPolicy.browserSavesData(privateMode));
        ws.setSaveFormData(false);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        // Play programático/SPA (siguiente video, reanudar) no
        // debe quedar pausado esperando gesto.
        ws.setMediaPlaybackRequiresUserGesture(false);
        // UA sin "; wv" derivado del default del teléfono.
        try {
            String ua = NetPolicy.userAgentWithoutWv(
                    ws.getUserAgentString());
            if (ua != null && !ua.isEmpty()) ws.setUserAgentString(ua);
        } catch (Throwable ignored) {}
        // Motor importante: Android no lo mata a la primera con
        // video sonando (se puede renunciar si no se ve).
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                view.setRendererPriorityPolicy(
                        WebView.RENDERER_PRIORITY_IMPORTANT, true);
            } catch (Throwable ignored) {}
        }
        // Pestañas de verdad: enlaces target="_blank" abren pestaña,
        // pero window.open automático sin gesto no abre nada.
        ws.setSupportMultipleWindows(true);
        ws.setJavaScriptCanOpenWindowsAutomatically(false);
        if (Build.VERSION.SDK_INT >= 26) ws.setSafeBrowsingEnabled(true);
        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);
        // Una página https no carga recursos http sin cifrar.
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        if (privateMode) {
            ws.setCacheMode(WebSettings.LOAD_NO_CACHE);
            if (Build.VERSION.SDK_INT >= 26) {
                view.setImportantForAutofill(
                        View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
            }
        }
        CookieManager.getInstance().setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= 21) {
            CookieManager.getInstance().setAcceptThirdPartyCookies(view, false);
        }
        view.setBackgroundColor(Color.WHITE);
        view.addJavascriptInterface(new VideoBridge(tab), "NavShieldVideo");
        view.addJavascriptInterface(new SecurityBridge(tab),
                "NavShieldSecurity");

        view.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onReceivedIcon(WebView v, Bitmap icon) {
            try {
                if (!privateMode && icon != null) tab.favicon = icon;
            
            } catch (Throwable ignored) {
                // Fail-safe: una falla de la página nunca cierra la app.
                
            }
        }

            @Override
            public void onReceivedTitle(WebView v, String title) {
            try {
                tab.title = title == null
                        || title.trim().equalsIgnoreCase("about:blank")
                        ? "" : title;
                if (tab == activeTab()) currentPageTitle = tab.title;
                // Título tardío: corregir la entrada ya guardada.
                if (!privateMode && !tab.lastPageBlocked
                        && tab.title != null && !tab.title.isEmpty()
                        && tab.lastUrl != null
                        && V3Policy.hasExactEntry(Prefs.history(MainActivity.this),
                                V3Policy.sanitizedSavedUrl(tab.lastUrl))) {
                    Prefs.setHistory(MainActivity.this, V3Policy.addEntry(
                            Prefs.history(MainActivity.this), tab.title,
                            tab.lastUrl, 100));
                }
                saveTabsStateDebounced();
            
            } catch (Throwable ignored) {
                // Fail-safe: una falla de la página nunca cierra la app.
                
            }
        }

            @Override
            public void onProgressChanged(WebView v, int progress) {
            try {
                if (tab != activeTab() || browserProgress == null) return;
                browserProgress.setProgress(progress);
                browserProgress.setVisibility(
                        progress >= 100 ? View.GONE : View.VISIBLE);
            
            } catch (Throwable ignored) {
                // Fail-safe: una falla de la página nunca cierra la app.
                
            }
        }

            // Pantalla completa de video: horizontal + pantalla
            // encendida; al salir se restaura todo.
            @Override
            public void onShowCustomView(View custom,
                    CustomViewCallback callback) {
                try {
                    if (!activityAlive() || custom == null) {
                        if (callback != null) {
                            try { callback.onCustomViewHidden(); }
                            catch (Throwable ignored) {}
                        }
                        return;
                    }
                    if (customView != null) {
                        if (callback != null) callback.onCustomViewHidden();
                        return;
                    }
                    customView = custom;
                    customViewCallback = callback;
                    customViewTab = tab;
                    orientationBeforeFullscreen = getRequestedOrientation();
                    setRequestedOrientation(
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                    getWindow().addFlags(
                            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    // Quitar de su padre antes de añadir: si ya tenía
                    // padre, addView truena y cerraba la app.
                    if (customView.getParent() != null) {
                        ((ViewGroup) customView.getParent())
                                .removeView(customView);
                    }
                    FrameLayout decor = (FrameLayout) getWindow()
                            .getDecorView();
                    decor.addView(customView, new FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT));
                    customView.setBackgroundColor(Color.BLACK);
                    getWindow().getDecorView().setSystemUiVisibility(
                            View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
                } catch (Throwable ignored) {
                    customView = null;
                    customViewTab = null;
                    if (callback != null) {
                        try { callback.onCustomViewHidden(); }
                        catch (Throwable ignored2) {}
                    }
                    customViewCallback = null;
                }
            }

            @Override
            public void onHideCustomView() {
                try { hideCustomView(); } catch (Throwable ignored) {}
            }

            // target="_blank" con gesto: pestaña nueva. window.open
            // automático sin gesto: se ignora, no crea pestaña ni
            // roba el foco. Límite de pestañas con aviso.
            @Override
            public boolean onCreateWindow(WebView v, boolean isDialog,
                    boolean isUserGesture, android.os.Message resultMsg) {
                BrowserTab newTab = null;
                try {
                    if (!activityAlive() || resultMsg == null) return false;
                    if (!isUserGesture) return false;
                    if (browserTabs.size() >= MAX_BROWSER_TABS) {
                        Toast.makeText(MainActivity.this, "Ya tienes "
                                + MAX_BROWSER_TABS + " pestañas abiertas. "
                                + "Cierra una para abrir otra.",
                                Toast.LENGTH_LONG).show();
                        return false;
                    }
                    newTab = new BrowserTab();
                    newTab.view = createWebView(newTab);
                    browserTabs.add(newTab);
                    switchToTab(browserTabs.size() - 1);
                    showTab(1);
                    WebView.WebViewTransport transport =
                            (WebView.WebViewTransport) resultMsg.obj;
                    if (transport == null) {
                        closeBrowserTab(browserTabs.indexOf(newTab));
                        return false;
                    }
                    transport.setWebView(newTab.view);
                    resultMsg.sendToTarget();
                    saveTabsStateDebounced();
                    return true;
                } catch (Throwable ignored) {
                    try {
                        if (newTab != null) {
                            int idx = browserTabs.indexOf(newTab);
                            if (idx >= 0) closeBrowserTab(idx);
                        }
                    } catch (Throwable ignored2) {}
                    return false;
                }
            }

            @Override
            public void onCloseWindow(WebView v) {
                try {
                    int index = browserTabs.indexOf(tab);
                    if (index >= 0) closeBrowserTab(index);
                } catch (Throwable ignored) {}
            }

            private boolean jsDialogAllowed() {
                return activityAlive() && tab == activeTab()
                        && currentTab == 1
                        && !isInPictureInPictureMode();
            }

            @Override
            public boolean onJsAlert(WebView v, String url,
                    String message, android.webkit.JsResult result) {
                try {
                    if (!jsDialogAllowed()) { result.cancel(); return true; }
                    String host = NetPolicy.browserHost(url);
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle(host == null ? "Página" : host)
                            .setMessage(message == null ? "" : message)
                            .setPositiveButton("Aceptar",
                                    (d, w) -> result.confirm())
                            .setOnCancelListener(d -> result.cancel())
                            .show();
                    return true;
                } catch (Throwable ignored) {
                    try { result.cancel(); } catch (Throwable ignored2) {}
                    return true;
                }
            }

            @Override
            public boolean onJsConfirm(WebView v, String url,
                    String message, android.webkit.JsResult result) {
                try {
                    if (!jsDialogAllowed()) { result.cancel(); return true; }
                    String host = NetPolicy.browserHost(url);
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle(host == null ? "Página" : host)
                            .setMessage(message == null ? "" : message)
                            .setNegativeButton("Cancelar",
                                    (d, w) -> result.cancel())
                            .setPositiveButton("Aceptar",
                                    (d, w) -> result.confirm())
                            .setOnCancelListener(d -> result.cancel())
                            .show();
                    return true;
                } catch (Throwable ignored) {
                    try { result.cancel(); } catch (Throwable ignored2) {}
                    return true;
                }
            }

            @Override
            public boolean onJsPrompt(WebView v, String url,
                    String message, String defaultValue,
                    android.webkit.JsPromptResult result) {
                try {
                    if (!jsDialogAllowed()) { result.cancel(); return true; }
                    EditText input = new EditText(MainActivity.this);
                    input.setText(defaultValue == null ? "" : defaultValue);
                    String host = NetPolicy.browserHost(url);
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle(host == null ? "Página" : host)
                            .setMessage(message == null ? "" : message)
                            .setView(input)
                            .setNegativeButton("Cancelar",
                                    (d, w) -> result.cancel())
                            .setPositiveButton("Aceptar", (d, w) ->
                                    result.confirm(
                                            input.getText().toString()))
                            .setOnCancelListener(d -> result.cancel())
                            .show();
                    return true;
                } catch (Throwable ignored) {
                    try { result.cancel(); } catch (Throwable ignored2) {}
                    return true;
                }
            }

            @Override
            public boolean onJsBeforeUnload(WebView v, String url,
                    String message, android.webkit.JsResult result) {
                // Sin diálogo de fondo que atrape la navegación.
                try { result.confirm(); } catch (Throwable ignored) {}
                return true;
            }

            // Permisos web (cámara/micrófono): mensaje claro. NavShield Pro
            // no tiene esos permisos de Android, así que se niega
            // explicándolo, nunca en silencio ni página en blanco.
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                try {
                    if (request == null) return;
                    // DRM: conceder solo RESOURCE_PROTECTED_MEDIA_ID
                    // sin diálogo falso (sin esto, video protegido
                    // no reproduce). Cámara/micrófono se niegan.
                    String[] grantable = NetPolicy.grantableWebResources(
                            request.getResources());
                    boolean wantsCapture = false;
                    if (request.getResources() != null) {
                        for (String r : request.getResources()) {
                            if (PermissionRequest.RESOURCE_AUDIO_CAPTURE
                                            .equals(r)
                                    || PermissionRequest
                                            .RESOURCE_VIDEO_CAPTURE
                                            .equals(r)) {
                                wantsCapture = true;
                            }
                        }
                    }
                    // El ID DRM solo a la pestaña activa: un iframe
                    // de anuncios en fondo no lo necesita.
                    if (grantable.length > 0
                            && tab == activeTab() && currentTab == 1) {
                        try { request.grant(grantable); }
                        catch (Throwable ignored) {}
                        if (!wantsCapture) return;
                    } else {
                        try { request.deny(); } catch (Throwable ignored) {}
                    }
                    if (!wantsCapture) return;
                    runOnUiThread(() -> {
                        try {
                            if (!activityAlive()) return;
                            String origin = String.valueOf(
                                    request.getOrigin());
                            if (!deniedWebOrigins.add(origin)) return;
                            long nowMs = System.currentTimeMillis();
                            if (nowMs - lastPermissionDialogMs < 15000) {
                                return;
                            }
                            lastPermissionDialogMs = nowMs;
                            if (tab == activeTab() && currentTab == 1
                                    && !isInPictureInPictureMode()) {
                                new AlertDialog.Builder(MainActivity.this)
                                        .setTitle("Permiso de la página")
                                        .setMessage("Esta página ("
                                                + origin
                                                + ") pide usar tu "
                                                + "cámara o micrófono. NavShield Pro no "
                                                + "tiene ese permiso, así que no se "
                                                + "lo di. La página sigue cargando "
                                                + "sin eso.")
                                        .setPositiveButton("Entendido", null)
                                        .show();
                            }
                        } catch (Throwable ignored) {}
                    });
                } catch (Throwable ignored) {
                    try { request.deny(); } catch (Throwable ignored2) {}
                }
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin,
                    GeolocationPermissions.Callback callback) {
                try { callback.invoke(origin, false, false); }
                catch (Throwable ignored) {}
                if (!deniedWebOrigins.add("geo:" + origin)) return;
                long nowMs = System.currentTimeMillis();
                if (activityAlive() && tab == activeTab()
                        && currentTab == 1
                        && !isInPictureInPictureMode()
                        && nowMs - lastGeolocationToastMs >= 15000) {
                    lastGeolocationToastMs = nowMs;
                    Toast.makeText(MainActivity.this,
                            "Esta página pidió tu ubicación y no se la di.",
                            Toast.LENGTH_LONG).show();
                }
            }

            // Subir archivos: selector del sistema y, si la página lo
            // pide (capture / imagen), también la cámara.
            @Override
            public boolean onShowFileChooser(WebView v,
                    ValueCallback<Uri[]> callback,
                    FileChooserParams params) {
                try {
                if (!activityAlive() || tab != activeTab()
                        || currentTab != 1) {
                    try { callback.onReceiveValue(null); }
                    catch (Throwable ignored) {}
                    return false;
                }
                if (fileChooserCallback != null) {
                    try { fileChooserCallback.onReceiveValue(null); }
                    catch (Throwable ignored) {}
                }
                fileChooserCallback = callback;
                cameraPhotoUri = null;
                try {
                    Intent intent = params.createIntent();
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    Intent chooser = Intent.createChooser(intent,
                            "Elige un archivo");
                    // En privado no se ofrece cámara: la foto quedaría
                    // guardada en la galería fuera del modo privado.
                    boolean wantsImage = false;
                    if (!privateMode) {
                        String[] accepts = params.getAcceptTypes();
                        boolean acceptKnown = accepts != null
                                && accepts.length > 0;
                        boolean acceptImage = !acceptKnown;
                        if (acceptKnown) {
                            for (String type : accepts) {
                                if (type != null && (type.startsWith("image/")
                                        || type.equals("*/*")
                                        || type.isEmpty())) {
                                    acceptImage = true;
                                    break;
                                }
                            }
                        }
                        wantsImage = acceptImage
                                && (params.isCaptureEnabled() || acceptKnown);
                    }
                    if (wantsImage) {
                        Intent camera = new Intent(
                                android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
                        if (camera.resolveActivity(getPackageManager())
                                != null) {
                            try {
                                android.content.ContentValues values =
                                        new android.content.ContentValues();
                                values.put(android.provider.MediaStore
                                        .Images.Media.TITLE,
                                        "NavShield Pro " + System.currentTimeMillis());
                                values.put(android.provider.MediaStore
                                        .Images.Media.MIME_TYPE, "image/jpeg");
                                if (Build.VERSION.SDK_INT >= 29) {
                                    values.put(android.provider.MediaStore
                                            .Images.Media.IS_PENDING, 1);
                                }
                                cameraPhotoUri = getContentResolver().insert(
                                        android.provider.MediaStore.Images
                                                .Media.EXTERNAL_CONTENT_URI,
                                        values);
                            } catch (Throwable ignored) {
                                cameraPhotoUri = null;
                            }
                            if (cameraPhotoUri != null) {
                                camera.putExtra(
                                        android.provider.MediaStore.EXTRA_OUTPUT,
                                        cameraPhotoUri);
                                camera.addFlags(Intent
                                        .FLAG_GRANT_WRITE_URI_PERMISSION
                                        | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            }
                            chooser.putExtra(Intent.EXTRA_INITIAL_INTENTS,
                                    new Intent[]{camera});
                        }
                    }
                    startActivityForResult(chooser, REQ_FILE);
                    return true;
                } catch (Throwable e) {
                    // Resolver el callback: si no, la página queda
                    // esperando el archivo para siempre.
                    if (fileChooserCallback != null) {
                        try {
                            fileChooserCallback.onReceiveValue(null);
                        } catch (Throwable ignored) {}
                    }
                    fileChooserCallback = null;
                    cameraPhotoUri = null;
                    if (activityAlive()) {
                        Toast.makeText(MainActivity.this,
                                "No se pudo abrir el selector de archivos",
                                Toast.LENGTH_SHORT).show();
                    }
                    return false;
                }
                } catch (Throwable outer) {
                    return false;
                }
            }
        });
        view.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v,
                                                    WebResourceRequest request) {
            try {
                String url = request.getUrl().toString();
                String scheme = request.getUrl().getScheme();
                if ("http".equals(scheme) || "https".equals(scheme)) {
                    String upgraded = NetPolicy.httpsUpgradeUrl(url);
                    if (upgraded != null && request.isForMainFrame()) {
                        loadTabUrl(tab, upgraded);
                        return true;
                    }
                    return false;
                }
                // intent:// con fallback web: cargar el fallback en
                // la pestaña, nunca tragar la navegación en silencio.
                if ("intent".equalsIgnoreCase(scheme)) {
                    String fallback = NetPolicy.intentFallbackUrl(url);
                    String fbHost = NetPolicy.browserHost(fallback);
                    if (fallback != null && fbHost != null
                            && NetPolicy.isPrivateOrLocalHost(fbHost)
                            && !request.hasGesture()) {
                        return true; // fallback a la LAN sin toque: no
                    }
                    if (fallback != null && request.isForMainFrame()) {
                        loadTabUrl(tab, fallback);
                        return true;
                    }
                    if (request.isForMainFrame() && tab == activeTab()
                            && activityAlive()) {
                        Toast.makeText(MainActivity.this,
                                "Ese enlace abre otra app y no tiene "
                                        + "página web de respaldo",
                                Toast.LENGTH_SHORT).show();
                    }
                    return true;
                }
                // Apps externas solo página principal con gesto.
                if (!NetPolicy.externalAppAllowed(
                        request.isForMainFrame(), request.hasGesture())) {
                    if (request.isForMainFrame() && tab == activeTab()
                            && activityAlive()) {
                        Toast.makeText(MainActivity.this,
                                "Ese enlace a otra app se frenó: "
                                        + "no vino de tu toque",
                                Toast.LENGTH_SHORT).show();
                    }
                    return true;
                }
                if (!NetPolicy.externalSchemeAllowed(scheme)) {
                    if (tab == activeTab() && activityAlive()) {
                        Toast.makeText(MainActivity.this,
                                "Ese enlace se bloqueó por seguridad",
                                Toast.LENGTH_SHORT).show();
                    }
                    return true;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Throwable ignored) {
                    if (activityAlive()) {
                        Toast.makeText(MainActivity.this,
                                "No hay app para abrir ese enlace",
                                Toast.LENGTH_SHORT).show();
                    }
                }
                return true;
            } catch (Throwable ignored) {
                return false;
            }
        }

            @Override
            public WebResourceResponse shouldInterceptRequest(
                    WebView v, WebResourceRequest request) {
            try {
                String url = request.getUrl().toString();
                String host = NetPolicy.browserHost(url);
                if (host == null) return null;
                boolean mainFrame = request.isForMainFrame();
                // Seguridad (phishing/minería) siempre, también en la
                // página principal y con bloqueador apagado/en pausa.
                boolean security = isSecurityHost(host);
                // Anuncios/casino/usuario solo con el bloqueador
                // encendido y sin pausa: APAGAR/pausa gobiernan.
                boolean active = browserBlockingActive();
                // First-party exento de lista: subrecurso del mismo
                // dominio registrable que la principal es el propio
                // sitio (salvo rutas de anuncio, que caen igual).
                boolean firstParty = !mainFrame
                        && NetPolicy.isFirstParty(tab.currentHost, host);
                boolean inList = active && (!firstParty
                        ? BlockList.get().isBlocked(host)
                        : (BlockList.get().isExactListed(host)
                            // adserver.sitio.com first-party: etiqueta
                            // fuerte de anuncio cae aunque no esté
                            // exacto en lista (lista blanca manda).
                            || (LearnPolicy.score(host) == 2
                                && !BlockList.get().isUserAllowed(host))));
                // Redirección principal a http público: subir a https
                // (shouldOverrideUrlLoading no ve redirecciones).
                if (mainFrame && url.startsWith("http://")
                        && !NetPolicy.isPrivateOrLocalHost(host)) {
                    String upgraded = NetPolicy.httpsUpgradeUrl(url);
                    if (upgraded != null) {
                        runOnUiThread(() -> loadTabUrl(tab, upgraded));
                        return new WebResourceResponse("text/plain",
                                "utf-8", new java.io.ByteArrayInputStream(
                                        new byte[0]));
                    }
                }
                // Redirección principal de sitio público a la LAN
                // (router): solo si el usuario la pidió o ya estaba
                // en origen local.
                boolean mainLocalAttack = mainFrame
                        && NetPolicy.isPrivateOrLocalHost(host)
                        && tab.currentHost != null
                        && !NetPolicy.isPrivateOrLocalHost(tab.currentHost)
                        && !host.equals(tab.userAllowedLocalHost);
                // Cleartext solo local: http público en subrecurso
                // no viaja sin cifrar (la principal se sube a https
                // al navegar; ver shouldOverrideUrlLoading).
                if (!mainFrame && !NetPolicy.cleartextAllowed(url)) {
                    return new WebResourceResponse("text/plain", "utf-8",
                            new java.io.ByteArrayInputStream(new byte[0]));
                }
                boolean casino = active
                        && BlockList.get().isCasinoBlocked(host);
                boolean userBlocked = active
                        && BlockList.get().isUserBlocked(host)
                        && !BlockList.get().isUserAllowed(host);
                // Traducir por proxy no salta un casino/bloqueado: si
                // la página principal es el traductor envolviendo un
                // sitio bloqueado, también se bloquea.
                boolean translateBypass = false;
                String wrappedHost = NetPolicy
                        .translateGoogWrappedHost(host);
                if (mainFrame && wrappedHost != null) {
                    translateBypass = isSecurityHost(wrappedHost)
                            || (active
                                && (BlockList.get()
                                        .isCasinoBlocked(wrappedHost)
                                    || (BlockList.get()
                                            .isUserBlocked(wrappedHost)
                                        && !BlockList.get()
                                                .isUserAllowed(wrappedHost))));
                }
                if (mainFrame
                        && host.endsWith("translate.google.com")) {
                    try {
                        String wrapped = Uri.parse(url)
                                .getQueryParameter("u");
                        wrappedHost = NetPolicy.browserHost(wrapped);
                        translateBypass = wrappedHost != null
                                && (isSecurityHost(wrappedHost)
                                || (active
                                    && (BlockList.get()
                                            .isCasinoBlocked(wrappedHost)
                                        || (BlockList.get()
                                                .isUserBlocked(wrappedHost)
                                            && !BlockList.get()
                                                    .isUserAllowed(wrappedHost)))));
                    } catch (Throwable ignored) {}
                }
                // NUNCA v.getUrl() aquí: este hilo es de fondo y
                // WebView.checkThread() tumba el proceso (esa era
                // la causa de que tocar un Sitio top sacara de la
                // app). El host principal lo guarda la UI.
                boolean localAttack = NetPolicy
                        .shouldBlockLocalSubresourceHost(
                                tab.currentHost, url, mainFrame);
                boolean block = security || translateBypass || localAttack
                        || mainLocalAttack
                        || NetPolicy.shouldBlockBrowserRequest(
                                url, mainFrame, inList,
                                !active, casino, userBlocked, security);
                if (!block) return null;
                if (mainLocalAttack && !security && !casino
                        && !userBlocked && !translateBypass) {
                    tab.lastPageBlocked = true;
                    return blockedPageResponse(
                            "Red local protegida", host,
                            "Una página de internet intentó abrir una "
                                    + "dirección de tu red local (como tu "
                                    + "router). NavShield Pro lo frenó. Si "
                                    + "quieres entrar tú, escribe la "
                                    + "dirección en la barra.");
                }
                if (localAttack && !security && !casino && !userBlocked) {
                    return new WebResourceResponse("text/plain", "utf-8",
                            new java.io.ByteArrayInputStream(new byte[0]));
                }
                browserBlocked.incrementAndGet();
                tab.blocked.incrementAndGet();
                Stats.recordBlocked(MainActivity.this, host);
                QueryLog.record(MainActivity.this, host, true);
                if (currentTab == 1) {
                    runOnUiThread(() -> updateBrowserChromeDebounced());
                }
                if (mainFrame && (security || casino || userBlocked
                        || translateBypass)) {
                    tab.lastPageBlocked = true;
                    if (security || (translateBypass
                            && isSecurityHost(wrappedHost))) {
                        return blockedPageResponse(
                                "Sitio peligroso bloqueado",
                                security ? host : wrappedHost,
                                "NavShield Pro bloqueó este sitio porque está en "
                                        + "la lista de seguridad: puede ser "
                                        + "una página falsa que roba "
                                        + "contraseñas o que mina con tu "
                                        + "teléfono. Mejor no entres.");
                    }
                    if (casino || translateBypass) {
                        return blockedPageResponse(
                                "Sitio de apuestas bloqueado",
                                casino ? host : wrappedHost,
                                "NavShield Pro bloqueó este sitio de apuestas "
                                        + "o casino. Si de verdad quieres "
                                        + "entrar, pausa el bloqueador "
                                        + "5 minutos en Inicio.");
                    }
                    return blockedPageResponse("Sitio bloqueado por ti",
                            host,
                            "Bloqueaste este sitio desde el Registro. "
                                    + "Puedes permitirlo otra vez desde "
                                    + "Registro o en Ajustes, en Lista "
                                    + "blanca / Bloqueados por ti.");
                }
                return new WebResourceResponse("text/plain", "utf-8",
                        new java.io.ByteArrayInputStream(new byte[0]));
            
            } catch (Throwable ignored) {
                // Fail-safe: una falla de la página nunca cierra la app.
                return null;
            }
        }

            @Override
            public void onReceivedError(WebView v,
                    WebResourceRequest request, WebResourceError error) {
                try {
                    if (request == null || !request.isForMainFrame()) return;
                    String url = request.getUrl() == null
                            ? "" : request.getUrl().toString();
                    int code = error == null ? 0 : error.getErrorCode();
                    final int generation = tab.navGeneration;
                    runOnUiThread(() -> showBrowserError(tab, url,
                            "No se pudo cargar la página",
                            networkErrorDetail(code), generation));
                } catch (Throwable ignored) {}
            }

            @Override
            public void onReceivedHttpError(WebView v,
                    WebResourceRequest request,
                    WebResourceResponse errorResponse) {
                try {
                    int status = errorResponse == null ? 0
                            : errorResponse.getStatusCode();
                    if (request == null || !NetPolicy.shouldWarnHttpError(
                            request.isForMainFrame(), status)) {
                        return;
                    }
                    // Aviso sin pisar el cuerpo útil del sitio (su
                    // 404/500 puede traer búsqueda o explicación).
                    long now = System.currentTimeMillis();
                    if (tab != activeTab() || !activityAlive()
                            || now - tab.lastHttpErrorToastMs < 15000) {
                        return;
                    }
                    tab.lastHttpErrorToastMs = now;
                    runOnUiThread(() -> {
                        try {
                            if (activityAlive() && tab == activeTab()) {
                                Toast.makeText(MainActivity.this,
                                        "El sitio respondió con error "
                                                + status,
                                        Toast.LENGTH_SHORT).show();
                            }
                        } catch (Throwable ignored) {}
                    });
                } catch (Throwable ignored) {}
            }

            @Override
            public void onReceivedHttpAuthRequest(WebView v,
                    final HttpAuthHandler handler, String host,
                    String realm) {
                try {
                    if (handler == null) return;
                    if (!activityAlive() || tab != activeTab()
                            || currentTab != 1) {
                        try { handler.cancel(); }
                        catch (Throwable ignored) {}
                        return;
                    }
                    LinearLayout box = new LinearLayout(MainActivity.this);
                    box.setOrientation(LinearLayout.VERTICAL);
                    box.setPadding(dp(20), dp(8), dp(20), dp(4));
                    final EditText user = new EditText(MainActivity.this);
                    user.setHint("Usuario");
                    user.setSingleLine(true);
                    box.addView(user);
                    final EditText pass = new EditText(MainActivity.this);
                    pass.setHint("Contraseña");
                    pass.setSingleLine(true);
                    pass.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                            | android.text.InputType
                                    .TYPE_TEXT_VARIATION_PASSWORD);
                    box.addView(pass);
                    String safeHost = host == null ? "este sitio" : host;
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Iniciar sesión en " + safeHost)
                            .setMessage("No se guarda tu contraseña.")
                            .setView(box)
                            .setNegativeButton("Cancelar", (d, w) -> {
                                try { handler.cancel(); }
                                catch (Throwable ignored) {}
                            })
                            .setPositiveButton("Entrar", (d, w) -> {
                                try {
                                    handler.proceed(
                                            user.getText().toString(),
                                            pass.getText().toString());
                                } catch (Throwable ignored) {}
                            })
                            .setOnCancelListener(d -> {
                                try { handler.cancel(); }
                                catch (Throwable ignored) {}
                            })
                            .show();
                } catch (Throwable ignored) {
                    try { handler.cancel(); } catch (Throwable ignored2) {}
                }
            }

            @Override
            public boolean onRenderProcessGone(WebView v,
                    RenderProcessGoneDetail detail) {
                // Síncrono (este callback ya va en hilo principal):
                // reemplazo inmediato, sin ventana en blanco ni
                // pestaña muerta esperando un post.
                try {
                    int index = browserTabs.indexOf(tab);
                    String url = tab.lastUrl != null
                            ? tab.lastUrl : tab.pendingUrl;
                    if (customView != null && customViewTab == tab) {
                        hideCustomView();
                    }
                    try {
                        if (v.getParent() != null) {
                            ((ViewGroup) v.getParent()).removeView(v);
                        }
                        v.stopLoading();
                        v.destroy();
                    } catch (Throwable ignored) {}
                    BrowserTab fresh = new BrowserTab();
                    fresh.view = createWebView(fresh);
                    fresh.title = tab.title;
                    fresh.thumb = tab.thumb;
                    fresh.favicon = tab.favicon;
                    fresh.lastUrl = url;
                    fresh.pendingUrl = url;
                    if (index < 0) {
                        // Ya no está en la lista: destruir la nueva,
                        // no dejar WebView huérfano vivo.
                        destroyTabView(fresh);
                        return true;
                    }
                    if (index == activeTabIndex) resetVideoState();
                    browserTabs.set(index, fresh);
                    if (index == activeTabIndex) {
                        switchToTab(index);
                        if (fresh.view.getUrl() == null
                                && fresh.pendingUrl == null) {
                            loadBrowserHome();
                        }
                    }
                    // Fondo: pendingUrl=lastUrl, carga al abrirla.
                    if (activityAlive()) {
                        Toast.makeText(MainActivity.this,
                                "La página se cerró sola y la "
                                        + "reabrí. La app sigue abierta.",
                                Toast.LENGTH_LONG).show();
                    }
                } catch (Throwable ignored) {}
                return true;
            }

            @Override
            public void onReceivedSslError(WebView v,
                    SslErrorHandler handler,
                    android.net.http.SslError error) {
                try { handler.cancel(); } catch (Throwable ignored) {}
                String url = error == null ? "" : error.getUrl();
                final int generation = tab.navGeneration;
                runOnUiThread(() -> showBrowserError(tab, url,
                        "Conexión no segura",
                        "El certificado de este sitio no es válido. "
                                + "Podría ser una página falsa, así que "
                                + "NavShield Pro no la cargó. Si es tu banco o "
                                + "una red social, mejor entra desde su "
                                + "app oficial.", generation));
            }

            @Override
            public void onPageStarted(WebView v, String url,
                                      android.graphics.Bitmap favicon) {
            try {
                tab.errorPageShown = false;
                tab.navGeneration++;
                tab.title = "";
                tab.lastPageBlocked = false;
                if (NetPolicy.browserHost(url) != null) {
                    tab.lastUrl = url;
                    tab.atHome = false;
                    if (privateMode) {
                        String origin = NetPolicy.browserHost(url);
                        if (origin != null && tab.privateOrigins.size() < 50) {
                            tab.privateOrigins.add(
                                    (url.startsWith("http://")
                                            ? "http://" : "https://")
                                            + origin);
                        }
                    }
                }
                // Conteo por sitio: al cambiar de sitio en la pestaña,
                // el escudo de la pestaña empieza de cero.
                String host = NetPolicy.browserHost(url);
                if (host != null && !host.equals(tab.currentHost)) {
                    tab.currentHost = host;
                    tab.blocked.set(0);
                    if (tab == activeTab()) {
                        runOnUiThread(() -> updateBrowserChrome(url));
                    }
                }
                // v4.3 temprano: limpieza de anuncios del reproductor,
                // visibilidad de segundo plano (desarmada) y vigilante
                // de video desde que empieza a cargar, no al final.
                if (tab == activeTab()) {
                    boolean wasPlaying = videoPlaying;
                    videoPlaying = false;
                    updatePipParams();
                    // Navegar fuera del video apaga el servicio: antes
                    // quedaba vivo porque no había transición play/pausa.
                    if (wasPlaying && !backgroundVideoActive) {
                        handler.removeCallbacks(pendingVideoStop);
                        handler.postDelayed(pendingVideoStop, 1200);
                    }
                }
                if (privateMode) {
                    try {
                        v.evaluateJavascript(BrowserAddons
                                .privateHardeningScript(), null);
                    } catch (Throwable ignored) {}
                }
                try {
                    v.evaluateJavascript(BrowserAddons.earlyScript(
                            browserBlockingActive()
                                    && Prefs.addonStrongAds(
                                            MainActivity.this),
                            tab.bridgeNonce), null);
                } catch (Throwable ignored) {}
                // Avisos de cookies fuera desde el inicio, sin destello
                // (en pausa no: la pausa es para que el sitio se arregle).
                if (!AdBlockVpnService.paused) {
                    try {
                        v.evaluateJavascript(BrowserAddons.cookieConsentScript(
                                Prefs.addonCookieConsent(MainActivity.this)),
                                null);
                    } catch (Throwable ignored) {}
                }
            
            } catch (Throwable ignored) {
                // Fail-safe: una falla de la página nunca cierra la app.
                
            }
        }

            @Override
            public void doUpdateVisitedHistory(WebView v, String url,
                                               boolean isReload) {
            try {
                if (tab == activeTab() && urlInput != null
                        && !urlInput.hasFocus() && url != null) {
                    urlInput.setText(
                            BrowserHomePolicy.displayUrl(url));
                }
                String hostNow = NetPolicy.browserHost(url);
                if (hostNow != null) {
                    tab.currentHost = hostNow;
                    tab.lastUrl = url;
                }
                if (tab == activeTab()) updateBrowserChrome(url);
            } catch (Throwable ignored) {
                // Fail-safe: una falla de la página nunca cierra la app.
            }
        }

            @Override
            public void onPageFinished(WebView v, String url) {
            try {
                if (url != null && !url.startsWith("data:")
                        && !url.equals("about:blank")) {
                    if (tab == activeTab() && urlInput != null
                            && !urlInput.hasFocus()) {
                        urlInput.setText(
                                BrowserHomePolicy.displayUrl(url));
                    }
                    if (!tab.lastPageBlocked
                            && V3Policy.shouldRecordHistory(privateMode, url)) {
                        Prefs.setHistory(MainActivity.this, V3Policy.addEntry(
                                Prefs.history(MainActivity.this),
                                tab.title, url, 100));
                    }
                    applyAddonsToPage(v);
                    saveTabsStateDebounced();
                    if (tab == activeTab()) {
                        handler.postDelayed(
                                () -> captureTabThumb(tab), 900);
                    }
                }
                if (tab == activeTab()) {
                    if (urlInput != null && !urlInput.hasFocus()
                            && BrowserHomePolicy.displayUrl(url)
                                    .isEmpty()) {
                        urlInput.setText("");
                    }
                    updateBrowserChrome(url);
                }
            
            } catch (Throwable ignored) {
                // Fail-safe: una falla de la página nunca cierra la app.
                
            }
        }
        });
        view.setDownloadListener((url, userAgent, contentDisposition,
                                     mimeType, contentLength) -> {
            try {
            if (!activityAlive() || downloadDialogShowing) return;
            // Solo pestaña activa y navegador visible: una pestaña
            // de fondo no saca diálogos sobre otra sección.
            if (tab != activeTab() || currentTab != 1) return;
            // blob:/data: no son archivos que Android pueda bajar:
            // mensaje claro en vez de error seco.
            if (url == null || !(url.startsWith("https://")
                    || url.startsWith("http://"))) {
                Toast.makeText(this, "Esa descarga es temporal y Android "
                        + "no la puede guardar desde aquí. Prueba con el "
                        + "botón de descargar del sitio o mantén "
                        + "presionado el enlace.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            String guessed = NetPolicy.safeDownloadFileName(
                    URLUtil.guessFileName(url, contentDisposition, mimeType));
            boolean dangerous = NetPolicy.isDangerousDownload(
                    guessed, mimeType);
            String host = NetPolicy.browserHost(url);
            // Ni confirmar descarga desde un host de seguridad,
            // casino o bloqueado por el usuario (DownloadManager
            // sigue redirecciones fuera del interceptador).
            if (host != null && (isSecurityHost(host)
                    || (browserBlockingActive()
                        && (BlockList.get().isCasinoBlocked(host)
                            || (BlockList.get().isUserBlocked(host)
                                && !BlockList.get()
                                        .isUserAllowed(host)))))) {
                Toast.makeText(this, "Esa descarga se bloqueó por "
                        + "seguridad", Toast.LENGTH_LONG).show();
                return;
            }
            downloadDialogShowing = true;
            new AlertDialog.Builder(this)
                    .setTitle(dangerous
                            ? "Archivo que puede instalar o ejecutar"
                            : "¿Descargar este archivo?")
                    .setMessage((dangerous
                            ? "Ojo: este archivo puede instalar una app "
                                    + "o ejecutar algo. Solo descárgalo "
                                    + "si confías en el sitio.\n\n"
                            : "")
                            + guessed + "\nDesde: "
                            + (host == null ? "sitio desconocido" : host)
                            + (contentLength > 0
                                    ? "\nTamaño: " + humanBytes(contentLength)
                                            + " (puede usar tus datos)"
                                    : "")
                            + (url.startsWith("http://")
                                    ? "\n\nOjo: viene sin cifrar (http)."
                                    : "")
                            + (privateMode
                                    ? "\n\nEl archivo queda guardado "
                                            + "fuera de incógnito."
                                    : ""))
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Descargar", (d, w) ->
                            enqueueBrowserDownload(url, userAgent,
                                    contentDisposition, mimeType, view))
                    .setOnDismissListener(d ->
                            downloadDialogShowing = false)
                    .show();
            } catch (Throwable ignored) {
                // Si el diálogo no se pudo mostrar, no dejar las
                // descargas mudas el resto de la actividad.
                downloadDialogShowing = false;
            }
        });
        return view;
    }

    private void enqueueBrowserDownload(String url, String userAgent,
            String contentDisposition, String mimeType, WebView view) {
            try {
                android.app.DownloadManager dm =
                        getSystemService(android.app.DownloadManager.class);
                android.app.DownloadManager.Request req =
                        new android.app.DownloadManager.Request(Uri.parse(url));
                req.setNotificationVisibility(
                        android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                req.setMimeType(mimeType);
                // Sin header Cookie fijo: DownloadManager lo
                // reenviaría tal cual en redirecciones a otro host
                // y filtraría la sesión. Descargas tras login pueden
                // pedir iniciar sesión otra vez; es el precio seguro.
                String ua = userAgent != null && !userAgent.isEmpty()
                        ? userAgent : view.getSettings().getUserAgentString();
                if (ua != null && !ua.isEmpty()) {
                    req.addRequestHeader("User-Agent", ua);
                }
                String fileName = NetPolicy.safeDownloadFileName(
                        URLUtil.guessFileName(url,
                                contentDisposition, mimeType));
                req.setTitle(privateMode ? "Descarga" : fileName);
                req.setDescription(privateMode
                        ? "Descarga de NavShield Pro"
                        : "Descarga de NavShield Pro");
                try {
                    req.setDestinationInExternalPublicDir(
                            android.os.Environment.DIRECTORY_DOWNLOADS,
                            fileName);
                } catch (Throwable ignored) {}
                req.setAllowedOverMetered(true);
                req.setAllowedOverRoaming(false);
                if (dm != null) {
                    dm.enqueue(req);
                    Toast.makeText(this, privateMode
                            ? "Descargando… el archivo queda guardado "
                                    + "fuera de incógnito"
                            : "Descargando… quedará en Descargas",
                            Toast.LENGTH_LONG).show();
                }
            } catch (Throwable ignored) {
                Toast.makeText(this, "No se pudo descargar ese archivo. "
                        + "Revisa tu internet e inténtalo otra vez.",
                        Toast.LENGTH_LONG).show();
            }
    }

    /** Sale de pantalla completa y restaura orientación/pantalla. */
    private void hideCustomView() {
        if (customView == null) return;
        View view = customView;
        WebChromeClient.CustomViewCallback callback = customViewCallback;
        customView = null;
        customViewTab = null;
        customViewCallback = null;
        try {
            if (view.getParent() != null) {
                ((ViewGroup) view.getParent()).removeView(view);
            }
        } catch (Throwable ignored) {}
        try {
            getWindow().clearFlags(
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            setRequestedOrientation(orientationBeforeFullscreen);
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_VISIBLE);
        } catch (Throwable ignored) {}
        if (callback != null) {
            try { callback.onCustomViewHidden(); }
            catch (Throwable ignored) {}
        }
    }

    private LinearLayout buildBrowser() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, 0, 0, 0);
        root.setBackgroundColor(BG);

        // Barra superior tipo navegador real: escudo, dirección redondeada
        // con candado y micrófono, contador de pestañas y menú ⋮.
        LinearLayout topBar = new LinearLayout(this);
        browserTopBar = topBar;
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(8), dp(6), dp(4), dp(6));
        topBar.setBackgroundColor(Color.parseColor("#121216"));

        browserShieldText = text("0", 13, GOLD_LIGHT, true);
        setLeftIcon(browserShieldText, "shieldCheck", GOLD_LIGHT, 17);
        browserShieldText.setGravity(Gravity.CENTER);
        autoSizeNumber(browserShieldText, 9, 13);
        browserShieldText.setContentDescription(
                "Escudo NavShield Pro: anuncios bloqueados en el navegador");
        browserShieldText.setBackground(rounded(
                SURFACE_2, 999, Color.parseColor("#8A6D1F"), 1));
        LinearLayout.LayoutParams shieldLp =
                new LinearLayout.LayoutParams(dp(76), dp(48));
        shieldLp.rightMargin = dp(6);
        browserShieldText.setLayoutParams(shieldLp);
        browserShieldText.setOnClickListener(v -> {
            BrowserTab t = activeTab();
            Toast.makeText(this, fmt(t == null ? 0 : t.blocked.get())
                    + " en esta pestaña · " + fmt(browserBlocked.get())
                    + " en la sesión", Toast.LENGTH_SHORT).show();
        });
        topBar.addView(browserShieldText);

        LinearLayout addressPill = new LinearLayout(this);
        addressPill.setOrientation(LinearLayout.HORIZONTAL);
        addressPill.setGravity(Gravity.CENTER_VERTICAL);
        addressPill.setPadding(dp(12), 0, dp(2), 0);
        addressPill.setBackground(rounded(
                SURFACE_2, 999, CARD_STROKE, 1));
        addressPill.setLayoutParams(new LinearLayout.LayoutParams(
                0, dp(48), 1f));

        browserLockText = text("", 15, GRAY_TEXT, false);
        browserLockText.setContentDescription("Estado de la página");
        addressPill.addView(browserLockText);

        urlInput = new EditText(this);
        urlInput.setHint("Busca o escribe un sitio");
        urlInput.setHintTextColor(Color.parseColor("#9A9A9A"));
        urlInput.setTextColor(Color.WHITE);
        urlInput.setTextSize(15);
        urlInput.setSingleLine(true);
        urlInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_URI
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        if (Build.VERSION.SDK_INT >= 26) {
            urlInput.setImportantForAutofill(
                    View.IMPORTANT_FOR_AUTOFILL_NO);
        }
        urlInput.setBackgroundColor(Color.TRANSPARENT);
        urlInput.setPadding(dp(8), 0, dp(4), 0);
        urlInput.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        urlInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO);
        urlInput.setOnEditorActionListener((v, actionId, event) -> {
            openBrowserInput();
            return true;
        });
        urlInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) urlInput.selectAll();
        });
        addressPill.addView(urlInput);

        Button mic = browserIconButton("mic", "Buscar por voz", 17);
        mic.setLayoutParams(new LinearLayout.LayoutParams(dp(42), dp(48)));
        mic.setOnClickListener(v -> startVoiceSearch());
        addressPill.addView(mic);
        topBar.addView(addressPill);

        tabsButtonTop = browserIconButton("tabs", "Pestañas: 1 abierta", 11);
        tabsButtonTop.setLineSpacing(0, 0.85f);
        tabsButtonTop.setOnClickListener(v -> showBrowserTabs());
        topBar.addView(tabsButtonTop);

        Button menuButton = browserIconButton("more", "Menú del navegador", 24);
        menuButton.setOnClickListener(v -> showBrowserMenu());
        topBar.addView(menuButton);
        root.addView(topBar);

        browserProgress = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        browserProgress.setMax(100);
        browserProgress.setVisibility(View.GONE);
        LinearLayout.LayoutParams progLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(3));
        progLp.topMargin = 0;
        browserProgress.setLayoutParams(progLp);
        root.addView(browserProgress);

        // Contenedor de pestañas: solo se ve la activa.
        webContainer = new FrameLayout(this);
        webContainer.setBackgroundColor(BG);
        LinearLayout.LayoutParams webLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        webContainer.setLayoutParams(webLp);
        root.addView(webContainer);
        // Pestañas normales de la sesión anterior (nunca privadas).
        if (!restoreSavedTabs()) newBrowserTab(null);

        // Barra inferior compacta: atrás, adelante, inicio, favorito,
        // pestañas y menú. La página se queda con casi toda la pantalla.
        LinearLayout bottomBar = new LinearLayout(this);
        browserBottomBar = bottomBar;
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER);
        bottomBar.setPadding(dp(8), dp(2), dp(8), dp(2));
        bottomBar.setBackgroundColor(Color.parseColor("#121216"));
        browserBackButton = browserIconButton("back", "Atrás", 30);
        browserBackButton.setOnClickListener(v -> browserBack());
        bottomBar.addView(browserBackButton);
        browserForwardButton = browserIconButton("forward", "Adelante", 30);
        browserForwardButton.setOnClickListener(v -> {
            try {
                if (webView != null && webView.canGoForward()) {
                    webView.goForward();
                }
            } catch (Throwable ignored) {}
        });
        bottomBar.addView(browserForwardButton);
        Button homeButton = browserIconButton("home", "Inicio del navegador", 22);
        homeButton.setOnClickListener(v -> loadBrowserHome());
        bottomBar.addView(homeButton);
        browserStarButton = browserIconButton("star", "Guardar favorito", 24);
        browserStarButton.setOnClickListener(v -> saveFavorite());
        bottomBar.addView(browserStarButton);
        tabsButtonBottom = browserIconButton("tabs", "Pestañas: 1 abierta", 11);
        tabsButtonBottom.setLineSpacing(0, 0.85f);
        tabsButtonBottom.setOnClickListener(v -> showBrowserTabs());
        bottomBar.addView(tabsButtonBottom);
        Button bottomMenu = browserIconButton("more", "Menú del navegador", 24);
        bottomMenu.setOnClickListener(v -> showBrowserMenu());
        bottomBar.addView(bottomMenu);
        for (int i = 0; i < bottomBar.getChildCount(); i++) {
            bottomBar.getChildAt(i).setLayoutParams(
                    new LinearLayout.LayoutParams(0, dp(52), 1f));
        }
        root.addView(bottomBar);
        updateBrowserChrome("");
        return root;
    }

    private void loadBrowserHome() {
        if (webView == null) return;
        // v4.2: página de inicio tipo app de tienda — buscador grande,
        // sitios top y estadísticas de protección con cifras reales.
        // v4.2.1: anclados con el logo de cada página; en privado
        // no se muestran (no se guarda ni se enseña nada).
        String home = BrowserHomePolicy.homeHtml(
                Stats.totalCount(this), Stats.todayCount(this),
                browserBlocked.get(), privateMode,
                Prefs.searchIndex(this),
                privateMode ? null
                        : V3Policy.parseEntries(Prefs.favorites(this)));
        webView.loadDataWithBaseURL("about:blank", home,
                "text/html", "utf-8", null);
        if (urlInput != null) urlInput.setText("");
        currentPageTitle = "";
        BrowserTab tab = activeTab();
        if (tab != null) {
            tab.title = "";
            tab.currentHost = null;
            tab.lastUrl = null;
            tab.pendingUrl = null;
            tab.navGeneration++;
            tab.errorPageShown = false;
            tab.atHome = true;
            tab.lastPageBlocked = false;
        }
        updateBrowserChrome("");
    }

    /** Borra cookies, historial, caché, formularios, almacenamiento
     *  web (localStorage/IndexedDB), contraseñas HTTP y ubicación,
     *  en la medida que las APIs de Android/WebView permiten.
     *  Service workers y Cache Storage no tienen API pública de
     *  borrado: se intentan por JS en las páginas abiertas
     *  (clearServiceWorkersViaJs) y, si el proceso murió en privado,
     *  borrando el directorio de datos del WebView antes de crear
     *  ninguno (deleteWebViewDataDirs). */
    private void clearBrowserData() {
        // Cada pestaña y cada almacén por separado: si uno truena,
        // los demás se borran igual.
        for (BrowserTab t : new ArrayList<>(browserTabs)) {
            if (t == null || t.view == null) continue;
            try { t.view.clearCache(true); } catch (Throwable ignored) {}
            try { t.view.clearHistory(); } catch (Throwable ignored) {}
            try { t.view.clearFormData(); } catch (Throwable ignored) {}
            try { t.view.clearSslPreferences(); }
            catch (Throwable ignored) {}
            try { t.view.clearMatches(); } catch (Throwable ignored) {}
        }
        try {
            CookieManager cm = CookieManager.getInstance();
            cm.removeAllCookies(ok -> {
                try { cm.flush(); } catch (Throwable ignored) {}
            });
            cm.removeSessionCookies(null);
        } catch (Throwable ignored) {}
        try { WebStorage.getInstance().deleteAllData(); }
        catch (Throwable ignored) {}
        try {
            WebViewDatabase.getInstance(this)
                    .clearHttpAuthUsernamePassword();
        } catch (Throwable ignored) {}
        try { GeolocationPermissions.getInstance().clearAll(); }
        catch (Throwable ignored) {}
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                android.view.autofill.AutofillManager afm =
                        getSystemService(
                                android.view.autofill.AutofillManager.class);
                if (afm != null) afm.cancel();
            } catch (Throwable ignored) {}
        }
    }

    /** Service workers + Cache Storage vía JS en cada pestaña abierta
     *  (única vía pública). Es asíncrono: quien sale de privado espera
     *  un momento antes de destruir las vistas. */
    private void clearServiceWorkersViaJs() {
        String script = "(function(){try{"
                + "if(navigator.serviceWorker&&"
                + "navigator.serviceWorker.getRegistrations){"
                + "navigator.serviceWorker.getRegistrations()"
                + ".then(function(rs){rs.forEach(function(r){"
                + "try{r.unregister();}catch(e){}});});}"
                + "if(window.caches&&caches.keys){caches.keys()"
                + ".then(function(ks){ks.forEach(function(k){"
                + "try{caches.delete(k);}catch(e){}});});}"
                + "try{localStorage.clear();}catch(e){}"
                + "try{sessionStorage.clear();}catch(e){}"
                + "try{if(window.indexedDB&&indexedDB.databases){"
                + "indexedDB.databases().then(function(ds){"
                + "ds.forEach(function(db){try{"
                + "indexedDB.deleteDatabase(db.name);}catch(e){}});});}}"
                + "catch(e){}" 
                + "return 'ok';}catch(e){return 'error';}})()";
        for (BrowserTab t : browserTabs) {
            try { t.view.evaluateJavascript(script, null); }
            catch (Throwable ignored) {}
        }
    }

    /** Solo al arrancar tras morir en privado y ANTES de crear ningún
     *  WebView: borra el directorio de datos del WebView (service
     *  workers, Cache Storage, IndexedDB que quedaron). */
    private void deleteWebViewDataDirs() {
        try {
            if (Build.VERSION.SDK_INT >= 24) {
                deleteRecursively(new java.io.File(getDataDir(),
                        "app_webview"));
            }
        } catch (Throwable ignored) {}
    }

    private void deleteRecursively(java.io.File file) {
        if (file == null || !file.exists()) return;
        java.io.File[] children = file.listFiles();
        if (children != null) {
            for (java.io.File child : children) deleteRecursively(child);
        }
        try { file.delete(); } catch (Throwable ignored) {}
    }

    private void confirmClearBrowserData() {
        new AlertDialog.Builder(this)
                .setTitle("Borrar datos del navegador")
                .setMessage("Se borran cookies, historial, caché, "
                        + "pestañas guardadas y datos de sitios del "
                        + "navegador NavShield Pro. Tus favoritos, "
                        + "contador y ajustes se conservan.\n\n"
                        + "Si quieres, también se borra el Registro "
                        + "y lo aprendido.")
                .setNegativeButton("Cancelar", null)
                .setNeutralButton("Borrar todo eso", (d, w) -> {
                    QueryLog.clear(this);
                    Stats.clearDomainHistory(this);
                    Prefs.clearLearned(this);
                    Prefs.clearHistory(this);
                    tabsPrefs().edit().clear().apply();
                    clearServiceWorkersViaJs();
                    Prefs.setWebViewCleanupPending(this, true);
                    handler.postDelayed(() -> {
                        destroyAllTabs();
                        clearBrowserData();
                        newBrowserTab(null);
                    }, 250);
                    Toast.makeText(this,
                            "Datos, Registro y aprendizaje borrados",
                            Toast.LENGTH_SHORT).show();
                })
                .setPositiveButton("Borrar", (d, w) -> {
                    Prefs.clearHistory(this);
                    tabsPrefs().edit().clear().apply();
                    clearServiceWorkersViaJs();
                    Prefs.setWebViewCleanupPending(this, true);
                    handler.postDelayed(() -> {
                        destroyAllTabs();
                        clearBrowserData();
                        newBrowserTab(null);
                    }, 250);
                    Toast.makeText(this, "Datos del navegador borrados",
                            Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    /** Destruye el WebView de una pestaña por completo. */
    private void destroyTabView(BrowserTab t) {
        if (t == null) return;
        try {
            if (customView != null && customViewTab == t) {
                hideCustomView();
            }
        } catch (Throwable ignored) {}
        WebView view = t.view;
        if (view != null) {
            try {
                if (view.getParent() != null) {
                    ((ViewGroup) view.getParent()).removeView(view);
                }
            } catch (Throwable ignored) {}
            try { view.stopLoading(); } catch (Throwable ignored) {}
            try { view.setWebChromeClient(null); }
            catch (Throwable ignored) {}
            try { view.setWebViewClient(new WebViewClient()); }
            catch (Throwable ignored) {}
            try { view.removeJavascriptInterface("NavShieldVideo"); }
            catch (Throwable ignored) {}
            try { view.removeJavascriptInterface("NavShieldSecurity"); }
            catch (Throwable ignored) {}
            try { view.setDownloadListener(null); }
            catch (Throwable ignored) {}
            try { view.destroy(); } catch (Throwable ignored) {}
            t.view = null;
        }
        if (t.thumb != null && !t.thumb.isRecycled()) {
            try { t.thumb.recycle(); } catch (Throwable ignored) {}
        }
        t.thumb = null;
        if (t.favicon != null && !t.favicon.isRecycled()) {
            try { t.favicon.recycle(); } catch (Throwable ignored) {}
        }
        t.favicon = null;
    }

    private void destroyAllTabs() {
        handler.removeCallbacks(pendingSaveTabs);
        handler.removeCallbacks(pendingChrome);
        if (customView != null) hideCustomView();
        for (BrowserTab t : new ArrayList<>(browserTabs)) {
            destroyTabView(t);
        }
        browserTabs.clear();
        activeTabIndex = 0;
        webView = null;
    }

    /** Al cambiar de modo no quedan permisos/avisos/logos del otro. */
    private void clearModeSessionState() {
        deniedWebOrigins.clear();
        passwordWarnedHosts.clear();
        passwordWarningShowing = false;
        clearFaviconCache();
    }

    /**
     * Incógnito reforzado (v4.3). Android/WebView comparte un solo
     * almacén de cookies/datos por app, así que para que incógnito
     * no te vea logueado como en normal se limpia al ENTRAR y al
     * SALIR. Precio honesto: algún sitio puede pedir iniciar sesión
     * otra vez. En incógnito no se guarda historial, Registro,
     * contador, favoritos, pestañas, miniaturas ni aprendizaje.
     * FLAG_SECURE: Recientes sale en negro.
     */
    private void setPrivateMode(boolean on) {
        if (on == privateMode || privateTransition) return;
        if (on) {
            new AlertDialog.Builder(this)
                    .setTitle("Incógnito")
                    .setMessage("No se guarda historial, Registro ni "
                            + "rastro en NavShield Pro. Para que los "
                            + "sitios no te vean logueado como en "
                            + "normal, se limpian cookies y datos al "
                            + "entrar y al salir; algún sitio puede "
                            + "pedirte iniciar sesión otra vez.\n\n"
                            + "Tus pestañas normales se cierran y se "
                            + "recargan al salir (lo que llevabas a "
                            + "medias puede perderse).\n\n"
                            + "Descargas y capturas que guardes sí "
                            + "quedan en tu teléfono.")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Entrar a incógnito", (d, w) -> {
                        privateTransition = true;
                        saveTabsState();
                        resetVideoState();
                        clearServiceWorkersViaJs();
                        handler.postDelayed(() -> {
                            destroyAllTabs();
                            clearBrowserData();
                            clearModeSessionState();
                            privateMode = true;
                            privateSessionAliveInProcess = true;
                            Prefs.setPrivateBrowsing(this, true);
                            getWindow().addFlags(WindowManager
                                    .LayoutParams.FLAG_SECURE);
                            newBrowserTab(null);
                            privateTransition = false;
                            Toast.makeText(this, "Incógnito encendido: "
                                    + "sin historial ni rastro",
                                    Toast.LENGTH_LONG).show();
                        }, 300);
                    })
                    .show();
        } else {
            privateTransition = true;
            resetVideoState();
            clearServiceWorkersViaJs();
            handler.postDelayed(() -> {
                destroyAllTabs();
                clearBrowserData();
                clearModeSessionState();
                privateMode = false;
                privateSessionAliveInProcess = false;
                Prefs.setPrivateBrowsing(this, false);
                // SW/Cache de otros orígenes: limpieza completa al
                // reabrir la app, antes de crear WebViews.
                Prefs.setWebViewCleanupPending(this, true);
                getWindow().clearFlags(
                        WindowManager.LayoutParams.FLAG_SECURE);
                if (!restoreSavedTabs()) newBrowserTab(null);
                privateTransition = false;
                Toast.makeText(this, "Incógnito apagado: datos "
                        + "borrados. Puede que algún sitio te pida "
                        + "iniciar sesión otra vez.",
                        Toast.LENGTH_LONG).show();
            }, 350);
        }
    }

    private void openBrowserInput() {
        String url = NetPolicy.normalizeBrowserInput(
                urlInput.getText().toString(), Prefs.searchIndex(this));
        if (url == null) {
            Toast.makeText(this, "Escribe un sitio o una búsqueda",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        loadTabUrl(activeTab(), url);
    }

    // ---------- Complementos propios: gratis, sin tienda ----------
    private void runPageScript(String script) {
        if (webView == null || script == null) return;
        try {
            webView.evaluateJavascript(script, null);
        } catch (Throwable ignored) {
            // Un script que falle nunca debe tumbar la app.
        }
    }

    private void applyAddonsToPage() {
        applyAddonsToPage(webView);
    }

    /** Complementos en TODAS las pestañas, con pausa/APAGAR mandando. */
    private void applyAddonsToAllTabs() {
        for (BrowserTab t : browserTabs) applyAddonsToPage(t.view);
    }

    private void applyAddonsToPage(WebView view) {
        if (view == null) return;
        // Pausa/APAGAR gobiernan: sin bloqueador activo no se esconden
        // huecos ni se aceleran anuncios; en pausa tampoco se esconden
        // avisos de cookies, para que el sitio roto se arregle.
        // El modo oscuro (no bloquea nada) se respeta siempre.
        boolean active = browserBlockingActive();
        boolean paused = AdBlockVpnService.paused;
        try {
            String nonce = "";
            for (BrowserTab t : browserTabs) {
                if (t.view == view) { nonce = t.bridgeNonce; break; }
            }
            view.evaluateJavascript(BrowserAddons.applyOnLoadScript(
                    Prefs.darkModeEffective(this),
                    active && Prefs.addonHideAdGaps(this),
                    active && Prefs.addonFastAds(this),
                    !paused && Prefs.addonCookieConsent(this),
                    active && Prefs.addonStrongAds(this), nonce)
                    + ";" + BrowserAddons.videoSpeedScript(
                            BrowserAddons.VIDEO_SPEEDS[
                                    Prefs.addonVideoSpeedIndex(this)]),
                    null);
        } catch (Throwable ignored) {}
    }

    private Switch addonSwitch(LinearLayout box, String kind, String title, String desc,
                               boolean checked,
                               android.widget.CompoundButton.OnCheckedChangeListener listener) {
        TextView t = text(title, 16, Color.WHITE, true);
        setLeftIcon(t, kind, GOLD_LIGHT, 21);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setLineSpacing(dp(2), 1.0f);
        t.setPadding(0, dp(14), 0, 0);
        box.addView(t);
        box.addView(hint(desc));
        Switch sw = new Switch(this);
        sw.setContentDescription(title);
        t.setOnClickListener(v -> sw.toggle());
        sw.setText(checked ? "Encendido" : "Apagado");
        sw.setTextColor(GOLD_LIGHT);
        sw.setChecked(checked);
        styleSwitch(sw);
        sw.setOnCheckedChangeListener((button, isChecked) -> {
            button.setText(isChecked ? "Encendido" : "Apagado");
            listener.onCheckedChanged(button, isChecked);
        });
        box.addView(sw);
        return sw;
    }

    private void showAddons() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(8), dp(22), dp(16));
        box.addView(hint("Poderes extra para el navegador, hechos en "
                + "NavShield Pro. Gratis y sin tienda de extensiones."));
        if (!browserBlockingActive()) {
            box.addView(hint(AdBlockVpnService.paused
                    ? "El bloqueador está en pausa: estos poderes "
                            + "vuelven solos al reanudar."
                    : "El bloqueador está apagado: enciéndelo en "
                            + "Inicio para que estos poderes trabajen."));
        }

        addonSwitch(box, "bolt", "Anuncios rapidísimos",
                "En videos web, si sale un anuncio lo silencia, lo pone "
                + "rapidísimo y pulsa Saltar cuando se puede. Al terminar "
                + "vuelve a la velocidad y volumen normales. Solo en el "
                + "navegador de NavShield Pro, no en apps oficiales.",
                Prefs.addonFastAds(this), (button, checked) -> {
                    Prefs.setAddonFastAds(this, checked);
                    applyAddonsToAllTabs();
                });

        addonSwitch(box, "pip", "Video flotante y en segundo plano",
                "Si sales de la app con un video sonando, queda en "
                + "ventana flotante; con la pantalla apagada sigue "
                + "sonando sin anuncios, con aviso para detenerlo. "
                + "También está en el menú del navegador: "
                + "Pantalla flotante.",
                Prefs.addonBackgroundVideo(this), (button, checked) -> {
                    Prefs.setAddonBackgroundVideo(this, checked);
                    if (!checked) {
                        stopBackgroundVideo();
                        abandonAudioFocus();
                    } else if (videoPlaying) {
                        startMediaService();
                    }
                    updatePipParams();
                });
        if (!pipAllowed()) {
            Button pipFix = goldButton("Permitir pantalla flotante");
            setLeftIcon(pipFix, "pip", GOLD_LIGHT, 20);
            pipFix.setOnClickListener(v -> showPipPermissionGuide());
            box.addView(pipFix);
            box.addView(hint("Tu teléfono tiene apagada la pantalla "
                    + "flotante para NavShield Pro: sin ese permiso el "
                    + "video no puede flotar al salir de la app."));
        }

        Button batteryGuide = goldButton("Que el video no se corte");
        setLeftIcon(batteryGuide, "battery", GOLD_LIGHT, 20);
        batteryGuide.setOnClickListener(v -> showBatteryGuide());
        box.addView(batteryGuide);
        box.addView(hint("Si al apagar la pantalla se corta el sonido, "
                + "tu teléfono está cerrando la app. Aquí lo permites "
                + "en dos toques."));

        addonSwitch(box, "shieldCheck", "Bloqueo fuerte del navegador",
                "Además de la lista, retira anuncios que aparecen "
                + "después de cargar y frena ventanas emergentes que "
                + "no pediste. La pausa y APAGAR lo gobiernan igual.",
                Prefs.addonStrongAds(this), (button, checked) -> {
                    Prefs.setAddonStrongAds(this, checked);
applyAddonsToAllTabs();
                });

        addonSwitch(box, "cookie", "Quitar avisos de cookies",
                "Esconde los avisos de cookies que tapan la página. "
                + "Solo los esconde: no acepta nada por ti.",
                Prefs.addonCookieConsent(this), (button, checked) -> {
                    Prefs.setAddonCookieConsent(this, checked);
                    applyAddonsToAllTabs();
                });

        addonSwitch(box, "moon", "Modo oscuro en páginas",
                "Oscurece las páginas blancas para cuidar tus ojos. "
                + "Se aplica al cargar y se quita al apagarlo.",
                Prefs.addonDarkMode(this), (button, checked) -> {
                    Prefs.setAddonDarkMode(this, checked);
                    applyAddonsToAllTabs();
                });

        addonSwitch(box, "clock", "Modo noche programado",
                "Oscurece las páginas solo en tu horario. "
                        + FeaturePolicy.minuteLabel(
                                Prefs.nightStartMinute(this))
                        + " a " + FeaturePolicy.minuteLabel(
                                Prefs.nightEndMinute(this)) + ".",
                Prefs.nightScheduleOn(this), (button, checked) -> {
                    Prefs.setNightScheduleOn(this, checked);
                    lastDarkEffective = Prefs.darkModeEffective(this);
                    applyAddonsToAllTabs();
                });
        LinearLayout nightRow = new LinearLayout(this);
        nightRow.setOrientation(LinearLayout.HORIZONTAL);
        Button nightStart = goldButton("Desde "
                + FeaturePolicy.minuteLabel(Prefs.nightStartMinute(this)));
        Button nightEnd = goldButton("Hasta "
                + FeaturePolicy.minuteLabel(Prefs.nightEndMinute(this)));
        for (Button b : new Button[]{nightStart, nightEnd}) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.leftMargin = dp(4);
            lp.rightMargin = dp(4);
            b.setLayoutParams(lp);
            nightRow.addView(b);
        }
        nightStart.setOnClickListener(v -> pickNightTime(true, nightStart));
        nightEnd.setOnClickListener(v -> pickNightTime(false, nightEnd));
        box.addView(nightRow);

        addonSwitch(box, "layout", "Quitar huecos de anuncios",
                "Esconde los espacios vacíos donde iban anuncios "
                + "bloqueados, para que la página se vea limpia.",
                Prefs.addonHideAdGaps(this), (button, checked) -> {
                    Prefs.setAddonHideAdGaps(this, checked);
                    applyAddonsToAllTabs();
                });

        TextView speedTitle = text("Velocidad de video", 16, Color.WHITE, true);
        setLeftIcon(speedTitle, "bolt", GOLD_LIGHT, 21);
        speedTitle.setPadding(0, dp(14), 0, 0);
        box.addView(speedTitle);
        box.addView(hint("Acelera los videos y queda guardado para las próximas páginas."));
        LinearLayout speedRow = new LinearLayout(this);
        speedRow.setOrientation(LinearLayout.HORIZONTAL);
        Button[] speedButtons = new Button[BrowserAddons.VIDEO_SPEED_LABELS.length];
        for (int i = 0; i < speedButtons.length; i++) {
            final int idx = i;
            Button b = goldButton(BrowserAddons.VIDEO_SPEED_LABELS[i]);
            b.setPadding(dp(4), dp(10), dp(4), dp(10));
            fitButtonText(b, 11, 16);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.topMargin = dp(8);
            if (i > 0) lp.leftMargin = dp(8);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> {
                Prefs.setAddonVideoSpeedIndex(this, idx);
                for (int j = 0; j < speedButtons.length; j++) {
                    speedButtons[j].setTextColor(
                            j == idx ? GOLD_LIGHT : Color.WHITE);
                    speedButtons[j].setText(""
                            + BrowserAddons.VIDEO_SPEED_LABELS[j]);
                }
                applyVideoSpeed();
            });
            speedButtons[i] = b;
            speedRow.addView(b);
        }
        int selectedSpeed = Prefs.addonVideoSpeedIndex(this);
        for (int j = 0; j < speedButtons.length; j++) {
            speedButtons[j].setTextColor(
                    j == selectedSpeed ? GOLD_LIGHT : Color.WHITE);
            if (Build.VERSION.SDK_INT >= 30) {
                speedButtons[j].setStateDescription(
                        j == selectedSpeed ? "Seleccionado"
                                : "No seleccionado");
            }
        }
        box.addView(speedRow);

        Button capture = goldButton("Captura de página completa");
        setLeftIcon(capture, "camera", GOLD_LIGHT, 20);
        capture.setOnClickListener(v -> {
            if (addonsDialog != null) addonsDialog.dismiss();
            captureFullPage();
        });
        box.addView(capture);
        box.addView(hint("Guarda la página entera en tu galería "
                + "y compártela desde el aviso."));

        Button vault = goldButton("Contraseñas");
        setLeftIcon(vault, "key", GOLD_LIGHT, 20);
        vault.setOnClickListener(v -> {
            if (addonsDialog != null) addonsDialog.dismiss();
            openPasswordVault();
        });
        box.addView(vault);
        box.addView(hint("Solo si tú quieres: cifradas en este "
                + "teléfono, sin nube, con tu huella, PIN o patrón."));

        Button translate = goldButton("Traducir esta página");
        setLeftIcon(translate, "globe", GOLD_LIGHT, 20);
        translate.setOnClickListener(v -> {
            // Cerrar primero: si no, el diálogo tapa el resultado.
            if (addonsDialog != null) addonsDialog.dismiss();
            translateCurrentPage();
        });
        box.addView(translate);
        box.addView(hint("Abre la página en el traductor web público de "
                + "Google para leerla en español. La dirección se manda a "
                + "ese traductor; páginas con sesión pueden no traducirse."));

        Button reader = goldButton("Lector limpio");
        setLeftIcon(reader, "book", GOLD_LIGHT, 20);
        reader.setOnClickListener(v -> {
            if (addonsDialog != null) addonsDialog.dismiss();
            openCleanReader();
        });
        box.addView(reader);
        box.addView(hint("Muestra solo el texto del artículo, grande y "
                + "legible, sin menús ni anuncios."));

        scroll.addView(box);
        addonsDialog = new AlertDialog.Builder(this)
                .setTitle("Complementos de NavShield Pro")
                .setView(scroll)
                .setPositiveButton("Listo", null)
                .show();
        if (addonsDialog.getWindow() != null) {
            addonsDialog.getWindow().setBackgroundDrawable(
                    rounded(Color.parseColor("#1E1E22"), 28, CARD_STROKE, 1));
        }
    }

    private void pickNightTime(boolean start, Button button) {
        int current = start ? Prefs.nightStartMinute(this)
                : Prefs.nightEndMinute(this);
        new android.app.TimePickerDialog(this, (view, hour, minute) -> {
            int value = hour * 60 + minute;
            if (start) {
                Prefs.setNightSchedule(this, value,
                        Prefs.nightEndMinute(this));
                button.setText("Desde " + FeaturePolicy.minuteLabel(value));
            } else {
                Prefs.setNightSchedule(this,
                        Prefs.nightStartMinute(this), value);
                button.setText("Hasta " + FeaturePolicy.minuteLabel(value));
            }
            lastDarkEffective = Prefs.darkModeEffective(this);
            applyAddonsToAllTabs();
        }, current / 60, current % 60, true).show();
    }

    private void showBatteryGuide() {
        new AlertDialog.Builder(this)
                .setTitle("Que el video no se corte")
                .setMessage("1. Toca Permitir batería y elige permitir "
                        + "que NavShield Pro trabaje sin restricciones.\n\n"
                        + "2. Si tu HONOR lo pide, abre Ajustes de la app "
                        + "y en Batería deja NavShield Pro sin "
                        + "restricciones; si ves Inicio automático, "
                        + "permítelo.\n\n"
                        + "Así el video sigue sonando con la pantalla "
                        + "apagada y el bloqueador no se cierra solo.")
                .setNegativeButton("Cerrar", null)
                .setNeutralButton("Ajustes de la app", (d, w) -> {
                    try {
                        Intent intent = new Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + getPackageName()));
                        startActivity(intent);
                    } catch (Throwable ignored) {}
                })
                .setPositiveButton("Permitir batería", (d, w) -> {
                    try {
                        startActivity(new Intent(Settings
                                .ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:" + getPackageName())));
                    } catch (Exception e) {
                        try {
                            startActivity(new Intent(Settings
                                    .ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                        } catch (Throwable ignored) {}
                    }
                })
                .show();
    }

    private void applyVideoSpeed() {
        double rate = BrowserAddons.VIDEO_SPEEDS[
                Prefs.addonVideoSpeedIndex(this)];
        if (webView == null) return;
        try {
            webView.evaluateJavascript(
                    BrowserAddons.videoSpeedScript(rate), result -> {
                        int count = 0;
                        try {
                            count = Integer.parseInt(
                                    BrowserAddons.decodeJsStringResult(result));
                        } catch (Throwable ignored) {}
                        Toast.makeText(this, count > 0
                                ? "Video a " + BrowserAddons.VIDEO_SPEED_LABELS[
                                        Prefs.addonVideoSpeedIndex(this)]
                                : "No hay video en esta página",
                                Toast.LENGTH_SHORT).show();
                    });
        } catch (Throwable ignored) {}
    }

    private void translateCurrentPage() {
        if (!privateMode && !translatePrivacyWarned) {
            new AlertDialog.Builder(this)
                    .setTitle("Traducir página")
                    .setMessage("La dirección de esta página se manda "
                            + "al traductor web público de Google. "
                            + "NavShield Pro quita parámetros con pinta "
                            + "de token, pero no traduzcas páginas "
                            + "privadas o de tu banco. ¿Seguir?")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Seguir", (d, w) -> {
                        translatePrivacyWarned = true;
                        translateCurrentPage();
                    })
                    .show();
            return;
        }
        if (privateMode && !privateModeVoiceConfirmed) {
            new AlertDialog.Builder(this)
                    .setTitle("Traducir en incógnito")
                    .setMessage("La dirección de esta página se manda "
                            + "al traductor web público. Eso sale de "
                            + "incógnito. ¿Seguir?")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Seguir", (d, w) -> {
                        privateModeVoiceConfirmed = true;
                        translateCurrentPage();
                    })
                    .show();
            return;
        }
        privateModeVoiceConfirmed = false;
        String current = webView == null ? null : webView.getUrl();
        // Un casino/bloqueado no se salta con Traducir (proxy).
        String host = NetPolicy.browserHost(current);
        if (host != null && (isSecurityHost(host)
                || (browserBlockingActive()
                    && (BlockList.get().isCasinoBlocked(host)
                        || (BlockList.get().isUserBlocked(host)
                            && !BlockList.get().isUserAllowed(host)))))) {
            Toast.makeText(this, "Ese sitio está bloqueado y no se "
                    + "puede abrir con Traducir. Si de verdad quieres "
                    + "entrar, pausa el bloqueador en Inicio.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        String translated = BrowserAddons.translateUrl(current);
        if (translated == null) {
            Toast.makeText(this, "Abre primero una página para traducirla",
                    Toast.LENGTH_LONG).show();
            return;
        }
        loadTabUrl(activeTab(), translated);
    }

    private void openCleanReader() {
        String current = webView == null ? null : webView.getUrl();
        if (NetPolicy.browserHost(current) == null) {
            Toast.makeText(this, "Abre primero un artículo para leerlo limpio",
                    Toast.LENGTH_LONG).show();
            return;
        }
        final BrowserTab readerTab = activeTab();
        final String readerUrl = current;
        try {
            webView.evaluateJavascript(
                    BrowserAddons.readerExtractScript(), result -> {
                        // Si cambió de pestaña/página, no pisarla.
                        if (readerTab == null || readerTab != activeTab()
                                || readerTab.view == null
                                || !readerUrl.equals(
                                        readerTab.view.getUrl())) return;
                        String extracted =
                                BrowserAddons.decodeJsStringResult(result);
                        readerTab.atHome = false;
                        readerTab.view.loadDataWithBaseURL("about:blank",
                                BrowserAddons.readerHtml(extracted),
                                "text/html", "utf-8", null);
                    });
        } catch (Throwable ignored) {
            Toast.makeText(this, "No se pudo abrir el lector en esta página",
                    Toast.LENGTH_LONG).show();
        }
    }

    /** Descarga si es archivo directo público; si no, avisa en simple. */


    // ---------- Actualización de la app desde GitHub ----------
    private void checkAppUpdate(final boolean manual) {
        if (updateCheckInFlight) return;
        updateCheckInFlight = true;
        lastUpdateCheckAttemptMs = System.currentTimeMillis();
        if (manual) Toast.makeText(this, "Buscando actualización…",
                Toast.LENGTH_SHORT).show();
        AppUpdater.checkAsync(this, (checked, tag, apk) -> runOnUiThread(() -> {
            updateCheckInFlight = false;
            refreshUpdateCard();
            if (!manual) return;
            if (!checked) {
                Toast.makeText(this, "No se pudo revisar. Revisa tu internet.",
                        Toast.LENGTH_LONG).show();
            } else if (V3Policy.isNewer(tag,
                    AppUpdater.currentVersion(this))) {
                Toast.makeText(this, "Hay una versión nueva: " + tag
                        + ". Toca Descargar e instalar.",
                        Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "Ya tienes la versión más nueva ("
                        + AppUpdater.currentVersion(this) + ")",
                        Toast.LENGTH_LONG).show();
            }
        }));
    }

    private void refreshUpdateCard() {
        String latest = Prefs.latestVersion(this);
        String current = AppUpdater.currentVersion(this);
        int state = V3Policy.updateUiState(latest, current,
                Prefs.latestApkUrl(this));
        boolean newer = state > 0;
        String msg = newer
                ? "NavShield Pro " + latest.replace("v", "")
                        + " ya está lista. Tienes la " + current
                        + ". Un toque y se descarga e instala."
                : "Tienes la versión " + current + ".";
        if (updateCard != null) {
            updateCard.setVisibility(newer ? View.VISIBLE : View.GONE);
            if (newer) updateText.setText(msg);
            if (!updateDownloading) {
                updateAppButton.setText(state == 1
                        ? "Descargar e instalar"
                        : "Abrir página de descarga");
            }
        }
        if (settingsUpdateText != null) {
            settingsUpdateText.setText(msg);
            settingsUpdateButton.setVisibility(newer ? View.VISIBLE : View.GONE);
            settingsReleaseButton.setVisibility(newer ? View.VISIBLE : View.GONE);
            if (!updateDownloading) {
                settingsUpdateButton.setText(state == 1
                        ? "Descargar e instalar"
                        : "Abrir página de descarga");
            }
        }
    }

    private void openReleasePage() {
        String url = V3Policy.releasePageUrl(Prefs.latestVersion(this));
        if (url == null) {
            url = "https://github.com/Edgarftnx00/navblok/releases";
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo abrir. Entra a tu GitHub.",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void setUpdateUiDownloading(boolean downloading, int percent) {
        updateDownloading = downloading;
        Button[] buttons = {updateAppButton, settingsUpdateButton};
        for (Button b : buttons) {
            if (b == null) continue;
            b.setEnabled(!downloading);
            b.setText(downloading
                    ? (percent >= 0 ? "Descargando… " + percent + "%"
                            : "Descargando…")
                    : "Descargar e instalar");
        }
        ProgressBar[] bars = {updateProgress, settingsUpdateProgress};
        for (ProgressBar bar : bars) {
            if (bar == null) continue;
            bar.setVisibility(downloading ? View.VISIBLE : View.GONE);
            bar.setIndeterminate(downloading && percent < 0);
            if (percent >= 0) bar.setProgress(percent);
        }
    }

    private void downloadAndInstallUpdate() {
        if (updateDownloading) return;
        String apkUrl = Prefs.latestApkUrl(this);
        int state = V3Policy.updateUiState(Prefs.latestVersion(this),
                AppUpdater.currentVersion(this), apkUrl);
        if (state == 0) {
            Toast.makeText(this, "Primero toca Buscar actualización",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (state == 2) { openReleasePage(); return; }
        // Android pide permiso para instalar desde NavShield Pro, una sola vez.
        if (Build.VERSION.SDK_INT >= 26
                && !getPackageManager().canRequestPackageInstalls()) {
            pendingUpdateAfterPermission = true;
            new AlertDialog.Builder(this)
                    .setTitle("Permiso para instalar")
                    .setMessage("Android te va a pedir permitir que NavShield Pro "
                            + "instale su actualización. Actívalo y al volver "
                            + "la descarga sigue sola.")
                    .setNegativeButton("Ahora no",
                            (d, w) -> pendingUpdateAfterPermission = false)
                    .setPositiveButton("Abrir ajustes", (d, w) -> {
                        try {
                            startActivity(new Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + getPackageName())));
                        } catch (Throwable ignored) {}
                    })
                    .show();
            return;
        }
        setUpdateUiDownloading(true, -1);
        new Thread(() -> {
            String error = null;
            java.io.File verifiedApk = null;
            try {
                // v4.1: AppUpdater descarga a .part y verifica tamaño,
                // paquete y versión (verifyDownloadedApk) antes de
                // dejar el APK listo. Ya no basta length>=100000:
                // una descarga truncada jamás abre el instalador.
                verifiedApk = AppUpdater.downloadUpdate(this, apkUrl,
                        progreso -> runOnUiThread(
                                () -> setUpdateUiDownloading(true, progreso)));
                if (verifiedApk == null || !verifiedApk.isFile()) {
                    error = AppUpdater.RETRY_MESSAGE;
                }
            } catch (Exception e) {
                error = e.getMessage();
                if (error == null || error.trim().isEmpty()) {
                    error = AppUpdater.RETRY_MESSAGE;
                }
            }
            final String err = error;
            runOnUiThread(() -> {
                if (!activityAlive()) return;
                setUpdateUiDownloading(false, -1);
                refreshUpdateCard();
                if (err != null) {
                    new AlertDialog.Builder(this)
                            .setTitle("No se descargó")
                            .setMessage(err)
                            .setNegativeButton("Ver en GitHub",
                                    (d, w) -> openReleasePage())
                            .setPositiveButton("Reintentar",
                                    (d, w) -> downloadAndInstallUpdate())
                            .show();
                    return;
                }
                try {
                    Uri uri = Uri.parse("content://" + ApkProvider.AUTHORITY
                            + "/NavShieldPro.apk");
                    Intent install = new Intent(Intent.ACTION_VIEW)
                            .setDataAndType(uri,
                                    "application/vnd.android.package-archive")
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                                    | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(install);
                } catch (Exception e) {
                    new AlertDialog.Builder(this)
                            .setTitle("Descargada")
                            .setMessage("Android no abrió el instalador. "
                                    + "Bájala de tu GitHub.")
                            .setNegativeButton("Cerrar", null)
                            .setPositiveButton("Ver en GitHub",
                                    (d, w) -> openReleasePage())
                            .show();
                }
            });
        }, "navblok-download-update").start();
    }


    // ---------- Captura de página completa ----------
    private final java.util.concurrent.atomic.AtomicBoolean
            captureInFlight = new java.util.concurrent.atomic.AtomicBoolean();

    private void captureFullPage() {
        if (captureInFlight.get()) {
            Toast.makeText(this, "Ya se está guardando una captura",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        if (webView == null || NetPolicy.browserHost(webView.getUrl()) == null) {
            Toast.makeText(this, "Abre primero una página para capturarla",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (privateMode) {
            new AlertDialog.Builder(this)
                    .setTitle("Captura en incógnito")
                    .setMessage("La imagen quedará guardada en tu "
                            + "galería, fuera de incógnito. ¿Seguir?")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Guardar captura", (d, w) ->
                            saveFullPageCapture())
                    .show();
            return;
        }
        saveFullPageCapture();
    }

    private void saveFullPageCapture() {
        if (!captureInFlight.compareAndSet(false, true)) return;
        final android.graphics.Picture picture;
        final int srcW;
        final int srcH;
        try {
            picture = webView.capturePicture();
            int w = picture == null ? 0 : picture.getWidth();
            int h = picture == null ? 0 : picture.getHeight();
            if (w <= 0 || h <= 0) {
                w = Math.max(1, webView.getWidth());
                h = Math.max(1, (int) Math.ceil(
                        webView.getContentHeight() * webView.getScale()));
            }
            srcW = w;
            srcH = h;
        } catch (Throwable e) {
            captureInFlight.set(false);
            Toast.makeText(this, "No se pudo guardar la captura. "
                    + "Revisa espacio en tu teléfono.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, "Guardando captura…",
                Toast.LENGTH_SHORT).show();
        // Rasterizar/comprimir fuera del hilo principal: antes
        // congelaba la app segundos en páginas largas.
        new Thread(() -> {
            Bitmap bitmap = null;
            Uri uri = null;
            boolean oom = false;
            try {
                int[] size = FeaturePolicy.captureSize(srcW, srcH);
                bitmap = Bitmap.createBitmap(size[0], size[1],
                        Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bitmap);
                canvas.drawColor(Color.WHITE);
                if (picture != null && picture.getWidth() > 0
                        && picture.getHeight() > 0) {
                    canvas.scale((float) size[0] / picture.getWidth(),
                            (float) size[1] / picture.getHeight());
                    picture.draw(canvas);
                }
                uri = saveCaptureBitmap(bitmap);
            } catch (OutOfMemoryError e) {
                oom = true;
            } catch (Throwable ignored) {
            } finally {
                if (bitmap != null && !bitmap.isRecycled()) {
                    bitmap.recycle();
                }
            }
            captureInFlight.set(false);
            final Uri savedUri = uri;
            final boolean outOfMemory = oom;
            runOnUiThread(() -> {
                if (!activityAlive()) return;
                if (savedUri == null) {
                    Toast.makeText(this, outOfMemory
                            ? "La página es demasiado larga para "
                                    + "capturarla completa sin trabar "
                                    + "el teléfono."
                            : "No se pudo guardar la captura. "
                                    + "Revisa espacio en tu teléfono.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                new AlertDialog.Builder(this)
                        .setTitle("Captura guardada")
                        .setMessage("Página completa guardada en tu galería.")
                        .setNegativeButton("Listo", null)
                        .setPositiveButton("Compartir", (d, w) -> {
                            Intent share = new Intent(Intent.ACTION_SEND)
                                    .setType("image/png")
                                    .putExtra(Intent.EXTRA_STREAM, savedUri)
                                    .addFlags(Intent
                                            .FLAG_GRANT_READ_URI_PERMISSION);
                            try {
                                startActivity(Intent.createChooser(share,
                                        "Compartir captura"));
                            } catch (Throwable ignored) {
                                Toast.makeText(this,
                                        "No se pudo abrir para compartir",
                                        Toast.LENGTH_SHORT).show();
                            }
                        })
                        .show();
            });
        }, "navshield-capture").start();
    }

    private Uri saveCaptureBitmap(Bitmap bitmap) throws Exception {
        String name = FeaturePolicy.captureFileName(
                System.currentTimeMillis());
        android.content.ContentValues values =
                new android.content.ContentValues();
        values.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name);
        values.put(android.provider.MediaStore.Images.Media.MIME_TYPE,
                "image/png");
        if (Build.VERSION.SDK_INT >= 29) {
            values.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH,
                    android.os.Environment.DIRECTORY_PICTURES
                            + "/NavShield Pro");
            values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 1);
        }
        Uri uri = getContentResolver().insert(
                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values);
        if (uri == null) return null;
        try {
            try (java.io.OutputStream out = getContentResolver()
                    .openOutputStream(uri)) {
                if (out == null || !bitmap.compress(
                        Bitmap.CompressFormat.PNG, 100, out)) {
                    getContentResolver().delete(uri, null, null);
                    return null;
                }
            }
        } catch (Exception e) {
            // Sin huérfanos IS_PENDING en la galería.
            try { getContentResolver().delete(uri, null, null); }
            catch (Throwable ignored) {}
            throw e;
        }
        if (Build.VERSION.SDK_INT >= 29) {
            values.clear();
            values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0);
            getContentResolver().update(uri, values, null, null);
        }
        return uri;
    }

    // ---------- Contraseñas locales cifradas ----------
    private void openPasswordVault() {
        if (!PasswordVault.enabled(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Contraseñas en tu teléfono")
                    .setMessage("Solo si tú quieres. Se guardan cifradas "
                            + "en este teléfono, sin nube. Para abrir la bóveda "
                            + "pedirá tu huella, PIN o patrón.\\n\\n"
                            + "No se autocompletan solas en esta versión: "
                            + "tú copias y pegas. Si borras la app o "
                            + "pierdes el teléfono, no hay recuperación.")
                    .setNegativeButton("Ahora no", null)
                    .setPositiveButton("Activar", (d, w) -> {
                        PasswordVault.setEnabled(this, true);
                        unlockVault(this::showPasswordVault);
                    })
                    .show();
            return;
        }
        unlockVault(this::showPasswordVault);
    }

    private void unlockVault(Runnable action) {
        if (vaultUnlocked
                && System.currentTimeMillis() < vaultUnlockedUntilMs) {
            action.run();
            return;
        }
        vaultUnlocked = false;
        android.app.KeyguardManager km = (android.app.KeyguardManager)
                getSystemService(KEYGUARD_SERVICE);
        if (km == null || !km.isDeviceSecure()) {
            new AlertDialog.Builder(this)
                    .setTitle("Pon un bloqueo a tu teléfono")
                    .setMessage("Para guardar contraseñas de forma "
                            + "segura, tu teléfono necesita huella, PIN "
                            + "o patrón. Actívalo en Ajustes del "
                            + "teléfono y vuelve.")
                    .setPositiveButton("Entendido", null)
                    .show();
            return;
        }
        Intent auth = km.createConfirmDeviceCredentialIntent(
                "Desbloquear contraseñas",
                "Usa tu huella, PIN o patrón");
        if (auth == null) {
            Toast.makeText(this, "Tu teléfono no dejó pedir huella/PIN",
                    Toast.LENGTH_LONG).show();
            return;
        }
        pendingVaultAction = action;
        try {
            startActivityForResult(auth, REQ_VAULT_AUTH);
        } catch (Exception e) {
            pendingVaultAction = null;
            Toast.makeText(this, "No se pudo abrir huella/PIN",
                    Toast.LENGTH_LONG).show();
        }
    }

    private boolean vaultStillUnlocked() {
        boolean ok = vaultUnlocked
                && System.currentTimeMillis() < vaultUnlockedUntilMs;
        if (!ok) {
            vaultUnlocked = false;
            vaultUnlockedUntilMs = 0;
            if (vaultDialog != null && vaultDialog.isShowing()) {
                vaultDialog.dismiss();
            }
            for (AlertDialog d : new ArrayList<>(vaultChildDialogs)) {
                try { if (d.isShowing()) d.dismiss(); }
                catch (Throwable ignored) {}
            }
            vaultChildDialogs.clear();
            Toast.makeText(this, "Contraseñas se bloqueó: "
                    + "ábrela otra vez con tu huella/PIN",
                    Toast.LENGTH_LONG).show();
        }
        return ok;
    }

    private AlertDialog showVaultChildDialog(AlertDialog.Builder builder) {
        AlertDialog dialog = builder.create();
        vaultChildDialogs.add(dialog);
        dialog.setOnDismissListener(d -> vaultChildDialogs.remove(dialog));
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().addFlags(
                    WindowManager.LayoutParams.FLAG_SECURE);
        }
        return dialog;
    }

    private void showPasswordVault() {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(dp(18), dp(8), dp(18), dp(12));
        outer.addView(hint("Cifradas en este teléfono. Sin nube. "
                + "Se bloquea al cerrar, al salir de la app o en "
                + "2 minutos."));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        outer.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                Math.min(dp(380), dp(Math.max(1, getResources()
                        .getConfiguration().screenHeightDp)) / 2)));
        Button add = goldButton("Agregar cuenta");
        setLeftIcon(add, "plus", GOLD_LIGHT, 20);
        outer.addView(add);
        Button lock = goldButton("Bloquear ahora");
        setLeftIcon(lock, "lock", GOLD_LIGHT, 20);
        outer.addView(lock);
        Button erase = goldButton("Borrar todas las contraseñas");
        setLeftIcon(erase, "trash", GOLD_LIGHT, 20);
        outer.addView(erase);
        vaultDialog = new AlertDialog.Builder(this)
                .setTitle("Contraseñas")
                .setView(outer)
                .setNegativeButton("Cerrar", null)
                .setOnDismissListener(d -> {
                    vaultUnlocked = false;
                    vaultUnlockedUntilMs = 0;
                    if (!privateMode) {
                        getWindow().clearFlags(
                                WindowManager.LayoutParams.FLAG_SECURE);
                    }
                })
                .create();
        Runnable[] renderRef = new Runnable[1];
        renderRef[0] = () -> {
            list.removeAllViews();
            java.util.List<PasswordVaultPolicy.Entry> entries;
            try {
                entries = PasswordVault.load(this);
            } catch (Exception e) {
                list.addView(hint("No se pudo abrir la bóveda. Puede "
                        + "que la llave del teléfono haya cambiado. "
                        + "No se muestra nada; puedes borrarla y empezar."));
                return;
            }
            if (entries.isEmpty()) {
                list.addView(hint("Todavía no guardas cuentas. "
                        + "Toca Agregar cuenta."));
                return;
            }
            for (PasswordVaultPolicy.Entry entry : entries) {
                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(dp(14), dp(12), dp(14), dp(12));
                card.setBackground(rounded(SURFACE_2, 18, CARD_STROKE, 1));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.topMargin = dp(10);
                card.setLayoutParams(lp);
                TextView site = text(entry.site, 16, Color.WHITE, true);
                site.setSingleLine(true);
                site.setEllipsize(TextUtils.TruncateAt.END);
                card.addView(site);
                TextView user = text(entry.user, 14, GRAY_TEXT, false);
                user.setSingleLine(true);
                user.setEllipsize(TextUtils.TruncateAt.END);
                card.addView(user);
                TextView pass = text("••••••••", 15, GOLD_LIGHT, true);
                pass.setSingleLine(true);
                pass.setEllipsize(TextUtils.TruncateAt.END);
                pass.setPadding(0, dp(4), 0, 0);
                card.addView(pass);
                LinearLayout actions = new LinearLayout(this);
                actions.setOrientation(LinearLayout.HORIZONTAL);
                Button reveal = goldButton("Ver");
                Button copy = goldButton("Copiar");
                Button delete = goldButton("Borrar");
                for (Button b : new Button[]{reveal, copy, delete}) {
                    b.setPadding(dp(4), dp(8), dp(4), dp(8));
                    fitButtonText(b, 12, 16);
                    LinearLayout.LayoutParams blp =
                            new LinearLayout.LayoutParams(0,
                                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                    blp.leftMargin = dp(4);
                    blp.rightMargin = dp(4);
                    b.setLayoutParams(blp);
                    actions.addView(b);
                }
                reveal.setOnClickListener(v -> {
                    if (!vaultStillUnlocked()) return;
                    boolean hidden = "••••••••".equals(
                            pass.getText().toString());
                    pass.setText(hidden ? entry.password : "••••••••");
                    reveal.setText(hidden ? "Ocultar" : "Ver");
                    if (hidden) {
                        handler.postDelayed(() -> {
                            pass.setText("••••••••");
                            reveal.setText("Ver");
                        }, 15000);
                    }
                });
                copy.setOnClickListener(v -> {
                    if (vaultStillUnlocked()) copyVaultPassword(entry);
                });
                delete.setOnClickListener(v -> {
                    if (!vaultStillUnlocked()) return;
                    showVaultChildDialog(new AlertDialog.Builder(this)
                        .setTitle("Borrar cuenta")
                        .setMessage("Se borra " + entry.site
                                + " de la bóveda. No se puede deshacer.")
                        .setNegativeButton("Cancelar", null)
                        .setPositiveButton("Borrar", (d, w) -> {
                            if (!vaultStillUnlocked()) return;
                            try {
                                java.util.List<PasswordVaultPolicy.Entry> now =
                                        PasswordVault.load(this);
                                now.removeIf(e -> e.id.equals(entry.id));
                                PasswordVault.save(this, now);
                                renderRef[0].run();
                            } catch (Exception e) {
                                Toast.makeText(this,
                                        "No se pudo borrar",
                                        Toast.LENGTH_SHORT).show();
                            }
                        }));
                });
                card.addView(actions);
                list.addView(card);
            }
        };
        add.setOnClickListener(v -> {
            if (vaultStillUnlocked()) showAddVaultEntry(renderRef[0]);
        });
        lock.setOnClickListener(v -> {
            vaultUnlocked = false;
            vaultUnlockedUntilMs = 0;
            if (vaultDialog != null) vaultDialog.dismiss();
            Toast.makeText(this, "Contraseñas bloqueado",
                    Toast.LENGTH_SHORT).show();
        });
        erase.setOnClickListener(v -> {
            if (!vaultStillUnlocked()) return;
            showVaultChildDialog(new AlertDialog.Builder(this)
                .setTitle("Borrar todas las contraseñas")
                .setMessage("Se borra la bóveda completa de este "
                        + "teléfono. No hay nube ni recuperación.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Borrar todo", (d, w) -> {
                    if (!vaultStillUnlocked()) return;
                    PasswordVault.erase(this);
                    vaultUnlocked = false;
                    if (vaultDialog != null) vaultDialog.dismiss();
                    Toast.makeText(this, "Contraseñas borradas",
                            Toast.LENGTH_SHORT).show();
                }));
        });
        renderRef[0].run();
        vaultDialog.show();
        long remainMs = vaultUnlockedUntilMs
                - System.currentTimeMillis();
        if (remainMs > 0) {
            handler.postDelayed(() -> {
                if (vaultDialog != null && vaultDialog.isShowing()
                        && System.currentTimeMillis()
                                >= vaultUnlockedUntilMs) {
                    vaultStillUnlocked();
                }
            }, remainMs + 100);
        }
        if (vaultDialog.getWindow() != null) {
            vaultDialog.getWindow().addFlags(
                    WindowManager.LayoutParams.FLAG_SECURE);
            vaultDialog.getWindow().setBackgroundDrawable(
                    rounded(Color.parseColor("#1E1E22"), 28, CARD_STROKE, 1));
        }
    }

    private void showAddVaultEntry(Runnable afterSave) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(8));
        EditText site = new EditText(this);
        site.setHint("Sitio o app, ej. banco");
        styleInput(site);
        String host = webView == null ? null
                : NetPolicy.browserHost(webView.getUrl());
        if (host != null) site.setText(host);
        EditText user = new EditText(this);
        user.setHint("Usuario o correo");
        styleInput(user);
        EditText pass = new EditText(this);
        pass.setHint("Contraseña");
        pass.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        styleInput(pass);
        box.addView(site);
        box.addView(user);
        box.addView(pass);
        box.addView(hint("Se cifra antes de guardarse. Nunca sale "
                + "de tu teléfono."));
        if (!vaultStillUnlocked()) return;
        AlertDialog.Builder addBuilder = new AlertDialog.Builder(this)
                .setTitle("Agregar cuenta")
                .setView(box)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar cifrada", null);
        AlertDialog addDialog = showVaultChildDialog(addBuilder);
        // Clic propio: si hay error el diálogo NO se cierra y no
        // se pierde lo tecleado.
        addDialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    if (!vaultStillUnlocked()) return;
                    String s = site.getText().toString();
                    String u = user.getText().toString();
                    String pw = pass.getText().toString();
                    String error = null;
                    if (s.trim().isEmpty() || u.trim().isEmpty()
                            || pw.isEmpty()) {
                        error = "Llena sitio, usuario y contraseña";
                    } else if (s.trim().length()
                            > PasswordVaultPolicy.MAX_SITE) {
                        error = "El sitio es demasiado largo (máximo "
                                + PasswordVaultPolicy.MAX_SITE
                                + " caracteres)";
                    } else if (u.trim().length()
                            > PasswordVaultPolicy.MAX_USER) {
                        error = "El usuario o correo es demasiado "
                                + "largo (máximo "
                                + PasswordVaultPolicy.MAX_USER
                                + " caracteres); no se cortó nada";
                    } else if (pw.length()
                            > PasswordVaultPolicy.MAX_PASSWORD) {
                        error = "La contraseña es demasiado larga";
                    }
                    if (error != null) {
                        Toast.makeText(this, error,
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    try {
                        java.util.List<PasswordVaultPolicy.Entry> entries =
                                PasswordVault.load(this);
                        if (entries.size() >= PasswordVaultPolicy.MAX_ENTRIES) {
                            Toast.makeText(this, "Bóveda llena",
                                    Toast.LENGTH_LONG).show();
                            return;
                        }
                        entries.add(0, new PasswordVaultPolicy.Entry(
                                java.util.UUID.randomUUID().toString(),
                                PasswordVaultPolicy.clean(s,
                                        PasswordVaultPolicy.MAX_SITE),
                                PasswordVaultPolicy.clean(u,
                                        PasswordVaultPolicy.MAX_USER), pw));
                        PasswordVault.save(this, entries);
                        pass.setText("");
                        addDialog.dismiss();
                        afterSave.run();
                        Toast.makeText(this, "Cuenta guardada cifrada",
                                Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, "No se pudo guardar cifrada",
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void copyVaultPassword(PasswordVaultPolicy.Entry entry) {
        try {
            android.content.ClipboardManager cm =
                    (android.content.ClipboardManager)
                            getSystemService(CLIPBOARD_SERVICE);
            android.content.ClipData clip =
                    android.content.ClipData.newPlainText(
                            "contraseña", entry.password);
            if (Build.VERSION.SDK_INT >= 33) {
                android.os.PersistableBundle extras =
                        new android.os.PersistableBundle();
                extras.putBoolean("android.content.extra.IS_SENSITIVE", true);
                clip.getDescription().setExtras(extras);
            }
            if (cm != null) cm.setPrimaryClip(clip);
            lastCopiedPassword = entry.password;
            Toast.makeText(this, "Contraseña copiada. Pégala y luego "
                    + "copia otra cosa para limpiarla.",
                    Toast.LENGTH_LONG).show();
            handler.postDelayed(() -> {
                try {
                    if (cm != null && cm.hasPrimaryClip()
                            && cm.getPrimaryClip() != null
                            && cm.getPrimaryClip().getItemCount() > 0
                            && entry.password.equals(String.valueOf(
                                    cm.getPrimaryClip().getItemAt(0)
                                            .coerceToText(this)))) {
                        cm.setPrimaryClip(android.content.ClipData
                                .newPlainText("", ""));
                    }
                } catch (Throwable ignored) {}
            }, 60000);
        } catch (Exception e) {
            Toast.makeText(this, "No se pudo copiar",
                    Toast.LENGTH_SHORT).show();
        }
    }

    // ---------- Favoritos e historial ----------
    private void saveFavorite() {
        String url = webView == null ? null : webView.getUrl();
        if (!V3Policy.isSavableUrl(url)) {
            Toast.makeText(this, "Abre primero una página para guardarla",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        if (privateMode) {
            Toast.makeText(this, "En incógnito no se guarda nada",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        String clean = V3Policy.sanitizedSavedUrl(url);
        if (clean != null && V3Policy.hasExactEntry(
                Prefs.favorites(this), clean)) {
            Prefs.setFavorites(this, V3Policy.removeEntry(
                    Prefs.favorites(this), clean));
            Toast.makeText(this, "Quitado de favoritos",
                    Toast.LENGTH_SHORT).show();
        } else {
            Prefs.setFavorites(this, V3Policy.addEntry(
                    Prefs.favorites(this), currentPageTitle, url, 100));
            Toast.makeText(this, "Guardado en favoritos",
                    Toast.LENGTH_SHORT).show();
        }
        updateBrowserChrome(url);
    }

    /** Caché de logos de favoritos acotada (64, LRU con reciclado). */
    private final Map<String, Bitmap> faviconCache =
            new java.util.LinkedHashMap<String, Bitmap>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(
                        Map.Entry<String, Bitmap> eldest) {
                    // Sin recycle(): ese logo puede estar en pantalla
                    // en historial/favoritos; soltar la referencia y
                    // que lo libere el sistema.
                    return size() > 64;
                }
            };

    private void clearFaviconCache() {
        // Sin recycle(): pueden estar visibles en un diálogo.
        faviconCache.clear();
        faviconInFlight.clear();
        faviconGeneration++;
    }

    private void showSavedList(final boolean favorites) {
        if (privateMode) {
            Toast.makeText(this, favorites
                    ? "En incógnito no se muestran tus favoritos"
                    : "En incógnito no se guarda historial",
                    Toast.LENGTH_LONG).show();
            return;
        }
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(dp(16), dp(8), dp(16), dp(8));
        EditText search = new EditText(this);
        search.setHint(favorites ? "Buscar en favoritos"
                : "Buscar en el historial");
        styleInput(search);
        outer.addView(search);
        TextView count = hint("");
        outer.addView(count);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        outer.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                Math.min(dp(430), dp(Math.max(1, getResources()
                        .getConfiguration().screenHeightDp)) / 2)));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(favorites ? "Favoritos" : "Historial")
                .setView(outer)
                .setNegativeButton("Cerrar", null)
                .create();
        Runnable[] renderRef = new Runnable[1];
        renderRef[0] = () -> {
            java.util.List<String[]> all = V3Policy.parseEntries(
                    favorites ? Prefs.favorites(this)
                            : Prefs.history(this));
            java.util.List<String[]> entries = FeaturePolicy.filterEntries(
                    all, search.getText().toString());
            count.setText(all.isEmpty()
                    ? (favorites ? "Todavía no tienes favoritos."
                            : "Sin historial todavía.")
                    : entries.size() + " de " + all.size()
                            + (favorites ? " favoritos" : " en el historial"));
            list.removeAllViews();
            if (entries.isEmpty()) {
                list.addView(hint(all.isEmpty()
                        ? "Aquí aparecerán tus páginas guardadas."
                        : "Nada coincide con esa búsqueda."));
                return;
            }
            for (final String[] entry : entries) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(6), dp(8), dp(2), dp(8));
                FrameLayout iconBox = new FrameLayout(this);
                iconBox.setBackground(rounded(SURFACE_2, 12, CARD_STROKE, 1));
                TextView letter = text(
                        BrowserHomePolicy.fallbackLetter(entry[0], entry[1]),
                        18, GOLD_LIGHT, true);
                letter.setGravity(Gravity.CENTER);
                iconBox.addView(letter, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT));
                ImageView logo = new ImageView(this);
                logo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                logo.setPadding(dp(6), dp(6), dp(6), dp(6));
                logo.setBackground(rounded(Color.WHITE, 12, CARD_STROKE, 1));
                logo.setVisibility(View.GONE);
                iconBox.addView(logo, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT));
                row.addView(iconBox,
                        new LinearLayout.LayoutParams(dp(44), dp(44)));
                LinearLayout texts = new LinearLayout(this);
                texts.setOrientation(LinearLayout.VERTICAL);
                texts.setPadding(dp(12), 0, 0, 0);
                TextView title = text(entry[0], 15, Color.WHITE, true);
                title.setMaxLines(1);
                title.setEllipsize(TextUtils.TruncateAt.END);
                TextView url = text(entry[1], 12, GRAY_TEXT, false);
                url.setMaxLines(1);
                url.setEllipsize(TextUtils.TruncateAt.END);
                texts.addView(title);
                texts.addView(url);
                row.addView(texts, new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                Button delete = browserIconButton("trash",
                        (favorites ? "Quitar favorito " : "Borrar del historial ")
                                + entry[0], 20);
                delete.setLayoutParams(new LinearLayout.LayoutParams(
                        dp(48), dp(48)));
                delete.setOnClickListener(v -> {
                    if (favorites) {
                        Prefs.setFavorites(this, V3Policy.removeEntry(
                                Prefs.favorites(this), entry[1]));
                    } else {
                        Prefs.setHistory(this, V3Policy.removeEntry(
                                Prefs.history(this), entry[1]));
                    }
                    renderRef[0].run();
                    Toast.makeText(this, favorites
                            ? "Quitado de favoritos"
                            : "Borrado del historial",
                            Toast.LENGTH_SHORT).show();
                });
                row.addView(delete);
                row.setOnClickListener(v -> {
                    dialog.dismiss();
                    showTab(1);
                    loadTabUrl(activeTab(), entry[1]);
                });
                list.addView(row);
                loadFavicon(entry[1], logo);
            }
        };
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(
                    CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(
                    CharSequence s, int a, int b, int c) {
                renderRef[0].run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        Button deleteAll = goldButton(favorites
                ? "Borrar todos los favoritos" : "Borrar todo el historial");
        setLeftIcon(deleteAll, "trash", GOLD_LIGHT, 20);
        deleteAll.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(favorites ? "Borrar favoritos" : "Borrar historial")
                .setMessage(favorites
                        ? "Se borran todos tus favoritos. No se puede deshacer."
                        : "Se borra todo el historial. No se puede deshacer.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Borrar todo", (d, w) -> {
                    if (favorites) Prefs.setFavorites(this, "");
                    else Prefs.clearHistory(this);
                    renderRef[0].run();
                    Toast.makeText(this, favorites
                            ? "Favoritos borrados" : "Historial borrado",
                            Toast.LENGTH_SHORT).show();
                })
                .show());
        outer.addView(deleteAll);
        renderRef[0].run();
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    rounded(Color.parseColor("#1E1E22"), 28, CARD_STROKE, 1));
        }
    }

    private static String humanBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        if (bytes < 1024L * 1024 * 1024) {
            return String.format(java.util.Locale.US, "%.1f MB",
                    bytes / 1048576.0);
        }
        return String.format(java.util.Locale.US, "%.2f GB",
                bytes / 1073741824.0);
    }

    /** Baja el logo de la página (su propio dominio); si no hay, letra. */
    private void loadFavicon(final String pageUrl, final ImageView logo) {
        // En incógnito no se pide logo a ningún sitio: eso revelaría
        // tu IP a dominios guardados sin que los abras.
        if (privateMode) return;
        String pageHost = NetPolicy.browserHost(pageUrl);
        if (pageHost != null && (isSecurityHost(pageHost)
                || BlockList.get().isCasinoBlocked(pageHost)
                || BlockList.get().isUserBlocked(pageHost))) return;
        final String favicon = BrowserHomePolicy.faviconUrl(pageUrl);
        if (favicon.isEmpty()) return;
        final int generation = faviconGeneration;
        Bitmap cached = faviconCache.get(favicon);
        if (cached != null) {
            logo.setImageBitmap(cached);
            logo.setVisibility(View.VISIBLE);
            return;
        }
        if (!faviconInFlight.add(favicon)) return;
        final String origin = favicon.substring(
                0, favicon.length() - "favicon.ico".length());
        new Thread(() -> {
            try { faviconSlots.acquire(); }
            catch (InterruptedException e) {
                faviconInFlight.remove(favicon);
                return;
            }
            try {
            // PNG primero (se decodifica seguro); .ico al final.
            String[] candidates = {origin + "apple-touch-icon.png",
                    origin + "favicon.png", favicon};
            Bitmap bitmap = null;
            for (String candidate : candidates) {
                bitmap = downloadBitmap(candidate);
                if (bitmap != null) break;
            }
            if (bitmap == null) return;
            final Bitmap found = bitmap;
            runOnUiThread(() -> {
                if (!activityAlive() || privateMode
                        || generation != faviconGeneration) {
                    if (!found.isRecycled()) found.recycle();
                    return;
                }
                faviconCache.put(favicon, found);
                logo.setImageBitmap(found);
                logo.setVisibility(View.VISIBLE);
            });
            } finally {
                faviconInFlight.remove(favicon);
                faviconSlots.release();
            }
        }, "navshield-favicon").start();
    }

    private Bitmap downloadBitmap(String url) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(4000);
            if (!url.startsWith("https://")) return null;
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Linux; Android) AppleWebKit/537.36");
            if (conn.getResponseCode() != 200) return null;
            // Tope de bytes y de píxeles: un logo gigante o una
            // imagen bomba no debe tumbar la app por memoria.
            if (conn.getContentLengthLong() > 512 * 1024) return null;
            java.io.ByteArrayOutputStream bos =
                    new java.io.ByteArrayOutputStream();
            try (InputStream in = conn.getInputStream()) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    bos.write(buf, 0, n);
                    if (bos.size() > 512 * 1024) return null;
                }
            }
            byte[] bytes = bos.toByteArray();
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0
                    || bounds.outWidth > 1024 || bounds.outHeight > 1024) {
                return null;
            }
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (Exception e) {
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    /** Columna de estadística limpia: cifra blanca completa arriba,
     *  etiqueta chica abajo. Sin cajita interior que robe ancho:
     *  cada columna usa todo su tercio y el tamaño sale de
     *  NumberFit, así nunca se corta ni se parte. */
    private TextView statBox(LinearLayout row, String label) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(2), dp(10), dp(2), dp(6));
        TextView value = text("0", 22, Color.WHITE, true);
        value.setGravity(Gravity.CENTER);
        autoSizeNumber(value, 13, 22);
        box.addView(value);
        TextView name = text(label.toUpperCase(Locale.US), 11, GRAY_TEXT, true);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, dp(4), 0, 0);
        fitSingleLineText(name, 9, 11);
        box.addView(name);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(box, lp);
        return value;
    }

    private TextView savingsBox(LinearLayout row, String label) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(6), dp(14), dp(6), dp(14));
        box.setBackground(rounded(SURFACE_2, 20, CARD_STROKE, 1));
        TextView value = text("0", 24, GOLD_LIGHT, true);
        value.setGravity(Gravity.CENTER);
        fitSingleLineText(value, 15, 24);
        box.addView(value);
        TextView name = text(label, 12, GRAY_TEXT, true);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, dp(5), 0, 0);
        box.addView(name);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = dp(5);
        lp.rightMargin = dp(5);
        row.addView(box, lp);
        return value;
    }

    // ---------- Registro y estadísticas ----------
    private LinearLayout buildLog() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(screenTitle("Registro",
                "Lo que NavShield Pro ha bloqueado por ti"));

        LinearLayout statsCard = card();
        statsCard.addView(cardTitle("shieldCheck", "Estadísticas"));
        LinearLayout statRow = new LinearLayout(this);
        statRow.setOrientation(LinearLayout.HORIZONTAL);
        statRow.setPadding(0, dp(10), 0, 0);
        statToday = statBox(statRow, "Hoy");
        statWeek = statBox(statRow, "Semana");
        statTotal = statBox(statRow, "Total");
        statsCard.addView(statRow);
        root.addView(statsCard);

        // Datos y tiempo ahorrados (estimado honesto, v4.0).
        LinearLayout savingsCard = card();
        savingsCard.addView(cardTitle("database", "Lo que te has ahorrado"));
        LinearLayout savingsRow = new LinearLayout(this);
        savingsRow.setOrientation(LinearLayout.HORIZONTAL);
        savingsRow.setPadding(0, dp(12), 0, 0);
        savingsDataText = savingsBox(savingsRow, "Datos (estimado)");
        savingsTimeText = savingsBox(savingsRow, "Tiempo (estimado)");
        savingsCard.addView(savingsRow);
        savingsCard.addView(hint("Estimado: cada anuncio o rastreador "
                + "bloqueado cuenta como unos 30 KB y un cuarto de "
                + "segundo que no bajaste ni esperaste."));
        root.addView(savingsCard);

        // Deshacer tras bloquear/permitir un dominio tocándolo.
        undoCard = card();
        undoCard.setBackground(rounded(GOLD_SOFT, 20, GOLD_DARK, 1));
        undoCard.setVisibility(View.GONE);
        undoText = text("", 14, Color.WHITE, true);
        undoCard.addView(undoText);
        Button undoButton = goldButton("Deshacer");
        setLeftIcon(undoButton, "undo", GOLD_LIGHT, 20);
        undoButton.setOnClickListener(v -> {
            if (undoAction != null) undoAction.run();
            undoAction = null;
            undoCard.setVisibility(View.GONE);
            buildWhitelist();
            buildDiscovered();
            lastUiState = "";
            refresh();
        });
        undoCard.addView(undoButton);
        root.addView(undoCard);

        // v4.3 Registro simple (pedido de Edgar con captura): a la
        // vista solo el resumen. «Lo que más se bloquea» y el detalle
        // técnico sitio por sitio van OCULTOS tras «Ver detalle».
        LinearLayout logCard = card();
        logCard.addView(cardTitle("history", "Resumen"));
        logSummaryText = text("", 15, Color.WHITE, true);
        logSummaryText.setPadding(0, dp(10), 0, 0);
        logCard.addView(logSummaryText);
        logCard.addView(hint("El detalle sitio por sitio está "
                + "guardado: ábrelo solo si quieres revisarlo o "
                + "bloquear/permitir un sitio tocándolo."));
        logDetailButton = goldButton("Ver detalle");
        setLeftIcon(logDetailButton, "list", GOLD_LIGHT, 20);
        logDetailButton.setOnClickListener(v -> {
            logDetailOpen = !logDetailOpen;
            logDetailBox.setVisibility(
                    logDetailOpen ? View.VISIBLE : View.GONE);
            logDetailButton.setText(
                    logDetailOpen ? "Ocultar detalle" : "Ver detalle");
            if (logDetailOpen) {
                buildTopRows();
                buildLogRows();
            }
        });
        logCard.addView(logDetailButton);
        Button clearLog = goldButton("Borrar Registro");
        setLeftIcon(clearLog, "trash", GOLD_LIGHT, 20);
        clearLog.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Borrar Registro")
                .setMessage("Se borra la actividad reciente, lo que "
                        + "más se bloquea y los candidatos aprendidos. "
                        + "El contador total no se toca. El Registro "
                        + "se guarda máximo 24 horas en tu teléfono.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Borrar Registro", (d, w) -> {
                    QueryLog.clear(this);
                    Stats.clearDomainHistory(this);
                    Prefs.clearLearned(this);
                    buildTopRows();
                    buildLogRows();
                    lastUiState = "";
                    refresh();
                    Toast.makeText(this, "Registro borrado",
                            Toast.LENGTH_SHORT).show();
                })
                .show());
        logCard.addView(clearLog);
        logDetailBox = new LinearLayout(this);
        logDetailBox.setOrientation(LinearLayout.VERTICAL);
        logDetailBox.setVisibility(View.GONE);
        // Lo que más se bloquea: dentro del detalle oculto.
        TextView topTitle = text("Lo que más se bloquea", 16,
                Color.WHITE, true);
        setLeftIcon(topTitle, "trophy", GOLD_LIGHT, 20);
        topTitle.setPadding(0, dp(14), 0, dp(4));
        logDetailBox.addView(topTitle);
        topBox = new LinearLayout(this);
        topBox.setOrientation(LinearLayout.VERTICAL);
        topBox.setPadding(0, dp(4), 0, dp(10));
        logDetailBox.addView(topBox);
        TextView activityTitle = text("Actividad reciente", 16,
                Color.WHITE, true);
        setLeftIcon(activityTitle, "history", GOLD_LIGHT, 20);
        activityTitle.setPadding(0, dp(6), 0, dp(8));
        logDetailBox.addView(activityTitle);
        logSearch = new EditText(this);
        logSearch.setHint("Buscar un sitio…");
        setLeftIcon(logSearch, "search", GRAY_TEXT, 19);
        styleInput(logSearch);
        logSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                lastUiState = "";
                refresh();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        logDetailBox.addView(logSearch);
        logBox = new LinearLayout(this);
        logBox.setOrientation(LinearLayout.VERTICAL);
        logBox.setPadding(0, dp(8), 0, 0);
        logDetailBox.addView(logBox);
        logCard.addView(logDetailBox);
        root.addView(logCard);
        return root;
    }

    private String logFilter() {
        return logSearch == null ? "" : logSearch.getText().toString().trim();
    }

    private String logString() {
        List<QueryLog.Entry> entries = QueryLog.snapshot(this, logFilter());
        StringBuilder sb = new StringBuilder();
        for (QueryLog.Entry e : entries) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(e.blocked ? "B " : "P ")
                    .append(e.time).append("  ").append(e.domain);
        }
        return sb.toString();
    }

    /**
     * Fila de Registro nivel tienda: ícono propio (o rango dorado),
     * dominio en medium legible y conteo en píldora dorada.
     * iconKind null = sin ícono; left = hora o rango.
     */
    private LinearLayout logRow(String iconKind, String left,
                                String middle, String right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(8), dp(10), dp(8));
        row.setMinimumHeight(dp(52));
        if (iconKind != null) {
            ImageView icon = new ImageView(this);
            icon.setImageDrawable(Icons.icon(this, iconKind,
                    "shieldCheck".equals(iconKind)
                            ? GOLD_LIGHT : GRAY_TEXT, 20));
            row.addView(icon, new LinearLayout.LayoutParams(dp(20), dp(20)));
        }
        if (left != null) {
            TextView l = text(left, 12, GRAY_TEXT, true);
            l.setSingleLine(true);
            l.setPadding(dp(iconKind == null ? 0 : 8), 0, 0, 0);
            row.addView(l);
        }
        TextView m = text(middle, 14, Color.WHITE, true);
        m.setSingleLine(true);
        m.setEllipsize(TextUtils.TruncateAt.END);
        m.setPadding(dp(10), 0, dp(8), 0);
        row.addView(m, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        if (right != null) {
            TextView r = text(right, 13, GOLD_LIGHT, true);
            r.setSingleLine(true);
            r.setGravity(Gravity.CENTER);
            r.setPadding(dp(10), dp(4), dp(10), dp(4));
            r.setBackground(rounded(GOLD_SOFT, 999, Color.TRANSPARENT, 0));
            row.addView(r);
        }
        return row;
    }

    private void buildTopRows() {
        if (topBox == null) return;
        topBox.removeAllViews();
        List<String[]> pairs = Stats.topBlockedPairs(this, 10);
        if (pairs.isEmpty()) {
            topBox.addView(hint("Todavía nada."));
            return;
        }
        for (int i = 0; i < pairs.size(); i++) {
            int count = 0;
            try { count = Integer.parseInt(pairs.get(i)[1]); }
            catch (Throwable ignored) {}
            LinearLayout row = logRow(null, String.valueOf(i + 1),
                    pairs.get(i)[0], "×" + fmt(count));
            makeDomainRowClickable(row, pairs.get(i)[0]);
            topBox.addView(row);
        }
    }

    private void buildLogRows() {
        if (logBox == null) return;
        logBox.removeAllViews();
        List<QueryLog.Entry> entries = QueryLog.snapshot(this, logFilter());
        if (entries.isEmpty()) {
            if (!logFilter().isEmpty()) {
                logBox.addView(hint("Ningún sitio coincide con tu búsqueda."));
                return;
            }
            // Respaldo tras actualizar de v3.6: el registro nuevo aún
            // no tiene entradas, pero Stats sí guardó los últimos
            // bloqueados. Mostrarlos en vez de "nada" con conteo > 0.
            String last = Stats.lastBlocked(this);
            if (last != null && !last.trim().isEmpty()) {
                for (String line : last.split("\n")) {
                    String t = line.trim();
                    int sp = t.indexOf("  ");
                    if (sp > 0) {
                        String domain = t.substring(sp).trim();
                        LinearLayout row = logRow("shieldCheck",
                                t.substring(0, sp), domain, "Bloqueado");
                        makeDomainRowClickable(row, domain);
                        logBox.addView(row);
                    } else if (!t.isEmpty()) {
                        LinearLayout row = logRow("shieldCheck", null, t,
                                "Bloqueado");
                        makeDomainRowClickable(row, t);
                        logBox.addView(row);
                    }
                }
                return;
            }
            logBox.addView(hint("Nada por aquí todavía. Enciende el bloqueador."));
            return;
        }
        for (QueryLog.Entry e : entries) {
            LinearLayout row = logRow(
                    e.blocked ? "shieldCheck" : "checkCircle",
                    e.time, e.domain,
                    e.blocked ? "Bloqueado" : "Permitido");
            makeDomainRowClickable(row, e.domain);
            logBox.addView(row);
        }
    }

    /** Fila del Registro tocable: bloquear/permitir al instante. */
    private void makeDomainRowClickable(LinearLayout row, String domain) {
        row.setBackground(new RippleDrawable(
                ColorStateList.valueOf(Color.parseColor("#44D4AF37")),
                rounded(Color.TRANSPARENT, 14, Color.TRANSPARENT, 0),
                rounded(Color.WHITE, 14, Color.WHITE, 0)));
        row.setContentDescription(domain
                + ". Toca para bloquearlo o permitirlo");
        row.setOnClickListener(v -> showDomainAction(domain));
    }

    /** Entradas de un conjunto que cubren al dominio (él mismo o un
     *  padre en lista blanca/bloqueados): esas son las que anulan la
     *  acción contraria y hay que quitarlas/ajustarlas. */
    private List<String> coveringEntries(Set<String> entries,
                                         String domain) {
        List<String> covering = new ArrayList<>();
        for (String entry : entries) {
            if (domain.equals(entry) || domain.endsWith("." + entry)) {
                covering.add(entry);
            }
        }
        return covering;
    }

    private void showDomainAction(String rawDomain) {
        String domain = Prefs.normalize(rawDomain);
        if (domain == null) return;
        BlockList.reloadWhitelist(this);
        boolean blocked = BlockList.get().isBlocked(domain)
                || BlockList.get().isCasinoBlocked(domain);
        boolean protectedRoot = V3Policy.isProtectedDomain(domain);
        // Un subdominio de anuncios de una raíz protegida (p. ej. los
        // anuncios de Draftea) sí se puede permitir; el núcleo no se
        // puede bloquear.
        boolean protectedForAction = protectedRoot && !blocked;
        boolean userBlocked = BlockList.get().isUserBlocked(domain);
        boolean userAllowed = BlockList.get().isUserAllowed(domain);
        int offer = DomainActionPolicy.offer(blocked, protectedForAction);
        String message = DomainActionPolicy.stateLabel(
                blocked, protectedForAction, userBlocked, userAllowed);
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(domain)
                .setMessage(message)
                .setNegativeButton("Cancelar", null);
        if (offer == DomainActionPolicy.OFFER_BLOCK) {
            builder.setMessage(message + "\n\nSi lo bloqueas, este sitio "
                    + "y sus subdominios dejarán de cargar en tus apps "
                    + "y en el navegador NavShield Pro.");
            builder.setPositiveButton("Bloquear", (d, w) -> {
                // Si un padre está en lista blanca, esa entrada anula
                // el bloqueo del subdominio: se quita (Deshacer la
                // devuelve tal cual).
                List<String> coveringAllow =
                        coveringEntries(Prefs.whitelist(this), domain);
                for (String entry : coveringAllow) {
                    Prefs.removeWhitelist(this, entry);
                }
                Prefs.addUserBlocked(this, domain);
                BlockList.reloadWhitelist(this);
                boolean applies = BlockList.get().isUserBlocked(domain)
                        && !BlockList.get().isUserAllowed(domain)
                        && (BlockList.get().isBlocked(domain)
                            || BlockList.get().isCasinoBlocked(domain));
                if (!applies) {
                    // No decir "Bloqueado" si no aplica de verdad.
                    Prefs.removeUserBlocked(this, domain);
                    for (String entry : coveringAllow) {
                        Prefs.addWhitelist(this, entry);
                    }
                    BlockList.reloadWhitelist(this);
                    Toast.makeText(this, "No se pudo bloquear " + domain
                            + ": sigue permitido. Revisa la lista "
                            + "blanca en Ajustes.",
                            Toast.LENGTH_LONG).show();
                    buildWhitelist();
                    lastUiState = "";
                    refresh();
                    return;
                }
                showUndo("Bloqueado: " + domain, () -> {
                    Prefs.removeUserBlocked(this, domain);
                    for (String entry : coveringAllow) {
                        Prefs.addWhitelist(this, entry);
                    }
                    BlockList.reloadWhitelist(this);
                });
            });
        } else if (offer == DomainActionPolicy.OFFER_ALLOW) {
            builder.setMessage(message + "\n\nSi lo permites, este sitio "
                    + "y sus subdominios pasarán aunque estén en las listas.");
            builder.setPositiveButton("Permitir", (d, w) -> {
                List<String> coveringBlock =
                        coveringEntries(Prefs.userBlocked(this), domain);
                boolean wasAllowed = Prefs.whitelist(this).contains(domain);
                for (String entry : coveringBlock) {
                    Prefs.removeUserBlocked(this, entry);
                }
                Prefs.addWhitelist(this, domain);
                BlockList.reloadWhitelist(this);
                boolean applies = BlockList.get().isUserAllowed(domain)
                        && !BlockList.get().isBlocked(domain)
                        && !BlockList.get().isCasinoBlocked(domain);
                if (!applies) {
                    if (!wasAllowed) Prefs.removeWhitelist(this, domain);
                    for (String entry : coveringBlock) {
                        Prefs.addUserBlocked(this, entry);
                    }
                    BlockList.reloadWhitelist(this);
                    Toast.makeText(this, "No se pudo permitir " + domain
                            + " del todo: una lista protegida lo "
                            + "sigue bloqueando.",
                            Toast.LENGTH_LONG).show();
                    buildWhitelist();
                    lastUiState = "";
                    refresh();
                    return;
                }
                showUndo("Permitido: " + domain, () -> {
                    if (!wasAllowed) Prefs.removeWhitelist(this, domain);
                    for (String entry : coveringBlock) {
                        Prefs.addUserBlocked(this, entry);
                    }
                    BlockList.reloadWhitelist(this);
                });
            });
        } else {
            builder.setPositiveButton("Entendido", null);
        }
        AlertDialog dialog = builder.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    rounded(Color.parseColor("#1E1E22"), 28, CARD_STROKE, 1));
        }
    }

    private void showUndo(String message, Runnable undo) {
        undoAction = undo;
        if (undoCard != null && undoText != null) {
            undoText.setText(message);
            undoCard.setVisibility(View.VISIBLE);
            final Runnable mine = undo;
            handler.postDelayed(() -> {
                if (undoAction == mine) {
                    undoAction = null;
                    undoCard.setVisibility(View.GONE);
                }
            }, 12000);
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        // Ajustes al día sin recrear la actividad.
        buildWhitelist();
        buildDiscovered();
        lastUiState = "";
        refresh();
    }

    // ---------- Ajustes ----------
    private LinearLayout buildSettings() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(screenTitle("Ajustes",
                "Tu bloqueo, a tu manera"));

        // App: versión y actualización desde GitHub
        LinearLayout appCard = card();
        appCard.addView(cardTitle("shieldCheck", "NavShield Pro "
                + AppUpdater.currentVersion(this)));
        appCard.addView(hint("Actualización desde la app: un toque descarga "
                + "la versión nueva de tu GitHub y abre el instalador de "
                + "Android. Nunca se instala en silencio."));
        settingsUpdateText = hint("");
        appCard.addView(settingsUpdateText);
        settingsUpdateButton = goldButton("Descargar e instalar");
        setLeftIcon(settingsUpdateButton, "download", GOLD_LIGHT, 20);
        settingsUpdateButton.setVisibility(View.GONE);
        settingsUpdateButton.setOnClickListener(v -> downloadAndInstallUpdate());
        appCard.addView(settingsUpdateButton);
        settingsUpdateProgress = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        settingsUpdateProgress.setMax(100);
        settingsUpdateProgress.setVisibility(View.GONE);
        appCard.addView(settingsUpdateProgress);
        Button checkUpdate = goldButton("Buscar actualización");
        checkUpdate.setOnClickListener(v -> checkAppUpdate(true));
        appCard.addView(checkUpdate);
        settingsReleaseButton = goldButton("Ver en GitHub");
        settingsReleaseButton.setVisibility(View.GONE);
        settingsReleaseButton.setOnClickListener(v -> openReleasePage());
        appCard.addView(settingsReleaseButton);
        root.addView(appCard);

        // Seguridad anti-phishing/minería
        LinearLayout secCard = card();
        LinearLayout secRow = new LinearLayout(this);
        secRow.setOrientation(LinearLayout.HORIZONTAL);
        secRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView secLabel = text("Anti-phishing y anti-minería", 16, Color.WHITE, true);
        setLeftIcon(secLabel, "shieldCheck", GOLD_LIGHT, 20);
        secRow.addView(secLabel, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Switch secSwitch = new Switch(this);
        styleSwitch(secSwitch);
        secSwitch.setContentDescription("Anti-phishing y anti-minería");
        secSwitch.setChecked(Prefs.securityOn(this));
        secSwitch.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setSecurityOn(this, checked);
            securityOnCache = checked;
            securityOnCacheMs = System.currentTimeMillis();
            Toast.makeText(this, checked
                    ? "Seguridad encendida: sitios falsos y minería bloqueados"
                    : "Seguridad apagada", Toast.LENGTH_LONG).show();
        });
        secLabel.setOnClickListener(v -> secSwitch.toggle());
        secRow.addView(secSwitch);
        secCard.addView(secRow);
        secCard.addView(hint("Bloquea sitios falsos que roban contraseñas y "
                + "páginas que minan con tu teléfono. Bancos y redes nunca "
                + "se bloquean por esta lista."));
        root.addView(secCard);

        // Listas
        LinearLayout listCard = card();
        listCard.addView(cardTitle("clipboard", "Listas"));
        listCard.addView(hint("Los sitios de anuncios que se bloquean. Se actualizan solas cada semana con WiFi; con datos, toca Actualizar ahora."));
        listInfoText = text("", 13, GRAY_TEXT, false);
        listInfoText.setPadding(0, dp(8), 0, 0);
        listInfoText.setLineSpacing(dp(3), 1.0f);
        listCard.addView(listInfoText);
        updateButton = goldButton("Actualizar ahora");
        updateButton.setOnClickListener(v -> {
            updateButton.setEnabled(false);
            updateButton.setText("Actualizando…");
            ListUpdater.updateAsync(this, (ok, msg) -> runOnUiThread(() -> {
                // Solo avisar si sigue en Ajustes: nada de toast
                // asustando encima de un video (captura de Edgar).
                if (currentTab == 3) {
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                }
                updateButton.setEnabled(true);
                updateButton.setText("Actualizar ahora");
                lastUiState = "";
                refresh();
            }));
        });
        listCard.addView(updateButton);
        // Bloqueo completo + aprendizaje local (v3.4)
        LinearLayout fullRow = new LinearLayout(this);
        fullRow.setOrientation(LinearLayout.HORIZONTAL);
        fullRow.setGravity(Gravity.CENTER_VERTICAL);
        fullRow.setPadding(0, dp(10), 0, 0);
        TextView fullLabel = text("Bloqueo completo", 16, Color.WHITE, true);
        setLeftIcon(fullLabel, "shield", GOLD_LIGHT, 20);
        fullRow.addView(fullLabel, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Switch fullSwitch = new Switch(this);
        styleSwitch(fullSwitch);
        fullSwitch.setContentDescription("Bloqueo completo");
        fullSwitch.setChecked(Prefs.fullBlockOn(this));
        fullSwitch.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setFullBlockOn(this, checked);
            // v3.7: el cambio aplica al instante. Apagar baja a la
            // lista ligera ya (antes no hacía nada); encender usa la
            // grande guardada mientras se actualiza en línea.
            new Thread(() -> {
                BlockList.get().reload(this);
                runOnUiThread(() -> {
                    lastUiState = "";
                    refresh();
                    Toast.makeText(this, checked
                            ? "Bloqueo completo encendido: "
                                    + fmt(BlockList.get().size())
                                    + " sitios. Actualizando listas grandes…"
                            : "Bloqueo normal: lista ligera de "
                                    + fmt(BlockList.get().size()) + " sitios.",
                            Toast.LENGTH_LONG).show();
                });
            }, "egx-list-reload").start();
            if (checked) ListUpdater.updateAsync(this, (ok, msg) ->
                    runOnUiThread(() -> { lastUiState = ""; refresh(); }));
        });
        fullLabel.setOnClickListener(v -> fullSwitch.toggle());
        fullRow.addView(fullSwitch);
        listCard.addView(fullRow);
        listCard.addView(hint("Usa las listas públicas más grandes (cientos de miles de sitios de anuncios, casinos y apuestas). Se descargan en tu teléfono; bancos, redes y gobierno nunca se bloquean."));
        LinearLayout learnRow = new LinearLayout(this);
        learnRow.setOrientation(LinearLayout.HORIZONTAL);
        learnRow.setGravity(Gravity.CENTER_VERTICAL);
        learnRow.setPadding(0, dp(10), 0, 0);
        TextView learnLabel = text("Aprender solo", 16, Color.WHITE, true);
        setLeftIcon(learnLabel, "spark", GOLD_LIGHT, 20);
        learnRow.addView(learnLabel, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Switch learnSwitch = new Switch(this);
        styleSwitch(learnSwitch);
        learnSwitch.setContentDescription("Aprender solo");
        learnSwitch.setChecked(Prefs.learnOn(this));
        learnSwitch.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setLearnOn(this, checked);
            Toast.makeText(this, checked
                    ? "NavShield Pro aprende en tu teléfono. Nada se manda a internet."
                    : "Aprendizaje apagado.", Toast.LENGTH_LONG).show();
        });
        learnLabel.setOnClickListener(v -> learnSwitch.toggle());
        learnRow.addView(learnSwitch);
        listCard.addView(learnRow);
        listCard.addView(hint("Descubre sitios con pinta de anuncio que se repiten. Solo bloquea solo lo obvio; lo demás te lo pregunta aquí abajo. Todo queda en tu teléfono y se puede borrar."));
        listCard.addView(cardTitle("search", "Descubiertos"));
        discoveredBox = new LinearLayout(this);
        discoveredBox.setOrientation(LinearLayout.VERTICAL);
        listCard.addView(discoveredBox);
        buildDiscovered();
        Button clearLearned = goldButton("Borrar lo aprendido");
        clearLearned.setOnClickListener(v -> {
            Prefs.clearLearned(this);
            buildDiscovered();
            Toast.makeText(this, "Listo, se borró lo aprendido", Toast.LENGTH_SHORT).show();
        });
        listCard.addView(clearLearned);
        root.addView(listCard);

        // Lista blanca
        LinearLayout whiteCard = card();
        whiteCard.addView(cardTitle("checkCircle", "Lista blanca"));
        whiteCard.addView(hint("Sitios que nunca se bloquean, por si alguno deja de cargar."));
        whitelistInput = new EditText(this);
        whitelistInput.setHint("Escribe un sitio, ej. ejemplo.com");
        styleInput(whitelistInput);
        whiteCard.addView(whitelistInput);
        Button addWhite = goldButton("Agregar");
        addWhite.setOnClickListener(v -> {
            String raw = whitelistInput.getText().toString();
            if (Prefs.addWhitelist(this, raw)) {
                whitelistInput.setText("");
                buildWhitelist();
                Toast.makeText(this, "Listo, ese sitio ya no se bloquea", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Escribe un sitio válido, ej. ejemplo.com",
                        Toast.LENGTH_SHORT).show();
            }
        });
        whiteCard.addView(addWhite);
        whitelistBox = new LinearLayout(this);
        whitelistBox.setOrientation(LinearLayout.VERTICAL);
        whiteCard.addView(whitelistBox);
        buildWhitelist();
        root.addView(whiteCard);

        // Apps excluidas
        LinearLayout appsCard = card();
        appsCard.addView(cardTitle("phone", "Apps excluidas"));
        appsCard.addView(hint("Enciende las apps que no quieres que se filtren, por si alguna deja de funcionar. Quitarle internet a una app (firewall total) es la siguiente fase: exige otro túnel y no se finge aquí para no arriesgar tu internet."));
        appsBox = new LinearLayout(this);
        appsBox.setOrientation(LinearLayout.VERTICAL);
        appsCard.addView(appsBox);
        root.addView(appsCard);

        // DNS upstream
        LinearLayout dnsCard = card();
        dnsCard.addView(cardTitle("globe", "Servidor DNS"));
        dnsCard.addView(hint("Quién responde cuando una app busca un sitio. Si no sabes, deja Cloudflare."));
        dnsBox = new LinearLayout(this);
        dnsBox.setOrientation(LinearLayout.VERTICAL);
        dnsCard.addView(dnsBox);
        buildDnsOptions();
        LinearLayout dohRow = new LinearLayout(this);
        dohRow.setOrientation(LinearLayout.HORIZONTAL);
        dohRow.setGravity(Gravity.CENTER_VERTICAL);
        dohRow.setPadding(0, dp(10), 0, 0);
        TextView dohLabel = text("Que tu proveedor no vea los sitios",
                16, Color.WHITE, true);
        setLeftIcon(dohLabel, "lock", GOLD_LIGHT, 20);
        dohRow.addView(dohLabel, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Switch dohSwitch = new Switch(this);
        styleSwitch(dohSwitch);
        dohSwitch.setContentDescription("Que tu proveedor no vea los sitios");
        dohSwitch.setChecked(Prefs.dohOn(this));
        dohSwitch.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setDohOn(this, checked);
            Toast.makeText(this, checked
                    ? "Encendido: tu proveedor no ve los sitios que visitas. Si falla, usa el normal solo."
                    : "Apagado: tu proveedor puede ver los sitios que buscas", Toast.LENGTH_LONG).show();
        });
        dohLabel.setOnClickListener(v -> dohSwitch.toggle());
        dohRow.addView(dohSwitch);
        dnsCard.addView(dohRow);
        dnsCard.addView(hint("DNS cifrado encendido: tu proveedor de "
                + "internet no ve los sitios que visitas. El servidor "
                + "DNS elegido sí recibe la consulta cifrada para "
                + "responderla. Si el cifrado falla, NavShield Pro usa "
                + "el DNS normal solo para no dejarte sin internet."));
        LinearLayout antiRow = new LinearLayout(this);
        antiRow.setOrientation(LinearLayout.HORIZONTAL);
        antiRow.setGravity(Gravity.CENTER_VERTICAL);
        antiRow.setPadding(0, dp(10), 0, 0);
        TextView antiLabel = text("Anti-salto de navegadores", 16, Color.WHITE, true);
        setLeftIcon(antiLabel, "shield", GOLD_LIGHT, 20);
        antiRow.addView(antiLabel, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Switch antiSwitch = new Switch(this);
        styleSwitch(antiSwitch);
        antiSwitch.setContentDescription("Anti-salto de navegadores");
        antiSwitch.setChecked(Prefs.antiBypassOn(this));
        antiSwitch.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setAntiBypassOn(this, checked);
            if (AdBlockVpnService.running) {
                sendServiceAction(AdBlockVpnService.ACTION_RESTART);
            }
            Toast.makeText(this, checked
                    ? "Anti-salto encendido: el navegador ya no se brinca el filtro"
                    : "Anti-salto apagado", Toast.LENGTH_LONG).show();
        });
        antiLabel.setOnClickListener(v -> antiSwitch.toggle());
        antiRow.addView(antiSwitch);
        dnsCard.addView(antiRow);
        dnsCard.addView(hint("Algunos navegadores con DNS seguro se "
                + "brincaban el bloqueo. Esto frena solo los nombres e IPs "
                + "de ese DNS cifrado para que caigan al filtro de NavShield Pro, "
                + "sin tocar tu internet normal. Si una prueba sigue baja: "
                + "en tu navegador abre Ajustes → Privacidad y seguridad → "
                + "Usar DNS seguro → Desactivado, cierra y abre el navegador "
                + "y repite la prueba. También prueba en el navegador de "
                + "NavShield Pro, donde el escudo cuenta los bloqueados."));
        Button browserSettings = goldButton("Abrir ajustes de red");
        browserSettings.setOnClickListener(v -> openVpnOrNetworkSettings());
        dnsCard.addView(browserSettings);
        root.addView(dnsCard);

        // Navegador: buscador, anti-rastreo y borrado de datos
        LinearLayout browserCard = card();
        browserCard.addView(cardTitle("compass", "Navegador"));
        browserCard.addView(hint("Buscador cuando escribes texto en el "
                + "navegador. El anti-rastreo ya viene encendido: la lista "
                + "de bloqueo frena rastreadores y las cookies de terceros "
                + "están apagadas. En el menú del navegador están "
                + "Incógnito, Historial con buscador, Captura de página "
                + "completa y Contraseñas."));
        searchBox = new LinearLayout(this);
        searchBox.setOrientation(LinearLayout.VERTICAL);
        browserCard.addView(searchBox);
        buildSearchOptions();
        Button clearBrowser = goldButton("Borrar datos del navegador");
        setLeftIcon(clearBrowser, "trash", GOLD_LIGHT, 20);
        clearBrowser.setOnClickListener(v -> confirmClearBrowserData());
        browserCard.addView(clearBrowser);
        Button historyButton = goldButton("Historial");
        setLeftIcon(historyButton, "history", GOLD_LIGHT, 20);
        historyButton.setOnClickListener(v -> showSavedList(false));
        browserCard.addView(historyButton);
        root.addView(browserCard);

        // Contraseñas locales opcionales + privacidad honesta.
        LinearLayout vaultCard = card();
        vaultCard.addView(cardTitle("key", "Contraseñas"));
        vaultCard.addView(hint("Solo si tú quieres. Cifradas en este "
                + "teléfono, sin nube, con tu huella, PIN o patrón. "
                + "No se autocompletan solas en esta versión."));
        Button vaultButton = goldButton("Abrir contraseñas");
        setLeftIcon(vaultButton, "lock", GOLD_LIGHT, 20);
        vaultButton.setOnClickListener(v -> openPasswordVault());
        vaultCard.addView(vaultButton);
        root.addView(vaultCard);

        LinearLayout privacyCard = card();
        privacyCard.addView(cardTitle("eyeOff", "Privacidad"));
        privacyCard.addView(hint("NavShield Pro no tiene cuentas ni "
                + "rastreo propio y no vende datos. El filtro trabaja "
                + "en tu teléfono. Solo sale internet para lo que tú "
                + "abres, actualizar listas/app, resolver DNS con el "
                + "servidor elegido y funciones que tú tocas como "
                + "Traducir o voz. Historial, Registro y aprendizaje "
                + "quedan en tu teléfono; en Incógnito no se guardan. "
                + "Descargas y capturas que guardes quedan en tu "
                + "teléfono. No cambia tu país ni tu IP: no es una VPN "
                + "de otro país. La protección anti-phishing sigue "
                + "activa aunque pauses o apagues el bloqueador. "
                + "El Registro se guarda máximo 24 horas y se puede "
                + "borrar en Registro."));
        root.addView(privacyCard);

        // Arranque automático
        LinearLayout bootCard = card();
        LinearLayout bootRow = new LinearLayout(this);
        bootRow.setOrientation(LinearLayout.HORIZONTAL);
        bootRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView bootLabel = text("Encender al reiniciar", 16, Color.WHITE, true);
        setLeftIcon(bootLabel, "update", GOLD_LIGHT, 20);
        bootRow.addView(bootLabel, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        autoStartSwitch = new Switch(this);
        styleSwitch(autoStartSwitch);
        autoStartSwitch.setContentDescription("Encender al reiniciar");
        autoStartSwitch.setChecked(Prefs.autoStart(this));
        autoStartSwitch.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setAutoStart(this, checked);
            if (checked && VpnService.prepare(this) != null) {
                Toast.makeText(this,
                        "Primero enciende el bloqueador una vez y acepta el permiso",
                        Toast.LENGTH_LONG).show();
            }
        });
        bootLabel.setOnClickListener(v -> autoStartSwitch.toggle());
        bootRow.addView(autoStartSwitch);
        bootCard.addView(bootRow);
        bootCard.addView(hint("Al prender tu teléfono, el bloqueador se enciende solo."));
        root.addView(bootCard);

        // Aviso: bloqueo sin VPN corta el internet al apagar NavShield Pro
        LinearLayout netCard = card();
        netCard.addView(cardTitle("wifi", "Si se va el internet"));
        TextView netHint = text("En Ajustes del teléfono \u2192 VPN \u2192 NavShield Pro, "
                + "NO actives \u201cBloquear conexiones sin VPN\u201d: si está activo, "
                + "al apagar NavShield Pro tu teléfono se queda sin internet. "
                + "Déjalo apagado.", 12, GRAY_TEXT, false);
        netHint.setPadding(0, dp(4), 0, 0);
        netHint.setLineSpacing(dp(3), 1.0f);
        netCard.addView(netHint);
        Button netButton = goldButton("Revisar ajustes de VPN");
        netButton.setOnClickListener(v -> openVpnOrNetworkSettings());
        netCard.addView(netButton);
        root.addView(netCard);

        // Reinicio de contador
        LinearLayout counterCard = card();
        counterCard.addView(cardTitle("hash", "Contador"));
        counterCard.addView(hint("Pone en cero los contadores de anuncios bloqueados."));
        Button resetCounter = goldButton("Reiniciar contador");
        resetCounter.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Reiniciar contador")
                .setMessage("¿Poner el contador en cero? No se puede deshacer.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Reiniciar", (d, w) -> {
                    Stats.reset(this);
                    QueryLog.clear(this);
                    browserBlocked.set(0);
                    for (BrowserTab t : browserTabs) t.blocked.set(0);
                    EgxWidget.refresh(this);
                    lastUiState = "";
                    refresh();
                    Toast.makeText(this, "Contador en cero", Toast.LENGTH_SHORT).show();
                })
                .show());
        counterCard.addView(resetCounter);
        root.addView(counterCard);

        // Acerca de / Creador, al final de Ajustes.
        LinearLayout aboutCard = card();
        ImageView aboutLogo = new ImageView(this);
        aboutLogo.setImageResource(R.drawable.ic_launcher_foreground);
        aboutLogo.setContentDescription("Logo de NavShield Pro");
        LinearLayout.LayoutParams aboutLogoLp =
                new LinearLayout.LayoutParams(dp(64), dp(64));
        aboutLogoLp.gravity = Gravity.CENTER_HORIZONTAL;
        aboutLogo.setLayoutParams(aboutLogoLp);
        aboutCard.addView(aboutLogo);
        TextView aboutTitle = text("NavShield Pro", 20, Color.WHITE, true);
        aboutTitle.setGravity(Gravity.CENTER);
        aboutCard.addView(aboutTitle);
        TextView about = text(
                "NavShield Pro" + "\n" + "Ayuda a bloquear anuncios y rastreadores en tu teléfono, gratis" + "\n"
                + "Bloqueador de anuncios para todo el teléfono" + "\n"
                + "Creador: Edgar Giovani Escamilla (@_egxgio)" + "\n"
                + "Proyecto personal en desarrollo." + "\n"
                + "Marcas y logos de otros sitios pertenecen a sus dueños; "
                + "se muestran solo como acceso directo, sin afiliación." + "\n"
                + "Desarrollado en Java para Android" + "\n"
                + "(Android SDK \u00b7 VpnService)" + "\n"
                + "Versi\u00f3n " + AppUpdater.currentVersion(this),
                12, GRAY_TEXT, false);
        about.setGravity(Gravity.CENTER);
        about.setPadding(0, dp(8), 0, 0);
        about.setLineSpacing(dp(2), 1.0f);
        aboutCard.addView(about);
        root.addView(aboutCard);

        // Ajustes limpio y ordenado: secciones largas cerradas, se
        // abren al tocar. A la vista quedan la versión, seguridad y
        // encender al reiniciar (cortas y de un toque).
        makeCollapsible(listCard,
                "Listas de bloqueo, bloqueo completo y descubiertos. Toca para abrir.");
        makeCollapsible(whiteCard,
                "Sitios que nunca se bloquean. Toca para abrir.");
        makeCollapsible(appsCard,
                "Apps que no se filtran, con su ícono. Toca para abrir.",
                () -> { if (!appsLoaded) loadApps(); });
        makeCollapsible(dnsCard,
                "Servidor DNS, DNS cifrado y anti-salto. Toca para abrir.");
        makeCollapsible(browserCard,
                "Buscador, historial y borrar datos. Toca para abrir.");
        makeCollapsible(vaultCard,
                "Cifradas en tu teléfono, solo si tú quieres. Toca para abrir.");
        makeCollapsible(privacyCard,
                "Qué guarda y qué no guarda NavShield Pro. Toca para abrir.");
        makeCollapsible(netCard,
                "Qué revisar si te quedas sin internet. Toca para abrir.");
        makeCollapsible(counterCard,
                "Poner el contador en cero. Toca para abrir.");
        return root;
    }

    private void buildSearchOptions() {
        searchBox.removeAllViews();
        int selected = Prefs.searchIndex(this);
        for (int i = 0; i < Prefs.SEARCH_NAMES.length; i++) {
            final int idx = i;
            Button b = goldButton(Prefs.SEARCH_NAMES[i]);
            if (i == selected) {
                setLeftIcon(b, "check", Color.BLACK, 19);
            }
            if (i == selected) {
                b.setTextColor(Color.BLACK);
                GradientDrawable bg = rounded(GOLD, 12, GOLD, 0);
                b.setBackground(bg);
            }
            b.setOnClickListener(v -> {
                Prefs.setSearchIndex(this, idx);
                buildSearchOptions();
                Toast.makeText(this, "Buscador: " + Prefs.SEARCH_NAMES[idx],
                        Toast.LENGTH_SHORT).show();
            });
            searchBox.addView(b);
        }
    }

    private void buildDnsOptions() {
        dnsBox.removeAllViews();
        int selected = Prefs.dnsIndex(this);
        for (int i = 0; i < Prefs.DNS_NAMES.length; i++) {
            final int idx = i;
            Button b = goldButton(Prefs.DNS_NAMES[i]
                    + "  (" + Prefs.DNS_SERVERS[i][0] + ")");
            if (i == selected) {
                setLeftIcon(b, "check", Color.BLACK, 19);
            }
            if (i == selected) {
                // El elegido se ve lleno de dorado, imposible confundirlo.
                GradientDrawable sel = rounded(GOLD, 12, GOLD, 0);
                GradientDrawable mask = rounded(Color.WHITE, 12, Color.WHITE, 0);
                b.setBackground(new RippleDrawable(
                        ColorStateList.valueOf(Color.parseColor("#55000000")), sel, mask));
                b.setTextColor(Color.BLACK);
            }
            b.setOnClickListener(v -> {
                Prefs.setDnsIndex(this, idx);
                buildDnsOptions();
                Toast.makeText(this, "Servidor DNS: " + Prefs.DNS_NAMES[idx],
                        Toast.LENGTH_SHORT).show();
            });
            dnsBox.addView(b);
        }
    }

    private void buildDiscovered() {
        if (discoveredBox == null) return;
        discoveredBox.removeAllViews();
        java.util.Map<String,Integer> cand = Prefs.candidates(this);
        List<String> show = new ArrayList<>();
        for (java.util.Map.Entry<String,Integer> e : cand.entrySet()) {
            if (LearnPolicy.isCandidate(e.getKey(), e.getValue())) show.add(e.getKey());
        }
        Collections.sort(show);
        List<String> learned = new ArrayList<>(Prefs.learned(this));
        Collections.sort(learned);
        if (show.isEmpty() && learned.isEmpty()) {
            TextView empty = text("Todavía nada. Conforme uses tus apps, aquí aparecerán los sitios sospechosos que se repitan.", 12, GRAY_TEXT, false);
            empty.setPadding(0, dp(8), 0, 0);
            discoveredBox.addView(empty);
            return;
        }
        // Tope de filas: miles de aprendidos no deben trabar Ajustes.
        int shownRows = 0;
        for (String domain : show) {
            if (shownRows++ >= 100) break;
            discoveredBox.addView(discoveredRow(domain, false));
        }
        for (String domain : learned) {
            if (shownRows++ >= 100) break;
            discoveredBox.addView(discoveredRow(domain, true));
        }
        int totalRows = show.size() + learned.size();
        if (totalRows > 100) {
            discoveredBox.addView(hint("Y " + (totalRows - 100)
                    + " más (se muestran los primeros 100)."));
        }
    }

    private LinearLayout discoveredRow(String domain, boolean alreadyBlocked) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, 0);
        TextView label = text(domain, 13, Color.WHITE, false);
        setLeftIcon(label, alreadyBlocked ? "ban" : "question",
                alreadyBlocked ? RED : GOLD_LIGHT, 18);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(label, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        if (alreadyBlocked) {
            Button remove = new Button(this);
            remove.setText("Quitar");
            remove.setSingleLine(true);
            remove.setPadding(dp(8), 0, dp(8), 0);
            fitButtonText(remove, 12, 14);
            remove.setOnClickListener(v -> {
                Prefs.removeLearned(this, domain);
                buildDiscovered();
            });
            row.addView(remove);
        } else {
            Button block = new Button(this);
            block.setText("Bloquear");
            block.setSingleLine(true);
            block.setPadding(dp(8), 0, dp(8), 0);
            fitButtonText(block, 12, 14);
            block.setOnClickListener(v -> {
                Prefs.addLearned(this, domain);
                Prefs.forgetCandidate(this, domain);
                buildDiscovered();
                Toast.makeText(this, "Bloqueado: " + domain, Toast.LENGTH_SHORT).show();
            });
            row.addView(block);
            Button allow = new Button(this);
            allow.setText("Permitir");
            allow.setSingleLine(true);
            allow.setPadding(dp(8), 0, dp(8), 0);
            fitButtonText(allow, 12, 14);
            allow.setOnClickListener(v -> {
                Prefs.dismissCandidate(this, domain);
                Prefs.forgetCandidate(this, domain);
                buildDiscovered();
            });
            row.addView(allow);
        }
        return row;
    }

    private void buildWhitelist() {
        if (whitelistBox == null) return;
        whitelistBox.removeAllViews();
        List<String> items = new ArrayList<>(Prefs.whitelist(this));
        Collections.sort(items);
        if (items.isEmpty()) {
            TextView empty = text("Todavía no agregas ninguno.", 13, GRAY_TEXT, false);
            empty.setPadding(0, dp(8), 0, 0);
            whitelistBox.addView(empty);
        }
        for (String domain : items) {
            whitelistBox.addView(userDomainRow(domain, () -> {
                Prefs.removeWhitelist(this, domain);
                buildWhitelist();
                lastUiState = "";
                refresh();
            }));
        }
        // v4.0: sitios que el usuario bloqueó tocando el Registro.
        List<String> blocked = new ArrayList<>(Prefs.userBlocked(this));
        Collections.sort(blocked);
        if (!blocked.isEmpty()) {
            TextView heading = text("Bloqueados por ti", 15, Color.WHITE, true);
            setLeftIcon(heading, "ban", RED, 19);
            heading.setPadding(0, dp(16), 0, dp(4));
            whitelistBox.addView(heading);
            whitelistBox.addView(hint("Los bloqueaste desde el Registro. "
                    + "Quita uno para que vuelva a cargar."));
            for (String domain : blocked) {
                whitelistBox.addView(userDomainRow(domain, () -> {
                    Prefs.removeUserBlocked(this, domain);
                    buildWhitelist();
                    lastUiState = "";
                    refresh();
                }));
            }
        }
    }

    private LinearLayout userDomainRow(String label, Runnable onRemove) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(4), dp(4), dp(4));
        row.setMinimumHeight(dp(52));
        row.setBackground(rounded(SURFACE_2, 16, CARD_STROKE, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        row.setLayoutParams(lp);
        TextView text = text(label, 14, Color.WHITE, false);
        text.setSingleLine(true);
        text.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(text, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Button remove = new Button(this);
        remove.setText("Quitar");
        remove.setTextSize(13);
        remove.setSingleLine(true);
        remove.setPadding(dp(8), 0, dp(8), 0);
        fitButtonText(remove, 11, 13);
        remove.setMinHeight(dp(48));
        remove.setAllCaps(false);
        remove.setTextColor(RED);
        remove.setBackgroundColor(Color.TRANSPARENT);
        remove.setStateListAnimator(null);
        remove.setOnClickListener(v -> onRemove.run());
        row.addView(remove);
        return row;
    }

    /** Apps con lanzador (sin QUERY_ALL_PACKAGES) para excluir del filtro.
     *  Cada app con su ícono real y buscador; el reinicio del túnel se
     *  agrupa (debounce) para no cortar internet por cada toque. */
    private void loadApps() {
        appsLoaded = true;
        TextView loading = text("Cargando apps…", 13, GRAY_TEXT, false);
        loading.setPadding(0, dp(8), 0, 0);
        appsBox.addView(loading);
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            Intent main = new Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(main, 0);
            List<Object[]> apps = new ArrayList<>(); // [nombre, paquete, ícono]
            Set<String> seen = new java.util.HashSet<>();
            for (ResolveInfo ri : resolved) {
                String pkg = ri.activityInfo.packageName;
                if (pkg.equals(getPackageName()) || !seen.add(pkg)) continue;
                CharSequence label = ri.loadLabel(pm);
                Drawable icon = null;
                try { icon = ri.loadIcon(pm); } catch (Throwable ignored) {}
                if (icon == null) {
                    try { icon = pm.getApplicationIcon(pkg); }
                    catch (Throwable ignored) {}
                }
                apps.add(new Object[]{
                        label == null ? pkg : label.toString(), pkg, icon});
            }
            Collections.sort(apps, (a, b) -> String.valueOf(a[0])
                    .compareToIgnoreCase(String.valueOf(b[0])));
            // Excluidas desinstaladas: fuera, para que otra app con
            // el mismo paquete no herede la exclusión en silencio.
            for (String pkg : Prefs.excludedApps(this)) {
                try { pm.getPackageInfo(pkg, 0); }
                catch (Throwable notInstalled) {
                    Prefs.setExcluded(this, pkg, false);
                }
            }
            runOnUiThread(() -> {
                if (!activityAlive()) return;
                appsBox.removeAllViews();
                if (apps.isEmpty()) {
                    appsBox.addView(text("No se pudieron listar las apps.",
                            13, GRAY_TEXT, false));
                    return;
                }
                EditText search = new EditText(this);
                search.setHint("Buscar una app…");
                setLeftIcon(search, "search", GRAY_TEXT, 19);
                styleInput(search);
                appsBox.addView(search);
                LinearLayout rowsBox = new LinearLayout(this);
                rowsBox.setOrientation(LinearLayout.VERTICAL);
                appsBox.addView(rowsBox);
                Runnable render = () -> {
                    rowsBox.removeAllViews();
                    String q = search.getText().toString().trim()
                            .toLowerCase(Locale.ROOT);
                    Set<String> excluded = Prefs.excludedApps(this);
                    int shown = 0;
                    for (Object[] app : apps) {
                        String name = String.valueOf(app[0]);
                        String pkg = String.valueOf(app[1]);
                        if (!q.isEmpty()
                                && !name.toLowerCase(Locale.ROOT).contains(q)
                                && !pkg.toLowerCase(Locale.ROOT).contains(q)) {
                            continue;
                        }
                        shown++;
                        if (shown > 80) continue;
                        LinearLayout row = new LinearLayout(this);
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setPadding(dp(4), dp(4), 0, dp(4));
                        row.setMinimumHeight(dp(56));
                        ImageView iconView = new ImageView(this);
                        if (app[2] instanceof Drawable) {
                            iconView.setImageDrawable((Drawable) app[2]);
                        } else {
                            iconView.setImageDrawable(Icons.icon(this,
                                    "phone", GOLD_LIGHT, 24));
                        }
                        iconView.setContentDescription("Ícono de " + name);
                        LinearLayout.LayoutParams iconLp =
                                new LinearLayout.LayoutParams(dp(40), dp(40));
                        iconLp.rightMargin = dp(12);
                        row.addView(iconView, iconLp);
                        TextView label = text(name, 15, Color.WHITE, false);
                        label.setSingleLine(true);
                        label.setEllipsize(TextUtils.TruncateAt.END);
                        row.addView(label, new LinearLayout.LayoutParams(
                                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                        Switch sw = new Switch(this);
                        styleSwitch(sw);
                        sw.setContentDescription("Excluir " + name
                                + " del filtro");
                        sw.setChecked(excluded.contains(pkg));
                        sw.setOnCheckedChangeListener((b, checked) -> {
                            Prefs.setExcluded(this, pkg, checked);
                            handler.removeCallbacks(applyExcludedApps);
                            handler.postDelayed(applyExcludedApps, 1500);
                        });
                        label.setOnClickListener(v -> sw.toggle());
                        row.addView(sw);
                        rowsBox.addView(row);
                    }
                    if (shown == 0) {
                        rowsBox.addView(hint("Ninguna app coincide."));
                    } else if (shown > 80) {
                        rowsBox.addView(hint("Y " + (shown - 80)
                                + " más: busca por nombre."));
                    }
                };
                search.addTextChangedListener(new TextWatcher() {
                    @Override public void beforeTextChanged(
                            CharSequence s, int a, int b, int c) {}
                    @Override public void onTextChanged(
                            CharSequence s, int a, int b, int c) {
                        handler.removeCallbacksAndMessages("apps-search");
                        handler.postDelayed(render, "apps-search", 200);
                    }
                    @Override public void afterTextChanged(Editable s) {}
                });
                render.run();
            });
        }, "egx-apps").start();
    }

    // ---------- Primera vez: bienvenida con la historia del proyecto ----------
    private void showWelcome() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(rounded(BG, 24, Color.parseColor("#8A6D1F"), 1));
        box.setPadding(dp(24), dp(24), dp(24), dp(20));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher_foreground);
        logo.setContentDescription("Logo de NavShield Pro");
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(dp(110), dp(110));
        logoLp.gravity = Gravity.CENTER_HORIZONTAL;
        logo.setLayoutParams(logoLp);
        box.addView(logo);

        TextView title = text("Bienvenido a NavShield Pro", 24, GOLD, true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(10), 0, 0);
        box.addView(title);

        TextView body = text(
                "Hola, soy Edgar. Este proyecto surgió porque no me gustaban "
                + "los anuncios que me salían en el teléfono, así que decidí "
                + "hacer mi propia app para bloquearlos. Hoy es navegador "
                + "sin anuncios, gratis, y bloquea "
                + "anuncios en todo el teléfono.\n\n"
                + "Es un proyecto personal en desarrollo, hecho por "
                + "Edgar Giovani Escamilla. Desarrollada en Java para Android "
                + "(Android SDK · VpnService). Agradezco tu apoyo probándola; "
                + "tu opinión me ayuda a mejorarla.\n\n"
                + "Así de fácil:\n"
                + "1. Toca el botón grande ENCENDER.\n"
                + "2. Tu teléfono te pedirá un permiso: acéptalo. "
                + "Es para poder filtrar los anuncios dentro de tu teléfono; "
                + "las consultas permitidas van al DNS que elijas.\n"
                + "3. ¡Listo! Déjala encendida y usa tus apps normal.\n\n"
                + "Si algo deja de cargar, usa Pausar 5 minutos.\n\n"
                + "Novedades: Incógnito, historial con buscador, "
                + "captura de página completa, contraseñas cifradas "
                + "en tu teléfono, modo noche programado y aviso si "
                + "una página parece falsa.\n\n"
                + "Sígueme en Instagram: @_egxgio",
                15, Color.WHITE, false);
        body.setPadding(0, dp(14), 0, 0);
        body.setLineSpacing(dp(3), 1.0f);
        box.addView(body);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        ScrollView welcomeScroll = new ScrollView(this);
        welcomeScroll.addView(box);
        outer.addView(welcomeScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.VERTICAL);
        footer.setPadding(dp(24), dp(8), dp(24), dp(20));
        outer.addView(footer);
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(outer)
                .setCancelable(true)
                .create();

        Button instagram = goldButton("Sígueme en Instagram  @_egxgio");
        instagram.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.instagram.com/_egxgio")));
            } catch (Throwable ignored) {
                Toast.makeText(this, "Instagram: @_egxgio", Toast.LENGTH_LONG).show();
            }
        });
        footer.addView(instagram);

        Button start = goldButton("Empezar");
        start.setTextColor(Color.BLACK);
        GradientDrawable startBg = rounded(GOLD, 12, GOLD, 0);
        GradientDrawable startMask = rounded(Color.WHITE, 12, Color.WHITE, 0);
        start.setBackground(new RippleDrawable(
                ColorStateList.valueOf(Color.parseColor("#55000000")),
                startBg, startMask));
        start.setTypeface(Typeface.DEFAULT_BOLD);
        start.setOnClickListener(v -> {
            Prefs.setWelcomed(this);
            dialog.dismiss();
            requestNotificationsIfNeeded();
        });
        footer.addView(start);

        dialog.setOnCancelListener(d -> {
            // Atrás la cierra de verdad: no reaparece en cada
            // apertura ni deja las notificaciones sin pedir.
            Prefs.setWelcomed(this);
            requestNotificationsIfNeeded();
        });
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode,
            String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions,
                grantResults);
        if (requestCode == REQ_NOTIF) {
            try { Prefs.setNotifAsked(this); } catch (Throwable ignored) {}
        }
    }

    private static volatile boolean serviceWorkerGuardInstalled = false;

    /** v4.3 vc43: los fetch de un Service Worker NO pasan por
     *  WebViewClient.shouldInterceptRequest y la app se excluye de
     *  su propia VPN, así que un SW podía cargar rastreadores y
     *  anuncios de la lista sin juicio y cachearlos como propios.
     *  Misma decisión que en página, fail-open ante cualquier
     *  falla, sin registrar nada (incógnito incluido). */
    private void installServiceWorkerGuard() {
        if (serviceWorkerGuardInstalled) return;
        serviceWorkerGuardInstalled = true;
        try {
            ServiceWorkerController.getInstance()
                    .setServiceWorkerClient(new ServiceWorkerClient() {
                @Override
                public WebResourceResponse shouldInterceptRequest(
                        WebResourceRequest request) {
                    try {
                        if (request == null || request.getUrl() == null) {
                            return null;
                        }
                        String url = request.getUrl().toString();
                        String host = NetPolicy.browserHost(url);
                        if (host == null) return null;
                        // Origen del SW para juzgar first-party.
                        String originHost = null;
                        try {
                            java.util.Map<String, String> headers =
                                    request.getRequestHeaders();
                            if (headers != null) {
                                for (java.util.Map.Entry<String, String> e
                                        : headers.entrySet()) {
                                    String k = e.getKey() == null ? ""
                                            : e.getKey().toLowerCase(
                                                    java.util.Locale.US);
                                    if (k.equals("origin")
                                            || k.equals("referer")) {
                                        originHost = NetPolicy
                                                .browserHost(e.getValue());
                                        if (originHost != null) break;
                                    }
                                }
                            }
                        } catch (Throwable ignored) {}
                        boolean mainFrame = request.isForMainFrame();
                        // Cleartext público y LAN desde origen
                        // público tampoco por SW.
                        if (!mainFrame
                                && !NetPolicy.cleartextAllowed(url)) {
                            return emptyResponse();
                        }
                        if (NetPolicy.isPrivateOrLocalHost(host)
                                && (originHost == null
                                    || !NetPolicy.isPrivateOrLocalHost(
                                            originHost))) {
                            return emptyResponse();
                        }
                        BlockList list = BlockList.get();
                        boolean active = AdBlockVpnService.running
                                && !AdBlockVpnService.paused;
                        boolean exact = list.isExactListed(host)
                                || (LearnPolicy.score(host) == 2
                                    && !list.isUserAllowed(host));
                        boolean block = NetPolicy
                                .shouldBlockServiceWorkerRequest(url,
                                        mainFrame, originHost,
                                        list.isBlocked(host), exact,
                                        active,
                                        list.isCasinoBlocked(host),
                                        list.isUserBlocked(host)
                                                && !list.isUserAllowed(host),
                                        list.isSecurityBlocked(host));
                        return block ? emptyResponse() : null;
                    } catch (Throwable ignored) {
                        return null; // fail-open
                    }
                }

                private WebResourceResponse emptyResponse() {
                    return new WebResourceResponse("text/plain", "utf-8",
                            new java.io.ByteArrayInputStream(new byte[0]));
                }
            });
        } catch (Throwable ignored) {
            // Sin guardia SW la app sigue igual que antes (fail-open).
        }
    }

    private void explainVpnThenStart(final Intent prepare) {
        new AlertDialog.Builder(this)
                .setTitle("Un permiso y listo")
                .setMessage("Tu teléfono te va a pedir permiso para filtrar los anuncios. "
                        + "Toca Aceptar en la siguiente pantalla.\n\n"
                        + "No es una VPN de otro país: el filtro trabaja dentro de "
                        + "tu teléfono y las consultas permitidas van al "
                        + "DNS que elijas. Si tienes otra VPN encendida, "
                        + "Android solo permite una y esa se apagará.")
                .setPositiveButton("Continuar", (d, w) -> {
                    Prefs.setVpnExplained(this);
                    startActivityForResult(prepare, REQ_VPN);
                })
                .setNegativeButton("Ahora no", null)
                .show();
    }

    // ---------- Encendido / apagado ----------
    private long lastToggleMs = 0;

    private void onToggle() {
        long nowToggle = System.currentTimeMillis();
        if (nowToggle - lastToggleMs < 600) return;
        lastToggleMs = nowToggle;
        if (!AdBlockVpnService.running && !AdBlockVpnService.paused
                && Prefs.desiredState(this) == NetPolicy.DESIRED_ON
                && VpnService.prepare(this) != null) {
            // Otra VPN tomó el control o se revocó el permiso: el
            // botón dice ENCENDER y debe pedir permiso, no apagar
            // en silencio en el primer toque.
            Intent prepare = VpnService.prepare(this);
            if (Prefs.vpnExplained(this)) {
                startActivityForResult(prepare, REQ_VPN);
            } else {
                explainVpnThenStart(prepare);
            }
            return;
        }
        if (AdBlockVpnService.running || AdBlockVpnService.paused
                || Prefs.isWaitingForNetwork(this)
                || Prefs.desiredState(this) == NetPolicy.DESIRED_ON) {
            sendServiceAction(AdBlockVpnService.ACTION_STOP);
            handler.postDelayed(this::refresh, 400);
            handler.postDelayed(this::applyAddonsToAllTabs, 800);
        } else {
            Intent prepare = VpnService.prepare(this);
            if (prepare != null) {
                if (Prefs.vpnExplained(this)) {
                    startActivityForResult(prepare, REQ_VPN);
                } else {
                    explainVpnThenStart(prepare);
                }
            } else {
                startVpn();
            }
        }
    }

    /**
     * El bloqueador NO se apaga solo: si el teléfono mató el
     * servicio en segundo plano (HONOR/MagicOS) y el usuario lo
     * había dejado encendido, al reabrir la app se revive solo.
     * Nunca enciende si el usuario lo apagó (deseado OFF) ni si
     * el permiso VPN fue revocado.
     */
    private void reviveBlockerIfNeeded() {
        try {
            if (AdBlockVpnService.running || AdBlockVpnService.paused) return;
            if (VpnService.prepare(this) != null) return;
            int desired = Prefs.desiredState(this);
            if (desired == NetPolicy.DESIRED_ON) {
                sendServiceAction(AdBlockVpnService.ACTION_RESUME);
            } else if (desired == NetPolicy.DESIRED_PAUSED
                    && NetPolicy.restoreAction(desired,
                            Prefs.pauseUntil(this),
                            System.currentTimeMillis())
                            == NetPolicy.DESIRED_PAUSED) {
                // restoreAction capa la pausa a 15 min: reloj
                // atrasado + proceso muerto no deja días sin filtrar.
                sendServiceAction(AdBlockVpnService.ACTION_RESTART);
            } else if (desired == NetPolicy.DESIRED_PAUSED) {
                // Pausa vencida con proceso muerto: vuelve solo.
                sendServiceAction(AdBlockVpnService.ACTION_RESUME);
            }
        } catch (Throwable ignored) {}
    }

    private void sendServiceAction(String action) {
        Intent i = new Intent(this, AdBlockVpnService.class).setAction(action);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    && !AdBlockVpnService.ACTION_STOP.equals(action)) {
                startForegroundService(i);
            } else {
                startService(i);
            }
        } catch (Throwable ignored) {}
        handler.postDelayed(this::refresh, 500);
    }

    private void startVpn() {
        sendServiceAction(AdBlockVpnService.ACTION_START);
        handler.postDelayed(this::refresh, 600);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        try {
        if (requestCode == REQ_VAULT_AUTH) {
            Runnable action = pendingVaultAction;
            pendingVaultAction = null;
            if (resultCode == RESULT_OK && action != null) {
                vaultUnlocked = true;
                vaultUnlockedUntilMs = System.currentTimeMillis()
                        + 2L * 60 * 1000;
                action.run();
            } else {
                Toast.makeText(this, "Contraseñas sigue bloqueado",
                        Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == REQ_FILE) {
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];
                    for (int i = 0; i < count; i++) {
                        results[i] = data.getClipData().getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
            // Cámara: foto guardada en la Uri que dimos, o miniatura
            // en el extra "data" si la app de cámara no usó la Uri.
            if (results == null && resultCode == RESULT_OK) {
                if (cameraPhotoUri != null) {
                    results = new Uri[]{cameraPhotoUri};
                } else if (data != null
                        && data.getExtras() != null
                        && data.getExtras().get("data")
                                instanceof android.graphics.Bitmap) {
                    try {
                        android.graphics.Bitmap bitmap =
                                (android.graphics.Bitmap)
                                        data.getExtras().get("data");
                        String path = android.provider.MediaStore.Images
                                .Media.insertImage(getContentResolver(),
                                        bitmap, "NavShield Pro foto", null);
                        if (path != null) results = new Uri[]{Uri.parse(path)};
                    } catch (Throwable ignored) {}
                }
            }
            if (cameraPhotoUri != null) {
                boolean usedCamera = false;
                if (results != null) {
                    for (Uri r : results) {
                        if (cameraPhotoUri.equals(r)) usedCamera = true;
                    }
                }
                if (!usedCamera) {
                    // Canceló o eligió archivo: no dejar foto vacía.
                    try {
                        getContentResolver().delete(cameraPhotoUri, null, null);
                    } catch (Throwable ignored) {}
                } else if (Build.VERSION.SDK_INT >= 29) {
                    try {
                        android.content.ContentValues done =
                                new android.content.ContentValues();
                        done.put(android.provider.MediaStore
                                .Images.Media.IS_PENDING, 0);
                        getContentResolver().update(cameraPhotoUri,
                                done, null, null);
                    } catch (Throwable ignored) {}
                }
            }
            cameraPhotoUri = null;
            if (fileChooserCallback != null) {
                ValueCallback<Uri[]> cb = fileChooserCallback;
                fileChooserCallback = null;
                try { cb.onReceiveValue(results); }
                catch (Throwable ignored) {}
            }
        } else if (requestCode == REQ_VOICE && resultCode == RESULT_OK && data != null) {
            java.util.ArrayList<String> heard = data.getStringArrayListExtra(
                    android.speech.RecognizerIntent.EXTRA_RESULTS);
            if (heard != null && !heard.isEmpty() && urlInput != null) {
                urlInput.setText(heard.get(0));
                openBrowserInput();
            }
        } else if (requestCode == REQ_VPN && resultCode == RESULT_OK) {
            startVpn();
            Toast.makeText(this, "¡Listo! Ya está bloqueando anuncios.",
                    Toast.LENGTH_LONG).show();
        } else if (requestCode == REQ_VPN) {
            Toast.makeText(this,
                    "Sin ese permiso no puede bloquear. Toca ENCENDER cuando quieras intentarlo.",
                    Toast.LENGTH_LONG).show();
        }
        } catch (Throwable ignored) {
            // Archivo: resolver callback aunque algo truene, o la
            // página queda esperando para siempre.
            if (requestCode == REQ_FILE && fileChooserCallback != null) {
                ValueCallback<Uri[]> cb = fileChooserCallback;
                fileChooserCallback = null;
                try { cb.onReceiveValue(null); }
                catch (Throwable ignored2) {}
            }
            cameraPhotoUri = null;
        }
        try { refresh(); } catch (Throwable ignored) {}
    }

    /** Abre Ajustes \u2192 VPN (o red) para revisar el bloqueo sin VPN. */
    private void openPrivateDnsSettings() {
        // DNS privado vive en Red, no en Ajustes de VPN.
        try {
            startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS));
            return;
        } catch (Throwable ignored) {}
        openVpnOrNetworkSettings();
    }

    private void openVpnOrNetworkSettings() {
        try {
            startActivity(new Intent("android.net.vpn.SETTINGS"));
            return;
        } catch (Throwable ignored) {}
        try {
            startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS));
        } catch (Throwable ignored) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Exception ignored2) {}
        }
    }

    /**
     * true solo si el DNS privado está en modo servidor especificado
     * (hostname/estricto), que sí se salta el filtro. En Automático
     * isPrivateDnsActive() puede dar true por DoT oportunista, pero las
     * consultas siguen cayendo al DNS de la VPN local: no avisar.
     */
    private boolean privateDnsBypasses() {
        if (Build.VERSION.SDK_INT < 28) return false;
        try {
            String mode = Settings.Global.getString(
                    getContentResolver(), "private_dns_mode");
            String serverName = null;
            ConnectivityManager cm = getSystemService(ConnectivityManager.class);
            if (cm != null) {
                Network net = cm.getActiveNetwork();
                if (net != null) {
                    LinkProperties lp = cm.getLinkProperties(net);
                    if (lp != null) serverName = lp.getPrivateDnsServerName();
                }
            }
            return NetPolicy.shouldWarnPrivateDns(mode, serverName);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private String listInfo() {
        // Nunca cargar listas en el hilo principal al refrescar.
        BlockList.get().loadAsync(this, null);
        int count = BlockList.get().size();
        long when = Prefs.lastListUpdate(this);
        String fecha = when == 0
                ? "Todavía no se actualiza en línea"
                : "Actualizada el " + new SimpleDateFormat(
                        "dd MMM yyyy HH:mm", new Locale("es", "MX")).format(new Date(when));
        String mode = "";
        try {
            mode = Settings.Global.getString(getContentResolver(), "private_dns_mode");
        } catch (Throwable ignored) {}
        String dnsPrivado = "hostname".equals(mode) ? "servidor especificado (se salta el filtro)"
                : "off".equals(mode) ? "desactivado" : "automático";
        Set<String> excl = Prefs.excludedApps(this);
        return "Diagnóstico\n"
                + String.format(Locale.US, "%,d", count)
                + " sitios en la lista activa (" + BlockList.get().source() + ")\n"
                + String.format(Locale.US, "%,d", BlockList.get().securitySize())
                + " sitios de seguridad · "
                + String.format(Locale.US, "%,d", BlockList.get().casinoSize())
                + " casinos · " + BlockList.get().learnedSize() + " aprendidos\n" + fecha + "\n"
                + "DNS privado: " + dnsPrivado + "\n"
                + "Apps excluidas: " + excl.size()
                + (excl.isEmpty() ? "" : " " + excl) + "\n"
                + "Anti-salto: " + (Prefs.antiBypassOn(this) ? "encendido" : "apagado")
                + " · DNS cifrado: " + (Prefs.dohOn(this) ? "encendido" : "apagado")
                + (Prefs.lastListError(this).isEmpty() ? ""
                        : "\nÚltimo intento de listas: "
                                + Prefs.lastListError(this)
                                + " (se reintenta solo)");
    }

    private void refresh() {
        refreshUpdateCard();
        boolean on = AdBlockVpnService.running;
        boolean paused = AdBlockVpnService.paused;
        int today = Stats.todayCount(this);
        int week = Stats.weekCount(this);
        int total = Stats.totalCount(this);
        String top = currentTab == 2 ? Stats.topBlocked(this, 10) : "";
        String log = currentTab == 2 && logDetailOpen ? logString() : "";
        String info = currentTab == 3 ? listInfo() : "";
        boolean privDns = privateDnsBypasses();
        boolean waiting = Prefs.isWaitingForNetwork(this) && !on && !paused;
        boolean reviving = !on && !paused && !waiting
                && Prefs.desiredState(this) == NetPolicy.DESIRED_ON
                && VpnService.prepare(this) == null;
        boolean lockdown = Prefs.isLockdownEnabled(this)
                || AdBlockVpnService.lockdownEnabled;
        boolean alwaysOn = Prefs.isAlwaysOnEnabled(this)
                || AdBlockVpnService.alwaysOnEnabled;
        PowerManager pm = getSystemService(PowerManager.class);
        boolean battOk = pm == null || pm.isIgnoringBatteryOptimizations(getPackageName());
        int pauseLeft = paused ? NetPolicy.pauseRemainingMinutes(
                Prefs.pauseUntil(this), System.currentTimeMillis()) : 0;
        String state = on + "|" + paused + "|" + pauseLeft + "|" + today + "|" + week + "|" + total
                + "|" + top + "|" + log + "|" + info
                + "|" + (currentTab == 3
                        ? Prefs.whitelist(this).hashCode() : 0)
                + "|" + (currentTab == 3
                        ? Prefs.userBlocked(this).hashCode() : 0)
                + "|" + (currentTab == 3
                        ? Prefs.candidates(this).hashCode() : 0)
                + "|" + (currentTab == 3
                        ? Prefs.learned(this).hashCode() : 0)
                + "|" + privDns + "|" + lockdown + "|" + alwaysOn + "|" + waiting
                + "|" + reviving
                + "|" + battOk + "|" + currentTab;
        if (state.equals(lastUiState)) return;
        lastUiState = state;

        // Estado con color claro: verde bloqueando, ámbar pausa, gris apagado.
        int stateColor = (paused || waiting || reviving) ? AMBER
                : (on ? GREEN : GRAY_TEXT);
        statusText.setText(reviving ? "Encendiendo…"
                : waiting ? "Esperando red…"
                : paused ? "En pausa · vuelve solo en "
                        + Math.max(1, pauseLeft)
                        + (pauseLeft == 1 ? " minuto" : " minutos")
                : (on ? "Bloqueando" : "Apagado"));
        statusText.setTextColor(Color.WHITE);
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(stateColor);
        statusDot.setBackground(dot);
        statusChip.setBackground(rounded(SURFACE_2, 999, CARD_STROKE, 1));
        statusChip.setContentDescription(statusText.getText());

        // Botón principal: dorado brillante encendido, ámbar en pausa,
        // oscuro con anillo dorado apagado.
        // Esperando red: el botón cancela, no ofrece ENCENDER confuso.
        toggleButton.setText(waiting ? "CANCELAR"
                : (on || paused || reviving ? "APAGAR" : "ENCENDER"));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor((paused || waiting || reviving) ? AMBER
                : (on ? GOLD : SURFACE_2));
        bg.setShape(GradientDrawable.OVAL);
        bg.setStroke(dp(2), on || paused || waiting ? GOLD_LIGHT : GOLD);
        GradientDrawable toggleMask = new GradientDrawable();
        toggleMask.setShape(GradientDrawable.OVAL);
        toggleMask.setColor(Color.WHITE);
        toggleButton.setBackground(new RippleDrawable(
                ColorStateList.valueOf(Color.parseColor("#44000000")), bg, toggleMask));
        toggleButton.setTextColor(on || paused || waiting || reviving
                ? Color.BLACK : GOLD_LIGHT);
        toggleButton.setContentDescription(waiting
                ? "Cancelar la espera de red"
                : on || paused || reviving ? "Apagar el bloqueador"
                : "Encender el bloqueador");
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(Color.TRANSPARENT);
        ring.setStroke(dp(2), (paused || waiting) ? AMBER
                : (on ? Color.parseColor("#7A5F14")
                      : Color.parseColor("#4A3F1D")));
        toggleRing.setBackground(ring);
        toggleHint.setText(reviving
                ? "Tu bloqueador estaba encendido: se está "
                        + "encendiendo otra vez solo."
                : waiting
                ? "Esperando red… se enciende solo cuando vuelva. "
                        + "Toca CANCELAR para detenerlo."
                : paused
                ? "Está en pausa, se reanuda solo en "
                        + Math.max(1, pauseLeft)
                        + (pauseLeft == 1 ? " minuto" : " minutos")
                : (on && lockdown
                      ? "Con bloqueo sin VPN activado, pausar te "
                                + "dejaría sin internet"
                      : on ? "Tus apps están protegidas de anuncios"
                      : "Toca el botón para empezar a bloquear"));
        pauseButton.setVisibility(
                on || paused ? View.VISIBLE : View.GONE);
        pauseButton.setText(paused ? "Reanudar" : "Pausar 5 minutos");
        setLeftIcon(pauseButton, paused ? "play" : "pause", GOLD_LIGHT, 20);
        // Lockdown: Pausar deshabilitado con explicación (arriba y en
        // la tarjeta de aviso); Reanudar sí se permite.
        boolean pauseBlockedByLockdown = (lockdown || alwaysOn) && !paused;
        pauseButton.setEnabled(!pauseBlockedByLockdown);
        pauseButton.setAlpha(pauseBlockedByLockdown ? 0.45f : 1f);
        pauseButton.setContentDescription(pauseBlockedByLockdown
                ? "Pausar no disponible: con bloqueo sin VPN activado, "
                        + "pausar te dejaría sin internet"
                : (paused ? "Reanudar el bloqueador"
                        : "Pausar el bloqueador 5 minutos"));
        setHeroNumber(todayText, today);
        totalText.setText("En total: " + fmt(total));
        if (savingsHomeText != null) {
            String savingsLine = SavingsPolicy.formatData(total)
                    + " y " + SavingsPolicy.formatTime(total)
                    + " ahorrados (estimado)";
            // Tamaño por longitud (como NumberFit): con 15,764 /
            // 100,000 / 1,000,000 la línea se ve completa, sin corte.
            // La letra se achica sola (fitSingleLineText).
            savingsHomeText.setText(savingsLine);
        }
        if (savingsDataText != null) {
            String data = SavingsPolicy.formatData(total);
            String time = SavingsPolicy.formatTime(total);
            savingsDataText.setText(data);
            savingsTimeText.setText(time);
        }
        if (lockdown) {
            warnText.setText("Tienes activo \u201cBloquear conexiones sin VPN\u201d. "
                    + "Apágalo en Ajustes \u2192 VPN \u2192 NavShield Pro, "
                    + "o te quedas sin internet al apagar NavShield Pro.");
            warnButton.setText("Abrir ajustes de VPN");
            warnButton.setTag("vpn");
            warnCard.setVisibility(View.VISIBLE);
        } else if (alwaysOn) {
            warnText.setText("Tienes activa la VPN siempre activa de "
                    + "Android para NavShield Pro. Pausar o apagar "
                    + "desde la app puede no durar: el sistema la "
                    + "vuelve a encender. Apágala en Ajustes \u2192 VPN "
                    + "\u2192 NavShield Pro si quieres pausar.");
            warnButton.setText("Abrir ajustes de VPN");
            warnButton.setTag("vpn");
            warnCard.setVisibility(View.VISIBLE);
        } else if (privDns) {
            warnText.setText("Tienes un servidor puesto en DNS privado "
                    + "y se salta el bloqueo. Ponlo en Automático.");
            warnButton.setText("Abrir ajustes de red");
            warnButton.setTag("dns");
            warnCard.setVisibility(View.VISIBLE);
        } else {
            warnCard.setVisibility(View.GONE);
        }
        batteryCard.setVisibility(battOk ? View.GONE : View.VISIBLE);

        setStatNumber(statToday, today);
        setStatNumber(statWeek, week);
        setStatNumber(statTotal, total);
        if (currentTab == 2 && logDetailOpen
                && !top.equals(lastTopBuilt)) {
            lastTopBuilt = top;
            buildTopRows();
        }
        if (logSummaryText != null) {
            logSummaryText.setText(today == 0
                    ? "Hoy todavía no se ha bloqueado nada."
                    : "Hoy NavShield Pro bloqueó " + fmt(today)
                            + (today == 1
                                    ? " anuncio o rastreador por ti."
                                    : " anuncios y rastreadores por ti."));
        }
        if (currentTab == 2 && logDetailOpen
                && !log.equals(lastLogBuilt)) {
            lastLogBuilt = log;
            buildLogRows();
        }
        if (currentTab == 3) {
            listInfoText.setText(info);
            // Lista blanca / Descubiertos solo si cambiaron: antes
            // se reconstruían cada segundo y se veían encimadas.
            String listsKey = Prefs.whitelist(this).hashCode() + "|"
                    + Prefs.userBlocked(this).hashCode() + "|"
                    + Prefs.candidates(this).hashCode() + "|"
                    + Prefs.learned(this).hashCode();
            if (!listsKey.equals(lastListsBuilt)) {
                lastListsBuilt = listsKey;
                buildWhitelist();
                buildDiscovered();
            }
        }
    }
}
