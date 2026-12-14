package com.smokemeet.app.remote.webrtc;

import com.smokemeet.app.remote.dto.signaling.SessionDescription;
import com.smokemeet.app.remote.socketio.SocketIoClient;
import com.smokemeet.app.remote.socketio.SocketIoEvent;

import org.jetbrains.annotations.NotNull;
import org.webrtc.MediaConstraints;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Handles WebRTC SDP offer/answer creation, local/remote description application, and
 * {@link SocketIoEvent#OFFER} / {@link SocketIoEvent#ANSWER} signaling over {@link SocketIoClient}.
 */
final class SdpNegotiator {

    private final SocketIoClient socketClient;
    private final IceNegotiator iceNegotiator;
    private final List<WebRtcClient.Listener> listeners;

    SdpNegotiator(
            @NotNull SocketIoClient socketClient,
            @NotNull IceNegotiator iceNegotiator,
            @NotNull List<WebRtcClient.Listener> listeners
    ) {
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        this.iceNegotiator = Objects.requireNonNull(iceNegotiator, "iceNegotiator must not be null");
        this.listeners = Objects.requireNonNull(listeners, "listeners must not be null");
    }

    void createOffer(
            @NotNull RtcPeerConnection peerConnection,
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

    void handleRemoteOffer(
            @NotNull RtcPeerConnection peerConnection,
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

    void handleRemoteAnswer(
            @NotNull RtcPeerConnection peerConnection,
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
                for (var listener : listeners) {
                    listener.onRemoteAnswerApplied(callId);
                }
            }

            @Override
            public void onSetFailure(@NotNull String error) {
                notifyError("Failed to set remote SDP answer: " + error);
            }
        }, remoteAnswer);
    }

    private void createAnswer(
            @NotNull RtcPeerConnection peerConnection,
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

    private void setLocalDescriptionAndEmit(
            @NotNull RtcPeerConnection peerConnection,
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
                for (var listener : listeners) {
                    if (isOffer) {
                        listener.onOfferCreated(dto);
                    } else {
                        listener.onAnswerCreated(dto);
                    }
                }
            }

            @Override
            public void onSetFailure(@NotNull String error) {
                notifyError("Failed to set local SDP " + sdpLabel + ": " + error);
            }
        }, localSdp);
    }

    private void notifyError(@NotNull String message) {
        for (var listener : listeners) {
            listener.onError(message);
        }
    }
}
