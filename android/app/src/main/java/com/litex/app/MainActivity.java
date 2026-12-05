package com.litex.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lite X 2.0 主工作台:
 *  - 双擎极速架构: [零 WebView 原生并发订阅流] + [预热拦截静态包加速 Web 内核]
 *  - 五大模块化界面: 极速流 / 互动核 / 直达探索 / 消息通知 / 极速中枢
 */
public class MainActivity extends Activity {
    private static final String X_HOME = "https://x.com/home";
    private static final String X_NOTIFICATIONS = "https://x.com/notifications";
    private static final String X_MESSAGES = "https://x.com/messages";
    private static final int REQ_FILE = 1001;

    private static final int TAB_FAST_FEED = 0;
    private static final int TAB_WEB_ENGINE = 1;
    private static final int TAB_QUICK_JUMP = 2;
    private static final int TAB_MESSAGES = 3;
    private static final int TAB_CONTROL = 4;

    private FrameLayout root;
    private FrameLayout stage;
    private FrameLayout fullscreenHost;
    private ProgressBar progress;
    private TextView modeBadge;
    private TextView telemetryBadge;

    // 五大内部模块视图
    private View fastFeedModule;
    private LinearLayout webModule;
    private View quickJumpModule;
    private ScrollView controlModule;

    // 原生极速流状态
    private LinearLayout channelChipsRow;
    private TextView feedStatusText;
    private LinearLayout feedCardsContainer;
    private String currentHandle = "";
    private String feedFilterKeyword = "";
    private List<FeedEngine.Post> currentPosts = new ArrayList<>();

    // 加速 WebView 状态
    private WebView web;
    private TextView webEngineChipX;
    private TextView webEngineChipMirror;
    private TextView webEngineChipMsg;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private ValueCallback<Uri[]> filePathCallback;

    // 底部导航坞状态
    private int activeTab = TAB_FAST_FEED;
    private final LinearLayout[] dockItems = new LinearLayout[5];
    private final TextView[] dockIcons = new TextView[5];
    private final TextView[] dockLabels = new TextView[5];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Security.needsLock(this)) {
            startActivity(new Intent(this, LockActivity.class));
            finish();
            return;
        }
        getWindow().setStatusBarColor(Theme.BG_DEEP);
        getWindow().setNavigationBarColor(Theme.BG_BAR);

        List<String> subs = FeedEngine.getHandles(this);
        currentHandle = subs.get(0);

        buildShell();
        prewarmWebViewEngine();
        switchTab(TAB_FAST_FEED);
        loadHandleFeed(currentHandle, false);
    }

    // =========================================================================
    // 1. 顶层模块化骨架与悬浮底栏
    // =========================================================================

    private void buildShell() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Theme.BG_DEEP);

        LinearLayout mainCol = new LinearLayout(this);
        mainCol.setOrientation(LinearLayout.VERTICAL);

        mainCol.addView(buildTopCapsuleBar(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.getProgressDrawable().setColorFilter(Theme.ACCENT, PorterDuff.Mode.SRC_IN);
        progress.setBackgroundColor(Theme.BORDER);
        progress.setVisibility(View.INVISIBLE);
        mainCol.addView(progress, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(2)));

        stage = new FrameLayout(this);
        fastFeedModule = buildNativeFeedModule();
        webModule = buildWebEngineModule();
        quickJumpModule = buildQuickJumpModule();
        controlModule = new ScrollView(this);
        controlModule.setFillViewport(true);
        controlModule.setBackgroundColor(Theme.BG_DEEP);

        stage.addView(fastFeedModule, matchParent());
        stage.addView(webModule, matchParent());
        stage.addView(quickJumpModule, matchParent());
        stage.addView(controlModule, matchParent());

        mainCol.addView(stage, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        mainCol.addView(Theme.divider(this));
        mainCol.addView(buildBottomDock(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(60)));

        root.addView(mainCol, matchParent());

        fullscreenHost = new FrameLayout(this);
        fullscreenHost.setBackgroundColor(Color.BLACK);
        fullscreenHost.setVisibility(View.GONE);
        root.addView(fullscreenHost, matchParent());

        setContentView(root);
    }

    private View buildTopCapsuleBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Theme.BG_BAR);
        bar.setPadding(dp(14), 0, dp(10), 0);

        // 品牌标识胶囊
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.HORIZONTAL);
        brand.setGravity(Gravity.CENTER_VERTICAL);

        TextView bolt = Theme.text(this, "⚡", 15f, Theme.ACCENT, true);
        brand.addView(bolt);

        TextView title = Theme.text(this, " Lite ", 17.5f, Theme.TEXT_PRIMARY, true);
        brand.addView(title);

        TextView xMark = Theme.text(this, "X", 17.5f, Theme.ACCENT, true);
        brand.addView(xMark);

        brand.setOnClickListener(v -> switchTab(TAB_FAST_FEED));
        bar.addView(brand, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // 实时加速指标胶囊
        telemetryBadge = Theme.pill(this, "⚡ 极速就绪",
                Theme.SUCCESS,
                Theme.withAlpha(Theme.SUCCESS, 24),
                Theme.withAlpha(Theme.SUCCESS, 75));
        telemetryBadge.setOnClickListener(v -> switchTab(TAB_CONTROL));
        LinearLayout.LayoutParams telLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        telLp.rightMargin = dp(8);
        bar.addView(telemetryBadge, telLp);

        // 当前模式胶囊
        modeBadge = Theme.pill(this, "原生极速流",
                Theme.ACCENT,
                Theme.BG_CHIP_ACTIVE,
                Theme.withAlpha(Theme.ACCENT, 95));
        modeBadge.setOnClickListener(v -> {
            if (activeTab == TAB_FAST_FEED) {
                switchTab(TAB_WEB_ENGINE);
            } else {
                switchTab(TAB_FAST_FEED);
            }
        });
        LinearLayout.LayoutParams modeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        modeLp.rightMargin = dp(6);
        bar.addView(modeBadge, modeLp);

        // 刷新按钮
        TextView refreshBtn = topActionIcon("↻");
        refreshBtn.setOnClickListener(v -> refreshCurrentModule());
        bar.addView(refreshBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));

        // 一键上锁按钮
        TextView lockBtn = topActionIcon("🔒");
        lockBtn.setTextSize(14f);
        lockBtn.setOnClickListener(v -> lockNow());
        bar.addView(lockBtn, new LinearLayout.LayoutParams(dp(36), dp(36)));

        refreshTelemetryBadge();
        return bar;
    }

    private TextView topActionIcon(String glyph) {
        TextView tv = Theme.text(this, glyph, 18f, Theme.TEXT_PRIMARY, false);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(Theme.rounded(this, Theme.BG_ELEVATED, 11f, Theme.BORDER, 1f));
        return tv;
    }

    private View buildBottomDock() {
        LinearLayout dock = new LinearLayout(this);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER);
        dock.setBackgroundColor(Theme.BG_BAR);
        dock.setPadding(dp(6), dp(4), dp(6), dp(4));

        String[][] items = {
                {"⚡", "极速流"},
                {"🌐", "互动核"},
                {"🔍", "直达"},
                {"🔔", "消息"},
                {"🎛", "中枢"}
        };

        for (int i = 0; i < items.length; i++) {
            final int tabIdx = i;
            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(0, dp(4), 0, dp(4));

            TextView icon = Theme.text(this, items[i][0], 15f, Theme.TEXT_MUTED, false);
            icon.setGravity(Gravity.CENTER);
            cell.addView(icon);

            TextView label = Theme.text(this, items[i][1], 11f, Theme.TEXT_MUTED, true);
            label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lLp.topMargin = dp(2);
            cell.addView(label, lLp);

            cell.setOnClickListener(v -> switchTab(tabIdx));

            dockItems[i] = cell;
            dockIcons[i] = icon;
            dockLabels[i] = label;

            dock.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        }
        return dock;
    }

    private void switchTab(int tab) {
        activeTab = tab;
        fastFeedModule.setVisibility(tab == TAB_FAST_FEED ? View.VISIBLE : View.GONE);
        webModule.setVisibility((tab == TAB_WEB_ENGINE || tab == TAB_MESSAGES) ? View.VISIBLE : View.GONE);
        quickJumpModule.setVisibility(tab == TAB_QUICK_JUMP ? View.VISIBLE : View.GONE);
        controlModule.setVisibility(tab == TAB_CONTROL ? View.VISIBLE : View.GONE);

        for (int i = 0; i < dockItems.length; i++) {
            boolean sel = (i == tab);
            dockItems[i].setBackground(sel
                    ? Theme.rounded(this, Theme.BG_CHIP_ACTIVE, 14f, Theme.withAlpha(Theme.ACCENT, 70), 1f)
                    : null);
            dockIcons[i].setTextColor(sel ? Theme.ACCENT : Theme.TEXT_MUTED);
            dockLabels[i].setTextColor(sel ? Theme.ACCENT : Theme.TEXT_MUTED);
        }

        if (tab == TAB_FAST_FEED) {
            modeBadge.setText("原生极速流");
        } else if (tab == TAB_WEB_ENGINE) {
            updateWebModeChips();
            int mode = NodeRouter.getPreferredWebMode(this);
            modeBadge.setText(mode == NodeRouter.ENGINE_LITE_MIRROR ? "镜像秒开核" : "加速互动核");
            ensureWebLoadedDefault();
        } else if (tab == TAB_MESSAGES) {
            modeBadge.setText("通知与私信");
            NodeRouter.setPreferredWebMode(this, NodeRouter.ENGINE_TURBO_X);
            updateWebModeChips();
            if (web != null) {
                String cur = web.getUrl();
                if (cur == null || (!cur.contains("/notifications") && !cur.contains("/messages"))) {
                    web.loadUrl(X_NOTIFICATIONS);
                }
            }
        } else if (tab == TAB_QUICK_JUMP) {
            modeBadge.setText("极速直达");
        } else if (tab == TAB_CONTROL) {
            modeBadge.setText("极速中枢");
            rebuildControlCenterContent();
        }
        refreshTelemetryBadge();
    }

    private void refreshCurrentModule() {
        if (activeTab == TAB_FAST_FEED) {
            loadHandleFeed(currentHandle, true);
        } else if (activeTab == TAB_WEB_ENGINE || activeTab == TAB_MESSAGES) {
            if (web != null) web.reload();
        } else if (activeTab == TAB_CONTROL) {
            rebuildControlCenterContent();
        }
        refreshTelemetryBadge();
    }

    private void refreshTelemetryBadge() {
        if (telemetryBadge == null) return;
        int rtt = NodeRouter.getLastBestRttMs();
        int blocked = TurboAccelerator.getBlockedCount();
        String txt;
        if (rtt > 0 && blocked > 0) {
            txt = rtt + "ms · 拦" + blocked;
        } else if (rtt > 0) {
            txt = "⚡ " + rtt + " ms";
        } else if (blocked > 0) {
            txt = "已拦截 " + blocked;
        } else {
            txt = "⚡ 双擎加速";
        }
        telemetryBadge.setText(txt);
    }

    // =========================================================================
    // 2. 模块一: 零 WebView 原生极速订阅流 (Native Fast Feed)
    // =========================================================================

    private View buildNativeFeedModule() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackgroundColor(Theme.BG_DEEP);

        // 顶部订阅频道胶囊栏
        HorizontalScrollView hsv = new HorizontalScrollView(this);
        hsv.setHorizontalScrollBarEnabled(false);
        hsv.setBackgroundColor(Theme.BG_BAR);
        hsv.setPadding(dp(12), dp(8), dp(12), dp(10));

        channelChipsRow = new LinearLayout(this);
        channelChipsRow.setOrientation(LinearLayout.HORIZONTAL);
        channelChipsRow.setGravity(Gravity.CENTER_VERTICAL);
        hsv.addView(channelChipsRow);
        wrap.addView(hsv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wrap.addView(Theme.divider(this));

        // 极速流状态条 + 本地瞬时过滤框
        LinearLayout subBar = new LinearLayout(this);
        subBar.setOrientation(LinearLayout.HORIZONTAL);
        subBar.setGravity(Gravity.CENTER_VERTICAL);
        subBar.setPadding(dp(14), dp(8), dp(14), dp(8));

        feedStatusText = Theme.text(this, "⚡ 正在并发竞速拉取最新动态…", 12f, Theme.TEXT_SECONDARY, false);
        subBar.addView(feedStatusText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        EditText filterInput = new EditText(this);
        filterInput.setHint("筛选关键词");
        filterInput.setHintTextColor(Theme.TEXT_MUTED);
        filterInput.setTextColor(Theme.TEXT_PRIMARY);
        filterInput.setTextSize(12f);
        filterInput.setSingleLine(true);
        filterInput.setPadding(dp(10), dp(4), dp(10), dp(4));
        filterInput.setBackground(Theme.rounded(this, Theme.BG_SURFACE, 999f, Theme.BORDER, 1f));
        filterInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                feedFilterKeyword = s == null ? "" : s.toString().trim().toLowerCase(Locale.US);
                renderPostCards();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        subBar.addView(filterInput, new LinearLayout.LayoutParams(dp(105), dp(30)));
        wrap.addView(subBar);

        // 推文 Bento 卡片滚动流
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        feedCardsContainer = new LinearLayout(this);
        feedCardsContainer.setOrientation(LinearLayout.VERTICAL);
        feedCardsContainer.setPadding(dp(12), dp(4), dp(12), dp(24));
        sv.addView(feedCardsContainer, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        wrap.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        rebuildChannelChips();
        return wrap;
    }

    private void rebuildChannelChips() {
        if (channelChipsRow == null) return;
        channelChipsRow.removeAllViews();
        List<String> handles = FeedEngine.getHandles(this);

        for (String h : handles) {
            final String handle = h;
            boolean sel = handle.equalsIgnoreCase(currentHandle);
            TextView chip = Theme.text(this, "@" + handle, 13f,
                    sel ? Color.WHITE : Theme.TEXT_SECONDARY, true);
            chip.setPadding(dp(13), dp(7), dp(13), dp(7));
            chip.setBackground(sel
                    ? Theme.accentGradient(this, 999f)
                    : Theme.rounded(this, Theme.BG_SURFACE, 999f, Theme.BORDER, 1f));

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            chip.setLayoutParams(lp);

            chip.setOnClickListener(v -> {
                currentHandle = handle;
                rebuildChannelChips();
                loadHandleFeed(handle, false);
            });
            chip.setOnLongClickListener(v -> {
                confirmRemoveHandle(handle);
                return true;
            });
            channelChipsRow.addView(chip);
        }

        // 添加订阅胶囊
        TextView addChip = Theme.text(this, "+ 订阅账号", 12.5f, Theme.ACCENT, true);
        addChip.setPadding(dp(13), dp(7), dp(13), dp(7));
        addChip.setBackground(Theme.rounded(this, Theme.BG_CHIP_ACTIVE, 999f,
                Theme.withAlpha(Theme.ACCENT, 100), 1f));
        addChip.setOnClickListener(v -> showAddHandleDialog());
        channelChipsRow.addView(addChip);
    }

    private void loadHandleFeed(String handle, boolean forceNetworkBanner) {
        if (handle == null || handle.isEmpty()) return;

        // 1. 0ms 先展示本地缓存(若存在)
        if (!forceNetworkBanner) {
            FeedEngine.FeedResponse cached = FeedEngine.loadCached(this, handle);
            if (cached != null && !cached.posts.isEmpty()) {
                currentPosts = cached.posts;
                feedStatusText.setText("⚡ 0ms 瞬时缓存已呈现 · 后台同步 @" + handle + " 最新流…");
                renderPostCards();
            } else {
                feedStatusText.setText("⚡ 正在并发竞速拉取 @" + handle + " …");
            }
        } else {
            feedStatusText.setText("⚡ 正在极速刷新 @" + handle + " …");
        }

        progress.setVisibility(View.VISIBLE);
        progress.setProgress(35);

        // 2. 并发竞速获取最新推文流
        FeedEngine.fetchTimelineAsync(this, handle, res -> {
            if (isFinishing()) return;
            progress.setVisibility(View.INVISIBLE);
            refreshTelemetryBadge();

            if (!res.posts.isEmpty()) {
                currentPosts = res.posts;
                String kb = CacheCleaner.format(res.payloadBytes);
                if (res.fromCache) {
                    feedStatusText.setText("📦 " + res.sourceName + " · 数据包仅 " + kb);
                } else {
                    feedStatusText.setText("⚡ " + res.sourceName + " · "
                            + res.elapsedMs + "ms 极速直达 · 仅耗流 " + kb);
                }
                renderPostCards();
            } else {
                feedStatusText.setText(res.errorMsg != null ? res.errorMsg : "暂无内容");
                renderEmptyFallbackCard(handle, res.errorMsg);
            }
        });
    }

    private void renderPostCards() {
        feedCardsContainer.removeAllViews();
        int shown = 0;
        for (FeedEngine.Post p : currentPosts) {
            if (!feedFilterKeyword.isEmpty()) {
                String hay = (p.text + " " + p.authorName + " " + p.handle).toLowerCase(Locale.US);
                if (!hay.contains(feedFilterKeyword)) continue;
            }
            feedCardsContainer.addView(buildPostBentoCard(p));
            shown++;
        }

        if (shown == 0) {
            TextView empty = Theme.text(this,
                    feedFilterKeyword.isEmpty() ? "暂无动态数据" : "没有匹配「" + feedFilterKeyword + "」的动态",
                    13.5f, Theme.TEXT_MUTED, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(20), dp(48), dp(20), dp(48));
            feedCardsContainer.addView(empty);
        }
    }

    private View buildPostBentoCard(FeedEngine.Post p) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Theme.card(this, 18f));
        card.setPadding(dp(15), dp(14), dp(15), dp(12));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(10);
        card.setLayoutParams(cardLp);

        // 卡片头部: 彩色字母头像 + 昵称 + @handle + 时间胶囊
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        String initial = p.handle.isEmpty() ? "X" : p.handle.substring(0, 1).toUpperCase(Locale.US);
        int avColor = Theme.avatarColor(p.handle);
        TextView avatar = Theme.text(this, initial, 15f, Color.WHITE, true);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(Theme.rounded(this, Theme.withAlpha(avColor, 55), 13f, avColor, 1.3f));
        header.addView(avatar, new LinearLayout.LayoutParams(dp(38), dp(38)));

        LinearLayout meta = new LinearLayout(this);
        meta.setOrientation(LinearLayout.VERTICAL);
        meta.setPadding(dp(10), 0, dp(8), 0);
        TextView nameTv = Theme.text(this, p.authorName, 14.5f, Theme.TEXT_PRIMARY, true);
        nameTv.setSingleLine(true);
        nameTv.setEllipsize(TextUtils.TruncateAt.END);
        meta.addView(nameTv);

        TextView handleTv = Theme.text(this, "@" + p.handle, 12f, Theme.TEXT_MUTED, false);
        meta.addView(handleTv);
        header.addView(meta, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (!p.timeLabel.isEmpty()) {
            TextView timePill = Theme.pill(this, p.timeLabel,
                    Theme.TEXT_SECONDARY, Theme.BG_ELEVATED, 0);
            header.addView(timePill);
        }
        card.addView(header);

        // 正文区
        TextView body = Theme.text(this, p.text, 14.5f, Theme.TEXT_PRIMARY, false);
        body.setLineSpacing(dp(3), 1.12f);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyLp.topMargin = dp(11);
        card.addView(body, bodyLp);

        // 媒体附件提示条
        if (p.mediaCount > 0) {
            TextView mediaBadge = Theme.text(this,
                    "🖼 包含 " + p.mediaCount + " 项图片/视频媒体 · 点此极速预览",
                    12.5f, Theme.ACCENT, true);
            mediaBadge.setPadding(dp(12), dp(8), dp(12), dp(8));
            mediaBadge.setBackground(Theme.rounded(this, Theme.BG_CHIP_ACTIVE, 12f,
                    Theme.withAlpha(Theme.ACCENT, 80), 1f));
            LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mLp.topMargin = dp(10);
            mediaBadge.setOnClickListener(v -> openUrlInEngine(p.url, NodeRouter.ENGINE_LITE_MIRROR));
            card.addView(mediaBadge, mLp);
        }

        // 统计数据(若 Syndication 返回了赞/转数)
        if (p.likes > 0 || p.reposts > 0) {
            TextView stats = Theme.text(this,
                    "♥ " + p.likes + "   ↻ " + p.reposts,
                    12f, Theme.TEXT_MUTED, false);
            LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            stLp.topMargin = dp(8);
            card.addView(stats, stLp);
        }

        // 底部模块化操作栏
        View sep = Theme.divider(this);
        LinearLayout.LayoutParams sepLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1);
        sepLp.topMargin = dp(11);
        sepLp.bottomMargin = dp(9);
        card.addView(sep, sepLp);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        actions.addView(cardActionChip("⚡ 互动打开", Theme.ACCENT, v ->
                openUrlInEngine(p.url, NodeRouter.ENGINE_TURBO_X)));
        actions.addView(space(8));
        actions.addView(cardActionChip("🚀 镜像直读", Theme.TEXT_SECONDARY, v ->
                openUrlInEngine(p.url, NodeRouter.ENGINE_LITE_MIRROR)));
        actions.addView(space(8));
        actions.addView(cardActionChip("复制", Theme.TEXT_SECONDARY, v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("tweet", p.text + "\n" + p.url));
                Toast.makeText(this, "已复制推文内容与链接", Toast.LENGTH_SHORT).show();
            }
        }));

        card.addView(actions);
        return card;
    }

    private TextView cardActionChip(String label, int color, View.OnClickListener click) {
        TextView tv = Theme.text(this, label, 12f, color, true);
        tv.setPadding(dp(11), dp(6), dp(11), dp(6));
        tv.setBackground(Theme.rounded(this, Theme.BG_ELEVATED, 10f, Theme.BORDER, 1f));
        tv.setOnClickListener(click);
        return tv;
    }

    private void renderEmptyFallbackCard(String handle, String reason) {
        feedCardsContainer.removeAllViews();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setBackground(Theme.subtleHeroCard(this, 20f));
        box.setPadding(dp(20), dp(24), dp(20), dp(24));

        box.addView(Theme.text(this, "切换通道继续访问 @" + handle, 16f, Theme.TEXT_PRIMARY, true));
        TextView desc = Theme.text(this,
                reason != null ? reason : "当前公共节点响应超时，可一键切换至内置加速核或镜像网页直连。",
                13f, Theme.TEXT_SECONDARY, false);
        desc.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = dp(8);
        box.addView(desc, dLp);

        Button b1 = new Button(this);
        b1.setText("🌐 用加速互动核打开 @" + handle);
        b1.setAllCaps(false);
        b1.setTextColor(Color.WHITE);
        b1.setBackground(Theme.accentGradient(this, 14f));
        LinearLayout.LayoutParams b1Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        b1Lp.topMargin = dp(16);
        b1.setOnClickListener(v -> openUrlInEngine("https://x.com/" + handle, NodeRouter.ENGINE_TURBO_X));
        box.addView(b1, b1Lp);

        Button b2 = new Button(this);
        b2.setText("🚀 用极速镜像网页打开 @" + handle);
        b2.setAllCaps(false);
        b2.setTextColor(Theme.TEXT_PRIMARY);
        b2.setBackground(Theme.rounded(this, Theme.BG_ELEVATED, 14f, Theme.BORDER, 1f));
        LinearLayout.LayoutParams b2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        b2Lp.topMargin = dp(10);
        b2.setOnClickListener(v -> openUrlInEngine("https://x.com/" + handle, NodeRouter.ENGINE_LITE_MIRROR));
        box.addView(b2, b2Lp);

        feedCardsContainer.addView(box);
    }

    private void showAddHandleDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(14), dp(20), dp(6));

        final EditText input = new EditText(this);
        input.setHint("例如: sama 或 @karpathy");
        input.setSingleLine(true);
        box.addView(input);

        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("添加极速流订阅账号")
                .setMessage("输入 X 用户名（长按顶部已有标签可取消订阅）")
                .setView(box)
                .setPositiveButton("添加并拉取", (d, w) -> {
                    String added = FeedEngine.addHandle(this, input.getText().toString());
                    if (!added.isEmpty()) {
                        currentHandle = added;
                        rebuildChannelChips();
                        loadHandleFeed(added, true);
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void confirmRemoveHandle(String handle) {
        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("移除订阅 @" + handle)
                .setMessage("确定从顶部极速流频道栏移除 @" + handle + " 吗？")
                .setPositiveButton("移除", (d, w) -> {
                    FeedEngine.removeHandle(this, handle);
                    List<String> list = FeedEngine.getHandles(this);
                    currentHandle = list.get(0);
                    rebuildChannelChips();
                    loadHandleFeed(currentHandle, false);
                })
                .setNegativeButton("保留", null)
                .show();
    }

    // =========================================================================
    // 3. 模块二: 预热拦截静态包加速 Web 内核 (Turbo X + Lite Mirror)
    // =========================================================================

    private LinearLayout buildWebEngineModule() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(Theme.BG_DEEP);

        // 内核子模式切换条
        LinearLayout subSwitch = new LinearLayout(this);
        subSwitch.setOrientation(LinearLayout.HORIZONTAL);
        subSwitch.setGravity(Gravity.CENTER_VERTICAL);
        subSwitch.setBackgroundColor(Theme.BG_BAR);
        subSwitch.setPadding(dp(12), dp(7), dp(12), dp(7));

        webEngineChipX = Theme.text(this, "⚡ X 登录加速核", 12f, Color.WHITE, true);
        webEngineChipX.setPadding(dp(12), dp(6), dp(12), dp(6));
        webEngineChipX.setOnClickListener(v -> {
            NodeRouter.setPreferredWebMode(this, NodeRouter.ENGINE_TURBO_X);
            updateWebModeChips();
            modeBadge.setText("加速互动核");
            if (web != null) web.loadUrl(X_HOME);
        });
        subSwitch.addView(webEngineChipX);
        subSwitch.addView(space(8));

        webEngineChipMirror = Theme.text(this, "🚀 免登极速镜像", 12f, Theme.TEXT_SECONDARY, true);
        webEngineChipMirror.setPadding(dp(12), dp(6), dp(12), dp(6));
        webEngineChipMirror.setOnClickListener(v -> {
            NodeRouter.setPreferredWebMode(this, NodeRouter.ENGINE_LITE_MIRROR);
            updateWebModeChips();
            modeBadge.setText("镜像秒开核");
            String host = NodeRouter.getActiveMirrorHost(this);
            if (web != null) web.loadUrl("https://" + host + "/" + currentHandle);
        });
        subSwitch.addView(webEngineChipMirror);
        subSwitch.addView(space(8));

        webEngineChipMsg = Theme.text(this, "✉ 私信箱", 12f, Theme.TEXT_SECONDARY, true);
        webEngineChipMsg.setPadding(dp(12), dp(6), dp(12), dp(6));
        webEngineChipMsg.setBackground(Theme.rounded(this, Theme.BG_SURFACE, 999f, Theme.BORDER, 1f));
        webEngineChipMsg.setOnClickListener(v -> {
            NodeRouter.setPreferredWebMode(this, NodeRouter.ENGINE_TURBO_X);
            updateWebModeChips();
            if (web != null) web.loadUrl(X_MESSAGES);
        });
        subSwitch.addView(webEngineChipMsg);

        col.addView(subSwitch, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        col.addView(Theme.divider(this));

        web = new WebView(this);
        web.setBackgroundColor(Theme.BG_DEEP);
        col.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        updateWebModeChips();
        return col;
    }

    private void updateWebModeChips() {
        if (webEngineChipX == null || webEngineChipMirror == null) return;
        boolean mirror = NodeRouter.getPreferredWebMode(this) == NodeRouter.ENGINE_LITE_MIRROR;
        webEngineChipX.setTextColor(mirror ? Theme.TEXT_SECONDARY : Color.WHITE);
        webEngineChipX.setBackground(!mirror
                ? Theme.accentGradient(this, 999f)
                : Theme.rounded(this, Theme.BG_SURFACE, 999f, Theme.BORDER, 1f));

        webEngineChipMirror.setTextColor(mirror ? Color.WHITE : Theme.TEXT_SECONDARY);
        webEngineChipMirror.setBackground(mirror
                ? Theme.accentGradient(this, 999f)
                : Theme.rounded(this, Theme.BG_SURFACE, 999f, Theme.BORDER, 1f));
    }

    private void prewarmWebViewEngine() {
        if (web == null) return;
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setAllowFileAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setLoadsImagesAutomatically(!TurboAccelerator.isNoImages(this));

        String ua = s.getUserAgentString()
                .replace("; wv", "")
                .replaceAll("Version/\\d+\\.\\d+\\s", "");
        s.setUserAgentString(ua);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        if (!getSharedPreferences("settings", MODE_PRIVATE).getBoolean("themeInit2", false)) {
            String c = "night_mode=2; Max-Age=31536000; Path=/; Secure";
            cm.setCookie("https://x.com", c + "; Domain=.x.com");
            cm.setCookie("https://twitter.com", c + "; Domain=.twitter.com");
            cm.flush();
            getSharedPreferences("settings", MODE_PRIVATE).edit().putBoolean("themeInit2", true).apply();
        }

        final Activity self = this;
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return TurboAccelerator.intercept(self.getApplicationContext(), request);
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
                TurboAccelerator.injectPurifier(self, view);
                CookieManager.getInstance().flush();
                refreshTelemetryBadge();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError err) {
                if (!req.isForMainFrame()) return;
                String url = req.getUrl().toString();
                String safe = TextUtils.htmlEncode(url);
                String mirrorUrl = "https://" + NodeRouter.getActiveMirrorHost(self) + "/" + currentHandle;
                String html = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'/></head>"
                        + "<body style='background:#07090E;color:#F1F5F9;font-family:sans-serif;text-align:center;padding:22vh 24px 0'>"
                        + "<div style='background:#101522;border:1px solid #222D42;border-radius:20px;padding:28px 20px'>"
                        + "<div style='font-size:28px'>⚡</div>"
                        + "<h3 style='margin:12px 0 6px'>当前节点连接受阻</h3>"
                        + "<p style='color:#94A3B8;font-size:13px;line-height:1.5'>可重试连接，或切换至免登录极速镜像通道</p>"
                        + "<a href='" + safe + "' style='display:block;margin-top:18px;padding:12px 0;"
                        + "background:linear-gradient(90deg,#0EA5E9,#6366F1);color:#fff;border-radius:14px;text-decoration:none;font-weight:bold'>重新加载此页</a>"
                        + "<a href='" + TextUtils.htmlEncode(mirrorUrl) + "' style='display:block;margin-top:10px;padding:11px 0;"
                        + "background:#171F30;border:1px solid #222D42;color:#38BDF8;border-radius:14px;text-decoration:none;font-size:14px'>切换至极速镜像节点</a>"
                        + "</div></body></html>";
                view.loadDataWithBaseURL(url, html, "text/html", "utf-8", url);
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
                if (newProgress >= 85) {
                    TurboAccelerator.injectPurifier(self, view);
                }
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> cb, FileChooserParams params) {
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

            @Override
            @SuppressWarnings("deprecation")
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                customView = view;
                customCallback = callback;
                fullscreenHost.addView(view, matchParent());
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

        web.setDownloadListener((url, ua2, cd, mime, len) -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception ignored) {
            }
        });
    }

    private void ensureWebLoadedDefault() {
        if (web == null) return;
        String cur = web.getUrl();
        if (cur == null || cur.isEmpty() || "about:blank".equals(cur)) {
            if (NodeRouter.getPreferredWebMode(this) == NodeRouter.ENGINE_LITE_MIRROR) {
                web.loadUrl("https://" + NodeRouter.getActiveMirrorHost(this) + "/" + currentHandle);
            } else {
                web.loadUrl(X_HOME);
            }
        }
    }

    private void openUrlInEngine(String xUrl, int engineMode) {
        NodeRouter.setPreferredWebMode(this, engineMode);
        String target = xUrl;
        if (engineMode == NodeRouter.ENGINE_LITE_MIRROR && xUrl != null) {
            String mirror = NodeRouter.getActiveMirrorHost(this);
            target = xUrl.replace("https://x.com/", "https://" + mirror + "/")
                    .replace("https://twitter.com/", "https://" + mirror + "/");
        }
        switchTab(TAB_WEB_ENGINE);
        if (web != null && target != null && !target.isEmpty()) {
            web.loadUrl(target);
        }
    }

    // =========================================================================
    // 4. 模块三: 极速直达与搜索探索模块 (Quick Jump & Instant Tweet Parser)
    // =========================================================================

    private View buildQuickJumpModule() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(Theme.BG_DEEP);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(14), dp(14), dp(28));

        // 直达搜索英雄卡片
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackground(Theme.subtleHeroCard(this, 20f));
        hero.setPadding(dp(18), dp(18), dp(18), dp(18));

        hero.addView(Theme.text(this, "🔍 极速检索与推文直解", 17f, Theme.TEXT_PRIMARY, true));
        TextView hint = Theme.text(this,
                "输入 @用户名 秒看主页，输入关键词跨通道搜索，或粘贴推文链接/ID 免加载网页直接解析正文",
                12.5f, Theme.TEXT_SECONDARY, false);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hLp.topMargin = dp(6);
        hero.addView(hint, hLp);

        final EditText queryInput = new EditText(this);
        queryInput.setHint("输入关键词 / @用户名 / 推文链接…");
        queryInput.setHintTextColor(Theme.TEXT_MUTED);
        queryInput.setTextColor(Theme.TEXT_PRIMARY);
        queryInput.setTextSize(14.5f);
        queryInput.setSingleLine(true);
        queryInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        queryInput.setPadding(dp(14), 0, dp(14), 0);
        queryInput.setBackground(Theme.rounded(this, Theme.BG_DEEP, 14f, Theme.BORDER, 1.2f));
        LinearLayout.LayoutParams qLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48));
        qLp.topMargin = dp(14);
        hero.addView(queryInput, qLp);

        final LinearLayout instantResultSlot = new LinearLayout(this);
        instantResultSlot.setOrientation(LinearLayout.VERTICAL);

        // 三种直达动作按钮行
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = dp(12);

        Button fastParseBtn = new Button(this);
        fastParseBtn.setText("⚡ 原生秒解");
        fastParseBtn.setAllCaps(false);
        fastParseBtn.setTextSize(13f);
        fastParseBtn.setTextColor(Color.WHITE);
        fastParseBtn.setBackground(Theme.accentGradient(this, 13f));
        fastParseBtn.setOnClickListener(v -> {
            String q = queryInput.getText().toString().trim();
            if (q.isEmpty()) return;
            String tweetId = FeedEngine.extractTweetId(q);
            if (!tweetId.isEmpty()) {
                instantResultSlot.removeAllViews();
                instantResultSlot.addView(Theme.text(this, "⚡ 正在通过边缘 CDN 秒解推文 #" + tweetId + " …",
                        12.5f, Theme.ACCENT, false));
                FeedEngine.fetchSingleTweetAsync(tweetId, res -> {
                    instantResultSlot.removeAllViews();
                    if (!res.posts.isEmpty()) {
                        instantResultSlot.addView(buildPostBentoCard(res.posts.get(0)));
                    } else {
                        instantResultSlot.addView(Theme.text(this,
                                res.errorMsg != null ? res.errorMsg : "未解析到推文",
                                13f, Theme.DANGER, false));
                    }
                });
            } else {
                String handle = FeedEngine.addHandle(this, q);
                if (!handle.isEmpty()) {
                    currentHandle = handle;
                    rebuildChannelChips();
                    switchTab(TAB_FAST_FEED);
                    loadHandleFeed(handle, true);
                }
            }
        });
        btnRow.addView(fastParseBtn, new LinearLayout.LayoutParams(0, dp(42), 1f));
        btnRow.addView(space(8));

        Button mirrorSearchBtn = new Button(this);
        mirrorSearchBtn.setText("🚀 镜像搜索");
        mirrorSearchBtn.setAllCaps(false);
        mirrorSearchBtn.setTextSize(13f);
        mirrorSearchBtn.setTextColor(Theme.TEXT_PRIMARY);
        mirrorSearchBtn.setBackground(Theme.rounded(this, Theme.BG_ELEVATED, 13f, Theme.BORDER, 1f));
        mirrorSearchBtn.setOnClickListener(v -> {
            String q = queryInput.getText().toString().trim();
            if (q.isEmpty()) return;
            String host = NodeRouter.getActiveMirrorHost(this);
            String url = "https://" + host + "/search?f=tweets&q=" + Uri.encode(q);
            NodeRouter.setPreferredWebMode(this, NodeRouter.ENGINE_LITE_MIRROR);
            switchTab(TAB_WEB_ENGINE);
            if (web != null) web.loadUrl(url);
        });
        btnRow.addView(mirrorSearchBtn, new LinearLayout.LayoutParams(0, dp(42), 1f));
        btnRow.addView(space(8));

        Button xSearchBtn = new Button(this);
        xSearchBtn.setText("🌐 主站搜索");
        xSearchBtn.setAllCaps(false);
        xSearchBtn.setTextSize(13f);
        xSearchBtn.setTextColor(Theme.TEXT_PRIMARY);
        xSearchBtn.setBackground(Theme.rounded(this, Theme.BG_ELEVATED, 13f, Theme.BORDER, 1f));
        xSearchBtn.setOnClickListener(v -> {
            String q = queryInput.getText().toString().trim();
            if (q.isEmpty()) return;
            String url = "https://x.com/search?q=" + Uri.encode(q) + "&src=typed_query&f=live";
            openUrlInEngine(url, NodeRouter.ENGINE_TURBO_X);
        });
        btnRow.addView(xSearchBtn, new LinearLayout.LayoutParams(0, dp(42), 1f));

        hero.addView(btnRow, brLp);
        col.addView(hero);

        LinearLayout.LayoutParams slotLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slotLp.topMargin = dp(12);
        col.addView(instantResultSlot, slotLp);

        // 热门频道一键订阅矩阵
        TextView secTitle = Theme.text(this, "精选高频极速源 · 点击一键直读", 14f, Theme.TEXT_SECONDARY, true);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = dp(18);
        stLp.bottomMargin = dp(10);
        col.addView(secTitle, stLp);

        String[][] presets = {
                {"OpenAI 官方动态", "OpenAI", "大模型与前沿发布"},
                {"Elon Musk", "elonmusk", "X / Tesla / SpaceX 实时动态"},
                {"GitHub 开源精选", "github", "全球热门工程与趋势"},
                {"Android 开发者", "AndroidDev", "官方系统与工具更新"},
                {"Anthropic / AI 研究", "AnthropicAI", "AI 安全与模型进展"},
                {"Vercel 前端生态", "vercel", "Web 与全栈工程动态"},
        };

        for (String[] item : presets) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(Theme.card(this, 16f));
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rLp.bottomMargin = dp(8);
            row.setLayoutParams(rLp);

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.addView(Theme.text(this, item[0] + "  @" + item[1], 14f, Theme.TEXT_PRIMARY, true));
            info.addView(Theme.text(this, item[2], 12f, Theme.TEXT_MUTED, false));
            row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView go = Theme.pill(this, "⚡ 秒读", Theme.ACCENT,
                    Theme.BG_CHIP_ACTIVE, Theme.withAlpha(Theme.ACCENT, 80));
            row.addView(go);

            final String handle = item[1];
            row.setOnClickListener(v -> {
                FeedEngine.addHandle(this, handle);
                currentHandle = handle;
                rebuildChannelChips();
                switchTab(TAB_FAST_FEED);
                loadHandleFeed(handle, false);
            });
            col.addView(row);
        }

        sv.addView(col);
        return sv;
    }

    // =========================================================================
    // 5. 模块四: 极速中枢与智能存储仪表盘 (Control Center Bento Dashboard)
    // =========================================================================

    private void rebuildControlCenterContent() {
        controlModule.removeAllViews();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(14), dp(14), dp(28));

        // 1. 2x2 Bento 实时加速指标矩阵
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.addView(metricBentoCard(
                "已拦截慢请求",
                TurboAccelerator.getBlockedCount() + " 次",
                "广告 · 遥测 · 追踪阻断",
                Theme.SUCCESS), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row1.addView(space(10));
        row1.addView(metricBentoCard(
                "本地静态包加速",
                CacheCleaner.bundleCount(this) + " 个 (" + CacheCleaner.format(CacheCleaner.bundleSize(this)) + ")",
                "命中 " + TurboAccelerator.getBundleHits() + " 次 · 二次秒开",
                Theme.ACCENT), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(row1);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        r2Lp.topMargin = dp(10);

        int rtt = NodeRouter.getLastBestRttMs();
        row2.addView(metricBentoCard(
                "最优通道延迟",
                rtt > 0 ? rtt + " ms" : "待测速",
                "当前镜像: " + NodeRouter.getActiveMirrorHost(this),
                Theme.ACCENT_INDIGO), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row2.addView(space(10));
        row2.addView(metricBentoCard(
                "流媒体临时缓存",
                CacheCleaner.format(CacheCleaner.transientSize(this)),
                "超 45MB 自动无感回收",
                Theme.WARN), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(row2, r2Lp);

        // 2. 多通道并发测速与路由卡片
        LinearLayout routerCard = new LinearLayout(this);
        routerCard.setOrientation(LinearLayout.VERTICAL);
        routerCard.setBackground(Theme.subtleHeroCard(this, 18f));
        routerCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams rcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rcLp.topMargin = dp(14);

        routerCard.addView(Theme.text(this, "🚀 多通道并发测速与路由优选", 15.5f, Theme.TEXT_PRIMARY, true));
        TextView routerSub = Theme.text(this,
                "并发检测边缘源与轻量镜像真实 HTTPS 握手延迟，自动锁定最快响应节点",
                12f, Theme.TEXT_SECONDARY, false);
        LinearLayout.LayoutParams rsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rsLp.topMargin = dp(4);
        routerCard.addView(routerSub, rsLp);

        final LinearLayout pingList = new LinearLayout(this);
        pingList.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams plLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plLp.topMargin = dp(10);
        routerCard.addView(pingList, plLp);

        LinearLayout pingBtnRow = new LinearLayout(this);
        pingBtnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pbLp.topMargin = dp(12);

        final Button runPingBtn = new Button(this);
        runPingBtn.setText("⚡ 并发测速优选节点");
        runPingBtn.setAllCaps(false);
        runPingBtn.setTextSize(13f);
        runPingBtn.setTextColor(Color.WHITE);
        runPingBtn.setBackground(Theme.accentGradient(this, 13f));
        runPingBtn.setOnClickListener(v -> {
            runPingBtn.setText("正在并发测速…");
            runPingBtn.setEnabled(false);
            NodeRouter.benchmarkAsync(this, (results, bestHost, bestRtt) -> {
                if (isFinishing()) return;
                runPingBtn.setText("⚡ 重新并发测速");
                runPingBtn.setEnabled(true);
                refreshTelemetryBadge();
                pingList.removeAllViews();
                for (NodeRouter.NodeResult r : results) {
                    LinearLayout item = new LinearLayout(this);
                    item.setOrientation(LinearLayout.HORIZONTAL);
                    item.setGravity(Gravity.CENTER_VERTICAL);
                    item.setPadding(0, dp(6), 0, dp(6));

                    TextView left = Theme.text(this, r.label + " (" + r.host + ")",
                            12.5f, Theme.TEXT_PRIMARY, false);
                    item.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    int badgeColor = r.rttMs < 0 ? Theme.TEXT_MUTED
                            : (r.rttMs < 350 ? Theme.SUCCESS : Theme.ACCENT);
                    String badgeTxt = r.rttMs < 0 ? "不可达" : (r.rttMs + " ms");
                    item.addView(Theme.pill(this, badgeTxt, badgeColor,
                            Theme.withAlpha(badgeColor, 26), 0));
                    pingList.addView(item);
                }
            });
        });
        pingBtnRow.addView(runPingBtn, new LinearLayout.LayoutParams(0, dp(42), 1.3f));
        pingBtnRow.addView(space(8));

        Button customMirrorBtn = new Button(this);
        customMirrorBtn.setText("自定义节点");
        customMirrorBtn.setAllCaps(false);
        customMirrorBtn.setTextSize(13f);
        customMirrorBtn.setTextColor(Theme.TEXT_PRIMARY);
        customMirrorBtn.setBackground(Theme.rounded(this, Theme.BG_ELEVATED, 13f, Theme.BORDER, 1f));
        customMirrorBtn.setOnClickListener(v -> showCustomMirrorDialog());
        pingBtnRow.addView(customMirrorBtn, new LinearLayout.LayoutParams(0, dp(42), 0.9f));

        routerCard.addView(pingBtnRow, pbLp);
        col.addView(routerCard, rcLp);

        // 3. 极速加速开关面板
        LinearLayout switchCard = new LinearLayout(this);
        switchCard.setOrientation(LinearLayout.VERTICAL);
        switchCard.setBackground(Theme.card(this, 18f));
        switchCard.setPadding(dp(16), dp(14), dp(16), dp(10));
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scLp.topMargin = dp(14);

        switchCard.addView(Theme.text(this, "⚙ 内核加速与省流策略", 15f, Theme.TEXT_PRIMARY, true));

        switchCard.addView(settingSwitchRow(
                "遥测与广告请求防火墙",
                "在网络层直接阻断埋点、广告与慢速追踪脚本",
                TurboAccelerator.isBlockTrackers(this),
                on -> TurboAccelerator.setBlockTrackers(this, on)));

        switchCard.addView(settingSwitchRow(
                "静态核心包持久化秒开缓存",
                "本地缓存 abs.twimg.com 核心 JS/CSS，避免每次重下 8MB 脚本",
                TurboAccelerator.isBundleCacheEnabled(this),
                on -> TurboAccelerator.setBundleCacheEnabled(this, on)));

        switchCard.addView(settingSwitchRow(
                "图片极速缩略流 (name=small)",
                "自动将大图降采样为高清晰度轻量图，加载速度提升约 5 倍",
                TurboAccelerator.isFastThumbnails(this),
                on -> TurboAccelerator.setFastThumbnails(this, on)));

        switchCard.addView(settingSwitchRow(
                "纯文字无图极速模式",
                "Web 内核完全不加载图片，极致省流",
                TurboAccelerator.isNoImages(this),
                on -> {
                    TurboAccelerator.setNoImages(this, on);
                    if (web != null) {
                        web.getSettings().setLoadsImagesAutomatically(!on);
                        web.reload();
                    }
                }));

        switchCard.addView(settingSwitchRow(
                "界面去冗余净化样式",
                "自动隐藏「App 打开横幅」、「Premium 推销栏」与推广噪音",
                TurboAccelerator.isDomPurify(this),
                on -> TurboAccelerator.setDomPurify(this, on)));

        col.addView(switchCard, scLp);

        // 4. 分层存储管理与安全控制卡片
        LinearLayout maintCard = new LinearLayout(this);
        maintCard.setOrientation(LinearLayout.VERTICAL);
        maintCard.setBackground(Theme.card(this, 18f));
        maintCard.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams mcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mcLp.topMargin = dp(14);

        maintCard.addView(Theme.text(this, "🛡 智能分层瘦身与门禁安全", 15f, Theme.TEXT_PRIMARY, true));

        maintCard.addView(fullActionButton(
                "🧹 仅清理流媒体缓存（保留秒开加速包与登录态）",
                Theme.BG_ELEVATED, Theme.ACCENT, v -> {
                    long before = CacheCleaner.transientSize(this);
                    CacheCleaner.cleanTransientOnly(this);
                    Toast.makeText(this, "已释放流媒体缓存 " + CacheCleaner.format(before) + "，秒开包已保留",
                            Toast.LENGTH_SHORT).show();
                    rebuildControlCenterContent();
                }));

        maintCard.addView(fullActionButton(
                "🗑 深度清理全部缓存（仅保留账号 Cookie）",
                Theme.BG_ELEVATED, Theme.TEXT_SECONDARY, v -> {
                    long before = CacheCleaner.transientSize(this) + CacheCleaner.bundleSize(this);
                    if (web != null) web.clearCache(true);
                    CacheCleaner.deepCleanAll(this);
                    Toast.makeText(this, "已深度清理 " + CacheCleaner.format(before) + "，登录状态不受影响",
                            Toast.LENGTH_SHORT).show();
                    rebuildControlCenterContent();
                }));

        LinearLayout secRow = new LinearLayout(this);
        secRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams srLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srLp.topMargin = dp(10);

        Button chgPwd = new Button(this);
        chgPwd.setText("🔑 修改门禁口令");
        chgPwd.setAllCaps(false);
        chgPwd.setTextSize(13f);
        chgPwd.setTextColor(Theme.TEXT_PRIMARY);
        chgPwd.setBackground(Theme.rounded(this, Theme.BG_ELEVATED, 13f, Theme.BORDER, 1f));
        chgPwd.setOnClickListener(v -> {
            Intent i = new Intent(this, LockActivity.class);
            i.putExtra(LockActivity.EXTRA_FORCE_SET, true);
            startActivity(i);
        });
        secRow.addView(chgPwd, new LinearLayout.LayoutParams(0, dp(44), 1f));
        secRow.addView(space(8));

        Button lockBtn = new Button(this);
        lockBtn.setText("🔒 立即锁定应用");
        lockBtn.setAllCaps(false);
        lockBtn.setTextSize(13f);
        lockBtn.setTextColor(Theme.DANGER);
        lockBtn.setBackground(Theme.rounded(this, Theme.withAlpha(Theme.DANGER, 22), 13f,
                Theme.withAlpha(Theme.DANGER, 90), 1f));
        lockBtn.setOnClickListener(v -> lockNow());
        secRow.addView(lockBtn, new LinearLayout.LayoutParams(0, dp(44), 1f));

        maintCard.addView(secRow, srLp);
        col.addView(maintCard, mcLp);

        controlModule.addView(col);
    }

    private interface BoolConsumer {
        void accept(boolean value);
    }

    private View metricBentoCard(String label, String value, String sub, int accentColor) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(Theme.card(this, 16f));
        box.setPadding(dp(14), dp(13), dp(14), dp(13));

        box.addView(Theme.text(this, label, 12f, Theme.TEXT_SECONDARY, false));
        TextView valTv = Theme.text(this, value, 17f, accentColor, true);
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vLp.topMargin = dp(5);
        box.addView(valTv, vLp);

        TextView subTv = Theme.text(this, sub, 11f, Theme.TEXT_MUTED, false);
        subTv.setSingleLine(true);
        subTv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(4);
        box.addView(subTv, sLp);
        return box;
    }

    private View settingSwitchRow(String title, String desc, boolean checked, BoolConsumer onToggle) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(11), 0, dp(11));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setPadding(0, 0, dp(10), 0);
        textCol.addView(Theme.text(this, title, 14f, Theme.TEXT_PRIMARY, true));
        TextView sub = Theme.text(this, desc, 11.5f, Theme.TEXT_MUTED, false);
        textCol.addView(sub);
        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener((btn, isChecked) -> onToggle.accept(isChecked));
        row.addView(sw);
        return row;
    }

    private Button fullActionButton(String text, int bg, int textColor, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(13f);
        b.setTextColor(textColor);
        b.setBackground(Theme.rounded(this, bg, 13f, Theme.BORDER, 1f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        lp.topMargin = dp(10);
        b.setLayoutParams(lp);
        b.setOnClickListener(click);
        return b;
    }

    private void showCustomMirrorDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(14), dp(20), dp(6));

        final EditText input = new EditText(this);
        input.setHint("留空则自动优选内置节点，如 xcancel.com");
        input.setText(NodeRouter.getCustomMirrorHost(this));
        input.setSingleLine(true);
        box.addView(input);

        new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("配置自定义极速镜像域名")
                .setMessage("可填入自建或偏好的兼容 Nitter/XCancel 镜像域名（留空恢复智能自动优选）")
                .setView(box)
                .setPositiveButton("保存生效", (d, w) -> {
                    NodeRouter.setCustomMirrorHost(this, input.getText().toString());
                    rebuildControlCenterContent();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    // =========================================================================
    // 6. 生命周期与系统交互
    // =========================================================================

    private void lockNow() {
        Security.unlocked = false;
        Intent i = new Intent(this, LockActivity.class);
        i.putExtra(LockActivity.EXTRA_RELOCK, true);
        startActivity(i);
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

    @Override
    protected void onStart() {
        super.onStart();
        if (Security.needsLock(this)) {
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
        refreshTelemetryBadge();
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
        if (Security.unlocked) Security.leftAt = SystemClock.elapsedRealtime();
        // 退后台仅在流媒体缓存超阈值时裁剪流媒体, 永不误删静态 JS 秒开包!
        if (CacheCleaner.transientSize(this) > CacheCleaner.MEDIA_AUTO_TRIM_BYTES) {
            CacheCleaner.cleanTransientOnly(this);
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (customView != null) {
            hideCustomView();
        } else if ((activeTab == TAB_WEB_ENGINE || activeTab == TAB_MESSAGES)
                && web != null && web.canGoBack()) {
            web.goBack();
        } else if (activeTab != TAB_FAST_FEED) {
            switchTab(TAB_FAST_FEED);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            CookieManager.getInstance().flush();
            root.removeAllViews();
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    private FrameLayout.LayoutParams matchParent() {
        return new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private View space(float widthDp) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(widthDp), 1));
        return v;
    }

    private int dp(float v) {
        return Theme.dp(this, v);
    }
}
