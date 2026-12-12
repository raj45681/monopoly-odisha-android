package io.github.raj45681.monopolyodisha;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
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
    private LaunchScreen splash;
    private SharedPreferences appearance;
    private WebView browser;
    private String location = HOME_PAGE;
    private String migration;
    private boolean loaded;
    private boolean failed;
    private boolean fallbackMigration;
    private boolean foreground;
    private PermissionRequest pendingMic;
    private ActivityResultLauncher<String> requestMic;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        requestMic = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            PermissionRequest request = pendingMic;
            pendingMic = null;
            if (request == null) return;
            if (granted && hasGamePage() && isGameOrigin(request.getOrigin())) {
                request.grant(new String[] {PermissionRequest.RESOURCE_AUDIO_CAPTURE});
            } else {
                request.deny();
            }
        });
        appearance = getPreferences(Context.MODE_PRIVATE);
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
        splash = new LaunchScreen(this, this::load);
        root.addView(splash, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
        applyTheme(appearance.getString("theme", "light"));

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

    @SuppressLint("SetJavaScriptEnabled")
    private void load() {
        disposeBrowser();
        failed = false;
        loaded = false;
        splash.showLoading();

        browser = new WebView(this);
        browser.setVisibility(View.INVISIBLE);
        WebSettings settings = browser.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setMediaPlaybackRequiresUserGesture(true);
        WebView gameView = browser;
        browser.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest request) {
                String[] resources = request.getResources();
                if (gameView != browser || !foreground || !hasGamePage() || !isGameOrigin(request.getOrigin())
                        || resources.length != 1 || !PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resources[0])
                        || pendingMic != null) {
                    request.deny();
                    return;
                }
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    request.grant(new String[] {PermissionRequest.RESOURCE_AUDIO_CAPTURE});
                } else {
                    pendingMic = request;
                    requestMic.launch(Manifest.permission.RECORD_AUDIO);
                }
            }

            @Override
            public void onPermissionRequestCanceled(PermissionRequest request) {
                if (pendingMic == request) pendingMic = null;
            }
        });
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
        view.evaluateJavascript("window.monopolyOdishaSixDigitInvites = true; window.monopolyOdishaVoiceCapture = true; document.documentElement.dataset.theme", result -> {
            if (view != browser || failed) return;
            if ("\"amoled\"".equals(result)) applyTheme("amoled");
            else if ("\"dark\"".equals(result)) applyTheme("dark");
            else applyTheme("light");
            view.postVisualStateCallback(0, new WebView.VisualStateCallback() {
                @Override
                public void onComplete(long requestId) {
                    if (view != browser || failed) return;
                    loaded = true;
                    view.setVisibility(View.VISIBLE);
                    splash.dismiss();
                    syncVisibility();
                }
            });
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
        splash.setPalette(background, background == LIGHT ? LIGHT_INK : DARK_INK, background == LIGHT);
        if (!theme.equals(appearance.getString("theme", "light"))) {
            appearance.edit().putString("theme", theme).apply();
        }
        if (browser != null) browser.setBackgroundColor(background);
        var controller = WindowCompat.getInsetsController(getWindow(), root);
        controller.setAppearanceLightStatusBars(background == LIGHT);
        controller.setAppearanceLightNavigationBars(background == LIGHT);
    }

    private void showFailure() {
        failed = true;
        loaded = false;
        if (browser != null) browser.setVisibility(View.INVISIBLE);
        splash.showFailure();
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
    protected void onStop() {
        if (hasGamePage()) browser.evaluateJavascript("window.monopolyOdishaStopVoice?.()", null);
        super.onStop();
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
        if (pendingMic != null) {
            pendingMic.deny();
            pendingMic = null;
        }
        root.removeView(browser);
        browser.destroy();
        browser = null;
    }

}
