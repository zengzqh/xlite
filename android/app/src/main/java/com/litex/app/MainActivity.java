package com.litex.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

/** 主界面:一个精简的 X(Twitter)网页客户端 */
public class MainActivity extends Activity {
    private static final String HOME = "https://x.com/home";
    private static final int REQ_FILE = 1001;
    /** 缓存超过这个大小就在退到后台时清掉 */
    private static final long CACHE_LIMIT = 60L * 1024 * 1024;

    private static final int BAR_BG = 0xFF000000;
    private static final int LINE = 0xFF2F3336;
    private static final int BLUE = 0xFF1D9BF0;

    private SharedPreferences prefs;
    private FrameLayout root;
    private FrameLayout fullscreenHost;
    private WebView web;
    private ProgressBar progress;
    private TextView menuBtn;

    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private ValueCallback<Uri[]> filePathCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Security.needsLock()) {
            // 没解锁就到不了这里
            startActivity(new Intent(this, LockActivity.class));
            finish();
            return;
        }
        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        getWindow().setStatusBarColor(BAR_BG);
        getWindow().setNavigationBarColor(BAR_BG);

        buildUi();
        setupWebView();
        web.loadUrl(HOME);
    }

    // ------------------------------------------------------------------ UI

    private void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);

        // 顶栏
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(BAR_BG);
        bar.setPadding(dp(16), 0, dp(4), 0);

        TextView title = new TextView(this);
        title.setText("Lite ");
        title.setTextColor(Color.WHITE);
        title.setTextSize(18);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        TextView x = new TextView(this);
        x.setText("X");
        x.setTextColor(BLUE);
        x.setTextSize(18);
        x.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.HORIZONTAL);
        brand.addView(title);
        brand.addView(x);
        brand.setOnClickListener(v -> web.loadUrl(HOME));
        bar.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView refresh = barButton("↻");
        refresh.setOnClickListener(v -> web.reload());
        bar.addView(refresh, new LinearLayout.LayoutParams(dp(44), dp(44)));

        menuBtn = barButton("⋮");
        menuBtn.setOnClickListener(v -> showMenu());
        bar.addView(menuBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));

        page.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));

        // 进度条
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.getProgressDrawable().setColorFilter(BLUE, android.graphics.PorterDuff.Mode.SRC_IN);
        progress.setBackgroundColor(LINE);
        page.addView(progress, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));

        // WebView
        web = new WebView(this);
        web.setBackgroundColor(Color.BLACK);
        page.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        root.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        fullscreenHost = new FrameLayout(this);
        fullscreenHost.setBackgroundColor(Color.BLACK);
        fullscreenHost.setVisibility(View.GONE);
        root.addView(fullscreenHost, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
    }

    private TextView barButton(String glyph) {
        TextView t = new TextView(this);
        t.setText(glyph);
        t.setTextColor(0xFFE7E9EA);
        t.setTextSize(22);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private void showMenu() {
        PopupMenu pm = new PopupMenu(this, menuBtn);
        Menu m = pm.getMenu();
        m.add(0, 1, 0, "回到首页");
        m.add(0, 2, 1, "前进");
        MenuItem img = m.add(0, 3, 2, "无图模式(省流量)");
        img.setCheckable(true);
        img.setChecked(prefs.getBoolean("noImages", false));
        m.add(0, 4, 3, "清理缓存(" + CacheCleaner.format(CacheCleaner.size(this)) + ")");
        m.add(0, 5, 4, "锁定应用");
        pm.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    web.loadUrl(HOME);
                    return true;
                case 2:
                    if (web.canGoForward()) web.goForward();
                    return true;
                case 3: {
                    boolean on = !prefs.getBoolean("noImages", false);
                    prefs.edit().putBoolean("noImages", on).apply();
                    web.getSettings().setLoadsImagesAutomatically(!on);
                    web.reload();
                    return true;
                }
                case 4: {
                    long before = CacheCleaner.size(this);
                    web.clearCache(true);
                    Toast.makeText(this, "已清理 " + CacheCleaner.format(before), Toast.LENGTH_SHORT).show();
                    return true;
                }
                case 5:
                    lockNow();
                    return true;
                default:
                    return false;
            }
        });
        pm.show();
    }

    private void lockNow() {
        Security.unlocked = false;
        Intent i = new Intent(this, LockActivity.class);
        i.putExtra(LockActivity.EXTRA_RELOCK, true);
        startActivity(i);
    }

    // ------------------------------------------------------------------ WebView

    private void setupWebView() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMediaPlaybackRequiresUserGesture(true); // 视频不自动播放,省流量
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setAllowFileAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setLoadsImagesAutomatically(!prefs.getBoolean("noImages", false));

        // 去掉 WebView 标记,伪装成普通手机 Chrome,否则登录页可能被拒绝
        String ua = s.getUserAgentString()
                .replace("; wv", "")
                .replaceAll("Version/\\d+\\.\\d+\\s", "");
        s.setUserAgentString(ua);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        // 首次启动默认使用 X 的"熄灯"深色主题,和界面保持一致(之后可在 X 设置里自行更改)
        if (!prefs.getBoolean("themeInit", false)) {
            String c = "night_mode=2; Max-Age=31536000; Path=/; Secure";
            cm.setCookie("https://x.com", c + "; Domain=.x.com");
            cm.setCookie("https://twitter.com", c + "; Domain=.twitter.com");
            cm.flush();
            prefs.edit().putBoolean("themeInit", true).apply();
        }

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                String scheme = u.getScheme();
                if ("http".equals(scheme) || "https".equals(scheme)) return false;
                // tel: mailto: intent: 等交给系统处理
                try {
                    Intent i = "intent".equals(scheme)
                            ? Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME)
                            : new Intent(Intent.ACTION_VIEW, u);
                    i.addCategory(Intent.CATEGORY_BROWSABLE);
                    i.setComponent(null);
                    startActivity(i);
                } catch (Exception ignored) {
                }
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                progress.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progress.setVisibility(View.INVISIBLE);
                CookieManager.getInstance().flush(); // 登录状态落盘
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError err) {
                if (!req.isForMainFrame()) return;
                String url = req.getUrl().toString();
                String safe = TextUtils.htmlEncode(url);
                String html = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'/></head>"
                        + "<body style='background:#000;color:#e7e9ea;font-family:sans-serif;text-align:center;padding-top:30vh'>"
                        + "<h2>网络开小差了</h2><p style='color:#71767b'>请检查网络后重试</p>"
                        + "<a href='" + safe + "' style='display:inline-block;margin-top:20px;padding:12px 32px;"
                        + "background:#1d9bf0;color:#fff;border-radius:999px;text-decoration:none;font-weight:bold'>重试</a>"
                        + "</body></html>";
                view.loadDataWithBaseURL(url, html, "text/html", "utf-8", url);
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
            }

            // 发推时选择图片/视频
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> cb,
                                             FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = cb;
                try {
                    startActivityForResult(params.createIntent(), REQ_FILE);
                } catch (ActivityNotFoundException e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }

            // 视频全屏
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                customView = view;
                customCallback = callback;
                fullscreenHost.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                fullscreenHost.setVisibility(View.VISIBLE);
                getWindow().getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
            }

            @Override
            public void onHideCustomView() {
                hideCustomView();
            }
        });

        // 下载类链接交给系统浏览器,本应用不落地任何文件
        web.setDownloadListener((url, ua2, cd, mime, len) -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception ignored) {
            }
        });
    }

    private void hideCustomView() {
        if (customView == null) return;
        fullscreenHost.removeView(customView);
        fullscreenHost.setVisibility(View.GONE);
        customView = null;
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
        if (customCallback != null) customCallback.onCustomViewHidden();
        customCallback = null;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_FILE) {
            if (filePathCallback != null) {
                filePathCallback.onReceiveValue(
                        WebChromeClient.FileChooserParams.parseResult(resultCode, data));
                filePathCallback = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    // ------------------------------------------------------------------ 生命周期

    @Override
    protected void onStart() {
        super.onStart();
        if (web == null) return;
        if (Security.needsLock()) {
            Intent i = new Intent(this, LockActivity.class);
            i.putExtra(LockActivity.EXTRA_RELOCK, true);
            startActivity(i);
        } else {
            Security.leftAt = 0;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override
    protected void onPause() {
        if (web != null) {
            web.onPause();
            CookieManager.getInstance().flush();
        }
        super.onPause();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (web == null) return;
        if (Security.unlocked) Security.leftAt = SystemClock.elapsedRealtime();
        // 缓存超限就清掉,避免占用持续膨胀
        if (CacheCleaner.size(this) > CACHE_LIMIT) web.clearCache(true);
    }

    @Override
    public void onBackPressed() {
        if (customView != null) {
            hideCustomView();
        } else if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            CookieManager.getInstance().flush();
            if (isFinishing()) web.clearCache(true); // 退出应用时清缓存,登录状态保留
            root.removeAllViews();
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
