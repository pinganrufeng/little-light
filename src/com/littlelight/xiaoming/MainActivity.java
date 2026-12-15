package com.littlelight.xiaoming;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import org.json.JSONObject;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/** Hosts the Little Light app (assets/index.html) and gives it a bridge to storage, alarms and settings. */
public class MainActivity extends Activity {
    private WebView web;
    private MediaPlayer preview;
    private final Handler h = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        web = new WebView(this);
        web.setBackgroundColor(0xFF22094F);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setTextZoom(100);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("file".equals(u.getScheme())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new Bridge(), "LL");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
        Alarms.scheduleAll(this);
    }

    private void js(String code) {
        if (web != null) web.evaluateJavascript(code, null);
    }

    @Override
    protected void onResume() {
        super.onResume();
        js("window.llResume&&llResume()");
    }

    @Override
    protected void onPause() {
        stopPreview();
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.llBack?llBack():false", v -> {
            if (!"true".equals(v)) moveTaskToBack(true);
        });
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        js("window.llResume&&llResume()");
    }

    private void setBars(boolean app) {
        Window w = getWindow();
        int c = app ? 0xFFF5F1FF : 0xFF22094F;
        w.setStatusBarColor(c);
        w.setNavigationBarColor(app ? 0xFFF5F1FF : 0xFF12042E);
        int f = 0;
        if (app) {
            f |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 27) f |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        w.getDecorView().setSystemUiVisibility(f);
    }

    private void stopPreview() {
        if (preview != null) {
            try { preview.stop(); } catch (Exception ignored) { }
            preview.release();
            preview = null;
        }
    }

    private void playPreview(String sound) {
        stopPreview();
        try {
            preview = new MediaPlayer();
            preview.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            AssetFileDescriptor fd = getResources().openRawResourceFd(RingService.soundRes(sound));
            preview.setDataSource(fd.getFileDescriptor(), fd.getStartOffset(), fd.getLength());
            fd.close();
            preview.prepare();
            preview.start();
            h.postDelayed(this::stopPreview, 4000);
        } catch (Exception ignored) { }
    }

    private void open(Intent i) throws Exception {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
    }

    private void appDetails() {
        try {
            open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
        } catch (Exception ignored) { }
    }

    private void openAutostart() {
        String[][] cs = {
                {"com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"},
                {"com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
                {"com.oplus.safecenter", "com.oplus.safecenter.startupapp.StartupAppListActivity"},
                {"com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"},
                {"com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
                {"com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
                {"com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"},
                {"com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
                {"com.hihonor.systemmanager", "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
        };
        for (String[] c : cs) {
            try {
                open(new Intent().setComponent(new ComponentName(c[0], c[1])));
                return;
            } catch (Exception ignored) { }
        }
        appDetails();
    }

    private void openSetting(String what) {
        try {
            switch (what) {
                case "notif":
                    if (Build.VERSION.SDK_INT >= 33
                            && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED
                            && !Alarms.prefs(this).getBoolean("askedNotif", false)) {
                        Alarms.prefs(this).edit().putBoolean("askedNotif", true).apply();
                        requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
                    } else {
                        open(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
                    }
                    break;
                case "exact":
                    if (Build.VERSION.SDK_INT >= 31)
                        open(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
                    break;
                case "fsi":
                    if (Build.VERSION.SDK_INT >= 34)
                        open(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName())));
                    break;
                case "battery":
                    open(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
                    break;
                case "autostart":
                    openAutostart();
                    break;
                default:
                    appDetails();
            }
        } catch (Exception e) {
            appDetails();
        }
    }

    /** Methods the app's JavaScript calls as window.LL.* */
    class Bridge {
        @JavascriptInterface
        public String load() {
            try {
                File f = new File(getFilesDir(), "data.json");
                if (!f.exists()) return "";
                byte[] d = new byte[(int) f.length()];
                try (FileInputStream in = new FileInputStream(f)) {
                    int o = 0;
                    while (o < d.length) { int n = in.read(d, o, d.length - o); if (n < 0) break; o += n; }
                }
                return new String(d, StandardCharsets.UTF_8);
            } catch (Exception e) { return ""; }
        }

        @JavascriptInterface
        public void save(String json) {
            synchronized (MainActivity.this) {
                try {
                    File t = new File(getFilesDir(), "data.tmp");
                    try (FileOutputStream o = new FileOutputStream(t)) {
                        o.write(json.getBytes(StandardCharsets.UTF_8));
                        o.getFD().sync();
                    }
                    t.renameTo(new File(getFilesDir(), "data.json"));
                } catch (Exception ignored) { }
            }
        }

        @JavascriptInterface
        public void setAlarms(String json) { Alarms.save(MainActivity.this, json); }

        @JavascriptInterface
        public void setPrefs(String lang, String sound) {
            Alarms.prefs(MainActivity.this).edit().putString("lang", lang).putString("sound", sound).apply();
        }

        @JavascriptInterface
        public void preview(String sound) { h.post(() -> playPreview(sound)); }

        @JavascriptInterface
        public void ask(String what) { h.post(() -> openSetting(what)); }

        @JavascriptInterface
        public void test(String title) { Alarms.snooze(MainActivity.this, title, 1); }

        @JavascriptInterface
        public void bar(String mode) { h.post(() -> setBars("app".equals(mode))); }

        @JavascriptInterface
        public String status() {
            JSONObject j = new JSONObject();
            try {
                NotificationManager nm = getSystemService(NotificationManager.class);
                PowerManager pm = getSystemService(PowerManager.class);
                j.put("notif", nm.areNotificationsEnabled());
                j.put("exact", Alarms.canExact(MainActivity.this));
                j.put("needFsi", Build.VERSION.SDK_INT >= 34);
                j.put("fsi", Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent());
                j.put("battery", pm.isIgnoringBatteryOptimizations(getPackageName()));
                j.put("brand", Build.MANUFACTURER);
                j.put("sdk", Build.VERSION.SDK_INT);
            } catch (Exception ignored) { }
            return j.toString();
        }
    }
}
