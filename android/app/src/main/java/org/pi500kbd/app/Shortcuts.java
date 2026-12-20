package org.pi500kbd.app;

import android.content.Context;

/** Persistent key combination for the light on/off shortcut (Linux evdev key codes). */
public final class Shortcuts {

    private static final String PREFS = "pi500prefs";
    private static final String KEY_ONOFF = "shortcut_onoff";
    private static final String DEFAULT_ONOFF = "29,56,64";   // Ctrl + Alt + F6

    private Shortcuts() {
    }

    public static int[] get(Context ctx) {
        String s = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_ONOFF, DEFAULT_ONOFF);
        return parse(s);
    }

    public static void set(Context ctx, int[] codes) {
        int[] sorted = codes.clone();
        java.util.Arrays.sort(sorted);
        StringBuilder sb = new StringBuilder();
        for (int c : sorted) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(c);
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY_ONOFF, sb.toString()).apply();
    }

    public static String describe(int[] codes) {
        StringBuilder sb = new StringBuilder();
        for (int c : codes) {
            if (sb.length() > 0) {
                sb.append('+');
            }
            sb.append(InputListener.name(c));
        }
        return sb.toString();
    }

    private static int[] parse(String s) {
        if (s == null || s.trim().isEmpty()) {
            s = DEFAULT_ONOFF;
        }
        String[] parts = s.split(",");
        int n = 0;
        int[] tmp = new int[parts.length];
        for (String p : parts) {
            try {
                tmp[n++] = Integer.parseInt(p.trim());
            } catch (NumberFormatException ignored) {
            }
        }
        int[] out = new int[n];
        System.arraycopy(tmp, 0, out, 0, n);
        return out;
    }
}
