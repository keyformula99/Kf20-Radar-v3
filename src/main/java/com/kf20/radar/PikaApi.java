package com.kf20.radar;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/** All network work happens on two background threads. */
public final class PikaApi {
    public interface Callback {
        /** Called on a background thread, or at once for cached answers. */
        void done(Result result);
    }

    private static final class Cached {
        final Result result;
        final long expires;
        Cached(Result result, long expires) { this.result = result; this.expires = expires; }
    }

    private final Settings settings;
    private final Logger log;
    private final Map<String, Cached> cache = new ConcurrentHashMap<String, Cached>();
    private final Map<String, List<Callback>> pending = new ConcurrentHashMap<String, List<Callback>>();
    private final ArrayDeque<Long> sent = new ArrayDeque<Long>();
    private long pausedUntil;
    private String pauseReason;

    private final ExecutorService threads = Executors.newFixedThreadPool(2, new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "KF20-Radar-Lookup");
            t.setDaemon(true);
            return t;
        }
    });

    PikaApi(Settings settings, Logger log) {
        this.settings = settings;
        this.log = log;
    }

    void lookup(final String name, Callback callback) {
        final String key = name.toLowerCase(Locale.ROOT) + "|" + settings.interval + "|" + settings.mode;
        Cached hit = cache.get(key);
        if (hit != null && hit.expires > System.currentTimeMillis()) {
            callback.done(hit.result);
            return;
        }
        synchronized (pending) {
            List<Callback> waiting = pending.get(key);
            if (waiting != null) { // already requested: share the answer
                waiting.add(callback);
                return;
            }
            waiting = new ArrayList<Callback>();
            waiting.add(callback);
            pending.put(key, waiting);
        }
        threads.execute(new Runnable() {
            @Override
            public void run() {
                Result result;
                try {
                    result = fetch(name);
                } catch (IOException e) {
                    log.warn("Lookup failed: " + e);
                    pause(30000, "API unreachable");
                    result = Result.unverified("API unreachable");
                } catch (RuntimeException e) {
                    log.warn("Unreadable reply: " + e);
                    result = Result.unverified("unexpected API response");
                }
                // Errors are cached briefly so a broken API is not hammered.
                long keep = result.verified ? 600000L : 30000L;
                cache.put(key, new Cached(result, System.currentTimeMillis() + keep));
                List<Callback> waiting;
                synchronized (pending) {
                    waiting = pending.remove(key);
                }
                for (Callback c : waiting) c.done(result);
            }
        });
    }

    /** Call after API settings change. */
    synchronized void reset() {
        cache.clear();
        pausedUntil = 0;
    }

    private synchronized String permit() {
        long now = System.currentTimeMillis();
        if (now < pausedUntil) return pauseReason;
        while (!sent.isEmpty() && now - sent.peekFirst() >= 60000L) sent.pollFirst();
        if (sent.size() >= settings.perMinute) return "rate limit reached";
        sent.addLast(now);
        return null;
    }

    private synchronized void pause(long millis, String reason) {
        pausedUntil = System.currentTimeMillis() + millis;
        pauseReason = reason;
    }

    private Result fetch(String name) throws IOException {
        if (settings.apiKey.isEmpty()) return Result.unverified("no API key");
        String refused = permit();
        if (refused != null) return Result.unverified(refused);

        URL url = new URL(settings.apiBase + "/profile/" + name + "/leaderboard?type=bedwars&interval="
                + settings.interval + "&mode=" + settings.mode);
        String host = url.getHost().toLowerCase(Locale.ROOT);
        if (!"https".equals(url.getProtocol()) || !host.endsWith(".pika-network.net")) {
            return Result.unverified("API address is not PikaNetwork HTTPS");
        }
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        c.setConnectTimeout(5000);
        c.setReadTimeout(5000);
        c.setInstanceFollowRedirects(false);
        c.setRequestProperty("X-Api-Key", settings.apiKey);
        c.setRequestProperty("User-Agent", "KF20-Radar/1.0.0");
        try {
            int status = c.getResponseCode();
            if (status == 404) return Result.unverified("no profile found");
            if (status == 429) {
                pause(60000, "rate limited by server");
                return Result.unverified("rate limited by server");
            }
            if (status == 401 || status == 403) {
                pause(300000, "key rejected or blocked, HTTP " + status);
                return Result.unverified("key rejected or blocked, HTTP " + status);
            }
            if (status != 200) return Result.unverified("API error, HTTP " + status);
            Reader reader = new InputStreamReader(c.getInputStream(), "UTF-8");
            try {
                return parse(new JsonParser().parse(reader).getAsJsonObject());
            } finally {
                reader.close();
            }
        } finally {
            c.disconnect();
        }
    }

    /** Shape: {"Final kills":{"entries":[{"value":"12"}]},"Final deaths":{"entries":null},...} */
    private static Result parse(JsonObject root) {
        Long kills = stat(root, "Final kills");
        Long deaths = stat(root, "Final deaths");
        if (kills == null && deaths == null) return Result.unverified("no BedWars stats");
        return Result.of(kills == null ? 0 : kills, deaths == null ? 0 : deaths);
    }

    private static Long stat(JsonObject root, String name) {
        if (!root.has(name)) throw new IllegalStateException("Missing " + name);
        JsonObject stat = root.get(name).getAsJsonObject();
        if (!stat.has("entries")) throw new IllegalStateException("Missing entries in " + name);
        JsonElement entries = stat.get("entries");
        if (entries.isJsonNull() || entries.getAsJsonArray().size() == 0) return null;
        String value = entries.getAsJsonArray().get(0).getAsJsonObject().get("value").getAsString();
        return Long.parseLong(value.replace(",", "").trim());
    }
}
