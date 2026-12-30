package com.radicall.app.remote.webrtc;

import org.webrtc.DataChannel;
import org.webrtc.IceCandidateErrorEvent;
import org.webrtc.MediaStream;
import org.webrtc.PeerConnection;
import org.webrtc.RtpReceiver;
import org.webrtc.RtpTransceiver;
import org.webrtc.VideoTrack;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;

/**
 * {@link PeerConnection.Observer} that forwards gathered ICE candidates via {@link IceNegotiator}
 * and dispatches connection/ICE lifecycle callbacks to registered {@link WebRtcListener}s.
 */
@RequiredArgsConstructor
final class PeerConnectionObserver implements PeerConnection.Observer {

    @NonNull
    private final UUID callId;
    @NonNull
    private final IceNegotiator iceNegotiator;
    @NonNull
    private final List<WebRtcListener> listeners;
    @NonNull
    private final Consumer<DataChannel> onDataChannel;

    @Override
    public void onSignalingChange(PeerConnection.SignalingState signalingState) {
    }

    @Override
    public void onIceConnectionChange(PeerConnection.IceConnectionState iceConnectionState) {
        if (iceConnectionState == null) return;
        listeners.forEach(listener -> listener.onIceConnectionStateChanged(iceConnectionState));
    }

    @Override
    public void onConnectionChange(PeerConnection.PeerConnectionState newState) {
        if (newState == null) return;
        listeners.forEach(listener -> listener.onConnectionStateChanged(newState));
    }

    @Override
    public void onIceConnectionReceivingChange(boolean receiving) {
    }

    @Override
    public void onIceGatheringChange(PeerConnection.IceGatheringState iceGatheringState) {
        if (iceGatheringState == null) return;
        listeners.forEach(listener -> listener.onIceGatheringStateChanged(iceGatheringState));
    }

    @Override
    public void onIceCandidate(org.webrtc.IceCandidate candidate) {
        if (candidate == null) return;
        iceNegotiator.onLocalIceCandidate(callId, candidate);
    }

    @Override
    public void onIceCandidateError(IceCandidateErrorEvent event) {
        if (event == null) return;
        var url = event.url != null && !event.url.isBlank() ? " for " + event.url : "";
        var message = "ICE candidate gathering error (" + event.errorCode + ")" + url + ": " + event.errorText;
        listeners.forEach(listener -> listener.onError(message));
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
        if (dataChannel == null) return;
        onDataChannel.accept(dataChannel);
    }

    @Override
    public void onRenegotiationNeeded() {
    }

    @Override
    public void onAddTrack(RtpReceiver rtpReceiver, MediaStream[] mediaStreams) {
    }

    @Override
    public void onTrack(RtpTransceiver transceiver) {
        if (transceiver == null || transceiver.getReceiver() == null) return;
        var track = transceiver.getReceiver().track();
        if (track instanceof VideoTrack videoTrack) {
            listeners.forEach(listener -> listener.onRemoteVideoTrack(videoTrack));
        }
    }
}
