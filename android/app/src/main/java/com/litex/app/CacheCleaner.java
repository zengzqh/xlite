package com.litex.app;

import android.content.Context;

import java.io.File;
import java.util.Arrays;

/**
 * 智能分层存储引擎 (修复 v1.0 每次启动清空全部 JS/CodeCache 导致冷启动巨慢的问题):
 *  1. 【保留层】本地 Turbo 静态包缓存 (turbo_bundles, 仅存 abs.twimg.com 核心 JS/CSS, 上限 24MB LRU)
 *     与 V8 编译字节码缓存 (Code Cache), 让二次打开秒加载!
 *  2. 【清理层】流媒体图片/视频临时缓存 (HTTP Cache 超限部分、GPU/Blob/Shader 垃圾), 超过阈值自动裁剪
 *  3. 【持久层】Cookies / LocalStorage 永不误删, 登录态持久稳定
 */
final class CacheCleaner {
    static final long MEDIA_AUTO_TRIM_BYTES = 45L * 1024 * 1024;
    static final long BUNDLE_MAX_BYTES = 24L * 1024 * 1024;

    private static final String[] TRANSIENT_MEDIA_DIRS = {
            "Default/Cache",
            "Default/GPUCache",
            "Default/DawnCache",
            "Default/blob_storage",
            "GrShaderCache",
            "ShaderCache",
    };

    private static final String[] DEEP_EXTRA_DIRS = {
            "Default/Code Cache",
            "Default/Service Worker/CacheStorage",
            "Default/Service Worker/ScriptCache",
    };

    private CacheCleaner() {}

    static File turboBundleDir(Context c) {
        File dir = new File(c.getFilesDir(), "turbo_bundles");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    /** 启动时仅在媒体缓存超限时回收临时媒体文件, 保留静态 JS 加速包与 V8 编译缓存 */
    static void smartTrimOnStart(Context c) {
        try {
            if (transientSize(c) > MEDIA_AUTO_TRIM_BYTES) {
                cleanTransientOnly(c);
            }
            trimBundleDirLru(turboBundleDir(c), BUNDLE_MAX_BYTES);
        } catch (Throwable ignored) {
        }
    }

    /** 仅清媒体与临时缓存(保留秒开加速包与登录态) */
    static void cleanTransientOnly(Context c) {
        try {
            deleteContents(c.getCacheDir());
            File ext = c.getExternalCacheDir();
            if (ext != null) deleteContents(ext);
            File base = c.getDir("webview", Context.MODE_PRIVATE);
            for (String rel : TRANSIENT_MEDIA_DIRS) {
                deleteContents(new File(base, rel));
            }
        } catch (Throwable ignored) {
        }
    }

    /** 深度清理(包含加速包与 Code Cache, 仍保留 Cookie 登录态) */
    static void deepCleanAll(Context c) {
        cleanTransientOnly(c);
        try {
            File base = c.getDir("webview", Context.MODE_PRIVATE);
            for (String rel : DEEP_EXTRA_DIRS) {
                deleteContents(new File(base, rel));
            }
            deleteContents(turboBundleDir(c));
        } catch (Throwable ignored) {
        }
    }

    static long transientSize(Context c) {
        long total = 0;
        try {
            total += length(c.getCacheDir());
            File ext = c.getExternalCacheDir();
            if (ext != null) total += length(ext);
            File base = c.getDir("webview", Context.MODE_PRIVATE);
            for (String rel : TRANSIENT_MEDIA_DIRS) {
                total += length(new File(base, rel));
            }
        } catch (Throwable ignored) {
        }
        return total;
    }

    static long bundleSize(Context c) {
        try {
            return length(turboBundleDir(c));
        } catch (Throwable ignored) {
            return 0;
        }
    }

    static int bundleCount(Context c) {
        File[] files = turboBundleDir(c).listFiles();
        if (files == null) return 0;
        int count = 0;
        for (File f : files) {
            if (f.isFile() && f.getName().endsWith(".bin")) count++;
        }
        return count;
    }

    static void trimBundleDirLru(File dir, long maxBytes) {
        File[] files = dir.listFiles();
        if (files == null) return;
        long total = 0;
        for (File f : files) total += f.length();
        if (total <= maxBytes) return;
        Arrays.sort(files, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        for (File f : files) {
            if (total <= maxBytes * 3 / 4) break;
            long len = f.length();
            if (f.delete()) total -= len;
        }
    }

    static String format(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(java.util.Locale.US, "%.0f KB", bytes / 1024.0);
        return String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0);
    }

    private static long length(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long n = 0;
        File[] kids = f.listFiles();
        if (kids != null) for (File k : kids) n += length(k);
        return n;
    }

    private static void deleteContents(File dir) {
        if (dir == null || !dir.exists()) return;
        File[] kids = dir.listFiles();
        if (kids == null) return;
        for (File k : kids) deleteRecursive(k);
    }

    private static void deleteRecursive(File f) {
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) deleteRecursive(k);
        }
        //noinspection ResultOfMethodCallIgnored
        f.delete();
    }
}
