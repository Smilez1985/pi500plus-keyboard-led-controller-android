package org.pi500kbd.app;

import android.content.Context;

import java.util.HashMap;
import java.util.Map;

/** Per-key press colours (HSV 0..255), stored in the app prefs as "idx,h,s,v;...". */
public final class PressColours {

    private static final String PREFS = "pi500prefs";
    private static final String KEY = "press_colors";

    private PressColours() {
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
        return load(ctx).get(idx);
    }

    public static void set(Context ctx, int idx, int h, int s, int v) {
        Map<Integer, int[]> m = load(ctx);
        m.put(idx, new int[]{h, s, v});
        save(ctx, m);
    }

    public static void clear(Context ctx) {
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
