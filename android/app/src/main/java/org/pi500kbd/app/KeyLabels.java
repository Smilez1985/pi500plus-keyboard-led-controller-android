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
}
