package com.litex.app;

import android.content.Context;
import android.net.Uri;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;

/**
 * 透明无感网络加速器(100% 保留 x.com 原生界面):
 *  1. 零延迟拦截埋点、遥测、广告竞价等拖慢并发队列的后台请求(直接秒返 204)
 *  2. abs.twimg.com 核心不可变静态包(.js/.css/.woff2)本地闪存直出:
 *     - 已缓存时 <1ms 本地磁盘直读返回,彻底省去网络下载
 *     - 首次未缓存时直接放行给 Chromium 原生 HTTP/3 QUIC 极速流式下载,同时后台异步落盘供后续秒开
 *  3. 注入预连接提示以加速后续接口与图片加载,不改动任何原生视觉结构
 */
final class TurboAccelerator {
    private static final Set<String> IN_FLIGHT =
            Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());

    private static final String[] BLOCKED_HOSTS = {
            "analytics.twitter.com",
            "ads-twitter.com",
            "ads-api.twitter.com",
            "static.ads-twitter.com",
            "scribe.twitter.com",
            "branch.io",
            "app.link",
            "google-analytics.com",
            "googletagmanager.com",
            "doubleclick.net",
            "sentry.io",
    };

    private static final String[] BLOCKED_PATHS = {
            "/i/jot",
            "/1.1/jot/",
            "/client_event.json",
            "/ces/p2",
            "/i/api/1.1/branch/",
            "/i/adsct",
            "/adsct",
    };

    private static final String PRECONNECT_JS =
            "(function(){"
            + "if(window.__lxPre)return;window.__lxPre=1;"
            + "['https://api.x.com','https://pbs.twimg.com','https://abs.twimg.com','https://video.twimg.com']"
            + ".forEach(function(u){"
            + "  var l=document.createElement('link');"
            + "  l.rel='preconnect';l.href=u;l.crossOrigin='anonymous';"
            + "  (document.head||document.documentElement).appendChild(l);"
            + "});"
            + "})();";

    private TurboAccelerator() {}

    static WebResourceResponse intercept(Context c, WebResourceRequest req) {
        if (req == null) return null;
        Uri uri = req.getUrl();
        if (uri == null) return null;
        String host = uri.getHost();
        if (host == null) return null;
        String hostLower = host.toLowerCase(Locale.US);
        String path = uri.getPath();

        // 1. 阻断无关遥测与广告追踪慢请求,释放并发连接槽位给时间线与图片
        for (String bh : BLOCKED_HOSTS) {
            if (hostLower.equals(bh) || hostLower.endsWith("." + bh)) {
                return empty204();
            }
        }
        if (path != null) {
            String pathLower = path.toLowerCase(Locale.US);
            for (String bp : BLOCKED_PATHS) {
                if (pathLower.contains(bp)) {
                    return empty204();
                }
            }
        }

        // 2. abs.twimg.com 核心静态资源本地极速缓存
        if ("GET".equalsIgnoreCase(req.getMethod())
                && hostLower.equals("abs.twimg.com")
                && path != null) {
            String mime = staticMime(path);
            if (mime != null) {
                String fullUrl = uri.toString();
                File file = new File(CacheCleaner.bundleDir(c), keyOf(fullUrl));
                if (file.exists() && file.length() > 0) {
                    try {
                        Map<String, String> headers = new HashMap<>();
                        headers.put("Access-Control-Allow-Origin", "*");
                        headers.put("Cache-Control", "public, max-age=31536000, immutable");
                        //noinspection ResultOfMethodCallIgnored
                        file.setLastModified(System.currentTimeMillis());
                        return new WebResourceResponse(
                                mime, "UTF-8", 200, "OK", headers, new FileInputStream(file));
                    } catch (Throwable ignored) {
                    }
                } else {
                    // 首次未命中:不阻塞 Chromium HTTP/3 流式加载,仅在后台异步镜像落盘
                    warmBundleInBackground(c.getApplicationContext(), fullUrl, file);
                }
            }
        }

        return null;
    }

    static void injectPreconnect(WebView web) {
        if (web == null) return;
        try {
            web.evaluateJavascript(PRECONNECT_JS, null);
        } catch (Throwable ignored) {
        }
    }

    private static void warmBundleInBackground(Context app, String urlStr, File target) {
        if (!IN_FLIGHT.add(urlStr)) return;
        FastNetwork.POOL.execute(() -> {
            HttpURLConnection conn = null;
            try {
                if (target.exists() && target.length() > 0) return;
                conn = (HttpURLConnection) new URL(urlStr).openConnection();
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(10000);
                conn.setRequestProperty("Accept-Encoding", "gzip");
                if (conn.getResponseCode() != 200) return;

                InputStream in = conn.getInputStream();
                String enc = conn.getContentEncoding();
                if (enc != null && enc.toLowerCase(Locale.US).contains("gzip")) {
                    in = new GZIPInputStream(in);
                }
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) != -1) {
                    bos.write(buf, 0, n);
                    if (bos.size() > 5 * 1024 * 1024) return;
                }
                byte[] body = bos.toByteArray();
                if (body.length > 0) {
                    File tmp = new File(target.getParentFile(), target.getName() + ".tmp");
                    try (FileOutputStream fos = new FileOutputStream(tmp)) {
                        fos.write(body);
                    }
                    //noinspection ResultOfMethodCallIgnored
                    tmp.renameTo(target);
                }
            } catch (Throwable ignored) {
            } finally {
                if (conn != null) conn.disconnect();
                IN_FLIGHT.remove(urlStr);
            }
        });
    }

    private static String staticMime(String path) {
        if (path.endsWith(".js")) return "application/javascript";
        if (path.endsWith(".css")) return "text/css";
        if (path.endsWith(".woff2")) return "font/woff2";
        return null;
    }

    private static WebResourceResponse empty204() {
        Map<String, String> headers = new HashMap<>();
        headers.put("Access-Control-Allow-Origin", "*");
        return new WebResourceResponse(
                "text/plain", "UTF-8", 204, "No Content",
                headers, new ByteArrayInputStream(new byte[0]));
    }

    private static String keyOf(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] b = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 16; i++) sb.append(String.format("%02x", b[i]));
            return sb.append(".bin").toString();
        } catch (Exception e) {
            return Math.abs(s.hashCode()) + ".bin";
        }
    }
}
