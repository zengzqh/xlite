package com.litex.app;

import android.content.Context;

import java.io.File;

/**
 * 防止存储膨胀:
 *  - 每次进程启动时,清掉所有 WebView 的缓存目录(HTTP 缓存、Code Cache、GPU 缓存、ServiceWorker 缓存)
 *  - 只保留 Cookie 和登录状态(Cookies / Local Storage 不动),所以不会掉登录
 */
final class CacheCleaner {
    private CacheCleaner() {}

    /** WebView 数据目录(app_webview/Default)下可以安全删除的缓存子目录 */
    private static final String[] WEBVIEW_CACHE_DIRS = {
            "Default/Cache",
            "Default/Code Cache",
            "Default/GPUCache",
            "Default/DawnCache",
            "Default/Service Worker/CacheStorage",
            "Default/Service Worker/ScriptCache",
            "Default/blob_storage",
            "GrShaderCache",
            "ShaderCache",
    };

    /** 启动时彻底清理(此时 WebView 尚未创建,删除是安全的) */
    static void trimOnStart(Context c) {
        try {
            deleteContents(c.getCacheDir());
            File ext = c.getExternalCacheDir();
            if (ext != null) deleteContents(ext);
            File base = c.getDir("webview", Context.MODE_PRIVATE);
            for (String rel : WEBVIEW_CACHE_DIRS) {
                deleteContents(new File(base, rel));
            }
        } catch (Throwable ignored) {
        }
    }

    /** 当前缓存占用(字节) */
    static long size(Context c) {
        long total = 0;
        try {
            total += length(c.getCacheDir());
            File ext = c.getExternalCacheDir();
            if (ext != null) total += length(ext);
            File base = c.getDir("webview", Context.MODE_PRIVATE);
            for (String rel : WEBVIEW_CACHE_DIRS) {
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
