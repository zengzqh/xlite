package com.litex.app;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 全新 Obsidian Glass + Electric Cyan/Indigo 模块化视觉系统
 */
final class Theme {
    static final int BG_DEEP = 0xFF07090E;
    static final int BG_BAR = 0xFF0B0F19;
    static final int BG_SURFACE = 0xFF101522;
    static final int BG_ELEVATED = 0xFF171F30;
    static final int BG_CHIP_ACTIVE = 0x2638BDF8;

    static final int BORDER = 0xFF222D42;
    static final int BORDER_ACTIVE = 0xFF38BDF8;

    static final int ACCENT = 0xFF38BDF8;
    static final int ACCENT_INDIGO = 0xFF6366F1;
    static final int SUCCESS = 0xFF10B981;
    static final int WARN = 0xFFF59E0B;
    static final int DANGER = 0xFFF43F5E;

    static final int TEXT_PRIMARY = 0xFFF1F5F9;
    static final int TEXT_SECONDARY = 0xFF94A3B8;
    static final int TEXT_MUTED = 0xFF64748B;

    private Theme() {}

    static int dp(Context c, float v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable card(Context c, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(BG_SURFACE);
        g.setCornerRadius(dp(c, radiusDp));
        g.setStroke(dp(c, 1), BORDER);
        return g;
    }

    static GradientDrawable rounded(Context c, int fill, float radiusDp, int strokeColor, float strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        if (strokeColor != 0 && strokeDp > 0) {
            g.setStroke(Math.max(1, dp(c, strokeDp)), strokeColor);
        }
        return g;
    }

    static GradientDrawable accentGradient(Context c, float radiusDp) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF0EA5E9, 0xFF6366F1});
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    static GradientDrawable subtleHeroCard(Context c, float radiusDp) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF111A2E, 0xFF0D1322});
        g.setCornerRadius(dp(c, radiusDp));
        g.setStroke(dp(c, 1), 0xFF293B5C);
        return g;
    }

    static TextView text(Context c, String str, float sp, int color, boolean bold) {
        TextView tv = new TextView(c);
        tv.setText(str);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    static TextView pill(Context c, String label, int textColor, int bgColor, int borderColor) {
        TextView tv = text(c, label, 11.5f, textColor, true);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(c, 10), dp(c, 4), dp(c, 10), dp(c, 4));
        tv.setBackground(rounded(c, bgColor, 999f, borderColor, borderColor == 0 ? 0 : 1f));
        return tv;
    }

    static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(BORDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 1));
        return v;
    }

    static int avatarColor(String seed) {
        int[] palette = {
                0xFF0EA5E9, 0xFF6366F1, 0xFF10B981,
                0xFFF59E0B, 0xFFEC4899, 0xFF8B5CF6
        };
        int h = seed == null ? 0 : Math.abs(seed.hashCode());
        return palette[h % palette.length];
    }

    static int withAlpha(int rgb, int alpha) {
        return Color.argb(alpha, Color.red(rgb), Color.green(rgb), Color.blue(rgb));
    }
}
