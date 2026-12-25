package com.gathin.tvhome;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.hardware.display.DisplayManager;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.Log;
import android.view.Display;

/**
 * Plays the owner's chosen Makkah adhan for the four waking prayers. It pauses other media through a
 * transient audio-focus request, restores the previous media volume afterwards and, when the TV was
 * asleep, tries to put it back into standby after the adhan finishes. Fajr never starts this service.
 */
public class AdhanService extends Service {
    private static final String TAG = "AdhanService";
    static final String ACTION_START = "com.gathin.tvhome.action.START_ADHAN";
    static final String ACTION_STOP = "com.gathin.tvhome.action.STOP_ADHAN";
    static final String ACTION_FINISH = "com.gathin.tvhome.action.FINISH_ADHAN";
    static final String EXTRA_SLOT = "slot";
    static final String EXTRA_DURATION_MS = "duration_ms";
    private static final String CHANNEL_ID = "adhan_playback";
    private static final int NOTIFICATION_ID = 4201;
    private static final String MAKKAH_PACKAGE = "com.gathin.makkah";
    private static final String MAKKAH_ACTION_ADHAN = "com.gathin.makkah.action.ADHAN";
    private static final String MAKKAH_ACTION_STOP = "com.gathin.makkah.action.ADHAN_STOP";
    private static final String MAKKAH_EXTRA_PRAYER = "prayer";
    private static final long DEFAULT_DURATION_MS = 219_000L;

    private MediaPlayer player;
    private AudioManager audioManager;
    private AudioFocusRequest focusRequest;
    private boolean focusHeld;
    private PowerManager.WakeLock wakeLock;
    private int previousVolume = -1;
    private boolean volumeChanged;
    private boolean wasAsleep;
    private boolean finishing;

    static void start(Context ctx, int slot) {
        Intent intent = new Intent(ctx, AdhanService.class).setAction(ACTION_START).putExtra(EXTRA_SLOT, slot);
        if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(intent);
        else ctx.startService(intent);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "الأذان", NotificationManager.IMPORTANCE_LOW);
            channel.setSound(null, null);
            nm.createNotificationChannel(channel);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_FINISH.equals(intent.getAction())) {
            finishAdhan();
            return START_NOT_STICKY;
        }
        int slot = intent != null ? intent.getIntExtra(EXTRA_SLOT, -1) : -1;
        if (slot == PrayerSchedule.FAJR || slot < 0) {
            stopSelf();
            return START_NOT_STICKY;
        }
        startInForeground();
        if (player != null && player.isPlaying()) return START_NOT_STICKY;

        finishing = false;
        DisplayManager dm = (DisplayManager) getSystemService(DISPLAY_SERVICE);
        Display display = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
        wasAsleep = display != null && display.getState() != Display.STATE_ON;
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null) {
            wakeLock = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                    | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE, "tvhome:adhan");
            wakeLock.setReferenceCounted(false);
            wakeLock.acquire(15 * 60 * 1000L);
        }

        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
        if (audioManager != null) {
            focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attrs)
                    .setWillPauseWhenDucked(false)
                    .build();
            focusHeld = audioManager.requestAudioFocus(focusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
            previousVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            int max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int pct = HomeExtras.adhanVolumePct(this);          // default 20%, adjustable in Home settings
            int medium = Math.max(1, Math.round(max * pct / 100f));
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, medium, 0);
            volumeChanged = true;
        }

        long durationMs = DEFAULT_DURATION_MS;
        try {
            player = MediaPlayer.create(this, R.raw.adhan_makkah);
            if (player == null) {
                finishAdhan();
                return START_NOT_STICKY;
            }
            player.setAudioAttributes(attrs);
            player.setOnCompletionListener(mp -> finishAdhan());
            player.setOnErrorListener((mp, what, extra) -> {
                finishAdhan();
                return true;
            });
            long measured = player.getDuration();
            if (measured > 0) durationMs = measured;
        } catch (RuntimeException e) {
            Log.w(TAG, "could not prepare adhan: " + e.getMessage());
            finishAdhan();
            return START_NOT_STICKY;
        }
        showAdhanScreen(slot, durationMs);
        try {
            player.start();
            Log.i(TAG, "adhan playing for " + PrayerAlarms.prayerName(slot) + ", wasAsleep=" + wasAsleep);
        } catch (RuntimeException e) {
            Log.w(TAG, "could not play adhan: " + e.getMessage());
            finishAdhan();
        }
        return START_NOT_STICKY;
    }

    /** Opens Makkah's muted live stream with the adhan text; falls back to the local notice if unavailable. */
    private void showAdhanScreen(int slot, long durationMs) {
        String prayer = PrayerAlarms.prayerName(slot);
        Intent makkah = new Intent(MAKKAH_ACTION_ADHAN)
                .setComponent(new ComponentName(MAKKAH_PACKAGE, MAKKAH_PACKAGE + ".MainActivity"))
                .putExtra(MAKKAH_EXTRA_PRAYER, prayer)
                .putExtra(EXTRA_DURATION_MS, durationMs)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        if (getPackageManager().resolveActivity(makkah, 0) != null) {
            try {
                startActivity(makkah);
                return;
            } catch (RuntimeException e) {
                Log.w(TAG, "could not open Makkah adhan screen: " + e.getMessage());
            }
        }
        Intent notice = new Intent(this, AdhanActivity.class)
                .putExtra(EXTRA_SLOT, slot)
                .putExtra(EXTRA_DURATION_MS, durationMs)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        try {
            startActivity(notice);
        } catch (RuntimeException e) {
            Log.w(TAG, "could not show adhan notice: " + e.getMessage());
        }
    }

    private void startInForeground() {
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this);
        Notification notification = builder
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("الأذان")
                .setContentText("أذان الحرم المكي")
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private void finishAdhan() {
        if (finishing) return;
        finishing = true;
        sendBroadcast(new Intent(ACTION_STOP).setPackage(getPackageName()));
        sendBroadcast(new Intent(MAKKAH_ACTION_STOP).setPackage(MAKKAH_PACKAGE));
        if (player != null) {
            try {
                if (player.isPlaying()) player.stop();
            } catch (RuntimeException ignored) {
                // already stopped
            }
            player.release();
            player = null;
        }
        if (audioManager != null) {
            if (volumeChanged && previousVolume >= 0) {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, previousVolume, 0);
                volumeChanged = false;
            }
            if (focusHeld && focusRequest != null) {
                audioManager.abandonAudioFocusRequest(focusRequest);
                focusHeld = false;
            }
        }
        if (wakeLock != null) {
            if (wakeLock.isHeld()) wakeLock.release();
            wakeLock = null;
        }
        if (wasAsleep) returnToStandby();
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
        else stopForeground(true);
        stopSelf();
    }

    /** The adhan woke the TV from standby; lock it again once the adhan has finished. */
    private void returnToStandby() {
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
            ComponentName admin = new ComponentName(this, PrayerDeviceAdminReceiver.class);
            if (dpm != null && dpm.isAdminActive(admin)) {
                dpm.lockNow();
                Log.i(TAG, "returned to standby after adhan");
            } else {
                Log.i(TAG, "was asleep, but prayer device admin is not active; leaving the screen timeout to sleep");
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "could not return to standby: " + e.getMessage());
        }
    }

    @Override
    public void onDestroy() {
        if (!finishing) finishAdhan();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
