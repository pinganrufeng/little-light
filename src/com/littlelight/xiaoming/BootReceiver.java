package com.littlelight.xiaoming;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** After restart, app update, clock or time-zone change: schedule all alarms again. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Alarms.scheduleAll(c);
        WidgetProvider.update(c);
    }
}
