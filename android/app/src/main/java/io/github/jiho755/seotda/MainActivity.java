package io.github.jiho755.seotda;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import java.io.PrintWriter;
import java.io.StringWriter;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    private static final int BG = Color.parseColor("#F3F1EC");
    private static final String REMOTE_URL = "https://jiho755.github.io/nadossollae/";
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
    private FrameLayout root;
    private boolean fellBack = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeoutRunnable = new Runnable() {
        @Override
        public void run() {
            fallbackToLocal();
        }
    };

    private static boolean handlerInstalled = false;

    private String buildReport(String kind, Throwable t) {
        StringBuilder sb = new StringBuilder();
        try {
            sb.append("[").append(kind).append("] ")
                    .append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", java.util.Locale.US)
                            .format(new java.util.Date())).append("\n");
        } catch (Throwable ignored) {
        }
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            long code = Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
            sb.append("app: ").append(getPackageName()).append(" ").append(pi.versionName)
                    .append(" (").append(code).append(")\n");
        } catch (Throwable ignored) {
            sb.append("app: unknown\n");
        }
        try {
            sb.append("device: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append("\n");
            sb.append("android: ").append(Build.VERSION.RELEASE).append(" (SDK ")
                    .append(Build.VERSION.SDK_INT).append(")\n");
        } catch (Throwable ignored) {
        }
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                PackageInfo w = WebView.getCurrentWebViewPackage();
                sb.append("webview: ").append(w == null ? "none" : w.packageName + " " + w.versionName).append("\n");
            }
        } catch (Throwable ignored) {
            sb.append("webview: unknown\n");
        }
        try {
            StringWriter sw = new StringWriter();
            PrintWriter pw = new PrintWriter(sw);
            t.printStackTrace(pw);
            pw.flush();
            sb.append("\n").append(sw.toString());
        } catch (Throwable ignored) {
        }
        return sb.toString();
    }

    private void saveReport(String key, Throwable t) {
        try {
            getSharedPreferences("crash", MODE_PRIVATE).edit().putString(key, buildReport(key, t)).commit();
        } catch (Throwable ignored) {
        }
    }

    private void installCrashHandler() {
        if (handlerInstalled) return;
        handlerInstalled = true;
        try {
            final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
            final Context app = getApplicationContext();
            Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
                @Override
                public void uncaughtException(Thread thread, Throwable ex) {
                    try {
                        String r = buildReport("fatal", ex);
                        app.getSharedPreferences("crash", MODE_PRIVATE).edit().putString("last", r).commit();
                    } catch (Throwable ignored) {
                    }
                    if (prev != null) {
                        prev.uncaughtException(thread, ex);
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private void showCrashScreen(String header, String report) {
        final StringBuilder sb = new StringBuilder();
        if (header != null) sb.append(header).append("\n\n");
        sb.append(report);
        try {
            String nf = getSharedPreferences("crash", MODE_PRIVATE).getString("nonfatal", null);
            if (nf != null) sb.append("\n\n--- non-fatal ---\n").append(nf);
        } catch (Throwable ignored) {
        }
        final String text = sb.toString();
        float d = getResources().getDisplayMetrics().density;
        int p = (int) (16 * d);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(BG);
        col.setPadding(p, p, p, p);

        TextView title = new TextView(this);
        title.setText("앱이 예기치 않게 종료됐어요");
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.parseColor("#222222"));
        col.addView(title);

        TextView sub = new TextView(this);
        sub.setText("아래 내용을 캡처해서 보내 주세요.");
        sub.setTextSize(14);
        sub.setTextColor(Color.parseColor("#555555"));
        sub.setPadding(0, p / 2, 0, p / 2);
        col.addView(sub);

        ScrollView sv = new ScrollView(this);
        TextView body = new TextView(this);
        body.setText(text);
        body.setTypeface(Typeface.MONOSPACE);
        body.setTextSize(11);
        body.setTextColor(Color.parseColor("#222222"));
        body.setTextIsSelectable(true);
        sv.addView(body);
        col.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setPadding(0, p / 2, 0, 0);
        Button copy = new Button(this);
        copy.setText("복사");
        copy.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("crash", text));
                    Toast.makeText(MainActivity.this, "복사했어요", Toast.LENGTH_SHORT).show();
                } catch (Throwable ignored) {
                }
            }
        });
        Button restart = new Button(this);
        restart.setText("다시 시작");
        restart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    getSharedPreferences("crash", MODE_PRIVATE).edit().clear().commit();
                } catch (Throwable ignored) {
                }
                recreate();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(copy, lp);
        row.addView(restart, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(row);

        root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        root.addView(col, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        try {
            applyInsets();
        } catch (Throwable t) {
            saveReport("nonfatal", t);
        }
    }

    private void registerBackCallback() {
        if (Build.VERSION.SDK_INT < 33) return;
        try {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    OnBackInvokedDispatcher.PRIORITY_DEFAULT, new OnBackInvokedCallback() {
                        @Override
                        public void onBackInvoked() {
                            if (webView != null && webView.canGoBack()) {
                                webView.goBack();
                            } else {
                                finish();
                            }
                        }
                    });
        } catch (Throwable t) {
            saveReport("nonfatal", t);
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        installCrashHandler();
        super.onCreate(savedInstanceState);

        try {
            setupWindow();
        } catch (Throwable t) {
            saveReport("nonfatal", t);
        }

        String saved = null;
        try {
            saved = getSharedPreferences("crash", MODE_PRIVATE).getString("last", null);
        } catch (Throwable ignored) {
        }
        if (saved != null) {
            showCrashScreen(null, saved);
            return;
        }

        try {
            webView = new WebView(this);
            webView.setBackgroundColor(BG);
            WebSettings s = webView.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            s.setCacheMode(WebSettings.LOAD_DEFAULT);
            s.setMediaPlaybackRequiresUserGesture(false);
            webView.setWebViewClient(new AppClient());
        } catch (Throwable t) {
            webView = null;
            saveReport("last", t);
            showCrashScreen("WebView를 불러올 수 없어요. Play 스토어에서 'Android System WebView'를 업데이트해 주세요.",
                    buildReport("last", t));
            return;
        }
        root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        root.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        try {
            applyInsets();
        } catch (Throwable t) {
            saveReport("nonfatal", t);
        }
        registerBackCallback();

        if (isOnline()) {
            webView.loadUrl(REMOTE_URL);
            handler.postDelayed(timeoutRunnable, TIMEOUT_MS);
        } else {
            fellBack = true;
            webView.loadUrl(LOCAL_URL);
        }
    }

    // 에지투에지(안드로이드 15+ 강제)를 모든 버전에서 같은 방식으로 처리: 시스템 바 영역을 패딩으로 비워 둔다.
    @SuppressWarnings("deprecation")
    private void setupWindow() {
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(BG));
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController c = window.getInsetsController();
            if (c != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                c.setSystemBarsAppearance(mask, mask);
            }
        } else {
            int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
            if (Build.VERSION.SDK_INT >= 23) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            window.getDecorView().setSystemUiVisibility(flags);
        }
        if (Build.VERSION.SDK_INT < 35) {
            // 35 이상에서는 바 색이 무시되고 투명이라 뒤의 배경색(BG)이 그대로 보인다.
            window.setStatusBarColor(BG);
            window.setNavigationBarColor(BG);
        }
    }

    @SuppressWarnings("deprecation")
    private void applyInsets() {
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override
            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int l, t, r, b;
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets in = insets.getInsets(
                            WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                    l = in.left; t = in.top; r = in.right; b = in.bottom;
                } else {
                    l = insets.getSystemWindowInsetLeft();
                    t = insets.getSystemWindowInsetTop();
                    r = insets.getSystemWindowInsetRight();
                    b = insets.getSystemWindowInsetBottom();
                }
                v.setPadding(l, t, r, b);
                return Build.VERSION.SDK_INT >= 30 ? WindowInsets.CONSUMED : insets.consumeSystemWindowInsets();
            }
        });
        root.requestApplyInsets();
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

        // 웹 화면 엔진(렌더러)이 죽으면 기본 동작은 앱 종료: 기록을 남기고 오류 화면으로 다시 시작한다.
        @Override
        public boolean onRenderProcessGone(WebView view, android.webkit.RenderProcessGoneDetail detail) {
            boolean crashed = false;
            try { crashed = detail != null && detail.didCrash(); } catch (Throwable ignored) { }
            saveReport("last", new RuntimeException("WebView renderer gone (didCrash=" + crashed + ")"));
            try {
                if (root != null) root.removeView(view);
                view.destroy();
            } catch (Throwable ignored) { }
            webView = null;
            handler.removeCallbacks(timeoutRunnable);
            recreate();
            return true;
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
