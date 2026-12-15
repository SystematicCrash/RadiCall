package com.smokemeet.app.remote.webrtc;

import org.jetbrains.annotations.NotNull;
import org.webrtc.IceCandidate;
import org.webrtc.MediaConstraints;
import org.webrtc.MediaStreamTrack;
import org.webrtc.PeerConnection;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;

import java.util.List;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * Production {@link RtcPeerConnection} delegating to GetStream's {@link PeerConnection}.
 */
@RequiredArgsConstructor
final class NativeRtcPeerConnection implements RtcPeerConnection {

    @NonNull
    private final PeerConnection delegate;

    @Override
    public void addTrack(@NotNull MediaStreamTrack track, @NotNull List<String> streamIds) {
        delegate.addTrack(track, streamIds);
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
