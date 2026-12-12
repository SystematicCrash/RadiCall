package com.smokemeet.app.remote.webrtc;

import org.jetbrains.annotations.NotNull;
import org.webrtc.IceCandidate;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;

import java.util.Objects;

/**
 * Production {@link RtcPeerConnection} delegating to GetStream's {@link PeerConnection}.
 */
final class NativeRtcPeerConnection implements RtcPeerConnection {

    private final PeerConnection delegate;

    NativeRtcPeerConnection(@NotNull PeerConnection delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate must not be null");
    }

    @Override
    public void createOffer(@NotNull SdpObserver observer, @NotNull MediaConstraints constraints) {
        delegate.createOffer(observer, constraints);
    }

    @Override
    public void createAnswer(@NotNull SdpObserver observer, @NotNull MediaConstraints constraints) {
        delegate.createAnswer(observer, constraints);
    }

    @Override
    public void setLocalDescription(
            @NotNull SdpObserver observer, @NotNull SessionDescription sessionDescription
    ) {
        delegate.setLocalDescription(observer, sessionDescription);
    }

    @Override
    public void setRemoteDescription(
            @NotNull SdpObserver observer, @NotNull SessionDescription sessionDescription
    ) {
        delegate.setRemoteDescription(observer, sessionDescription);
    }

    @Override
    public boolean addIceCandidate(@NotNull IceCandidate candidate) {
        return delegate.addIceCandidate(candidate);
    }

    @Override
    public void close() {
        delegate.close();
    }

    @Override
    public void dispose() {
        delegate.dispose();
    }
}
