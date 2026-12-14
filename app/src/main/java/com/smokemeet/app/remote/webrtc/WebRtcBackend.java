package com.smokemeet.app.remote.webrtc;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.webrtc.EglBase;
import org.webrtc.PeerConnection;

import java.util.List;

/**
 * Internal abstraction over native WebRTC factory and EGL lifecycle to enable JVM unit testing of
 * {@link WebRtcClient}.
 */
interface WebRtcBackend {

    void initialize();

    @Nullable
    RtcPeerConnection createPeerConnection(
            @NotNull List<PeerConnection.IceServer> iceServers,
            @NotNull PeerConnection.Observer observer
    );

    @Nullable
    LocalMediaSession startLocalMedia(
            @NotNull RtcPeerConnection peerConnection,
            boolean enableAudio,
            boolean enableVideo
    );

    @Nullable
    EglBase.Context eglBaseContext();

    void dispose();
}
