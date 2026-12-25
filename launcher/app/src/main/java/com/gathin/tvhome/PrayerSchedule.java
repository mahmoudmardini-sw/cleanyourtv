package com.gathin.tvhome;

import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.MonthDay;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Essen prayer timetable from assets/prayer_times_2026.csv (the owner's table, already adjusted for
 * Europe/Berlin summer time). Dates outside the table fall back to the same day in 2026 so the card
 * keeps working until a newer table is supplied.
 */
final class PrayerSchedule {
    private static final String TAG = "PrayerSchedule";
    static final ZoneId ZONE = ZoneId.of("Europe/Berlin");
    private static final String ASSET = "prayer_times_2026.csv";

    // Minutes from midnight, in CSV column order.
    static final int FAJR = 0, SUNRISE = 1, DHUHR = 2, ASR = 3, MAGHRIB = 4, ISHA = 5;
    private static final int[] PRAYER_SLOTS = {FAJR, DHUHR, ASR, MAGHRIB, ISHA};
    private static final String[] PRAYER_NAMES = {"الفجر", "الظهر", "العصر", "المغرب", "العشاء"};

    private static PrayerSchedule instance;

    private final Map<String, int[]> byDate = new HashMap<>();
    private final Map<String, int[]> byMonthDay = new HashMap<>();

    static final class Next {
        final String name;
        final LocalDateTime at;
        final boolean fajr;

        Next(String name, LocalDateTime at, boolean fajr) {
            this.name = name;
            this.at = at;
            this.fajr = fajr;
        }
    }

    private PrayerSchedule() {}

    static synchronized PrayerSchedule get(Context ctx) {
        if (instance == null) {
            instance = new PrayerSchedule();
            instance.load(ctx.getApplicationContext());
        }
        return instance;
    }

    private void load(Context ctx) {
        try (InputStream in = ctx.getAssets().open(ASSET);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            boolean header = true;
            while ((line = reader.readLine()) != null) {
                if (header) {
                    header = false;
                    continue;
                }
                String[] parts = line.trim().split(",");
                if (parts.length < 7 || parts[0].length() != 10) continue;
                int[] minutes = new int[6];
                boolean ok = true;
                for (int i = 0; i < 6; i++) {
                    minutes[i] = parseMinutes(parts[i + 1].trim());
                    if (minutes[i] < 0) ok = false;
                }
                if (!ok) continue;
                String date = parts[0].trim();
                byDate.put(date, minutes);
                byMonthDay.put(date.substring(5), minutes);
            }
        } catch (Exception e) {
            Log.w(TAG, "could not read " + ASSET + ": " + e.getMessage());
        }
    }

    private static int parseMinutes(String hhmm) {
        int colon = hhmm.indexOf(':');
        if (colon <= 0) return -1;
        try {
            int h = Integer.parseInt(hhmm.substring(0, colon));
            int m = Integer.parseInt(hhmm.substring(colon + 1));
            if (h < 0 || h > 23 || m < 0 || m > 59) return -1;
            return h * 60 + m;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Six times in minutes from midnight: Fajr, sunrise, Dhuhr, Asr, Maghrib, Isha. */
    int[] timesFor(LocalDate date) {
        int[] exact = byDate.get(date.toString());
        if (exact != null) return exact;
        int[] fallback = byMonthDay.get(MonthDay.from(date).toString());
        if (fallback == null && date.getMonthValue() == 2 && date.getDayOfMonth() == 29) {
            fallback = byMonthDay.get("02-28");
        }
        return fallback;
    }

    private static LocalDateTime at(LocalDate date, int minutes) {
        return LocalDateTime.of(date, LocalTime.of(minutes / 60, minutes % 60));
    }

    /** Next of Fajr, Dhuhr, Asr, Maghrib, Isha strictly after now (Europe/Berlin local time). */
    Next next(LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        int[] todayTimes = timesFor(today);
        if (todayTimes != null) {
            for (int i = 0; i < PRAYER_SLOTS.length; i++) {
                int slot = PRAYER_SLOTS[i];
                LocalDateTime t = at(today, todayTimes[slot]);
                if (t.isAfter(now)) return new Next(PRAYER_NAMES[i], t, slot == FAJR);
            }
        }
        LocalDate tomorrow = today.plusDays(1);
        int[] tomorrowTimes = timesFor(tomorrow);
        if (tomorrowTimes != null) {
            return new Next(PRAYER_NAMES[0], at(tomorrow, tomorrowTimes[FAJR]), true);
        }
        return null;
    }

    /** All five prayers for a day, with their Arabic names and local date-time. */
    static final class Entry {
        final String name;
        final int slot;
        final LocalDateTime at;

        Entry(String name, int slot, LocalDateTime at) {
            this.name = name;
            this.slot = slot;
            this.at = at;
        }
    }

    Entry[] day(LocalDate date) {
        int[] times = timesFor(date);
        if (times == null) return new Entry[0];
        Entry[] out = new Entry[PRAYER_SLOTS.length];
        for (int i = 0; i < PRAYER_SLOTS.length; i++) {
            int slot = PRAYER_SLOTS[i];
            out[i] = new Entry(PRAYER_NAMES[i], slot, at(date, times[slot]));
        }
        return out;
    }

    /** How far the current interval has gone, 0 at the previous prayer and 1 at the next one. */
    float progress(LocalDateTime now, Next next) {
        LocalDateTime prev = previous(now);
        if (prev == null || next == null || !next.at.isAfter(prev) || !now.isAfter(prev)) return 0f;
        long total = Duration.between(prev, next.at).toSeconds();
        if (total <= 0) return 0f;
        float done = Duration.between(prev, now).toSeconds() / (float) total;
        return Math.max(0f, Math.min(1f, done));
    }

    /** Latest prayer time strictly at or before now (yesterday's Isha before today's Fajr). */
    private LocalDateTime previous(LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        LocalDateTime best = null;
        int[] times = timesFor(today);
        if (times != null) {
            for (int slot : PRAYER_SLOTS) {
                LocalDateTime t = at(today, times[slot]);
                if (!t.isAfter(now) && (best == null || t.isAfter(best))) best = t;
            }
        }
        if (best != null) return best;
        LocalDate yesterday = today.minusDays(1);
        int[] yTimes = timesFor(yesterday);
        return yTimes == null ? null : at(yesterday, yTimes[ISHA]);
    }

    static String countdown(LocalDateTime now, LocalDateTime target) {
        long minutes = Duration.between(now, target).toMinutes();
        if (minutes < 1) return "بعد أقل من دقيقة";
        long h = minutes / 60;
        long m = minutes % 60;
        if (h > 0 && m > 0) return "بعد " + h + " س " + m + " د";
        if (h > 0) return "بعد " + h + " ساعة";
        return "بعد " + m + " دقيقة";
    }

    static LocalDateTime now() {
        return ZonedDateTime.now(ZONE).toLocalDateTime();
    }
}
