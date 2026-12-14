package com.smokemeet.app.remote.webrtc;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * Manages the active local WebRTC audio/video capture session and media controls.
 */
final class WebRtcMediaManager {

    private final List<WebRtcClient.Listener> listeners;
    @Nullable
    private LocalMediaSession activeSession;

    WebRtcMediaManager(@NotNull List<WebRtcClient.Listener> listeners) {
        this.listeners = Objects.requireNonNull(listeners, "listeners must not be null");
    }

    synchronized void startMedia(
            @NotNull WebRtcBackend backend,
            @NotNull RtcPeerConnection peerConnection,
            @NotNull WebRtcConfig config
    ) {
        stopMedia();
        var session = backend.startLocalMedia(
                peerConnection, config.isReceiveAudio(), config.isReceiveVideo()
        );
        if (session == null) {
            return;
        }
        activeSession = session;
        var localVideo = session.localVideoTrack();
        if (localVideo != null) {
            for (var listener : listeners) {
                listener.onLocalVideoTrack(localVideo);
            }
        }
    }

    synchronized void setMicrophoneEnabled(boolean enabled) {
        if (activeSession != null) {
            activeSession.setAudioEnabled(enabled);
        }
    }

    synchronized void setCameraEnabled(boolean enabled) {
        if (activeSession != null) {
            activeSession.setVideoEnabled(enabled);
        }
    }

    synchronized void switchCamera() {
        if (activeSession != null) {
            activeSession.switchCamera();
        }
    }

    synchronized void stopMedia() {
        if (activeSession != null) {
            activeSession.dispose();
            activeSession = null;
        }
    }
}
