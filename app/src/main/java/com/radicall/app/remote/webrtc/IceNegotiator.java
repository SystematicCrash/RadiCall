package com.radicall.app.remote.webrtc;

import com.radicall.app.remote.dto.signaling.IceCandidate;
import com.radicall.app.remote.socketio.SocketIoClient;
import com.radicall.app.remote.socketio.SocketIoEvent;

import org.jetbrains.annotations.NotNull;
import org.webrtc.PeerConnection;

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
    private final List<WebRtcListener> listeners;
    private final List<org.webrtc.IceCandidate> pendingRemoteCandidates = new ArrayList<>();
    private boolean readyForRemoteCandidates;

    void onLocalIceCandidate(@NotNull UUID callId, @NotNull org.webrtc.IceCandidate candidate) {
        var dto = new IceCandidate(callId, candidate.sdp, candidate.sdpMid, candidate.sdpMLineIndex);
        socketClient.emit(SocketIoEvent.ICE_CANDIDATE, dto);
        listeners.forEach(listener -> listener.onIceCandidateSent(dto));
    }

    synchronized boolean addRemoteIceCandidate(
            @NotNull PeerConnection peerConnection,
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

    /** Marks remote SDP as applied and forwards all buffered early ICE candidates to {@code peerConnection}. */
    synchronized void flushPendingCandidates(@NotNull PeerConnection peerConnection) {
        readyForRemoteCandidates = true;
        pendingRemoteCandidates.forEach(peerConnection::addIceCandidate);
        pendingRemoteCandidates.clear();
    }

    synchronized void reset() {
        readyForRemoteCandidates = false;
        pendingRemoteCandidates.clear();
    }
}
