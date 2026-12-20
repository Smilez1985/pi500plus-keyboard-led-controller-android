package org.pi500kbd.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Restarts the lighting service after boot (10.5): key runtime and saved mix. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }
        LightingService.start(context);
        if (LastState.MODE_MIX.equals(LastState.mode(context))) {
            LightingService.startMix(context, LastState.effect(context), LastState.preset(context));
        }
    }
}
