package com.smokemeet.app.remote.webrtc;

import org.jetbrains.annotations.NotNull;
import org.webrtc.DataChannel;
import org.webrtc.IceCandidateErrorEvent;
import org.webrtc.MediaStream;
import org.webrtc.PeerConnection;
import org.webrtc.RtpReceiver;
import org.webrtc.RtpTransceiver;
import org.webrtc.VideoTrack;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * {@link PeerConnection.Observer} that forwards gathered ICE candidates via {@link IceNegotiator}
 * and dispatches connection/ICE lifecycle callbacks to registered {@link WebRtcClient.Listener}s.
 */
final class PeerConnectionObserver implements PeerConnection.Observer {

    private final UUID callId;
    private final IceNegotiator iceNegotiator;
    private final List<WebRtcClient.Listener> listeners;

    PeerConnectionObserver(
            @NotNull UUID callId,
            @NotNull IceNegotiator iceNegotiator,
            @NotNull List<WebRtcClient.Listener> listeners
    ) {
        this.callId = Objects.requireNonNull(callId, "callId must not be null");
        this.iceNegotiator = Objects.requireNonNull(iceNegotiator, "iceNegotiator must not be null");
        this.listeners = Objects.requireNonNull(listeners, "listeners must not be null");
    }

    @Override
    public void onSignalingChange(PeerConnection.SignalingState signalingState) {
    }

    @Override
    public void onIceConnectionChange(PeerConnection.IceConnectionState iceConnectionState) {
        if (iceConnectionState == null) {
            return;
        }
        for (var listener : listeners) {
            listener.onIceConnectionStateChanged(iceConnectionState);
        }
    }

    @Override
    public void onConnectionChange(PeerConnection.PeerConnectionState newState) {
        if (newState == null) {
            return;
        }
        for (var listener : listeners) {
            listener.onConnectionStateChanged(newState);
        }
    }

    @Override
    public void onIceConnectionReceivingChange(boolean receiving) {
    }

    @Override
    public void onIceGatheringChange(PeerConnection.IceGatheringState iceGatheringState) {
        if (iceGatheringState == null) {
            return;
        }
        for (var listener : listeners) {
            listener.onIceGatheringStateChanged(iceGatheringState);
        }
    }

    @Override
    public void onIceCandidate(org.webrtc.IceCandidate candidate) {
        if (candidate == null) {
            return;
        }
        iceNegotiator.onLocalIceCandidate(callId, candidate);
    }

    @Override
    public void onIceCandidateError(IceCandidateErrorEvent event) {
        if (event == null) {
            return;
        }
        var message = "ICE candidate gathering error (" + event.errorCode + "): " + event.errorText;
        for (var listener : listeners) {
            listener.onError(message);
        }
    }

    @Override
    public void onIceCandidatesRemoved(org.webrtc.IceCandidate[] iceCandidates) {
    }

    @Override
    public void onAddStream(MediaStream mediaStream) {
    }

    @Override
    public void onRemoveStream(MediaStream mediaStream) {
    }

    @Override
    public void onDataChannel(DataChannel dataChannel) {
    }

    @Override
    public void onRenegotiationNeeded() {
    }

    @Override
    public void onAddTrack(RtpReceiver rtpReceiver, MediaStream[] mediaStreams) {
    }

    @Override
    public void onTrack(RtpTransceiver transceiver) {
        if (transceiver == null || transceiver.getReceiver() == null) {
            return;
        }
        var track = transceiver.getReceiver().track();
        if (track instanceof VideoTrack videoTrack) {
            for (var listener : listeners) {
                listener.onRemoteVideoTrack(videoTrack);
            }
        }
    }
}
