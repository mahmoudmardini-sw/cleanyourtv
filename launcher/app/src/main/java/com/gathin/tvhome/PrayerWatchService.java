package com.gathin.tvhome;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Keeps a 15-second watch over the Essen timetable while the TV is in standby, using a partial wake
 * lock and a Handler timer instead of AlarmManager (this Xiaomi firmware defers third-party alarms
 * while the screen is off). At Dhuhr, Asr, Maghrib and Isha it starts AdhanService; Fajr is skipped.
 */
public class PrayerWatchService extends Service {
    private static final String TAG = "PrayerWatch";
    private static final String CHANNEL_ID = "prayer_watch";
    private static final int NOTIFICATION_ID = 4200;
    private static final String PREFS = "prayer_watch";
    private static final long CHECK_MS = 15_000L;
    private static final int[] WAKE_SLOTS = {PrayerSchedule.DHUHR, PrayerSchedule.ASR, PrayerSchedule.MAGHRIB, PrayerSchedule.ISHA};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock guard;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            try {
                checkNow();
            } catch (RuntimeException e) {
                Log.w(TAG, "watch check failed: " + e.getMessage());
            }
            handler.postDelayed(this, CHECK_MS);
        }
    };

    static void start(Context ctx) {
        try {
            ctx.startForegroundService(new Intent(ctx, PrayerWatchService.class));
        } catch (RuntimeException e) {
            Log.w(TAG, "could not start watch service: " + e.getMessage());
        }
    }

    /** Shell test hook: fires the adhan after the given seconds, through the watch-service path. */
    static void scheduleTest(Context ctx, int seconds, int slot) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, MODE_PRIVATE);
        prefs.edit()
                .putLong("test_at", System.currentTimeMillis() + Math.max(5, seconds) * 1000L)
                .putInt("test_slot", slot)
                .apply();
        start(ctx);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "جاهزية الأذان", NotificationManager.IMPORTANCE_MIN);
            channel.setSound(null, null);
            nm.createNotificationChannel(channel);
        }
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this);
        Notification notification = builder
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("الأذان جاهز")
                .setContentText("مواقيت الصلاة من جدول Essen")
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null) {
            guard = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tvhome:prayer-watch");
            guard.setReferenceCounted(false);
            guard.acquire();
            Log.i(TAG, "prayer watch active");
        }
        handler.post(tick);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    private void checkNow() {
        long sleepAt = HomeExtras.sleepAt(this);
        if (sleepAt > 0 && System.currentTimeMillis() >= sleepAt) {
            HomeExtras.prefs(this).edit().remove(HomeExtras.KEY_SLEEP_AT).apply();
            Log.i(TAG, "sleep timer due");
            goToSleep();
            return;
        }
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        long testAt = prefs.getLong("test_at", 0L);
        if (testAt > 0 && System.currentTimeMillis() >= testAt) {
            int slot = prefs.getInt("test_slot", PrayerSchedule.MAGHRIB);
            prefs.edit().remove("test_at").remove("test_slot").apply();
            Log.i(TAG, "test adhan due, slot " + slot);
            if (slot != PrayerSchedule.FAJR) AdhanService.start(this, slot);
            return;
        }
        if (!HomeExtras.adhanEnabled(this)) return;
        LocalDateTime now = PrayerSchedule.now();
        LocalDate today = now.toLocalDate();
        int[] times = PrayerSchedule.get(this).timesFor(today);
        if (times == null) return;
        for (int slot : WAKE_SLOTS) {
            LocalDateTime at = LocalDateTime.of(today, LocalTime.of(times[slot] / 60, times[slot] % 60));
            if (!now.isBefore(at) && now.isBefore(at.plusMinutes(2))) {
                String key = today + ":" + slot;
                if (!key.equals(prefs.getString("last_fired", ""))) {
                    prefs.edit().putString("last_fired", key).apply();
                    Log.i(TAG, "prayer due: " + PrayerAlarms.prayerName(slot));
                    AdhanService.start(this, slot);
                    return;
                }
            }
        }
    }

    /** Sleep timer: put the TV into standby even when another app is on screen. */
    private void goToSleep() {
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
            ComponentName admin = new ComponentName(this, PrayerDeviceAdminReceiver.class);
            if (dpm != null && dpm.isAdminActive(admin)) dpm.lockNow();
            else Log.w(TAG, "sleep timer needs the prayer device admin");
        } catch (RuntimeException e) {
            Log.w(TAG, "sleep timer failed: " + e.getMessage());
        }
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(tick);
        if (guard != null && guard.isHeld()) guard.release();
        guard = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
