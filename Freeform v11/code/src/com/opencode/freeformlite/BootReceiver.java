package com.opencode.freeformlite;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/** Starts the floating service after reboot, unless auto-start was turned off. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            SharedPreferences prefs =
                    context.getSharedPreferences("freeform_prefs", Context.MODE_PRIVATE);
            if (!prefs.getBoolean("autostart", true)) return;
            context.startService(new Intent(context, FloatingService.class));
        } catch (Throwable ignored) {
        }
    }
}
