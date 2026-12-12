package com.smokemeet.app.remote.webrtc;

import com.smokemeet.app.remote.dto.signaling.IceCandidate;
import com.smokemeet.app.remote.socketio.SocketIoClient;
import com.smokemeet.app.remote.socketio.SocketIoEvent;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Handles WebRTC ICE candidate signaling, buffering early remote candidates received before
 * {@code setRemoteDescription} completes and flushing them once the remote SDP is applied.
 */
final class IceNegotiator {

    private final SocketIoClient socketClient;
    private final List<WebRtcClient.Listener> listeners;
    private final List<org.webrtc.IceCandidate> pendingRemoteCandidates = new ArrayList<>();
    private boolean readyForRemoteCandidates;

    IceNegotiator(
            @NotNull SocketIoClient socketClient,
            @NotNull List<WebRtcClient.Listener> listeners
    ) {
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        this.listeners = Objects.requireNonNull(listeners, "listeners must not be null");
    }

    void onLocalIceCandidate(@NotNull UUID callId, @NotNull org.webrtc.IceCandidate candidate) {
        var dto = new IceCandidate(callId, candidate.sdp, candidate.sdpMid, candidate.sdpMLineIndex);
        socketClient.emit(SocketIoEvent.ICE_CANDIDATE, dto);
        for (var listener : listeners) {
            listener.onIceCandidateSent(dto);
        }
    }

    synchronized boolean addRemoteIceCandidate(
            @NotNull RtcPeerConnection peerConnection,
            @NotNull IceCandidate candidate
    ) {
        var webrtcCandidate = new org.webrtc.IceCandidate(
                candidate.sdpMid(), candidate.sdpMLineIndex(), candidate.candidate()
        );
        if (!readyForRemoteCandidates) {
            pendingRemoteCandidates.add(webrtcCandidate);
            return true;
        }
        return peerConnection.addIceCandidate(webrtcCandidate);
    }

    synchronized void flushPendingCandidates(@NotNull RtcPeerConnection peerConnection) {
        readyForRemoteCandidates = true;
        for (var candidate : pendingRemoteCandidates) {
            peerConnection.addIceCandidate(candidate);
        }
        pendingRemoteCandidates.clear();
    }

    synchronized void reset() {
        readyForRemoteCandidates = false;
        pendingRemoteCandidates.clear();
    }
}
