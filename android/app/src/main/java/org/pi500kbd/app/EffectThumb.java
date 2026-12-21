package org.pi500kbd.app;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

import java.util.List;

/** Draws a small preview picture for a firmware effect from the LED geometry (no images). */
public final class EffectThumb {

    private static final java.util.Map<Integer, Bitmap> CACHE = new java.util.HashMap<>();

    private EffectThumb() {
    }

    public static Bitmap make(List<Keyboard.Led> leds, int effectId) {
        if (leds == null || leds.isEmpty()) {
            return null;
        }
        String key = effectId + "-" + leds.size();
        synchronized (CACHE) {
            Bitmap c = CACHE.get(effectId);
            if (c != null) {
                return c;
            }
        }
        int w = 240;
        int h = 90;
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bm);
        cv.drawColor(0xFF12131A);
        int minX = 255, maxX = 0, minY = 255, maxY = 0;
        for (Keyboard.Led l : leds) {
            minX = Math.min(minX, l.x);
            maxX = Math.max(maxX, l.x);
            minY = Math.min(minY, l.y);
            maxY = Math.max(maxY, l.y);
        }
        int spanX = Math.max(1, maxX - minX);
        int spanY = Math.max(1, maxY - minY);
        int[] base = new int[leds.size() * 3];
        for (int i = 0; i < leds.size(); i++) {
            base[i * 3] = 0;          // saturated base (red) so hue shifts and waves are visible
            base[i * 3 + 1] = 255;
            base[i * 3 + 2] = 255;
        }
        SoftwareEffect.Engine eng = new SoftwareEffect.Engine(leds, base);
        // later time so stateful effects (pixel rain, fractal) have drawn something;
        // key-reactive effects (heatmap 29, reactive 31..38, splash 39..42) need a key hit
        // to show anything — simulate one shortly before the picture is taken
        final long t = 5000;
        boolean reactive = effectId == 29 || (effectId >= 31 && effectId <= 42);
        if (reactive && !leds.isEmpty()) {
            int mid = leds.size() / 2;
            for (int k = 0; k < 3; k++) {
                eng.hit(mid - 2 + k, t - 260 + k * 60);
            }
        }
        int[] hsv = eng.render(effectId, t);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float pad = 6f;
        float sx = (w - 2 * pad) / 16f * 15f;   // world units: 15 per key
        float sy = (h - 2 * pad) / 6f;
        for (int i = 0; i < leds.size(); i++) {
            Keyboard.Led l = leds.get(i);
            float cx = pad + (l.x - minX) / (float) spanX * (w - 2 * pad);
            float cy = pad + (l.y - minY) / (float) spanY * (h - 2 * pad);
            int v = hsv[i * 3 + 2];
            if (v <= 0) {
                continue;
            }
            p.setColor(Color.HSVToColor(new float[]{
                    hsv[i * 3] * 360f / 255f, hsv[i * 3 + 1] / 255f, v / 255f}));
            float r = Math.min(sx, sy) * 0.42f;
            cv.drawRoundRect(cx - r, cy - r * 0.85f, cx + r, cy + r * 0.85f, 2f, 2f, p);
        }
        synchronized (CACHE) {
            CACHE.put(effectId, bm);
        }
        return bm;
    }
}
