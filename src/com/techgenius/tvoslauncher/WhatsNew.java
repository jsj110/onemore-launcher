/*
 * Part of OneMore Launcher. Copyright 2026 @yxeguy.
 * Licensed under the Apache License, Version 2.0 (see LICENSE and NOTICE).
 */
package com.techgenius.tvoslauncher;

import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * A short list of changes, shown once after an update. The text is in strings.xml: change whats_new_version and the
 * whats_new list together for a release worth telling people about.
 */
final class WhatsNew {
    private static final String K_SEEN = "seen";

    private WhatsNew() { }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("whats_new", Context.MODE_PRIVATE);
    }

    /** Also called for a new user, to whom nothing is new. */
    static void markSeen(Context c) {
        prefs(c).edit().putString(K_SEEN, c.getString(R.string.whats_new_version)).apply();
    }

    static boolean isDue(Context c) {
        return !c.getString(R.string.whats_new_version).equals(prefs(c).getString(K_SEEN, ""));
    }

    static void showIfDue(MainActivity host) {
        if (!isDue(host) || host.isFinishing()) return;
        markSeen(host);
        show(host);
    }

    static void show(MainActivity host) {
        final Dialog d = HomeDashboard.createNativeGlassDialog(host);
        LinearLayout panel = HomeDashboard.createModalContainer(host, HomeDashboard.dp(host, 460));
        TextView title = new TextView(host);
        title.setText(I18n.resourceString(host, R.string.whats_new_title, host.getString(R.string.whats_new_version)));
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        panel.addView(title);
        for (String s : host.getResources().getStringArray(R.array.whats_new)) {
            LinearLayout row = new LinearLayout(host);
            row.setBaselineAligned(false);
            TextView dot = new TextView(host);
            dot.setText("\u2022");
            dot.setTextColor(0xFF30D158);
            dot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
            row.addView(dot, new LinearLayout.LayoutParams(HomeDashboard.dp(host, 18), ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView t = new TextView(host);
            t.setText(s);
            t.setTextColor(0xFFF2F2F2);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            t.setLineSpacing(0f, 1.15f);
            row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = HomeDashboard.dp(host, 12);
            panel.addView(row, lp);
        }
        TextView ok = HomeDashboard.createActionPill(host, I18n.resourceString(host, R.string.text_ok));
        ok.setGravity(Gravity.CENTER);
        ok.setOnClickListener(v -> {
            Clicks.select(host);
            d.dismiss();
        });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.topMargin = HomeDashboard.dp(host, 20);
        panel.addView(ok, olp);
        HomeDashboard.presentNativeGlassDialog(host, d, panel);
        ok.requestFocus();
    }
}
