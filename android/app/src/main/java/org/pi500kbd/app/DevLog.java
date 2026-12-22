package org.pi500kbd.app;

import android.util.Log;

/**
 * Development logging only. Key presses are NEVER logged in a release build:
 * KEYS mirrors BuildConfig.DEBUG (debug = development, release = silent).
 * Before 1.0.0 this class and its callers in the input path are removed completely
 * (roadmap 8.10) — the app keeps working without any logging.
 */
public final class DevLog {

    private static final String TAG = "Pi500Kbd";

    /** True only in debug builds: key events may be logged while developing. */
    public static final boolean KEYS = BuildConfig.DEBUG;

    private DevLog() {
    }

    public static void key(String message) {
        if (KEYS) {
            Log.i(TAG, message);
        }
    }

    public static void debug(String message) {
        if (BuildConfig.DEBUG) {
            Log.i(TAG, message);
        }
    }
}
