package com.littlelight.xiaoming;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.os.CancellationSignal;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException;
import androidx.credentials.exceptions.GetCredentialUnsupportedException;
import androidx.credentials.exceptions.NoCredentialException;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.ByteArrayOutputStream;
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
    private volatile String pendingGo = "";
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    private void emit(String event, JSONObject payload) {
        String q = JSONObject.quote(payload.toString());
        h.post(() -> js("window.llCloud&&llCloud('" + event + "'," + q + ")"));
    }

    private static JSONObject res(boolean ok) {
        JSONObject j = new JSONObject();
        try { j.put("ok", ok); } catch (Exception ignored) { }
        return j;
    }

    private void signInError(String code) {
        try { emit("signin", res(false).put("err", code)); } catch (Exception ignored) { }
    }

    private void googleSignIn() {
        GetSignInWithGoogleOption opt = new GetSignInWithGoogleOption.Builder(Cloud.WEB_CLIENT_ID).build();
        GetCredentialRequest req = new GetCredentialRequest.Builder().addCredentialOption(opt).build();
        CredentialManager cm = CredentialManager.create(this);
        cm.getCredentialAsync(this, req, new CancellationSignal(), h::post,
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse r) {
                        Credential c = r.getCredential();
                        if (c instanceof CustomCredential && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(c.getType())) {
                            final String tok;
                            try { tok = GoogleIdTokenCredential.createFrom(c.getData()).getIdToken(); }
                            catch (Exception e) { signInError("bad_token"); return; }
                            io.execute(() -> {
                                try { emit("signin", res(true).put("user", new JSONObject(Cloud.signInWithGoogle(MainActivity.this, tok)))); }
                                catch (Exception e) { signInError("auth:" + e.getMessage()); }
                            });
                        } else signInError("bad_type");
                    }

                    @Override
                    public void onError(GetCredentialException e) {
                        if (e instanceof GetCredentialCancellationException) signInError("cancel");
                        else if (e instanceof NoCredentialException || e instanceof GetCredentialProviderConfigurationException
                                || e instanceof GetCredentialUnsupportedException) signInError("no_google");
                        else signInError("fail:" + e.getType());
                    }
                });
    }
    private String pendingExport;
    private static final int REQ_EXPORT = 21, REQ_IMPORT = 22;

    private static String cleanGo(Intent i) {
        String g = i == null ? null : i.getStringExtra("go");
        return ("today".equals(g) || "review".equals(g)) ? g : "";
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        String g = cleanGo(i);
        if (!g.isEmpty()) js("window.llGo&&llGo('" + g + "')");
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) { pendingExport = null; return; }
        Uri u = data.getData();
        if (req == REQ_EXPORT && pendingExport != null) {
            try (OutputStream o = getContentResolver().openOutputStream(u, "wt")) {
                o.write(pendingExport.getBytes(StandardCharsets.UTF_8));
                js("window.llToast&&llToast('exported')");
            } catch (Exception e) { js("window.llToast&&llToast('badFile')"); }
            pendingExport = null;
        } else if (req == REQ_IMPORT) {
            try (InputStream in = getContentResolver().openInputStream(u)) {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) { bo.write(buf, 0, n); if (bo.size() > 20_000_000) break; }
                js("window.llImport&&llImport(" + JSONObject.quote(new String(bo.toByteArray(), StandardCharsets.UTF_8)) + ")");
            } catch (Exception e) { js("window.llToast&&llToast('badFile')"); }
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        pendingGo = cleanGo(getIntent());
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

    @Override
    public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        js("window.llTheme&&llTheme()");
    }

    private boolean systemDark() {
        return (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    private void setBars(String mode) {
        boolean app = "app".equals(mode), dark = "dark".equals(mode);
        Window w = getWindow();
        int c = app ? 0xFFF5F1FF : dark ? 0xFF100823 : 0xFF22094F;
        w.setStatusBarColor(c);
        w.setNavigationBarColor(app ? 0xFFF5F1FF : dark ? 0xFF100823 : 0xFF12042E);
        if (web != null) web.setBackgroundColor(app ? 0xFFF5F1FF : dark ? 0xFF100823 : 0xFF22094F);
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
        public String cloudUser() { return Cloud.user(MainActivity.this); }

        @JavascriptInterface
        public void cloudSignIn() { h.post(MainActivity.this::googleSignIn); }

        @JavascriptInterface
        public void cloudSignOut() { io.execute(() -> Cloud.signOut(MainActivity.this)); }

        @JavascriptInterface
        public void cloudPull() {
            io.execute(() -> {
                try { emit("pull", res(true).put("data", Cloud.pull(MainActivity.this))); }
                catch (Exception e) { try { emit("pull", res(false).put("err", String.valueOf(e.getMessage()))); } catch (Exception ignored) { } }
            });
        }

        @JavascriptInterface
        public void cloudPush(String json) {
            io.execute(() -> {
                try { Cloud.push(MainActivity.this, new JSONObject(json)); emit("push", res(true)); }
                catch (Exception e) { try { emit("push", res(false).put("err", String.valueOf(e.getMessage()))); } catch (Exception ignored) { } }
            });
        }

        @JavascriptInterface
        public String pendingGo() { String g = pendingGo; pendingGo = ""; return g; }

        @JavascriptInterface
        public void widget(String json) {
            Alarms.prefs(MainActivity.this).edit().putString("widget", json).apply();
            WidgetProvider.update(MainActivity.this);
        }

        @JavascriptInterface
        public void exportData(String json) {
            h.post(() -> {
                pendingExport = json;
                String d = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(new java.util.Date());
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType("application/json").putExtra(Intent.EXTRA_TITLE, "xiaoming-backup-" + d + ".json");
                try { startActivityForResult(i, REQ_EXPORT); } catch (Exception e) { pendingExport = null; }
            });
        }

        @JavascriptInterface
        public void importData() {
            h.post(() -> {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                try { startActivityForResult(i, REQ_IMPORT); } catch (Exception ignored) { }
            });
        }

        @JavascriptInterface
        public void bar(String mode) { h.post(() -> setBars(mode)); }

        @JavascriptInterface
        public boolean isDark() { return systemDark(); }

        @JavascriptInterface
        public String version() {
            try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return ""; }
        }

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
