package com.litex.app;

import android.content.Context;

import java.io.File;
import java.util.Arrays;

/**
 * 智能分层缓存管理(兼顾“不膨胀”与“秒开极速”):
 *  - 保留 V8 Code Cache、ServiceWorker 脚本与本地静态核心包(turbo_bundles, 上限 32MB LRU),避免每次重下 8MB JS
 *  - 仅当图片/视频流媒体临时缓存超过 60MB 时自动清理,登录态(Cookie / LocalStorage)永久保留
 */
final class CacheCleaner {
    static final long MEDIA_LIMIT_BYTES = 60L * 1024 * 1024;
    private static final long BUNDLE_LIMIT_BYTES = 32L * 1024 * 1024;

    /** 仅包含可安全回收的图片/流媒体临时缓存目录,不碰 Code Cache 与登录态 */
    private static final String[] MEDIA_CACHE_DIRS = {
            "Default/Cache",
            "Default/GPUCache",
            "Default/DawnCache",
            "Default/blob_storage",
            "GrShaderCache",
            "ShaderCache",
    };

    private CacheCleaner() {}

    static File bundleDir(Context c) {
        File dir = new File(c.getFilesDir(), "turbo_bundles");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return dir;
    }

    static void smartTrim(Context c) {
        try {
            if (size(c) > MEDIA_LIMIT_BYTES) {
                cleanMediaCache(c);
            }
            trimLru(bundleDir(c), BUNDLE_LIMIT_BYTES);
        } catch (Throwable ignored) {
        }
    }

    static void cleanMediaCache(Context c) {
        try {
            deleteContents(c.getCacheDir());
            File ext = c.getExternalCacheDir();
            if (ext != null) deleteContents(ext);
            File base = c.getDir("webview", Context.MODE_PRIVATE);
            for (String rel : MEDIA_CACHE_DIRS) {
                deleteContents(new File(base, rel));
            }
        } catch (Throwable ignored) {
        }
    }

    static long size(Context c) {
        long total = 0;
        try {
            total += length(c.getCacheDir());
            File ext = c.getExternalCacheDir();
            if (ext != null) total += length(ext);
            File base = c.getDir("webview", Context.MODE_PRIVATE);
            for (String rel : MEDIA_CACHE_DIRS) {
                total += length(new File(base, rel));
            }
        } catch (Throwable ignored) {
        }
        return total;
    }

    static String format(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(java.util.Locale.US, "%.0f KB", bytes / 1024.0);
        return String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0);
    }

    private static void trimLru(File dir, long maxBytes) {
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
