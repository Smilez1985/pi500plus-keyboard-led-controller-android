package org.pi500kbd.app;

/**
 * Key captions from VIA/HID keycodes for the German (QWERTZ) and English (QWERTY)
 * label layouts. Only the caption changes; the protocol stays HID usage codes.
 */
public final class KeyLabels {

    private KeyLabels() {
    }

    public static String label(int kc, boolean german) {
        if (kc == 0 || kc == 1) {
            return "";
        }
        if (kc >= 0x04 && kc <= 0x1D) {
            char c = (char) ('A' + (kc - 0x04));
            if (german) {
                if (c == 'Y') {
                    c = 'Z';
                } else if (c == 'Z') {
                    c = 'Y';
                }
            }
            return String.valueOf(c);
        }
        if (kc >= 0x1E && kc <= 0x27) {
            int d = kc - 0x1E + 1;
            if (d == 10) {
                d = 0;
            }
            return String.valueOf(d);
        }
        if (kc >= 0x3A && kc <= 0x45) {
            return "F" + (kc - 0x39);
        }
        switch (kc) {
            case 0x28:
                return "\u23CE";
            case 0x29:
                return "Esc";
            case 0x2A:
                return "\u232B";
            case 0x2B:
                return "Tab";
            case 0x2C:
                return german ? "Leer" : "Space";
            case 0x2D:
                return german ? "\u00DF" : "-";
            case 0x2E:
                return german ? "\u00B4" : "=";
            case 0x2F:
                return german ? "\u00DC" : "[";
            case 0x30:
                return german ? "+" : "]";
            case 0x31:
                return german ? "#" : "\\";
            case 0x32:                 // ISO key next to Enter (German: #)
                return "#";
            case 0x33:
                return german ? "\u00D6" : ";";
            case 0x34:
                return german ? "\u00C4" : "'";
            case 0x35:
                return german ? "^" : "`";
            case 0x36:
                return ",";
            case 0x37:
                return ".";
            case 0x38:
                return german ? "-" : "/";
            case 0x39:
                return "Caps";
            case 0x46:
                return "PrtSc";
            case 0x4A:
                return "Home";
            case 0x4B:
                return "PgUp";
            case 0x4C:
                return "Del";
            case 0x4D:
                return "End";
            case 0x4E:
                return "PgDn";
            case 0x4F:
                return "\u2192";
            case 0x50:
                return "\u2190";
            case 0x51:
                return "\u2193";
            case 0x52:
                return "\u2191";
            case 0x64:
                return german ? "<" : "\\";
            case 0xE0:
            case 0xE4:
                return "Ctrl";
            case 0xE1:
            case 0xE5:
                return "Shift";
            case 0xE2:
            case 0xE6:
                return "Alt";
            case 0xE3:
            case 0xE7:
                return "Win";
            case 0x5221:
                return "Fn";
            default:
                return "";
        }
    }

    /** Linux evdev key code -> HID/VIA keycode (US layout positions, what the keymap uses). */
    public static int linuxToKeycode(int code) {
        if (code >= 16 && code <= 25) {              // Q W E R T Y U I O P
            int[] map = {0x14, 0x1A, 0x08, 0x15, 0x17, 0x1C, 0x18, 0x0C, 0x12, 0x13};
            return map[code - 16];
        }
        if (code >= 30 && code <= 38) {              // A S D F G H J K L
            int[] map = {0x04, 0x16, 0x07, 0x09, 0x0A, 0x0B, 0x0D, 0x0E, 0x0F};
            return map[code - 30];
        }
        if (code >= 44 && code <= 50) {              // Z X C V B N M
            int[] map = {0x1D, 0x1B, 0x06, 0x19, 0x05, 0x11, 0x10};
            return map[code - 44];
        }
        if (code >= 2 && code <= 11) {               // 1..0
            return 0x1E + (code - 2);
        }
        if (code >= 59 && code <= 68) {              // F1..F12
            return 0x3A + (code - 59);
        }
        switch (code) {
            case 1: return 0x29;     // Esc
            case 14: return 0x2A;    // Backspace
            case 15: return 0x2B;    // Tab
            case 28: return 0x28;    // Enter
            case 57: return 0x2C;    // Space
            case 58: return 0x39;    // Caps
            case 12: return 0x2D;    // -
            case 13: return 0x2E;    // =
            case 26: return 0x2F;    // [
            case 27: return 0x30;    // ]
            case 43: return 0x31;    // backslash
            case 39: return 0x33;    // ;
            case 40: return 0x34;    // '
            case 41: return 0x35;    // `
            case 51: return 0x36;    // ,
            case 52: return 0x37;    // .
            case 53: return 0x38;    // /
            case 29: return 0xE0;    // LCtrl
            case 42: return 0xE1;    // LShift
            case 56: return 0xE2;    // LAlt
            case 125: return 0xE3;   // LGUI
            case 97: return 0xE4;    // RCtrl
            case 54: return 0xE5;    // RShift
            case 100: return 0xE6;   // RAlt
            case 126: return 0xE7;   // RGUI
            case 99: return 0x46;    // PrintScreen
            case 70: return 0x47;    // ScrollLock
            case 119: return 0x48;   // Pause
            case 110: return 0x49;   // Insert
            case 102: return 0x4A;   // Home
            case 104: return 0x4B;   // PageUp
            case 111: return 0x4C;   // Delete
            case 107: return 0x4D;   // End
            case 109: return 0x4E;   // PageDown
            case 106: return 0x4F;   // Right
            case 105: return 0x50;   // Left
            case 108: return 0x51;   // Down
            case 103: return 0x52;   // Up
            default: return -1;
        }
    }
}
