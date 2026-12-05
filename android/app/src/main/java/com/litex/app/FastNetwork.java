package com.litex.app;

import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 底层并发 DNS 预解析 + TLS Keep-Alive 预连接池:
 *  - 在应用启动及锁屏输入密码期间,提前在后台并行完成 x.com 及静态/图片/接口域名的 DNS 解析与 TLS 握手
 *  - WebView 真正发起请求时直接复用系统 DNS 缓存与热连接,省去数百毫秒冷启动 RTT
 */
final class FastNetwork {
    static final ExecutorService POOL = Executors.newFixedThreadPool(6);

    private static final String[] CORE_HOSTS = {
            "x.com",
            "api.x.com",
            "abs.twimg.com",
            "pbs.twimg.com",
            "video.twimg.com",
            "t.co"
    };

    private static final String[] TLS_WARM_URLS = {
            "https://x.com/favicon.ico",
            "https://abs.twimg.com/favicons/twitter.3.ico",
            "https://api.x.com/robots.txt"
    };

    private static final AtomicBoolean WARMING = new AtomicBoolean(false);

    private FastNetwork() {}

    static void prewarm() {
        if (!WARMING.compareAndSet(false, true)) return;
        System.setProperty("http.keepAlive", "true");
        System.setProperty("http.maxConnections", "16");

        for (final String host : CORE_HOSTS) {
            POOL.execute(() -> {
                try {
                    //noinspection ResultOfMethodCallIgnored
                    InetAddress.getAllByName(host);
                } catch (Throwable ignored) {
                }
            });
        }

        for (final String url : TLS_WARM_URLS) {
            POOL.execute(() -> {
                HttpURLConnection conn = null;
                try {
                    conn = (HttpURLConnection) new URL(url).openConnection();
                    conn.setRequestMethod("HEAD");
                    conn.setConnectTimeout(3500);
                    conn.setReadTimeout(3500);
                    conn.setInstanceFollowRedirects(false);
                    conn.getResponseCode();
                } catch (Throwable ignored) {
                } finally {
                    if (conn != null) conn.disconnect();
                    WARMING.set(false);
                }
            });
        }
    }
}
