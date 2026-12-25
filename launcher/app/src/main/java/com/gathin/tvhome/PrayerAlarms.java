package com.gathin.tvhome;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Schedules the waking adhans (Dhuhr, Asr, Maghrib, Isha). Fajr is deliberately never scheduled. */
final class PrayerAlarms {
    private static final String TAG = "PrayerAlarms";
    static final String ACTION_ADHAN = "com.gathin.tvhome.action.ADHAN";
    static final String EXTRA_SLOT = "slot";
    private static final int[] WAKE_SLOTS = {PrayerSchedule.DHUHR, PrayerSchedule.ASR, PrayerSchedule.MAGHRIB, PrayerSchedule.ISHA};

    private PrayerAlarms() {}

    static String prayerName(int slot) {
        switch (slot) {
            case PrayerSchedule.DHUHR: return "الظهر";
            case PrayerSchedule.ASR: return "العصر";
            case PrayerSchedule.MAGHRIB: return "المغرب";
            case PrayerSchedule.ISHA: return "العشاء";
            default: return "";
        }
    }

    static void scheduleAll(Context ctx) {
        try {
            AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            PrayerSchedule schedule = PrayerSchedule.get(ctx);
            LocalDateTime now = PrayerSchedule.now();
            boolean exact = true;
            if (Build.VERSION.SDK_INT >= 31) exact = am.canScheduleExactAlarms();
            for (int slot : WAKE_SLOTS) {
                LocalDateTime at = nextOccurrence(schedule, now, slot);
                if (at == null) continue;
                long millis = at.atZone(PrayerSchedule.ZONE).toInstant().toEpochMilli();
                Intent intent = new Intent(ctx, PrayerReceiver.class).setAction(ACTION_ADHAN).putExtra(EXTRA_SLOT, slot);
                PendingIntent pi = PendingIntent.getBroadcast(ctx, 4200 + slot, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                // setAlarmClock uses the system's alarm-clock wakeup path (RTC_WAKEUP + exempt from
                // doze/standby throttling); the exact-alarm variants were being delayed while the TV slept.
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(millis, null), pi);
                Log.i(TAG, "scheduled " + prayerName(slot) + " at " + at + " exact=" + exact);
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "could not schedule adhans: " + e.getMessage());
        }
    }

    private static LocalDateTime nextOccurrence(PrayerSchedule schedule, LocalDateTime now, int slot) {
        LocalDate date = now.toLocalDate();
        for (int i = 0; i < 4; i++) {
            LocalDate d = date.plusDays(i);
            int[] times = schedule.timesFor(d);
            if (times == null) continue;
            LocalDateTime at = LocalDateTime.of(d, java.time.LocalTime.of(times[slot] / 60, times[slot] % 60));
            if (at.isAfter(now)) return at;
        }
        return null;
    }

    /** For diagnostics and the README: next scheduled prayer as text. */
    static String describeNext(Context ctx) {
        PrayerSchedule schedule = PrayerSchedule.get(ctx);
        LocalDateTime now = PrayerSchedule.now();
        PrayerSchedule.Next next = schedule.next(now);
        if (next == null) return "none";
        long epoch = next.at.atZone(ZoneId.of("Europe/Berlin")).toInstant().toEpochMilli();
        return next.name + " " + next.at + " (" + epoch + ")";
    }
}
