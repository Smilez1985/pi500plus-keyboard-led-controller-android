package org.pi500kbd.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import java.util.List;

/** Draws a small preview picture for a firmware effect from the LED geometry (no images). */
public final class EffectThumb {

    private static final java.util.Map<Integer, Bitmap> CACHE = new java.util.HashMap<>();
    private static final java.util.Map<Integer, Bitmap> PATTERN_CACHE = new java.util.HashMap<>();

    private EffectThumb() {
    }

    public static Bitmap make(List<Keyboard.Led> leds, int effectId) {
        if (leds == null || leds.isEmpty()) {
            return null;
        }
        synchronized (CACHE) {
            Bitmap c = CACHE.get(effectId);
            if (c != null) {
                return c;
            }
        }
        int[] base = new int[leds.size() * 3];
        for (int i = 0; i < leds.size(); i++) {
            base[i * 3] = 0;          // saturated base (red) so hue shifts and waves are visible
            base[i * 3 + 1] = 255;
            base[i * 3 + 2] = 255;
        }
        SoftwareEffect.Engine eng = new SoftwareEffect.Engine(leds, base);
        // Play the effect for a few seconds in 40 ms steps so stateful effects (pixel rain,
        // fractal, digital rain, heatmap) have something on screen; key-reactive effects
        // (heatmap 29, reactive 31..38, splash 39..42) get simulated key presses shortly
        // before the snapshot — at rest they are dark by design.
        final long end = 6000;
        final long step = 40;
        final boolean reactive = effectId == 29 || (effectId >= 31 && effectId <= 42);
        final int mid = leds.size() / 2;
        int[] hsv = null;
        for (long t = 0; t <= end; t += step) {
            if (reactive && t >= end - 280 && t <= end - 200) {
                int k = (int) ((t - (end - 280)) / step);
                int idx = Math.max(0, Math.min(leds.size() - 1, mid - 4 + k * 2));
                eng.hit(idx, t);
            }
            hsv = eng.render(effectId, t);
        }
        Bitmap bm = draw(leds, hsv);
        synchronized (CACHE) {
            CACHE.put(effectId, bm);
        }
        return bm;
    }

    /** 7.3: preview picture for a built-in colour pattern (PatternLibrary), same geometry. */
    public static Bitmap makePattern(List<Keyboard.Led> leds, int patternIndex) {
        if (leds == null || leds.isEmpty()) {
            return null;
        }
        synchronized (PATTERN_CACHE) {
            Bitmap c = PATTERN_CACHE.get(patternIndex);
            if (c != null) {
                return c;
            }
        }
        Bitmap bm = draw(leds, PatternLibrary.build(patternIndex, leds));
        synchronized (PATTERN_CACHE) {
            PATTERN_CACHE.put(patternIndex, bm);
        }
        return bm;
    }

    private static Bitmap draw(List<Keyboard.Led> leds, int[] hsv) {
        int w = 240;
        int h = 90;
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        cv.drawColor(0xFF12131A);
        int minX = 255, maxX = 0, minRow = 255, maxRow = 0;
        for (Keyboard.Led l : leds) {
            minX = Math.min(minX, l.x);
            maxX = Math.max(maxX, l.x);
            minRow = Math.min(minRow, l.row);
            maxRow = Math.max(maxRow, l.row);
        }
        int spanX = Math.max(1, maxX - minX);
        int spanRows = Math.max(1, maxRow - minRow + 1);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float pad = 6f;
        float sx = (w - 2 * pad) / 16f * 15f;   // world units: 15 per key
        float sy = (h - 2 * pad) / 6f;
        for (int i = 0; i < leds.size() && i * 3 + 2 < hsv.length; i++) {
            Keyboard.Led l = leds.get(i);
            float cx = pad + (l.x - minX) / (float) spanX * (w - 2 * pad);
            // rows come from the keymap (l.row), not from the raw y coordinate
            float cy = pad + (l.row - minRow + 0.5f) / spanRows * (h - 2 * pad);
            int v = hsv[i * 3 + 2];
            if (v <= 0) {
                continue;
            }
            p.setColor(Color.HSVToColor(new float[]{
                    hsv[i * 3] * 360f / 255f, hsv[i * 3 + 1] / 255f, v / 255f}));
            float r = Math.min(sx, sy) * 0.42f;
            cv.drawRoundRect(cx - r, cy - r * 0.85f, cx + r, cy + r * 0.85f, 2f, 2f, p);
        }
        return bm;
    }
}
