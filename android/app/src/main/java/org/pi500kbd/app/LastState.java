package org.pi500kbd.app;

import android.content.Context;

/** Remembers the last kept lighting state (effect or preset mix) across app starts. */
public final class LastState {

    private static final String PREFS = "pi500prefs";
    private static final String MODE = "state_mode";
    private static final String EFFECT = "state_effect";
    private static final String PRESET = "state_preset";

    public static final String MODE_EFFECT = "effect";
    public static final String MODE_MIX = "mix";
    public static final String MODE_DIRECT = "direct";

    private LastState() {
    }

    public static void saveEffect(Context ctx, int effectId) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(MODE, MODE_EFFECT)
                .putInt(EFFECT, effectId)
                .putString(PRESET, "")
                .apply();
    }

    public static void saveMix(Context ctx, int effectId, String preset) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(MODE, MODE_MIX)
                .putInt(EFFECT, effectId)
                .putString(PRESET, preset == null ? "" : preset)
                .apply();
    }

    public static void saveDirect(Context ctx) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(MODE, MODE_DIRECT)
                .apply();
    }

    public static String mode(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(MODE, "");
    }

    public static int effect(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(EFFECT, -1);
    }

    public static String preset(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(PRESET, "");
    }
}
