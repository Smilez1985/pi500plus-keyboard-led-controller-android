package org.pi500kbd.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.LocaleList;

import java.util.Locale;

/**
 * Manual language choice from the overflow menu. Empty = follow the system language
 * (default). Otherwise "de" or "en".
 */
public final class AppLanguage {

    private static final String PREFS = "pi500prefs";
    private static final String KEY = "language";

    private AppLanguage() {
    }

    /** Stored tag: "" (system), "de" or "en". */
    public static String get(Context ctx) {
        if (ctx == null) {
            return "";
        }
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String v = p.getString(KEY, "");
        return v == null ? "" : v;
    }

    public static void set(Context ctx, String tag) {
        if (ctx == null) {
            return;
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY, tag == null ? "" : tag).apply();
    }

    /** Wraps a context so that resources load in the chosen language (system if empty). */
    public static Context wrap(Context base) {
        String tag = get(base);
        if (tag.isEmpty()) {
            return base;
        }
        Locale locale = new Locale(tag);
        Locale.setDefault(locale);
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        cfg.setLocale(locale);
        cfg.setLocales(new LocaleList(locale));
        return base.createConfigurationContext(cfg);
    }
}
