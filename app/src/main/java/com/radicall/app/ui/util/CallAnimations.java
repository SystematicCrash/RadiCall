package com.radicall.app.ui.util;

import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared animations for the motional call background orbs and expanding pulse rings.
 */
public final class CallAnimations {

    private CallAnimations() {
    }

    /**
     * Starts infinite hardware-accelerated drift animations on the three ambient background orbs.
     */
    public static void startMotionalBackground(
            @NonNull View orbViolet,
            @NonNull View orbMagenta,
            @NonNull View orbCyan,
            @NonNull List<Animator> collector
    ) {
        float density = orbViolet.getResources().getDisplayMetrics().density;
        animateOrb(orbViolet, 55f * density, 40f * density, 1.08f, 0.94f, 14000L, false, collector);
        animateOrb(orbMagenta, -55f * density, 45f * density, 1.0f, 1.16f, 11000L, false, collector);
        animateOrb(orbCyan, 38f * density, -50f * density, 0.95f, 1.12f, 16000L, true, collector);
    }

    /**
     * Starts two staggered expanding pulse-ring animations around a caller avatar.
     */
    public static void startPulseRings(
            @NonNull View ring1,
            @NonNull View ring2,
            long durationMs,
            long staggerDelayMs,
            float maxScale,
            float startAlpha,
            @NonNull List<Animator> collector
    ) {
        startRingPulse(ring1, 0L, durationMs, maxScale, startAlpha, collector);
        startRingPulse(ring2, staggerDelayMs, durationMs, maxScale, startAlpha, collector);
    }

    /**
     * Cancels and clears all animators in {@code animators}.
     */
    public static void cancelAll(@NonNull List<Animator> animators) {
        for (var animator : animators) {
            animator.cancel();
        }
        animators.clear();
    }

    private static void animateOrb(
            @NonNull View orb,
            float deltaX,
            float deltaY,
            float scaleFrom,
            float scaleTo,
            long durationMs,
            boolean pulseAlpha,
            @NonNull List<Animator> collector
    ) {
        orb.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        var tx = ObjectAnimator.ofFloat(orb, View.TRANSLATION_X, -deltaX * 0.5f, deltaX);
        var ty = ObjectAnimator.ofFloat(orb, View.TRANSLATION_Y, -deltaY * 0.5f, deltaY);
        var sx = ObjectAnimator.ofFloat(orb, View.SCALE_X, scaleFrom, scaleTo);
        var sy = ObjectAnimator.ofFloat(orb, View.SCALE_Y, scaleFrom, scaleTo);

        var animators = new ArrayList<Animator>(List.of(tx, ty, sx, sy));
        if (pulseAlpha) {
            animators.add(ObjectAnimator.ofFloat(orb, View.ALPHA, 0.55f, 0.78f));
        }
        for (var anim : animators) {
            var objAnim = (ObjectAnimator) anim;
            objAnim.setRepeatCount(ValueAnimator.INFINITE);
            objAnim.setRepeatMode(ValueAnimator.REVERSE);
        }

        var set = new AnimatorSet();
        set.playTogether(animators);
        set.setDuration(durationMs);
        set.setInterpolator(new AccelerateDecelerateInterpolator());
        set.start();
        collector.add(set);
    }

    private static void startRingPulse(
            @NonNull View ring,
            long startDelayMs,
            long durationMs,
            float maxScale,
            float startAlpha,
            @NonNull List<Animator> collector
    ) {
        var sx = ObjectAnimator.ofFloat(ring, View.SCALE_X, 0.96f, maxScale);
        var sy = ObjectAnimator.ofFloat(ring, View.SCALE_Y, 0.96f, maxScale);
        var alpha = ObjectAnimator.ofFloat(ring, View.ALPHA, startAlpha, 0f);
        for (var anim : List.of(sx, sy, alpha)) {
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setRepeatMode(ValueAnimator.RESTART);
        }
        var set = new AnimatorSet();
        set.playTogether(sx, sy, alpha);
        set.setDuration(durationMs);
        set.setStartDelay(startDelayMs);
        set.setInterpolator(new FastOutSlowInInterpolator());
        set.start();
        collector.add(set);
    }
}
