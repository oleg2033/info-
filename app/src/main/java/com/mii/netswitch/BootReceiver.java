package com.mii.netswitch;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Starts the monitoring service after a reboot if the user left it on. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (new Prefs(context).serviceWanted()) {
            try {
                MonitorService.start(context);
            } catch (Throwable ignored) { }
        }
    }
}
