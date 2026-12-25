package com.gathin.tvhome;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Exact alarm entry point for a waking prayer. Fajr is never scheduled. */
public class PrayerReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !PrayerAlarms.ACTION_ADHAN.equals(intent.getAction())) return;
        int slot = intent.getIntExtra(PrayerAlarms.EXTRA_SLOT, -1);
        if (slot == PrayerSchedule.FAJR) return;   // silent Fajr, by owner's request
        AdhanService.start(context, slot);
        PrayerAlarms.scheduleAll(context);         // roll every pending prayer to its next day
    }
}
