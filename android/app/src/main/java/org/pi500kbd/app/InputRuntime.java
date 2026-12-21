package org.pi500kbd.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.Toast;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The key-driven runtime: shortcut (light on/off) and press colours (10.3).
 *
 * Owned by MainActivity today; written so that a foreground service (10.5) can own
 * the same object later without changes: only start(Context) / stop() are needed and
 * no UI classes are referenced (Toast uses the application context).
 */
public final class InputRuntime {

    /** Minimum time the press colour stays visible (so a quick tap is seen). */
    private static final long PRESS_MIN_MS = 250;

    private final InputListener listener = new InputListener();
    private final Set<Integer> pressedKeys = new HashSet<>();
    private final Map<Integer, int[]> pressBase = new ConcurrentHashMap<>();
    private final Map<Integer, Long> pressDownAt = new ConcurrentHashMap<>();
    private final Map<Integer, java.util.concurrent.ScheduledFuture<?>> pressPending =
            new ConcurrentHashMap<>();
    private final ExecutorService pressExec = Executors.newSingleThreadExecutor();
    private final java.util.concurrent.ScheduledExecutorService pressSched =
            Executors.newSingleThreadScheduledExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private Context appContext;
    private boolean comboFired;
    private int[] keycodes;
    private boolean running;

    public void start(Context context) {
        appContext = context.getApplicationContext();
        if (!ShizukuShell.isShizukuAvailable() || !ShizukuShell.hasPermission()) {
            return;
        }
        running = true;
        listener.start(this::onKey);
    }

    public void stop() {
        running = false;
        listener.stop();
        pressedKeys.clear();
        comboFired = false;
    }

    public boolean isRunning() {
        return running;
    }

    private void onKey(int code, boolean down) {
        handlePressColour(code, down);
        if (down) {
            pressedKeys.add(code);
        } else {
            pressedKeys.remove(code);
        }
        if (pressedKeys.isEmpty()) {
            comboFired = false;
            return;
        }
        if (comboFired || appContext == null) {
            return;
        }
        int[] combo = Shortcuts.get(appContext);
        if (combo.length == 0) {
            return;
        }
        for (int c : combo) {
            if (!pressedKeys.contains(c)) {
                return;
            }
        }
        comboFired = true;
        pressExec.execute(() -> {
            int eff = Keyboard.currentEffect();
            final boolean targetOn = eff == 0;      // off -> on, everything else -> off
            final Context ctxMix = appContext;
            boolean ok;
            if (!targetOn) {
                // switching off: a running software mix must stop, it would switch the light on again
                if (ctxMix != null) {
                    LightingService.stopMix(ctxMix);
                }
                ok = Keyboard.setLightingOn(false);
            } else {
                ok = Keyboard.setLightingOn(true);
                if (ok && ctxMix != null && LastState.MODE_MIX.equals(LastState.mode(ctxMix))) {
                    LightingService.startMix(ctxMix, LastState.effect(ctxMix), LastState.preset(ctxMix));
                }
            }
            final int msg = ok ? (targetOn ? R.string.light_is_on : R.string.light_is_off)
                    : R.string.light_send_failed;
            final Context ctx = appContext;
            if (ctx != null) {
                handler.post(() -> Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show());
            }
        });
    }

    /** 10.3 press colours: key down -> press colour for that LED, key up -> its colour again. */
    private void handlePressColour(int code, boolean down) {
        if (appContext == null) {
            return;
        }
        final long pressStart = SystemClock.elapsedRealtime();
        final int kc = KeyLabels.linuxToKeycode(code);
        if (kc < 0) {
            return;
        }
        final Context ctx = appContext;
        pressExec.execute(() -> {
            try {
                if (keycodes == null || keycodes.length == 0) {
                    keycodes = Keyboard.getKeycodes();
                }
                if (keycodes == null || keycodes.length == 0) {
                    Keyboard.detect();
                    keycodes = Keyboard.getKeycodes();
                }
                if (keycodes == null) {
                    return;
                }
                int led = -1;
                for (int i = 0; i < keycodes.length; i++) {
                    if (keycodes[i] == kc) {
                        led = i;
                        break;
                    }
                }
                if (led < 0) {
                    return;
                }
                if (Keyboard.isLightingOff()) {
                    return;      // light is off: typing must not switch it on through a press colour
                }
                int[] press = PressColours.get(ctx, led);
                if (press == null) {
                    return;
                }
                if (down) {
                    // a pending restore of this key must not race with the new press
                    java.util.concurrent.ScheduledFuture<?> pending = pressPending.remove(led);
                    if (pending != null) {
                        pending.cancel(false);
                    }
                    // base colour: keep the one we stored for this press session; only read the
                    // buffer when there is none (otherwise a quick re-press would read our own
                    // press colour as the base and the key would stay in the press colour)
                    if (!pressBase.containsKey(led)) {
                        int[] cur = Keyboard.getCachedDirect();
                        if (cur == null || led * 3 + 2 >= cur.length) {
                            cur = Keyboard.readDirectLeds();
                        }
                        if (cur != null && led * 3 + 2 < cur.length) {
                            pressBase.put(led, new int[]{cur[led * 3], cur[led * 3 + 1], cur[led * 3 + 2]});
                        }
                    }
                    pressDownAt.put(led, SystemClock.elapsedRealtime());
                    Keyboard.ensureDirect();
                    Keyboard.sendSingleLed(led, press[0], press[1], press[2]);
                    android.util.Log.i("Pi500Kbd", "press latency " + (SystemClock.elapsedRealtime() - pressStart) + " ms");
                } else {
                    Long t0 = pressDownAt.remove(led);
                    long dt = t0 == null ? PRESS_MIN_MS : SystemClock.elapsedRealtime() - t0;
                    long wait = Math.max(0, PRESS_MIN_MS - dt);
                    final int[] base = pressBase.get(led);
                    if (base == null) {
                        return;
                    }
                    final int ledF = led;
                    Runnable restore = () -> pressExec.execute(() -> {
                        int[] b = pressBase.remove(ledF);
                        if (b != null && !Keyboard.isLightingOff()) {
                            Keyboard.sendSingleLed(ledF, b[0], b[1], b[2]);
                        }
                    });
                    if (wait == 0) {
                        restore.run();
                    } else {
                        java.util.concurrent.ScheduledFuture<?> f =
                                pressSched.schedule(restore, wait, java.util.concurrent.TimeUnit.MILLISECONDS);
                        pressPending.put(ledF, f);
                    }
                }
            } catch (Throwable ignored) {
            }
        });
    }
}
