package com.gathin.tvhome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Reschedules the waking adhans after boot, clock/timezone changes or an app update. */
public class PrayerBootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        PrayerAlarms.scheduleAll(context);
        PrayerWatchService.start(context);
    }
}
