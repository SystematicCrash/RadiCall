package com.chemicall.app.remote.webrtc;

import org.jetbrains.annotations.NotNull;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;

/**
 * Convenience {@link SdpObserver} interface with default no-op callbacks.
 */
interface SdpObserverAdapter extends SdpObserver {

    @Override
    default void onCreateSuccess(@NotNull SessionDescription sessionDescription) {
    }

    @Override
    default void onSetSuccess() {
    }

    @Override
    default void onCreateFailure(@NotNull String error) {
    }

    @Override
    default void onSetFailure(@NotNull String error) {
    }
}
