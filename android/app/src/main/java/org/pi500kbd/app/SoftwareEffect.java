package org.pi500kbd.app;

import java.util.List;

/**
 * Firmware effects (VialRGB) laid over the user's own preset colours.
 *
 * The keyboard firmware effects colour themselves from the global hue — they cannot
 * read per-key colours (QMK's SOLID_SPLASH etc. use rgb_matrix_config.hsv). To keep
 * a user preset ("bunt") and still animate it, the effect's motion (hue offset,
 * saturation and brightness modulation) is computed here and applied to the preset
 * colours; the frames are sent with Direct-Fastset.
 */
public final class SoftwareEffect {

    private SoftwareEffect() {
    }

    /**
     * @param base preset HSV, three values per LED (0..255)
     * @return HSV state for this frame
     */
    public static int[] render(int effectId, List<Keyboard.Led> leds, long tMs, int[] base) {
        int n = leds.size();
        int[] pattern = EffectPreview.render(effectId, leds, tMs, 255, true);
        int[] out = new int[n * 3];
        for (int i = 0; i < n; i++) {
            int he = pattern[i * 3];
            int se = pattern[i * 3 + 1];
            int ve = pattern[i * 3 + 2];
            int hb = (base != null && i * 3 + 2 < base.length) ? base[i * 3] : 255;
            int sb = (base != null && i * 3 + 2 < base.length) ? base[i * 3 + 1] : 255;
            int vb = (base != null && i * 3 + 2 < base.length) ? base[i * 3 + 2] : 0;
            // hue: keep the preset hue, add the effect's hue motion (relative to its base 255)
            int h = ((hb + (he - 255)) % 256 + 256) % 256;
            // saturation: keep the preset saturation, shaped by the effect (white stays white)
            int s = sb == 0 ? 0 : Math.max(0, Math.min(255, (int) (sb * (0.35 + 0.65 * se / 255.0))));
            // brightness: preset brightness times the effect's brightness wave
            int v = Math.max(0, Math.min(255, (int) (vb * (ve / 255.0))));
            out[i * 3] = h;
            out[i * 3 + 1] = s;
            out[i * 3 + 2] = v;
        }
        return out;
    }
}
