package com.smokemeet.app.remote.webrtc;

import com.smokemeet.app.remote.dto.signaling.IceCandidate;
import com.smokemeet.app.remote.socketio.SocketIoClient;
import com.smokemeet.app.remote.socketio.SocketIoEvent;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * Handles WebRTC ICE candidate signaling, buffering early remote candidates received before
 * {@code setRemoteDescription} completes and flushing them once the remote SDP is applied.
 */
@RequiredArgsConstructor
final class IceNegotiator {

    @NonNull
    private final SocketIoClient socketClient;
    @NonNull
    private final List<WebRtcClient.Listener> listeners;
    private final List<org.webrtc.IceCandidate> pendingRemoteCandidates = new ArrayList<>();
    private boolean readyForRemoteCandidates;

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
