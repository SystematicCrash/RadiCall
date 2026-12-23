package com.radicall.app.ui.util;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.RecyclerView;

/**
 * Smooth {@link RecyclerView.ItemAnimator} combining subtle fade, vertical slide, and scale
 * transitions for added and removed list items.
 */
public class SmoothItemAnimator extends DefaultItemAnimator {

    private static final float SLIDE_OFFSET_DP = 16f;
    private static final float INITIAL_SCALE = 0.96f;
    private static final FastOutSlowInInterpolator INTERPOLATOR = new FastOutSlowInInterpolator();

    /** Configures animation durations and disables change crossfade animations. */
    public SmoothItemAnimator() {
        setAddDuration(280L);
        setRemoveDuration(220L);
        setMoveDuration(260L);
        setChangeDuration(220L);
        setSupportsChangeAnimations(false);
    }

    /** Fades, slides up, and scales in newly inserted items. */
    @Override
    public boolean animateAdd(@NonNull RecyclerView.ViewHolder holder) {
        var view = holder.itemView;
        float offsetPx = SLIDE_OFFSET_DP * view.getResources().getDisplayMetrics().density;
        view.setAlpha(0f);
        view.setTranslationY(offsetPx);
        view.setScaleX(INITIAL_SCALE);
        view.setScaleY(INITIAL_SCALE);

        dispatchAddStarting(holder);
        view.animate()
                .alpha(1f)
                .translationY(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(getAddDuration())
                .setInterpolator(INTERPOLATOR)
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(@NonNull Animator animation) {
                        view.animate().setListener(null);
                        resetView(view);
                        dispatchAddFinished(holder);
                    }

                    @Override
                    public void onAnimationCancel(@NonNull Animator animation) {
                        resetView(view);
                    }
                })
                .start();
        return false;
    }

    /** Fades, slides up slightly, and scales down removed items. */
    @Override
    public boolean animateRemove(@NonNull RecyclerView.ViewHolder holder) {
        var view = holder.itemView;
        float offsetPx = SLIDE_OFFSET_DP * view.getResources().getDisplayMetrics().density;

        dispatchRemoveStarting(holder);
        view.animate()
                .alpha(0f)
                .translationY(-offsetPx * 0.5f)
                .scaleX(INITIAL_SCALE)
                .scaleY(INITIAL_SCALE)
                .setDuration(getRemoveDuration())
                .setInterpolator(INTERPOLATOR)
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(@NonNull Animator animation) {
                        view.animate().setListener(null);
                        resetView(view);
                        dispatchRemoveFinished(holder);
                    }

                    @Override
                    public void onAnimationCancel(@NonNull Animator animation) {
                        resetView(view);
                    }
                })
                .start();
        return false;
    }

    /** Restores alpha, translation, and scale properties to their defaults. */
    private static void resetView(@NonNull View view) {
        view.setAlpha(1f);
        view.setTranslationY(0f);
        view.setScaleX(1f);
        view.setScaleY(1f);
    }
}
