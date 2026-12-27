package com.radicall.app.remote.webrtc;

import com.radicall.app.remote.dto.signaling.IceCandidate;
import com.radicall.app.remote.dto.signaling.SessionDescription;

import org.jetbrains.annotations.NotNull;
import org.webrtc.PeerConnection;
import org.webrtc.VideoTrack;

import java.util.UUID;

/**
 * Listener notified of WebRTC peer connection lifecycle, media tracks, and signaling events.
 */
public interface WebRtcListener {

    default void onOfferCreated(@NotNull SessionDescription offer) {
    }

    default void onAnswerCreated(@NotNull SessionDescription answer) {
    }

    default void onRemoteAnswerApplied(@NotNull UUID callId) {
    }

    default void onIceCandidateSent(@NotNull IceCandidate candidate) {
    }

    default void onIceConnectionStateChanged(@NotNull PeerConnection.IceConnectionState state) {
    }

    default void onConnectionStateChanged(@NotNull PeerConnection.PeerConnectionState state) {
    }

    default void onIceGatheringStateChanged(@NotNull PeerConnection.IceGatheringState state) {
    }

    default void onLocalVideoTrack(@NotNull VideoTrack videoTrack) {
    }

    default void onLocalVideoEnabledChanged(boolean enabled) {
    }

    default void onRemoteVideoTrack(@NotNull VideoTrack videoTrack) {
    }

    default void onRemoteVideoEnabledChanged(boolean enabled) {
    }

    default void onError(@NotNull String message) {
    }
}
