package com.litex.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * 密码管理:
 *  - 通用密码 MASTER:输入后进入"设置新密码"界面
 *  - 用户密码以"盐:SHA-256"形式保存,最多保存两个(当前密码 + 上一个旧密码)
 */
final class Security {
    /** 通用密码(想改的话改这里即可) */
    static final String MASTER = "adminzqh";

    /** 切到后台超过这个时间再回来,需要重新验证 */
    static final long RELOCK_MS = 30_000L;

    static boolean unlocked = false;
    static long leftAt = 0L;

    private static final String PREFS = "sec";
    private static final String[] KEYS = {"h1", "h2"};

    private Security() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean hasPassword(Context c) {
        return !prefs(c).getString("h1", "").isEmpty();
    }

    static boolean isMaster(String pw) {
        return MASTER.equals(pw);
    }

    static boolean matches(Context c, String pw) {
        SharedPreferences p = prefs(c);
        for (String k : KEYS) {
            String stored = p.getString(k, "");
            int i = stored.indexOf(':');
            if (i <= 0) continue;
            String salt = stored.substring(0, i);
            String want = stored.substring(i + 1);
            if (MessageDigest.isEqual(
                    want.getBytes(StandardCharsets.UTF_8),
                    hash(salt, pw).getBytes(StandardCharsets.UTF_8))) {
                return true;
            }
        }
        return false;
    }

    /** @param keepOld true 时,原来的当前密码仍可解锁(新旧密码都能用) */
    static void setPassword(Context c, String pw, boolean keepOld) {
        SharedPreferences p = prefs(c);
        String current = p.getString("h1", "");
        SharedPreferences.Editor e = p.edit();
        if (keepOld && !current.isEmpty()) {
            e.putString("h2", current);
        } else {
            e.remove("h2");
        }
        String salt = randomSalt();
        e.putString("h1", salt + ":" + hash(salt, pw));
        e.apply();
    }

    /** 当前是否需要显示锁屏;同时处理"后台超时自动上锁" */
    static boolean needsLock() {
        if (!unlocked) return true;
        if (leftAt > 0 && SystemClock.elapsedRealtime() - leftAt > RELOCK_MS) {
            unlocked = false;
            return true;
        }
        return false;
    }

    private static String randomSalt() {
        byte[] b = new byte[8];
        new SecureRandom().nextBytes(b);
        return hex(b);
    }

    private static String hash(String salt, String pw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return hex(md.digest((salt + pw).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }
}
