package com.litex.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Html;
import android.util.Xml;

import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.StringReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.GZIPInputStream;

/**
 * 零 WebView 原生极速订阅引擎:
 *  - 并发竞速请求 X Syndication 边缘源 与 轻量 RSS 镜像源 (体积仅 20~40KB, 相比完整网页省流 99%)
 *  - 本地 JSON 瞬时缓存: 冷启动 0ms 立即渲染上次内容, 后台静默刷新最新动态
 *  - 支持单条推文链接/ID 秒级解析直读
 */
final class FeedEngine {
    static final class Post {
        final String id;
        final String authorName;
        final String handle;
        final String text;
        final String timeLabel;
        final String url;
        final int likes;
        final int reposts;
        final int mediaCount;

        Post(String id, String authorName, String handle, String text,
             String timeLabel, String url, int likes, int reposts, int mediaCount) {
            this.id = id == null ? "" : id;
            this.authorName = authorName == null || authorName.isEmpty() ? handle : authorName;
            this.handle = handle == null ? "" : handle;
            this.text = text == null ? "" : text.trim();
            this.timeLabel = timeLabel == null ? "" : timeLabel;
            this.url = url == null ? "" : url;
            this.likes = Math.max(0, likes);
            this.reposts = Math.max(0, reposts);
            this.mediaCount = Math.max(0, mediaCount);
        }
    }

    static final class FeedResponse {
        final List<Post> posts;
        final String sourceName;
        final int elapsedMs;
        final int payloadBytes;
        final boolean fromCache;
        final String errorMsg;

        FeedResponse(List<Post> posts, String sourceName, int elapsedMs,
                     int payloadBytes, boolean fromCache, String errorMsg) {
            this.posts = posts;
            this.sourceName = sourceName;
            this.elapsedMs = elapsedMs;
            this.payloadBytes = payloadBytes;
            this.fromCache = fromCache;
            this.errorMsg = errorMsg;
        }
    }

    interface FeedCallback {
        void onResult(FeedResponse response);
    }

    private static final String PREFS = "feed_subs";
    private static final String DEFAULT_HANDLES = "elonmusk,OpenAI,github,Android";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private FeedEngine() {}

    static List<String> getHandles(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String raw = p.getString("handles", DEFAULT_HANDLES);
        List<String> out = new ArrayList<>();
        for (String part : raw.split(",")) {
            String h = sanitizeHandle(part);
            if (!h.isEmpty() && !out.contains(h)) out.add(h);
        }
        if (out.isEmpty()) {
            out.addAll(Arrays.asList(DEFAULT_HANDLES.split(",")));
        }
        return out;
    }

    static String addHandle(Context c, String rawInput) {
        String clean = sanitizeHandle(rawInput);
        if (clean.isEmpty()) return "";
        List<String> list = getHandles(c);
        if (!list.contains(clean)) {
            list.add(0, clean);
            saveHandles(c, list);
        }
        return clean;
    }

    static void removeHandle(Context c, String handle) {
        List<String> list = getHandles(c);
        list.remove(sanitizeHandle(handle));
        if (list.isEmpty()) {
            list.add("OpenAI");
        }
        saveHandles(c, list);
    }

    private static void saveHandles(Context c, List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(list.get(i));
        }
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString("handles", sb.toString()).apply();
    }

    static String sanitizeHandle(String input) {
        if (input == null) return "";
        String s = input.trim();
        if (s.startsWith("https://") || s.startsWith("http://")) {
            int q = s.indexOf('?');
            if (q > 0) s = s.substring(0, q);
            String[] segs = s.split("/");
            if (segs.length >= 4) s = segs[3];
        }
        if (s.startsWith("@")) s = s.substring(1);
        return s.replaceAll("[^A-Za-z0-9_]", "");
    }

    /** 提取链接或文本中的推文数字 ID */
    static String extractTweetId(String input) {
        if (input == null) return "";
        String s = input.trim();
        if (s.matches("\\d{10,22}")) return s;
        int idx = s.indexOf("/status/");
        if (idx >= 0) {
            String rest = s.substring(idx + 8);
            StringBuilder digits = new StringBuilder();
            for (int i = 0; i < rest.length(); i++) {
                char ch = rest.charAt(i);
                if (Character.isDigit(ch)) digits.append(ch);
                else break;
            }
            if (digits.length() >= 10) return digits.toString();
        }
        return "";
    }

    /** 0ms 读取本地磁盘缓存 */
    static FeedResponse loadCached(Context c, String handle) {
        try {
            File f = cacheFile(c, handle);
            if (!f.exists()) return null;
            byte[] data = readFileBytes(f);
            JSONObject root = new JSONObject(new String(data, StandardCharsets.UTF_8));
            JSONArray arr = root.optJSONArray("posts");
            if (arr == null || arr.length() == 0) return null;
            List<Post> posts = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                posts.add(new Post(
                        o.optString("id"),
                        o.optString("authorName"),
                        o.optString("handle"),
                        o.optString("text"),
                        o.optString("timeLabel"),
                        o.optString("url"),
                        o.optInt("likes"),
                        o.optInt("reposts"),
                        o.optInt("mediaCount")
                ));
            }
            return new FeedResponse(posts, root.optString("source", "本地极速缓存"), 0, data.length, true, null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 并发竞速拉取指定账号最新动态 */
    static void fetchTimelineAsync(Context c, String rawHandle, FeedCallback cb) {
        final Context app = c.getApplicationContext();
        final String handle = sanitizeHandle(rawHandle);
        if (handle.isEmpty()) {
            MAIN.post(() -> cb.onResult(new FeedResponse(new ArrayList<>(), "", 0, 0, false, "无效的用户名")));
            return;
        }

        NodeRouter.IO_POOL.execute(() -> {
            long start = SystemClock.elapsedRealtime();
            final AtomicReference<FeedResponse> winner = new AtomicReference<>(null);
            final List<String> mirrors = NodeRouter.getCandidateMirrorHosts(app);
            final int taskCount = 1 + Math.min(2, mirrors.size());
            final CountDownLatch doneLatch = new CountDownLatch(taskCount);
            final CountDownLatch winLatch = new CountDownLatch(1);

            // 通道 A: X Syndication 边缘 JSON 源
            NodeRouter.IO_POOL.execute(() -> {
                try {
                    FeedResponse r = fetchFromSyndication(handle, start);
                    if (r != null && !r.posts.isEmpty() && winner.compareAndSet(null, r)) {
                        winLatch.countDown();
                    }
                } catch (Throwable ignored) {
                } finally {
                    doneLatch.countDown();
                    if (doneLatch.getCount() == 0) winLatch.countDown();
                }
            });

            // 通道 B/C: 最优轻量 RSS 镜像源竞速
            for (int i = 0; i < Math.min(2, mirrors.size()); i++) {
                final String mirrorHost = mirrors.get(i);
                NodeRouter.IO_POOL.execute(() -> {
                    try {
                        FeedResponse r = fetchFromRssMirror(mirrorHost, handle, start);
                        if (r != null && !r.posts.isEmpty() && winner.compareAndSet(null, r)) {
                            winLatch.countDown();
                        }
                    } catch (Throwable ignored) {
                    } finally {
                        doneLatch.countDown();
                        if (doneLatch.getCount() == 0) winLatch.countDown();
                    }
                });
            }

            try {
                //noinspection ResultOfMethodCallIgnored
                winLatch.await(5500, TimeUnit.MILLISECONDS);
            } catch (InterruptedException ignored) {
            }

            FeedResponse best = winner.get();
            if (best == null && mirrors.size() > 2) {
                try {
                    best = fetchFromRssMirror(mirrors.get(2), handle, start);
                } catch (Throwable ignored) {
                }
            }

            if (best != null && !best.posts.isEmpty()) {
                NodeRouter.updateLastRtt(best.elapsedMs);
                saveCache(app, handle, best);
                final FeedResponse ok = best;
                MAIN.post(() -> cb.onResult(ok));
            } else {
                final FeedResponse cached = loadCached(app, handle);
                if (cached != null) {
                    MAIN.post(() -> cb.onResult(new FeedResponse(
                            cached.posts, cached.sourceName + " (离线回退)",
                            0, cached.payloadBytes, true, "实时节点繁忙,已展示缓存内容")));
                } else {
                    MAIN.post(() -> cb.onResult(new FeedResponse(
                            new ArrayList<>(), "", 0, 0, false,
                            "公共极速节点暂不可达或该账号受保护,可点右上角切换「加速核」直连查看")));
                }
            }
        });
    }

    /** 单条推文极速 JSON 直读 (cdn.syndication.twimg.com) */
    static void fetchSingleTweetAsync(String tweetId, FeedCallback cb) {
        NodeRouter.IO_POOL.execute(() -> {
            long t0 = SystemClock.elapsedRealtime();
            try {
                String url = "https://cdn.syndication.twimg.com/tweet-result?id=" + tweetId + "&token=x";
                byte[] bytes = httpGetBytes(url, 4500);
                JSONObject obj = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
                String text = obj.optString("text", "");
                JSONObject user = obj.optJSONObject("user");
                String name = user != null ? user.optString("name", "") : "X User";
                String screen = user != null ? user.optString("screen_name", "") : "x";
                String created = shortenTime(obj.optString("created_at", ""));
                int fav = obj.optInt("favorite_count", 0);
                int rt = obj.optInt("conversation_count", 0);
                JSONArray photos = obj.optJSONArray("photos");
                int mediaCount = photos != null ? photos.length() : 0;

                List<Post> list = new ArrayList<>();
                if (!text.isEmpty()) {
                    list.add(new Post(tweetId, name, screen, text, created,
                            "https://x.com/" + screen + "/status/" + tweetId, fav, rt, mediaCount));
                }
                int rtt = (int) Math.max(1, SystemClock.elapsedRealtime() - t0);
                NodeRouter.updateLastRtt(rtt);
                MAIN.post(() -> cb.onResult(new FeedResponse(
                        list, "Syndication 单帖直读", rtt, bytes.length, false,
                        list.isEmpty() ? "未找到该推文内容" : null)));
            } catch (Throwable e) {
                MAIN.post(() -> cb.onResult(new FeedResponse(
                        new ArrayList<>(), "", 0, 0, false, "推文直读失败,请使用加速核打开")));
            }
        });
    }

    private static FeedResponse fetchFromSyndication(String handle, long startMs) throws Exception {
        String url = "https://syndication.twitter.com/srv/timeline-profile/screen-name/" + handle;
        byte[] bytes = httpGetBytes(url, 4500);
        String html = new String(bytes, StandardCharsets.UTF_8);
        String marker = "<script id=\"__NEXT_DATA__\" type=\"application/json\">";
        int idx = html.indexOf(marker);
        if (idx < 0) return null;
        int jsonStart = idx + marker.length();
        int jsonEnd = html.indexOf("</script>", jsonStart);
        if (jsonEnd <= jsonStart) return null;

        JSONObject root = new JSONObject(html.substring(jsonStart, jsonEnd));
        JSONObject pageProps = root.optJSONObject("props") != null
                ? root.getJSONObject("props").optJSONObject("pageProps") : null;
        if (pageProps == null) return null;
        JSONObject timeline = pageProps.optJSONObject("timeline");
        JSONArray entries = timeline != null ? timeline.optJSONArray("entries") : null;
        if (entries == null || entries.length() == 0) return null;

        List<Post> posts = new ArrayList<>();
        for (int i = 0; i < entries.length() && posts.size() < 25; i++) {
            JSONObject entry = entries.optJSONObject(i);
            if (entry == null) continue;
            JSONObject content = entry.optJSONObject("content");
            JSONObject tweet = content != null ? content.optJSONObject("tweet") : null;
            if (tweet == null) continue;

            String id = tweet.optString("id_str", "");
            String fullText = tweet.optString("full_text", tweet.optString("text", ""));
            JSONObject user = tweet.optJSONObject("user");
            String authorName = user != null ? user.optString("name", handle) : handle;
            String screenName = user != null ? user.optString("screen_name", handle) : handle;
            String created = shortenTime(tweet.optString("created_at", ""));
            int likes = tweet.optInt("favorite_count", 0);
            int rts = tweet.optInt("retweet_count", 0);

            int mediaCount = 0;
            JSONObject ext = tweet.optJSONObject("extended_entities");
            if (ext != null && ext.optJSONArray("media") != null) {
                mediaCount = ext.optJSONArray("media").length();
            }

            String link = "https://x.com/" + screenName + "/status/" + id;
            posts.add(new Post(id, authorName, screenName, decodeHtml(fullText), created, link, likes, rts, mediaCount));
        }
        int elapsed = (int) Math.max(1, SystemClock.elapsedRealtime() - startMs);
        return new FeedResponse(posts, "Syndication 边缘源", elapsed, bytes.length, false, null);
    }

    private static FeedResponse fetchFromRssMirror(String mirrorHost, String handle, long startMs) throws Exception {
        String url = "https://" + mirrorHost + "/" + handle + "/rss";
        byte[] bytes = httpGetBytes(url, 4500);
        String xml = new String(bytes, StandardCharsets.UTF_8);
        if (!xml.contains("<item") && !xml.contains("<entry")) return null;

        XmlPullParser parser = Xml.newPullParser();
        parser.setInput(new StringReader(xml));

        List<Post> posts = new ArrayList<>();
        boolean inItem = false;
        String title = "";
        String desc = "";
        String link = "";
        String pubDate = "";
        String creator = handle;
        String channelTitle = handle;

        int event = parser.getEventType();
        while (event != XmlPullParser.END_DOCUMENT && posts.size() < 25) {
            String tag = parser.getName();
            if (event == XmlPullParser.START_TAG) {
                if ("item".equalsIgnoreCase(tag)) {
                    inItem = true;
                    title = "";
                    desc = "";
                    link = "";
                    pubDate = "";
                    creator = handle;
                } else if (inItem) {
                    if ("title".equalsIgnoreCase(tag)) title = safeNextText(parser);
                    else if ("description".equalsIgnoreCase(tag)) desc = safeNextText(parser);
                    else if ("link".equalsIgnoreCase(tag)) link = safeNextText(parser);
                    else if ("pubDate".equalsIgnoreCase(tag)) pubDate = safeNextText(parser);
                    else if (tag != null && tag.toLowerCase(java.util.Locale.US).endsWith("creator")) {
                        creator = sanitizeHandle(safeNextText(parser));
                    }
                } else if ("title".equalsIgnoreCase(tag) && channelTitle.equals(handle)) {
                    String ct = safeNextText(parser);
                    int slash = ct.indexOf('/');
                    if (slash > 0) channelTitle = ct.substring(0, slash).trim();
                }
            } else if (event == XmlPullParser.END_TAG && "item".equalsIgnoreCase(tag) && inItem) {
                inItem = false;
                int mediaCount = countOccurrences(desc, "<img") + countOccurrences(desc, "<video");
                String body = !desc.isEmpty() ? cleanHtmlToText(desc) : cleanHtmlToText(title);
                if (!body.isEmpty()) {
                    String id = extractTweetId(link);
                    String xUrl = !id.isEmpty()
                            ? "https://x.com/" + (creator.isEmpty() ? handle : creator) + "/status/" + id
                            : "https://x.com/" + handle;
                    posts.add(new Post(
                            id,
                            channelTitle,
                            creator.isEmpty() ? handle : creator,
                            body,
                            shortenTime(pubDate),
                            xUrl,
                            0,
                            0,
                            mediaCount
                    ));
                }
            }
            event = parser.next();
        }

        int elapsed = (int) Math.max(1, SystemClock.elapsedRealtime() - startMs);
        return new FeedResponse(posts, mirrorHost + " 极速流", elapsed, bytes.length, false, null);
    }

    private static byte[] httpGetBytes(String urlStr, int timeoutMs) throws Exception {
        HttpURLConnection conn = null;
        try {
            URL u = new URL(urlStr);
            conn = (HttpURLConnection) u.openConnection();
            conn.setConnectTimeout(timeoutMs);
            conn.setReadTimeout(timeoutMs);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("Accept-Encoding", "gzip");
            conn.setRequestProperty("Accept", "application/rss+xml, application/json, text/html, */*");
            conn.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IllegalStateException("HTTP " + code);
            }
            InputStream in = conn.getInputStream();
            String enc = conn.getContentEncoding();
            if (enc != null && enc.toLowerCase(java.util.Locale.US).contains("gzip")) {
                in = new GZIPInputStream(in);
            }
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            int max = 1024 * 1024; // 保护上限 1MB
            while ((n = in.read(buf)) != -1) {
                bos.write(buf, 0, n);
                if (bos.size() > max) break;
            }
            return bos.toByteArray();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static void saveCache(Context c, String handle, FeedResponse res) {
        try {
            JSONObject root = new JSONObject();
            root.put("source", res.sourceName);
            JSONArray arr = new JSONArray();
            for (Post p : res.posts) {
                JSONObject o = new JSONObject();
                o.put("id", p.id);
                o.put("authorName", p.authorName);
                o.put("handle", p.handle);
                o.put("text", p.text);
                o.put("timeLabel", p.timeLabel);
                o.put("url", p.url);
                o.put("likes", p.likes);
                o.put("reposts", p.reposts);
                o.put("mediaCount", p.mediaCount);
                arr.put(o);
            }
            root.put("posts", arr);
            byte[] bytes = root.toString().getBytes(StandardCharsets.UTF_8);
            try (FileOutputStream fos = new FileOutputStream(cacheFile(c, handle))) {
                fos.write(bytes);
            }
        } catch (Throwable ignored) {
        }
    }

    private static File cacheFile(Context c, String handle) {
        File dir = new File(c.getFilesDir(), "feed_cache");
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return new File(dir, "u_" + handle.toLowerCase(java.util.Locale.US) + ".json");
    }

    private static byte[] readFileBytes(File f) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream((int) f.length());
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = fis.read(buf)) != -1) bos.write(buf, 0, n);
        }
        return bos.toByteArray();
    }

    private static String safeNextText(XmlPullParser p) {
        try {
            return p.nextText();
        } catch (Throwable e) {
            return "";
        }
    }

    private static String cleanHtmlToText(String rawHtml) {
        if (rawHtml == null || rawHtml.isEmpty()) return "";
        String s = rawHtml.replaceAll("(?i)<br\\s*/?>", "\n")
                .replaceAll("(?i)</p>", "\n\n")
                .replaceAll("<[^>]+>", "");
        return decodeHtml(s).replaceAll("\n{3,}", "\n\n").trim();
    }

    @SuppressWarnings("deprecation")
    private static String decodeHtml(String s) {
        if (s == null || s.isEmpty()) return "";
        return Html.fromHtml(s.replace("\n", "<br/>")).toString().trim();
    }

    private static int countOccurrences(String haystack, String needle) {
        if (haystack == null || needle == null || needle.isEmpty()) return 0;
        String lower = haystack.toLowerCase(java.util.Locale.US);
        int count = 0;
        int idx = 0;
        while ((idx = lower.indexOf(needle, idx)) >= 0) {
            count++;
            idx += needle.length();
        }
        return count;
    }

    private static String shortenTime(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        // Twitter format: "Sat Dec 05 10:22:11 +0000 2026" or RSS: "Sat, 05 Dec 2026 10:22:11 GMT"
        String s = raw.replace("+0000", "").replace("GMT", "").trim();
        String[] parts = s.split("\\s+");
        if (parts.length >= 4) {
            // Keep Month Day HH:MM
            for (String p : parts) {
                if (p.contains(":") && p.length() >= 5) {
                    String hm = p.substring(0, 5);
                    return parts[1] + " " + parts[2] + " · " + hm;
                }
            }
        }
        return s.length() > 18 ? s.substring(0, 18) : s;
    }
}
