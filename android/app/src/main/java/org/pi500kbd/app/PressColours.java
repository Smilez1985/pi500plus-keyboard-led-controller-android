package org.pi500kbd.app;

import android.content.Context;

import java.util.HashMap;
import java.util.Map;

/** Per-key press colours (HSV 0..255), stored in the app prefs as "idx,h,s,v;...". */
public final class PressColours {

    private static final String PREFS = "pi500prefs";
    private static final String KEY = "press_colors";

    private static Map<Integer, int[]> cache;

    private PressColours() {
    }

    /** In-memory cache (loaded once from prefs; updated by set/clear). */
    public static synchronized Map<Integer, int[]> cached(Context ctx) {
        if (cache == null) {
            cache = load(ctx);
        }
        return cache;
    }

    public static Map<Integer, int[]> load(Context ctx) {
        Map<Integer, int[]> out = new HashMap<>();
        String s = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "");
        if (s == null || s.isEmpty()) {
            return out;
        }
        for (String part : s.split(";")) {
            String[] p = part.split(",");
            if (p.length == 4) {
                try {
                    out.put(Integer.parseInt(p[0]),
                            new int[]{Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3])});
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return out;
    }

    public static int[] get(Context ctx, int idx) {
        return cached(ctx).get(idx);
    }

    public static void set(Context ctx, int idx, int h, int s, int v) {
        Map<Integer, int[]> m = cached(ctx);
        m.put(idx, new int[]{h, s, v});
        save(ctx, m);
    }

    /** Copy of all press colours (for saving them into a preset). */
    public static Map<Integer, int[]> all(Context ctx) {
        return new HashMap<>(cached(ctx));
    }

    /** Replaces all press colours at once (loading a preset / importing a file). */
    public static void replaceAll(Context ctx, Map<Integer, int[]> m) {
        Map<Integer, int[]> c = cached(ctx);
        c.clear();
        if (m != null) {
            for (Map.Entry<Integer, int[]> e : m.entrySet()) {
                c.put(e.getKey(), e.getValue().clone());
            }
        }
        save(ctx, c);
    }

    public static void clear(Context ctx) {
        cached(ctx).clear();
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply();
    }

    private static void save(Context ctx, Map<Integer, int[]> m) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Integer, int[]> e : m.entrySet()) {
            if (sb.length() > 0) {
                sb.append(';');
            }
            int[] c = e.getValue();
            sb.append(e.getKey()).append(',').append(c[0]).append(',').append(c[1]).append(',').append(c[2]);
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, sb.toString()).apply();
    }
}
