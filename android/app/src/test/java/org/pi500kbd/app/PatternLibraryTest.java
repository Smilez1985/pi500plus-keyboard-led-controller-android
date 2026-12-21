package org.pi500kbd.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class PatternLibraryTest {
    private List<Keyboard.Led> leds(int n) {
        List<Keyboard.Led> l = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            l.add(new Keyboard.Led(i, i * 3, i % 5, 0, i / 10, i % 10));
        }
        return l;
    }

    @Test
    public void everyPatternFillsAllLedsWithValidHsv() {
        List<Keyboard.Led> l = leds(85);
        for (int p = 0; p < PatternLibrary.NAMES.length; p++) {
            int[] hsv = PatternLibrary.build(p, l);
            assertEquals(85 * 3, hsv.length);
            for (int i = 0; i < 85; i++) {
                int h = hsv[i * 3], s = hsv[i * 3 + 1], v = hsv[i * 3 + 2];
                assertTrue("h " + h, h >= 0 && h <= 255);
                assertTrue("s " + s, s >= 0 && s <= 255);
                assertTrue("v " + v, v >= 0 && v <= 255);
                assertTrue("pattern " + p + " led " + i + " dark", v > 0);
            }
        }
    }

    @Test
    public void rainbowVariesAlongX() {
        int[] hsv = PatternLibrary.build(0, leds(85));
        assertTrue(hsv[0] != hsv[84 * 3] || hsv[2] != hsv[84 * 3]);
    }
}
