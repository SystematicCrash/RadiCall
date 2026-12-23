package com.radicall.app.ui;

import android.os.Bundle;

import androidx.annotation.NonNull;

/**
 * Host contract allowing call fragments to present, minimize, maximize, and dismiss the
 * floating {@link androidx.constraintlayout.motion.widget.MotionLayout} call overlay.
 */
public interface CallOverlayHost {

    /** Displays the outgoing call overlay with the provided peer or active call arguments. */
    void showOutgoingCall(@NonNull Bundle args);

    /** Animates the call overlay into its minimized floating picture-in-picture card. */
    void minimizeCall();

    /** Expands the minimized call overlay back to full screen. */
    void maximizeCall();

    /** Plays the exit animation and removes the call overlay fragment. */
    void closeCallOverlay();

    /** Returns {@code true} if the call overlay is currently minimized. */
    boolean isCallMinimized();
}
