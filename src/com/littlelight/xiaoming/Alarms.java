package com.littlelight.xiaoming;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.Calendar;
import java.util.TimeZone;

/** Stores the alarm list from the app and schedules each next ring with the system. */
final class Alarms {
    static final String ACTION = "com.littlelight.xiaoming.ALARM";
    static final int SNOOZE_CODE = 7;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("ll", Context.MODE_PRIVATE);
    }

    static void save(Context c, String json) {
        String alarms = json, skip = "[]";
        try {
            if (json.trim().startsWith("{")) {
                JSONObject o = new JSONObject(json);
                alarms = o.optJSONArray("alarms") == null ? "[]" : o.getJSONArray("alarms").toString();
                skip = o.optJSONArray("skip") == null ? "[]" : o.getJSONArray("skip").toString();
            }
        } catch (Exception ignored) { }
        prefs(c).edit().putString("alarms", alarms).putString("skip", skip).commit();
        scheduleAll(c);
    }

    /** True if this repeating alarm should stay quiet today (task already done or removed for today). */
    static boolean skippedToday(Context c, String id) {
        if (id == null) return false;
        String key = id + "|" + new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
        try {
            JSONArray a = new JSONArray(prefs(c).getString("skip", "[]"));
            for (int i = 0; i < a.length(); i++) if (key.equals(a.optString(i))) return true;
        } catch (Exception ignored) { }
        return false;
    }

    static void snooze(Context c, String title, int minutes) { snooze(c, title, minutes, ""); }

    static void snooze(Context c, String title, int minutes, String open) {
        long t = System.currentTimeMillis() + minutes * 60000L;
        prefs(c).edit().putLong("snT", t).putString("snTitle", title == null ? "" : title)
                .putString("snOpen", open == null ? "" : open).commit();
        scheduleAll(c);
    }

    static boolean canExact(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    static synchronized void scheduleAll(Context c) {
        SharedPreferences p = prefs(c);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        for (String s : p.getString("codes", "").split(",")) {
            if (s.isEmpty()) continue;
            try {
                int code = Integer.parseInt(s);
                PendingIntent pi = PendingIntent.getBroadcast(c, code,
                        new Intent(c, AlarmReceiver.class).setAction(ACTION),
                        PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
                if (pi != null) { am.cancel(pi); pi.cancel(); }
            } catch (Exception ignored) { }
        }
        StringBuilder codes = new StringBuilder();
        long now = System.currentTimeMillis();
        try {
            JSONArray a = new JSONArray(p.getString("alarms", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                long t = next(o.optString("date"), o.optString("time"), o.optString("rep", "once"), now, TimeZone.getDefault());
                if (t < 0) continue;
                String id = o.optString("id");
                int code = (id.hashCode() & 0x7fffffff) | 0x1000;
                set(c, am, code, t, o.optString("title"), id, o.optString("open"));
                codes.append(code).append(',');
            }
        } catch (Exception ignored) { }
        long st = p.getLong("snT", 0);
        if (st > now) {
            set(c, am, SNOOZE_CODE, st, p.getString("snTitle", ""), "snooze", p.getString("snOpen", ""));
            codes.append(SNOOZE_CODE).append(',');
        }
        p.edit().putString("codes", codes.toString()).apply();
    }

    static void set(Context c, AlarmManager am, int code, long t, String title, String id, String open) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(ACTION)
                .putExtra("title", title).putExtra("id", id).putExtra("open", open);
        PendingIntent pi = PendingIntent.getBroadcast(c, code, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            if (canExact(c)) {
                PendingIntent show = PendingIntent.getActivity(c, 0,
                        new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(t, show), pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
        }
    }

    /** Next ring time in ms after now, or -1. rep: "once", "daily" or "w:0,2,4" (0 = Sunday). */
    static long next(String date, String time, String rep, long now, TimeZone tz) {
        try {
            String[] hm = time.split(":");
            int h = Integer.parseInt(hm[0]), m = Integer.parseInt(hm[1]);
            String[] d = date.split("-");
            Calendar c = Calendar.getInstance(tz);
            c.clear();
            c.set(Integer.parseInt(d[0]), Integer.parseInt(d[1]) - 1, Integer.parseInt(d[2]), h, m, 0);
            if ("once".equals(rep)) {
                long t = c.getTimeInMillis();
                return t > now ? t : -1;
            }
            boolean[] days = new boolean[7];
            if ("daily".equals(rep)) Arrays.fill(days, true);
            else if (rep.startsWith("w:")) {
                for (String s : rep.substring(2).split(",")) if (!s.isEmpty()) days[Integer.parseInt(s.trim())] = true;
            }
            boolean any = false;
            for (boolean b : days) any |= b;
            if (!any) return -1;
            if (c.getTimeInMillis() <= now) {
                Calendar n = Calendar.getInstance(tz);
                n.setTimeInMillis(now);
                c.clear();
                c.set(n.get(Calendar.YEAR), n.get(Calendar.MONTH), n.get(Calendar.DAY_OF_MONTH), h, m, 0);
            }
            for (int k = 0; k < 9; k++) {
                if (c.getTimeInMillis() > now && days[c.get(Calendar.DAY_OF_WEEK) - 1]) return c.getTimeInMillis();
                c.add(Calendar.DATE, 1);
                c.set(Calendar.HOUR_OF_DAY, h);
                c.set(Calendar.MINUTE, m);
            }
        } catch (Exception ignored) { }
        return -1;
    }
}
