package org.pi500kbd.app;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** 10.8: colour parsing and the F1-F12 LED slots. */
public class StatusRowTest {

    @Test
    public void parseHexAcceptsLongAndShortForms() {
        assertEquals(0x22CC22, StatusRow.parseHex("#22CC22"));
        assertEquals(0x22CC22, StatusRow.parseHex("22CC22"));
        assertEquals(0xAABBCC, StatusRow.parseHex("#abc"));
        assertEquals(-1, StatusRow.parseHex(""));
        assertEquals(-1, StatusRow.parseHex("  "));
        assertEquals(-1, StatusRow.parseHex("-"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseHexRejectsGarbage() {
        StatusRow.parseHex("#12345");
    }

    @Test(expected = IllegalArgumentException.class)
    public void parseHexRejectsNonHex() {
        StatusRow.parseHex("gruen");
    }

    @Test
    public void rgbToHsv255UsesTheKeyboardScale() {
        assertArrayEquals(new int[]{0, 255, 255}, StatusRow.rgbToHsv255(0xFF0000));
        assertArrayEquals(new int[]{85, 255, 255}, StatusRow.rgbToHsv255(0x00FF00));   // 120 deg
        assertArrayEquals(new int[]{170, 255, 255}, StatusRow.rgbToHsv255(0x0000FF));  // 240 deg
        assertArrayEquals(new int[]{0, 0, 255}, StatusRow.rgbToHsv255(0xFFFFFF));
        assertArrayEquals(new int[]{0, 0, 0}, StatusRow.rgbToHsv255(0x000000));
    }

    @Test
    public void slotsFillTheWholeRowFromOneColour() {
        int[][] s = StatusRow.slots("#00FF00", null);
        assertEquals(12, s.length);
        for (int[] hsv : s) {
            assertNotNull(hsv);
            assertEquals(85, hsv[0]);
            assertEquals(255, hsv[1]);
            assertEquals(255, hsv[2]);
        }
        assertTrue(StatusRow.hasAny(s));
    }

    @Test
    public void slotsOverrideSingleKeysAndKeepEmptyOnes() {
        int[][] s = StatusRow.slots("#00FF00", ",#FF0000,,,,,,,,,,");
        assertNotNull(s[0]);                       // F1 stays green from color=
        assertEquals(85, s[0][0]);
        assertNotNull(s[1]);
        assertEquals(0, s[1][0]);                  // F2 red from colors=
        assertEquals(255, s[1][1]);
        assertNotNull(s[11]);
        assertEquals(85, s[11][0]);
    }

    @Test
    public void slotsWithoutRowColourLeaveEmptyKeysUnchanged() {
        int[][] s = StatusRow.slots(null, ",,,#0000FF");
        assertNull(s[0]);
        assertNull(s[2]);
        assertNotNull(s[3]);
        assertEquals(170, s[3][0]);
        assertNull(s[11]);
        assertTrue(StatusRow.hasAny(s));
    }

    @Test
    public void slotsWithoutAnyColourIsEmpty() {
        assertFalse(StatusRow.hasAny(StatusRow.slots(null, null)));
        assertFalse(StatusRow.hasAny(StatusRow.slots("", ",,,")));
    }

    @Test
    public void fKeyLedsMapsViaKeycodesInSlotOrder() {
        // 20 LEDs, F1 at LED 3, F2 at LED 5, F12 at LED 19, rest other keys
        int[] kcs = new int[20];
        for (int i = 0; i < kcs.length; i++) {
            kcs[i] = 0x04 + i;
        }
        kcs[3] = 0x3A;     // F1
        kcs[5] = 0x3B;     // F2
        kcs[19] = 0x45;    // F12
        int[] leds = StatusRow.fKeyLeds(kcs);
        assertEquals(3, leds[0]);
        assertEquals(5, leds[1]);
        assertEquals(-1, leds[2]);
        assertEquals(19, leds[11]);
    }

    @Test
    public void fKeyLedsWithoutKeymapAreAllMissing() {
        int[] leds = StatusRow.fKeyLeds(null);
        for (int led : leds) {
            assertEquals(-1, led);
        }
    }
}
