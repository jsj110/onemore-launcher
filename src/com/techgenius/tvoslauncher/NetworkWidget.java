/*
 * Part of OneMore Launcher. Copyright 2026 @yxeguy.
 * Licensed under the Apache License, Version 2.0 (see LICENSE and NOTICE).
 */
package com.techgenius.tvoslauncher;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.RouteInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;

import javax.net.ssl.HttpsURLConnection;

/**
 * Network widget: connection type (Wi-Fi 4 to 7 with its band, or Ethernet), VPN on or off, last
 * internet speed, local address, link speed and DNS. OK opens a panel with every detail, the public
 * address and the speed test ({@link SpeedTest}).
 *
 * <p>It listens for connection changes only while the tile is on screen. The public address comes from
 * an outside website (api.ipify.org, or icanhazip.com if that fails), asked only while the
 * panel is open, when the connection or VPN changed, or after {@link #PUBLIC_TTL_MS}.
 */
final class NetworkWidget {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService EXEC = Ui.newIdlePool(1, 20L, "network-widget");
    private static final long PUBLIC_TTL_MS = 30 * 60_000L;
    private static final long PUBLIC_RETRY_MS = 60_000L;
    private static final int GREEN = 0xFF34D399, RED = 0xFFF87171;
    private static final String[] PUBLIC_IP_URLS = {"https://api.ipify.org", "https://ipv4.icanhazip.com"};

    private NetworkWidget() { }

    // ---------------------------------------------------------------------------------------------
    // Reading the connection
    // ---------------------------------------------------------------------------------------------

    static final class Info {
        boolean connected, wifi, ethernet, vpn;
        /** WifiInfo.WIFI_STANDARD_*, or 0 when this Android version does not say. */
        int standard;
        int frequency;
        int linkMbps;
        String localIp = "";
        String dns = "";
        String gateway = "";
        boolean privateDns, vpnDns;

        /** Changes when the public address may have changed. */
        String signature() {
            return connected + "|" + vpn + "|" + wifi + "|" + ethernet + "|" + localIp;
        }

        /** Which network this is, as far as Android tells without the location permission. */
        String network() {
            return (ethernet ? "ethernet" : wifi ? "wifi" : "other") + "|" + gateway;
        }
    }

    @SuppressWarnings("deprecation") // the replacements need newer Android than the oldest TVs run
    static Info read(Context c) {
        Info i = new Info();
        ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
        if (cm == null) return i;
        Network active = cm.getActiveNetwork();
        Network physical = null, vpnNet = null;
        for (Network n : cm.getAllNetworks()) {
            NetworkCapabilities nc = cm.getNetworkCapabilities(n);
            if (nc == null) continue;
            if (nc.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                vpnNet = n; // a VPN also carries the transport it runs over, so test it first
                continue;
            }
            if (!nc.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    && !nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) continue;
            // The one in use; behind a VPN that isn't known, and Ethernet normally wins over Wi-Fi.
            if (physical == null || n.equals(active) || (!physical.equals(active)
                    && nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) physical = n;
        }
        i.vpn = vpnNet != null;
        i.connected = physical != null || active != null;
        if (physical != null) {
            NetworkCapabilities nc = cm.getNetworkCapabilities(physical);
            i.ethernet = nc != null && nc.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET);
            i.wifi = !i.ethernet;
            LinkProperties lp = cm.getLinkProperties(physical);
            if (lp != null) {
                i.localIp = firstIpv4(lp);
                for (RouteInfo r : lp.getRoutes()) {
                    if (r.isDefaultRoute() && r.getGateway() instanceof Inet4Address) i.gateway = r.getGateway().getHostAddress();
                }
                if (i.ethernet) i.linkMbps = ethernetSpeed(lp.getInterfaceName());
            }
            if (i.wifi) {
                WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                WifiInfo wi = wm != null ? wm.getConnectionInfo() : null;
                if (wi != null) {
                    i.frequency = Math.max(0, wi.getFrequency());
                    i.linkMbps = Math.max(0, wi.getLinkSpeed());
                    if (Build.VERSION.SDK_INT >= 30) i.standard = wi.getWifiStandard();
                }
            }
        }
        readDns(i, cm, vpnNet, physical != null ? physical : active);
        return i;
    }

    private static void readDns(Info i, ConnectivityManager cm, Network vpn, Network normal) {
        for (Network n : new Network[] {vpn, normal}) { // the VPN's own DNS is used when it has one
            LinkProperties lp = n != null ? cm.getLinkProperties(n) : null;
            if (lp == null) continue;
            if (Build.VERSION.SDK_INT >= 28 && lp.getPrivateDnsServerName() != null) {
                i.dns = lp.getPrivateDnsServerName();
                i.privateDns = true;
                return;
            }
            String server = "";
            for (InetAddress a : lp.getDnsServers()) {
                if (server.isEmpty() || a instanceof Inet4Address) server = a.getHostAddress();
                if (a instanceof Inet4Address) break;
            }
            if (!server.isEmpty()) {
                i.dns = server;
                i.vpnDns = n == vpn;
                i.privateDns = Build.VERSION.SDK_INT >= 28 && lp.isPrivateDnsActive();
                return;
            }
        }
    }

    private static String firstIpv4(LinkProperties lp) {
        String any = "";
        for (LinkAddress a : lp.getLinkAddresses()) {
            if (a.getAddress() instanceof Inet4Address) return a.getAddress().getHostAddress();
            if (any.isEmpty() && !a.getAddress().isLinkLocalAddress()) any = a.getAddress().getHostAddress();
        }
        return any;
    }

    /** Many TVs don't let apps read this; 0 then. */
    private static int ethernetSpeed(String iface) {
        if (iface == null || !iface.matches("[A-Za-z0-9_]+")) return 0;
        try (BufferedReader r = new BufferedReader(new FileReader("/sys/class/net/" + iface + "/speed"))) {
            return Math.max(0, Integer.parseInt(r.readLine().trim()));
        } catch (Exception e) {
            return 0;
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Names
    // ---------------------------------------------------------------------------------------------

    /** "Wi-Fi 6", "Wi-Fi 6E" (Wi-Fi 6 on the 6 GHz band), or plain "Wi-Fi" when it isn't known. */
    static String wifiName(int standard, int frequency) {
        switch (standard) {
            case 4: return "Wi-Fi 4";
            case 5: return "Wi-Fi 5";
            case 6: return "6 GHz".equals(band(frequency)) ? "Wi-Fi 6E" : "Wi-Fi 6";
            case 8: return "Wi-Fi 7"; // 7 is WiGig (802.11ad)
            default: return "Wi-Fi";
        }
    }

    private static String wifiTechnicalName(int standard) {
        switch (standard) {
            case 4: return " (802.11n)";
            case 5: return " (802.11ac)";
            case 6: return " (802.11ax)";
            case 8: return " (802.11be)";
            default: return "";
        }
    }

    static String band(int mhz) {
        if (mhz >= 2400 && mhz < 2500) return "2.4 GHz";
        if (mhz >= 4900 && mhz < 5925) return "5 GHz";
        if (mhz >= 5925 && mhz <= 7125) return "6 GHz";
        return "";
    }

    static String connectionName(Context c, Info i) {
        if (i.ethernet) return I18n.resourceString(c, R.string.network_ethernet);
        if (i.wifi) return wifiName(i.standard, i.frequency);
        return I18n.resourceString(c, i.connected ? R.string.network_connected : R.string.network_not_connected);
    }

    private static String speed(Context c, Info i) {
        return i.linkMbps > 0 ? i.linkMbps + " Mbps" : I18n.resourceString(c, R.string.network_not_reported);
    }

    private static String orDash(String s) {
        return s == null || s.isEmpty() ? "\u2014" : s;
    }

    // ---------------------------------------------------------------------------------------------
    // Public address
    // ---------------------------------------------------------------------------------------------

    private static String publicIp = "";
    private static String publicFor = "";
    private static long publicAt;
    private static boolean publicLoading;

    /** Main thread. The address for this connection, or a word saying why there is none yet. */
    private static String publicText(Context c, Info i) {
        if (!i.connected) return orDash("");
        if (i.signature().equals(publicFor) && !publicIp.isEmpty()) return publicIp;
        return I18n.resourceString(c, publicLoading || !i.signature().equals(publicFor)
                ? R.string.network_checking : R.string.network_unavailable);
    }

    /** Main thread. Looks the address up when needed, then runs {@code changed}. */
    private static void refreshPublic(Info i, Runnable changed) {
        if (!i.connected || publicLoading) return;
        final String sig = i.signature();
        long age = SystemClock.elapsedRealtime() - publicAt;
        if (sig.equals(publicFor) && age < (publicIp.isEmpty() ? PUBLIC_RETRY_MS : PUBLIC_TTL_MS)) return;
        publicLoading = true;
        EXEC.execute(() -> {
            String found = "";
            for (String u : PUBLIC_IP_URLS) {
                found = fetchIp(u);
                if (!found.isEmpty()) break;
            }
            final String ip = found;
            MAIN.post(() -> {
                publicLoading = false;
                publicIp = ip;
                publicFor = sig;
                publicAt = SystemClock.elapsedRealtime();
                changed.run();
            });
        });
    }

    private static String fetchIp(String url) {
        HttpsURLConnection con = null;
        try {
            con = (HttpsURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(6000);
            con.setReadTimeout(6000);
            con.setUseCaches(false);
            byte[] buf = new byte[64];
            int len = 0;
            try (InputStream in = con.getInputStream()) {
                for (int r; len < buf.length && (r = in.read(buf, len, buf.length - len)) > 0; ) len += r;
            }
            return validIp(new String(buf, 0, len, "US-ASCII"));
        } catch (Exception e) {
            return "";
        } finally {
            if (con != null) con.disconnect();
        }
    }

    /** The answer is shown on screen, so accept nothing but an IPv4 address. */
    static String validIp(String s) {
        String t = s.trim();
        if (!t.matches("\\d{1,3}(\\.\\d{1,3}){3}")) return "";
        for (String part : t.split("\\.")) if (Integer.parseInt(part) > 255) return "";
        return t;
    }

    // ---------------------------------------------------------------------------------------------
    // Tile
    // ---------------------------------------------------------------------------------------------

    static View createCard(final MainActivity host) {
        final FrameLayout card = HomeDashboard.createBaseGlassCard(host, 0xFF38BDF8);
        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);

        LinearLayout head = new LinearLayout(host);
        head.setGravity(Gravity.CENTER_VERTICAL);
        final TextView title = new TextView(host);
        HomeDashboard.styleUnifiedWidgetHeader(host, null, title, I18n.resourceString(host, R.string.network_title));
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final ImageView shield = new ImageView(host);
        int ss = HomeDashboard.dp(host, 14);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ss, ss);
        slp.leftMargin = HomeDashboard.dp(host, 6);
        head.addView(shield, slp);
        final TextView vpnTv = new TextView(host);
        vpnTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        vpnTv.setTypeface(Ui.font(host, "semibold"));
        vpnTv.setSingleLine(true);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.leftMargin = HomeDashboard.dp(host, 4);
        head.addView(vpnTv, vlp);
        col.addView(head);

        final TextView internetTv = new TextView(host), localTv = new TextView(host);
        final TextView speedTv = new TextView(host), dnsTv = new TextView(host);
        col.addView(gridRow(host, R.string.network_internet_speed, internetTv, R.string.network_local_ip, localTv),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        col.addView(gridRow(host, R.string.network_link_speed, speedTv, R.string.network_dns, dnsTv),
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        card.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final Info[] shown = {null};
        final Runnable bind = () -> {
            Info i = shown[0];
            if (i == null) return;
            String b = i.wifi ? band(i.frequency) : "";
            title.setText(I18n.resourceString(host, R.string.network_title).toUpperCase(I18n.locale(host))
                    + " \u00b7 " + connectionName(host, i) + (b.isEmpty() ? "" : " \u00b7 " + b));
            shield.setImageBitmap(Glyphs.get(i.vpn ? "shield" : "shield_off", ss, i.vpn ? GREEN : RED));
            vpnTv.setText(I18n.resourceString(host, i.vpn ? R.string.network_vpn_on : R.string.network_vpn_off));
            vpnTv.setTextColor(i.vpn ? GREEN : RED);
            SpeedTest.Result last = SpeedTest.last(host, i.network());
            label(internetTv).setText(I18n.resourceString(host, R.string.network_internet_speed)
                    + (last == null ? "" : " \u00b7 " + (last.vpn ? I18n.resourceString(host, R.string.network_via_vpn) : when(host, last.at))));
            internetTv.setText(last == null ? I18n.resourceString(host, R.string.network_not_tested) : speeds(last));
            localTv.setText(orDash(i.localIp));
            label(speedTv).setText(I18n.resourceString(host, i.wifi ? R.string.network_wifi_link : R.string.network_link_speed));
            speedTv.setText(i.linkMbps > 0 ? i.linkMbps + " Mbps" : orDash(""));
            dnsTv.setText(orDash(i.dns));
        };
        final Runnable refresh = () -> EXEC.execute(() -> {
            final Info i;
            try {
                i = read(host.getApplicationContext());
            } catch (Exception e) { // a TV that refuses one of these: keep what is shown
                android.util.Log.w("tvOSLauncher", "Network widget could not read the connection", e);
                return;
            }
            MAIN.post(() -> {
                shown[0] = i;
                bind.run();
            });
        });
        refresh.run();
        HomeDashboard.registerCardRefresher(card, refresh);
        card.addOnAttachStateChangeListener(new Watcher(host.getApplicationContext(), refresh));
        card.setOnClickListener(v -> {
            Clicks.select(host);
            showDetails(host, bind);
        });
        return card;
    }

    private static View gridRow(MainActivity host, int leftLabel, TextView left, int rightLabel, TextView right) {
        LinearLayout row = new LinearLayout(host);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(cell(host, leftLabel, left), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rlp.leftMargin = HomeDashboard.dp(host, 8);
        row.addView(cell(host, rightLabel, right), rlp);
        return row;
    }

    /** The small text above a value made by {@link #cell}. */
    private static TextView label(TextView value) {
        return (TextView) ((ViewGroup) value.getParent()).getChildAt(0);
    }

    /** "↓212 ↑41 Mbps" */
    static String speeds(SpeedTest.Result r) {
        return "\u2193" + SpeedTest.number(r.down) + " \u2191" + SpeedTest.number(r.up) + " Mbps";
    }

    /** The time if it was today, otherwise the day. */
    private static String when(Context c, long at) {
        SimpleDateFormat day = new SimpleDateFormat("yyyyMMdd", java.util.Locale.US);
        boolean today = day.format(new Date(at)).equals(day.format(new Date()));
        String f = !today ? "MMM d" : Scenes.isClock24h(c) ? "HH:mm" : "h:mm a";
        return new SimpleDateFormat(f, I18n.locale(c)).format(new Date(at));
    }

    private static View cell(MainActivity host, int label, TextView value) {
        LinearLayout c = new LinearLayout(host);
        c.setOrientation(LinearLayout.VERTICAL);
        TextView l = new TextView(host);
        l.setText(I18n.resourceString(host, label));
        l.setTextColor(0x99FFFFFF);
        l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8f);
        l.setIncludeFontPadding(false);
        l.setSingleLine(true);
        c.addView(l);
        value.setTextColor(Color.WHITE);
        value.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        value.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        value.setIncludeFontPadding(false);
        value.setSingleLine(true);
        value.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.topMargin = HomeDashboard.dp(host, 1);
        c.addView(value, vlp);
        return c;
    }

    /** Runs {@code refresh} on connection and VPN changes, only while the view is on screen. */
    private static final class Watcher extends ConnectivityManager.NetworkCallback
            implements View.OnAttachStateChangeListener {
        private final Context c;
        private final Runnable refresh;
        private boolean registered;

        Watcher(Context c, Runnable refresh) {
            this.c = c;
            this.refresh = refresh;
        }

        private void soon() {
            MAIN.removeCallbacks(refresh); // changes come in bursts
            MAIN.postDelayed(refresh, 700L);
        }

        @Override public void onAvailable(Network n) { soon(); }
        @Override public void onLost(Network n) { soon(); }
        @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities nc) { soon(); }
        @Override public void onLinkPropertiesChanged(Network n, LinkProperties lp) { soon(); }

        @Override
        public void onViewAttachedToWindow(View v) {
            if (registered) return;
            ConnectivityManager cm = c.getSystemService(ConnectivityManager.class);
            if (cm == null) return;
            try {
                // Requests leave VPNs out unless told otherwise.
                cm.registerNetworkCallback(new NetworkRequest.Builder()
                        .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(), this);
                registered = true;
            } catch (Exception e) {
                android.util.Log.w("tvOSLauncher", "Network widget can't watch for changes", e);
            }
            refresh.run();
        }

        @Override
        public void onViewDetachedFromWindow(View v) {
            MAIN.removeCallbacks(refresh);
            if (!registered) return;
            registered = false;
            try {
                c.getSystemService(ConnectivityManager.class).unregisterNetworkCallback(this);
            } catch (Exception ignored) { }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Details panel
    // ---------------------------------------------------------------------------------------------

    /** {@code closed} runs when the panel closes, so that the tile shows a new result. */
    static void showDetails(final MainActivity host, final Runnable closed) {
        final Dialog d = HomeDashboard.createNativeGlassDialog(host);
        LinearLayout panel = HomeDashboard.createModalContainer(host, HomeDashboard.dp(host, 460));
        TextView title = new TextView(host);
        title.setText(I18n.resourceString(host, R.string.network_title));
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        panel.addView(title);

        final TextView internet = detailRow(host, panel, R.string.network_internet_speed);
        final TextView ping = detailRow(host, panel, R.string.network_ping);
        final TextView vpn = detailRow(host, panel, R.string.network_vpn);
        final TextView connection = detailRow(host, panel, R.string.network_connection);
        final TextView speed = detailRow(host, panel, R.string.network_link_speed);
        final TextView local = detailRow(host, panel, R.string.network_local_ip);
        final TextView pub = detailRow(host, panel, R.string.network_public_ip);
        final TextView dns = detailRow(host, panel, R.string.network_dns);

        final Info[] shown = {null};
        final SpeedTest[] running = {null};
        final boolean[] failed = {false};
        final Runnable bind = () -> {
            Info i = shown[0];
            if (i == null) return;
            if (running[0] == null) {
                SpeedTest.Result last = SpeedTest.last(host, i.network());
                internet.setText(failed[0] ? I18n.resourceString(host, R.string.network_test_failed)
                        : last == null ? I18n.resourceString(host, R.string.network_not_tested)
                        : speeds(last) + "  \u00b7  " + when(host, last.at)
                        + (last.vpn ? "  \u00b7  " + I18n.resourceString(host, R.string.network_via_vpn) : ""));
                ping.setText(last == null || failed[0] ? orDash("") : last.pingMs + " ms  \u00b7  " + last.service);
            }
            vpn.setText(I18n.resourceString(host, i.vpn ? R.string.status_on : R.string.status_off));
            vpn.setTextColor(i.vpn ? GREEN : RED);
            connection.setText(connectionName(host, i) + (i.wifi ? wifiTechnicalName(i.standard)
                    + (band(i.frequency).isEmpty() ? "" : "  \u00b7  " + band(i.frequency)) : ""));
            speed.setText(speed(host, i));
            local.setText(orDash(i.localIp));
            pub.setText(publicText(host, i));
            dns.setText(orDash(i.dns) + (i.dns.isEmpty() ? "" : i.vpnDns
                    ? " " + I18n.resourceString(host, R.string.network_dns_vpn) : i.privateDns
                    ? " " + I18n.resourceString(host, R.string.network_dns_private) : ""));
        };
        final Runnable refresh = () -> EXEC.execute(() -> {
            final Info i;
            try {
                i = read(host.getApplicationContext());
            } catch (Exception e) {
                return;
            }
            MAIN.post(() -> {
                shown[0] = i;
                bind.run();
                refreshPublic(i, bind);
            });
        });
        panel.addOnAttachStateChangeListener(new Watcher(host.getApplicationContext(), refresh));

        final TextView test = HomeDashboard.createActionPill(host, I18n.resourceString(host, R.string.network_speed_test));
        test.setGravity(Gravity.CENTER);
        test.setOnClickListener(v -> {
            Clicks.select(host);
            Info i = shown[0];
            if (running[0] != null) {
                running[0].stop();
                running[0] = null;
                test.setText(I18n.resourceString(host, R.string.network_speed_test));
                bind.run();
                return;
            }
            if (i == null || !i.connected) return;
            failed[0] = false;
            final String network = i.network();
            final boolean overVpn = i.vpn;
            running[0] = new SpeedTest(host, network + (overVpn ? "|vpn" : ""), new SpeedTest.Listener() {
                @Override public void onProgress(SpeedTest.Phase phase, double mbps) {
                    String s = I18n.resourceString(host, phase == SpeedTest.Phase.PING ? R.string.network_testing_ping
                            : phase == SpeedTest.Phase.DOWNLOAD ? R.string.network_testing_download : R.string.network_testing_upload);
                    internet.setText(mbps > 0 ? s + "  " + SpeedTest.number(mbps) + " Mbps" : s);
                }

                @Override public void onDone(SpeedTest.Result r) {
                    running[0] = null;
                    Info n = shown[0];
                    // A test that began on another network, or before the VPN changed, says nothing useful.
                    boolean same = n != null && n.network().equals(network) && n.vpn == overVpn;
                    failed[0] = r == null || !same;
                    if (!failed[0]) {
                        r.network = network;
                        r.vpn = overVpn;
                        SpeedTest.save(host, r);
                    }
                    test.setText(I18n.resourceString(host, R.string.network_test_again));
                    bind.run();
                }
            });
            ping.setText(orDash(""));
            test.setText(I18n.resourceString(host, R.string.network_stop_test));
            running[0].start();
        });
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = HomeDashboard.dp(host, 14);
        panel.addView(test, tlp);
        panel.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { }

            @Override public void onViewDetachedFromWindow(View v) {
                if (running[0] != null) running[0].stop();
                running[0] = null;
                closed.run();
            }
        });

        LinearLayout buttons = new LinearLayout(host);
        TextView wifi = HomeDashboard.createActionPill(host, I18n.resourceString(host, R.string.network_open_settings));
        wifi.setOnClickListener(v -> {
            d.dismiss();
            Intent i = new Intent(Settings.ACTION_WIFI_SETTINGS);
            host.startSafe(i.resolveActivity(host.getPackageManager()) != null ? i : new Intent(Settings.ACTION_SETTINGS));
        });
        buttons.addView(wifi, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final List<String[]> vpnApps = launchableVpnApps(host);
        if (!vpnApps.isEmpty()) {
            TextView open = HomeDashboard.createActionPill(host, vpnApps.size() == 1
                    ? I18n.resourceString(host, R.string.network_open_app, vpnApps.get(0)[1])
                    : I18n.resourceString(host, R.string.network_open_vpn));
            open.setOnClickListener(v -> {
                d.dismiss();
                if (vpnApps.size() == 1) {
                    launch(host, vpnApps.get(0)[0]);
                    return;
                }
                List<String> labels = new ArrayList<>();
                List<Runnable> actions = new ArrayList<>();
                for (final String[] a : vpnApps) {
                    labels.add(a[1]);
                    actions.add(() -> launch(host, a[0]));
                }
                View anchor = host.getCurrentFocus();
                host.showMenu(anchor != null ? anchor : host.root,
                        I18n.resourceString(host, R.string.network_open_vpn), labels, actions, -1);
            });
            LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            olp.leftMargin = HomeDashboard.dp(host, 10);
            buttons.addView(open, olp);
        }
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = HomeDashboard.dp(host, 8);
        panel.addView(buttons, blp);

        refresh.run();
        HomeDashboard.presentNativeGlassDialog(host, d, panel);
        test.requestFocus();
    }

    private static TextView detailRow(MainActivity host, LinearLayout panel, int label) {
        LinearLayout r = new LinearLayout(host);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(HomeDashboard.dp(host, 12), HomeDashboard.dp(host, 7), HomeDashboard.dp(host, 12), HomeDashboard.dp(host, 7));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(HomeDashboard.dp(host, 10));
        bg.setColor(0x14FFFFFF);
        r.setBackground(bg);
        TextView l = new TextView(host);
        l.setText(I18n.resourceString(host, label));
        l.setTextColor(0xCCFFFFFF);
        l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        r.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = new TextView(host);
        v.setTextColor(Color.WHITE);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        v.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        v.setSingleLine(true);
        r.addView(v);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = HomeDashboard.dp(host, 5);
        panel.addView(r, lp);
        return v;
    }

    /** Package and name of each VPN app that can be opened. */
    private static List<String[]> launchableVpnApps(Context c) {
        PackageManager pm = c.getPackageManager();
        List<String[]> out = new ArrayList<>();
        for (String p : Maintenance.vpnApps(c)) {
            if (launchIntent(pm, p) == null) continue;
            try {
                out.add(new String[] {p, pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString()});
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        java.util.Collections.sort(out, (a, b) -> a[1].compareToIgnoreCase(b[1]));
        return out;
    }

    private static Intent launchIntent(PackageManager pm, String pkg) {
        Intent i = pm.getLeanbackLaunchIntentForPackage(pkg);
        return i != null ? i : pm.getLaunchIntentForPackage(pkg);
    }

    private static void launch(MainActivity host, String pkg) {
        Intent i = launchIntent(host.getPackageManager(), pkg);
        if (i == null) return;
        PinLock.guardAppLaunch(host, pkg, null, () -> host.startSafe(i));
    }
}
