package org.pi500kbd.app;

import android.content.Context;

/** 8.5: effect tempo (QMK speed 0..255) shared by the slider, firmware presets and software frames. */
public final class EffectTempo {

    private static final String PREFS = "pi500prefs";
    private static final String KEY = "effect_speed";

    private EffectTempo() {
    }

    public static int get(Context ctx) {
        if (ctx == null) {
            return SoftwareEffect.Engine.SPEED;
        }
        int v = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(KEY, SoftwareEffect.Engine.SPEED);
        return Math.max(0, Math.min(255, v));
    }

    public static void set(Context ctx, int speed) {
        if (ctx == null) {
            return;
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY, Math.max(0, Math.min(255, speed))).apply();
    }
}
