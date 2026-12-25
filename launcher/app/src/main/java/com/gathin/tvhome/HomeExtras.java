package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;

/** Small local settings shared by Home, the adhan service and the prayer watch. */
final class HomeExtras {
    static final String PREFS = "prayer_ui";
    static final String KEY_ADHAN_ENABLED = "adhan_enabled";
    static final String KEY_VOLUME_PCT = "adhan_volume_pct";
    static final String KEY_SHOW_HIJRI = "show_hijri";
    static final String KEY_SHOW_AYAH = "show_ayah";
    static final String KEY_SHOW_OCCASIONS = "show_occasions";
    static final String KEY_NIGHT_DIM = "night_dim";
    static final String KEY_SLEEP_AT = "sleep_at";
    static final String KEY_DOCK_SIZE = "dock_size";
    static final String KEY_DOCK_GLASS = "dock_glass";
    static final String DOCK_SIZE_SMALL = "small";
    static final String DOCK_SIZE_MEDIUM = "medium";
    static final String DOCK_SIZE_LARGE = "large";

    private HomeExtras() {}

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean adhanEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_ADHAN_ENABLED, true);
    }

    static int adhanVolumePct(Context ctx) {
        int v = prefs(ctx).getInt(KEY_VOLUME_PCT, 20);
        if (v < 5) v = 5;
        if (v > 100) v = 100;
        return v;
    }

    static boolean showHijri(Context ctx) {
        return prefs(ctx).getBoolean(KEY_SHOW_HIJRI, true);
    }

    static boolean showAyah(Context ctx) {
        return prefs(ctx).getBoolean(KEY_SHOW_AYAH, true);
    }

    static boolean showOccasions(Context ctx) {
        return prefs(ctx).getBoolean(KEY_SHOW_OCCASIONS, true);
    }

    static boolean showNightDim(Context ctx) {
        return prefs(ctx).getBoolean(KEY_NIGHT_DIM, true);
    }

    static long sleepAt(Context ctx) {
        return prefs(ctx).getLong(KEY_SLEEP_AT, 0L);
    }

    /** Compact dock tile size chosen in Customize: small, medium (default) or large. */
    static String dockSize(Context ctx) {
        String v = prefs(ctx).getString(KEY_DOCK_SIZE, DOCK_SIZE_MEDIUM);
        if (DOCK_SIZE_SMALL.equals(v) || DOCK_SIZE_LARGE.equals(v)) return v;
        return DOCK_SIZE_MEDIUM;
    }

    static float dockScale(Context ctx) {
        String v = dockSize(ctx);
        if (DOCK_SIZE_SMALL.equals(v)) return 0.86f;
        if (DOCK_SIZE_LARGE.equals(v)) return 1.14f;
        return 1f;
    }

    /** Whether the compact dock's glass capsule background is shown (on by default). */
    static boolean dockGlassEnabled(Context ctx) {
        return prefs(ctx).getBoolean(KEY_DOCK_GLASS, true);
    }
}
