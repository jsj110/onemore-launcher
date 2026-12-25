/*
 * Part of OneMore Launcher. Copyright 2026 @yxeguy.
 * Licensed under the Apache License, Version 2.0 (see LICENSE and NOTICE).
 */
package com.techgenius.tvoslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import javax.net.ssl.HttpsURLConnection;

/**
 * Internet speed test: ping, then download, then upload, over several connections at once.
 *
 * <p>It runs only when someone asks for it. It uses Cloudflare's test servers, and a LibreSpeed public
 * server when Cloudflare refuses or cannot be reached. When Cloudflare asks for a wait, it is left alone
 * until that is over, and tests go straight to LibreSpeed. The first moments of each part are left out of
 * the result, because connections take a while to reach full speed.
 */
final class SpeedTest {
    enum Phase { PING, DOWNLOAD, UPLOAD }

    interface Listener {
        /** Main thread. {@code mbps} is 0 until something has been measured. */
        void onProgress(Phase phase, double mbps);
        /** Main thread. {@code result} is null when no server could be used. Not called after {@link #stop}. */
        void onDone(Result result);
    }

    static final class Result {
        double down, up;
        int pingMs;
        long at, bytes;
        boolean vpn;
        String service = "";
        /** The network it was measured on, so that it is not shown for another one. */
        String network = "";
    }

    /** Where to test. */
    static final class Server {
        final String name, down, up, ping;
        Server(String name, String down, String up, String ping) {
            this.name = name;
            this.down = down;
            this.up = up;
            this.ping = ping;
        }
    }

    static final Server CLOUDFLARE = new Server("Cloudflare", "https://speed.cloudflare.com/__down?bytes=25000000",
            "https://speed.cloudflare.com/__up", "https://speed.cloudflare.com/__down?bytes=0");
    private static final String LIBRESPEED_LIST = "https://librespeed.org/backend-servers/servers.json";

    /** LibreSpeed servers are further away, and each connection to them is slower. */
    private static final int STREAMS = 4, STREAMS_FAR = 10;
    private static final long WARM_UP_MS = 1500, PART_MS = 7500, SHORTEST_MS = 2000;
    /**
     * On a fast connection a part ends once it has moved this much. Cloudflare refuses downloads for
     * about an hour after roughly 1 GB from one home (seen December 2026).
     */
    private static final long ENOUGH_DOWN = 120_000_000L, ENOUGH_UP = 60_000_000L;
    private static final int UPLOAD_SIZE = 10_000_000;
    /** How long to leave Cloudflare alone when it says "too many" without a time, and the least and most. */
    private static final long WAIT_MS = 3_600_000L, WAIT_LEAST_MS = 60_000L, WAIT_MOST_MS = 2 * 3_600_000L;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Listener listener;
    private final Set<HttpsURLConnection> open = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private volatile boolean stopped;
    private long total;
    private final Context context;
    private final String place;

    /** @param place the network and VPN state: Cloudflare's limit counts per public address. */
    SpeedTest(Context c, String place, Listener listener) {
        this.context = c.getApplicationContext();
        this.place = place;
        this.listener = listener;
    }

    void start() {
        new Thread(this::run, "speed-test").start();
    }

    /** Ends the test at once. The listener is not called again. */
    void stop() {
        stopped = true;
        new Thread(this::closeAll, "speed-test-stop").start(); // closing may touch the network
    }

    private void run() {
        Result r = null;
        try {
            if (!mustWait(context, place, System.currentTimeMillis())) r = test(CLOUDFLARE);
            if (r == null && !stopped) {
                progress(Phase.PING, 0);
                List<Server> near = nearestLibreSpeed();
                for (int i = 0; i < near.size() && i < 2 && r == null && !stopped; i++) r = test(near.get(i));
            }
        } catch (Exception e) {
            android.util.Log.w("tvOSLauncher", "Speed test failed", e);
        }
        final Result done = r;
        main.post(() -> {
            if (!stopped) listener.onDone(done);
        });
    }

    private Result test(Server s) {
        progress(Phase.PING, 0);
        Result r = new Result();
        r.pingMs = ping(s.ping, 6);
        if (r.pingMs < 0 || stopped) return null;
        r.down = part(s, Phase.DOWNLOAD);
        if (r.down <= 0 || stopped) return null;
        r.up = part(s, Phase.UPLOAD);
        if (r.up <= 0 || stopped) return null;
        r.at = System.currentTimeMillis();
        r.bytes = total;
        r.service = s.name;
        return r;
    }

    private void progress(Phase p, double mbps) {
        main.post(() -> {
            if (!stopped) listener.onProgress(p, mbps);
        });
    }

    // ---------------------------------------------------------------------------------------------
    // Measuring
    // ---------------------------------------------------------------------------------------------

    /** Middle value of a few small requests over one kept-open connection, or -1. */
    private int ping(String url, int times) {
        List<Integer> ms = new ArrayList<>();
        for (int i = 0; i < times && !stopped; i++) {
            HttpsURLConnection con = null;
            try {
                con = connect(url, 3000);
                long t = System.nanoTime();
                int code = con.getResponseCode();
                int took = (int) Math.round((System.nanoTime() - t) / 1e6);
                if (code != 200) {
                    noteRefusal(con, code);
                    return -1;
                }
                try (InputStream in = con.getInputStream()) { // read to the end, so that it stays open
                    byte[] b = new byte[256];
                    while (in.read(b) > 0) { }
                }
                if (i > 0) ms.add(took); // the first one also opened the connection
            } catch (Exception e) {
                if (ms.isEmpty() && i > 0) return -1;
            } finally {
                if (con != null) open.remove(con);
            }
        }
        if (ms.isEmpty()) return -1;
        Collections.sort(ms);
        return Math.max(1, ms.get(ms.size() / 2));
    }

    /** Megabits per second, or -1 when it could not be measured. */
    private double part(Server s, Phase phase) {
        final AtomicLong bytes = new AtomicLong();
        final int streams = s == CLOUDFLARE ? STREAMS : STREAMS_FAR;
        final AtomicInteger working = new AtomicInteger(streams);
        final boolean[] over = {false};
        final byte[] data = new byte[64 * 1024];
        new Random().nextBytes(data);
        progress(phase, 0);
        for (int n = 0; n < streams; n++) {
            new Thread(() -> {
                int failed = 0;
                while (!stopped && !isOver(over) && failed < 2) {
                    boolean ok = phase == Phase.DOWNLOAD ? download(s.down, bytes, over) : upload(s.up, data, bytes, over);
                    failed = ok ? 0 : failed + 1;
                }
                working.decrementAndGet();
            }, "speed-test-" + phase).start();
        }
        long start = SystemClock.elapsedRealtime(), from = 0, fromBytes = 0, now = start, seen = 0;
        while (!stopped && working.get() > 0) {
            SystemClock.sleep(250);
            now = SystemClock.elapsedRealtime();
            seen = bytes.get();
            if (from == 0) {
                progress(phase, mbps(seen, now - start));
                if (now - start >= WARM_UP_MS) {
                    from = now;
                    fromBytes = seen;
                }
            } else {
                progress(phase, mbps(seen - fromBytes, now - from));
            }
            boolean enough = from > 0 && now - from >= SHORTEST_MS
                    && seen >= (phase == Phase.DOWNLOAD ? ENOUGH_DOWN : ENOUGH_UP);
            if (enough || now - start >= PART_MS) break;
        }
        synchronized (over) {
            over[0] = true;
        }
        closeAll();
        total += seen;
        return from == 0 || now - from < SHORTEST_MS ? -1 : mbps(seen - fromBytes, now - from);
    }

    static double mbps(long bytes, long ms) {
        return ms <= 0 ? 0 : bytes * 8.0 / 1000.0 / ms;
    }

    private static boolean isOver(boolean[] over) {
        synchronized (over) {
            return over[0];
        }
    }

    private boolean download(String url, AtomicLong bytes, boolean[] over) {
        HttpsURLConnection con = null;
        try {
            con = connect(url, 5000);
            int code = con.getResponseCode();
            if (code != 200) {
                noteRefusal(con, code);
                return false;
            }
            byte[] b = new byte[64 * 1024];
            try (InputStream in = con.getInputStream()) {
                for (int r; !stopped && !isOver(over) && (r = in.read(b)) > 0; ) bytes.addAndGet(r);
            }
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (con != null) open.remove(con);
        }
    }

    private boolean upload(String url, byte[] data, AtomicLong bytes, boolean[] over) {
        HttpsURLConnection con = null;
        try {
            con = connect(url, 5000);
            con.setDoOutput(true);
            con.setRequestMethod("POST");
            con.setRequestProperty("Content-Type", "application/octet-stream");
            con.setFixedLengthStreamingMode(UPLOAD_SIZE);
            try (OutputStream out = con.getOutputStream()) {
                for (int sent = 0; sent < UPLOAD_SIZE && !stopped && !isOver(over); ) {
                    int n = Math.min(data.length, UPLOAD_SIZE - sent);
                    out.write(data, 0, n);
                    sent += n;
                    bytes.addAndGet(n);
                }
            }
            int code = con.getResponseCode();
            if (code != 200) noteRefusal(con, code);
            return code == 200;
        } catch (Exception e) {
            return false;
        } finally {
            if (con != null) open.remove(con);
        }
    }

    private HttpsURLConnection connect(String url, int timeout) throws Exception {
        HttpsURLConnection con = (HttpsURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(timeout);
        con.setReadTimeout(timeout);
        con.setUseCaches(false);
        con.setRequestProperty("User-Agent", "OneMoreLauncher (Android TV)");
        con.setRequestProperty("Accept-Encoding", "identity");
        open.add(con);
        return con;
    }

    // ---------------------------------------------------------------------------------------------
    // Cloudflare's "too many requests"
    // ---------------------------------------------------------------------------------------------

    private void noteRefusal(HttpsURLConnection con, int code) {
        if (code != 429 || !con.getURL().getHost().equals("speed.cloudflare.com")) return;
        long now = System.currentTimeMillis();
        prefs(context).edit().putString("wait_place", place)
                .putLong("wait_until", now + waitFor(con.getHeaderField("Retry-After"), now)).apply();
    }

    /** Milliseconds, from a Retry-After header: a number of seconds, a date, or nothing. */
    static long waitFor(String retryAfter, long now) {
        long ms = WAIT_MS;
        if (retryAfter != null) {
            String v = retryAfter.trim();
            try {
                ms = v.matches("\\d{1,9}") ? Long.parseLong(v) * 1000 : java.util.Date.parse(v) - now;
            } catch (IllegalArgumentException ignored) { }
        }
        return Math.max(WAIT_LEAST_MS, Math.min(WAIT_MOST_MS, ms));
    }

    /** Whether Cloudflare asked for a wait here that is not over. A time too far off means the clock was changed. */
    static boolean mustWait(Context c, String place, long now) {
        SharedPreferences p = prefs(c);
        long left = p.getLong("wait_until", 0) - now;
        return left > 0 && left <= WAIT_MOST_MS && place.equals(p.getString("wait_place", ""));
    }

    private void closeAll() {
        for (HttpsURLConnection con : open) {
            try {
                con.disconnect();
            } catch (Exception ignored) { }
        }
        open.clear();
    }

    // ---------------------------------------------------------------------------------------------
    // LibreSpeed, when Cloudflare does not answer or asked for a wait
    // ---------------------------------------------------------------------------------------------

    /** The servers that answered, quickest first. */
    private List<Server> nearestLibreSpeed() throws Exception {
        final java.util.TreeMap<Integer, Server> answered = new java.util.TreeMap<>();
        List<Thread> threads = new ArrayList<>();
        for (Server s : parseServers(readText(LIBRESPEED_LIST))) {
            Thread t = new Thread(() -> {
                int ms = ping(s.ping, 3);
                if (ms <= 0) return;
                synchronized (answered) {
                    while (answered.containsKey(ms)) ms++;
                    answered.put(ms, s);
                }
            }, "speed-test-find");
            threads.add(t);
            t.start();
        }
        long until = SystemClock.elapsedRealtime() + 3000; // some of these servers never answer
        for (Thread t : threads) t.join(Math.max(1, until - SystemClock.elapsedRealtime()));
        synchronized (answered) {
            return new ArrayList<>(answered.values());
        }
    }

    /** Only servers with a secure address; at most 40. */
    static List<Server> parseServers(String json) throws Exception {
        List<Server> out = new ArrayList<>();
        JSONArray a = new JSONArray(json);
        for (int i = 0; i < a.length() && out.size() < 40; i++) {
            JSONObject o = a.getJSONObject(i);
            String base = o.optString("server");
            if (base.startsWith("//")) base = "https:" + base;
            if (!base.startsWith("https://")) continue;
            if (!base.endsWith("/")) base += "/";
            String dl = o.optString("dlURL"), ul = o.optString("ulURL"), ping = o.optString("pingURL");
            if (dl.isEmpty() || ul.isEmpty() || ping.isEmpty()) continue;
            out.add(new Server("LibreSpeed", base + dl + (dl.contains("?") ? "&" : "?") + "ckSize=25", base + ul, base + ping));
        }
        return out;
    }

    private String readText(String url) throws Exception {
        HttpsURLConnection con = connect(url, 6000);
        try (InputStream in = con.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int r; out.size() < 256 * 1024 && (r = in.read(b)) > 0; ) out.write(b, 0, r);
            return out.toString("UTF-8");
        } finally {
            open.remove(con);
            con.disconnect();
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Last result
    // ---------------------------------------------------------------------------------------------

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("speed_test", Context.MODE_PRIVATE);
    }

    static void save(Context c, Result r) {
        prefs(c).edit().putFloat("down", (float) r.down).putFloat("up", (float) r.up).putInt("ping", r.pingMs)
                .putLong("at", r.at).putLong("bytes", r.bytes).putBoolean("vpn", r.vpn)
                .putString("service", r.service)
                .putString("network", r.network).apply();
    }

    /** The last result measured on this network, or null. */
    static Result last(Context c, String network) {
        SharedPreferences p = prefs(c);
        if (p.getLong("at", 0) == 0 || !network.equals(p.getString("network", ""))) return null;
        Result r = new Result();
        r.down = p.getFloat("down", 0);
        r.up = p.getFloat("up", 0);
        r.pingMs = p.getInt("ping", 0);
        r.at = p.getLong("at", 0);
        r.bytes = p.getLong("bytes", 0);
        r.vpn = p.getBoolean("vpn", false);
        r.service = p.getString("service", "");
        r.network = network;
        return r;
    }

    /** 8.4, 85, 212. */
    static String number(double mbps) {
        return mbps < 10 ? String.format(java.util.Locale.US, "%.1f", mbps) : String.valueOf(Math.round(mbps));
    }
}
