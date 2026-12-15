package com.littlelight.xiaoming;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.AssetFileDescriptor;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import java.lang.ref.WeakReference;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Plays the alarm sound in a loop until Stop or Snooze (safety stop after 10 minutes). */
public class RingService extends Service {
    static final String RING = "com.littlelight.xiaoming.RING";
    static final String STOP = "com.littlelight.xiaoming.STOP";
    static final String SNOOZE = "com.littlelight.xiaoming.SNOOZE";
    static final long MAX_RING_MS = 10 * 60 * 1000L;

    static volatile String curTitle = "";
    static volatile boolean ringing = false;
    static volatile String curOpen = "";
    static WeakReference<RingActivity> act;

    private MediaPlayer mp;
    private Vibrator vib;
    private PowerManager.WakeLock wl;
    private final Handler h = new Handler(Looper.getMainLooper());

    static boolean zh(Context c) {
        return !"en".equals(Alarms.prefs(c).getString("lang", "zh"));
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        String a = i == null ? RING : i.getAction();
        if (STOP.equals(a)) { stopAll(); return START_NOT_STICKY; }
        if (SNOOZE.equals(a)) {
            Alarms.snooze(this, curTitle, i.getIntExtra("min", 5), curOpen);
            stopAll();
            return START_NOT_STICKY;
        }
        String t = i == null ? null : i.getStringExtra("title");
        if (t == null) t = "";
        String o = i == null ? null : i.getStringExtra("open");
        if (!ringing || curOpen.isEmpty()) curOpen = o == null ? "" : o;
        if (ringing && !curTitle.isEmpty() && !t.isEmpty() && !curTitle.contains(t)) curTitle = curTitle + " · " + t;
        else if (!t.isEmpty() || curTitle.isEmpty()) curTitle = t;
        Notification n = build();
        if (Build.VERSION.SDK_INT >= 29) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(1, n);
        if (!ringing) { ringing = true; startSound(); }
        try {
            startActivity(new Intent(this, RingActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION));
        } catch (Exception ignored) { }
        RingActivity ra = act == null ? null : act.get();
        if (ra != null) ra.refresh();
        h.removeCallbacksAndMessages(null);
        h.postDelayed(this::stopAll, MAX_RING_MS);
        return START_NOT_STICKY;
    }

    private PendingIntent svc(String action, int min, int code) {
        Intent i = new Intent(this, RingService.class).setAction(action).putExtra("min", min);
        return PendingIntent.getService(this, code, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification build() {
        boolean zh = zh(this);
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel("ring") == null) {
            NotificationChannel ch = new NotificationChannel("ring", zh ? "闹钟" : "Alarms", NotificationManager.IMPORTANCE_HIGH);
            ch.setSound(null, null);
            ch.enableVibration(false);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            ch.setBypassDnd(true);
            nm.createNotificationChannel(ch);
        }
        PendingIntent full = PendingIntent.getActivity(this, 2,
                new Intent(this, RingActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String time = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
        return new Notification.Builder(this, "ring")
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(0xFF7C3AED)
                .setContentTitle(curTitle.isEmpty() ? (zh ? "小明 · 闹钟" : "Little Light alarm") : curTitle)
                .setContentText(time + (zh ? "  · 小明" : "  · Little Light"))
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setShowWhen(true)
                .setFullScreenIntent(full, true)
                .setContentIntent(full)
                .addAction(new Notification.Action.Builder((Icon) null, zh ? "停止" : "Stop", svc(STOP, 0, 3)).build())
                .addAction(new Notification.Action.Builder((Icon) null, zh ? "5分钟后" : "Snooze 5 min", svc(SNOOZE, 5, 4)).build())
                .addAction(new Notification.Action.Builder((Icon) null, zh ? "10分钟后" : "Snooze 10 min", svc(SNOOZE, 10, 5)).build())
                .build();
    }

    private static AudioAttributes alarmAttrs() {
        return new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
    }

    static int soundRes(String s) {
        if ("glow".equals(s)) return R.raw.glow;
        if ("pulse".equals(s)) return R.raw.pulse;
        return R.raw.chime;
    }

    private void startSound() {
        AudioManager au = (AudioManager) getSystemService(AUDIO_SERVICE);
        try {
            if (au != null && au.getStreamVolume(AudioManager.STREAM_ALARM) == 0) {
                au.setStreamVolume(AudioManager.STREAM_ALARM, Math.max(1, au.getStreamMaxVolume(AudioManager.STREAM_ALARM) / 2), 0);
            }
        } catch (Exception ignored) { }
        try {
            mp = new MediaPlayer();
            mp.setAudioAttributes(alarmAttrs());
            AssetFileDescriptor fd = getResources().openRawResourceFd(soundRes(Alarms.prefs(this).getString("sound", "chime")));
            mp.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            fd.close();
            mp.setLooping(true);
            mp.prepare();
            mp.start();
        } catch (Exception e) {
            try {
                if (mp != null) mp.release();
                Uri u = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
                mp = new MediaPlayer();
                mp.setAudioAttributes(alarmAttrs());
                mp.setDataSource(this, u);
                mp.setLooping(true);
                mp.prepare();
                mp.start();
            } catch (Exception ignored) { }
        }
        try {
            vib = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (vib != null) vib.vibrate(VibrationEffect.createWaveform(new long[]{0, 700, 900}, 0), alarmAttrs());
        } catch (Exception ignored) { }
        try {
            PowerManager pm = getSystemService(PowerManager.class);
            wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "xiaoming:ring");
            wl.acquire(MAX_RING_MS + 60000L);
        } catch (Exception ignored) { }
    }

    private void release() {
        h.removeCallbacksAndMessages(null);
        if (mp != null) { try { mp.stop(); } catch (Exception ignored) { } mp.release(); mp = null; }
        if (vib != null) { vib.cancel(); vib = null; }
        if (wl != null && wl.isHeld()) wl.release();
        wl = null;
        ringing = false;
    }

    void stopAll() {
        release();
        curTitle = "";
        curOpen = "";
        RingActivity ra = act == null ? null : act.get();
        if (ra != null) ra.finish();
        stopForeground(true);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        release();
        super.onDestroy();
    }

    /** Used only if the ringing service cannot start: a loud notification with the phone's alarm sound. */
    static void fallbackNotify(Context c, String title) {
        try {
            boolean zh = zh(c);
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (nm.getNotificationChannel("remind") == null) {
                NotificationChannel ch = new NotificationChannel("remind", zh ? "提醒" : "Reminders", NotificationManager.IMPORTANCE_HIGH);
                ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), alarmAttrs());
                ch.enableVibration(true);
                nm.createNotificationChannel(ch);
            }
            PendingIntent open = PendingIntent.getActivity(c, 9, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
            Notification n = new Notification.Builder(c, "remind")
                    .setSmallIcon(R.drawable.ic_stat).setColor(0xFF7C3AED)
                    .setContentTitle(title == null || title.isEmpty() ? "小明" : title)
                    .setCategory(Notification.CATEGORY_ALARM)
                    .setContentIntent(open).setAutoCancel(true).build();
            nm.notify(2, n);
        } catch (Exception ignored) { }
    }
}
