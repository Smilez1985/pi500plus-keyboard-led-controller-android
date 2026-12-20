package org.pi500kbd.app;

import java.util.List;

/**
 * Approximate on-screen preview of the firmware effects (VialRGB), drawn from the LED
 * geometry. The firmware animations are not bit-exact; the picture follows the same
 * colour logic (base hue / gradients / breathing / cycles / rain) so preview and
 * keyboard tell the same story.
 */
public final class EffectPreview {

    private EffectPreview() {
    }

    public static int[] render(int effectId, List<Keyboard.Led> leds, long tMs,
                               int baseHue, boolean fullRange) {
        int n = leds.size();
        int[] out = new int[n * 3];
        double t = tMs / 1000.0;
        for (int i = 0; i < n; i++) {
            Keyboard.Led led = leds.get(i);
            int x = led.x;
            int y = led.y;
            double fx = x / 224.0;
            double fy = y / 64.0;
            int h;
            int s = 255;
            int v = 255;
            switch (effectId) {
                case 0:
                    v = 0;
                    h = baseHue;
                    break;
                case 2:
                    h = baseHue;
                    break;
                case 3:
                    h = baseHue;
                    v = (int) (255 - 60 * fy);
                    break;
                case 4:
                    h = baseHue + (fullRange ? (int) (fy * 200) : (int) (fy * 60));
                    break;
                case 5:
                    h = baseHue + (fullRange ? (int) (fx * 200) : (int) (fx * 60));
                    break;
                case 6:
                    h = baseHue;
                    v = (int) (128 + 127 * Math.sin(t * 2.6));
                    break;
                case 7:
                    h = baseHue;
                    s = (int) (255 * (0.55 + 0.45 * Math.sin((fx * 6 + t * 0.9) * Math.PI)));
                    break;
                case 8:
                    h = baseHue;
                    v = (int) (255 * (0.55 + 0.45 * Math.sin((fx * 6 + t * 0.9) * Math.PI)));
                    break;
                case 9:
                case 10:
                case 11:
                case 12: {
                    double ang = Math.atan2(fy - 0.5, fx - 0.5);
                    double band = 0.55 + 0.45 * Math.sin(ang * 4 + (fx + fy) * 6 - t * 1.2);
                    h = baseHue;
                    if (effectId == 9 || effectId == 11) {
                        s = (int) (255 * band);
                    } else {
                        v = (int) (255 * band);
                    }
                    break;
                }
                case 13:
                    h = baseHue + (int) (t * 40);
                    break;
                case 14:
                    h = baseHue + (int) (fx * 120 + t * 40);
                    break;
                case 15:
                    h = baseHue + (int) (fy * 120 + t * 40);
                    break;
                case 16:
                    h = baseHue + (int) ((x - y * 2.2) * 1.2 + t * 60);
                    break;
                case 17:
                case 18: {
                    double d = Math.hypot(fx - 0.5, fy - 0.5) * 2.0;
                    h = baseHue + (int) (d * 120 + t * 40);
                    break;
                }
                case 19:
                case 20: {
                    double ang = Math.atan2(fy - 0.5, fx - 0.5);
                    h = baseHue + (int) ((ang / Math.PI * 120) + t * 30);
                    break;
                }
                case 21:
                case 22:
                    h = baseHue + (int) ((Math.abs(fx - 0.5) + Math.abs(fy - 0.5)) * 220 + t * 50);
                    break;
                case 23:
                    h = baseHue + (int) ((Math.atan2(fy - 0.5, fx - 0.5) * 60) + t * 50);
                    break;
                case 24:
                case 25:
                    h = baseHue + hash(led.idx, (long) (t * 2)) % 256;
                    v = (int) (120 + 135 * fract(led.idx * 0.137 + t * 0.5));
                    break;
                case 26:
                    h = baseHue + (int) (80 * Math.sin(t * 2.0));
                    break;
                case 27:
                    h = baseHue + (int) (80 * Math.sin(t * 1.6));
                    break;
                case 28:
                    h = baseHue + (int) (60 * Math.sin(fx * 6 + t * 2.4));
                    break;
                case 29:
                    h = baseHue + (int) (fy * 80);
                    v = (int) (200 - 80 * fy);
                    break;
                case 30: {
                    h = baseHue;
                    double rnd = fract(Math.sin((x * 0.37 + Math.floor(t * 3) * 0.61)) * 43758.5);
                    v = rnd > 0.72 ? 255 : 40;
                    break;
                }
                case 31:
                case 32:
                case 33:
                case 34:
                case 35:
                case 36:
                case 37:
                case 38:
                    h = baseHue;
                    v = 200;
                    break;
                case 39:
                case 40:
                case 41:
                case 42: {
                    long bucket = (long) (t * 4);
                    v = hash(led.idx, bucket) % 100 < 18 ? 255 : 70;
                    h = baseHue + hash(led.idx, bucket) % 64;
                    break;
                }
                case 43:
                case 44: {
                    long bucket = (long) (t * 2.5);
                    int rnd = hash(led.idx, bucket + (effectId == 44 ? (long) (fx * 10) : 0));
                    h = baseHue + rnd % 256;
                    v = 120 + (rnd / 256) % 136;
                    break;
                }
                default:
                    h = baseHue;
                    break;
            }
            out[i * 3] = ((h % 256) + 256) % 256;
            out[i * 3 + 1] = Math.max(0, Math.min(255, s));
            out[i * 3 + 2] = Math.max(0, Math.min(255, v));
        }
        return out;
    }

    private static int hash(int idx, long bucket) {
        long h = idx * 2654435761L ^ bucket * 40503L;
        h ^= (h >>> 13);
        h *= 1274126177L;
        h ^= (h >>> 16);
        return (int) (h & 0x7FFFFFFF);
    }

    private static double fract(double v) {
        return v - Math.floor(v);
    }
}
