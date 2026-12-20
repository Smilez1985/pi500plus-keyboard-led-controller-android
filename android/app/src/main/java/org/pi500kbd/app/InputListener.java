package org.pi500kbd.app;

import android.os.SystemClock;
import android.util.Log;

/**
 * Reads the keyboard's input events (root, read-only, NO EVIOCGRAB -- typing keeps
 * working) from the two keyboard input devices and reports key down/up.
 * Events from both HID interfaces are deduplicated (same code within 60 ms).
 */
public final class InputListener {

    public interface Callback {
        void onKey(int linuxCode, boolean down);
    }

    private static final String[] PATHS = {"/dev/input/event5", "/dev/input/event8"};

    private volatile boolean running;
    private Callback callback;
    private Thread[] threads;
    private final Object dedupeLock = new Object();
    private int lastCode = -1;
    private long lastMs;

    public void start(Callback cb) {
        stop();
        callback = cb;
        running = true;
        threads = new Thread[PATHS.length];
        for (int i = 0; i < PATHS.length; i++) {
            final String path = PATHS[i];
            Thread t = new Thread(() -> runPath(path));
            t.setDaemon(true);
            threads[i] = t;
            t.start();
        }
    }

    public void stop() {
        running = false;
        if (threads != null) {
            for (String path : PATHS) {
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
        Log.i("Pi500Kbd", "input listener an " + path);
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
            if (value != 0 && value != 1) {   // 2 = repeat
                continue;
            }
            boolean down = value == 1;
            synchronized (dedupeLock) {
                long now = SystemClock.elapsedRealtime();
                if (code == lastCode && now - lastMs < 60) {
                    lastMs = now;
                    continue;
                }
                lastCode = code;
                lastMs = now;
            }
            Log.i("Pi500Kbd", "key " + name(code) + " (" + code + ") " + (down ? "down" : "up")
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
