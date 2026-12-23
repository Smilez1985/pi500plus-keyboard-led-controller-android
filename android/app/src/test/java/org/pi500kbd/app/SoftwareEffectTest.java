package org.pi500kbd.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** 0.32.13: formula fixes checked against vial-qmk (alphas mods, gradients, digital rain tempo). */
public class SoftwareEffectTest {

    private static List<Keyboard.Led> leds(int n) {
        List<Keyboard.Led> l = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            l.add(new Keyboard.Led(i, i * 10, 0, 0, 0, i));
        }
        return l;
    }

    @Test
    public void alphasModsShiftsModifierHueBySpeed() {
        List<Keyboard.Led> l = new ArrayList<>();
        l.add(new Keyboard.Led(0, 0, 0, 0, 0, 0));      // alpha (no LED_FLAG_MODIFIER)
        l.add(new Keyboard.Led(1, 15, 0, 1, 0, 1));     // modifier (LED_FLAG_MODIFIER = 0x01)
        int[] base = {100, 200, 200, 100, 200, 200};
        SoftwareEffect.Engine e = new SoftwareEffect.Engine(l, base, 85);
        int[] f = e.render(3, 0);
        assertEquals(100, f[0]);
        assertEquals(200, f[1]);
        assertEquals((100 + 85) & 0xFF, f[3]);          // QMK: hsv.h += rgb_matrix_config.speed
        assertEquals(200, f[4]);
    }

    @Test
    public void gradientUpDownMatchesQmkFormula() {
        // QMK: h = base + scale8(64, speed) * (y >> 4)
        List<Keyboard.Led> l = new ArrayList<>();
        l.add(new Keyboard.Led(0, 0, 0, 0, 0, 0));      // y = 0
        l.add(new Keyboard.Led(1, 0, 48, 0, 1, 0));     // y = 48 -> 48 >> 4 = 3
        l.add(new Keyboard.Led(2, 0, 64, 0, 2, 0));     // y = 64 -> 4
        int[] base = {0, 255, 255, 0, 255, 255, 0, 255, 255};
        int speed = 85;
        int scale = ((64 & 0xFF) * (1 + speed)) >> 8;   // 21
        SoftwareEffect.Engine e = new SoftwareEffect.Engine(l, base, speed);
        int[] f = e.render(4, 0);
        assertEquals(0, f[0]);
        assertEquals(scale * 3, f[3]);
        assertEquals(scale * 4, f[6]);
    }

    @Test
    public void gradientLeftRightMatchesQmkFormula() {
        // QMK: h = base + (scale8(64, speed) * x >> 5)
        List<Keyboard.Led> l = new ArrayList<>();
        l.add(new Keyboard.Led(0, 0, 0, 0, 0, 0));
        l.add(new Keyboard.Led(1, 224, 0, 0, 0, 1));
        int[] base = {0, 255, 255, 0, 255, 255};
        int speed = 85;
        int scale = ((64 & 0xFF) * (1 + speed)) >> 8;   // 21
        SoftwareEffect.Engine e = new SoftwareEffect.Engine(l, base, speed);
        int[] f = e.render(5, 0);
        assertEquals(0, f[0]);
        assertEquals((scale * 224) >> 5, f[3]);
    }

    @Test
    public void digitalRainTickFollowsTempo() {
        assertEquals(16, SoftwareEffect.Engine.digitalRainTickMs(128));
        assertEquals(8, SoftwareEffect.Engine.digitalRainTickMs(255));
        assertEquals(32, SoftwareEffect.Engine.digitalRainTickMs(64));
        assertEquals(512, SoftwareEffect.Engine.digitalRainTickMs(4));
        assertEquals(512, SoftwareEffect.Engine.digitalRainTickMs(0));
    }
}
