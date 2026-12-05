package com.litex.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.MutableContextWrapper;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/**
 * 锁屏后台预渲染引擎(MutableContextWrapper 热复用架构):
 *  - 在用户停留在密码界面输入口令的 1~3 秒内,后台已提前初始化 Chromium 内核并预加载 x.com/home
 *  - 解锁进入主界面时 0ms 直接挂载已加载好的 WebView,彻底消除白屏等待
 *  - 退出主界面时解绑 Activity 上下文而不销毁内核,二次打开瞬间直达
 */
final class PreloadEngine {
    static final String HOME = "https://x.com/home";

    interface HostCallbacks {
        void onProgress(int progress, boolean loading);
        boolean onChooseFile(WebChromeClient.FileChooserParams params, ValueCallback<Uri[]> cb);
        void onEnterFullscreen(View view, WebChromeClient.CustomViewCallback cb);
        void onExitFullscreen();
    }

    private static MutableContextWrapper contextWrapper;
    private static WebView sharedWeb;
    private static HostCallbacks activeHost;
    private static boolean loadingState = false;

    private PreloadEngine() {}

    /** 在锁屏首帧绘制完成后调用:后台静默预启动 WebView 并预加载首页 */
    static void warmup(Context context) {
        FastNetwork.prewarm();
        Context app = context.getApplicationContext();
        try {
            ensureCreated(app);
            if (sharedWeb != null && sharedWeb.getUrl() == null) {
                sharedWeb.loadUrl(HOME);
            }
        } catch (Throwable ignored) {
        }
    }

    /** 主界面挂载:切换为 Activity 上下文并返回已预热的 WebView */
    static WebView attach(Activity activity, HostCallbacks callbacks) {
        Context app = activity.getApplicationContext();
        ensureCreated(app);
        activeHost = callbacks;
        contextWrapper.setBaseContext(activity);

        if (sharedWeb.getParent() instanceof ViewGroup) {
            ((ViewGroup) sharedWeb.getParent()).removeView(sharedWeb);
        }
        sharedWeb.onResume();
        sharedWeb.resumeTimers();

        String cur = sharedWeb.getUrl();
        if (cur == null || cur.isEmpty()) {
            sharedWeb.loadUrl(HOME);
        } else if (callbacks != null) {
            int p = sharedWeb.getProgress();
            callbacks.onProgress(p, loadingState && p < 100);
        }
        return sharedWeb;
    }

    /** 主界面退出解绑:切回 ApplicationContext 防止内存泄漏,保留热实例以便下次秒开 */
    static void detach(Activity activity) {
        if (activeHost != null) {
            activeHost = null;
        }
        if (sharedWeb != null) {
            CookieManager.getInstance().flush();
            if (sharedWeb.getParent() instanceof ViewGroup) {
                ((ViewGroup) sharedWeb.getParent()).removeView(sharedWeb);
            }
            sharedWeb.onPause();
        }
        if (contextWrapper != null && contextWrapper.getBaseContext() == activity) {
            contextWrapper.setBaseContext(activity.getApplicationContext());
        }
    }

    static boolean isLoading() {
        return loadingState;
    }

    private static void ensureCreated(final Context app) {
        if (sharedWeb != null) return;

        contextWrapper = new MutableContextWrapper(app);
        sharedWeb = new WebView(contextWrapper);
        sharedWeb.setBackgroundColor(Color.BLACK);
        sharedWeb.setLayerType(View.LAYER_TYPE_HARDWARE, null);

        SharedPreferences prefs = app.getSharedPreferences("settings", Context.MODE_PRIVATE);

        WebSettings s = sharedWeb.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setAllowFileAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setOffscreenPreRaster(true); // 离屏预光栅化:锁屏预渲染与快速滑动零白块
        s.setLoadsImagesAutomatically(!prefs.getBoolean("noImages", false));

        // 去掉 WebView 标记,伪装为原生手机 Chrome 以保证账号正常登录
        String ua = s.getUserAgentString()
                .replace("; wv", "")
                .replaceAll("Version/\\d+\\.\\d+\\s", "");
        s.setUserAgentString(ua);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(sharedWeb, true);

        if (!prefs.getBoolean("themeInit", false)) {
            String c = "night_mode=2; Max-Age=31536000; Path=/; Secure";
            cm.setCookie("https://x.com", c + "; Domain=.x.com");
            cm.setCookie("https://twitter.com", c + "; Domain=.twitter.com");
            cm.flush();
            prefs.edit().putBoolean("themeInit", true).apply();
        }

        sharedWeb.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return TurboAccelerator.intercept(app, request);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                String scheme = u.getScheme();
                if ("http".equals(scheme) || "https".equals(scheme)) return false;
                try {
                    Intent i = "intent".equals(scheme)
                            ? Intent.parseUri(u.toString(), Intent.URI_INTENT_SCHEME)
                            : new Intent(Intent.ACTION_VIEW, u);
                    i.addCategory(Intent.CATEGORY_BROWSABLE);
                    i.setComponent(null);
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    contextWrapper.startActivity(i);
                } catch (Exception ignored) {
                }
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                loadingState = true;
                if (activeHost != null) activeHost.onProgress(15, true);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                loadingState = false;
                TurboAccelerator.injectPreconnect(view);
                CookieManager.getInstance().flush();
                if (activeHost != null) activeHost.onProgress(100, false);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError err) {
                if (!req.isForMainFrame()) return;
                loadingState = false;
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

        sharedWeb.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress >= 100) loadingState = false;
                if (activeHost != null) activeHost.onProgress(newProgress, newProgress < 100);
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (activeHost != null) {
                    return activeHost.onChooseFile(params, cb);
                }
                cb.onReceiveValue(null);
                return false;
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (activeHost != null) {
                    activeHost.onEnterFullscreen(view, callback);
                } else {
                    callback.onCustomViewHidden();
                }
            }

            @Override
            public void onHideCustomView() {
                if (activeHost != null) activeHost.onExitFullscreen();
            }
        });

        sharedWeb.setDownloadListener((url, ua2, cd, mime, len) -> {
            try {
                Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                contextWrapper.startActivity(i);
            } catch (Exception ignored) {
            }
        });
    }
}
