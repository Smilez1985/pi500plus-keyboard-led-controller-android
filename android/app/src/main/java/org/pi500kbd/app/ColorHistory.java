package org.pi500kbd.app;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;

/** Last 10 self-mixed colours (HSV 0..255) for the "recently used" palette. */
public final class ColorHistory {

    private static final String PREFS = "pi500prefs";
    private static final String KEY = "color_history";
    private static final int MAX = 10;

    private ColorHistory() {
    }

    public static List<int[]> get(Context ctx) {
        List<int[]> out = new ArrayList<>();
        String s = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "");
        if (s == null || s.isEmpty()) {
            return out;
        }
        for (String part : s.split(";")) {
            String[] p = part.split(",");
            if (p.length == 3) {
                try {
                    out.add(new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])});
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return out;
    }

    public static void add(Context ctx, int h, int s, int v) {
        if (v == 0) {
            return;   // off/black is not worth remembering
        }
        List<int[]> list = get(ctx);
        // drop near-duplicates (same colour within a small tolerance)
        for (int i = list.size() - 1; i >= 0; i--) {
            int[] c = list.get(i);
            int dh = Math.abs(c[0] - h);
            dh = Math.min(dh, 256 - dh);
            if (dh <= 2 && Math.abs(c[1] - s) <= 4 && Math.abs(c[2] - v) <= 6) {
                list.remove(i);
            }
        }
        list.add(0, new int[]{h, s, v});
        while (list.size() > MAX) {
            list.remove(list.size() - 1);
        }
        StringBuilder sb = new StringBuilder();
        for (int[] c : list) {
            if (sb.length() > 0) {
                sb.append(';');
            }
            sb.append(c[0]).append(',').append(c[1]).append(',').append(c[2]);
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, sb.toString()).apply();
    }
}
