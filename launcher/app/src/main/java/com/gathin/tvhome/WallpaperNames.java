package com.gathin.tvhome;

import android.content.Context;

/** Friendly Arabic names for this TV's real wallpapers; unknown files keep their file name. */
final class WallpaperNames {
    private WallpaperNames() {}

    static String displayName(Context ctx, String name) {
        if (name == null || "wallpaper.jpg".equals(name)) return ctx.getString(R.string.home_wallpaper_auto);
        switch (name) {
            case "day-01-swiss-alps.jpg": return "وادي الألب السويسري";
            case "day-02-blue-lagoon.jpg": return "البحيرة الفيروزية";
            case "day-03-emerald-lake.jpg": return "بحيرة الزمرد";
            case "day-04-pyrenees.jpg": return "جبال البرانس";
            case "day-05-alpine-waterscape.jpg": return "غابة البحيرة";
            case "day-06-sunlit-forest.jpg": return "غابة الشمس";
            case "day-07-rainforest-lake.jpg": return "بحيرة الغابة";
            case "day-08-turquoise-falls.jpg": return "شلال الفيروز";
            case "day-09-misty-valley.jpg": return "وادي الضباب";
            case "evening-01-forest-sunset.jpg": return "غروب الغابة";
            case "evening-02-foggy-lake.jpg": return "بحيرة الضباب";
            case "evening-03-edge-of-night.jpg": return "قمم الفجر";
            case "evening-04-quiet-lake.jpg": return "البحيرة الهادئة";
            case "evening-05-mossy-woods.jpg": return "غابة الطحالب";
            case "city-01-makkah.jpg": return "المسجد الحرام";
            case "city-02-madinah.jpg": return "المسجد النبوي";
            case "city-03-aqsa.jpg": return "قبة الصخرة";
            case "city-04-damascus.jpg": return "الجامع الأموي";
            case "city-05-constantine.jpg": return "جسر قسنطينة";
            case "city-06-algiers.jpg": return "خليج الجزائر";
            case "city-07-istanbul.jpg": return "آيا صوفيا";
            case "family-01-mosque.jpg": return "العيلة ١ · الجامع";
            case "family-02-selfie.jpg": return "العيلة ٢ · سيلفي";
            case "family-03-corniche.jpg": return "العيلة ٣ · الكورنيش";
            case "family-04-dome.jpg": return "العيلة ٤ · القبة";
            case "family-05-sea.jpg": return "العيلة ٥ · البحر";
            case "family-06-sunset.jpg": return "العيلة ٦ · الغروب";
            default: return name;
        }
    }
}
