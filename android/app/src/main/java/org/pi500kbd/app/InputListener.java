package org.pi500kbd.app;

import android.os.SystemClock;

/**
 * Reads the keyboard's input events (root, read-only, NO EVIOCGRAB -- typing keeps
 * working) from the two keyboard input devices and reports key down/up.
 * Events from both HID interfaces are deduplicated (same code within 60 ms).
 */
public final class InputListener {

    public interface Callback {
        void onKey(int linuxCode, boolean down);

        /** Auto-repeat of a held key (value 2): keeps the key marked as held. */
        default void onRepeat(int linuxCode) {
        }
    }

    private static final String[] FALLBACK_PATHS = {"/dev/input/event5", "/dev/input/event8"};

    private volatile boolean running;
    private Callback callback;
    private Thread[] threads;
    private String[] paths = FALLBACK_PATHS;
    private final Object dedupeLock = new Object();
    private int lastCode = -1;
    private boolean lastDown = false;
    private long lastMs;

    public void start(Callback cb) {
        stop();
        callback = cb;
        running = true;
        paths = discoverPaths();
        threads = new Thread[paths.length];
        for (int i = 0; i < paths.length; i++) {
            final String path = paths[i];
            Thread t = new Thread(() -> runPath(path));
            t.setDaemon(true);
            threads[i] = t;
            t.start();
        }
    }

    /**
     * The event node numbers change when the keyboard re-enumerates (USB reset, firmware
     * flash), so find the Pi 500+ keyboard nodes by their device name instead of a fixed
     * event number. Only the keyboard interface (not Consumer/System Control) is used.
     */
    private static String[] discoverPaths() {
        try {
            ShizukuShell.Result r = ShizukuShell.exec(
                    "for d in /sys/class/input/event*; do "
                    + "n=$(cat $d/device/name 2>/dev/null); "
                    + "case \"$n\" in *Control*) ;; *Keyboard*) basename $d;; esac; done");
            java.util.List<String> found = new java.util.ArrayList<>();
            if (r != null && r.stdout != null) {
                for (String line : r.stdout.split("\\s+")) {
                    String name = line.trim();
                    if (name.startsWith("event") && !found.contains("/dev/input/" + name)) {
                        found.add("/dev/input/" + name);
                    }
                }
            }
            if (!found.isEmpty()) {
                java.util.Collections.sort(found);
                return found.toArray(new String[0]);
            }
        } catch (Throwable ignored) {
        }
        return FALLBACK_PATHS;
    }

    public void stop() {
        running = false;
        if (threads != null) {
            for (String path : paths) {
                ShizukuShell.inputClose(path);
            }
            threads = null;
        }
    }

    private void runPath(String path) {
        // The Shizuku UserService may still be binding when the listener starts: retry.
        while (running && ShizukuShell.inputOpen(path) < 0) {
            try {
                Thread.sleep(300);
            } catch (InterruptedException e) {
                return;
            }
        }
        if (!running) {
            return;
        }
        DevLog.debug("input listener an " + path);
        while (running) {
            long ev = ShizukuShell.inputRead(path, 250);
            if (ev == -1) {
                continue;
            }
            if (ev == -2) {
                if (!running) {
                    break;
                }
                try {
                    Thread.sleep(200);
                } catch (InterruptedException e) {
                    break;
                }
                ShizukuShell.inputOpen(path);
                continue;
            }
            int type = (int) ((ev >>> 32) & 0xFFFF);
            int code = (int) ((ev >>> 16) & 0xFFFF);
            int value = (int) (ev & 0xFFFF);
            if (type != 1) {        // EV_KEY
                continue;
            }
            if (value == 2) {                  // auto-repeat: keep the key marked as held
                if (callback != null) {
                    callback.onRepeat(code);
                }
                continue;
            }
            if (value != 0 && value != 1) {
                continue;
            }
            boolean down = value == 1;
            synchronized (dedupeLock) {
                long now = SystemClock.elapsedRealtime();
                // Both HID interfaces can report the same key; drop only an identical
                // (same code, same direction) duplicate. A fast down->up must NEVER be
                // swallowed, or the press colour of that key would stay forever.
                if (code == lastCode && down == lastDown && now - lastMs < 60) {
                    lastMs = now;
                    continue;
                }
                lastCode = code;
                lastDown = down;
                lastMs = now;
            }
            DevLog.key("key " + name(code) + " (" + code + ") " + (down ? "down" : "up")
                    + " [" + path + "]");
            if (callback != null) {
                callback.onKey(code, down);
            }
        }
        ShizukuShell.inputClose(path);
    }

    public static String name(int code) {
        switch (code) {
            case 1: return "Esc";
            case 14: return "Backspace";
            case 15: return "Tab";
            case 28: return "Enter";
            case 29: return "LEFTCTRL";
            case 42: return "LEFTSHIFT";
            case 54: return "RIGHTSHIFT";
            case 56: return "LEFTALT";
            case 58: return "CapsLock";
            case 57: return "Space";
            case 64: return "F6";
            case 97: return "RIGHTCTRL";
            case 100: return "RIGHTALT";
            case 125: return "LEFTMETA";
            case 126: return "RIGHTMETA";
            default:
                if (code >= 59 && code <= 68) {
                    return "F" + (code - 58);
                }
                return "KEY_" + code;
        }
    }
}
