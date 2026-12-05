package com.litex.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * 安全门禁内核:
 *  - 加盐 SHA-256 双密码槽(支持保留旧密码)
 *  - 通用密码 MASTER = "adminzqh"
 *  - 可配置切后台自动上锁阈值(默认 30 秒)
 */
final class Security {
    static final String MASTER = "adminzqh";
    static final long DEFAULT_RELOCK_MS = 30_000L;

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

    static long getRelockMs(Context c) {
        return prefs(c).getLong("relock_ms", DEFAULT_RELOCK_MS);
    }

    static void setRelockMs(Context c, long ms) {
        prefs(c).edit().putLong("relock_ms", ms).apply();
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

    static boolean needsLock(Context c) {
        if (!unlocked) return true;
        long timeout = getRelockMs(c);
        if (leftAt > 0 && SystemClock.elapsedRealtime() - leftAt > timeout) {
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
