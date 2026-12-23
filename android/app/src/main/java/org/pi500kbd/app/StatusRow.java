package org.pi500kbd.app;

import java.util.Arrays;
import java.util.Locale;

/**
 * 10.8: the F1-F12 status row — pure helpers (no Android calls, unit-tested).
 *
 * A broadcast carries one colour for the whole row ({@code color=#RRGGBB}) or up
 * to twelve colours, one per F-key ({@code colors=#RRGGBB,#RRGGBB,...}). The
 * colours are converted into the keyboard's HSV scale (0..255, QMK hue steps:
 * 0..255 over 0..360 degrees).
 */
public final class StatusRow {

    public static final int SLOTS = 12;
    /** VIA keycode of F1; F2..F12 follow up to 0x45. */
    private static final int VIA_F1 = 0x3A;

    private StatusRow() {
    }

    /**
     * LED index of F1..F12, in slot order (0 = F1). A key the keymap does not
     * carry stays -1.
     */
    public static int[] fKeyLeds(int[] keycodes) {
        int[] out = new int[SLOTS];
        Arrays.fill(out, -1);
        if (keycodes == null) {
            return out;
        }
        for (int i = 0; i < keycodes.length; i++) {
            int kc = keycodes[i];
            if (kc >= VIA_F1 && kc < VIA_F1 + SLOTS) {
                int slot = kc - VIA_F1;
                if (out[slot] < 0) {
                    out[slot] = i;
                }
            }
        }
        return out;
    }

    /**
     * Parses a colour: {@code #RRGGBB}, {@code RRGGBB} or {@code #RGB} (short form)
     * to 0xRRGGBB. Returns -1 for an empty string; IllegalArgumentException for
     * anything else.
     */
    public static int parseHex(String s) {
        if (s == null) {
            return -1;
        }
        String t = s.trim();
        if (t.isEmpty() || "-".equals(t) || "_".equals(t)) {
            return -1;
        }
        if (t.startsWith("#")) {
            t = t.substring(1);
        }
        if (t.length() == 3) {
            StringBuilder sb = new StringBuilder(6);
            for (int i = 0; i < 3; i++) {
                sb.append(t.charAt(i)).append(t.charAt(i));
            }
            t = sb.toString();
        }
        if (t.length() != 6) {
            throw new IllegalArgumentException("Farbe nicht #RRGGBB: " + s);
        }
        try {
            return Integer.parseInt(t, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Farbe nicht hex: " + s);
        }
    }

    /** RGB (0xRRGGBB) to the keyboard's HSV scale: {hue 0..255, sat 0..255, val 0..255}. */
    public static int[] rgbToHsv255(int rgb) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        int max = Math.max(r, Math.max(g, b));
        int min = Math.min(r, Math.min(g, b));
        int d = max - min;
        float hue;
        if (d == 0) {
            hue = 0f;
        } else if (max == r) {
            hue = 60f * (((float) (g - b) / d) % 6f);
        } else if (max == g) {
            hue = 60f * (((float) (b - r) / d) + 2f);
        } else {
            hue = 60f * (((float) (r - g) / d) + 4f);
        }
        if (hue < 0) {
            hue += 360f;
        }
        int h = (int) Math.round(hue * 255.0 / 360.0) % 256;
        int s = max == 0 ? 0 : (int) Math.round(d * 255.0 / max);
        int v = max;
        return new int[]{h, s, v};
    }

    /**
     * Reads the two broadcast extras into 12 slots (index 0 = F1), each either
     * an HSV triple or null (leave the key unchanged).
     *
     * {@code colors} (comma-separated, up to 12) wins over {@code color} slot by
     * slot; an empty item in {@code colors} keeps that key unchanged, so the two
     * forms can be mixed: colour for the whole row, overridden on single keys.
     */
    public static int[][] slots(String color, String colors) {
        int[][] out = new int[SLOTS][];
        int row = parseHex(color);
        if (row >= 0) {
            int[] hsv = rgbToHsv255(row);
            for (int i = 0; i < SLOTS; i++) {
                out[i] = hsv;
            }
        }
        if (colors != null) {
            String[] parts = colors.split(",", -1);
            for (int i = 0; i < parts.length && i < SLOTS; i++) {
                String p = parts[i].trim();
                if (p.isEmpty() || "-".equals(p) || "_".equals(p)) {
                    continue;
                }
                out[i] = rgbToHsv255(parseHex(p));
            }
        }
        return out;
    }

    /** True when at least one slot carries a colour. */
    public static boolean hasAny(int[][] slots) {
        if (slots == null) {
            return false;
        }
        for (int[] s : slots) {
            if (s != null) {
                return true;
            }
        }
        return false;
    }
}
