package com.smokemeet.app.remote.webrtc;

import android.content.Context;

import com.smokemeet.app.remote.dto.signaling.IceCandidate;
import com.smokemeet.app.remote.dto.signaling.SessionDescription;
import com.smokemeet.app.remote.socketio.SocketIoClient;
import com.smokemeet.app.remote.socketio.SocketIoEvent;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.webrtc.DataChannel;
import org.webrtc.EglBase;
import org.webrtc.IceCandidateErrorEvent;
import org.webrtc.MediaConstraints;
import org.webrtc.MediaStream;
import org.webrtc.PeerConnection;
import org.webrtc.RtpReceiver;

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

    WebRtcClient(
            @NotNull SocketIoClient socketClient,
            @NotNull List<PeerConnection.IceServer> iceServers,
            @NotNull WebRtcBackend backend
    ) {
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        this.iceServers = Collections.unmodifiableList(
                new ArrayList<>(Objects.requireNonNull(iceServers, "iceServers must not be null"))
        );
        this.backend = Objects.requireNonNull(backend, "backend must not be null");
    }

    /**
     * Initializes the underlying WebRTC {@code PeerConnectionFactory} and EGL context once.
     */
    public synchronized void initialize() {
        if (initialized) {
            return;
        }
        backend.initialize();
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

        var created = backend.createPeerConnection(iceServers, new PeerConnectionObserver(callId));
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
                setLocalOffer(activeConnection, callId, offerSdp);
            }

            @Override
            public void onCreateFailure(@NotNull String error) {
                notifyError("Failed to create SDP offer: " + error);
            }
        }, constraints);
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
        if (initialized) {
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
        return backend.eglBaseContext();
    }

    public void registerListener(@NotNull Listener listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        listeners.add(listener);
    }

    public void unregisterListener(@NotNull Listener listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        listeners.remove(listener);
    }

    private void setLocalOffer(
            @NotNull RtcPeerConnection activeConnection,
            @NotNull UUID callId,
            @NotNull org.webrtc.SessionDescription offerSdp
    ) {
        activeConnection.setLocalDescription(new SdpObserverAdapter() {
            @Override
            public void onSetSuccess() {
                var dto = new SessionDescription(callId, offerSdp.description);
                socketClient.emit(SocketIoEvent.OFFER, dto);
                for (var listener : listeners) {
                    listener.onOfferCreated(dto);
                }
            }

            @Override
            public void onSetFailure(@NotNull String error) {
                notifyError("Failed to set local SDP offer: " + error);
            }
        }, offerSdp);
    }

    private void notifyError(@NotNull String message) {
        for (var listener : listeners) {
            listener.onError(message);
        }
    }

    private final class PeerConnectionObserver implements PeerConnection.Observer {

        private final UUID callId;

        private PeerConnectionObserver(@NotNull UUID callId) {
            this.callId = callId;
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
            var dto = new IceCandidate(callId, candidate.sdp, candidate.sdpMid, candidate.sdpMLineIndex);
            socketClient.emit(SocketIoEvent.ICE_CANDIDATE, dto);
            for (var listener : listeners) {
                listener.onIceCandidateSent(dto);
            }
        }

        @Override
        public void onIceCandidateError(IceCandidateErrorEvent event) {
            if (event == null) {
                return;
            }
            notifyError("ICE candidate gathering error (" + event.errorCode + "): " + event.errorText);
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
    }
}
