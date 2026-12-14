package com.smokemeet.app.remote.webrtc;

import org.jetbrains.annotations.NotNull;
import org.webrtc.IceCandidate;
import org.webrtc.MediaConstraints;
import org.webrtc.MediaStreamTrack;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;

import java.util.List;

/**
 * Internal abstraction over a native WebRTC peer connection to enable JVM unit testing of
 * {@link WebRtcClient}.
 */
interface RtcPeerConnection {

    void addTrack(@NotNull MediaStreamTrack track, @NotNull List<String> streamIds);

    void createOffer(@NotNull SdpObserver observer, @NotNull MediaConstraints constraints);

    void createAnswer(@NotNull SdpObserver observer, @NotNull MediaConstraints constraints);

    void setLocalDescription(@NotNull SdpObserver observer, @NotNull SessionDescription sessionDescription);

    void setRemoteDescription(@NotNull SdpObserver observer, @NotNull SessionDescription sessionDescription);

    boolean addIceCandidate(@NotNull IceCandidate candidate);

    void close();

    void dispose();
}
