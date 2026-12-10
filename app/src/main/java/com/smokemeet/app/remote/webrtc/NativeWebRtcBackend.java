package com.smokemeet.app.remote.webrtc;

import android.content.Context;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.webrtc.DefaultVideoDecoderFactory;
import org.webrtc.DefaultVideoEncoderFactory;
import org.webrtc.EglBase;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;

import java.util.List;
import java.util.Objects;

/**
 * Production {@link WebRtcBackend} backed by GetStream's {@link PeerConnectionFactory} and
 * {@link EglBase}.
 */
final class NativeWebRtcBackend implements WebRtcBackend {

    private final Context applicationContext;
    @Nullable
    private EglBase eglBase;
    @Nullable
    private PeerConnectionFactory peerConnectionFactory;

    NativeWebRtcBackend(@NotNull Context context) {
        this.applicationContext = Objects.requireNonNull(context, "context must not be null")
                .getApplicationContext();
    }

    @Override
    public void initialize() {
        if (peerConnectionFactory != null) {
            return;
        }
        var options = PeerConnectionFactory.InitializationOptions.builder(applicationContext)
                .createInitializationOptions();
        PeerConnectionFactory.initialize(options);

        eglBase = EglBase.create();
        var eglContext = eglBase.getEglBaseContext();
        peerConnectionFactory = PeerConnectionFactory.builder()
                .setVideoEncoderFactory(new DefaultVideoEncoderFactory(eglContext, true, true))
                .setVideoDecoderFactory(new DefaultVideoDecoderFactory(eglContext))
                .createPeerConnectionFactory();
    }

    @Override
    @Nullable
    public RtcPeerConnection createPeerConnection(
            @NotNull List<PeerConnection.IceServer> iceServers,
            @NotNull PeerConnection.Observer observer
    ) {
        if (peerConnectionFactory == null) {
            throw new IllegalStateException("WebRtcBackend is not initialized");
        }
        var rtcConfig = WebRtcConfig.createRtcConfiguration(iceServers);
        var peerConnection = peerConnectionFactory.createPeerConnection(rtcConfig, observer);
        return peerConnection != null ? new NativeRtcPeerConnection(peerConnection) : null;
    }

    @Override
    @Nullable
    public EglBase.Context eglBaseContext() {
        return eglBase != null ? eglBase.getEglBaseContext() : null;
    }

    @Override
    public void dispose() {
        if (peerConnectionFactory != null) {
            peerConnectionFactory.dispose();
            peerConnectionFactory = null;
        }
        if (eglBase != null) {
            eglBase.release();
            eglBase = null;
        }
    }

    private static final class NativeRtcPeerConnection implements RtcPeerConnection {

        private final PeerConnection delegate;

        private NativeRtcPeerConnection(@NotNull PeerConnection delegate) {
            this.delegate = delegate;
        }

        @Override
        public void createOffer(@NotNull SdpObserver observer, @NotNull MediaConstraints constraints) {
            delegate.createOffer(observer, constraints);
        }

        @Override
        public void setLocalDescription(
                @NotNull SdpObserver observer, @NotNull SessionDescription sessionDescription
        ) {
            delegate.setLocalDescription(observer, sessionDescription);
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
}
