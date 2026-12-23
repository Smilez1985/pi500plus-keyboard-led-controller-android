package org.pi500kbd.app;


import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Raspberry Pi 500 / 500+ keyboard: discovery via sysfs, VIA/Vial/VialRGB queries
 * over the Shizuku UserService (root), LED geometry cache.
 */
public final class Keyboard {

    public static final int VID = 0x2e8a;
    public static final int PID_PI500 = 0x0010;
    public static final int PID_PI500PLUS = 0x0011;

    private static final byte[] RAW_HID_PREFIX = {0x06, 0x60, (byte) 0xFF, 0x09, 0x61};

    public static final class Info {
        public String hidrawPath = "";
        public String model = "";
        public String layout = "";
        public String product = "";
        public String firmware = "";
        public int viaProtocol;
        public int vialProtocol;
        public long keyboardUid;
        public int vialRgbFlag;
        public int vialRgbVersion;
        public int maxBrightness;
        public int ledCount;
        public boolean ok;
        public String error = "";
    }

    public static final class Led {
        public final int idx, x, y, flags, row, col;

        Led(int idx, int x, int y, int flags, int row, int col) {
            this.idx = idx;
            this.x = x;
            this.y = y;
            this.flags = flags;
            this.row = row;
            this.col = col;
        }
    }

    private static Info cachedInfo;
    /** 8.8: true when the Vial interface is reached through UsbManager (no root). */
    private static boolean usbMode;

    /** Opens the raw-HID interface: USB first (no root), root hidraw as fallback. */
    private static int hidOpen(String path) {
        if (UsbHid.open()) {
            usbMode = true;
            return 0;
        }
        usbMode = false;
        return ShizukuShell.hidOpen(path);
    }

    private static byte[] hidExchange(byte[] report) {
        if (usbMode) {
            byte[] r = UsbHid.exchange(report);
            if (r != null) {
                return r;
            }
        }
        return ShizukuShell.hidExchange(report);
    }

    /** True when any control path is usable (USB permission or Shizuku/root). */
    public static boolean canControl() {
        return UsbHid.hasPermission() || (ShizukuShell.isShizukuAvailable() && ShizukuShell.hasPermission());
    }

    private static List<Led> cachedLeds;
    private static int[] cachedKeycodes;
    private static int[] cachedDirect;
    private static boolean directKnown;
    /** True after the light was switched off (effect OFF): press colours must not wake it. */
    private static volatile boolean lightingOff;

    private Keyboard() {
    }

    public static synchronized Info getInfo() {
        return cachedInfo;
    }

    public static synchronized List<Led> getLeds() {
        return cachedLeds;
    }

    public static synchronized int[] getKeycodes() {
        return cachedKeycodes;
    }

    /** Scan sysfs for the Raspberry Pi keyboard with the raw-HID (0xFF60/0x61) interface. */
    public static String findHidrawPath() {
        File dir = new File("/sys/class/hidraw");
        File[] entries = dir.listFiles();
        if (entries == null) {
            return null;
        }
        for (File e : entries) {
            String name = e.getName();
            if (!name.startsWith("hidraw")) {
                continue;
            }
            File desc = new File(e, "device/report_descriptor");
            byte[] d = readBytes(desc);
            if (d == null || d.length < RAW_HID_PREFIX.length) {
                continue;
            }
            boolean match = true;
            for (int i = 0; i < RAW_HID_PREFIX.length; i++) {
                if (d[i] != RAW_HID_PREFIX[i]) {
                    match = false;
                    break;
                }
            }
            if (!match) {
                continue;
            }
            String uevent = readText(new File(e, "device/uevent"));
            if (uevent != null && uevent.contains("2E8A") && uevent.contains("00000011")) {
                return "/dev/" + name;
            }
            if (uevent != null && uevent.contains("2E8A") && uevent.contains("00000010")) {
                return "/dev/" + name;
            }
        }
        return null;
    }

    /** Full detection: USB identity, protocols, LED geometry. Blocking -- call off the UI thread. */
    public static synchronized Info detect() {
        Info info = new Info();
        try {
            fillUsbInfo(info);
            String path;
            if (UsbHid.open()) {
                usbMode = true;
                path = "USB (UsbManager)";
            } else {
                usbMode = false;
                path = findHidrawPath();
                if (path == null) {
                    info.error = "hidraw (0xFF60) nicht gefunden";
                    cachedInfo = info;
                    return info;
                }
                if (ShizukuShell.hidOpen(path) < 0) {
                    info.error = "hidraw nicht zu öffnen (USB-Berechtigung oder Shizuku/Root?)";
                    cachedInfo = info;
                    return info;
                }
            }
            info.hidrawPath = path;
            byte[] r = checked(0x01, 0x00, null);
            if (r == null) {
                info.error = "keine Antwort auf VIA 0x01";
                cachedInfo = info;
                return info;
            }
            // Response "01 00 09 00": 16-bit big-endian version at bytes [1..2], as the Linux tool reads raw[1:3].
            info.viaProtocol = ((r[1] & 0xFF) << 8) | (r[2] & 0xFF);

            byte[] vial = raw(new byte[]{(byte) 0xFE, 0x00});
            if (vial != null && vial.length >= 10) {
                info.vialProtocol = vial[0] & 0xFF;
                long uid = 0;
                for (int i = 0; i < 8; i++) {
                    uid |= ((long) (vial[1 + i] & 0xFF)) << (8 * i);
                }
                info.keyboardUid = uid;
                info.vialRgbFlag = vial[9] & 0xFF;
            }
            byte[] rgb = checked(0x08, 0x40, null);
            if (rgb != null && rgb.length >= 5) {
                info.vialRgbVersion = (rgb[2] & 0xFF) | ((rgb[3] & 0xFF) << 8);
                info.maxBrightness = rgb[4] & 0xFF;
            }
            byte[] cnt = checked(0x08, 0x43, null);
            if (cnt != null && cnt.length >= 4) {
                info.ledCount = (cnt[2] & 0xFF) | ((cnt[3] & 0xFF) << 8);
            }
            List<Led> leds = new ArrayList<>();
            for (int i = 0; i < info.ledCount; i++) {
                byte[] li = checked(0x08, 0x44, new byte[]{(byte) i});
                if (li == null || li.length < 7) {
                    break;
                }
                leds.add(new Led(i, li[2] & 0xFF, li[3] & 0xFF, li[4] & 0xFF,
                        li[5] & 0xFF, li[6] & 0xFF));
            }
            cachedLeds = leds;
            int[] kcs = new int[leds.size()];
            for (int i = 0; i < leds.size(); i++) {
                Led led = leds.get(i);
                byte[] kc = keycodeCommand(0, led.row, led.col);
                kcs[i] = kc == null ? 0 : (((kc[4] & 0xFF) << 8) | (kc[5] & 0xFF));
            }
            cachedKeycodes = kcs;
            info.ok = true;
        } catch (Throwable t) {
            info.error = t.getClass().getSimpleName() + ": " + t.getMessage();
        }
        cachedInfo = info;
        return info;
    }

    private static void fillUsbInfo(Info info) {
        File base = new File("/sys/bus/usb/devices");
        File[] devs = base.listFiles();
        if (devs == null) {
            return;
        }
        for (File d : devs) {
            String vid = trim(readText(new File(d, "idVendor"))).toLowerCase();
            String pid = trim(readText(new File(d, "idProduct"))).toLowerCase();
            if (!vid.equals("2e8a")) {
                continue;
            }
            int pidVal;
            try {
                pidVal = Integer.parseInt(pid, 16);
            } catch (NumberFormatException e) {
                continue;
            }
            if (pidVal != PID_PI500 && pidVal != PID_PI500PLUS) {
                continue;
            }
            info.model = pidVal == PID_PI500PLUS ? "Pi 500+" : "Pi 500";
            info.product = trim(readText(new File(d, "product")));
            String bcd = trim(readText(new File(d, "bcdDevice")));
            info.firmware = formatBcd(bcd);
            if (info.product.contains("ISO")) {
                info.layout = "ISO";
            } else if (info.product.contains("ANSI")) {
                info.layout = "ANSI";
            } else if (info.product.contains("JIS")) {
                info.layout = "JIS";
            }
            return;
        }
    }

    /** "0120" -> "1.20" (bcdDevice: major byte + BCD minor). */
    static String formatBcd(String bcd) {
        try {
            int v = Integer.parseInt(bcd, 16);
            int major = (v >> 8) & 0xFF;
            int lo = v & 0xFF;
            int minor = ((lo >> 4) & 0x0F) * 10 + (lo & 0x0F);
            return major + "." + (minor < 10 ? "0" + minor : String.valueOf(minor));
        } catch (Exception e) {
            return bcd;
        }
    }

    /** Command with echo check (retries until response cmd/sub matches). */
    static byte[] checked(int cmd, int sub, byte[] data) {
        byte[] report = buildReport(cmd, sub, data);
        for (int attempt = 0; attempt < 6; attempt++) {
            byte[] resp = hidExchange(report);
            if (resp == null || resp.length < 2) {
                continue;
            }
            if ((resp[0] & 0xFF) == cmd && (sub < 0 || (resp[1] & 0xFF) == sub)) {
                return resp;
            }
        }
        return null;
    }

    /** VIA GET_KEYCODE (0x04) for layer/row/col; echoes 04 layer row col keycodeHi keycodeLo. */
    static byte[] keycodeCommand(int layer, int row, int col) {
        byte[] report = new byte[33];
        report[0] = 0x00;
        report[1] = 0x04;
        report[2] = (byte) layer;
        report[3] = (byte) row;
        report[4] = (byte) col;
        for (int attempt = 0; attempt < 6; attempt++) {
            byte[] resp = hidExchange(report);
            if (resp != null && resp.length >= 6
                    && (resp[0] & 0xFF) == 0x04
                    && (resp[1] & 0xFF) == layer
                    && (resp[2] & 0xFF) == row
                    && (resp[3] & 0xFF) == col) {
                return resp;
            }
        }
        return null;
    }

    /** Command without echo check (Vial info does not echo the command). */
    static byte[] raw(byte[] payload) {
        byte[] report = new byte[33];
        System.arraycopy(payload, 0, report, 1, Math.min(payload.length, 32));
        for (int attempt = 0; attempt < 4; attempt++) {
            byte[] resp = hidExchange(report);
            if (resp != null && resp.length > 0) {
                return resp;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- lighting ----

    /**
     * Reads the current direct LED colours (RPi 0xFC/0x0B), 9 LEDs per packet.
     * Returns HSV triples 0..255 per LED (length 3 * n) or null when no keyboard is cached.
     */
    public static synchronized int[] readDirectLeds() {
        List<Led> leds = cachedLeds;
        if (leds == null || leds.isEmpty()) {
            return null;
        }
        int n = leds.size();
        int[] out = new int[n * 3];
        int retrieved = 0;
        while (retrieved < n) {
            int count = Math.min(9, n - retrieved);
            byte[] data = {(byte) (retrieved & 0xFF), (byte) ((retrieved >> 8) & 0xFF), 9};
            byte[] resp = checked(0xFC, 0x0B, data);
            if (resp == null) {
                return out;
            }
            for (int i = 0; i < count; i++) {
                int off = 5 + i * 3;
                if (off + 2 >= resp.length) {
                    break;
                }
                out[(retrieved + i) * 3] = resp[off] & 0xFF;
                out[(retrieved + i) * 3 + 1] = resp[off + 1] & 0xFF;
                out[(retrieved + i) * 3 + 2] = resp[off + 2] & 0xFF;
            }
            retrieved += count;
        }
        cachedDirect = out.clone();
        return out;
    }

    /** Last known direct LED colours (updated by readDirectLeds/sendDirectLeds), or null. */
    public static synchronized int[] getCachedDirect() {
        return cachedDirect;
    }

    /** Updates the cache after the app changed all direct colours itself (e.g. preset loaded). */
    public static synchronized void setCachedDirect(int[] hsv) {
        if (hsv != null) {
            cachedDirect = hsv.clone();
        }
    }

    /** Sends direct LED colours to the keyboard (VialRGB 0x07/0x42, 9 LEDs per packet). */
    public static synchronized boolean sendDirectLeds(int[] hsv) {
        return sendDirectLeds(hsv, true);
    }

    /**
     * Sends direct LED colours. updateBase=false for animation/mix frames: they must not
     * replace the base colours used to restore press colours (otherwise a dark splash
     * frame becomes the "base" and a typed key stays dark after release).
     */
    public static synchronized boolean sendDirectLeds(int[] hsv, boolean updateBase) {
        List<Led> leds = cachedLeds;
        if (leds == null || hsv == null || hsv.length < leds.size() * 3) {
            return false;
        }
        int n = leds.size();
        int sent = 0;
        while (sent < n) {
            int count = Math.min(9, n - sent);
            byte[] data = new byte[3 + count * 3];
            data[0] = (byte) (sent & 0xFF);
            data[1] = (byte) ((sent >> 8) & 0xFF);
            data[2] = (byte) count;
            for (int i = 0; i < count * 3; i++) {
                data[3 + i] = (byte) hsv[sent * 3 + i];
            }
            if (checked(0x07, 0x42, data) == null) {
                return false;
            }
            sent += count;
        }
        if (updateBase) {
            cachedDirect = hsv.clone();
        }
        return true;
    }

    /**
     * Switches the keyboard to the direct LED effect (preset 7, effect 1 = DIRECT).
     * saveIndex=true writes the preset index into the keyboard's EEPROM.
     */
    public static synchronized boolean setDirectMode(boolean saveIndex) {
        byte[] preset = new byte[9];
        preset[0] = 7;               // temp preset index
        preset[1] = (byte) 0xFF;     // flags: all LEDs
        preset[2] = 1;               // effect = VIALRGB_EFFECT_DIRECT (uint16 LE)
        preset[3] = 0;
        preset[4] = (byte) 255;      // speed
        preset[5] = 1;               // fixed hue
        preset[6] = 2;               // startup animation B_FADE_VAL
        preset[7] = (byte) 255;      // hue
        preset[8] = (byte) 255;      // sat
        if (checked(0xFC, 0x06, preset) == null) {
            return false;
        }
        boolean ok = setCurrentPresetIndex(7, saveIndex);
        if (!ok) {
        }
        directKnown = ok;
        if (ok) {
            lightingOff = false;
        }
        return ok;
    }

    public static boolean isLightingOff() {
        return lightingOff;
    }

    /** Global lighting on/off without touching the direct LED buffer (effect OFF / DIRECT). */
    public static synchronized boolean setLightingOn(boolean on) {
        if (on) {
            boolean ok = setDirectMode(false);
            if (ok) {
                lightingOff = false;
            }
            return ok;
        }
        directKnown = false;
        byte[] preset = new byte[9];
        preset[0] = 7;
        preset[1] = (byte) 0xFF;
        preset[2] = 0;               // effect = VIALRGB_EFFECT_OFF
        preset[3] = 0;
        preset[4] = (byte) 255;
        preset[5] = 1;
        preset[6] = 2;
        preset[7] = (byte) 255;
        preset[8] = (byte) 255;
        if (checked(0xFC, 0x06, preset) == null) {
            return false;
        }
        boolean ok = setCurrentPresetIndex(7, false);
        if (ok) {
            lightingOff = true;
        }
        return ok;
    }

    /** Global brightness (0xFC/0x09, byte 2; 0..255). */
    public static synchronized int getBrightness() {
        byte[] r = checked(0xFC, 0x09, null);
        return (r != null && r.length >= 3) ? (r[2] & 0xFF) : 255;
    }

    /** Sets the global brightness (0xFC/0x0A, byte 2; 0..255). */
    public static synchronized boolean setBrightness(int value) {
        return checked(0xFC, 0x0A, new byte[]{(byte) (value & 0xFF)}) != null;
    }

    /** Sets the global hue (0xFC/0x08, byte 2; 0..255). */
    public static synchronized boolean setHue(int value) {
        return checked(0xFC, 0x08, new byte[]{(byte) (value & 0xFF)}) != null;
    }

    /** Global hue (0xFC/0x07, byte 2; 0..255). */
    public static synchronized int getHue() {
        byte[] r = checked(0xFC, 0x07, null);
        return (r != null && r.length >= 3) ? (r[2] & 0xFF) : 255;
    }

    /** Raw 9-byte preset configuration (idx, flags, effect LE16, speed, fixed_hue, startup, hue, sat) or null. */
    public static synchronized byte[] getPresetRaw(int idx) {
        byte[] r = checked(0xFC, 0x05, new byte[]{(byte) idx});
        if (r == null || r.length < 11) {
            return null;
        }
        byte[] out = new byte[9];
        System.arraycopy(r, 2, out, 0, 9);
        return out;
    }

    /** Writes a raw 9-byte preset back (0xFC/0x06). */
    public static synchronized boolean setPresetRaw(byte[] data9) {
        return data9 != null && data9.length == 9 && checked(0xFC, 0x06, data9) != null;
    }

    /** Current preset index (0xFC/0x03, byte 2). */
    public static synchronized int currentIndex() {
        byte[] r = checked(0xFC, 0x03, null);
        return (r != null && r.length >= 4) ? (r[2] & 0xFF) : -1;
    }

    /** Persists the temp preset 7 index (the effect currently shown on the keyboard). */
    public static synchronized boolean keepEffect() {
        return setCurrentPresetIndex(7, true);
    }

    /** Applies a firmware effect (VialRGB effect id) to temp preset 7, global hue/sat used. */
    public static synchronized boolean applyEffect(int effectId, int speed) {
        return applyEffect(effectId, speed, false, 255, 255);
    }

    /**
     * Applies a firmware effect to temp preset 7.
     * fixedHue=false: the effect uses the global hue (firmware default colouring);
     * fixedHue=true: the effect uses the given hue/sat (own colour) instead.
     */
    public static synchronized boolean applyEffect(int effectId, int speed, boolean fixedHue, int hue, int sat) {
        byte[] preset = new byte[9];
        preset[0] = 7;
        preset[1] = (byte) 0xFF;
        preset[2] = (byte) (effectId & 0xFF);
        preset[3] = (byte) ((effectId >> 8) & 0xFF);
        preset[4] = (byte) (speed & 0xFF);
        preset[5] = (byte) (fixedHue ? 1 : 0);
        preset[6] = 2;               // startup animation B_FADE_VAL
        preset[7] = (byte) (hue & 0xFF);
        preset[8] = (byte) (sat & 0xFF);
        if (checked(0xFC, 0x06, preset) == null) {
            return false;
        }
        directKnown = false;
        boolean ok = setCurrentPresetIndex(7, false);
        if (ok) {
            lightingOff = false;
        }
        return ok;
    }

    /** Cancels unsaved changes: reloads the saved direct LEDs (0xFC/0x0E) and saved preset index. */
    public static synchronized boolean revertToSavedLighting() {
        byte[] r = checked(0xFC, 0x03, null);
        int saved = (r != null && r.length >= 4) ? (r[3] & 0xFF) : 7;
        boolean ok = checked(0xFC, 0x0E, null) != null;
        ok &= setCurrentPresetIndex(saved, false);
        return ok;
    }

    /** Effect id of the currently selected preset (0 = OFF, 1 = DIRECT, ...); -1 unknown. */
    public static synchronized int currentEffect() {
        byte[] r = checked(0xFC, 0x03, null);
        if (r == null || r.length < 4) {
            return -1;
        }
        int idx = r[2] & 0xFF;
        byte[] p = checked(0xFC, 0x05, new byte[]{(byte) idx});
        if (p == null || p.length < 6) {
            return -1;
        }
        int eff = (p[4] & 0xFF) | ((p[5] & 0xFF) << 8);
        lightingOff = (eff == 0);
        return eff;
    }

    /** Sends one LED colour (Direct-Fastset, 1 LED). */
    public static synchronized boolean sendSingleLed(int idx, int h, int s, int v) {
        byte[] data = new byte[6];
        data[0] = (byte) (idx & 0xFF);
        data[1] = (byte) ((idx >> 8) & 0xFF);
        data[2] = 1;
        data[3] = (byte) (h & 0xFF);
        data[4] = (byte) (s & 0xFF);
        data[5] = (byte) (v & 0xFF);
        return checked(0x07, 0x42, data) != null;
    }

    /** Drops the cached "keyboard is in Direct mode" knowledge (a preset was put back). */
    static synchronized void forgetDirect() {
        directKnown = false;
    }

    /** Makes sure the keyboard is in Direct mode (skips the two commands when already known). */
    public static synchronized boolean ensureDirect() {
        if (lightingOff) {
            return false;      // light is off on purpose: do not switch it back on
        }
        if (directKnown) {
            return true;
        }
        return setDirectMode(false);
    }

    /**
     * True when the keyboard is showing DIRECT (the per-key colours). An unknown
     * state is asked once (currentEffect); a firmware effect answers false, so the
     * press-colour runtime can leave it alone instead of switching it to DIRECT.
     */
    public static synchronized boolean isDirectEffect() {
        if (directKnown) {
            return true;
        }
        if (currentEffect() == 1) {
            directKnown = true;
            return true;
        }
        return false;
    }

    public static synchronized boolean setCurrentPresetIndex(int index, boolean saveIndex) {
        return checked(0xFC, 0x04, new byte[]{(byte) index, (byte) (saveIndex ? 1 : 0)}) != null;
    }

    /** Saves the current direct LED colours (and the preset index) in the keyboard EEPROM. */
    public static synchronized boolean saveLighting() {
        // Save the direct LEDs FIRST: setting the preset index with save=1 reloads the
        // previously saved LEDs into the current buffer (measured 20.12.2026).
        boolean ok = checked(0xFC, 0x0D, null) != null;
        ok &= setCurrentPresetIndex(7, true);
        return ok;
    }

    private static byte[] buildReport(int cmd, int sub, byte[] data) {
        byte[] report = new byte[33];
        report[0] = 0x00;
        report[1] = (byte) cmd;
        if (sub >= 0) {
            report[2] = (byte) sub;
        }
        if (data != null) {
            int off = sub >= 0 ? 3 : 2;
            System.arraycopy(data, 0, report, off, Math.min(data.length, 32 - (off - 1)));
        }
        return report;
    }

    private static byte[] readBytes(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        } catch (Exception e) {
            return null;
        }
    }

    private static String readText(File f) {
        byte[] b = readBytes(f);
        return b == null ? null : new String(b);
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }
}
