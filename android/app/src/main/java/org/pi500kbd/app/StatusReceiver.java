package org.pi500kbd.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * 10.8: receives the agent-mesh status broadcasts and colours the F1-F12 row.
 *
 *   adb shell am broadcast -a org.pi500kbd.action.STATUS_SET   --es color '#22CC22'
 *   adb shell am broadcast -a org.pi500kbd.action.STATUS_SET   --es colors '#22CC22,#CC2222,,,,,,,,,,'
 *   adb shell am broadcast -a org.pi500kbd.action.STATUS_CLEAR
 *
 * Answer (result code 0 = ok, 1 = error; result data "gesetzt" / "zurueck" /
 * "fehler: <Grund>") so `am broadcast` shows what happened.
 */
public class StatusReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) {
            return;
        }
        final String action = intent.getAction();
        if (!StatusOverlay.ACTION_SET.equals(action) && !StatusOverlay.ACTION_CLEAR.equals(action)) {
            return;
        }
        final Context app = context.getApplicationContext();
        final String color = intent.getStringExtra(StatusOverlay.EXTRA_COLOR);
        final String colors = intent.getStringExtra(StatusOverlay.EXTRA_COLORS);
        final PendingResult pending = goAsync();
        new Thread(() -> {
            String r;
            try {
                r = StatusOverlay.ACTION_SET.equals(action)
                        ? StatusOverlay.set(app, color, colors)
                        : StatusOverlay.clear(app);
            } catch (Throwable t) {
                r = "fehler: " + t;
            }
            try {
                pending.setResultCode(r.startsWith("fehler") ? 1 : 0);
                pending.setResultData(r);
            } catch (Throwable ignored) {
                // not an ordered broadcast: nothing to report back
            }
            pending.finish();
        }, "status-broadcast").start();
    }
}
