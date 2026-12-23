package org.pi500kbd.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.Nullable;

import java.util.List;

/**
 * Foreground service (10.5): keeps the key runtime (shortcut, press colours) and a
 * software mix (effect over own preset) alive while the app UI is closed.
 */
public class LightingService extends Service {

    public static final String ACTION_START = "org.pi500kbd.action.START";
    public static final String ACTION_STOP = "org.pi500kbd.action.STOP";
    public static final String ACTION_MIX_START = "org.pi500kbd.action.MIX_START";
    public static final String ACTION_MIX_STOP = "org.pi500kbd.action.MIX_STOP";
    public static final String EXTRA_EFFECT = "effect";
    public static final String EXTRA_PRESET = "preset";

    private static final String CHANNEL = "lighting";
    private static final int NOTIF_ID = 5001;

    private final InputRuntime inputRuntime = new InputRuntime();
    private final Handler handler = new Handler(Looper.getMainLooper());
    /** 10.8: implicit status broadcasts only reach a registered receiver (Android 8+). */
    private final StatusReceiver statusReceiver = new StatusReceiver();
    private boolean statusReceiverRegistered;

    private boolean mixRunning;
    private boolean mixBusy;
    private int mixEffect = -1;
    private int[] mixPreset;
    private SoftwareEffect.Engine mixEngine;
    private List<Keyboard.Led> mixLeds;
    private long mixStart;
    /** Key hits for key-reactive software effects (splash, heatmap, reactive …) in the service mix. */
    private final InputHub.Listener mixKeyListener = new InputHub.Listener() {
        @Override
        public void onKey(int code, boolean down) {
            if (!down || !mixRunning) {
                return;
            }
            final int kc = KeyLabels.linuxToKeycode(code);
            if (kc < 0) {
                return;
            }
            handler.post(() -> {
                if (!mixRunning || mixEngine == null || mixLeds == null) {
                    return;
                }
                int[] kcs = Keyboard.getKeycodes();
                if (kcs == null) {
                    return;
                }
                for (int i = 0; i < kcs.length && i < mixLeds.size(); i++) {
                    if (kcs[i] == kc) {
                        mixEngine.hit(i, SystemClock.elapsedRealtime() - mixStart);
                        break;
                    }
                }
            });
        }
    };

    public static void start(Context ctx) {
        Intent i = new Intent(ctx, LightingService.class).setAction(ACTION_START);
        if (Build.VERSION.SDK_INT >= 26) {
            ctx.startForegroundService(i);
        } else {
            ctx.startService(i);
        }
    }

    public static void stop(Context ctx) {
        ctx.stopService(new Intent(ctx, LightingService.class));
    }

    public static void startMix(Context ctx, int effect, String preset) {
        Intent i = new Intent(ctx, LightingService.class).setAction(ACTION_MIX_START)
                .putExtra(EXTRA_EFFECT, effect).putExtra(EXTRA_PRESET, preset);
        if (Build.VERSION.SDK_INT >= 26) {
            ctx.startForegroundService(i);
        } else {
            ctx.startService(i);
        }
    }

    public static void stopMix(Context ctx) {
        ctx.startService(new Intent(ctx, LightingService.class).setAction(ACTION_MIX_STOP));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        UsbHid.init(this);
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL,
                    getString(R.string.service_channel), NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(ch);
        }
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        Notification n = b.setContentTitle(getString(R.string.service_title))
                .setContentText(getString(R.string.service_text))
                .setSmallIcon(R.drawable.ic_light)
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(NOTIF_ID, n);
        }
        inputRuntime.start(this);
        registerStatusReceiver();
    }

    private void registerStatusReceiver() {
        if (statusReceiverRegistered) {
            return;
        }
        IntentFilter f = new IntentFilter();
        f.addAction(StatusOverlay.ACTION_SET);
        f.addAction(StatusOverlay.ACTION_CLEAR);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(statusReceiver, f, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(statusReceiver, f);
        }
        statusReceiverRegistered = true;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_MIX_START.equals(action)) {
            mixEffect = intent.getIntExtra(EXTRA_EFFECT, -1);
            String preset = intent.getStringExtra(EXTRA_PRESET);
            int[] hsv = preset == null ? null : new PatternStore(this).load(preset);
            if (mixEffect > 0 && hsv != null) {
                startMixLoop(mixEffect, hsv);
            }
        } else if (ACTION_MIX_STOP.equals(action)) {
            stopMixLoop();
        } else if (ACTION_STOP.equals(action)) {
            stopSelf();
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        stopMixLoop();
        inputRuntime.stop();
        if (statusReceiverRegistered) {
            try {
                unregisterReceiver(statusReceiver);
            } catch (Throwable ignored) {
            }
            statusReceiverRegistered = false;
        }
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    // ------------------------------------------------ software mix (frames) ----

    private void startMixLoop(int effect, int[] preset) {
        stopMixLoop();
        mixRunning = true;
        mixEffect = effect;
        mixPreset = preset;
        mixEngine = null;
        mixLeds = null;
        mixStart = SystemClock.elapsedRealtime();
        InputHub.get().add(mixKeyListener);
        handler.postDelayed(mixTick, 100);
    }

    private void stopMixLoop() {
        mixRunning = false;
        handler.removeCallbacks(mixTick);
        InputHub.get().remove(mixKeyListener);
    }

    private final Runnable mixTick = new Runnable() {
        @Override
        public void run() {
            if (!mixRunning || mixEffect <= 0 || mixPreset == null) {
                mixRunning = false;
                return;
            }
            if (mixBusy) {
                handler.postDelayed(this, 10);
                return;
            }
            if (mixLeds == null || mixLeds.isEmpty()) {
                mixLeds = Keyboard.getLeds();
                if (mixLeds == null || mixLeds.isEmpty()) {
                    Keyboard.detect();
                    mixLeds = Keyboard.getLeds();
                }
            }
            if (mixLeds == null || mixLeds.isEmpty()) {
                handler.postDelayed(this, 500);
                return;
            }
            if (mixEngine == null) {
                mixEngine = new SoftwareEffect.Engine(mixLeds, mixPreset, EffectTempo.get(LightingService.this));
            }
            final int[] frame = mixEngine.render(mixEffect,
                    SystemClock.elapsedRealtime() - mixStart);
            mixBusy = true;
            new Thread(() -> {
                Keyboard.ensureDirect();
                Keyboard.sendDirectLeds(frame, false);
                mixBusy = false;
                handler.postDelayed(mixTick, 20);
            }).start();
        }
    };
}
