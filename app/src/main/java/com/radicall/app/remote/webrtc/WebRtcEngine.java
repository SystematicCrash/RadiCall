package com.radicall.app.remote.webrtc;

import android.content.Context;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.webrtc.DefaultVideoDecoderFactory;
import org.webrtc.DefaultVideoEncoderFactory;
import org.webrtc.EglBase;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.audio.JavaAudioDeviceModule;

import java.util.Objects;

/**
 * Owns one-time WebRTC {@link PeerConnectionFactory}, {@link JavaAudioDeviceModule}, and
 * {@link EglBase} initialization and disposal.
 */
final class WebRtcEngine {

    @Nullable
    private final Context applicationContext;
    private boolean initialized;
    @Nullable
    private EglBase eglBase;
    @Nullable
    private JavaAudioDeviceModule audioDeviceModule;
    @Nullable
    private PeerConnectionFactory peerConnectionFactory;

    WebRtcEngine(@Nullable Context applicationContext) {
        this.applicationContext = applicationContext;
    }

    WebRtcEngine(@NotNull PeerConnectionFactory peerConnectionFactory) {
        this.applicationContext = null;
        this.peerConnectionFactory = Objects.requireNonNull(
                peerConnectionFactory, "peerConnectionFactory must not be null"
        );
        this.initialized = true;
    }

    /** Initializes {@link PeerConnectionFactory}, audio device module, and {@link EglBase} once. */
    synchronized void initialize() {
        if (initialized) return;
        if (applicationContext == null) {
            throw new IllegalStateException("Context is not configured for WebRTC initialization");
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
        initialized = true;
    }

    /** Disposes the factory, audio device module, and EGL context. */
    synchronized void dispose() {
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
        initialized = false;
    }

    @Nullable
    Context applicationContext() {
        return applicationContext;
    }

    @Nullable
    synchronized EglBase.Context eglBaseContext() {
        return eglBase != null ? eglBase.getEglBaseContext() : null;
    }

    @NotNull
    synchronized PeerConnectionFactory requireFactory() {
        if (peerConnectionFactory == null) {
            throw new IllegalStateException("PeerConnectionFactory is not initialized");
        }
        return peerConnectionFactory;
    }
}
