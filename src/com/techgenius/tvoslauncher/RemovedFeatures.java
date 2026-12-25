package com.techgenius.tvoslauncher;

import android.content.Context;
import android.content.SharedPreferences;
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

    private static void deleteAll(File f) {
        File[] inside = f.listFiles();
        if (inside != null) for (File x : inside) deleteAll(x);
        f.delete();
    }
}
