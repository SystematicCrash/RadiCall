package com.smokemeet.app.remote.webrtc;

import org.jetbrains.annotations.NotNull;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;

/**
 * Convenience {@link SdpObserver} adapter with default no-op callbacks.
 */
class SdpObserverAdapter implements SdpObserver {

    @Override
    public void onCreateSuccess(@NotNull SessionDescription sessionDescription) {
    }

    @Override
    public void onSetSuccess() {
    }

    @Override
    public void onCreateFailure(@NotNull String error) {
    }

    @Override
    public void onSetFailure(@NotNull String error) {
    }
}
