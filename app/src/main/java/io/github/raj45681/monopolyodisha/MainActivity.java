package io.github.raj45681.monopolyodisha;

import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SslErrorHandler;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.webkit.WebMessageCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import java.util.Collections;
import java.util.Set;

public final class MainActivity extends ComponentActivity {
    static final String ORIGIN = "https://borough-club.jenaconstruction.workers.dev";
    private static final String HOME_PAGE = ORIGIN + "/";
    private static final String HOST = Uri.parse(ORIGIN).getHost();
    private static final Set<String> GAME_ORIGINS = Collections.singleton(ORIGIN);
    private static final String PLATFORM = "MonopolyOdishaPlatform";
    private static final int LIGHT = 0xffffffff;
    private static final int DARK = 0xff1c1c1c;
    private static final int AMOLED = 0xff000000;
    private static final int LIGHT_INK = 0xff202020;
    private static final int DARK_INK = 0xfff5f5f5;

    private FrameLayout root;
    private LinearLayout splash;
    private ProgressBar spinner;
    private TextView status;
    private Button retry;
    private WebView browser;
    private String location = HOME_PAGE;
    private String migration;
    private boolean loaded;
    private boolean failed;
    private boolean fallbackMigration;
    private boolean foreground;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        migration = LegacySettings.script(getSharedPreferences("game", Context.MODE_PRIVATE).getAll());
        if (state != null) {
            String restored = state.getString("location", HOME_PAGE);
            if (allowsGamePage(Uri.parse(restored))) {
                location = restored;
            }
        }
        if ((getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            WebView.setWebContentsDebuggingEnabled(true);
        }

        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        if (Build.VERSION.SDK_INT >= 29) {
            getWindow().setNavigationBarContrastEnforced(false);
            getWindow().setStatusBarContrastEnforced(false);
        }
        root = new FrameLayout(this);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets chrome = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            int keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            view.setPadding(chrome.left, chrome.top, chrome.right, Math.max(chrome.bottom, keyboard));
            return insets;
        });
        addSplash();
        setContentView(root);
        applyTheme("light");

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (!hasGamePage()) {
                    finish();
                    return;
                }
                browser.evaluateJavascript("window.monopolyOdishaBack?.() ?? false", handled -> {
                    if (!"true".equals(handled) && !isFinishing()) finish();
                });
            }
        });
        load();
    }

    private void addSplash() {
        splash = new LinearLayout(this);
        splash.setGravity(Gravity.CENTER);
        splash.setOrientation(LinearLayout.VERTICAL);
        splash.setPadding(dp(24), dp(24), dp(24), dp(24));

        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.game_icon);
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        splash.addView(mark, new LinearLayout.LayoutParams(dp(91), dp(91)));

        status = new TextView(this);
        status.setTextSize(19);
        status.setGravity(Gravity.CENTER);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout.LayoutParams textSize = new LinearLayout.LayoutParams(-1, -2);
        textSize.topMargin = dp(15);
        textSize.bottomMargin = dp(16);
        splash.addView(status, textSize);

        spinner = new ProgressBar(this);
        splash.addView(spinner, new LinearLayout.LayoutParams(dp(28), dp(28)));
        retry = new Button(this);
        retry.setAllCaps(false);
        retry.setText(R.string.try_again);
        retry.setOnClickListener(view -> load());
        splash.addView(retry);
        root.addView(splash, new FrameLayout.LayoutParams(-1, -1));
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void load() {
        disposeBrowser();
        failed = false;
        loaded = false;
        splash.setVisibility(View.VISIBLE);
        status.setText(R.string.loading_game);
        spinner.setVisibility(View.VISIBLE);
        retry.setVisibility(View.GONE);

        browser = new WebView(this);
        browser.setVisibility(View.INVISIBLE);
        WebSettings settings = browser.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setMediaPlaybackRequiresUserGesture(true);
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            WebViewCompat.addWebMessageListener(browser, PLATFORM, GAME_ORIGINS,
                    (view, message, origin, mainFrame, reply) -> {
                        if (view == browser && mainFrame && isGameOrigin(origin)
                                && message.getType() == WebMessageCompat.TYPE_STRING) {
                            platformAction(message.getData());
                        }
                    });
        }

        fallbackMigration = false;
        if (!migration.isEmpty()) {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                WebViewCompat.addDocumentStartJavaScript(browser, migration, GAME_ORIGINS);
            } else {
                fallbackMigration = true;
            }
        }

        browser.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !allowsGamePage(request.getUrl());
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean reload) {
                if (view == browser && allowsGamePage(Uri.parse(url))) location = url;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (view != browser || failed || !allowsGamePage(Uri.parse(url))) return;
                if (fallbackMigration) {
                    fallbackMigration = false;
                    // Seed the same site's storage before reloading on older Android WebViews.
                    view.evaluateJavascript(migration, migrated -> {
                        if (view != browser || failed) return;
                        if ("true".equals(migrated)) view.reload();
                        else revealPage(view);
                    });
                } else revealPage(view);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (view == browser && request.isForMainFrame()) showFailure();
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                if (view == browser && request.isForMainFrame()) showFailure();
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
                if (view == browser) showFailure();
            }

            @Override
            public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                if (view == browser) {
                    disposeBrowser();
                    showFailure();
                }
                return true;
            }
        });
        root.addView(browser, 0, new FrameLayout.LayoutParams(-1, -1));
        browser.loadUrl(location);
    }

    private void revealPage(WebView view) {
        view.evaluateJavascript("window.monopolyOdishaSixDigitInvites = true; document.documentElement.dataset.theme", result -> {
            if (view != browser || failed) return;
            if ("\"amoled\"".equals(result)) applyTheme("amoled");
            else if ("\"dark\"".equals(result)) applyTheme("dark");
            else applyTheme("light");
            loaded = true;
            view.setVisibility(View.VISIBLE);
            splash.setVisibility(View.GONE);
            syncVisibility();
        });
    }

    static boolean isGameOrigin(Uri uri) {
        return "https".equals(uri.getScheme()) && HOST.equalsIgnoreCase(uri.getHost())
                && uri.getUserInfo() == null && (uri.getPort() == -1 || uri.getPort() == 443);
    }

    static boolean allowsGamePage(Uri uri) {
        return isGameOrigin(uri) && "/".equals(uri.getPath());
    }

    static String inviteUrl(String code) {
        if (!LegacySettings.isRoomCode(code)) return null;
        String formatted = code.length() == 10 ? code.substring(0, 5) + "-" + code.substring(5) : code;
        return HOME_PAGE + "?room=" + formatted;
    }

    private boolean hasGamePage() {
        return loaded && !failed && browser != null && browser.getUrl() != null
                && allowsGamePage(Uri.parse(browser.getUrl()));
    }

    private void platformAction(String message) {
        if (message == null) return;
        int separator = message.indexOf(':');
        if (separator < 0) return;
        String action = message.substring(0, separator);
        String value = message.substring(separator + 1);
        if ("theme".equals(action)) {
            if ("light".equals(value) || "dark".equals(value) || "amoled".equals(value)) applyTheme(value);
            return;
        }
        if (!hasGamePage()) return;
        String invite = inviteUrl(value);
        if (invite == null) return;
        if ("copy".equals(action)) {
            getSystemService(ClipboardManager.class).setPrimaryClip(
                    ClipData.newPlainText(getString(R.string.app_name), invite));
        } else if ("share".equals(action)) {
            Intent intent = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, invite);
            startActivity(Intent.createChooser(intent, getString(R.string.share_invite)));
        }
    }

    private void applyTheme(String theme) {
        int background = switch (theme) {
            case "dark" -> DARK;
            case "amoled" -> AMOLED;
            default -> LIGHT;
        };
        root.setBackgroundColor(background);
        splash.setBackgroundColor(background);
        status.setTextColor(background == LIGHT ? LIGHT_INK : DARK_INK);
        if (browser != null) browser.setBackgroundColor(background);
        var controller = WindowCompat.getInsetsController(getWindow(), root);
        controller.setAppearanceLightStatusBars(background == LIGHT);
        controller.setAppearanceLightNavigationBars(background == LIGHT);
    }

    private void showFailure() {
        failed = true;
        loaded = false;
        if (browser != null) browser.setVisibility(View.INVISIBLE);
        status.setText(R.string.load_failed);
        retry.setVisibility(View.VISIBLE);
        spinner.setVisibility(View.GONE);
        splash.setVisibility(View.VISIBLE);
    }

    private void syncVisibility() {
        if (hasGamePage()) {
            browser.evaluateJavascript("window.monopolyOdishaVisibility?.(" + foreground + ")", null);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        foreground = true;
        if (browser != null) browser.onResume();
        syncVisibility();
    }

    @Override
    protected void onPause() {
        foreground = false;
        syncVisibility();
        if (browser != null) browser.onPause();
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putString("location", location);
        super.onSaveInstanceState(state);
    }

    @Override
    protected void onDestroy() {
        disposeBrowser();
        super.onDestroy();
    }

    private void disposeBrowser() {
        if (browser == null) return;
        root.removeView(browser);
        browser.destroy();
        browser = null;
    }

    private int dp(int number) {
        return Math.round(number * getResources().getDisplayMetrics().density);
    }
}
