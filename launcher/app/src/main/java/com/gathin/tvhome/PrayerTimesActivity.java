package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.chrono.HijrahDate;
import java.util.Locale;

/** Full-screen prayer timetable for today, with the next prayer highlighted. */
public final class PrayerTimesActivity extends Activity {
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        float d = getResources().getDisplayMetrics().density;
        Typeface medium = UiFont.get(this, R.string.font_arabic_medium);
        Typeface light = UiFont.get(this, R.string.font_light);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundResource(R.drawable.bg_settings_gradient);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Math.round(56 * d), Math.round(26 * d), Math.round(56 * d), Math.round(18 * d));
        scroll.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        TextView kicker = new TextView(this);
        kicker.setText("مواقيت الصلاة");
        kicker.setTextColor(0xFFE3C27A);
        kicker.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        kicker.setTypeface(medium);
        kicker.setGravity(Gravity.RIGHT);
        root.addView(kicker);

        LocalDate today = LocalDate.now();
        TextView date = new TextView(this);
        date.setText(gregorianArabic(today) + " · " + hijriArabic(today));
        date.setTextColor(Color.WHITE);
        date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        date.setTypeface(medium);
        date.setGravity(Gravity.RIGHT);
        LinearLayout.LayoutParams dateLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dateLp.topMargin = Math.round(4 * d);
        root.addView(date, dateLp);

        PrayerSchedule schedule = PrayerSchedule.get(this);
        LocalDateTime now = PrayerSchedule.now();
        PrayerSchedule.Next next = schedule.next(now);
        int[] times = schedule.timesFor(today);
        if (next != null) {
            boolean tomorrow = !next.at.toLocalDate().equals(today);
            String when = String.format(Locale.US, "%02d:%02d", next.at.getHour(), next.at.getMinute());
            String summaryText = "الصلاة القادمة: " + next.name + " " + when
                    + (tomorrow ? " غدًا" : "") + "  ·  " + PrayerSchedule.countdown(now, next.at);
            TextView summary = new TextView(this);
            summary.setText(summaryText);
            summary.setTextColor(0xFFEBCB85);
            summary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            summary.setTypeface(medium);
            summary.setGravity(Gravity.RIGHT);
            GradientDrawable pill = new GradientDrawable();
            pill.setColor(0x26E3C27A);
            pill.setCornerRadius(14f * d);
            pill.setStroke(Math.max(1, Math.round(d)), 0x5CE3C27A);
            summary.setBackground(pill);
            summary.setPadding(Math.round(14 * d), Math.round(9 * d),
                    Math.round(14 * d), Math.round(9 * d));
            LinearLayout.LayoutParams sumLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            sumLp.topMargin = Math.round(12 * d);
            root.addView(summary, sumLp);
        }

        if (times != null) {
            String[] labels = {"الفجر", "الشروق", "الظهر", "العصر", "المغرب", "العشاء"};
            String nextToday = next != null && next.at.toLocalDate().equals(today) ? next.name : "";
            for (int i = 0; i < labels.length && i < times.length; i++) {
                boolean isNext = labels[i].equals(nextToday);
                boolean sunrise = i == PrayerSchedule.SUNRISE;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(Math.round(18 * d), 0, Math.round(18 * d), 0);
                GradientDrawable bg = new GradientDrawable();
                bg.setCornerRadius(14f * d);
                if (isNext) {
                    bg.setColor(0x2EE3C27A);
                    bg.setStroke(Math.max(1, Math.round(d)), 0x99E3C27A);
                } else if (sunrise) {
                    bg.setColor(0x12FFFFFF);
                    bg.setStroke(Math.max(1, Math.round(d)), 0x16FFFFFF);
                } else {
                    bg.setColor(0xFF1E2834);
                    bg.setStroke(Math.max(1, Math.round(d)), 0x18FFFFFF);
                }
                row.setBackground(bg);

                TextView time = new TextView(this);
                time.setText(String.format(Locale.US, "%02d:%02d", times[i] / 60, times[i] % 60));
                time.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
                time.setTypeface(light);
                time.setTextColor(isNext ? Color.WHITE : sunrise ? 0xB3FFFFFF : 0xEDFFFFFF);
                time.setGravity(Gravity.CENTER);
                row.addView(time);

                TextView name = new TextView(this);
                name.setText(labels[i] + (isNext ? "   ·   القادمة" : ""));
                name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
                name.setTypeface(medium);
                name.setTextColor(isNext ? 0xFFEBCB85 : sunrise ? 0xB3FFFFFF : Color.WHITE);
                name.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
                nameLp.setMarginStart(Math.round(14 * d));
                row.addView(name, nameLp);

                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, Math.round(46 * d));
                rowLp.topMargin = Math.round(i == 0 ? 12 * d : 6 * d);
                root.addView(row, rowLp);
            }
        }

        TextView hint = new TextView(this);
        hint.setText("اضغط رجوع للعودة");
        hint.setTextColor(0x80FFFFFF);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setTypeface(medium);
        hint.setGravity(Gravity.RIGHT);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = Math.round(8 * d);
        root.addView(hint, hintLp);

        setContentView(scroll);
    }

    private static String gregorianArabic(LocalDate date) {
        String[] days = {"الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت", "الأحد"};
        String[] months = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
                "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};
        return days[date.getDayOfWeek().getValue() - 1] + " " + date.getDayOfMonth()
                + " " + months[date.getMonthValue() - 1];
    }

    private static String hijriArabic(LocalDate date) {
        HijrahDate hd = HijrahDate.from(date);
        int y = hd.get(java.time.temporal.ChronoField.YEAR);
        int m = hd.get(java.time.temporal.ChronoField.MONTH_OF_YEAR);
        int d = hd.get(java.time.temporal.ChronoField.DAY_OF_MONTH);
        String[] months = {"محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة",
                "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"};
        return d + " " + months[Math.max(1, Math.min(12, m)) - 1] + " " + y + " هـ";
    }
}
