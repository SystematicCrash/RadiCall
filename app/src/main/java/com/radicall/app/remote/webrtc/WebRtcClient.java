package com.radicall.app.remote.webrtc;

import android.content.Context;
import android.util.Log;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.domain.calls.MediaType;
import com.radicall.app.remote.dto.signaling.IceCandidate;
import com.radicall.app.remote.dto.signaling.SessionDescription;
import com.radicall.app.remote.socketio.SocketIoClient;
import com.radicall.app.remote.socketio.SocketIoEvent;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.webrtc.EglBase;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.VideoTrack;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.inject.Inject;
import javax.inject.Singleton;

import dagger.hilt.android.qualifiers.ApplicationContext;

/**
 * Coordinates WebRTC {@link PeerConnection} lifecycle, local audio/video capture, and SDP/ICE
 * signaling over {@link SocketIoClient}, delegating engine setup to {@link WebRtcEngine} and
 * remote camera state sync to {@link MediaStateChannel}.
 */
@Singleton
public class WebRtcClient {

    private static final String TAG = "WebRtcClient";

    @FunctionalInterface
    interface MediaSessionFactory {
        @Nullable
        LocalMediaSession create(
                @NotNull PeerConnection peerConnection,
                boolean enableAudio,
                boolean enableVideo
        );
    }

    private final WebRtcEngine engine;
    private final SocketIoClient socketClient;
    @Nullable
    private final UserPreferences userPreferences;
    private WebRtcConfig config;
    private final List<WebRtcListener> listeners = new CopyOnWriteArrayList<>();
    private final IceNegotiator iceNegotiator;
    private final SdpNegotiator sdpNegotiator;
    private final MediaStateChannel mediaStateChannel;
    @Nullable
    private final MediaSessionFactory testMediaSessionFactory;

    @Nullable
    private UUID activeCallId;
    @Nullable
    private PeerConnection peerConnection;
    @Nullable
    private LocalMediaSession localMediaSession;
    @Nullable
    private volatile VideoTrack currentLocalVideoTrack;
    @Nullable
    private volatile VideoTrack currentRemoteVideoTrack;
    @Nullable
    private volatile PeerConnection.IceConnectionState currentIceConnectionState;
    @Nullable
    private volatile PeerConnection.PeerConnectionState currentConnectionState;

    @Inject
    public WebRtcClient(
            @ApplicationContext @NotNull Context context,
            @NotNull SocketIoClient socketClient,
            @NotNull UserPreferences userPreferences
    ) {
        this(
                new WebRtcEngine(Objects.requireNonNull(context, "context must not be null").getApplicationContext()),
                socketClient,
                Objects.requireNonNull(userPreferences, "userPreferences must not be null"),
                new WebRtcConfig(),
                null
        );
    }

    protected WebRtcClient(@NotNull SocketIoClient socketClient) {
        this(new WebRtcEngine((Context) null), socketClient, null, new WebRtcConfig(), null);
    }

    WebRtcClient(
            @NotNull SocketIoClient socketClient,
            @NotNull WebRtcConfig config,
            @NotNull PeerConnectionFactory peerConnectionFactory,
            @NotNull MediaSessionFactory mediaSessionFactory
    ) {
        this(socketClient, config, peerConnectionFactory, mediaSessionFactory, null);
    }

    WebRtcClient(
            @NotNull SocketIoClient socketClient,
            @NotNull WebRtcConfig config,
            @NotNull PeerConnectionFactory peerConnectionFactory,
            @NotNull MediaSessionFactory mediaSessionFactory,
            @Nullable UserPreferences userPreferences
    ) {
        this(
                new WebRtcEngine(peerConnectionFactory),
                socketClient,
                userPreferences,
                config,
                Objects.requireNonNull(mediaSessionFactory, "mediaSessionFactory must not be null")
        );
    }

    private WebRtcClient(
            @NotNull WebRtcEngine engine,
            @NotNull SocketIoClient socketClient,
            @Nullable UserPreferences userPreferences,
            @NotNull WebRtcConfig config,
            @Nullable MediaSessionFactory testMediaSessionFactory
    ) {
        this.engine = engine;
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        this.userPreferences = userPreferences;
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.iceNegotiator = new IceNegotiator(this.socketClient, listeners);
        this.sdpNegotiator = new SdpNegotiator(this.socketClient, this.iceNegotiator, listeners);
        this.mediaStateChannel = new MediaStateChannel(listeners);
        this.testMediaSessionFactory = testMediaSessionFactory;
        registerInternalDiagnosticsListener();
    }

    private void registerInternalDiagnosticsListener() {
        boolean canLog = engine.applicationContext() != null;
        listeners.add(new WebRtcListener() {
            @Override
            public void onOfferCreated(@NotNull SessionDescription offer) {
                if (canLog) Log.d(TAG, "Created and emitted SDP offer for call " + offer.callId());
            }

            @Override
            public void onAnswerCreated(@NotNull SessionDescription answer) {
                if (canLog) Log.d(TAG, "Created and emitted SDP answer for call " + answer.callId());
            }

            @Override
            public void onRemoteAnswerApplied(@NotNull UUID callId) {
                if (canLog) Log.d(TAG, "Applied remote SDP answer for call " + callId);
            }

            @Override
            public void onIceCandidateSent(@NotNull IceCandidate candidate) {
                if (canLog) Log.d(TAG, "Sent local ICE candidate: " + candidate.candidate());
            }

            @Override
            public void onIceGatheringStateChanged(@NotNull PeerConnection.IceGatheringState state) {
                if (canLog) Log.d(TAG, "ICE gathering state: " + state);
            }

            @Override
            public void onRemoteVideoTrack(@NotNull VideoTrack videoTrack) {
                currentRemoteVideoTrack = videoTrack;
                if (canLog) Log.d(TAG, "Remote video track received: " + videoTrack.id());
            }

            @Override
            public void onIceConnectionStateChanged(@NotNull PeerConnection.IceConnectionState state) {
                currentIceConnectionState = state;
                if (canLog) Log.d(TAG, "ICE connection state: " + state);
            }

            @Override
            public void onConnectionStateChanged(@NotNull PeerConnection.PeerConnectionState state) {
                currentConnectionState = state;
                if (canLog) Log.d(TAG, "PeerConnection state: " + state);
            }

            @Override
            public void onError(@NotNull String message) {
                if (canLog) Log.w(TAG, "WebRTC error: " + message);
            }
        });
    }

    public synchronized void setConfig(@NotNull WebRtcConfig config) {
        this.config = Objects.requireNonNull(config, "config must not be null");
    }

    @NotNull
    public synchronized WebRtcConfig config() {
        return config;
    }

    /** Initializes the underlying {@link WebRtcEngine} once. */
    public synchronized void initialize() {
        engine.initialize();
    }

    /**
     * Configures {@code mediaType} on {@link #config()} and initializes a {@link PeerConnection}
     * for {@code callId}.
     */
    public synchronized void initializePeerConnection(
            @NotNull UUID callId, @NotNull MediaType mediaType
    ) {
        Objects.requireNonNull(mediaType, "mediaType must not be null");
        config.setMediaType(mediaType);
        initializePeerConnection(callId);
    }

    /**
     * Initializes a WebRTC {@link PeerConnection} for {@code callId} using the configured
     * STUN/TURN servers (refreshed from {@link UserPreferences} when available) and attaches
     * local audio/video tracks. Any previously active peer connection is closed first.
     */
    public synchronized void initializePeerConnection(@NotNull UUID callId) {
        Objects.requireNonNull(callId, "callId must not be null");
        engine.initialize();
        closePeerConnection();
        refreshIceServersFromPreferences();
        logConfiguredIceServers();

        var observer = new PeerConnectionObserver(
                callId, iceNegotiator, listeners, mediaStateChannel::onRemoteDataChannel
        );
        var created = engine.requireFactory().createPeerConnection(config.toRtcConfiguration(), observer);
        if (created == null) {
            throw new IllegalStateException("Failed to create PeerConnection for call " + callId);
        }
        this.activeCallId = callId;
        this.peerConnection = created;
        mediaStateChannel.reset(config.isReceiveVideo());
        startLocalMedia(created);
    }

    private void refreshIceServersFromPreferences() {
        if (userPreferences == null) return;
        config.setIceServers(WebRtcConfig.buildIceServers(
                userPreferences.getStunUrl(),
                userPreferences.getTurnUrl(),
                userPreferences.getTurnUsername(),
                userPreferences.getTurnCredential()
        ));
    }

    /**
     * Creates an SDP offer using {@link WebRtcConfig#toMediaConstraints()}, sets it as the local
     * description, and emits {@link SocketIoEvent#OFFER} over {@link SocketIoClient}.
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
        var activeConnection = requireActiveConnection();
        mediaStateChannel.ensureCreatedForOffer(activeConnection);
        sdpNegotiator.createOffer(activeConnection, requireActiveCallId(), constraints);
    }

    /**
     * Applies a remote SDP offer using {@link WebRtcConfig#toMediaConstraints()}, creates an SDP
     * answer, sets it as the local description, and emits {@link SocketIoEvent#ANSWER} over
     * {@link SocketIoClient}.
     */
    public synchronized void handleRemoteOffer(@NotNull String offerSdp) {
        handleRemoteOffer(offerSdp, config.toMediaConstraints());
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

    private void logConfiguredIceServers() {
        if (engine.applicationContext() == null) return;
        var summary = new StringBuilder();
        for (var server : config.getIceServers()) {
            if (summary.length() > 0) summary.append(", ");
            summary.append(server.urls);
            if (server.username != null && !server.username.isBlank()) {
                summary.append(" (auth)");
            }
        }
        Log.d(TAG, "Configured ICE servers: " + summary);
    }

    /**
     * Adds or buffers a remote ICE candidate received from the peer for the active
     * {@link PeerConnection}.
     */
    public synchronized boolean addIceCandidate(@NotNull IceCandidate candidate) {
        Objects.requireNonNull(candidate, "candidate must not be null");
        var activeConnection = peerConnection;
        if (activeConnection == null) {
            return false;
        }
        boolean added = iceNegotiator.addRemoteIceCandidate(activeConnection, candidate);
        if (engine.applicationContext() != null) {
            Log.d(TAG, "Remote ICE candidate (" + (added ? "accepted" : "rejected") + "): " + candidate.candidate());
        }
        return added;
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
        mediaStateChannel.setLocalVideoEnabled(enabled);
    }

    public synchronized void switchCamera() {
        if (localMediaSession != null) {
            localMediaSession.switchCamera();
        }
    }

    /**
     * Closes and disposes the active peer connection, data channel, and local media session, if any.
     */
    public synchronized void closePeerConnection() {
        iceNegotiator.reset();
        stopLocalMedia();
        mediaStateChannel.close();
        currentLocalVideoTrack = null;
        currentRemoteVideoTrack = null;
        currentIceConnectionState = null;
        currentConnectionState = null;
        if (peerConnection != null) {
            peerConnection.close();
            peerConnection.dispose();
            peerConnection = null;
        }
        activeCallId = null;
    }

    /**
     * Closes any active peer connection and disposes the underlying {@link WebRtcEngine}.
     */
    public synchronized void dispose() {
        closePeerConnection();
        engine.dispose();
    }

    @Nullable
    public synchronized UUID activeCallId() {
        return activeCallId;
    }

    @Nullable
    public synchronized EglBase.Context eglBaseContext() {
        return engine.eglBaseContext();
    }

    /** Registers {@code listener} and immediately replays the current local/remote video tracks and enabled states. */
    public void registerListener(@NotNull WebRtcListener listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        listeners.add(listener);
        var localVideo = currentLocalVideoTrack;
        if (localVideo != null) {
            listener.onLocalVideoTrack(localVideo);
        }
        var remoteVideo = currentRemoteVideoTrack;
        if (remoteVideo != null) {
            listener.onRemoteVideoTrack(remoteVideo);
        }
        var iceState = currentIceConnectionState;
        if (iceState != null) {
            listener.onIceConnectionStateChanged(iceState);
        }
        var connectionState = currentConnectionState;
        if (connectionState != null) {
            listener.onConnectionStateChanged(connectionState);
        }
        mediaStateChannel.replayState(listener);
    }

    /** Unregisters a previously registered {@link WebRtcListener}. */
    public void unregisterListener(@NotNull WebRtcListener listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        listeners.remove(listener);
    }

    /** Creates and starts the {@link LocalMediaSession} for {@code activeConnection} and notifies listeners of the local video track. */
    private void startLocalMedia(@NotNull PeerConnection activeConnection) {
        stopLocalMedia();
        LocalMediaSession session;
        var context = engine.applicationContext();
        var eglContext = engine.eglBaseContext();
        if (testMediaSessionFactory != null) {
            session = testMediaSessionFactory.create(
                    activeConnection, config.isReceiveAudio(), config.isReceiveVideo()
            );
        } else if (context != null && eglContext != null) {
            session = LocalMediaSession.create(
                    context,
                    engine.requireFactory(),
                    eglContext,
                    activeConnection,
                    config.isReceiveAudio(),
                    config.isReceiveVideo()
            );
        } else return;

        if (session == null) return;

        localMediaSession = session;
        var localVideo = session.localVideoTrack();
        currentLocalVideoTrack = localVideo;
        if (localVideo != null) {
            listeners.forEach(listener -> listener.onLocalVideoTrack(localVideo));
            mediaStateChannel.notifyLocalVideoEnabled();
        }
    }

    private void stopLocalMedia() {
        if (localMediaSession != null) {
            localMediaSession.dispose();
            localMediaSession = null;
        }
    }

    @NotNull
    private PeerConnection requireActiveConnection() {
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
}
