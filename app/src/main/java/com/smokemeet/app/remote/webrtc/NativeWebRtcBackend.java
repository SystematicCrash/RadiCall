package com.smokemeet.app.remote.webrtc;

import android.content.Context;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.webrtc.DefaultVideoDecoderFactory;
import org.webrtc.DefaultVideoEncoderFactory;
import org.webrtc.EglBase;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.audio.JavaAudioDeviceModule;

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
    private JavaAudioDeviceModule audioDeviceModule;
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
        audioDeviceModule = JavaAudioDeviceModule.builder(applicationContext)
                .setUseHardwareAcousticEchoCanceler(
                        JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported()
                )
                .setUseHardwareNoiseSuppressor(
                        JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported()
                )
                .createAudioDeviceModule();
        peerConnectionFactory = PeerConnectionFactory.builder()
                .setAudioDeviceModule(audioDeviceModule)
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
    @NotNull
    public LocalMediaSession startLocalMedia(
            @NotNull RtcPeerConnection peerConnection,
            boolean enableAudio,
            boolean enableVideo
    ) {
        if (peerConnectionFactory == null || eglBase == null) {
            throw new IllegalStateException("WebRtcBackend is not initialized");
        }
        return NativeLocalMediaSession.create(
                applicationContext,
                peerConnectionFactory,
                eglBase.getEglBaseContext(),
                peerConnection,
                enableAudio,
                enableVideo
        );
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
        if (audioDeviceModule != null) {
            audioDeviceModule.release();
            audioDeviceModule = null;
        }
        if (eglBase != null) {
            eglBase.release();
            eglBase = null;
        }
    }
}
