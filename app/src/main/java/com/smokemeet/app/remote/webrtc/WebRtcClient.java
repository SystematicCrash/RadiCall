package com.smokemeet.app.remote.webrtc;

import android.content.Context;

import com.smokemeet.app.domain.calls.MediaType;
import com.smokemeet.app.remote.dto.signaling.IceCandidate;
import com.smokemeet.app.remote.dto.signaling.SessionDescription;
import com.smokemeet.app.remote.socketio.SocketIoClient;
import com.smokemeet.app.remote.socketio.SocketIoEvent;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.webrtc.EglBase;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;
import org.webrtc.VideoTrack;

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

        default void onLocalVideoTrack(@NotNull VideoTrack videoTrack) {
        }

        default void onRemoteVideoTrack(@NotNull VideoTrack videoTrack) {
        }

        default void onError(@NotNull String message) {
        }
    }

    private final SocketIoClient socketClient;
    private WebRtcConfig config;
    @Nullable
    private final WebRtcBackend backend;
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private final IceNegotiator iceNegotiator;
    private final SdpNegotiator sdpNegotiator;

    private boolean initialized;
    @Nullable
    private UUID activeCallId;
    @Nullable
    private RtcPeerConnection peerConnection;
    @Nullable
    private LocalMediaSession localMediaSession;

    @Inject
    public WebRtcClient(
            @ApplicationContext @NotNull Context context, @NotNull SocketIoClient socketClient
    ) {
        this(socketClient, new WebRtcConfig(), new NativeWebRtcBackend(context));
    }

    protected WebRtcClient(@NotNull SocketIoClient socketClient) {
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        this.config = new WebRtcConfig();
        this.backend = null;
        this.iceNegotiator = new IceNegotiator(this.socketClient, listeners);
        this.sdpNegotiator = new SdpNegotiator(this.socketClient, this.iceNegotiator, listeners);
    }

    WebRtcClient(
            @NotNull SocketIoClient socketClient,
            @NotNull WebRtcConfig config,
            @NotNull WebRtcBackend backend
    ) {
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.backend = Objects.requireNonNull(backend, "backend must not be null");
        this.iceNegotiator = new IceNegotiator(this.socketClient, listeners);
        this.sdpNegotiator = new SdpNegotiator(this.socketClient, this.iceNegotiator, listeners);
    }

    public synchronized void setConfig(@NotNull WebRtcConfig config) {
        this.config = Objects.requireNonNull(config, "config must not be null");
    }

    @NotNull
    public synchronized WebRtcConfig config() {
        return config;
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
    public synchronized void initializePeerConnection(
            @NotNull UUID callId, @NotNull MediaType mediaType
    ) {
        Objects.requireNonNull(mediaType, "mediaType must not be null");
        config.setMediaType(mediaType);
        initializePeerConnection(callId);
    }

    /**
     * Initializes a WebRTC {@link PeerConnection} for {@code callId} using the configured STUN
     * servers and attaches local audio/video tracks. Any previously active peer connection is closed
     * first.
     */
    public synchronized void initializePeerConnection(@NotNull UUID callId) {
        Objects.requireNonNull(callId, "callId must not be null");
        initialize();
        closePeerConnection();

        var activeBackend = requireBackend();
        var observer = new PeerConnectionObserver(callId, iceNegotiator, listeners);
        var created = activeBackend.createPeerConnection(config.getIceServers(), observer);
        if (created == null) {
            throw new IllegalStateException("Failed to create PeerConnection for call " + callId);
        }
        this.activeCallId = callId;
        this.peerConnection = created;
        startLocalMedia(activeBackend, created);
    }

    /**
     * Creates an SDP offer using {@link WebRtcConfig#defaultOfferMediaConstraints()}, sets it as
     * the local description, and emits {@link SocketIoEvent#OFFER} over {@link SocketIoClient}.
     */
    public synchronized void createOffer() {
        createOffer(config.toMediaConstraints());
    }

    /**
     * Creates an SDP offer with {@code constraints}, sets it as the local description, and emits
     * {@link SocketIoEvent#OFFER} over {@link SocketIoClient}.
     */
    public synchronized void createOffer(@NotNull MediaConstraints constraints) {
        Objects.requireNonNull(constraints, "constraints must not be null");
        sdpNegotiator.createOffer(requireActiveConnection(), requireActiveCallId(), constraints);
    }

    /**
     * Applies a remote SDP offer using {@link WebRtcConfig#defaultOfferMediaConstraints()},
     * creates an SDP answer, sets it as the local description, and emits
     * {@code SocketIoEvent.ANSWER} over {@link SocketIoClient}.
     */
    public synchronized void handleRemoteOffer(@NotNull String offerSdp) {
        handleRemoteOffer(offerSdp, config.toMediaConstraints());
    }

    /**
     * Applies a remote SDP offer, creates an SDP answer with {@code constraints}, sets it as the
     * local description, and emits {@code SocketIoEvent.ANSWER} over {@link SocketIoClient}.
     */
    public synchronized void handleRemoteOffer(
            @NotNull String offerSdp, @NotNull MediaConstraints constraints
    ) {
        Objects.requireNonNull(offerSdp, "offerSdp must not be null");
        Objects.requireNonNull(constraints, "constraints must not be null");
        sdpNegotiator.handleRemoteOffer(
                requireActiveConnection(), requireActiveCallId(), offerSdp, constraints
        );
    }

    /**
     * Applies a remote SDP answer received from the callee to the active {@link PeerConnection}.
     */
    public synchronized void handleRemoteAnswer(@NotNull String answerSdp) {
        Objects.requireNonNull(answerSdp, "answerSdp must not be null");
        sdpNegotiator.handleRemoteAnswer(requireActiveConnection(), requireActiveCallId(), answerSdp);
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
        return iceNegotiator.addRemoteIceCandidate(activeConnection, candidate);
    }

    public synchronized void setMicrophoneEnabled(boolean enabled) {
        if (localMediaSession != null) {
            localMediaSession.setAudioEnabled(enabled);
        }
    }

    public synchronized void setCameraEnabled(boolean enabled) {
        if (localMediaSession != null) {
            localMediaSession.setVideoEnabled(enabled);
        }
    }

    public synchronized void switchCamera() {
        if (localMediaSession != null) {
            localMediaSession.switchCamera();
        }
    }

    /**
     * Closes and disposes the active peer connection and local media session, if any.
     */
    public synchronized void closePeerConnection() {
        iceNegotiator.reset();
        stopLocalMedia();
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

    private void startLocalMedia(
            @NotNull WebRtcBackend activeBackend, @NotNull RtcPeerConnection activeConnection
    ) {
        stopLocalMedia();
        var session = activeBackend.startLocalMedia(
                activeConnection, config.isReceiveAudio(), config.isReceiveVideo()
        );
        if (session == null) {
            return;
        }
        localMediaSession = session;
        var localVideo = session.localVideoTrack();
        if (localVideo != null) {
            for (var listener : listeners) {
                listener.onLocalVideoTrack(localVideo);
            }
        }
    }

    private void stopLocalMedia() {
        if (localMediaSession != null) {
            localMediaSession.dispose();
            localMediaSession = null;
        }
    }

    @NotNull
    private RtcPeerConnection requireActiveConnection() {
        if (peerConnection == null || activeCallId == null) {
            throw new IllegalStateException("PeerConnection is not initialized");
        }
        return peerConnection;
    }

    @NotNull
    private UUID requireActiveCallId() {
        if (activeCallId == null) {
            throw new IllegalStateException("PeerConnection is not initialized");
        }
        return activeCallId;
    }

    @NotNull
    private WebRtcBackend requireBackend() {
        if (backend == null) {
            throw new IllegalStateException("WebRtcBackend is not configured");
        }
        return backend;
    }
}
