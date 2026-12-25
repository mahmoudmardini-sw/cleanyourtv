package com.gathin.tvhome;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.Locale;

/**
 * Fallback full-screen adhan notice, shown when Makkah's muted live adhan screen cannot be opened.
 * Keeps the same layout as Makkah's adhan mode over a real photo of Masjid al-Haram.
 */
public class AdhanActivity extends Activity {
    static final String EXTRA_SLOT = "slot";

    private BroadcastReceiver stopReceiver;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ProgressBar progress;
    private TextView remaining;
    private long durationMs = 219_000L;
    private long startedElapsed;
    private boolean destroyed;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long elapsed = SystemClock.elapsedRealtime() - startedElapsed;
            float fraction = Math.min(1f, Math.max(0f, elapsed / (float) durationMs));
            if (progress != null) progress.setProgress(Math.round(fraction * 1000f));
            long secondsLeft = Math.max(0L, (durationMs - elapsed + 999L) / 1000L);
            if (remaining != null) {
                remaining.setText(secondsLeft > 0
                        ? String.format(Locale.US, "متبقي %d:%02d", secondsLeft / 60, secondsLeft % 60)
                        : "انتهى الأذان");
            }
            if (!destroyed) handler.postDelayed(this, 500L);
        }
    };

    @SuppressWarnings("deprecation")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);

        Intent intent = getIntent();
        int slot = intent != null ? intent.getIntExtra(EXTRA_SLOT, -1) : -1;
        String prayer = PrayerAlarms.prayerName(slot);
        if (prayer.isEmpty()) prayer = "الصلاة";
        if (intent != null) durationMs = Math.max(1000L, intent.getLongExtra(AdhanService.EXTRA_DURATION_MS, 219_000L));

        float d = getResources().getDisplayMetrics().density;
        Typeface medium = UiFont.get(this, R.string.font_arabic_medium);
        Typeface regular = UiFont.get(this, R.string.font_arabic_regular);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        ImageView fallback = new ImageView(this);
        fallback.setScaleType(ImageView.ScaleType.CENTER_CROP);
        fallback.setImageResource(R.drawable.adhan_haram_bg);
        root.addView(fallback, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        View photoDim = new View(this);
        photoDim.setBackgroundColor(0x66000000);
        root.addView(photoDim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        View topScrim = new View(this);
        topScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xB3000000, 0x40000000, 0x00000000}));
        root.addView(topScrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, Math.round(220f * d), Gravity.TOP));

        View bottomScrim = new View(this);
        bottomScrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x00000000, 0x59000000, 0xC2000000, 0xE6000000}));
        root.addView(bottomScrim, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, Math.round(310f * d), Gravity.BOTTOM));

        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setGravity(Gravity.RIGHT);

        TextView title = new TextView(this);
        title.setText("الآن أذان " + prayer);
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44);
        title.setTypeface(medium);
        title.setGravity(Gravity.RIGHT);
        title.setSingleLine(true);
        title.setShadowLayer(6f * d, 0f, 2f * d, 0xCC000000);
        block.addView(title);

        TextView sub = new TextView(this);
        sub.setText("أذان الحرم المكي");
        sub.setTextColor(0xFFE3C27A);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        sub.setTypeface(medium);
        sub.setGravity(Gravity.RIGHT);
        sub.setShadowLayer(4f * d, 0f, d, 0xAA000000);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = Math.round(4f * d);
        subLp.gravity = Gravity.RIGHT;
        block.addView(sub, subLp);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1000);
        progress.setProgressTintList(ColorStateList.valueOf(0xFFE3C27A));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(0x40FFFFFF));
        progress.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams progressLp = new LinearLayout.LayoutParams(
                Math.round(280 * d), Math.max(2, Math.round(3 * d)));
        progressLp.topMargin = Math.round(18f * d);
        progressLp.gravity = Gravity.RIGHT;
        block.addView(progress, progressLp);

        remaining = new TextView(this);
        remaining.setTextColor(0xCCFFFFFF);
        remaining.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        remaining.setTypeface(regular);
        remaining.setGravity(Gravity.RIGHT);
        remaining.setShadowLayer(3f * d, 0f, d, 0x99000000);
        LinearLayout.LayoutParams remainingLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        remainingLp.topMargin = Math.round(6f * d);
        remainingLp.gravity = Gravity.RIGHT;
        block.addView(remaining, remainingLp);

        FrameLayout.LayoutParams blockLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.RIGHT);
        blockLp.rightMargin = Math.round(56f * d);
        blockLp.bottomMargin = Math.round(42f * d);
        root.addView(block, blockLp);

        setContentView(root);
        root.setAlpha(0f);
        root.animate().alpha(1f).setDuration(500).start();

        startedElapsed = SystemClock.elapsedRealtime();
        handler.post(tick);

        stopReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                finish();
            }
        };
        IntentFilter filter = new IntentFilter(AdhanService.ACTION_STOP);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(stopReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(stopReceiver, filter);
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        handler.removeCallbacksAndMessages(null);
        if (stopReceiver != null) {
            try {
                unregisterReceiver(stopReceiver);
            } catch (IllegalArgumentException ignored) {
                // already gone
            }
            stopReceiver = null;
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        // The adhan finishes by itself; a stray Back press must not leave it playing without the notice.
    }
}
