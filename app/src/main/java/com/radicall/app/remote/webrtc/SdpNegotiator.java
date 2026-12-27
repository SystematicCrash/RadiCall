package com.radicall.app.remote.webrtc;

import com.radicall.app.remote.dto.signaling.SessionDescription;
import com.radicall.app.remote.socketio.SocketIoClient;
import com.radicall.app.remote.socketio.SocketIoEvent;

import org.jetbrains.annotations.NotNull;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;

import java.util.List;
import java.util.UUID;

import lombok.NonNull;
import lombok.RequiredArgsConstructor;
/**
 * Handles WebRTC SDP offer/answer creation, local/remote description application, and
 * {@link SocketIoEvent#OFFER} / {@link SocketIoEvent#ANSWER} signaling over {@link SocketIoClient}.
 */
@RequiredArgsConstructor
final class SdpNegotiator {

    @NonNull
    private final SocketIoClient socketClient;
    @NonNull
    private final IceNegotiator iceNegotiator;
    @NonNull
    private final List<WebRtcListener> listeners;

    /** Creates an SDP offer, sets it as the local description, and emits {@link SocketIoEvent#OFFER}. */
    void createOffer(
            @NotNull PeerConnection peerConnection,
            @NotNull UUID callId,
            @NotNull MediaConstraints constraints
    ) {
        peerConnection.createOffer(new SdpObserverAdapter() {
            @Override
            public void onCreateSuccess(@NotNull org.webrtc.SessionDescription offerSdp) {
                setLocalDescriptionAndEmit(
                        peerConnection, callId, offerSdp, SocketIoEvent.OFFER, "offer", true
                );
            }

            @Override
            public void onCreateFailure(@NotNull String error) {
                notifyError("Failed to create SDP offer: " + error);
            }
        }, constraints);
    }

    /** Applies {@code offerSdp} as the remote description, flushes buffered ICE candidates, and creates an SDP answer. */
    void handleRemoteOffer(
            @NotNull PeerConnection peerConnection,
            @NotNull UUID callId,
            @NotNull String offerSdp,
            @NotNull MediaConstraints constraints
    ) {
        var remoteOffer = new org.webrtc.SessionDescription(
                org.webrtc.SessionDescription.Type.OFFER, offerSdp
        );
        peerConnection.setRemoteDescription(new SdpObserverAdapter() {
            @Override
            public void onSetSuccess() {
                iceNegotiator.flushPendingCandidates(peerConnection);
                createAnswer(peerConnection, callId, constraints);
            }

            @Override
            public void onSetFailure(@NotNull String error) {
                notifyError("Failed to set remote SDP offer: " + error);
            }
        }, remoteOffer);
    }

    /** Applies {@code answerSdp} as the remote description, flushes buffered ICE candidates, and notifies listeners. */
    void handleRemoteAnswer(
            @NotNull PeerConnection peerConnection,
            @NotNull UUID callId,
            @NotNull String answerSdp
    ) {
        var remoteAnswer = new org.webrtc.SessionDescription(
                org.webrtc.SessionDescription.Type.ANSWER, answerSdp
        );
        peerConnection.setRemoteDescription(new SdpObserverAdapter() {
            @Override
            public void onSetSuccess() {
                iceNegotiator.flushPendingCandidates(peerConnection);
                listeners.forEach(listener -> listener.onRemoteAnswerApplied(callId));
            }

            @Override
            public void onSetFailure(@NotNull String error) {
                notifyError("Failed to set remote SDP answer: " + error);
            }
        }, remoteAnswer);
    }

    /** Creates an SDP answer for an already applied remote offer, sets it locally, and emits {@link SocketIoEvent#ANSWER}. */
    private void createAnswer(
            @NotNull PeerConnection peerConnection,
            @NotNull UUID callId,
            @NotNull MediaConstraints constraints
    ) {
        peerConnection.createAnswer(new SdpObserverAdapter() {
            @Override
            public void onCreateSuccess(@NotNull org.webrtc.SessionDescription answerSdp) {
                setLocalDescriptionAndEmit(
                        peerConnection, callId, answerSdp, SocketIoEvent.ANSWER, "answer", false
                );
            }

            @Override
            public void onCreateFailure(@NotNull String error) {
                notifyError("Failed to create SDP answer: " + error);
            }
        }, constraints);
    }

    /** Sets {@code localSdp} as the local description, emits it over {@link SocketIoClient}, and notifies listeners. */
    private void setLocalDescriptionAndEmit(
            @NotNull PeerConnection peerConnection,
            @NotNull UUID callId,
            @NotNull org.webrtc.SessionDescription localSdp,
            @NotNull SocketIoEvent event,
            @NotNull String sdpLabel,
            boolean isOffer
    ) {
        peerConnection.setLocalDescription(new SdpObserverAdapter() {
            @Override
            public void onSetSuccess() {
                var dto = new SessionDescription(callId, localSdp.description);
                socketClient.emit(event, dto);
                listeners.forEach(listener -> {
                    if (isOffer) listener.onOfferCreated(dto);
                    else listener.onAnswerCreated(dto);
                });
            }

            @Override
            public void onSetFailure(@NotNull String error) {
                notifyError("Failed to set local SDP " + sdpLabel + ": " + error);
            }
        }, localSdp);
    }

    /** Dispatches an SDP negotiation error message to all registered {@link WebRtcListener}s. */
    private void notifyError(@NotNull String message) {
        listeners.forEach(listener -> listener.onError(message));
    }
}
