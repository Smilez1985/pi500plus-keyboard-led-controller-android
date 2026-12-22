package org.pi500kbd.app;

import java.util.List;

/**
 * 7.2: built-in colour patterns, generated from the LED geometry (no images, no files).
 * Each pattern is an HSV array (3 values per LED, 0..255) like the app state.
 */
public final class PatternLibrary {

    public static final String[] NAMES = {
            "Regenbogen", "Verlauf warm", "Welle", "Zonen", "Schachbrett"
    };

    private PatternLibrary() {
    }

    public static int[] build(int index, List<Keyboard.Led> leds) {
        int n = leds == null ? 0 : leds.size();
        int[] hsv = new int[n * 3];
        int minX = 255, maxX = 0, minRow = 255, maxRow = 0;
        for (Keyboard.Led l : leds) {
            minX = Math.min(minX, l.x);
            maxX = Math.max(maxX, l.x);
            minRow = Math.min(minRow, l.row);
            maxRow = Math.max(maxRow, l.row);
        }
        int spanX = Math.max(1, maxX - minX);
        int spanRow = Math.max(1, maxRow - minRow);
        for (int i = 0; i < n; i++) {
            Keyboard.Led l = leds.get(i);
            int fx = (l.x - minX) * 255 / spanX;
            int fy = (l.row - minRow) * 255 / spanRow;
            int h, s = 255, v = 255;
            switch (index) {
                case 0:                                  // Regenbogen: hue along x
                    h = fx;
                    break;
                case 1:                                  // warm gradient: red -> yellow
                    h = (fx * 32) / 255;
                    break;
                case 2:                                  // wave: brightness follows y + x
                    h = 170;
                    v = 90 + (int) (165 * (0.5 + 0.5 * Math.sin((fx + fy) * Math.PI / 128.0)));
                    break;
                case 3:                                  // zones: 4 bands across x
                    int band = Math.min(3, fx * 4 / 256);
                    int[] hues = {0, 32, 110, 170};
                    h = hues[band];
                    break;
                default:                                 // checkerboard: two colours
                    int cx = l.row;
                    int cy = l.col;
                    boolean odd = ((cx + cy) & 1) == 1;
                    h = odd ? 170 : 0;
                    break;
            }
            h = ((h % 256) + 256) % 256;
            hsv[i * 3] = h;
            hsv[i * 3 + 1] = s;
            hsv[i * 3 + 2] = v;
        }
        return hsv;
    }
}
