/*
 * Part of OneMore Launcher. Copyright 2026 @yxeguy.
 * Licensed under the Apache License, Version 2.0 (see LICENSE and NOTICE).
 */
package com.techgenius.tvoslauncher;

import android.app.ActivityManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.StatFs;
import android.provider.Settings;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Maintenance & Memory Cleanup tile. "Full maintenance" force-stops every app and clears every app's
 * cache, except the apps on the user's protected list; "Free memory" only closes recent apps.
 *
 * <p>Works over the launcher's own local ADB connection. In Secure Mode ADB is switched on for the
 * run and off again afterwards (see {@link LocalAdb#withTemporaryAdb}). Without ADB it falls back to
 * pressing Force stop through the accessibility service, and then to Android's background-process
 * cleanup; neither fallback can clear caches.
 *
 * <p>Results are measured (Android's own "stopped" flag, free storage, free memory), never assumed.
 */
final class Maintenance {
    private static final String PREFS = "maintenance";
    private static final String K_PROTECTED = "protected";
    /** VPN apps the user switched off themselves. */
    private static final String K_UNPROTECTED = "unprotected";
    /** Larger than any TV's storage, so Android trims every cache it can. */
    private static final String TRIM_TARGET = "999999999999";
    private static final long RESULT_SHOWN_MS = 12_000L;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static volatile boolean running;
    private static volatile String status;
    private static volatile long statusUntilMs;
    private static volatile boolean lastRunComplete;

    interface Done {
        void onDone(String message);
    }

    private Maintenance() { }

    static boolean isRunning() {
        return running;
    }

    /** Whether the last run did everything it set out to do (all apps closed, caches cleared). */
    static boolean lastRunComplete() {
        return lastRunComplete;
    }

    /** Progress or last result to show on the tile, or null for the normal hint. */
    static String currentStatus() {
        String s = status;
        return s != null && (running || System.currentTimeMillis() < statusUntilMs) ? s : null;
    }

    // ---------------------------------------------------------------------------------------------
    // Which apps
    // ---------------------------------------------------------------------------------------------

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /**
     * Apps the user protected, plus every VPN app (see {@link #vpnApps}) they have not unprotected.
     * VPN apps are looked up each time, so one installed later is protected without any setup.
     */
    static Set<String> protectedApps(Context c) {
        Set<String> out = new HashSet<>(vpnApps(c));
        out.removeAll(prefs(c).getStringSet(K_UNPROTECTED, Collections.emptySet()));
        out.addAll(prefs(c).getStringSet(K_PROTECTED, Collections.emptySet()));
        return out;
    }

    static boolean isProtected(Context c, String pkg) {
        return protectedApps(c).contains(pkg);
    }

    static void setProtected(Context c, String pkg, boolean on) {
        Set<String> added = new HashSet<>(prefs(c).getStringSet(K_PROTECTED, Collections.emptySet()));
        Set<String> removed = new HashSet<>(prefs(c).getStringSet(K_UNPROTECTED, Collections.emptySet()));
        if (on) {
            added.add(pkg);
            removed.remove(pkg);
        } else {
            added.remove(pkg);
            removed.add(pkg);
        }
        prefs(c).edit().putStringSet(K_PROTECTED, added).putStringSet(K_UNPROTECTED, removed).apply();
    }

    /**
     * Streaming apps with a VPN built in (IPTV Smarters Pro carries OpenVPN). Android lists them as VPN
     * providers, but they should be closed like any other app. The user can still protect them.
     */
    private static final String[] NOT_VPN_APPS = {"com.nst.iptvsmarters"};

    private static boolean isStreamingAppWithVpn(String pkg) {
        for (String prefix : NOT_VPN_APPS) if (pkg.startsWith(prefix)) return true;
        return false;
    }

    private static final long VPN_CACHE_MS = 5_000L;
    private static Set<String> vpnCache;
    private static long vpnCacheAt;

    /** Apps with "VPN" in their name, and apps that provide a VPN whatever they are called. */
    static synchronized Set<String> vpnApps(Context c) {
        long now = android.os.SystemClock.elapsedRealtime();
        // Reading every app's name is slow, and the settings page asks once per row.
        if (vpnCache != null && now - vpnCacheAt < VPN_CACHE_MS) return vpnCache;
        PackageManager pm = c.getPackageManager();
        Set<String> out = new HashSet<>();
        try {
            for (ResolveInfo ri : pm.queryIntentServices(new Intent("android.net.VpnService"), 0)) {
                if (ri.serviceInfo != null && !isStreamingAppWithVpn(ri.serviceInfo.packageName)) {
                    out.add(ri.serviceInfo.packageName);
                }
            }
        } catch (Exception ignored) { }
        for (String cat : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            try {
                for (ResolveInfo ri : pm.queryIntentActivities(
                        new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) {
                    if (ri.activityInfo != null && namesVpn(ri.loadLabel(pm))) out.add(ri.activityInfo.packageName);
                }
            } catch (Exception ignored) { }
        }
        try {
            for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) == 0 && namesVpn(pm.getApplicationLabel(ai))) {
                    out.add(ai.packageName);
                }
            }
        } catch (Exception ignored) { }
        vpnCache = out;
        vpnCacheAt = now;
        return out;
    }

    private static boolean namesVpn(CharSequence label) {
        return label != null && label.toString().toLowerCase(Locale.ROOT).contains("vpn");
    }

    /**
     * Apps that are never touched and not offered in the list, because stopping them would break the
     * TV or the launcher: Android itself, home screens, Settings, keyboards, accessibility services
     * (Android switches a service off when its app is force-stopped) and device admins.
     */
    private static Set<String> alwaysSkipped(Context c) {
        PackageManager pm = c.getPackageManager();
        Set<String> out = new HashSet<>();
        out.add(c.getPackageName());
        out.add("android");
        out.add("com.android.settings");
        out.add("com.android.tv.settings");
        out.add("com.google.android.gms");
        out.add("com.google.android.gsf");
        try {
            Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            for (ResolveInfo ri : pm.queryIntentActivities(home, 0)) {
                if (ri.activityInfo != null) out.add(ri.activityInfo.packageName);
            }
        } catch (Exception ignored) { }
        try {
            InputMethodManager imm = c.getSystemService(InputMethodManager.class);
            if (imm != null) {
                for (InputMethodInfo i : imm.getEnabledInputMethodList()) out.add(i.getPackageName());
            }
        } catch (Exception ignored) { }
        try {
            String acc = Settings.Secure.getString(c.getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (acc != null) {
                for (String s : acc.split(":")) {
                    int slash = s.indexOf('/');
                    if (slash > 0) out.add(s.substring(0, slash));
                }
            }
        } catch (Exception ignored) { }
        try {
            DevicePolicyManager dpm = c.getSystemService(DevicePolicyManager.class);
            List<ComponentName> admins = dpm != null ? dpm.getActiveAdmins() : null;
            if (admins != null) {
                for (ComponentName a : admins) out.add(a.getPackageName());
            }
        } catch (Exception ignored) { }
        return out;
    }

    /**
     * Every app the tile can act on: installed apps, plus preinstalled ones that have their own icon
     * (Netflix, YouTube...). Preinstalled parts without an icon belong to the system and are left out.
     */
    static List<String> eligibleApps(Context c) {
        PackageManager pm = c.getPackageManager();
        Set<String> skip = alwaysSkipped(c);
        Set<String> found = new LinkedHashSet<>();
        for (String cat : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            try {
                for (ResolveInfo ri : pm.queryIntentActivities(
                        new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) {
                    if (ri.activityInfo != null) found.add(ri.activityInfo.packageName);
                }
            } catch (Exception ignored) { }
        }
        try {
            for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) == 0) found.add(ai.packageName);
            }
        } catch (Exception ignored) { }
        List<String> out = new ArrayList<>();
        for (String p : found) {
            // Names go into shell commands: accept only what a package name can contain.
            if (p == null || !p.matches("[A-Za-z0-9_.]+")) continue;
            if (skip.contains(p) || p.startsWith("com.android.providers.")
                    || PowerService.isTransientOverlayOrIme(p)) continue;
            out.add(p);
        }
        return out;
    }

    private static boolean isStopped(Context c, String pkg) {
        try {
            return (c.getPackageManager().getApplicationInfo(pkg, 0).flags & ApplicationInfo.FLAG_STOPPED) != 0;
        } catch (Exception e) {
            return true; // uninstalled meanwhile: nothing left to stop
        }
    }

    private static int countStopped(Context c, List<String> pkgs) {
        int n = 0;
        for (String p : pkgs) if (isStopped(c, p)) n++;
        return n;
    }

    // ---------------------------------------------------------------------------------------------
    // The run
    // ---------------------------------------------------------------------------------------------

    /** Main thread only. {@code done} is called on the main thread with the result text. */
    static void run(MainActivity host, Done done) {
        if (running) return;
        running = true;
        setStatus(host, I18n.resourceString(host, R.string.maintenance_starting));
        final Context c = host.getApplicationContext();
        new Thread(() -> {
            long memBefore = freeMemory(c);
            long diskBefore = freeStorage();
            List<String> targets = new ArrayList<>();
            List<String> toStop = new ArrayList<>();
            boolean adbWorked = false;
            boolean cachesCleared = false;
            try {
                Set<String> keep = protectedApps(c);
                for (String p : eligibleApps(c)) {
                    if (!keep.contains(p)) targets.add(p);
                }
                for (String p : targets) if (!isStopped(c, p)) toStop.add(p);
                final boolean[] caches = {false};
                LocalAdb.withTemporaryAdb(c, shell -> caches[0] = stopAndClear(c, shell, toStop, targets));
                adbWorked = true;
                cachesCleared = caches[0];
            } catch (Throwable t) {
                android.util.Log.w("tvOSLauncher", "Maintenance over ADB failed", t);
            }
            final boolean cleared = cachesCleared;
            final boolean usedAdb = adbWorked;
            // Whatever ADB did not get to (no ADB, or the connection dropped part-way).
            final List<String> left = new ArrayList<>();
            for (String p : toStop) if (!isStopped(c, p)) left.add(p);
            final Runnable finish = () -> new Thread(
                    () -> finish(c, toStop, targets, usedAdb, cleared, memBefore, diskBefore, done),
                    "maintenance-finish").start();
            if (usedAdb || left.isEmpty()) {
                finish.run();
            } else {
                MAIN.post(() -> stopWithoutAdb(host, left, finish));
            }
        }, "maintenance").start();
    }

    /** Closes recent apps to free memory and leaves caches alone. Main thread only. */
    static void freeMemoryOnly(MainActivity host, Done done) {
        if (running) return;
        running = true;
        final Context c = host.getApplicationContext();
        setStatus(c, I18n.resourceString(c, R.string.widget_cleanup_cleaning));
        ControlPanelOverlay.cleanMemoryWithCallback(c, false, freedMb -> showResult(freedMb > 0L
                ? I18n.resourceString(c, R.string.widget_cleanup_freed_mb, (int) freedMb)
                : I18n.resourceString(c, R.string.widget_cleanup_optimized), true, done));
    }

    /** Returns true when the caches were cleared. */
    private static boolean stopAndClear(Context c, LocalAdb.Shell shell, List<String> toStop,
            List<String> targets) throws Exception {
        // `pm clear --cache-only` exists only on newer Android. Older versions ignore the unknown
        // option and WIPE THE APP'S DATA, so use it only when this TV's own help text lists it.
        String help = shell.run(Collections.singletonList(
                "pm help 2>/dev/null | grep -c -e '--cache-only'"), null).get(0).trim();
        // Android 14 lists the option but does not let ADB use it, and then never answers (seen on a
        // BuzzTV). So ask Android whether ADB has the permission before relying on it.
        boolean perApp = help.matches("[1-9][0-9]*") && adbMayClearOneCache(c);

        List<String> stop = new ArrayList<>();
        for (String p : toStop) stop.add("am force-stop " + p);
        if (!stop.isEmpty()) {
            // The number shown is the app being closed now, so the text never lingers on finished work.
            setStatus(c, I18n.resourceString(c, R.string.maintenance_closing, 1, stop.size()));
            shell.run(stop, (i, total, cmd, out) -> {
                if (i < total) setStatus(c, I18n.resourceString(c, R.string.maintenance_closing, i + 1, total));
            });
        }
        if (targets.isEmpty()) return true;
        try {
            return clearCaches(c, shell, targets, perApp);
        } catch (java.net.SocketTimeoutException e) {
            // The apps are closed already: report that, and that the caches were not cleared.
            android.util.Log.w("tvOSLauncher", "Clearing caches got no answer, gave up", e);
            return false;
        }
    }

    private static boolean adbMayClearOneCache(Context c) {
        return c.getPackageManager().checkPermission("android.permission.INTERNAL_DELETE_CACHE_FILES",
                "com.android.shell") == PackageManager.PERMISSION_GRANTED;
    }

    private static final int CACHE_TIMEOUT_MS = 30_000;

    private static boolean clearCaches(Context c, LocalAdb.Shell shell, List<String> targets,
            boolean perApp) throws Exception {
        if (perApp) {
            setStatus(c, I18n.resourceString(c, R.string.maintenance_clearing, 1, targets.size()));
            List<String> clear = new ArrayList<>();
            for (String p : targets) clear.add("pm clear --cache-only " + p + " 2>&1");
            int ok = 0;
            for (String out : shell.run(clear, (i, total, cmd, o) -> {
                if (i < total) setStatus(c, I18n.resourceString(c, R.string.maintenance_clearing, i + 1, total));
            }, CACHE_TIMEOUT_MS)) {
                if (out.contains("Success")) ok++;
            }
            return ok > 0;
        }
        // Older Android can only trim all caches together, protected apps' included.
        setStatus(c, I18n.resourceString(c, R.string.maintenance_clearing_all));
        String out = shell.run(Collections.singletonList("pm trim-caches " + TRIM_TARGET + " 2>&1"), null,
                CACHE_TIMEOUT_MS)
                .get(0).toLowerCase(Locale.US);
        return !out.contains("exception") && !out.contains("error") && !out.contains("unknown");
    }

    /**
     * Fallback: press Force stop on each app's info page. Two apps are tried first; if neither stops,
     * this TV's Settings can't be driven that way and the rest are not opened one by one for nothing.
     */
    private static void stopWithoutAdb(MainActivity host, List<String> pkgs, Runnable finish) {
        if (PowerService.instance == null || host.isFinishing()) {
            finish.run();
            return;
        }
        final List<String> probe = new ArrayList<>(pkgs.subList(0, Math.min(2, pkgs.size())));
        final List<String> rest = new ArrayList<>(pkgs.subList(probe.size(), pkgs.size()));
        setStatus(host, I18n.resourceString(host, R.string.maintenance_closing_slow));
        PowerService.forceStop(host, probe, () -> MAIN.postDelayed(() -> {
            if (rest.isEmpty() || countStopped(host, probe) == 0) finish.run();
            else PowerService.forceStop(host, rest, () -> MAIN.postDelayed(finish, 600L));
        }, 600L));
    }

    private static void finish(Context c, List<String> toStop, List<String> targets, boolean usedAdb,
            boolean cleared, long memBefore, long diskBefore, Done done) {
        String msg;
        boolean complete = false;
        try {
            ActivityManager am = c.getSystemService(ActivityManager.class);
            for (String p : toStop) {
                if (isStopped(c, p)) {
                    RecentAppsOverlay.removeAndKillApp(c, p, false); // also drops it from Recent Apps
                } else if (am != null) {
                    am.killBackgroundProcesses(p);
                }
            }
            try { Thread.sleep(700L); } catch (InterruptedException ignored) { } // let memory settle
            int stopped = countStopped(c, toStop);
            long mem = Math.max(0L, freeMemory(c) - memBefore) / (1024L * 1024L);
            long disk = Math.max(0L, freeStorage() - diskBefore) / (1024L * 1024L);
            complete = cleared && stopped == toStop.size();
            if (targets.isEmpty()) {
                msg = I18n.resourceString(c, R.string.maintenance_nothing);
            } else if (cleared) {
                msg = I18n.resourceString(c, R.string.maintenance_done, stopped, (int) disk, (int) mem);
            } else if (usedAdb) {
                msg = I18n.resourceString(c, R.string.maintenance_no_cache, stopped);
            } else {
                msg = I18n.resourceString(c, R.string.maintenance_no_adb, stopped);
            }
        } catch (Throwable t) {
            android.util.Log.w("tvOSLauncher", "Maintenance result failed", t);
            msg = I18n.resourceString(c, R.string.maintenance_failed);
        }
        showResult(msg, complete, done);
    }

    private static void showResult(String result, boolean ok, Done done) {
        MAIN.post(() -> {
            status = result;
            lastRunComplete = ok;
            statusUntilMs = System.currentTimeMillis() + RESULT_SHOWN_MS;
            running = false;
            HomeDashboard.notifyMemoryCleaned();
            MAIN.postDelayed(HomeDashboard::notifyMemoryCleaned, RESULT_SHOWN_MS + 200L);
            if (done != null) done.onDone(result);
        });
    }

    private static void setStatus(Context c, String s) {
        status = s;
        HomeDashboard.notifyMemoryCleaned(); // redraws the tile
    }

    private static long freeMemory(Context c) {
        ActivityManager am = c.getSystemService(ActivityManager.class);
        if (am == null) return 0L;
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        return mi.availMem;
    }

    static long freeStorage() {
        try {
            return new StatFs(Environment.getDataDirectory().getPath()).getAvailableBytes();
        } catch (Exception e) {
            return 0L;
        }
    }
}
