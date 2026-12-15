package com.littlelight.xiaoming;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Home-screen widget: today's tasks and progress. Tapping it opens Today. */
public class WidgetProvider extends AppWidgetProvider {
    private static final int[] LINES = {R.id.w_t1, R.id.w_t2, R.id.w_t3, R.id.w_t4, R.id.w_t5};

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) { update(c); }

    static void update(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            ComponentName cn = new ComponentName(c, WidgetProvider.class);
            int[] ids = m.getAppWidgetIds(cn);
            if (ids == null || ids.length == 0) return;
            RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget);
            String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
            JSONObject w = new JSONObject(Alarms.prefs(c).getString("widget", "{}"));
            boolean zh = !"en".equals(w.optString("lang", "zh"));
            JSONObject days = w.optJSONObject("days");
            JSONArray tasks = days == null ? null : days.optJSONArray(today);
            rv.setTextViewText(R.id.w_title, zh ? "小明 · 今天" : "Little Light · Today");
            int n = tasks == null ? 0 : tasks.length(), done = 0;
            for (int i = 0; i < n; i++) if (tasks.getJSONObject(i).optBoolean("d")) done++;
            rv.setTextViewText(R.id.w_count, done + "/" + n);
            rv.setProgressBar(R.id.w_prog, 100, n == 0 ? 0 : done * 100 / n, false);
            for (int k = 0; k < LINES.length; k++) {
                if (k < n) {
                    JSONObject t = tasks.getJSONObject(k);
                    rv.setTextViewText(LINES[k], (t.optBoolean("d") ? "✓  " : "○  ") + t.optString("t"));
                    rv.setTextColor(LINES[k], t.optBoolean("d") ? 0x99FFFFFF : 0xFFFFFFFF);
                    rv.setViewVisibility(LINES[k], View.VISIBLE);
                } else rv.setViewVisibility(LINES[k], View.GONE);
            }
            String more = n > LINES.length ? (zh ? "还有 " + (n - LINES.length) + " 项" : "+" + (n - LINES.length) + " more") : "";
            String empty = tasks == null ? (zh ? "打开小明，看看今天" : "Open 小明 to see today")
                    : (zh ? "今天还没有任务，点这里添加" : "No tasks yet. Tap to add one.");
            rv.setTextViewText(R.id.w_more, n == 0 ? empty : more);
            rv.setViewVisibility(R.id.w_more, (n == 0 || n > LINES.length) ? View.VISIBLE : View.GONE);
            PendingIntent open = PendingIntent.getActivity(c, 11,
                    new Intent(c, MainActivity.class).putExtra("go", "today")
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            rv.setOnClickPendingIntent(R.id.w_root, open);
            m.updateAppWidget(cn, rv);
        } catch (Exception ignored) { }
    }
}
