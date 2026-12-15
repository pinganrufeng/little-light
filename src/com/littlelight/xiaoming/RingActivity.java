package com.littlelight.xiaoming;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Full-screen ringing page, shown over the lock screen. */
public class RingActivity extends Activity {
    private TextView title;
    private float dp;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        RingService.act = new WeakReference<>(this);
        boolean zh = RingService.zh(this);
        dp = getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(px(28), px(64), px(28), px(40));
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF4C1D95, 0xFF22094F, 0xFF12042E}));

        TextView app = text(zh ? "小明" : "Little Light", 16, 0xCCFFFFFF, false);
        app.setLetterSpacing(0.2f);
        root.addView(app);

        TextView clock = text(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()), 64, Color.WHITE, true);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
        clp.topMargin = px(12);
        root.addView(clock, clp);

        View orb = new View(this);
        GradientDrawable od = new GradientDrawable();
        od.setShape(GradientDrawable.OVAL);
        od.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        od.setGradientRadius(px(80));
        od.setGradientCenter(0.42f, 0.38f);
        od.setColors(new int[]{0xFFFFFAF0, 0xFFFFE3A3, 0xFFF5B2FF, 0xFF8B5CF6});
        orb.setBackground(od);
        orb.setElevation(px(24));
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(px(150), px(150));
        op.topMargin = px(40);
        op.bottomMargin = px(36);
        root.addView(orb, op);
        ObjectAnimator pulse = ObjectAnimator.ofPropertyValuesHolder(orb,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.14f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.14f));
        pulse.setDuration(1100);
        pulse.setRepeatCount(ValueAnimator.INFINITE);
        pulse.setRepeatMode(ValueAnimator.REVERSE);
        pulse.start();

        title = text("", 24, Color.WHITE, true);
        title.setMaxLines(4);
        title.setEllipsize(TextUtils.TruncateAt.END);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));
        refresh();

        View space = new View(this);
        root.addView(space, new LinearLayout.LayoutParams(1, 0, 1f));

        final String open = RingService.curOpen;
        boolean hasOpen = "review".equals(open) || "today".equals(open);
        String primary = !hasOpen ? (zh ? "停止" : "Stop")
                : "review".equals(open) ? (zh ? "开始复盘" : "Start review") : (zh ? "查看今天" : "Open today");
        Button main = button(primary, Color.WHITE, 0xFF22094F, 20);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, px(68));
        root.addView(main, sp);
        main.setOnClickListener(v -> {
            if (hasOpen) {
                try {
                    startActivity(new Intent(this, MainActivity.class).putExtra("go", open)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP));
                } catch (Exception ignored) { }
            }
            send(RingService.STOP, 0);
        });

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, px(56));
        rp.topMargin = px(12);
        root.addView(row, rp);
        Button s5 = button(zh ? "5 分钟后" : "Snooze 5", 0x33FFFFFF, Color.WHITE, 17);
        Button s10 = button(zh ? "10 分钟后" : "Snooze 10", 0x33FFFFFF, Color.WHITE, 17);
        LinearLayout.LayoutParams h1 = new LinearLayout.LayoutParams(0, -1, 1f);
        h1.rightMargin = px(6);
        LinearLayout.LayoutParams h2 = new LinearLayout.LayoutParams(0, -1, 1f);
        h2.leftMargin = px(6);
        if (hasOpen) {
            Button st = button(zh ? "停止" : "Stop", 0x33FFFFFF, Color.WHITE, 17);
            LinearLayout.LayoutParams h0 = new LinearLayout.LayoutParams(0, -1, 1f);
            h0.rightMargin = px(6);
            h1.leftMargin = px(6);
            row.addView(st, h0);
            st.setOnClickListener(v -> send(RingService.STOP, 0));
        }
        row.addView(s5, h1);
        row.addView(s10, h2);
        s5.setOnClickListener(v -> send(RingService.SNOOZE, 5));
        s10.setOnClickListener(v -> send(RingService.SNOOZE, 10));

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!RingService.ringing) finish();
    }

    void refresh() {
        runOnUiThread(() -> {
            if (title != null) title.setText(RingService.curTitle.isEmpty()
                    ? (RingService.zh(this) ? "闹钟" : "Alarm") : RingService.curTitle);
        });
    }

    private void send(String action, int min) {
        Intent i = new Intent(this, RingService.class).setAction(action).putExtra("min", min);
        try { startService(i); } catch (Exception ignored) { }
        finish();
    }

    @Override
    public void onBackPressed() {
        // Back does not dismiss the alarm; use Stop or Snooze.
    }

    @Override
    protected void onDestroy() {
        if (RingService.act != null && RingService.act.get() == this) RingService.act = null;
        super.onDestroy();
    }

    private int px(float v) { return Math.round(v * dp); }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private Button button(String s, int bg, int fg, float sp) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(fg);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(px(40));
        b.setBackground(g);
        b.setStateListAnimator(null);
        return b;
    }
}
