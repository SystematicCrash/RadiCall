package com.radicall.app.ui;

import android.os.Bundle;

import androidx.annotation.NonNull;

/**
 * Host contract allowing call fragments to present, minimize, maximize, and dismiss the
 * floating {@link androidx.constraintlayout.motion.widget.MotionLayout} call overlay.
 */
public interface CallOverlayHost {

    void showOutgoingCall(@NonNull Bundle args);

    void minimizeCall();

    void maximizeCall();

    void closeCallOverlay();

    boolean isCallMinimized();
}
