package com.litex.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 主界面:100% 保留原生简洁界面,底层由预渲染热实例 + 静态包闪存直出 + 遥测阻断全速驱动
 */
public class MainActivity extends Activity implements PreloadEngine.HostCallbacks {
    private static final int REQ_FILE = 1001;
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
            startActivity(new Intent(this, LockActivity.class));
            finish();
            return;
        }
        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        getWindow().setStatusBarColor(BAR_BG);
        getWindow().setNavigationBarColor(BAR_BG);

        buildUi();
    }

    private void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);

        // 原生极简顶栏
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
        brand.setOnClickListener(v -> {
            if (web != null) web.loadUrl(PreloadEngine.HOME);
        });
        bar.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView refresh = barButton("↻");
        refresh.setOnClickListener(v -> {
            if (web != null) web.reload();
        });
        bar.addView(refresh, new LinearLayout.LayoutParams(dp(44), dp(44)));

        menuBtn = barButton("⋮");
        menuBtn.setOnClickListener(v -> showMenu());
        bar.addView(menuBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));

        page.addView(bar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));

        // 进度条
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.getProgressDrawable().setColorFilter(BLUE, PorterDuff.Mode.SRC_IN);
        progress.setBackgroundColor(LINE);
        progress.setVisibility(PreloadEngine.isLoading() ? View.VISIBLE : View.INVISIBLE);
        page.addView(progress, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));

        // 0ms 直接挂载锁屏期间已预热好的 WebView
        web = PreloadEngine.attach(this, this);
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
                    if (web != null) web.loadUrl(PreloadEngine.HOME);
                    return true;
                case 2:
                    if (web != null && web.canGoForward()) web.goForward();
                    return true;
                case 3: {
                    boolean on = !prefs.getBoolean("noImages", false);
                    prefs.edit().putBoolean("noImages", on).apply();
                    if (web != null) {
                        web.getSettings().setLoadsImagesAutomatically(!on);
                        web.reload();
                    }
                    return true;
                }
                case 4: {
                    long before = CacheCleaner.size(this);
                    CacheCleaner.cleanMediaCache(this);
                    Toast.makeText(this, "已清理媒体缓存 " + CacheCleaner.format(before), Toast.LENGTH_SHORT).show();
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

    // ------------------------------------------------------------------ HostCallbacks

    @Override
    public void onProgress(int newProgress, boolean loading) {
        if (progress == null) return;
        progress.setProgress(newProgress);
        progress.setVisibility(loading ? View.VISIBLE : View.INVISIBLE);
    }

    @Override
    public boolean onChooseFile(WebChromeClient.FileChooserParams params, ValueCallback<Uri[]> cb) {
        if (filePathCallback != null) filePathCallback.onReceiveValue(null);
        filePathCallback = cb;
        try {
            startActivityForResult(params.createIntent(), REQ_FILE);
            return true;
        } catch (ActivityNotFoundException e) {
            filePathCallback = null;
            return false;
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onEnterFullscreen(View view, WebChromeClient.CustomViewCallback callback) {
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
    public void onExitFullscreen() {
        hideCustomView();
    }

    @SuppressWarnings("deprecation")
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
            FastNetwork.prewarm();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) {
            web.onResume();
            web.resumeTimers();
        }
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
        // 后台异步裁剪超限流媒体垃圾,不阻塞主线程,也不删静态 JS 秒开包与 V8 编译缓存
        FastNetwork.POOL.execute(() -> CacheCleaner.smartTrim(getApplicationContext()));
    }

    @Override
    @SuppressWarnings("deprecation")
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
        PreloadEngine.detach(this);
        web = null;
        super.onDestroy();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
