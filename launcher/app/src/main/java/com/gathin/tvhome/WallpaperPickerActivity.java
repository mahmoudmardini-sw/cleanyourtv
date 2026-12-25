package com.gathin.tvhome;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Visual wallpaper picker: real thumbnails in a D-pad friendly grid instead of a text-only list. */
public final class WallpaperPickerActivity extends Activity {
    static final String EXTRA_CHOICE = "choice";
    static final String CHOICE_AUTO = "__auto__";

    private static final class Option {
        final String choice;
        final String label;
        final File file;

        Option(String choice, String label, File file) {
            this.choice = choice;
            this.label = label;
            this.file = file;
        }
    }

    private final List<Option> options = new ArrayList<>();
    private final Map<String, Bitmap> thumbs = new HashMap<>();
    private final ExecutorService decoder = Executors.newSingleThreadExecutor();
    private RecyclerView grid;
    private PickerAdapter adapter;
    private Typeface medium, regular;
    private float density;
    private String selected;
    private int tileHeight;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        medium = UiFont.get(this, R.string.font_arabic_medium);
        regular = UiFont.get(this, R.string.font_arabic_regular);

        String current = getSharedPreferences(Config.SETTINGS_NAME, MODE_PRIVATE)
                .getString(Config.WALLPAPER_CHOICE_KEY, null);
        selected = current == null ? CHOICE_AUTO : current;

        File dir = Config.dir(this);
        List<File> images = new ArrayList<>(WallpaperRotation.images(dir == null ? null : new File(dir, "wallpapers")));
        File single = dir == null ? null : new File(dir, Config.WALLPAPER_NAME);
        if (images.isEmpty() && single != null && single.isFile()) images.add(single);
        options.add(new Option(CHOICE_AUTO, "تلقائي\nحسب الوقت", null));
        for (File file : images) {
            options.add(new Option(file.getName(), WallpaperNames.displayName(this, file.getName()), file));
        }
        options.add(new Option(WallpaperRotation.CHOICE_NONE, "بدون\nخلفية", null));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.bg_settings_gradient);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        int side = Math.round(40 * density);
        header.setPadding(side, Math.round(26 * density), side, Math.round(6 * density));
        TextView title = new TextView(this);
        title.setText("الخلفية");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        title.setTypeface(medium);
        title.setGravity(Gravity.RIGHT);
        header.addView(title);
        TextView hint = new TextView(this);
        hint.setText("اختر صورة واضغط OK");
        hint.setTextColor(0xB3FFFFFF);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        hint.setTypeface(regular);
        hint.setGravity(Gravity.RIGHT);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = Math.round(3 * density);
        header.addView(hint, hintLp);
        root.addView(header);

        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int contentWidth = screenWidth - Math.round(80 * density);
        int cell = contentWidth / 4;
        int tileWidth = Math.max(1, cell - Math.round(16 * density));
        tileHeight = Math.max(Math.round(80 * density), Math.round(tileWidth * 9f / 16f));

        grid = new RecyclerView(this);
        grid.setLayoutManager(new GridLayoutManager(this, 4));
        grid.setHasFixedSize(true);
        grid.setItemAnimator(null);
        grid.setClipToPadding(false);
        grid.setPadding(Math.round(32 * density), Math.round(6 * density),
                Math.round(32 * density), Math.round(24 * density));
        grid.setOverScrollMode(View.OVER_SCROLL_NEVER);
        adapter = new PickerAdapter();
        grid.setAdapter(adapter);
        root.addView(grid, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);

        int selectedIndex = 0;
        for (int i = 0; i < options.size(); i++) {
            if (options.get(i).choice.equals(selected)) {
                selectedIndex = i;
                break;
            }
        }
        final int focusIndex = selectedIndex;
        grid.post(() -> {
            grid.scrollToPosition(focusIndex);
            grid.postDelayed(() -> {
                RecyclerView.ViewHolder vh = grid.findViewHolderForAdapterPosition(focusIndex);
                View target = vh != null ? vh.itemView : null;
                if (target == null || !target.requestFocus()) {
                    View first = grid.getChildAt(0);
                    if (first != null) {
                        first.requestFocus();
                    } else {
                        grid.requestFocus();
                    }
                }
            }, 350);
        });
    }

    private final class PickerAdapter extends RecyclerView.Adapter<PickerAdapter.Holder> {
        final class Holder extends RecyclerView.ViewHolder {
            final FrameLayout tile;
            final ImageView image;
            final View scrim;
            final TextView label;

            Holder(FrameLayout tile, ImageView image, View scrim, TextView label) {
                super(tile);
                this.tile = tile;
                this.image = image;
                this.scrim = scrim;
                this.label = label;
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            FrameLayout tile = new FrameLayout(WallpaperPickerActivity.this);
            RecyclerView.LayoutParams lp = new RecyclerView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, tileHeight);
            int m = Math.round(8 * density);
            lp.setMargins(m, m, m, m);
            tile.setLayoutParams(lp);
            tile.setFocusable(true);
            tile.setClickable(true);
            tile.setBackgroundResource(R.drawable.wallpaper_tile_bg);
            tile.setClipToOutline(true);
            tile.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), 14f * density);
                }
            });

            ImageView image = new ImageView(WallpaperPickerActivity.this);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            tile.addView(image, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

            View scrim = new View(WallpaperPickerActivity.this);
            scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                    new int[]{0x00000000, 0x00000000, 0xCC000000}));
            tile.addView(scrim, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

            TextView label = new TextView(WallpaperPickerActivity.this);
            label.setTextColor(Color.WHITE);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            label.setTypeface(medium);
            label.setGravity(Gravity.CENTER);
            label.setShadowLayer(3f * density, 0f, density, 0xCC000000);
            label.setPadding(Math.round(6 * density), Math.round(6 * density),
                    Math.round(6 * density), Math.round(8 * density));
            FrameLayout.LayoutParams labelLp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM);
            tile.addView(label, labelLp);

            // Focus/selected outline sits over the picture, not under it.
            View outline = new View(WallpaperPickerActivity.this);
            outline.setBackgroundResource(R.drawable.wallpaper_tile_overlay);
            outline.setDuplicateParentStateEnabled(true);
            outline.setClickable(false);
            outline.setFocusable(false);
            tile.addView(outline, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

            Holder h = new Holder(tile, image, scrim, label);
            tile.setOnFocusChangeListener((v, focused) -> {
                v.animate().cancel();
                v.animate().scaleX(focused ? 1.045f : 1f).scaleY(focused ? 1.045f : 1f)
                        .setDuration(150).start();
            });
            return h;
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            Option option = options.get(position);
            h.tile.setSelected(option.choice.equals(selected));
            h.tile.setContentDescription(option.label.replace('\n', ' '));
            if (option.file == null) {
                // Auto / none tile: a calm gradient with a centred label.
                h.image.setTag(null);
                h.image.setImageDrawable(null);
                GradientDrawable bg;
                if (CHOICE_AUTO.equals(option.choice)) {
                    bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                            new int[]{0xFF1B3147, 0xFF0C1622});
                } else {
                    bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                            new int[]{0xFF181C22, 0xFF0B0E13});
                }
                h.image.setBackground(bg);
                h.scrim.setVisibility(View.GONE);
                h.label.setGravity(Gravity.CENTER);
                h.label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                h.label.setText(option.label);
                h.label.setPadding(0, 0, 0, 0);
            } else {
                h.image.setBackground(null);
                h.scrim.setVisibility(View.VISIBLE);
                h.label.setGravity(Gravity.CENTER);
                h.label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
                h.label.setText(option.label);
                h.label.setPadding(Math.round(6 * density), Math.round(6 * density),
                        Math.round(6 * density), Math.round(8 * density));
                h.image.setTag(option.choice);
                Bitmap cached = thumbs.get(option.choice);
                if (cached != null) {
                    h.image.setImageBitmap(cached);
                } else {
                    h.image.setImageDrawable(null);
                    final String key = option.choice;
                    final File file = option.file;
                    decoder.execute(() -> {
                        Bitmap thumb = decodeThumb(file);
                        if (thumb == null) return;
                        runOnUiThread(() -> {
                            if (isDestroyed()) {
                                thumb.recycle();
                                return;
                            }
                            thumbs.put(key, thumb);
                            if (key.equals(h.image.getTag())) h.image.setImageBitmap(thumb);
                        });
                    });
                }
            }
            h.tile.setOnClickListener(v -> {
                setResult(RESULT_OK, new Intent().putExtra(EXTRA_CHOICE, option.choice));
                finish();
            });
        }

        @Override
        public int getItemCount() {
            return options.size();
        }
    }

    private static Bitmap decodeThumb(File file) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), bounds);
            int width = bounds.outWidth;
            if (width <= 0) return null;
            int sample = 1;
            while (width / sample > 480) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeFile(file.getPath(), opts);
        } catch (Exception | OutOfMemoryError e) {
            return null;
        }
    }

    @Override
    protected void onDestroy() {
        decoder.shutdownNow();
        for (Bitmap bmp : thumbs.values()) if (bmp != null && !bmp.isRecycled()) bmp.recycle();
        thumbs.clear();
        super.onDestroy();
    }
}
