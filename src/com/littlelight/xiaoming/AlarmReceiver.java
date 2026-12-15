package com.littlelight.xiaoming;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Fired by the system at alarm time: start ringing, then schedule the next rings. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String id = i.getStringExtra("id");
        String title = i.getStringExtra("title");
        if ("snooze".equals(id)) Alarms.prefs(c).edit().remove("snT").commit();
        if (Alarms.skippedToday(c, id)) { Alarms.scheduleAll(c); return; }
        Intent s = new Intent(c, RingService.class).setAction(RingService.RING)
                .putExtra("title", title).putExtra("open", i.getStringExtra("open"));
        try {
            c.startForegroundService(s);
        } catch (Exception e) {
            RingService.fallbackNotify(c, title);
        }
        Alarms.scheduleAll(c);
    }
}
