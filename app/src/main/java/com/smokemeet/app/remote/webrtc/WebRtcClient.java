package com.smokemeet.app.remote.webrtc;

import android.content.Context;

import com.smokemeet.app.remote.dto.signaling.IceCandidate;
import com.smokemeet.app.remote.dto.signaling.SessionDescription;
import com.smokemeet.app.remote.socketio.SocketIoClient;
import com.smokemeet.app.remote.socketio.SocketIoEvent;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.webrtc.EglBase;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.inject.Inject;
import javax.inject.Singleton;

import dagger.hilt.android.qualifiers.ApplicationContext;

/**
 * Manages WebRTC peer connection initialization, STUN-enabled ICE candidate gathering, and
 * SDP offer signaling over {@link SocketIoClient}.
 */
@Singleton
public class WebRtcClient {

    /**
     * Listener notified of WebRTC peer connection lifecycle and signaling events.
     */
    public interface Listener {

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

        default void onError(@NotNull String message) {
        }
    }

    private final SocketIoClient socketClient;
    private final List<PeerConnection.IceServer> iceServers;
    @Nullable
    private final WebRtcBackend backend;
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();

    private boolean initialized;
    @Nullable
    private UUID activeCallId;
    @Nullable
    private RtcPeerConnection peerConnection;

    @Inject
    public WebRtcClient(
            @ApplicationContext @NotNull Context context, @NotNull SocketIoClient socketClient
    ) {
        this(socketClient, WebRtcConfig.defaultIceServers(), new NativeWebRtcBackend(context));
    }

    protected WebRtcClient(@NotNull SocketIoClient socketClient) {
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        this.iceServers = Collections.emptyList();
        this.backend = null;
    }

    WebRtcClient(
            @NotNull SocketIoClient socketClient,
            @NotNull List<PeerConnection.IceServer> iceServers,
            @NotNull WebRtcBackend backend
    ) {
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        this.iceServers = List.copyOf(Objects.requireNonNull(iceServers, "iceServers must not be null"));
        this.backend = Objects.requireNonNull(backend, "backend must not be null");
    }

    /**
     * Initializes the underlying WebRTC {@code PeerConnectionFactory} and EGL context once.
     */
    public synchronized void initialize() {
        if (initialized) {
            return;
        }
        requireBackend().initialize();
        initialized = true;
    }

    /**
     * Initializes a WebRTC {@link PeerConnection} for {@code callId} using the configured STUN
     * servers. Any previously active peer connection is closed first.
     */
    public synchronized void initializePeerConnection(@NotNull UUID callId) {
        Objects.requireNonNull(callId, "callId must not be null");
        initialize();
        closePeerConnection();

        var observer = new PeerConnectionObserver(callId, socketClient, listeners);
        var created = requireBackend().createPeerConnection(iceServers, observer);
        if (created == null) {
            throw new IllegalStateException("Failed to create PeerConnection for call " + callId);
        }
        this.activeCallId = callId;
        this.peerConnection = created;
    }

    /**
     * Creates an SDP offer using {@link WebRtcConfig#defaultOfferMediaConstraints()}, sets it as
     * the local description, and emits {@link SocketIoEvent#OFFER} over {@link SocketIoClient}.
     */
    public synchronized void createOffer() {
        createOffer(WebRtcConfig.defaultOfferMediaConstraints());
    }

    /**
     * Creates an SDP offer with {@code constraints}, sets it as the local description, and emits
     * {@link SocketIoEvent#OFFER} over {@link SocketIoClient}.
     */
    public synchronized void createOffer(@NotNull MediaConstraints constraints) {
        Objects.requireNonNull(constraints, "constraints must not be null");
        var activeConnection = peerConnection;
        var callId = activeCallId;
        if (activeConnection == null || callId == null) {
            throw new IllegalStateException("PeerConnection is not initialized");
        }

        activeConnection.createOffer(new SdpObserverAdapter() {
            @Override
            public void onCreateSuccess(@NotNull org.webrtc.SessionDescription offerSdp) {
                setLocalDescriptionAndEmit(
                        activeConnection, callId, offerSdp, SocketIoEvent.OFFER, "offer", true
                );
            }

            @Override
            public void onCreateFailure(@NotNull String error) {
                notifyError("Failed to create SDP offer: " + error);
            }
        }, constraints);
    }

    /**
     * Applies a remote SDP offer using {@link WebRtcConfig#defaultOfferMediaConstraints()},
     * creates an SDP answer, sets it as the local description, and emits
     * {@link SocketIoEvent#ANSWER} over {@link SocketIoClient}.
     */
    public synchronized void handleRemoteOffer(@NotNull String offerSdp) {
        handleRemoteOffer(offerSdp, WebRtcConfig.defaultOfferMediaConstraints());
    }

    /**
     * Applies a remote SDP offer, creates an SDP answer with {@code constraints}, sets it as the
     * local description, and emits {@link SocketIoEvent#ANSWER} over {@link SocketIoClient}.
     */
    public synchronized void handleRemoteOffer(
            @NotNull String offerSdp, @NotNull MediaConstraints constraints
    ) {
        Objects.requireNonNull(offerSdp, "offerSdp must not be null");
        Objects.requireNonNull(constraints, "constraints must not be null");
        var activeConnection = peerConnection;
        var callId = activeCallId;
        if (activeConnection == null || callId == null) {
            throw new IllegalStateException("PeerConnection is not initialized");
        }

        var remoteOffer = new org.webrtc.SessionDescription(
                org.webrtc.SessionDescription.Type.OFFER, offerSdp
        );
        activeConnection.setRemoteDescription(new SdpObserverAdapter() {
            @Override
            public void onSetSuccess() {
                createAnswer(activeConnection, callId, constraints);
            }

            @Override
            public void onSetFailure(@NotNull String error) {
                notifyError("Failed to set remote SDP offer: " + error);
            }
        }, remoteOffer);
    }

    /**
     * Applies a remote SDP answer received from the callee to the active {@link PeerConnection}.
     */
    public synchronized void handleRemoteAnswer(@NotNull String answerSdp) {
        Objects.requireNonNull(answerSdp, "answerSdp must not be null");
        var activeConnection = peerConnection;
        var callId = activeCallId;
        if (activeConnection == null || callId == null) {
            throw new IllegalStateException("PeerConnection is not initialized");
        }

        var remoteAnswer = new org.webrtc.SessionDescription(
                org.webrtc.SessionDescription.Type.ANSWER, answerSdp
        );
        activeConnection.setRemoteDescription(new SdpObserverAdapter() {
            @Override
            public void onSetSuccess() {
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

    /**
     * Adds a remote ICE candidate received from the peer to the active {@link PeerConnection}.
     */
    public synchronized boolean addIceCandidate(@NotNull IceCandidate candidate) {
        Objects.requireNonNull(candidate, "candidate must not be null");
        var activeConnection = peerConnection;
        if (activeConnection == null) {
            return false;
        }
        var webrtcCandidate = new org.webrtc.IceCandidate(
                candidate.sdpMid(), candidate.sdpMLineIndex(), candidate.candidate()
        );
        return activeConnection.addIceCandidate(webrtcCandidate);
    }

    /**
     * Closes and disposes the active peer connection, if any.
     */
    public synchronized void closePeerConnection() {
        if (peerConnection != null) {
            peerConnection.close();
            peerConnection.dispose();
            peerConnection = null;
        }
        activeCallId = null;
    }

    /**
     * Closes any active peer connection and disposes the underlying WebRTC factory and EGL context.
     */
    public synchronized void dispose() {
        closePeerConnection();
        if (initialized && backend != null) {
            backend.dispose();
            initialized = false;
        }
    }

    @Nullable
    public synchronized UUID activeCallId() {
        return activeCallId;
    }

    @Nullable
    public synchronized EglBase.Context eglBaseContext() {
        return backend != null ? backend.eglBaseContext() : null;
    }

    public void registerListener(@NotNull Listener listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        listeners.add(listener);
    }

    public void unregisterListener(@NotNull Listener listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        listeners.remove(listener);
    }

    private void createAnswer(
            @NotNull RtcPeerConnection activeConnection,
            @NotNull UUID callId,
            @NotNull MediaConstraints constraints
    ) {
        activeConnection.createAnswer(new SdpObserverAdapter() {
            @Override
            public void onCreateSuccess(@NotNull org.webrtc.SessionDescription answerSdp) {
                setLocalDescriptionAndEmit(
                        activeConnection, callId, answerSdp, SocketIoEvent.ANSWER, "answer", false
                );
            }

            @Override
            public void onCreateFailure(@NotNull String error) {
                notifyError("Failed to create SDP answer: " + error);
            }
        }, constraints);
    }

    private void setLocalDescriptionAndEmit(
            @NotNull RtcPeerConnection activeConnection,
            @NotNull UUID callId,
            @NotNull org.webrtc.SessionDescription localSdp,
            @NotNull SocketIoEvent event,
            @NotNull String sdpLabel,
            boolean isOffer
    ) {
        activeConnection.setLocalDescription(new SdpObserverAdapter() {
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

    @NotNull
    private WebRtcBackend requireBackend() {
        if (backend == null) {
            throw new IllegalStateException("WebRtcBackend is not configured");
        }
        return backend;
    }
}
