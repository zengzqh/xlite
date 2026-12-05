package com.litex.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.CycleInterpolator;
import android.view.animation.TranslateAnimation;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 全新模块化门禁界面 (Cyber Vault Lock Module):
 *  - 锁屏期间后台并发测速预热节点, 解锁即秒开
 *  - 支持一键显隐密码 + 快捷单手数字键盘(也支持字母通用密码 adminzqh)
 *  - 双密码槽设计: 可勾选保留旧密码
 */
public class LockActivity extends Activity {
    static final String EXTRA_RELOCK = "relock";
    static final String EXTRA_FORCE_SET = "force_set";

    private boolean relock;
    private boolean inSetScreen;
    private TextView prewarmBadge;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        relock = getIntent().getBooleanExtra(EXTRA_RELOCK, false);
        boolean forceSet = getIntent().getBooleanExtra(EXTRA_FORCE_SET, false);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(Theme.BG_DEEP);
        getWindow().setNavigationBarColor(Theme.BG_DEEP);

        if (forceSet || !Security.hasPassword(this)) {
            showSet();
        } else {
            showUnlock();
        }

        // 锁屏同时在后台并发测速优选最快节点
        NodeRouter.benchmarkAsync(this, (results, bestHost, bestRtt) -> {
            if (isFinishing() || prewarmBadge == null) return;
            if (bestRtt > 0) {
                prewarmBadge.setText("⚡ 极速通道已就绪 · " + bestRtt + " ms");
                prewarmBadge.setTextColor(Theme.SUCCESS);
                prewarmBadge.setBackground(Theme.rounded(
                        this, Theme.withAlpha(Theme.SUCCESS, 28), 999f,
                        Theme.withAlpha(Theme.SUCCESS, 90), 1f));
            } else {
                prewarmBadge.setText("⚡ 本地加速缓存已就绪");
            }
        });
    }

    private void showUnlock() {
        inSetScreen = false;
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        LinearLayout outer = newPageContainer();

        // 顶部实时预热胶囊
        prewarmBadge = Theme.pill(this,
                NodeRouter.getLastBestRttMs() > 0
                        ? "⚡ 极速通道已就绪 · " + NodeRouter.getLastBestRttMs() + " ms"
                        : "⚡ 极速引擎后台预热中…",
                Theme.ACCENT,
                Theme.withAlpha(Theme.ACCENT, 26),
                Theme.withAlpha(Theme.ACCENT, 80));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.gravity = Gravity.CENTER_HORIZONTAL;
        badgeLp.bottomMargin = dp(18);
        outer.addView(prewarmBadge, badgeLp);

        // 核心门禁 Bento 卡片
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(Theme.subtleHeroCard(this, 24f));
        card.setPadding(dp(22), dp(26), dp(22), dp(24));

        addBrandHeader(card, "Lite X · Pulse", "输入安全口令解锁极速双擎");

        // 密码输入胶囊(带显隐切换按钮)
        final boolean[] visible = {false};
        LinearLayout inputBox = new LinearLayout(this);
        inputBox.setOrientation(LinearLayout.HORIZONTAL);
        inputBox.setGravity(Gravity.CENTER_VERTICAL);
        inputBox.setBackground(Theme.rounded(this, Theme.BG_DEEP, 16f, Theme.BORDER, 1.2f));
        inputBox.setPadding(dp(16), 0, dp(10), 0);

        final EditText et = new EditText(this);
        et.setHint("输入密码或口令");
        et.setHintTextColor(Theme.TEXT_MUTED);
        et.setTextColor(Theme.TEXT_PRIMARY);
        et.setTextSize(16);
        et.setSingleLine(true);
        et.setBackgroundColor(Color.TRANSPARENT);
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        et.setImeOptions(EditorInfo.IME_ACTION_DONE);
        inputBox.addView(et, new LinearLayout.LayoutParams(0, dp(50), 1f));

        final TextView eyeBtn = Theme.text(this, "显示", 12.5f, Theme.ACCENT, true);
        eyeBtn.setPadding(dp(10), dp(8), dp(10), dp(8));
        eyeBtn.setOnClickListener(v -> {
            visible[0] = !visible[0];
            et.setTransformationMethod(visible[0]
                    ? HideReturnsTransformationMethod.getInstance()
                    : PasswordTransformationMethod.getInstance());
            et.setSelection(et.getText().length());
            eyeBtn.setText(visible[0] ? "隐藏" : "显示");
        });
        inputBox.addView(eyeBtn);

        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inLp.topMargin = dp(22);
        card.addView(inputBox, inLp);

        final TextView err = Theme.text(this, "", 12.5f, Theme.DANGER, true);
        err.setGravity(Gravity.CENTER);
        err.setVisibility(View.GONE);
        LinearLayout.LayoutParams errLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        errLp.topMargin = dp(10);
        card.addView(err, errLp);

        final Button unlockBtn = gradientButton("立即解锁进入");
        LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        btnLp.topMargin = dp(16);
        card.addView(unlockBtn, btnLp);

        // 单手快捷数字键盘模块 (点击数字直接输入, 点输入框也可唤起完整字母键盘)
        TextView padHint = Theme.text(this, "快捷数字键 · 点击上方输入框可切换完整字母键盘",
                11f, Theme.TEXT_MUTED, false);
        padHint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams phLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        phLp.topMargin = dp(18);
        card.addView(padHint, phLp);

        card.addView(buildPinGrid(et, err), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        unlockBtn.setOnClickListener(v -> {
            String pw = et.getText().toString();
            if (pw.isEmpty()) return;
            if (Security.isMaster(pw)) {
                showSet();
            } else if (Security.matches(this, pw)) {
                success();
            } else {
                err.setText("口令验证未通过，请重试");
                err.setVisibility(View.VISIBLE);
                et.setText("");
                shake(inputBox);
            }
        });
        et.setOnEditorActionListener((tv, actionId, ev) -> {
            unlockBtn.performClick();
            return true;
        });

        outer.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView foot = Theme.text(this, "忘记密码？在输入框输入通用管理口令即可重设",
                12f, Theme.TEXT_MUTED, false);
        foot.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fLp.topMargin = dp(16);
        outer.addView(foot, fLp);

        mountScroll(outer);
    }

    private View buildPinGrid(EditText target, TextView errView) {
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(3);
        grid.setPadding(0, dp(10), 0, 0);

        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "清空", "0", "⌫"};
        for (String key : keys) {
            TextView cell = Theme.text(this, key, "清空".equals(key) ? 13f : 17f,
                    ("清空".equals(key) || "⌫".equals(key)) ? Theme.TEXT_SECONDARY : Theme.TEXT_PRIMARY,
                    true);
            cell.setGravity(Gravity.CENTER);
            cell.setBackground(Theme.rounded(this, Theme.BG_ELEVATED, 14f, Theme.BORDER, 1f));

            GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
            gp.width = 0;
            gp.height = dp(44);
            gp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            gp.setMargins(dp(4), dp(4), dp(4), dp(4));
            cell.setLayoutParams(gp);

            cell.setOnClickListener(v -> {
                errView.setVisibility(View.GONE);
                String cur = target.getText().toString();
                if ("清空".equals(key)) {
                    target.setText("");
                } else if ("⌫".equals(key)) {
                    if (!cur.isEmpty()) {
                        target.setText(cur.substring(0, cur.length() - 1));
                        target.setSelection(target.getText().length());
                    }
                } else {
                    target.append(key);
                }
            });
            grid.addView(cell);
        }
        return grid;
    }

    private void showSet() {
        inSetScreen = true;
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

        final boolean hasOld = Security.hasPassword(this);
        LinearLayout outer = newPageContainer();

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(Theme.subtleHeroCard(this, 24f));
        card.setPadding(dp(22), dp(26), dp(22), dp(24));

        addBrandHeader(card,
                hasOld ? "重设安全口令" : "初始化安全门禁",
                "设置至少 4 位数字或字符口令（支持数字快捷解锁）");

        final EditText p1 = styledInput("输入新密码（至少 4 位）");
        LinearLayout.LayoutParams p1Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        p1Lp.topMargin = dp(22);
        card.addView(p1, p1Lp);

        final EditText p2 = styledInput("再次确认新密码");
        LinearLayout.LayoutParams p2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        p2Lp.topMargin = dp(12);
        card.addView(p2, p2Lp);

        final CheckBox keep = new CheckBox(this);
        keep.setText("保留上一个旧密码（新旧口令均可解锁）");
        keep.setTextColor(Theme.TEXT_SECONDARY);
        keep.setTextSize(13.5f);
        keep.setChecked(true);
        if (hasOld) {
            LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            kp.topMargin = dp(14);
            card.addView(keep, kp);
        }

        final TextView err = Theme.text(this, "", 12.5f, Theme.DANGER, true);
        err.setGravity(Gravity.CENTER);
        err.setVisibility(View.GONE);
        LinearLayout.LayoutParams errLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        errLp.topMargin = dp(10);
        card.addView(err, errLp);

        final Button saveBtn = gradientButton("保存口令并启用极速引擎");
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        sbLp.topMargin = dp(18);
        card.addView(saveBtn, sbLp);

        if (hasOld) {
            Button backBtn = secondaryButton("返回解锁界面");
            LinearLayout.LayoutParams bkLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
            bkLp.topMargin = dp(10);
            card.addView(backBtn, bkLp);
            backBtn.setOnClickListener(v -> {
                if (getIntent().getBooleanExtra(EXTRA_FORCE_SET, false)) {
                    finish();
                } else {
                    showUnlock();
                }
            });
        }

        saveBtn.setOnClickListener(v -> {
            String a = p1.getText().toString();
            String b = p2.getText().toString();
            String msg = null;
            if (a.length() < 4) msg = "口令长度至少需要 4 位";
            else if (!a.equals(b)) msg = "两次输入的口令不一致";
            else if (Security.isMaster(a)) msg = "不能将通用管理口令设为日常密码";
            if (msg != null) {
                err.setText(msg);
                err.setVisibility(View.VISIBLE);
                shake(card);
                return;
            }
            Security.setPassword(this, a, hasOld && keep.isChecked());
            success();
        });
        p2.setOnEditorActionListener((tv, actionId, ev) -> {
            saveBtn.performClick();
            return true;
        });

        outer.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        mountScroll(outer);
        p1.requestFocus();
    }

    private void success() {
        Security.unlocked = true;
        Security.leftAt = 0;
        boolean forceSet = getIntent().getBooleanExtra(EXTRA_FORCE_SET, false);
        if (!relock && !forceSet) {
            startActivity(new Intent(this, MainActivity.class));
        }
        finish();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (getIntent().getBooleanExtra(EXTRA_FORCE_SET, false)) {
            finish();
        } else if (inSetScreen && Security.hasPassword(this)) {
            showUnlock();
        } else {
            finishAffinity();
        }
    }

    private LinearLayout newPageContainer() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dp(22), dp(32), dp(22), dp(32));
        return col;
    }

    private void addBrandHeader(LinearLayout parent, String title, String subtitle) {
        TextView emblem = Theme.text(this, "⚡X", 24f, Color.WHITE, true);
        emblem.setGravity(Gravity.CENTER);
        emblem.setBackground(Theme.accentGradient(this, 22f));
        LinearLayout.LayoutParams eLp = new LinearLayout.LayoutParams(dp(68), dp(68));
        eLp.gravity = Gravity.CENTER_HORIZONTAL;
        parent.addView(emblem, eLp);

        TextView t = Theme.text(this, title, 22f, Theme.TEXT_PRIMARY, true);
        t.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.topMargin = dp(16);
        parent.addView(t, tLp);

        TextView sub = Theme.text(this, subtitle, 13f, Theme.TEXT_SECONDARY, false);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = dp(6);
        parent.addView(sub, sLp);
    }

    private EditText styledInput(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(Theme.TEXT_MUTED);
        e.setTextColor(Theme.TEXT_PRIMARY);
        e.setTextSize(15.5f);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setPadding(dp(16), 0, dp(16), 0);
        e.setBackground(Theme.rounded(this, Theme.BG_DEEP, 15f, Theme.BORDER, 1.2f));
        return e;
    }

    private Button gradientButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(15.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setStateListAnimator(null);
        b.setBackground(Theme.accentGradient(this, 16f));
        return b;
    }

    private Button secondaryButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Theme.TEXT_SECONDARY);
        b.setTextSize(14.5f);
        b.setStateListAnimator(null);
        b.setBackground(Theme.rounded(this, Theme.BG_ELEVATED, 15f, Theme.BORDER, 1f));
        return b;
    }

    private void mountScroll(LinearLayout content) {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(Theme.BG_DEEP);
        sv.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(sv);
    }

    private void shake(View v) {
        TranslateAnimation a = new TranslateAnimation(0, dp(9), 0, 0);
        a.setDuration(300);
        a.setInterpolator(new CycleInterpolator(3));
        v.startAnimation(a);
    }

    private int dp(float v) {
        return Theme.dp(this, v);
    }
}
