package com.techgenius.tvoslauncher;

import android.content.Context;
import android.content.SharedPreferences;
import android.provider.Settings;
import java.io.File;

/** Clears what a removed feature left on the TV. */
final class RemovedFeatures {
    private RemovedFeatures() { }

    /** Presentation mode (removed in 1.1.5): its slides, uploads, pairing codes and settings. Runs once. */
    static void cleanUp(Context context) {
        Context c = context.getApplicationContext();
        SharedPreferences done = c.getSharedPreferences("removed_features", Context.MODE_PRIVATE);
        if (done.getBoolean("presentation", false)) return;
        new Thread(() -> {
            c.deleteDatabase("signage.db");
            deleteAll(new File(c.getFilesDir(), "media"));
            deleteAll(new File(c.getCacheDir(), "uploads"));
            for (String name : new String[] {"presentation", "present_pairing"}) {
                c.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit();
            }
            done.edit().putBoolean("presentation", true).apply();
        }, "removed-features").start();
    }

    /**
     * Versions before 1.1.8.1 let every app on the box use Android's blocked internal features, for the
     * volume button fix. The fix does not need it, so the normal protection is put back. Runs once.
     */
    static void restoreHiddenApiPolicy(Context context) {
        Context c = context.getApplicationContext();
        SharedPreferences done = c.getSharedPreferences("removed_features", Context.MODE_PRIVATE);
        if (done.getBoolean("hidden_api_policy", false) || !LocalAdb.hasWriteSecureSettings(c)) return;
        try {
            for (String k : new String[] {"hidden_api_policy", "hidden_api_policy_p_apps", "hidden_api_policy_pre_p_apps"}) {
                // Writing null is how an app clears a setting; -1 also means "Android decides".
                if ("1".equals(Settings.Global.getString(c.getContentResolver(), k))
                        && !Settings.Global.putString(c.getContentResolver(), k, null)) {
                    Settings.Global.putInt(c.getContentResolver(), k, -1);
                }
            }
            done.edit().putBoolean("hidden_api_policy", true).apply();
        } catch (Throwable t) {
            android.util.Log.w("tvOSLauncher", "Could not put the hidden API protection back", t);
        }
    }

    private static void deleteAll(File f) {
        File[] inside = f.listFiles();
        if (inside != null) for (File x : inside) deleteAll(x);
        f.delete();
    }
}
