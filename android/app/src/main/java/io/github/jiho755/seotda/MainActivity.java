package io.github.jiho755.seotda;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.Window;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    private static final int BG = Color.parseColor("#F3F1EC");
    private static final String REMOTE_URL = "https://jiho755.github.io/Seotda/";
    private static final String LOCAL_URL = "file:///android_asset/index.html";
    private static final String LOCAL_PREFIX = "file:///android_asset/";
    private static final String REMOTE_HOST = "jiho755.github.io";
    private static final long TIMEOUT_MS = 6000;

    private static boolean isRemote(String url) {
        if (url == null) return false;
        try {
            Uri u = Uri.parse(url);
            return "https".equalsIgnoreCase(u.getScheme()) && REMOTE_HOST.equalsIgnoreCase(u.getHost());
        } catch (Exception e) {
            return false;
        }
    }

    private WebView webView;
    private boolean fellBack = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeoutRunnable = new Runnable() {
        @Override
        public void run() {
            fallbackToLocal();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window window = getWindow();
        window.setStatusBarColor(BG);
        if (Build.VERSION.SDK_INT >= 23) {
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }

        webView = new WebView(this);
        webView.setBackgroundColor(BG);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMediaPlaybackRequiresUserGesture(false);
        webView.setWebViewClient(new AppClient());
        setContentView(webView);

        if (isOnline()) {
            webView.loadUrl(REMOTE_URL);
            handler.postDelayed(timeoutRunnable, TIMEOUT_MS);
        } else {
            fellBack = true;
            webView.loadUrl(LOCAL_URL);
        }
    }

    private boolean isOnline() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Exception e) {
            return false;
        }
    }

    private void fallbackToLocal() {
        if (fellBack || webView == null) return;
        fellBack = true;
        handler.removeCallbacks(timeoutRunnable);
        webView.stopLoading();
        webView.loadUrl(LOCAL_URL);
    }

    private class AppClient extends WebViewClient {
        @Override
        public void onPageCommitVisible(WebView view, String url) {
            if (isRemote(url)) {
                handler.removeCallbacks(timeoutRunnable);
            }
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            if (isRemote(url)) {
                handler.removeCallbacks(timeoutRunnable);
            }
        }

        @Override
        public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (request != null && request.isForMainFrame()) {
                fallbackToLocal();
            }
        }

        @SuppressWarnings("deprecation")
        @Override
        public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
            if (Build.VERSION.SDK_INT < 23 && isRemote(failingUrl)) {
                fallbackToLocal();
            }
        }

        @Override
        public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse errorResponse) {
            if (request != null && request.isForMainFrame()
                    && errorResponse != null && errorResponse.getStatusCode() >= 400) {
                fallbackToLocal();
            }
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            return !allowInApp(request.getUrl().toString(), view.getContext());
        }

        @SuppressWarnings("deprecation")
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return !allowInApp(url, view.getContext());
        }

        private boolean allowInApp(String url, Context ctx) {
            if (isRemote(url) || url.startsWith(LOCAL_PREFIX)) {
                return true;
            }
            try {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                ctx.startActivity(i);
            } catch (Exception ignored) {
            }
            return false;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onPause() {
        if (webView != null) {
            webView.onPause();
            webView.pauseTimers();
        }
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.resumeTimers();
            webView.onResume();
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(timeoutRunnable);
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }
}
