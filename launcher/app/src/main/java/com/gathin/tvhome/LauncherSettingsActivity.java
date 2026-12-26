package com.gathin.tvhome;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Remote-friendly settings owned by the launcher; system settings stay one row away. */
public final class LauncherSettingsActivity extends Activity {
    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // locale
    }

    static final String EXTRA_REORDER = "com.gathin.tvhome.extra.REORDER_FROM_SETTINGS";
    private SharedPreferences choices;
    private final TextView[] columnChoices = new TextView[4];
    private final TextView[] rowChoices = new TextView[4];
    private static final int[] DOCK_OPACITIES = {100, 70, 50, 30};
    private final TextView[] dockChoices = new TextView[DOCK_OPACITIES.length];
    private static final String[] DOCK_SIZES = {HomeExtras.DOCK_SIZE_SMALL, HomeExtras.DOCK_SIZE_MEDIUM,
            HomeExtras.DOCK_SIZE_LARGE};
    private final TextView[] dockSizeChoices = new TextView[DOCK_SIZES.length];
    private TextView dockGlassChoice;
    private String dockSize;
    private boolean dockGlass;
    private static final String[] CLOCK_FORMATS = {"system", "12", "24"};
    private final TextView[] clockChoices = new TextView[CLOCK_FORMATS.length];
    private TextView wallpaperChoice;
    private TextView animationsChoice;
    private TextView advancedChoice;
    private TextView followThemeChoice;
    private TextView openOnStartChoice;
    private TextView adhanEnabledChoice;
    private TextView todayTimesChoice;
    private TextView hijriChoice;
    private TextView occasionsChoice;
    private TextView nightDimChoice;
    private static final int REQUEST_WALLPAPER = 301;
    private static final int[] ADHAN_VOLUMES = {10, 20, 30, 40};
    private final TextView[] volumeChoices = new TextView[ADHAN_VOLUMES.length];
    private static final int[] SLEEP_MINUTES = {0, 30, 60, 90};
    private final TextView[] sleepChoices = new TextView[SLEEP_MINUTES.length];
    private boolean adhanEnabled;
    private int adhanVolume;
    private boolean showHijri;
    private boolean showOccasions;
    private boolean showNightDim;
    private int columns;
    private int rowsBelowDock;
    private int dockOpacity;
    private String clockFormat;
    private boolean animations;
    private boolean advancedEffects;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_launcher_settings);
        applyArabicFont(findViewById(android.R.id.content));
        choices = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE);
        Config config = Config.load(this);
        View reorderChoice = findViewById(R.id.reorderChoice);
        reorderChoice.setVisibility(config.launcherSettingsButton ? View.VISIBLE : View.GONE);
        reorderChoice.setOnClickListener(v -> {
            setResult(RESULT_OK, new Intent().putExtra(EXTRA_REORDER, true));
            finish();
        });
        columns = config.columns;
        rowsBelowDock = config.rowsBelowDock;
        dockOpacity = config.dockOpacity;
        clockFormat = config.clockFormat;
        animations = config.animations;
        advancedEffects = config.animations && config.advancedEffects;

        int[] ids = {R.id.columns4, R.id.columns5, R.id.columns6, R.id.columns7};
        for (int i = 0; i < ids.length; i++) {
            final int value = i + 4;
            columnChoices[i] = findViewById(ids[i]);
            columnChoices[i].setOnClickListener(v -> {
                if (columns == value) return;
                columns = value;
                choices.edit().putInt("columns", value).apply();
                changed();
                refresh();
            });
        }
        int[] rowIds = {R.id.rows0, R.id.rows1, R.id.rows2, R.id.rows3};
        for (int i = 0; i < rowIds.length; i++) {
            final int value = i;
            rowChoices[i] = findViewById(rowIds[i]);
            rowChoices[i].setOnClickListener(v -> {
                if (rowsBelowDock == value) return;
                rowsBelowDock = value;
                choices.edit().putInt(Config.ROWS_BELOW_DOCK_KEY, value).apply();
                changed();
                refresh();
            });
        }
        int[] dockIds = {R.id.dock100, R.id.dock70, R.id.dock50, R.id.dock30};
        for (int i = 0; i < dockIds.length; i++) {
            final int value = DOCK_OPACITIES[i];
            dockChoices[i] = findViewById(dockIds[i]);
            dockChoices[i].setOnClickListener(v -> {
                if (dockOpacity == value) return;
                dockOpacity = value;
                choices.edit().putInt(Config.DOCK_OPACITY_KEY, value).apply();
                changed();
                refresh();
            });
        }
        dockSize = HomeExtras.dockSize(this);
        dockGlass = HomeExtras.dockGlassEnabled(this);
        int[] dockSizeIds = {R.id.dockSmall, R.id.dockMedium, R.id.dockLarge};
        for (int i = 0; i < dockSizeIds.length; i++) {
            final String value = DOCK_SIZES[i];
            dockSizeChoices[i] = findViewById(dockSizeIds[i]);
            dockSizeChoices[i].setOnClickListener(v -> {
                if (value.equals(dockSize)) return;
                dockSize = value;
                HomeExtras.prefs(this).edit().putString(HomeExtras.KEY_DOCK_SIZE, value).apply();
                changed();
                refresh();
            });
        }
        dockGlassChoice = findViewById(R.id.dockGlassChoice);
        dockGlassChoice.setOnClickListener(v -> {
            dockGlass = !dockGlass;
            HomeExtras.prefs(this).edit().putBoolean(HomeExtras.KEY_DOCK_GLASS, dockGlass).apply();
            changed();
            refresh();
        });
        int[] clockIds = {R.id.clockSystem, R.id.clock12, R.id.clock24};
        for (int i = 0; i < clockIds.length; i++) {
            final String value = CLOCK_FORMATS[i];
            clockChoices[i] = findViewById(clockIds[i]);
            clockChoices[i].setOnClickListener(v -> {
                if (value.equals(clockFormat)) return;
                clockFormat = value;
                choices.edit().putString(Config.CLOCK_FORMAT_KEY, value).apply();
                changed();
                refresh();
            });
        }
        // Mirror text alignment without globally opting the launcher into RTL. Numeric rows
        // still need explicit ordering in Android's no-supportsRtl compatibility mode.
        if (getResources().getBoolean(R.bool.rtl_menu_bar))
            findViewById(android.R.id.content).setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (getResources().getBoolean(R.bool.rtl_app_grid)) {
            reverseRow(columnChoices);
            reverseRow(rowChoices);
            reverseRow(dockChoices);
            reverseRow(dockSizeChoices);
            reverseRow(clockChoices);
        }
        wallpaperChoice = findViewById(R.id.wallpaperChoice);
        wallpaperChoice.setOnClickListener(v -> startActivityForResult(
                new Intent(this, WallpaperPickerActivity.class), REQUEST_WALLPAPER));

        adhanEnabled = HomeExtras.adhanEnabled(this);
        adhanVolume = HomeExtras.adhanVolumePct(this);
        showHijri = HomeExtras.showHijri(this);
        showOccasions = HomeExtras.showOccasions(this);
        showNightDim = HomeExtras.showNightDim(this);
        adhanEnabledChoice = findViewById(R.id.adhanEnabledChoice);
        adhanEnabledChoice.setOnClickListener(v -> {
            adhanEnabled = !adhanEnabled;
            HomeExtras.prefs(this).edit().putBoolean(HomeExtras.KEY_ADHAN_ENABLED, adhanEnabled).apply();
            refresh();
        });
        int[] volumeIds = {R.id.vol10, R.id.vol20, R.id.vol30, R.id.vol40};
        for (int i = 0; i < volumeIds.length; i++) {
            final int value = ADHAN_VOLUMES[i];
            volumeChoices[i] = findViewById(volumeIds[i]);
            volumeChoices[i].setOnClickListener(v -> {
                if (adhanVolume == value) return;
                adhanVolume = value;
                HomeExtras.prefs(this).edit().putInt(HomeExtras.KEY_VOLUME_PCT, value).apply();
                refresh();
            });
        }
        todayTimesChoice = findViewById(R.id.todayTimesChoice);
        todayTimesChoice.setOnClickListener(v -> startActivity(new Intent(this, PrayerTimesActivity.class)));
        findViewById(R.id.testAdhanChoice).setOnClickListener(v -> {
            AdhanService.start(this, PrayerSchedule.MAGHRIB);
            Toast.makeText(this, R.string.home_test_adhan, Toast.LENGTH_SHORT).show();
        });
        findViewById(R.id.stopAdhanChoice).setOnClickListener(v -> {
            startService(new Intent(this, AdhanService.class).setAction(AdhanService.ACTION_FINISH));
            Toast.makeText(this, R.string.home_stop_adhan, Toast.LENGTH_SHORT).show();
        });
        hijriChoice = findViewById(R.id.hijriChoice);
        hijriChoice.setOnClickListener(v -> {
            showHijri = !showHijri;
            HomeExtras.prefs(this).edit().putBoolean(HomeExtras.KEY_SHOW_HIJRI, showHijri).apply();
            changed();
            refresh();
        });
        occasionsChoice = findViewById(R.id.occasionsChoice);
        occasionsChoice.setOnClickListener(v -> {
            showOccasions = !showOccasions;
            HomeExtras.prefs(this).edit().putBoolean(HomeExtras.KEY_SHOW_OCCASIONS, showOccasions).apply();
            changed();
            refresh();
        });
        nightDimChoice = findViewById(R.id.nightDimChoice);
        nightDimChoice.setOnClickListener(v -> {
            showNightDim = !showNightDim;
            HomeExtras.prefs(this).edit().putBoolean(HomeExtras.KEY_NIGHT_DIM, showNightDim).apply();
            changed();
            refresh();
        });
        int[] sleepIds = {R.id.sleepOff, R.id.sleep30, R.id.sleep60, R.id.sleep90};
        for (int i = 0; i < sleepIds.length; i++) {
            final int minutes = SLEEP_MINUTES[i];
            sleepChoices[i] = findViewById(sleepIds[i]);
            sleepChoices[i].setOnClickListener(v -> setSleepTimer(minutes));
        }

        animationsChoice = findViewById(R.id.animationsChoice);
        animationsChoice.setOnClickListener(v -> {
            animations = !animations;
            if (!animations) advancedEffects = false;
            choices.edit().putBoolean("animations", animations)
                    .putBoolean("advanced_effects", advancedEffects).apply();
            changed();
            refresh();
        });
        advancedChoice = findViewById(R.id.advancedChoice);
        advancedChoice.setOnClickListener(v -> {
            if (advancedEffects) {
                setAdvanced(false);
            } else {
                new AlertDialog.Builder(this)
                        .setTitle(R.string.advanced_effects)
                        .setMessage(R.string.advanced_effects_warning)
                        .setPositiveButton(R.string.enable, (dialog, which) -> setAdvanced(true))
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
            }
        });
        openOnStartChoice = findViewById(R.id.openOnStartChoice);
        if (config.openOnStartChoice) {
            openOnStartChoice.setVisibility(View.VISIBLE);
            openOnStartChoice.setOnClickListener(v -> showOpenOnStartPicker());
        }
        followThemeChoice = findViewById(R.id.followThemeChoice);
        followThemeChoice.setOnClickListener(v -> {
            if (!hasOnTvChoices()) return;
            choices.edit().remove("columns").remove(Config.ROWS_BELOW_DOCK_KEY).remove("animations")
                    .remove("advanced_effects").remove(Config.WALLPAPER_CHOICE_KEY)
                    .remove(Config.DOCK_OPACITY_KEY).remove(Config.CLOCK_FORMAT_KEY).remove(OpenOnStart.KEY).commit();
            HomeExtras.prefs(this).edit().remove(HomeExtras.KEY_DOCK_SIZE)
                    .remove(HomeExtras.KEY_DOCK_GLASS).apply();
            Config current = Config.load(this);
            columns = current.columns;
            rowsBelowDock = current.rowsBelowDock;
            dockOpacity = current.dockOpacity;
            clockFormat = current.clockFormat;
            animations = current.animations;
            advancedEffects = current.animations && current.advancedEffects;
            dockSize = HomeExtras.dockSize(this);
            dockGlass = HomeExtras.dockGlassEnabled(this);
            changed();
            refresh();
        });
        findViewById(R.id.quranSettingsChoice).setOnClickListener(v ->
                open(new Intent().setComponent(new ComponentName(
                        "com.gathin.quran", "com.gathin.quran.QuranSettingsActivity"))));
        findViewById(R.id.makkahSettingsChoice).setOnClickListener(v ->
                open(new Intent().setComponent(new ComponentName(
                        "com.gathin.makkah", "com.gathin.makkah.SettingsActivity"))));
        findViewById(R.id.sunnahSettingsChoice).setOnClickListener(v ->
                open(new Intent().setComponent(new ComponentName(
                        "com.gathin.sunnah", "com.gathin.sunnah.SettingsActivity"))));
        findViewById(R.id.defaultHomeChoice).setOnClickListener(v ->
                open(new Intent(this, HomeSettingsActivity.class)));
        findViewById(R.id.tvSettingsChoice).setOnClickListener(v ->
                open(SystemSettings.intent(this, Settings.ACTION_SETTINGS)));
        refresh();
        if (config.launcherSettingsButton) reorderChoice.requestFocus();
        else wallpaperChoice.requestFocus();
    }

    private void reverseRow(TextView[] views) {
        LinearLayout row = (LinearLayout) views[0].getParent();
        row.removeAllViews();
        for (int i = views.length - 1; i >= 0; i--) row.addView(views[i]);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_WALLPAPER && resultCode == RESULT_OK && data != null) {
            String pick = data.getStringExtra(WallpaperPickerActivity.EXTRA_CHOICE);
            if (pick == null || WallpaperPickerActivity.CHOICE_AUTO.equals(pick)) {
                choices.edit().remove(Config.WALLPAPER_CHOICE_KEY).apply();
            } else {
                choices.edit().putString(Config.WALLPAPER_CHOICE_KEY, pick).apply();
            }
            changed();
            Toast.makeText(this, R.string.wallpaper_applied, Toast.LENGTH_SHORT).show();
            refresh();
        }
    }

    private void applyArabicFont(View view) {
        if (view instanceof TextView) {
            ((TextView) view).setTypeface(UiFont.get(this, R.string.font_arabic_medium));
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) applyArabicFont(group.getChildAt(i));
        }
    }

    private void setSleepTimer(int minutes) {
        if (minutes <= 0) {
            HomeExtras.prefs(this).edit().remove(HomeExtras.KEY_SLEEP_AT).apply();
            Toast.makeText(this, R.string.home_sleep_cancelled, Toast.LENGTH_SHORT).show();
        } else {
            long at = System.currentTimeMillis() + minutes * 60_000L;
            HomeExtras.prefs(this).edit().putLong(HomeExtras.KEY_SLEEP_AT, at).apply();
            Toast.makeText(this, getString(R.string.home_sleep_set, minutes), Toast.LENGTH_SHORT).show();
        }
        refresh();
    }

    /** Off, then every app with a TV entry point by name. Saved at once; it is read on the next boot. */
    private void showOpenOnStartPicker() {
        PackageManager pm = getPackageManager();
        List<String[]> apps = new ArrayList<>();
        Intent tv = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER);
        for (ResolveInfo r : pm.queryIntentActivities(tv, 0)) {
            String pkg = r.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            boolean seen = false;
            for (String[] a : apps) seen |= a[1].equals(pkg);
            if (!seen) apps.add(new String[]{r.loadLabel(pm).toString(), pkg});
        }
        Collections.sort(apps, (a, b) -> a[0].compareToIgnoreCase(b[0]));
        String[] labels = new String[apps.size() + 1];
        labels[0] = getString(R.string.off);
        String current = choices.getString(OpenOnStart.KEY, "");
        int checked = 0;
        for (int i = 0; i < apps.size(); i++) {
            labels[i + 1] = apps.get(i)[0];
            if (apps.get(i)[1].equals(current)) checked = i + 1;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.open_on_start_label)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == 0) choices.edit().remove(OpenOnStart.KEY).apply();
                    else {
                        OpenOnStart.skipThisBoot(this);
                        choices.edit().putString(OpenOnStart.KEY, apps.get(which - 1)[1]).apply();
                    }
                    refresh();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    /** The picked app's name, its package when it is gone, or Off. */
    private String openOnStartLabel() {
        String pkg = choices.getString(OpenOnStart.KEY, "");
        if (pkg.isEmpty()) return getString(R.string.off);
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    /**
     * A choice was saved. Home rebuilds when it next resumes because the change count moved, whether these
     * settings are left with Back or with the remote's Home button (which cancels the activity result).
     */
    private void changed() {
        setResult(RESULT_OK);
        choices.edit().putLong(Config.SETTINGS_REVISION_KEY,
                choices.getLong(Config.SETTINGS_REVISION_KEY, 0) + 1).apply();
    }

    private void setAdvanced(boolean enabled) {
        advancedEffects = enabled;
        choices.edit().putBoolean("advanced_effects", enabled).apply();
        changed();
        refresh();
    }

    private void refresh() {
        for (int i = 0; i < columnChoices.length; i++) {
            columnChoices[i].setSelected(columns == i + 4);
        }
        for (int i = 0; i < rowChoices.length; i++) {
            rowChoices[i].setSelected(rowsBelowDock == i);
        }
        for (int i = 0; i < dockChoices.length; i++) {
            dockChoices[i].setSelected(dockOpacity == DOCK_OPACITIES[i]);
        }
        for (int i = 0; i < dockSizeChoices.length; i++) {
            dockSizeChoices[i].setSelected(DOCK_SIZES[i].equals(dockSize));
        }
        dockGlassChoice.setText(getString(R.string.dock_glass_state,
                getString(dockGlass ? R.string.on : R.string.off)));
        for (int i = 0; i < clockChoices.length; i++) {
            clockChoices[i].setSelected(CLOCK_FORMATS[i].equals(clockFormat));
        }
        animationsChoice.setText(getString(R.string.animations_state,
                getString(animations ? R.string.on : R.string.off)));
        advancedChoice.setText(getString(R.string.advanced_effects_state,
                getString(advancedEffects ? R.string.on : R.string.off)));
        advancedChoice.setEnabled(animations);
        advancedChoice.setAlpha(animations ? 1f : 0.5f);
        String wallpaperCurrent = choices.getString(Config.WALLPAPER_CHOICE_KEY, null);
        wallpaperChoice.setText(getString(R.string.wallpaper_state,
                "none".equals(wallpaperCurrent) ? getString(R.string.wallpaper_none)
                        : wallpaperCurrent != null ? WallpaperNames.displayName(this, wallpaperCurrent)
                        : getString(R.string.wallpaper_theme_default)));
        adhanEnabledChoice.setText(getString(R.string.home_adhan_enabled_state,
                getString(adhanEnabled ? R.string.on : R.string.off)));
        for (int i = 0; i < volumeChoices.length; i++) {
            volumeChoices[i].setSelected(adhanVolume == ADHAN_VOLUMES[i]);
        }
        todayTimesChoice.setText(R.string.home_today_times);
        hijriChoice.setText(getString(R.string.home_hijri_state, getString(showHijri ? R.string.on : R.string.off)));
        occasionsChoice.setText(getString(R.string.home_occasions_state, getString(showOccasions ? R.string.on : R.string.off)));
        nightDimChoice.setText(getString(R.string.home_night_dim_state, getString(showNightDim ? R.string.on : R.string.off)));
        long sleepAt = HomeExtras.sleepAt(this);
        int activeSleep = sleepAt > System.currentTimeMillis()
                ? Math.max(1, (int) Math.ceil((sleepAt - System.currentTimeMillis()) / 60_000.0)) : 0;
        for (int i = 0; i < sleepChoices.length; i++) {
            boolean selected;
            if (SLEEP_MINUTES[i] == 0) {
                selected = activeSleep == 0;
            } else {
                int previous = SLEEP_MINUTES[i - 1];
                selected = activeSleep > previous && activeSleep <= SLEEP_MINUTES[i];
            }
            sleepChoices[i].setSelected(selected);
        }
        openOnStartChoice.setText(getString(R.string.open_on_start_state, openOnStartLabel()));
        followThemeChoice.setSelected(!hasOnTvChoices());
    }

    private boolean hasOnTvChoices() {
        return choices.contains("columns") || choices.contains(Config.ROWS_BELOW_DOCK_KEY)
                || choices.contains("animations") || choices.contains("advanced_effects")
                || choices.contains(Config.WALLPAPER_CHOICE_KEY) || choices.contains(Config.DOCK_OPACITY_KEY)
                || choices.contains(Config.CLOCK_FORMAT_KEY) || choices.contains(OpenOnStart.KEY)
                || HomeExtras.prefs(this).contains(HomeExtras.KEY_DOCK_SIZE)
                || HomeExtras.prefs(this).contains(HomeExtras.KEY_DOCK_GLASS);
    }

    private void open(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.not_available, Toast.LENGTH_LONG).show();
        }
    }
}
