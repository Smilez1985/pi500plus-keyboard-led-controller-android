package org.pi500kbd.app;

import android.content.Context;
import android.view.InputDevice;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;

/**
 * Key captions from the physical keyboard layout the OS is using (KeyCharacterMap):
 * QWERTZ, QWERTY, Cyrillic, whatever the user selected in Android. Falls back to the
 * built-in German/English table (KeyLabels) when the OS has no label for a key.
 */
public final class OsKeyLabels {

    private static KeyCharacterMap kcm;
    private static int kcmDevice = -100;

    private OsKeyLabels() {
    }

    private static KeyCharacterMap map(Context ctx) {
        // device that looks like the Pi 500+ keyboard (its own layout if the OS has one)
        if (kcm == null) {
            int id = KeyCharacterMap.VIRTUAL_KEYBOARD;
            try {
                for (int devId : InputDevice.getDeviceIds()) {
                    InputDevice d = InputDevice.getDevice(devId);
                    if (d != null && d.getName() != null
                            && d.getName().contains("Pi 500")) {
                        id = devId;
                        break;
                    }
                }
            } catch (Throwable ignored) {
            }
            kcmDevice = id;
            kcm = KeyCharacterMap.load(id);
        }
        return kcm;
    }

    /** Android KeyEvent keycode for a HID usage code (letters, digits, common keys); -1 = unknown. */
    static int toAndroidKeyCode(int kc) {
        if (kc >= 0x04 && kc <= 0x1D) {
            return KeyEvent.KEYCODE_A + (kc - 0x04);
        }
        if (kc >= 0x1E && kc <= 0x27) {
            int d = kc - 0x1E;                    // 0..9 -> KEYCODE_1..KEYCODE_0
            return d == 9 ? KeyEvent.KEYCODE_0 : KeyEvent.KEYCODE_1 + d;
        }
        switch (kc) {
            case 0x2D: return KeyEvent.KEYCODE_MINUS;
            case 0x2E: return KeyEvent.KEYCODE_EQUALS;
            case 0x2F: return KeyEvent.KEYCODE_LEFT_BRACKET;
            case 0x30: return KeyEvent.KEYCODE_RIGHT_BRACKET;
            case 0x31: return KeyEvent.KEYCODE_BACKSLASH;
            case 0x33: return KeyEvent.KEYCODE_SEMICOLON;
            case 0x34: return KeyEvent.KEYCODE_APOSTROPHE;
            case 0x35: return KeyEvent.KEYCODE_GRAVE;
            case 0x36: return KeyEvent.KEYCODE_COMMA;
            case 0x37: return KeyEvent.KEYCODE_PERIOD;
            case 0x38: return KeyEvent.KEYCODE_SLASH;
            default: return -1;
        }
    }

    /** True when the OS keymap is a plain US/QWERTY layout (KEYCODE_Y yields 'y'). */
    private static boolean isQwerty(KeyCharacterMap m) {
        try {
            int c = m.get(KeyEvent.KEYCODE_Y, 0);
            return c == 'y' || c == 'Y';
        } catch (Throwable t) {
            return false;
        }
    }

    public static String label(Context ctx, int kc, boolean german) {
        String fallback = KeyLabels.label(kc, german);
        if (ctx == null) {
            return fallback;
        }
        int ak = toAndroidKeyCode(kc);
        if (ak < 0) {
            return fallback;
        }
        try {
            KeyCharacterMap m = map(ctx);
            if (m == null) {
                return fallback;
            }
            // German UI, but Android's physical keymap is still the default US layout (the
            // system has no German hw keymap configured): use the built-in QWERTZ table.
            if (german && isQwerty(m)) {
                return fallback;
            }
            char d = m.getDisplayLabel(ak);
            String s = d == 0 ? null : String.valueOf(d);
            if (s == null || s.trim().isEmpty()) {
                int c = m.get(ak, 0);      // returns int (UTF-16 code point), 0 = none
                if (c != 0) {
                    s = new String(Character.toChars(c));
                }
            }
            if (s != null && !s.trim().isEmpty() && s.codePointAt(0) >= 32) {
                return s;
            }
        } catch (Throwable ignored) {
        }
        return fallback;
    }
}
