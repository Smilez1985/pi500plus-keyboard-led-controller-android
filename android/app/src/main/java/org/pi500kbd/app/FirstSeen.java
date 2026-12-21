package org.pi500kbd.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Remembers the firmware version the keyboard had when the app saw it for the first time
 * ("factory state" of this particular device — units shipped with 1.11, later ones may
 * already have 1.20).
 */
public final class FirstSeen {

    private static final String PREFS = "pi500prefs";
    private static final String KEY = "first_firmware";

    private FirstSeen() {
    }

    public static String get(Context ctx) {
        if (ctx == null) {
            return null;
        }
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String v = p.getString(KEY, null);
        return (v == null || v.isEmpty()) ? null : v;
    }

    /** Records the version only once (the very first time a keyboard version is known). */
    public static void record(Context ctx, String version) {
        if (ctx == null || version == null || version.isEmpty() || get(ctx) != null) {
            return;
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY, version).apply();
    }
}
