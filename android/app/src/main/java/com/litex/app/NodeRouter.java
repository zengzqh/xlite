package com.litex.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * 智能多通道路由与并发测速器:
 *  - 管理极速接入节点(Syndication 边缘 CDN + 轻量 RSS/网页镜像 + 自定义节点)
 *  - 后台预解析 DNS 与并发 RTT 测速, 自动优选延迟最低的可用节点
 */
final class NodeRouter {
    static final int ENGINE_NATIVE_FAST = 0;  // 极速原生订阅流 (免 WebView, 毫秒级)
    static final int ENGINE_TURBO_X = 1;      // 加速版 x.com (保留登录/互动 + 本地静态包拦截加速)
    static final int ENGINE_LITE_MIRROR = 2;  // 轻量无脚本镜像网页模式 (免登录极速浏览/搜索)

    static final class NodeResult {
        final String label;
        final String host;
        final int rttMs; // -1 表示不可达

        NodeResult(String label, String host, int rttMs) {
            this.label = label;
            this.host = host;
            this.rttMs = rttMs;
        }
    }

    interface BenchmarkCallback {
        void onComplete(List<NodeResult> results, String bestMirrorHost, int bestRttMs);
    }

    private static final String PREFS = "router";
    static final ExecutorService IO_POOL = Executors.newFixedThreadPool(4);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    static final String[][] BUILTIN_MIRRORS = {
            {"XCancel 极速节点", "xcancel.com"},
            {"Poast 轻量节点", "nitter.poast.org"},
            {"PrivacyDev 节点", "nitter.privacydev.net"},
    };

    private static volatile int lastBestRttMs = -1;

    private NodeRouter() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static int getLastBestRttMs() {
        return lastBestRttMs;
    }

    static void updateLastRtt(int rttMs) {
        if (rttMs > 0) lastBestRttMs = rttMs;
    }

    static int getPreferredWebMode(Context c) {
        return prefs(c).getInt("web_mode", ENGINE_TURBO_X);
    }

    static void setPreferredWebMode(Context c, int mode) {
        prefs(c).edit().putInt("web_mode", mode).apply();
    }

    static String getActiveMirrorHost(Context c) {
        String custom = getCustomMirrorHost(c);
        if (!custom.isEmpty()) return custom;
        return prefs(c).getString("best_mirror", BUILTIN_MIRRORS[0][1]);
    }

    static String getCustomMirrorHost(Context c) {
        return prefs(c).getString("custom_mirror", "").trim();
    }

    static void setCustomMirrorHost(Context c, String host) {
        String clean = host == null ? "" : host.trim()
                .replace("https://", "")
                .replace("http://", "");
        int slash = clean.indexOf('/');
        if (slash > 0) clean = clean.substring(0, slash);
        prefs(c).edit().putString("custom_mirror", clean).apply();
    }

    static List<String> getCandidateMirrorHosts(Context c) {
        List<String> list = new ArrayList<>();
        String active = getActiveMirrorHost(c);
        if (!active.isEmpty()) list.add(active);
        for (String[] m : BUILTIN_MIRRORS) {
            if (!list.contains(m[1])) list.add(m[1]);
        }
        return list;
    }

    /** 进程启动 / 锁屏期间在后台预热核心域名 DNS, 消除首次连接 DNS 阻塞 */
    static void prewarmNetworkAsync(Context appContext) {
        IO_POOL.execute(() -> {
            String[] hosts = {
                    "syndication.twitter.com",
                    "cdn.syndication.twimg.com",
                    "x.com",
                    "abs.twimg.com",
                    "pbs.twimg.com",
                    getActiveMirrorHost(appContext)
            };
            for (String h : hosts) {
                try {
                    if (h != null && !h.isEmpty()) {
                        //noinspection ResultOfMethodCallIgnored
                        InetAddress.getAllByName(h);
                    }
                } catch (Throwable ignored) {
                }
            }
        });
    }

    /** 并发对所有通道执行真实 HTTPS 握手测速并自动选出最快节点 */
    static void benchmarkAsync(Context c, BenchmarkCallback cb) {
        final Context app = c.getApplicationContext();
        IO_POOL.execute(() -> {
            List<String[]> targets = new ArrayList<>();
            targets.add(new String[]{"X Syndication 边缘源", "syndication.twitter.com"});
            String custom = getCustomMirrorHost(app);
            if (!custom.isEmpty()) {
                targets.add(new String[]{"自定义镜像节点", custom});
            }
            for (String[] m : BUILTIN_MIRRORS) targets.add(m);
            targets.add(new String[]{"X 官方主站直连", "x.com"});

            final NodeResult[] slots = new NodeResult[targets.size()];
            final CountDownLatch latch = new CountDownLatch(targets.size());

            for (int i = 0; i < targets.size(); i++) {
                final int idx = i;
                final String label = targets.get(i)[0];
                final String host = targets.get(i)[1];
                IO_POOL.execute(() -> {
                    int rtt = probeHttpsRtt(host);
                    slots[idx] = new NodeResult(label, host, rtt);
                    latch.countDown();
                });
            }

            try {
                //noinspection ResultOfMethodCallIgnored
                latch.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
            }

            List<NodeResult> results = new ArrayList<>();
            String bestMirror = getActiveMirrorHost(app);
            int bestMirrorRtt = Integer.MAX_VALUE;
            int fastestOverall = -1;

            for (int i = 0; i < slots.length; i++) {
                NodeResult r = slots[i];
                if (r == null) {
                    r = new NodeResult(targets.get(i)[0], targets.get(i)[1], -1);
                }
                results.add(r);
                if (r.rttMs > 0) {
                    if (fastestOverall < 0 || r.rttMs < fastestOverall) {
                        fastestOverall = r.rttMs;
                    }
                    boolean isMirror = !r.host.equals("syndication.twitter.com") && !r.host.equals("x.com");
                    if (isMirror && r.rttMs < bestMirrorRtt) {
                        bestMirrorRtt = r.rttMs;
                        bestMirror = r.host;
                    }
                }
            }

            if (bestMirrorRtt < Integer.MAX_VALUE && getCustomMirrorHost(app).isEmpty()) {
                prefs(app).edit().putString("best_mirror", bestMirror).apply();
            }
            if (fastestOverall > 0) lastBestRttMs = fastestOverall;

            final String chosen = bestMirror;
            final int chosenRtt = fastestOverall;
            MAIN.post(() -> {
                if (cb != null) cb.onComplete(results, chosen, chosenRtt);
            });
        });
    }

    private static int probeHttpsRtt(String host) {
        HttpURLConnection conn = null;
        try {
            long t0 = SystemClock.elapsedRealtime();
            URL url = new URL("https://" + host + "/favicon.ico");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("HEAD");
            conn.setConnectTimeout(3200);
            conn.setReadTimeout(3200);
            conn.setInstanceFollowRedirects(false);
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) Chrome/124.0.0.0 Mobile");
            int code = conn.getResponseCode();
            if (code >= 200 && code < 500) {
                return (int) Math.max(1, SystemClock.elapsedRealtime() - t0);
            }
        } catch (Throwable ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return -1;
    }
}
