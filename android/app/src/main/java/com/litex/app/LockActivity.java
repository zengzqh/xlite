package com.litex.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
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
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 启动密码界面:
 *  - 输入已设置的密码 -> 进入应用
 *  - 输入通用密码     -> 进入"设置新密码"界面
 *  - 首次使用(还没有密码) -> 直接设置密码
 */
public class LockActivity extends Activity {
    static final String EXTRA_RELOCK = "relock";

    private static final int BG = 0xFF000000;
    private static final int CARD = 0xFF16181C;
    private static final int LINE = 0xFF2F3336;
    private static final int BLUE = 0xFF1D9BF0;
    private static final int MUTED = 0xFF71767B;
    private static final int RED = 0xFFF4212E;

    private boolean relock;
    private boolean inSetScreen;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        relock = getIntent().getBooleanExtra(EXTRA_RELOCK, false);
        // 密码页不允许截屏,也不会出现在最近任务缩略图里
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        if (Security.hasPassword(this)) showUnlock();
        else showSet();
    }

    // ---------------------------------------------------------------- 解锁界面

    private void showUnlock() {
        inSetScreen = false;
        LinearLayout col = newColumn();
        addHeader(col, "Lite X", "输入密码以继续");

        final EditText et = field("密码");
        add(col, et, 54, 32);

        final TextView err = label("", 13, RED, false);
        err.setVisibility(View.GONE);
        add(col, err, ViewGroup.LayoutParams.WRAP_CONTENT, 12);

        final Button go = primaryButton("解锁");
        add(col, go, 54, 20);

        TextView hint = label("忘记密码?输入通用密码可重新设置", 12, MUTED, false);
        add(col, hint, ViewGroup.LayoutParams.WRAP_CONTENT, 28);

        go.setOnClickListener(v -> {
            String pw = et.getText().toString();
            if (pw.isEmpty()) return;
            if (Security.isMaster(pw)) {
                showSet();
            } else if (Security.matches(this, pw)) {
                success();
            } else {
                err.setText("密码错误,请重试");
                err.setVisibility(View.VISIBLE);
                et.setText("");
                shake(et);
            }
        });
        et.setOnEditorActionListener((tv, actionId, ev) -> {
            go.performClick();
            return true;
        });

        show(col);
        et.requestFocus();
    }

    // ---------------------------------------------------------------- 设置密码界面

    private void showSet() {
        inSetScreen = true;
        final boolean hasOld = Security.hasPassword(this);

        LinearLayout col = newColumn();
        addHeader(col, hasOld ? "设置新密码" : "首次使用,请设置密码",
                "至少 4 位字符,以后每次打开应用都需要输入");

        final EditText p1 = field("新密码");
        add(col, p1, 54, 28);
        final EditText p2 = field("再次输入新密码");
        p2.setImeOptions(EditorInfo.IME_ACTION_DONE);
        add(col, p2, 54, 12);

        final CheckBox keep = new CheckBox(this);
        keep.setText("保留旧密码(新旧密码都可以解锁)");
        keep.setTextColor(0xFFE7E9EA);
        keep.setTextSize(14);
        keep.setChecked(true);
        if (hasOld) add(col, keep, ViewGroup.LayoutParams.WRAP_CONTENT, 14);

        final TextView err = label("", 13, RED, false);
        err.setVisibility(View.GONE);
        add(col, err, ViewGroup.LayoutParams.WRAP_CONTENT, 10);

        final Button save = primaryButton("保存并进入");
        add(col, save, 54, 18);

        if (hasOld) {
            Button back = ghostButton("返回");
            add(col, back, 48, 10);
            back.setOnClickListener(v -> showUnlock());
        }

        save.setOnClickListener(v -> {
            String a = p1.getText().toString();
            String b = p2.getText().toString();
            String msg = null;
            if (a.length() < 4) msg = "密码至少需要 4 位";
            else if (!a.equals(b)) msg = "两次输入不一致";
            else if (Security.isMaster(a)) msg = "不能使用通用密码作为新密码";
            if (msg != null) {
                err.setText(msg);
                err.setVisibility(View.VISIBLE);
                shake(err);
                return;
            }
            Security.setPassword(this, a, hasOld && keep.isChecked());
            success();
        });
        p2.setOnEditorActionListener((tv, actionId, ev) -> {
            save.performClick();
            return true;
        });

        show(col);
        p1.requestFocus();
    }

    // ---------------------------------------------------------------- 流程

    private void success() {
        Security.unlocked = true;
        Security.leftAt = 0;
        if (!relock) {
            startActivity(new Intent(this, MainActivity.class));
        }
        finish();
    }

    @Override
    public void onBackPressed() {
        if (inSetScreen && Security.hasPassword(this)) {
            showUnlock();
        } else {
            finishAffinity();
        }
    }

    // ---------------------------------------------------------------- UI 工具

    private void show(LinearLayout col) {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.setBackgroundColor(BG);
        sv.addView(col, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(sv);
    }

    private LinearLayout newColumn() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
        col.setPadding(dp(32), dp(40), dp(32), dp(40));
        return col;
    }

    private void addHeader(LinearLayout col, String title, String sub) {
        TextView logo = label("X", 34, Color.WHITE, true);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(CARD);
        g.setStroke(dp(2), BLUE);
        logo.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(84), dp(84));
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(logo, lp);

        add(col, label(title, 26, Color.WHITE, true), ViewGroup.LayoutParams.WRAP_CONTENT, 24);
        add(col, label(sub, 14, MUTED, false), ViewGroup.LayoutParams.WRAP_CONTENT, 8);
    }

    private void add(LinearLayout col, View v, int heightDp, int topDp) {
        int h = heightDp > 0 ? dp(heightDp) : heightDp;
        LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h);
        lp.topMargin = dp(topDp);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(v, lp);
    }

    private TextView label(String t, int sp, int color, boolean bold) {
        TextView tv = new TextView(this);
        tv.setText(t);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        tv.setGravity(Gravity.CENTER);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(MUTED);
        e.setTextColor(Color.WHITE);
        e.setTextSize(16);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setPadding(dp(18), 0, dp(18), 0);
        e.setBackground(rounded(CARD, 14, LINE));
        return e;
    }

    private Button primaryButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setStateListAnimator(null);
        b.setBackground(rounded(BLUE, 27, 0));
        return b;
    }

    private Button ghostButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(0xFFE7E9EA);
        b.setTextSize(15);
        b.setStateListAnimator(null);
        b.setBackground(rounded(Color.TRANSPARENT, 24, LINE));
        return b;
    }

    private GradientDrawable rounded(int color, int radiusDp, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        return g;
    }

    private void shake(View v) {
        TranslateAnimation a = new TranslateAnimation(0, dp(10), 0, 0);
        a.setDuration(320);
        a.setInterpolator(new CycleInterpolator(3));
        v.startAnimation(a);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
