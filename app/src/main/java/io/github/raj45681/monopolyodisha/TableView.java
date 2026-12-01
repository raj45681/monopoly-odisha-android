package io.github.raj45681.monopolyodisha;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Typeface;
import android.net.Uri;
import android.net.http.SslError;
import android.util.Base64;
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
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.webkit.WebMessageCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Set;

@SuppressLint("ViewConstructor") // The table receives a seat and callbacks when it is created.
final class TableView extends FrameLayout {
    interface Listener {
        void showOptions();
        void copyInvite();
        void backToTitle();
        void seatClosed();
    }

    private static final String THEME_KEY = "borough-club.theme";
    private static final String APP_MESSAGE = "MonopolyOdishaApp";
    private static final String APP_PATH = "/__android/";
    private static final Set<String> GAME_ORIGIN = Collections.singleton(RoomClient.ORIGIN);
    private final RoomClient.Seat seat;
    private final RoomClient.Profile profile;
    private final Listener listener;
    private final String adaptation;
    private final FrameLayout overlay;
    private final ProgressBar spinner;
    private final TextView status;
    private final Button retry;
    private final Button home;
    private WebView browser;
    private boolean injectAtDocumentStart;
    private boolean needsBootstrap;
    private boolean loaded;
    private boolean failed;
    private boolean closed;
    private boolean dark;

    TableView(Context context, RoomClient.Seat seat, RoomClient.Profile profile, boolean dark, Listener listener) {
        super(context);
        this.seat = seat;
        this.profile = profile;
        this.listener = listener;
        this.dark = dark;
        adaptation = readAdaptation();

        overlay = new FrameLayout(context);
        overlay.setClickable(true);
        LinearLayout panel = new LinearLayout(context);
        panel.setPadding(dp(28), dp(18), dp(28), dp(18));
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        overlay.addView(panel, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        spinner = new ProgressBar(context);
        panel.addView(spinner, new LinearLayout.LayoutParams(dp(30), dp(30)));
        status = new TextView(context);
        status.setTypeface(Typeface.SERIF);
        status.setTextSize(23);
        status.setGravity(Gravity.CENTER);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout.LayoutParams statusLayout = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        statusLayout.topMargin = dp(15);
        statusLayout.bottomMargin = dp(12);
        panel.addView(status, statusLayout);
        retry = new Button(context);
        retry.setAllCaps(false);
        retry.setText(R.string.try_again);
        retry.setOnClickListener(view -> load());
        panel.addView(retry);
        home = new Button(context, null, android.R.attr.borderlessButtonStyle);
        home.setAllCaps(false);
        home.setText(R.string.return_to_title);
        home.setOnClickListener(view -> this.listener.backToTitle());
        panel.addView(home);
        addView(overlay, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        updateColors();
        load();
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void createBrowser() {
        browser = new WebView(getContext());
        browser.setVisibility(View.INVISIBLE);
        browser.setBackgroundColor(new Palette(dark).background);
        WebSettings settings = browser.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setMediaPlaybackRequiresUserGesture(true);

        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            WebViewCompat.addWebMessageListener(browser, APP_MESSAGE, GAME_ORIGIN,
                    (view, message, origin, mainFrame, reply) -> {
                        if (!closed && mainFrame && RoomClient.isTrusted(origin)
                                && message.getType() == WebMessageCompat.TYPE_STRING) {
                            handleAppAction(message.getData());
                        }
                    });
        }

        browser.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (!RoomClient.isTrusted(uri)) {
                    return true;
                }
                String path = uri.getPath();
                if (request.isForMainFrame() && request.hasGesture() && path != null && path.startsWith(APP_PATH)) {
                    handleAppAction(path.substring(APP_PATH.length()));
                }
                return !"/".equals(uri.getPath());
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (closed || failed || !RoomClient.isTrusted(Uri.parse(url))) {
                    return;
                }
                if (needsBootstrap) {
                    needsBootstrap = false;
                    // Older WebViews can seed storage on the origin and then start a fresh document.
                    view.evaluateJavascript(initialScript() + ";location.replace(" + JSONObject.quote(RoomClient.invite(seat.code)) + ");", null);
                    return;
                }
                if (!loaded) {
                    loaded = true;
                    if (!injectAtDocumentStart) {
                        view.evaluateJavascript(adaptation, null);
                    }
                    view.setVisibility(View.VISIBLE);
                    overlay.setVisibility(View.GONE);
                    applyWebTheme();
                }
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean reload) {
                if (!loaded || closed || failed) {
                    return;
                }
                Uri uri = Uri.parse(url);
                if (RoomClient.isTrusted(uri) && "/".equals(uri.getPath()) && uri.getQueryParameter("room") == null) {
                    post(() -> {
                        if (!closed) {
                            listener.seatClosed();
                        }
                    });
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    showFailure();
                }
            }

            @Override
            public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
                if (request.isForMainFrame()) {
                    showFailure();
                }
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.cancel();
            }

            @Override
            public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                disposeBrowser();
                showFailure();
                return true;
            }
        });
        addView(browser, 0, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private void load() {
        disposeBrowser();
        loaded = false;
        failed = false;
        overlay.setVisibility(View.VISIBLE);
        spinner.setVisibility(View.VISIBLE);
        status.setText(R.string.connecting);
        retry.setVisibility(View.GONE);
        createBrowser();
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            injectAtDocumentStart = true;
            needsBootstrap = false;
            WebViewCompat.addDocumentStartJavaScript(browser, initialScript() + adaptation, GAME_ORIGIN);
            browser.loadUrl(RoomClient.invite(seat.code));
        } else {
            injectAtDocumentStart = false;
            needsBootstrap = true;
            // Load a same-origin document with no invite to seed first-party storage safely.
            browser.loadUrl(RoomClient.ORIGIN + "/");
        }
    }

    private String initialScript() {
        JSONObject localProfile = new JSONObject();
        try {
            localProfile.put("name", profile.name).put("avatar", profile.avatar);
        } catch (JSONException exception) {
            throw new IllegalStateException(exception);
        }
        return "if (window === window.top) {"
                + "localStorage.setItem(" + JSONObject.quote("borough-club.seat." + seat.code) + ","
                + jsonString(seat.token) + ");"
                + "localStorage.setItem('borough-club.lastRoom'," + jsonString(seat.code) + ");"
                + "localStorage.setItem('borough-club.profile'," + JSONObject.quote(localProfile.toString()) + ");"
                + "localStorage.setItem(" + JSONObject.quote(THEME_KEY) + "," + JSONObject.quote(theme()) + ");"
                + "}\n";
    }

    private static String jsonString(String value) {
        return JSONObject.quote(JSONObject.quote(value));
    }

    private void handleAppAction(String action) {
        if ("menu".equals(action)) {
            listener.showOptions();
        } else if ("copy".equals(action)) {
            listener.copyInvite();
        }
    }

    @SuppressLint("ResourceType") // openRawResource also accepts file-backed drawables.
    private String readAdaptation() {
        try (BufferedReader file = new BufferedReader(new InputStreamReader(
                getContext().getAssets().open("table.js"), StandardCharsets.UTF_8));
             InputStream drawing = getResources().openRawResource(R.drawable.landmark_doodles);
             ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            StringBuilder script = new StringBuilder();
            String line;
            while ((line = file.readLine()) != null) {
                script.append(line).append('\n');
            }
            byte[] buffer = new byte[8192];
            int count;
            while ((count = drawing.read(buffer)) != -1) {
                bytes.write(buffer, 0, count);
            }
            String doodles = "data:image/webp;base64," + Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP);
            return script.toString().replace("LANDMARK_DOODLES_URL", doodles);
        } catch (IOException exception) {
            throw new IllegalStateException("Missing table adaptation", exception);
        }
    }

    void setDark(boolean dark) {
        this.dark = dark;
        updateColors();
        applyWebTheme();
    }

    private void updateColors() {
        Palette palette = new Palette(dark);
        setBackgroundColor(palette.background);
        overlay.setBackgroundColor(palette.background);
        status.setTextColor(palette.text);
        home.setTextColor(palette.accent);
        if (browser != null) {
            browser.setBackgroundColor(palette.background);
        }
    }

    private String theme() {
        return dark ? "dark" : "light";
    }

    private void applyWebTheme() {
        if (!hasTrustedPage()) {
            return;
        }
        browser.evaluateJavascript("(() => {const key=" + JSONObject.quote(THEME_KEY)
                + ", value=" + JSONObject.quote(theme()) + ";localStorage.setItem(key,value);"
                + "window.dispatchEvent(new StorageEvent('storage',{key,newValue:value,storageArea:localStorage}));})();", null);
    }

    private boolean hasTrustedPage() {
        return loaded && !failed && browser != null && browser.getUrl() != null
                && RoomClient.isTrusted(Uri.parse(browser.getUrl()));
    }

    void handleBack() {
        if (!hasTrustedPage()) {
            listener.showOptions();
            return;
        }
        browser.evaluateJavascript("(() => {const dialog=document.querySelector('dialog[open]');"
                + "if(!dialog)return false;if(typeof dialog.requestClose==='function')dialog.requestClose();"
                + "else dialog.close();return true;})();", result -> {
            if (!closed && !"true".equals(result)) {
                listener.showOptions();
            }
        });
    }

    void onForeground(boolean active) {
        if (browser != null) {
            if (active) {
                browser.onResume();
            } else {
                browser.onPause();
            }
        }
    }

    void release() {
        closed = true;
        disposeBrowser();
    }

    private void disposeBrowser() {
        if (browser == null) {
            return;
        }
        removeView(browser);
        browser.destroy();
        browser = null;
    }

    private void showFailure() {
        if (closed) {
            return;
        }
        failed = true;
        if (browser != null) {
            browser.setVisibility(View.INVISIBLE);
        }
        overlay.setVisibility(View.VISIBLE);
        spinner.setVisibility(View.GONE);
        status.setText(R.string.table_failed);
        retry.setVisibility(View.VISIBLE);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
