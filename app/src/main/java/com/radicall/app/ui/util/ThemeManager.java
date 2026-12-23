package com.radicall.app.ui.util;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StyleRes;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

import com.google.android.material.color.MaterialColors;
import com.radicall.app.R;
import com.radicall.app.data.local.preferences.UserPreferences;

/**
 * Resolves and applies persisted theme palettes, DayNight appearance modes, and smooth
 * crossfade transitions across activity recreations.
 */
public final class ThemeManager {

    private static final long CROSSFADE_DURATION_MS = 380L;

    @Nullable
    private static Bitmap pendingTransitionBitmap;

    private ThemeManager() {
    }

    /**
     * Applies the saved theme style to {@code activity} before {@code super.onCreate}.
     */
    public static void applySavedTheme(@NonNull Activity activity, @NonNull UserPreferences preferences) {
        activity.setTheme(resolveThemeStyle(
                preferences.getThemePalette(), preferences.getAppearanceMode()
        ));
    }

    /**
     * Applies the DayNight mode corresponding to {@code mode} ({@code light}, {@code dark}, or {@code system}).
     */
    public static void applyAppearanceMode(@NonNull String mode) {
        int appCompatMode = switch (mode) {
            case UserPreferences.MODE_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO;
            case UserPreferences.MODE_DARK -> AppCompatDelegate.MODE_NIGHT_YES;
            default -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        };
        AppCompatDelegate.setDefaultNightMode(appCompatMode);
    }

    /**
     * Captures a snapshot of {@code activity}'s window and disables window animations so the
     * recreated activity can smoothly crossfade from the old colors to the new ones without
     * hiding the screen.
     */
    public static void prepareThemeTransition(@NonNull Activity activity) {
        clearPendingTransition();
        var decorView = activity.getWindow().getDecorView();
        int width = decorView.getWidth();
        int height = decorView.getHeight();
        if (width <= 0 || height <= 0) return;

        var bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        var canvas = new Canvas(bitmap);
        decorView.draw(canvas);
        pendingTransitionBitmap = bitmap;
        activity.getWindow().setWindowAnimations(0);
    }

    /**
     * If a theme-transition snapshot is pending, overlays it on {@code activity}'s decor view
     * and fades it out smoothly so colors morph in place.
     */
    public static void playPendingTransition(@NonNull Activity activity) {
        var bitmap = pendingTransitionBitmap;
        pendingTransitionBitmap = null;
        if (bitmap == null || bitmap.isRecycled()) return;

        var decorView = (ViewGroup) activity.getWindow().getDecorView();
        activity.getWindow().setBackgroundDrawable(
                new BitmapDrawable(activity.getResources(), bitmap)
        );
        var overlay = createTransitionOverlay(activity, bitmap);
        decorView.addView(overlay);

        overlay.post(() -> overlay.animate()
                .alpha(0f)
                .setDuration(CROSSFADE_DURATION_MS)
                .setInterpolator(new FastOutSlowInInterpolator())
                .withEndAction(() -> finishTransition(activity, decorView, overlay, bitmap))
                .start());
    }

    private static ImageView createTransitionOverlay(@NonNull Activity activity, @NonNull Bitmap bitmap) {
        var overlay = new ImageView(activity);
        overlay.setImageBitmap(bitmap);
        overlay.setScaleType(ImageView.ScaleType.FIT_XY);
        overlay.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        return overlay;
    }

    private static void finishTransition(
            @NonNull Activity activity,
            @NonNull ViewGroup decorView,
            @NonNull ImageView overlay,
            @NonNull Bitmap bitmap
    ) {
        int bgColor = MaterialColors.getColor(decorView, android.R.attr.colorBackground, 0);
        activity.getWindow().setBackgroundDrawable(new ColorDrawable(bgColor));
        decorView.removeView(overlay);
        if (!bitmap.isRecycled()) bitmap.recycle();
    }

    /**
     * Clears any unconsumed transition snapshot (for example when a mode change did not trigger
     * activity recreation).
     */
    public static void clearPendingTransition() {
        if (pendingTransitionBitmap != null) {
            if (!pendingTransitionBitmap.isRecycled()) pendingTransitionBitmap.recycle();
            pendingTransitionBitmap = null;
        }
    }

    @StyleRes
    public static int resolveThemeStyle(@NonNull String palette, @NonNull String mode) {
        return switch (mode) {
            case UserPreferences.MODE_LIGHT -> resolveLightStyle(palette);
            case UserPreferences.MODE_DARK -> resolveDarkStyle(palette);
            default -> resolveSystemStyle(palette);
        };
    }

    @StyleRes
    private static int resolveLightStyle(@NonNull String palette) {
        return switch (palette) {
            case UserPreferences.THEME_OCEAN -> R.style.Theme_RadiCall_OceanSignal_Light;
            case UserPreferences.THEME_ORCHID -> R.style.Theme_RadiCall_SoftOrchid_Light;
            default -> R.style.Theme_RadiCall_NordicCobalt_Light;
        };
    }

    @StyleRes
    private static int resolveDarkStyle(@NonNull String palette) {
        return switch (palette) {
            case UserPreferences.THEME_OCEAN -> R.style.Theme_RadiCall_OceanSignal_Dark;
            case UserPreferences.THEME_ORCHID -> R.style.Theme_RadiCall_SoftOrchid_Dark;
            default -> R.style.Theme_RadiCall_NordicCobalt_Dark;
        };
    }

    @StyleRes
    private static int resolveSystemStyle(@NonNull String palette) {
        return switch (palette) {
            case UserPreferences.THEME_OCEAN -> R.style.Theme_RadiCall_OceanSignal;
            case UserPreferences.THEME_ORCHID -> R.style.Theme_RadiCall_SoftOrchid;
            default -> R.style.Theme_RadiCall_NordicCobalt;
        };
    }
}
