package com.gathin.tvhome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * Shell-only test/reschedule hook for this TV (protected by android.permission.DUMP, which adb shell
 * holds and ordinary apps do not). Actions:
 *   adb shell am broadcast -a com.gathin.tvhome.action.TEST_ADHAN --ei slot 4
 *   adb shell am broadcast -a com.gathin.tvhome.action.TEST_FINISH_ADHAN
 *   adb shell am broadcast -a com.gathin.tvhome.action.RESCHEDULE
 */
public class PrayerTestReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent != null ? intent.getAction() : null;
        if ("com.gathin.tvhome.action.TEST_ADHAN".equals(action)) {
            int slot = intent.getIntExtra("slot", PrayerSchedule.MAGHRIB);
            Log.i("PrayerTest", "test adhan requested for slot " + slot);
            if (slot != PrayerSchedule.FAJR) AdhanService.start(context, slot);
        } else if ("com.gathin.tvhome.action.TEST_FINISH_ADHAN".equals(action)) {
            context.startService(new Intent(context, AdhanService.class).setAction(AdhanService.ACTION_FINISH));
        } else if ("com.gathin.tvhome.action.RESCHEDULE".equals(action)) {
            PrayerAlarms.scheduleAll(context);
        } else if ("com.gathin.tvhome.action.TEST_WAKE_IN".equals(action)) {
            int seconds = Math.max(5, intent.getIntExtra("seconds", 60));
            int slot = intent.getIntExtra("slot", PrayerSchedule.MAGHRIB);
            PrayerWatchService.scheduleTest(context, seconds, slot);
            Log.i("PrayerTest", "test wake via watch service in " + seconds + "s for slot " + slot);
        }
    }
}
