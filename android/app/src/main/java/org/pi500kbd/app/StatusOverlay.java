package org.pi500kbd.app;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * 10.8: a temporary colour layer on the F1-F12 LEDs (agent mesh status).
 *
 * One broadcast sets the row, a second takes it back. The first set remembers
 * what the keyboard showed before (the twelve LED colours and the preset the
 * keyboard was on), so "zurueck" restores exactly that — including a firmware
 * effect that was running before, and a software mix the service was showing.
 *
 * The layer is temporary: an action from the app UI that writes colours ends it
 * ({@link #discard(Context)}).
 *
 * Blocking (HID): call off the UI thread.
 */
public final class StatusOverlay {

    public static final String ACTION_SET = "org.pi500kbd.action.STATUS_SET";
    public static final String ACTION_CLEAR = "org.pi500kbd.action.STATUS_CLEAR";
    /** Extra: one colour for the whole row, "#RRGGBB". */
    public static final String EXTRA_COLOR = "color";
    /** Extra: comma-separated colours for F1..F12 ("-" or empty keeps a key unchanged). */
    public static final String EXTRA_COLORS = "colors";

    private static final String PREFS = "pi500prefs";
    private static final String K_ALLOWED = "status_allowed";
    private static final String K_ACTIVE = "status_active";
    private static final String K_BASE = "status_base";
    private static final String K_PREV_INDEX = "status_prev_index";
    private static final String K_PREV_RAW = "status_prev_raw";

    /** Result strings of set/clear: "gesetzt", "zurueck" or "fehler: ...". */
    private StatusOverlay() {
    }

    public static synchronized boolean isActive(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(K_ACTIVE, false);
    }

    /** The Info-tab switch: may broadcasts colour the status row? Default on (0.32.11). */
    public static synchronized boolean isAllowed(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(K_ALLOWED, true);
    }

    public static synchronized void setAllowed(Context ctx, boolean allowed) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(K_ALLOWED, allowed).apply();
    }

    /**
     * Shows the status colours on the F1-F12 row.
     *
     * @return "gesetzt" on success, otherwise "fehler: <Grund>"
     */
    public static synchronized String set(Context ctx, String color, String colors) {
        try {
            if (!isAllowed(ctx)) {
                return "fehler: Status-Zeile ist aus (Info-Tab)";
            }
            int[][] slots;
            try {
                slots = StatusRow.slots(color, colors);
            } catch (IllegalArgumentException e) {
                return "fehler: " + e.getMessage();
            }
            if (!StatusRow.hasAny(slots)) {
                return "fehler: keine Farbe (color=#RRGGBB oder colors=#RRGGBB,...)";
            }
            if (!ready(ctx)) {
                return "fehler: Tastatur nicht erreichbar";
            }
            int[] leds = StatusRow.fKeyLeds(Keyboard.getKeycodes());
            boolean any = false;
            for (int i = 0; i < StatusRow.SLOTS; i++) {
                if (slots[i] != null && leds[i] >= 0) {
                    any = true;
                }
            }
            if (!any) {
                return "fehler: keine F-Tasten im Tastenbild";
            }
            Keyboard.currentEffect();               // also refreshes Keyboard.lightingOff
            if (Keyboard.isLightingOff()) {
                return "fehler: Licht ist aus";
            }
            SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            boolean active = sp.getBoolean(K_ACTIVE, false);
            int size = Keyboard.getLeds().size();
            int[] cur = Keyboard.getCachedDirect();
            if (cur == null || cur.length < size * 3) {
                cur = Keyboard.readDirectLeds();
            }
            if (cur == null || cur.length < size * 3) {
                return "fehler: LED-Farben nicht lesbar";
            }
            String base = "";
            int prevIdx = -1;
            byte[] prevRaw = null;
            if (!active) {
                // Remember what the keyboard showed before we touch it.
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < StatusRow.SLOTS; i++) {
                    int idx = leds[i];
                    if (idx < 0 || idx * 3 + 2 >= cur.length) {
                        continue;
                    }
                    if (sb.length() > 0) {
                        sb.append(';');
                    }
                    sb.append(idx).append(',').append(cur[idx * 3]).append(',')
                            .append(cur[idx * 3 + 1]).append(',').append(cur[idx * 3 + 2]);
                }
                base = sb.toString();
                prevIdx = Keyboard.currentIndex();
                prevRaw = prevIdx >= 0 ? Keyboard.getPresetRaw(prevIdx) : null;
            }
            if (!Keyboard.ensureDirect()) {
                return "fehler: Direktmodus nicht erreichbar";
            }
            if (!active) {
                // Remember what the keyboard showed before we touch it.
                sp.edit().putBoolean(K_ACTIVE, true)
                        .putString(K_BASE, base)
                        .putInt(K_PREV_INDEX, prevIdx)
                        .putString(K_PREV_RAW, toHex(prevRaw))
                        .apply();
                if (LastState.MODE_MIX.equals(LastState.mode(ctx))) {
                    LightingService.stopMix(ctx);   // a running mix would overwrite the row
                }
            }
            int[] arr = cur.clone();
            for (int i = 0; i < StatusRow.SLOTS; i++) {
                int idx = leds[i];
                if (slots[i] == null || idx < 0 || idx * 3 + 2 >= arr.length) {
                    continue;
                }
                arr[idx * 3] = slots[i][0];
                arr[idx * 3 + 1] = slots[i][1];
                arr[idx * 3 + 2] = slots[i][2];
            }
            if (!Keyboard.sendDirectLeds(arr, true)) {
                return "fehler: Senden fehlgeschlagen";
            }
            return "gesetzt";
        } catch (Throwable t) {
            return "fehler: " + t;
        }
    }

    /**
     * Takes the status row back: restores the saved LED colours and the preset
     * the keyboard was on (a software mix is started again).
     *
     * @return "zurueck" on success, otherwise "fehler: <Grund>"
     */
    public static synchronized String clear(Context ctx) {
        try {
            SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (!sp.getBoolean(K_ACTIVE, false)) {
                return "zurueck";                    // nothing to take back
            }
            if (!ready(ctx)) {
                return "fehler: Tastatur nicht erreichbar";
            }
            int size = Keyboard.getLeds().size();
            int[] cur = Keyboard.getCachedDirect();
            if (cur == null || cur.length < size * 3) {
                cur = Keyboard.readDirectLeds();
            }
            if (cur == null || cur.length < size * 3) {
                return "fehler: LED-Farben nicht lesbar";
            }
            int[] arr = cur.clone();
            String base = sp.getString(K_BASE, "");
            if (base != null && !base.isEmpty()) {
                for (String part : base.split(";")) {
                    String[] p = part.split(",");
                    if (p.length != 4) {
                        continue;
                    }
                    try {
                        int idx = Integer.parseInt(p[0]);
                        if (idx * 3 + 2 >= arr.length) {
                            continue;
                        }
                        arr[idx * 3] = Integer.parseInt(p[1]);
                        arr[idx * 3 + 1] = Integer.parseInt(p[2]);
                        arr[idx * 3 + 2] = Integer.parseInt(p[3]);
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            boolean ok = Keyboard.sendDirectLeds(arr, true);
            // Put the keyboard's preset (firmware effect or saved preset) back.
            int prevIdx = sp.getInt(K_PREV_INDEX, -1);
            byte[] prevRaw = fromHex(sp.getString(K_PREV_RAW, ""));
            if (prevIdx >= 0 && prevRaw != null && prevRaw.length == 9) {
                int prevEff = (prevRaw[2] & 0xFF) | ((prevRaw[3] & 0xFF) << 8);
                Keyboard.setPresetRaw(prevRaw);
                ok &= Keyboard.setCurrentPresetIndex(prevIdx, false);
                if (prevEff != 1) {
                    Keyboard.forgetDirect();        // next ensureDirect() must switch again
                }
            }
            sp.edit().remove(K_ACTIVE).remove(K_BASE).remove(K_PREV_INDEX).remove(K_PREV_RAW).apply();
            if (LastState.MODE_MIX.equals(LastState.mode(ctx))) {
                LightingService.startMix(ctx, LastState.effect(ctx), LastState.preset(ctx));
            }
            return ok ? "zurueck" : "fehler: Senden fehlgeschlagen";
        } catch (Throwable t) {
            return "fehler: " + t;
        }
    }

    /** Ends the layer without touching the LEDs (the app UI is taking over the colours). */
    public static synchronized void discard(Context ctx) {
        if (ctx == null) {
            return;
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .remove(K_ACTIVE).remove(K_BASE).remove(K_PREV_INDEX).remove(K_PREV_RAW).apply();
    }

    /** Makes sure the keyboard is detected (LED geometry and keycodes cached). */
    private static boolean ready(Context ctx) {
        ShizukuShell.init(ctx);
        if (Keyboard.getLeds() == null || Keyboard.getLeds().isEmpty()
                || Keyboard.getKeycodes() == null) {
            if (!Keyboard.canControl()) {
                return false;
            }
            Keyboard.detect();
        }
        return Keyboard.getLeds() != null && !Keyboard.getLeds().isEmpty()
                && Keyboard.getKeycodes() != null;
    }

    private static String toHex(byte[] b) {
        if (b == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) {
            sb.append(String.format("%02x", x & 0xFF));
        }
        return sb.toString();
    }

    private static byte[] fromHex(String s) {
        if (s == null || s.length() % 2 != 0) {
            return null;
        }
        byte[] out = new byte[s.length() / 2];
        for (int i = 0; i < out.length; i++) {
            try {
                out[i] = (byte) Integer.parseInt(s.substring(i * 2, i * 2 + 2), 16);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return out;
    }
}
