package com.egxgio.sinanuncios;

import android.app.Activity;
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
        String currentHost = null;
        String pendingUrl = null; // pestaña restaurada aún sin cargar
        boolean errorPageShown = false;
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
    private long lastUpdateCheckAttemptMs = 0;
    // true mientras el proceso sigue vivo en privado (p. ej. rotación):
    // distingue "proceso muerto en privado" de recrear la actividad.
    private static boolean privateSessionAliveInProcess = false;
    private AlertDialog addonsDialog;
    private boolean privateMode = false;
    private int currentTab = 0;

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
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresher = new Runnable() {
        @Override public void run() {
            refresh();
            handler.postDelayed(this, 1000);
        }
    };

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
        BlockList.get().load(this);
        // v4.1 privado de verdad: si el proceso murió en modo privado,
        // el flag quedó en true. Antes de crear ningún WebView ni
        // mostrar nada se limpia la sesión que quedó y se apaga el flag.
        // Si solo se recreó la actividad (rotación), el proceso sigue
        // vivo y se sigue en privado sin borrar.
        if (Prefs.isPrivateBrowsing(this) && !privateSessionAliveInProcess) {
            // Primero el directorio (antes de inicializar el WebView
            // con CookieManager/WebStorage), luego el resto.
            deleteWebViewDataDirs();
            clearBrowserData();
            Prefs.setPrivateBrowsing(this, false);
        } else if (Prefs.isPrivateBrowsing(this)) {
            privateMode = true;
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
        setContentView(buildUi());
        UpdateJobService.schedule(this);
        if (V3Policy.updateCheckDue(Prefs.lastUpdateCheck(this),
                System.currentTimeMillis())) {
            checkAppUpdate(false);
        }
        if (!Prefs.welcomed(this)) showWelcome();
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                        != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_NOTIF);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }

    @Override
    public void onBackPressed() {
        if (customView != null) {
            hideCustomView();
            return;
        }
        if (currentTab == 1 && webView != null && webView.canGoBack()) {
            webView.goBack();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onResume() {
        super.onResume();
        EgxWidget.refresh(this);
        lastUiState = "";
        handler.post(refresher);
        // Solo la pestaña activa se reanuda; las de fondo siguen
        // pausadas (onPause por WebView; pauseTimers es global y
        // pausaría también la activa, por eso no se usa).
        BrowserTab active = activeTab();
        if (active != null) active.view.onResume();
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
        // Guardar contador y registro ya: si HONOR mata la app, nada
        // retrocede ni se pierde.
        Stats.flush(this);
        QueryLog.flush(this);
        saveTabsState();
        EgxWidget.refresh(this);
        handler.removeCallbacks(refresher);
        for (BrowserTab t : browserTabs) t.view.onPause();
    }

    @Override
    protected void onDestroy() {
        // Salir de la app en modo privado: no queda rastro en el navegador.
        // En rotación (configuración) no se borra: la sesión sigue.
        if (NetPolicy.clearBrowserDataOnExit(privateMode)
                && !isChangingConfigurations()) {
            clearServiceWorkersViaJs();
            clearBrowserData();
            Prefs.setPrivateBrowsing(this, false);
            privateSessionAliveInProcess = false;
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
        for (BrowserTab t : browserTabs) {
            try { t.view.destroy(); } catch (Exception ignored) {}
        }
        browserTabs.clear();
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
        c.setElevation(dp(3));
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

    /** Título grande de sección, como en las apps de tienda. */
    private View screenTitle(String title, String subtitle) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(4), dp(22), dp(4), dp(2));
        box.addView(text(title, 24, Color.WHITE, true));
        TextView sub = text(subtitle, 13, GRAY_TEXT, false);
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
        b.setTextColor(Color.WHITE);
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
        t.setTextSize(NumberFit.statTextSizeSp(txt.length()));
        t.setText(txt);
    }

    private void setHeroNumber(TextView t, int value) {
        if (t == null) return;
        String txt = fmt(value);
        t.setTextSize(NumberFit.heroTextSizeSp(txt.length()));
        t.setText(txt);
    }

    private View buildUi() {
        // Estructura: contenido con scroll arriba, pestañas discretas abajo.
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(BG);

        ScrollView scroll = new ScrollView(this);
        mainScroll = scroll;
        scroll.setBackgroundColor(Color.TRANSPARENT);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(16), dp(20), dp(32));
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
        root.addView(header);

        TextView subtitle = text("Bloqueador de anuncios para todo el teléfono",
                13, GRAY_TEXT, false);
        subtitle.setPadding(dp(66), dp(2), 0, 0);
        root.addView(subtitle);

        homeSection = buildHome();
        logSection = buildLog();
        settingsSection = buildSettings();
        root.addView(homeSection);
        root.addView(logSection);
        root.addView(settingsSection);

        // El navegador va fuera del scroll: la página usa toda la pantalla.
        browserSection = buildBrowser();
        browserSection.setVisibility(View.GONE);
        outer.addView(browserSection, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Pestañas abajo: acceso secundario, sin competir con Inicio.
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setBackground(rounded(Color.parseColor("#17171C"), 999,
                CARD_STROKE, 1));
        tabs.setElevation(dp(10));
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
                top = bars.top; bottom = bars.bottom;
                left = bars.left; right = bars.right;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
                left = insets.getSystemWindowInsetLeft();
                right = insets.getSystemWindowInsetRight();
            }
            root.setPadding(dp(20) + left, dp(16) + top, dp(20) + right, dp(32));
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
    }

    private void showTab(int tab) {
        currentTab = tab;
        mainScroll.setVisibility(tab == 1 ? View.GONE : View.VISIBLE);
        browserSection.setVisibility(tab == 1 ? View.VISIBLE : View.GONE);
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
            if (!appsLoaded) loadApps();
        }
        lastUiState = "";
        refresh();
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
        chipRow.setPadding(0, dp(24), 0, dp(20));
        chipRow.addView(statusChip, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        root.addView(chipRow);

        // Botón principal con anillo exterior y sombra; se hunde al tocarlo.
        FrameLayout toggleWrap = new FrameLayout(this);
        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(dp(264), dp(264));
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
        toggleButton.setElevation(dp(10));
        FrameLayout.LayoutParams btnLp = new FrameLayout.LayoutParams(dp(224), dp(224));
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
        toggleHint.setPadding(0, dp(14), 0, 0);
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
                if (webView != null
                        && NetPolicy.browserHost(webView.getUrl()) != null) {
                    webView.reload();
                }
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
        counterLp.topMargin = dp(22);
        TextView shieldLabel = text("ANUNCIOS Y RASTREADORES BLOQUEADOS",
                11, GOLD, true);
        setLeftIcon(shieldLabel, "shieldCheck", GOLD, 16);
        shieldLabel.setGravity(Gravity.CENTER);
        shieldLabel.setSingleLine(true);
        shieldLabel.setEllipsize(null);
        counterCard.addView(shieldLabel);
        todayText = text("0", 56, Color.WHITE, true);
        todayText.setGravity(Gravity.CENTER);
        todayText.setPadding(0, dp(8), 0, 0);
        autoSizeNumber(todayText, 28, 56);
        counterCard.addView(todayText);
        TextView todayLabel = text("hoy", 13, GRAY_TEXT, false);
        todayLabel.setGravity(Gravity.CENTER);
        counterCard.addView(todayLabel);
        View divider = new View(this);
        divider.setBackgroundColor(CARD_STROKE);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        divLp.topMargin = dp(14);
        divLp.bottomMargin = dp(10);
        counterCard.addView(divider, divLp);
        totalText = text("En total: 0", 14, GRAY_TEXT, false);
        totalText.setGravity(Gravity.CENTER);
        counterCard.addView(totalText);
        savingsHomeText = text("", 13, GOLD_LIGHT, true);
        savingsHomeText.setGravity(Gravity.CENTER);
        savingsHomeText.setSingleLine(true);
        savingsHomeText.setEllipsize(null);
        savingsHomeText.setPadding(0, dp(8), 0, 0);
        counterCard.addView(savingsHomeText);
        root.addView(counterCard);

        // Accesos rápidos tipo tienda de apps.
        LinearLayout quick = new LinearLayout(this);
        quick.setOrientation(LinearLayout.HORIZONTAL);
        quick.setPadding(0, dp(14), 0, 0);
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
            q.setMinHeight(dp(72));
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
        warnButton.setOnClickListener(v -> openVpnOrNetworkSettings());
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
            } catch (Exception ignored) {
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
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(42), dp(48)));
        return b;
    }

    private void updateBrowserChrome(String url) {
        String u = url == null ? "" : url;
        if (browserLockText != null) {
            browserLockText.setText("");
            setLeftIcon(browserLockText,
                    privateMode ? "eyeOff"
                    : u.startsWith("https://") ? "lock"
                    : u.startsWith("http://") ? "warning" : "search",
                    privateMode ? GOLD_LIGHT : GRAY_TEXT, 18);
            browserLockText.setCompoundDrawablePadding(0);
        }
        BrowserTab tabNow = activeTab();
        int tabBlocked = tabNow == null ? 0 : tabNow.blocked.get();
        if (browserShieldText != null) {
            // Escudo = esta pestaña/sitio; la sesión va en el menú.
            String shieldTxt = fmt(tabBlocked);
            browserShieldText.setTextSize(
                    NumberFit.shieldTextSizeSp(shieldTxt.length()));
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
            boolean fav = !u.isEmpty() && Prefs.favorites(this).contains(u);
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
        AlertDialog dialog = new AlertDialog.Builder(this).setView(box).create();
        String[][] items = {
                {"puzzle", "Complementos de NavShield Pro"},
                {"eyeOff", privateMode ? "Modo privado: encendido" : "Modo privado: apagado"},
                {"star", "Guardar favorito"},
                {"starFill", "Favoritos"},
                {"history", "Historial"},
                {"update", "Recargar"},
                {"trash", "Borrar datos del navegador"}};
        for (int i = 0; i < items.length; i++) {
            final int which = i;
            Button row = new Button(this);
            row.setText(items[i][1]);
            setLeftIcon(row, items[i][0], GOLD_LIGHT, 21);
            row.setTextSize(16);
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
                else if (which == 1) setPrivateMode(!privateMode);
                else if (which == 2) saveFavorite();
                else if (which == 3) showSavedList(true);
                else if (which == 4) showSavedList(false);
                else if (which == 5) { if (webView != null) webView.reload(); }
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
        else tab.view.loadUrl(url);
        saveTabsState();
        return tab;
    }

    // ---------- Pestañas que sobreviven a la muerte del proceso ----------
    // Solo pestañas normales (http/https) con su título; las privadas
    // NUNCA se guardan ni se restauran.
    private SharedPreferences tabsPrefs() {
        return getSharedPreferences("navblok_tabs", MODE_PRIVATE);
    }

    private void saveTabsState() {
        if (privateMode) return;
        StringBuilder urls = new StringBuilder();
        StringBuilder titles = new StringBuilder();
        int activeSaved = 0;
        int saved = 0;
        for (int i = 0; i < browserTabs.size(); i++) {
            BrowserTab t = browserTabs.get(i);
            String url = t.view.getUrl();
            if (url == null || NetPolicy.browserHost(url) == null) {
                url = t.pendingUrl;
            }
            if (url == null || NetPolicy.browserHost(url) == null) continue;
            if (i == activeTabIndex) activeSaved = saved;
            if (urls.length() > 0) { urls.append('\n'); titles.append('\n'); }
            urls.append(url.replace("\n", ""));
            titles.append((t.title == null ? "" : t.title)
                    .replace("\n", " ").replace("\t", " "));
            saved++;
        }
        tabsPrefs().edit()
                .putString("urls", urls.toString())
                .putString("titles", titles.toString())
                .putInt("active", activeSaved)
                .apply();
    }

    /** Restaura pestañas normales guardadas. true si restauró alguna.
     *  Solo carga la activa; las demás cargan al tocarlas. */
    private boolean restoreSavedTabs() {
        if (privateMode) return false;
        String raw = tabsPrefs().getString("urls", "");
        if (raw == null || raw.trim().isEmpty()) return false;
        String[] urls = raw.split("\n");
        String[] titles = tabsPrefs().getString("titles", "").split("\n", -1);
        int restored = 0;
        for (int i = 0; i < urls.length && restored < MAX_BROWSER_TABS; i++) {
            String url = urls[i].trim();
            if (NetPolicy.browserHost(url) == null) continue;
            BrowserTab tab = new BrowserTab();
            tab.view = createWebView(tab);
            tab.pendingUrl = url;
            tab.title = i < titles.length ? titles[i] : "";
            browserTabs.add(tab);
            restored++;
        }
        if (restored == 0) return false;
        int active = tabsPrefs().getInt("active", 0);
        if (active < 0 || active >= browserTabs.size()) active = 0;
        switchToTab(active);
        return true;
    }

    private void switchToTab(int index) {
        if (index < 0 || index >= browserTabs.size()) return;
        // La pestaña que queda en fondo se pausa (JS/timers de esa
        // vista); la que entra se reanuda. pauseTimers() es global a
        // todos los WebView del proceso y no se usa.
        BrowserTab previous = activeTab();
        if (previous != null && previous != browserTabs.get(index)) {
            try { previous.view.onPause(); } catch (Exception ignored) {}
        }
        activeTabIndex = index;
        BrowserTab tab = browserTabs.get(index);
        webView = tab.view;
        currentPageTitle = tab.title;
        if (webContainer != null) {
            webContainer.removeAllViews();
            if (tab.view.getParent() != null) {
                ((ViewGroup) tab.view.getParent()).removeView(tab.view);
            }
            webContainer.addView(tab.view, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
        }
        try { tab.view.onResume(); } catch (Exception ignored) {}
        // Pestaña restaurada: carga recién al abrirla.
        if (tab.pendingUrl != null && tab.view.getUrl() == null) {
            String pending = tab.pendingUrl;
            tab.pendingUrl = null;
            tab.view.loadUrl(pending);
        }
        String url = tab.view.getUrl();
        if (url == null) url = tab.pendingUrl;
        if (urlInput != null) {
            urlInput.setText(url == null || url.equals("about:blank")
                    ? "" : url);
        }
        updateBrowserChrome(url == null ? "" : url);
        saveTabsState();
    }

    private void closeBrowserTab(int index) {
        if (index < 0 || index >= browserTabs.size()) return;
        // Si esa pestaña estaba en pantalla completa, salir primero:
        // nunca queda una vista huérfana sobre la app.
        if (customView != null && customViewTab == browserTabs.get(index)) {
            hideCustomView();
        }
        BrowserTab removed = browserTabs.remove(index);
        try {
            if (removed.view.getParent() != null) {
                ((ViewGroup) removed.view.getParent())
                        .removeView(removed.view);
            }
            removed.view.stopLoading();
            removed.view.destroy();
        } catch (Exception ignored) {}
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

    /** Lista de pestañas bonita: tarjeta por pestaña, cerrar con ✕. */
    private void showBrowserTabs() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(14), dp(18), dp(18));
        scroll.addView(box);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(scroll).create();

        Button newTab = goldButton("Nueva pestaña");
        setLeftIcon(newTab, "plus", GOLD_LIGHT, 20);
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

        for (int i = 0; i < browserTabs.size(); i++) {
            final int index = i;
            BrowserTab tab = browserTabs.get(i);
            String url = tab.view.getUrl();
            if (url == null) url = tab.pendingUrl;
            String host = NetPolicy.browserHost(url);
            String title = tab.title == null || tab.title.isEmpty()
                    ? (host == null ? "Página de inicio" : host)
                    : tab.title;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(12), dp(8), dp(12));
            boolean active = index == activeTabIndex;
            row.setBackground(new RippleDrawable(
                    ColorStateList.valueOf(Color.parseColor("#44D4AF37")),
                    rounded(active ? GOLD_SOFT : SURFACE_2, 20,
                            active ? GOLD_DARK : CARD_STROKE, 1),
                    rounded(Color.WHITE, 20, Color.WHITE, 0)));
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            rowLp.topMargin = dp(10);
            row.setLayoutParams(rowLp);
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            TextView titleView = text(title,
                    15, Color.WHITE, active);
            titleView.setSingleLine(true);
            titleView.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(titleView);
            TextView urlView = text(host == null
                    ? "NavShield Pro" : url, 12, GRAY_TEXT, false);
            urlView.setSingleLine(true);
            urlView.setEllipsize(TextUtils.TruncateAt.END);
            urlView.setPadding(0, dp(3), 0, 0);
            texts.addView(urlView);
            row.addView(texts, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            Button close = browserIconButton("close", "Cerrar pestaña", 16);
            close.setOnClickListener(v -> {
                dialog.dismiss();
                closeBrowserTab(index);
                showTab(1);
            });
            row.addView(close);
            row.setOnClickListener(v -> {
                dialog.dismiss();
                switchToTab(index);
                showTab(1);
            });
            box.addView(row);
        }
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    rounded(Color.parseColor("#1E1E22"), 28, CARD_STROKE, 1));
            android.view.WindowManager.LayoutParams lp =
                    dialog.getWindow().getAttributes();
            lp.gravity = Gravity.BOTTOM;
            lp.width = android.view.WindowManager.LayoutParams.MATCH_PARENT;
            dialog.getWindow().setAttributes(lp);
        }
    }

    private void startVoiceSearch() {
        try {
            Intent intent = new Intent(
                    android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "es-MX");
            intent.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,
                    "Di qué quieres buscar");
            startActivityForResult(intent, REQ_VOICE);
        } catch (Exception ignored) {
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

    private boolean isSecurityHost(String host) {
        if (host == null || !Prefs.securityOn(this)) return false;
        if (V3Policy.isProtectedDomain(host)) return false;
        if (BlockList.get().isUserAllowed(host)) return false;
        java.io.File updated = new java.io.File(getFilesDir(),
                BlockList.SECURITY_FILE);
        long stamp = updated.exists() ? updated.lastModified() : 0;
        java.util.Set<String> set = securityHosts;
        if (set == null || stamp != securityHostsStamp) {
            synchronized (MainActivity.class) {
                if (securityHosts == null || stamp != securityHostsStamp) {
                    securityHosts = loadSecurityHosts(updated);
                    securityHostsStamp = stamp;
                }
                set = securityHosts;
            }
        }
        String cur = host;
        while (true) {
            if (set.contains(cur)) return true;
            int dot = cur.indexOf('.');
            if (dot < 0) return false;
            cur = cur.substring(dot + 1);
            if (!cur.contains(".")) return set.contains(cur);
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
                if (d.contains(".")) set.add(d);
            }
            reader.close();
        } catch (Exception ignored) {
            // Sin lista legible no se inventa un bloqueo de seguridad.
        } finally {
            if (in != null) try { in.close(); } catch (Exception ignored) {}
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
        if (tab == null || tab.errorPageShown) return;
        tab.errorPageShown = true;
        String retry = "";
        if (url != null && NetPolicy.browserHost(url) != null) {
            String jsUrl = url.replace("\\", "\\\\").replace("'", "\\'");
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
                + "← Volver</button></body></html>";
        try {
            tab.view.loadDataWithBaseURL("about:blank", page,
                    "text/html", "utf-8", null);
        } catch (Exception ignored) {}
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
        ws.setDomStorageEnabled(NetPolicy.browserSavesData(privateMode));
        ws.setDatabaseEnabled(NetPolicy.browserSavesData(privateMode));
        ws.setSaveFormData(false);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        ws.setBuiltInZoomControls(true);
        ws.setDisplayZoomControls(false);
        ws.setMediaPlaybackRequiresUserGesture(true);
        // Pestañas de verdad: enlaces target="_blank" abren pestaña,
        // pero window.open automático sin gesto no abre nada.
        ws.setSupportMultipleWindows(true);
        ws.setJavaScriptCanOpenWindowsAutomatically(false);
        if (Build.VERSION.SDK_INT >= 26) ws.setSafeBrowsingEnabled(true);
        ws.setAllowFileAccess(false);
        ws.setAllowContentAccess(false);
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

        view.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onReceivedTitle(WebView v, String title) {
                tab.title = title == null ? "" : title;
                if (tab == activeTab()) currentPageTitle = tab.title;
                saveTabsState();
            }

            @Override
            public void onProgressChanged(WebView v, int progress) {
                if (tab != activeTab() || browserProgress == null) return;
                browserProgress.setProgress(progress);
                browserProgress.setVisibility(
                        progress >= 100 ? View.GONE : View.VISIBLE);
            }

            // Pantalla completa de video: horizontal + pantalla
            // encendida; al salir se restaura todo.
            @Override
            public void onShowCustomView(View custom,
                    CustomViewCallback callback) {
                if (customView != null) {
                    callback.onCustomViewHidden();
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
            }

            @Override
            public void onHideCustomView() {
                hideCustomView();
            }

            // target="_blank" con gesto: pestaña nueva. window.open
            // automático sin gesto: se ignora, no crea pestaña ni
            // roba el foco. Límite de pestañas con aviso.
            @Override
            public boolean onCreateWindow(WebView v, boolean isDialog,
                    boolean isUserGesture, android.os.Message resultMsg) {
                if (!isUserGesture) return false;
                if (browserTabs.size() >= MAX_BROWSER_TABS) {
                    Toast.makeText(MainActivity.this, "Ya tienes "
                            + MAX_BROWSER_TABS + " pestañas abiertas. "
                            + "Cierra una para abrir otra.",
                            Toast.LENGTH_LONG).show();
                    return false;
                }
                BrowserTab newTab = new BrowserTab();
                newTab.view = createWebView(newTab);
                browserTabs.add(newTab);
                switchToTab(browserTabs.size() - 1);
                showTab(1);
                WebView.WebViewTransport transport =
                        (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(newTab.view);
                resultMsg.sendToTarget();
                saveTabsState();
                return true;
            }

            @Override
            public void onCloseWindow(WebView v) {
                int index = browserTabs.indexOf(tab);
                if (index >= 0) closeBrowserTab(index);
            }

            // Permisos web (cámara/micrófono): mensaje claro. NavShield Pro
            // no tiene esos permisos de Android, así que se niega
            // explicándolo, nunca en silencio ni página en blanco.
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> {
                    try { request.deny(); } catch (Exception ignored) {}
                    if (tab == activeTab()) {
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("Permiso de la página")
                                .setMessage("Esta página pide usar tu "
                                        + "cámara o micrófono. NavShield Pro no "
                                        + "tiene ese permiso, así que no se "
                                        + "lo di. La página sigue cargando "
                                        + "sin eso.")
                                .setPositiveButton("Entendido", null)
                                .show();
                    }
                });
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin,
                    GeolocationPermissions.Callback callback) {
                try { callback.invoke(origin, false, false); }
                catch (Exception ignored) {}
                if (tab == activeTab()) {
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
                if (fileChooserCallback != null) {
                    fileChooserCallback.onReceiveValue(null);
                }
                fileChooserCallback = callback;
                cameraPhotoUri = null;
                try {
                    Intent intent = params.createIntent();
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    Intent chooser = Intent.createChooser(intent,
                            "Elige un archivo");
                    boolean wantsImage = params.isCaptureEnabled();
                    if (!wantsImage && params.getAcceptTypes() != null) {
                        for (String type : params.getAcceptTypes()) {
                            if (type != null && (type.startsWith("image/")
                                    || type.equals("*/*"))) {
                                wantsImage = true;
                                break;
                            }
                        }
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
                                cameraPhotoUri = getContentResolver().insert(
                                        android.provider.MediaStore.Images
                                                .Media.EXTERNAL_CONTENT_URI,
                                        values);
                            } catch (Exception ignored) {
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
                } catch (Exception e) {
                    fileChooserCallback = null;
                    cameraPhotoUri = null;
                    Toast.makeText(MainActivity.this,
                            "No se pudo abrir el selector de archivos",
                            Toast.LENGTH_SHORT).show();
                    return false;
                }
            }
        });
        view.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v,
                                                    WebResourceRequest request) {
                String url = request.getUrl().toString();
                String scheme = request.getUrl().getScheme();
                if ("http".equals(scheme) || "https".equals(scheme)) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception ignored) {
                    Toast.makeText(MainActivity.this,
                            "No hay app para abrir ese enlace",
                            Toast.LENGTH_SHORT).show();
                }
                return true;
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(
                    WebView v, WebResourceRequest request) {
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
                boolean inList = active && BlockList.get().isBlocked(host);
                boolean casino = active
                        && BlockList.get().isCasinoBlocked(host);
                boolean userBlocked = active
                        && BlockList.get().isUserBlocked(host)
                        && !BlockList.get().isUserAllowed(host);
                // Traducir por proxy no salta un casino/bloqueado: si
                // la página principal es el traductor envolviendo un
                // sitio bloqueado, también se bloquea.
                boolean translateBypass = false;
                String wrappedHost = null;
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
                    } catch (Exception ignored) {}
                }
                boolean block = security || translateBypass
                        || NetPolicy.shouldBlockBrowserRequest(
                                url, mainFrame, inList,
                                !active, casino, userBlocked);
                if (!block) return null;
                browserBlocked.incrementAndGet();
                tab.blocked.incrementAndGet();
                Stats.recordBlocked(MainActivity.this, host);
                QueryLog.record(MainActivity.this, host, true);
                runOnUiThread(() -> updateBrowserChrome(
                        webView == null ? "" : webView.getUrl()));
                if (mainFrame && (security || casino || userBlocked
                        || translateBypass)) {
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
            }

            @Override
            public void onReceivedError(WebView v,
                    WebResourceRequest request, WebResourceError error) {
                if (request == null || !request.isForMainFrame()) return;
                String url = request.getUrl() == null
                        ? "" : request.getUrl().toString();
                int code = error == null ? 0 : error.getErrorCode();
                runOnUiThread(() -> showBrowserError(tab, url,
                        "No se pudo cargar la página",
                        networkErrorDetail(code)));
            }

            @Override
            public void onReceivedSslError(WebView v,
                    SslErrorHandler handler,
                    android.net.http.SslError error) {
                // Nunca se acepta un certificado malo en silencio.
                try { handler.cancel(); } catch (Exception ignored) {}
                String url = error == null ? "" : error.getUrl();
                runOnUiThread(() -> showBrowserError(tab, url,
                        "Conexión no segura",
                        "El certificado de este sitio no es válido. "
                                + "Podría ser una página falsa, así que "
                                + "NavShield Pro no la cargó. Si es tu banco o "
                                + "una red social, mejor entra desde su "
                                + "app oficial."));
            }

            @Override
            public void onPageStarted(WebView v, String url,
                                      android.graphics.Bitmap favicon) {
                tab.errorPageShown = false;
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
                // Avisos de cookies fuera desde el inicio, sin destello
                // (en pausa no: la pausa es para que el sitio se arregle).
                if (!AdBlockVpnService.paused) {
                    try {
                        v.evaluateJavascript(BrowserAddons.cookieConsentScript(
                                Prefs.addonCookieConsent(MainActivity.this)),
                                null);
                    } catch (Exception ignored) {}
                }
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                if (url != null && !url.startsWith("data:")
                        && !url.equals("about:blank")) {
                    if (tab == activeTab() && urlInput != null) {
                        urlInput.setText(url);
                    }
                    if (V3Policy.shouldRecordHistory(privateMode, url)) {
                        Prefs.setHistory(MainActivity.this, V3Policy.addEntry(
                                Prefs.history(MainActivity.this),
                                tab.title, url, 100));
                    }
                    applyAddonsToPage(v);
                    saveTabsState();
                }
                if (tab == activeTab()) updateBrowserChrome(url);
            }
        });
        view.setDownloadListener((url, userAgent, contentDisposition,
                                     mimeType, contentLength) -> {
            // blob:/data: no son archivos que Android pueda bajar:
            // mensaje claro en vez de error seco.
            if (url != null && (url.startsWith("blob:")
                    || url.startsWith("data:"))) {
                Toast.makeText(this, "Esa descarga es temporal y Android "
                        + "no la puede guardar desde aquí. Prueba con el "
                        + "botón de descargar del sitio o mantén "
                        + "presionado el enlace.",
                        Toast.LENGTH_LONG).show();
                return;
            }
            try {
                android.app.DownloadManager dm =
                        getSystemService(android.app.DownloadManager.class);
                android.app.DownloadManager.Request req =
                        new android.app.DownloadManager.Request(Uri.parse(url));
                req.setNotificationVisibility(
                        android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                req.setMimeType(mimeType);
                // Con las cookies y el navegador de esta sesión, para
                // que descargas con sesión iniciada no fallen.
                String cookies = CookieManager.getInstance().getCookie(url);
                if (cookies != null && !cookies.isEmpty()) {
                    req.addRequestHeader("Cookie", cookies);
                }
                String ua = userAgent != null && !userAgent.isEmpty()
                        ? userAgent : view.getSettings().getUserAgentString();
                if (ua != null && !ua.isEmpty()) {
                    req.addRequestHeader("User-Agent", ua);
                }
                String fileName = URLUtil.guessFileName(url,
                        contentDisposition, mimeType);
                req.setTitle(fileName);
                req.setDescription("Descarga de NavShield Pro");
                try {
                    req.setDestinationInExternalPublicDir(
                            android.os.Environment.DIRECTORY_DOWNLOADS,
                            fileName);
                } catch (Exception ignored) {}
                req.setAllowedOverMetered(true);
                req.setAllowedOverRoaming(true);
                if (dm != null) {
                    dm.enqueue(req);
                    Toast.makeText(this, privateMode
                            ? "Descargando… el archivo queda guardado "
                                    + "fuera del modo privado"
                            : "Descargando… revisa tus notificaciones",
                            Toast.LENGTH_LONG).show();
                }
            } catch (Exception ignored) {
                Toast.makeText(this, "No se pudo descargar ese archivo. "
                        + "Revisa tu internet e inténtalo otra vez.",
                        Toast.LENGTH_LONG).show();
            }
        });
        return view;
    }

    /** Sale de pantalla completa y restaura orientación/pantalla. */
    private void hideCustomView() {
        if (customView == null) return;
        FrameLayout decor = (FrameLayout) getWindow().getDecorView();
        decor.removeView(customView);
        customView = null;
        customViewTab = null;
        getWindow().clearFlags(
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setRequestedOrientation(orientationBeforeFullscreen);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_VISIBLE);
        if (customViewCallback != null) {
            customViewCallback.onCustomViewHidden();
            customViewCallback = null;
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
                new LinearLayout.LayoutParams(dp(76), dp(40));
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
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER);
        bottomBar.setPadding(dp(8), dp(2), dp(8), dp(2));
        bottomBar.setBackgroundColor(Color.parseColor("#121216"));
        browserBackButton = browserIconButton("back", "Atrás", 30);
        browserBackButton.setOnClickListener(v -> {
            if (webView.canGoBack()) webView.goBack();
        });
        bottomBar.addView(browserBackButton);
        browserForwardButton = browserIconButton("forward", "Adelante", 30);
        browserForwardButton.setOnClickListener(v -> {
            if (webView.canGoForward()) webView.goForward();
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
        if (tab != null) tab.title = "";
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
        try {
            for (BrowserTab t : browserTabs) {
                t.view.clearCache(true);
                t.view.clearHistory();
                t.view.clearFormData();
                t.view.clearSslPreferences();
                t.view.clearMatches();
            }
            CookieManager cm = CookieManager.getInstance();
            cm.removeAllCookies(null);
            cm.removeSessionCookies(null);
            cm.flush();
            WebStorage.getInstance().deleteAllData();
            try {
                WebViewDatabase.getInstance(this)
                        .clearHttpAuthUsernamePassword();
            } catch (Exception ignored) {}
            try {
                GeolocationPermissions.getInstance().clearAll();
            } catch (Exception ignored) {}
            if (Build.VERSION.SDK_INT >= 26) {
                try {
                    android.view.autofill.AutofillManager afm =
                            getSystemService(
                                    android.view.autofill.AutofillManager.class);
                    if (afm != null) afm.cancel();
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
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
                + "return 'ok';}catch(e){return 'error';}})()";
        for (BrowserTab t : browserTabs) {
            try { t.view.evaluateJavascript(script, null); }
            catch (Exception ignored) {}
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
        } catch (Exception ignored) {}
    }

    private void deleteRecursively(java.io.File file) {
        if (file == null || !file.exists()) return;
        java.io.File[] children = file.listFiles();
        if (children != null) {
            for (java.io.File child : children) deleteRecursively(child);
        }
        try { file.delete(); } catch (Exception ignored) {}
    }

    private void confirmClearBrowserData() {
        new AlertDialog.Builder(this)
                .setTitle("Borrar datos del navegador")
                .setMessage("Se borran cookies, historial, caché y datos "
                        + "de sitios del navegador NavShield Pro. "
                        + "Tu contador y ajustes no se tocan.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Borrar", (d, w) -> {
                    Prefs.clearHistory(this);
                    clearServiceWorkersViaJs();
                    clearBrowserData();
                    loadBrowserHome();
                    Toast.makeText(this, "Datos del navegador borrados",
                            Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void destroyAllTabs() {
        if (customView != null) hideCustomView();
        for (BrowserTab t : browserTabs) {
            try {
                if (t.view.getParent() != null) {
                    ((ViewGroup) t.view.getParent()).removeView(t.view);
                }
                t.view.stopLoading();
                t.view.destroy();
            } catch (Exception ignored) {}
        }
        browserTabs.clear();
        activeTabIndex = 0;
    }

    /**
     * Modo privado (v4.1). Límite honesto de Android/WebView: no hay
     * aislamiento por pestaña ni perfil separado en la misma sesión
     * sin librerías nuevas (un solo almacén de cookies/datos por app;
     * cambiar de directorio de datos exige reiniciar el proceso).
     * Por eso, para minimizar el daño a las sesiones normales:
     * al ENTRAR no se borra nada (tus sesiones normales quedan en
     * disco y tus pestañas normales se guardan para volver), y solo
     * al SALIR se limpia todo lo que la sesión privada pudo tocar
     * (cookies, caché, almacenamiento, service workers). Eso puede
     * cerrar sesiones normales abiertas antes: es el precio que
     * impone WebView, y se avisa en el mensaje al salir.
     * FLAG_SECURE en privado: la miniatura de Recientes sale en negro.
     */
    private void setPrivateMode(boolean on) {
        if (on == privateMode) return;
        if (on) {
            saveTabsState(); // pestañas normales para volver después
            privateMode = true;
            privateSessionAliveInProcess = true;
            Prefs.setPrivateBrowsing(this, true);
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            destroyAllTabs();
            newBrowserTab(null);
            Toast.makeText(this,
                    "Modo privado encendido: no se guarda historial",
                    Toast.LENGTH_LONG).show();
        } else {
            // Limpiar service workers/Cache Storage por JS y darles un
            // momento antes de destruir las vistas privadas.
            clearServiceWorkersViaJs();
            handler.postDelayed(() -> {
                destroyAllTabs();
                clearBrowserData();
                privateMode = false;
                privateSessionAliveInProcess = false;
                Prefs.setPrivateBrowsing(this, false);
                getWindow().clearFlags(
                        WindowManager.LayoutParams.FLAG_SECURE);
                if (!restoreSavedTabs()) newBrowserTab(null);
                Toast.makeText(this, "Modo privado apagado: datos "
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
        webView.loadUrl(url);
    }

    // ---------- Complementos propios: gratis, sin tienda ----------
    private void runPageScript(String script) {
        if (webView == null || script == null) return;
        try {
            webView.evaluateJavascript(script, null);
        } catch (Exception ignored) {
            // Un script que falle nunca debe tumbar la app.
        }
    }

    private void applyAddonsToPage() {
        applyAddonsToPage(webView);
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
            view.evaluateJavascript(BrowserAddons.applyOnLoadScript(
                    Prefs.addonDarkMode(this),
                    active && Prefs.addonHideAdGaps(this),
                    active && Prefs.addonFastAds(this),
                    !paused && Prefs.addonCookieConsent(this)), null);
        } catch (Exception ignored) {}
    }

    private Switch addonSwitch(LinearLayout box, String kind, String title, String desc,
                               boolean checked,
                               android.widget.CompoundButton.OnCheckedChangeListener listener) {
        TextView t = text(title, 16, Color.WHITE, true);
        setLeftIcon(t, kind, GOLD_LIGHT, 21);
        t.setPadding(0, dp(14), 0, 0);
        box.addView(t);
        box.addView(hint(desc));
        Switch sw = new Switch(this);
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

        addonSwitch(box, "bolt", "Anuncios rapidísimos",
                "En videos web, si sale un anuncio lo silencia, lo pone "
                + "rapidísimo y pulsa Saltar cuando se puede. Al terminar "
                + "vuelve a la velocidad y volumen normales. Solo en el "
                + "navegador de NavShield Pro, no en apps oficiales.",
                Prefs.addonFastAds(this), (button, checked) -> {
                    Prefs.setAddonFastAds(this, checked);
                    runPageScript(BrowserAddons.fastAdsScript(checked));
                });

        addonSwitch(box, "cookie", "Quitar avisos de cookies",
                "Esconde los avisos de cookies que tapan la página. "
                + "Solo los esconde: no acepta nada por ti.",
                Prefs.addonCookieConsent(this), (button, checked) -> {
                    Prefs.setAddonCookieConsent(this, checked);
                    runPageScript(BrowserAddons.cookieConsentScript(checked));
                });

        addonSwitch(box, "moon", "Modo oscuro en páginas",
                "Oscurece las páginas blancas para cuidar tus ojos. "
                + "Se aplica al cargar y se quita al apagarlo.",
                Prefs.addonDarkMode(this), (button, checked) -> {
                    Prefs.setAddonDarkMode(this, checked);
                    runPageScript(BrowserAddons.darkModeScript(checked));
                });

        addonSwitch(box, "layout", "Quitar huecos de anuncios",
                "Esconde los espacios vacíos donde iban anuncios "
                + "bloqueados, para que la página se vea limpia.",
                Prefs.addonHideAdGaps(this), (button, checked) -> {
                    Prefs.setAddonHideAdGaps(this, checked);
                    runPageScript(BrowserAddons.hideAdGapsScript(checked));
                });

        TextView speedTitle = text("Velocidad de video", 16, Color.WHITE, true);
        setLeftIcon(speedTitle, "bolt", GOLD_LIGHT, 21);
        speedTitle.setPadding(0, dp(14), 0, 0);
        box.addView(speedTitle);
        box.addView(hint("Acelera los videos de la página abierta."));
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
        speedButtons[selectedSpeed].setTextColor(GOLD_LIGHT);
        box.addView(speedRow);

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
                        } catch (Exception ignored) {}
                        Toast.makeText(this, count > 0
                                ? "Video a " + BrowserAddons.VIDEO_SPEED_LABELS[
                                        Prefs.addonVideoSpeedIndex(this)]
                                : "No hay video en esta página",
                                Toast.LENGTH_SHORT).show();
                    });
        } catch (Exception ignored) {}
    }

    private void translateCurrentPage() {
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
        webView.loadUrl(translated);
    }

    private void openCleanReader() {
        String current = webView == null ? null : webView.getUrl();
        if (NetPolicy.browserHost(current) == null) {
            Toast.makeText(this, "Abre primero un artículo para leerlo limpio",
                    Toast.LENGTH_LONG).show();
            return;
        }
        try {
            webView.evaluateJavascript(
                    BrowserAddons.readerExtractScript(), result -> {
                        String extracted =
                                BrowserAddons.decodeJsStringResult(result);
                        webView.loadDataWithBaseURL("about:blank",
                                BrowserAddons.readerHtml(extracted),
                                "text/html", "utf-8", null);
                    });
        } catch (Exception ignored) {
            Toast.makeText(this, "No se pudo abrir el lector en esta página",
                    Toast.LENGTH_LONG).show();
        }
    }

    /** Descarga si es archivo directo público; si no, avisa en simple. */


    // ---------- Actualización de la app desde GitHub ----------
    private void checkAppUpdate(final boolean manual) {
        lastUpdateCheckAttemptMs = System.currentTimeMillis();
        if (manual) Toast.makeText(this, "Buscando actualización…",
                Toast.LENGTH_SHORT).show();
        AppUpdater.checkAsync(this, (checked, tag, apk) -> runOnUiThread(() -> {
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
                        } catch (Exception ignored) {}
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

    // ---------- Favoritos e historial ----------
    private void saveFavorite() {
        String url = webView == null ? null : webView.getUrl();
        if (!V3Policy.isSavableUrl(url)) {
            Toast.makeText(this, "Abre primero una página para guardarla",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        if (privateMode) {
            Toast.makeText(this, "En modo privado no se guarda nada",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        Prefs.setFavorites(this, V3Policy.addEntry(
                Prefs.favorites(this), currentPageTitle, url, 100));
        Toast.makeText(this, "Guardado en favoritos", Toast.LENGTH_SHORT).show();
        updateBrowserChrome(url);
    }

    /** Caché de logos de favoritos (favicon por dominio). */
    private final Map<String, Bitmap> faviconCache = new HashMap<>();

    private void showSavedList(final boolean favorites) {
        final java.util.List<String[]> entries = V3Policy.parseEntries(
                favorites ? Prefs.favorites(this) : Prefs.history(this));
        if (entries.isEmpty()) {
            Toast.makeText(this, favorites
                    ? "Todavía no tienes favoritos. Toca la estrella en una página."
                    : "Sin historial todavía.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        // v4.2.1: cada favorito/anclado con el logo de su página;
        // si el sitio no da logo, queda la letra de respaldo.
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(8), dp(4), dp(8), dp(4));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(favorites ? "Favoritos" : "Historial")
                .setView(scroll)
                .setNegativeButton("Cerrar", null);
        if (!favorites) {
            builder.setNeutralButton("Borrar historial", (d, w) -> {
                Prefs.clearHistory(this);
                Toast.makeText(this, "Historial borrado", Toast.LENGTH_SHORT).show();
            });
        } else {
            builder.setNeutralButton("Quitar uno…", (d, w) -> {
                String[] urls = new String[entries.size()];
                for (int i = 0; i < entries.size(); i++) urls[i] = entries.get(i)[0];
                new AlertDialog.Builder(this)
                        .setTitle("Quitar de favoritos")
                        .setItems(urls, (d2, which) -> {
                            Prefs.setFavorites(this, V3Policy.removeEntry(
                                    Prefs.favorites(this), entries.get(which)[1]));
                            Toast.makeText(this, "Quitado de favoritos",
                                    Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Cancelar", null)
                        .show();
            });
        }
        final AlertDialog dialog = builder.create();
        for (final String[] entry : entries) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(8), dp(10), dp(8));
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
            row.addView(iconBox, new LinearLayout.LayoutParams(dp(44), dp(44)));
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
            row.setOnClickListener(v -> {
                dialog.dismiss();
                showTab(1);
                webView.loadUrl(entry[1]);
            });
            list.addView(row);
            loadFavicon(entry[1], logo);
        }
        dialog.show();
    }

    /** Baja el logo de la página (su propio dominio); si no hay, letra. */
    private void loadFavicon(final String pageUrl, final ImageView logo) {
        final String favicon = BrowserHomePolicy.faviconUrl(pageUrl);
        if (favicon.isEmpty()) return;
        Bitmap cached = faviconCache.get(favicon);
        if (cached != null) {
            logo.setImageBitmap(cached);
            logo.setVisibility(View.VISIBLE);
            return;
        }
        final String origin = favicon.substring(
                0, favicon.length() - "favicon.ico".length());
        new Thread(() -> {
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
                faviconCache.put(favicon, found);
                logo.setImageBitmap(found);
                logo.setVisibility(View.VISIBLE);
            });
        }, "navshield-favicon").start();
    }

    private Bitmap downloadBitmap(String url) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(4000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "NavShieldPro/4.2.1 (Android)");
            if (conn.getResponseCode() != 200) return null;
            InputStream in = conn.getInputStream();
            Bitmap bitmap = BitmapFactory.decodeStream(in);
            in.close();
            return bitmap;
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
        name.setSingleLine(true);
        name.setEllipsize(null);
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
        value.setSingleLine(true);
        value.setEllipsize(null);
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

        LinearLayout topCard = card();
        topCard.addView(cardTitle("trophy", "Lo que más se bloquea"));
        topBox = new LinearLayout(this);
        topBox.setOrientation(LinearLayout.VERTICAL);
        topBox.setPadding(0, dp(8), 0, 0);
        topCard.addView(topBox);
        root.addView(topCard);

        LinearLayout logCard = card();
        logCard.addView(cardTitle("history", "Actividad reciente"));
        logCard.addView(hint("Toca un sitio para bloquearlo o permitirlo."));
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
        logCard.addView(logSearch);
        logBox = new LinearLayout(this);
        logBox.setOrientation(LinearLayout.VERTICAL);
        logBox.setPadding(0, dp(8), 0, 0);
        logCard.addView(logBox);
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
                    "ban".equals(iconKind) ? RED : GREEN, 20));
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
            catch (Exception ignored) {}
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
                        LinearLayout row = logRow("ban",
                                t.substring(0, sp), domain, null);
                        makeDomainRowClickable(row, domain);
                        logBox.addView(row);
                    } else if (!t.isEmpty()) {
                        LinearLayout row = logRow("ban", null, t, null);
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
            LinearLayout row = logRow(e.blocked ? "ban" : "check",
                    e.time, e.domain, null);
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
        secSwitch.setChecked(Prefs.securityOn(this));
        secSwitch.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setSecurityOn(this, checked);
            Toast.makeText(this, checked
                    ? "Seguridad encendida: sitios falsos y minería bloqueados"
                    : "Seguridad apagada", Toast.LENGTH_LONG).show();
        });
        secRow.addView(secSwitch);
        secCard.addView(secRow);
        secCard.addView(hint("Bloquea sitios falsos que roban contraseñas y "
                + "páginas que minan con tu teléfono. Bancos y redes nunca "
                + "se bloquean por esta lista."));
        root.addView(secCard);

        // Listas
        LinearLayout listCard = card();
        listCard.addView(cardTitle("clipboard", "Listas"));
        listCard.addView(hint("Los sitios de anuncios que se bloquean. Se actualizan solas cada semana."));
        listInfoText = text("", 13, GRAY_TEXT, false);
        listInfoText.setPadding(0, dp(8), 0, 0);
        listInfoText.setLineSpacing(dp(3), 1.0f);
        listCard.addView(listInfoText);
        updateButton = goldButton("Actualizar ahora");
        updateButton.setOnClickListener(v -> {
            updateButton.setEnabled(false);
            updateButton.setText("Actualizando…");
            ListUpdater.updateAsync(this, (ok, msg) -> runOnUiThread(() -> {
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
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
        learnSwitch.setChecked(Prefs.learnOn(this));
        learnSwitch.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setLearnOn(this, checked);
            Toast.makeText(this, checked
                    ? "NavShield Pro aprende en tu teléfono. Nada se manda a internet."
                    : "Aprendizaje apagado.", Toast.LENGTH_LONG).show();
        });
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
        TextView dohLabel = text("DNS cifrado", 16, Color.WHITE, true);
        setLeftIcon(dohLabel, "lock", GOLD_LIGHT, 20);
        dohRow.addView(dohLabel, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Switch dohSwitch = new Switch(this);
        styleSwitch(dohSwitch);
        dohSwitch.setChecked(Prefs.dohOn(this));
        dohSwitch.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setDohOn(this, checked);
            Toast.makeText(this, checked
                    ? "DNS cifrado encendido. Si falla, usa el normal solo."
                    : "DNS cifrado apagado", Toast.LENGTH_LONG).show();
        });
        dohRow.addView(dohSwitch);
        dnsCard.addView(dohRow);
        dnsCard.addView(hint("Tus consultas viajan cifradas y ni tu compañía "
                + "ve qué sitios buscas. Apagado por defecto; si el cifrado "
                + "falla, NavShield Pro usa el DNS normal para no dejarte sin internet."));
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
                + "están apagadas. En la pestaña Navegador está el modo "
                + "privado, que no guarda historial, cookies ni caché."));
        searchBox = new LinearLayout(this);
        searchBox.setOrientation(LinearLayout.VERTICAL);
        browserCard.addView(searchBox);
        buildSearchOptions();
        Button clearBrowser = goldButton("Borrar datos del navegador");
        setLeftIcon(clearBrowser, "trash", GOLD_LIGHT, 20);
        clearBrowser.setOnClickListener(v -> confirmClearBrowserData());
        browserCard.addView(clearBrowser);
        root.addView(browserCard);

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
        autoStartSwitch.setChecked(Prefs.autoStart(this));
        autoStartSwitch.setOnCheckedChangeListener((b, checked) -> {
            Prefs.setAutoStart(this, checked);
            if (checked && VpnService.prepare(this) != null) {
                Toast.makeText(this,
                        "Primero enciende el bloqueador una vez y acepta el permiso",
                        Toast.LENGTH_LONG).show();
            }
        });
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
                "NavShield Pro" + "\n" + "Navegador sin anuncios y bloqueador para todo el teléfono, gratis" + "\n"
                + "Bloqueador de anuncios para todo el teléfono" + "\n"
                + "Creador: Edgar Giovani Escamilla (@_egxgio)" + "\n"
                + "Proyecto personal en desarrollo." + "\n"
                + "Desarrollado en Java para Android" + "\n"
                + "(Android SDK \u00b7 VpnService)" + "\n"
                + "Versi\u00f3n " + AppUpdater.currentVersion(this),
                12, GRAY_TEXT, false);
        about.setGravity(Gravity.CENTER);
        about.setPadding(0, dp(8), 0, 0);
        about.setLineSpacing(dp(2), 1.0f);
        aboutCard.addView(about);
        root.addView(aboutCard);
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
        for (String domain : show) {
            discoveredBox.addView(discoveredRow(domain, false));
        }
        for (String domain : learned) {
            discoveredBox.addView(discoveredRow(domain, true));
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

    /** Apps con lanzador (sin QUERY_ALL_PACKAGES) para excluir del filtro. */
    private void loadApps() {
        appsLoaded = true;
        TextView loading = text("Cargando apps…", 13, GRAY_TEXT, false);
        loading.setPadding(0, dp(8), 0, 0);
        appsBox.addView(loading);
        new Thread(() -> {
            PackageManager pm = getPackageManager();
            Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            List<ResolveInfo> resolved = pm.queryIntentActivities(main, 0);
            List<String[]> apps = new ArrayList<>(); // [nombre, paquete]
            Set<String> seen = new java.util.HashSet<>();
            for (ResolveInfo ri : resolved) {
                String pkg = ri.activityInfo.packageName;
                if (pkg.equals(getPackageName()) || !seen.add(pkg)) continue;
                CharSequence label = ri.loadLabel(pm);
                apps.add(new String[]{label == null ? pkg : label.toString(), pkg});
            }
            Collections.sort(apps, (a, b) -> a[0].compareToIgnoreCase(b[0]));
            runOnUiThread(() -> {
                appsBox.removeAllViews();
                Set<String> excluded = Prefs.excludedApps(this);
                for (String[] app : apps) {
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(4), dp(2), 0, dp(2));
                    row.setMinimumHeight(dp(52));
                    TextView label = text(app[0], 15, Color.WHITE, false);
                    row.addView(label, new LinearLayout.LayoutParams(
                            0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                    Switch sw = new Switch(this);
                    styleSwitch(sw);
                    sw.setChecked(excluded.contains(app[1]));
                    final String pkg = app[1];
                    sw.setOnCheckedChangeListener((b, checked) -> {
                        Prefs.setExcluded(this, pkg, checked);
                        if (AdBlockVpnService.running) {
                            sendServiceAction(AdBlockVpnService.ACTION_RESTART);
                            Toast.makeText(this, "Aplicando cambio…", Toast.LENGTH_SHORT).show();
                        }
                    });
                    row.addView(sw);
                    appsBox.addView(row);
                }
                if (apps.isEmpty()) {
                    appsBox.addView(text("No se pudieron listar las apps.", 13, GRAY_TEXT, false));
                }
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
                + "Es para poder filtrar los anuncios, nada sale de tu teléfono.\n"
                + "3. ¡Listo! Déjala encendida y usa tus apps normal.\n\n"
                + "Si algo deja de cargar, usa Pausar 5 minutos.\n\n"
                + "Sígueme en Instagram: @_egxgio",
                15, Color.WHITE, false);
        body.setPadding(0, dp(14), 0, 0);
        body.setLineSpacing(dp(3), 1.0f);
        box.addView(body);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(new ScrollView(this) {{ addView(box); }})
                .setCancelable(true)
                .setOnCancelListener(d -> Prefs.setWelcomed(this))
                .create();

        Button instagram = goldButton("Sígueme en Instagram  @_egxgio");
        instagram.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.instagram.com/_egxgio")));
            } catch (Exception ignored) {
                Toast.makeText(this, "Instagram: @_egxgio", Toast.LENGTH_LONG).show();
            }
        });
        box.addView(instagram);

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
        });
        box.addView(start);

        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(
                    new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        }
    }

    private void explainVpnThenStart(final Intent prepare) {
        new AlertDialog.Builder(this)
                .setTitle("Un permiso y listo")
                .setMessage("Tu teléfono te va a pedir permiso para filtrar los anuncios. "
                        + "Toca Aceptar en la siguiente pantalla.\n\n"
                        + "No es una VPN de otro país ni manda tus datos a ningún servidor: "
                        + "el filtro trabaja dentro de tu teléfono.")
                .setPositiveButton("Continuar", (d, w) -> {
                    Prefs.setVpnExplained(this);
                    startActivityForResult(prepare, REQ_VPN);
                })
                .setNegativeButton("Ahora no", null)
                .show();
    }

    // ---------- Encendido / apagado ----------
    private void onToggle() {
        if (AdBlockVpnService.running || AdBlockVpnService.paused
                || Prefs.isWaitingForNetwork(this)) {
            sendServiceAction(AdBlockVpnService.ACTION_STOP);
            handler.postDelayed(this::refresh, 400);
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

    private void sendServiceAction(String action) {
        Intent i = new Intent(this, AdBlockVpnService.class).setAction(action);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    && !AdBlockVpnService.ACTION_STOP.equals(action)) {
                startForegroundService(i);
            } else {
                startService(i);
            }
        } catch (Exception ignored) {}
        handler.postDelayed(this::refresh, 500);
    }

    private void startVpn() {
        sendServiceAction(AdBlockVpnService.ACTION_START);
        handler.postDelayed(this::refresh, 600);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE) {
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
                    } catch (Exception ignored) {}
                }
            }
            if (resultCode != RESULT_OK && cameraPhotoUri != null) {
                // Foto cancelada: no dejar la imagen vacía en galería.
                try { getContentResolver().delete(cameraPhotoUri, null, null); }
                catch (Exception ignored) {}
            }
            cameraPhotoUri = null;
            if (fileChooserCallback != null) {
                fileChooserCallback.onReceiveValue(results);
                fileChooserCallback = null;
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
        refresh();
    }

    /** Abre Ajustes \u2192 VPN (o red) para revisar el bloqueo sin VPN. */
    private void openVpnOrNetworkSettings() {
        try {
            startActivity(new Intent("android.net.vpn.SETTINGS"));
            return;
        } catch (Exception ignored) {}
        try {
            startActivity(new Intent(Settings.ACTION_WIRELESS_SETTINGS));
        } catch (Exception ignored) {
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
        } catch (Exception ignored) {
            return false;
        }
    }

    private String listInfo() {
        BlockList.get().load(this);
        int count = BlockList.get().size();
        long when = Prefs.lastListUpdate(this);
        String fecha = when == 0
                ? "Todavía no se actualiza en línea"
                : "Actualizada el " + new SimpleDateFormat(
                        "dd MMM yyyy HH:mm", new Locale("es", "MX")).format(new Date(when));
        String mode = "";
        try {
            mode = Settings.Global.getString(getContentResolver(), "private_dns_mode");
        } catch (Exception ignored) {}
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
                + " · DNS cifrado: " + (Prefs.dohOn(this) ? "encendido" : "apagado");
    }

    private void refresh() {
        refreshUpdateCard();
        boolean on = AdBlockVpnService.running;
        boolean paused = AdBlockVpnService.paused;
        int today = Stats.todayCount(this);
        int week = Stats.weekCount(this);
        int total = Stats.totalCount(this);
        String top = Stats.topBlocked(this, 10);
        String log = currentTab == 2 ? logString() : "";
        String info = currentTab == 3 ? listInfo() : "";
        boolean privDns = on && privateDnsBypasses();
        boolean waiting = Prefs.isWaitingForNetwork(this) && !on && !paused;
        boolean lockdown = Prefs.isLockdownEnabled(this)
                || AdBlockVpnService.lockdownEnabled;
        PowerManager pm = getSystemService(PowerManager.class);
        boolean battOk = pm == null || pm.isIgnoringBatteryOptimizations(getPackageName());
        String state = on + "|" + paused + "|" + today + "|" + week + "|" + total
                + "|" + top + "|" + log + "|" + info
                + "|" + Prefs.whitelist(this).hashCode()
                + "|" + Prefs.userBlocked(this).hashCode()
                + "|" + Prefs.candidates(this).hashCode()
                + "|" + Prefs.learned(this).hashCode()
                + "|" + privDns + "|" + lockdown + "|" + waiting
                + "|" + battOk + "|" + currentTab;
        if (state.equals(lastUiState)) return;
        lastUiState = state;

        // Estado con color claro: verde bloqueando, ámbar pausa, gris apagado.
        int stateColor = (paused || waiting) ? AMBER
                : (on ? GREEN : GRAY_TEXT);
        statusText.setText(waiting ? "Esperando red…"
                : paused ? "En pausa · vuelve solo en 5 minutos"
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
                : (on || paused ? "APAGAR" : "ENCENDER"));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor((paused || waiting) ? AMBER : (on ? GOLD : SURFACE_2));
        bg.setShape(GradientDrawable.OVAL);
        bg.setStroke(dp(2), on || paused || waiting ? GOLD_LIGHT : GOLD);
        GradientDrawable toggleMask = new GradientDrawable();
        toggleMask.setShape(GradientDrawable.OVAL);
        toggleMask.setColor(Color.WHITE);
        toggleButton.setBackground(new RippleDrawable(
                ColorStateList.valueOf(Color.parseColor("#44000000")), bg, toggleMask));
        toggleButton.setTextColor(on || paused || waiting
                ? Color.BLACK : GOLD_LIGHT);
        toggleButton.setContentDescription(waiting
                ? "Cancelar la espera de red"
                : on || paused ? "Apagar el bloqueador"
                : "Encender el bloqueador");
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(Color.TRANSPARENT);
        ring.setStroke(dp(2), (paused || waiting) ? AMBER
                : (on ? Color.parseColor("#7A5F14")
                      : Color.parseColor("#4A3F1D")));
        toggleRing.setBackground(ring);
        toggleHint.setText(waiting
                ? "Esperando red… se enciende solo cuando vuelva. "
                        + "Toca CANCELAR para detenerlo."
                : paused
                ? "Está en pausa, se reanuda solo en 5 minutos"
                : (on && lockdown
                      ? "Con bloqueo sin VPN activado, pausar te "
                                + "dejaría sin internet"
                      : on ? "Tus apps están protegidas de anuncios"
                      : "Toca el botón para empezar a bloquear"));
        pauseButton.setVisibility(on || paused ? View.VISIBLE : View.GONE);
        pauseButton.setText(paused ? "Reanudar" : "Pausar 5 minutos");
        setLeftIcon(pauseButton, paused ? "play" : "pause", GOLD_LIGHT, 20);
        // Lockdown: Pausar deshabilitado con explicación (arriba y en
        // la tarjeta de aviso); Reanudar sí se permite.
        boolean pauseBlockedByLockdown = lockdown && !paused;
        pauseButton.setEnabled(!pauseBlockedByLockdown);
        pauseButton.setAlpha(pauseBlockedByLockdown ? 0.45f : 1f);
        if (pauseBlockedByLockdown) {
            pauseButton.setContentDescription("Pausar no disponible: "
                    + "con bloqueo sin VPN activado, pausar te dejaría "
                    + "sin internet");
        }
        setHeroNumber(todayText, today);
        totalText.setText("En total: " + fmt(total));
        if (savingsHomeText != null) {
            String savingsLine = SavingsPolicy.formatData(total)
                    + " y " + SavingsPolicy.formatTime(total)
                    + " ahorrados (estimado)";
            // Tamaño por longitud (como NumberFit): con 15,764 /
            // 100,000 / 1,000,000 la línea se ve completa, sin corte.
            savingsHomeText.setTextSize(savingsLine.length() <= 36 ? 13
                    : savingsLine.length() <= 44 ? 12 : 11);
            savingsHomeText.setText(savingsLine);
        }
        if (savingsDataText != null) {
            String data = SavingsPolicy.formatData(total);
            String time = SavingsPolicy.formatTime(total);
            savingsDataText.setTextSize(Math.min(24,
                    NumberFit.statTextSizeSp(data.length())));
            savingsDataText.setText(data);
            savingsTimeText.setTextSize(Math.min(24,
                    NumberFit.statTextSizeSp(time.length())));
            savingsTimeText.setText(time);
        }
        if (lockdown) {
            warnText.setText("Tienes activo \u201cBloquear conexiones sin VPN\u201d. "
                    + "Apágalo en Ajustes \u2192 VPN \u2192 NavShield Pro, "
                    + "o te quedas sin internet al apagar NavShield Pro.");
            warnButton.setText("Abrir ajustes de VPN");
            warnCard.setVisibility(View.VISIBLE);
        } else if (privDns) {
            warnText.setText("Tienes un servidor puesto en DNS privado "
                    + "y se salta el bloqueo. Ponlo en Automático.");
            warnButton.setText("Abrir ajustes de red");
            warnCard.setVisibility(View.VISIBLE);
        } else {
            warnCard.setVisibility(View.GONE);
        }
        batteryCard.setVisibility(battOk ? View.GONE : View.VISIBLE);

        setStatNumber(statToday, today);
        setStatNumber(statWeek, week);
        setStatNumber(statTotal, total);
        buildTopRows();
        if (currentTab == 2) buildLogRows();
        if (currentTab == 3) {
            listInfoText.setText(info);
            // Lista blanca / Bloqueados por ti / Descubiertos al día
            // en la misma sesión (el estado incluye sus hashes).
            buildWhitelist();
            buildDiscovered();
        }
    }
}
