package com.radicall.app.ui.util;

import android.view.View;

import androidx.annotation.NonNull;

/**
 * Shared UI view animation helpers.
 */
public final class ViewUtils {

    private static final long FADE_IN_DURATION_MS = 200L;
    private static final long FADE_OUT_DURATION_MS = 150L;

    private ViewUtils() {
    }

    /**
     * Smoothly fades {@code view} between {@link View#VISIBLE} and {@link View#INVISIBLE}.
     */
    public static void setStatusVisible(@NonNull View view, boolean visible) {
        view.animate().cancel();
        if (visible) {
            if (view.getVisibility() != View.VISIBLE) {
                view.setAlpha(0f);
                view.setVisibility(View.VISIBLE);
            }
            view.animate().alpha(1f).setDuration(FADE_IN_DURATION_MS).start();
        } else if (view.getVisibility() == View.VISIBLE) {
            view.animate()
                    .alpha(0f)
                    .setDuration(FADE_OUT_DURATION_MS)
                    .withEndAction(() -> view.setVisibility(View.INVISIBLE))
                    .start();
        }
    }
}
