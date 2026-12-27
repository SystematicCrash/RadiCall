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
import org.webrtc.DataChannel;
import org.webrtc.DefaultVideoDecoderFactory;
import org.webrtc.DefaultVideoEncoderFactory;
import org.webrtc.EglBase;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.VideoTrack;
import org.webrtc.audio.JavaAudioDeviceModule;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.inject.Inject;
import javax.inject.Singleton;

import dagger.hilt.android.qualifiers.ApplicationContext;

/**
 * Coordinates WebRTC {@link PeerConnectionFactory} initialization, {@link PeerConnection}
 * lifecycle, local audio/video capture, and SDP/ICE signaling over {@link SocketIoClient}.
 */
@Singleton
public class WebRtcClient {

    private static final String TAG = "WebRtcClient";
    private static final String MEDIA_STATE_CHANNEL = "media-state";
    private static final String VIDEO_ENABLED_MSG = "1";
    private static final String VIDEO_DISABLED_MSG = "0";

    @FunctionalInterface
    interface MediaSessionFactory {
        @Nullable
        LocalMediaSession create(
                @NotNull PeerConnection peerConnection,
                boolean enableAudio,
                boolean enableVideo
        );
    }

    @Nullable
    private final Context applicationContext;
    private final SocketIoClient socketClient;
    @Nullable
    private final UserPreferences userPreferences;
    private WebRtcConfig config;
    private final List<WebRtcListener> listeners = new CopyOnWriteArrayList<>();
    private final IceNegotiator iceNegotiator;
    private final SdpNegotiator sdpNegotiator;
    @Nullable
    private final MediaSessionFactory testMediaSessionFactory;

    private boolean initialized;
    @Nullable
    private EglBase eglBase;
    @Nullable
    private JavaAudioDeviceModule audioDeviceModule;
    @Nullable
    private PeerConnectionFactory peerConnectionFactory;
    @Nullable
    private UUID activeCallId;
    @Nullable
    private PeerConnection peerConnection;
    @Nullable
    private LocalMediaSession localMediaSession;
    @Nullable
    private DataChannel mediaStateChannel;
    private volatile boolean localVideoEnabled = true;
    private volatile boolean remoteVideoEnabled = true;
    @Nullable
    private volatile VideoTrack currentLocalVideoTrack;
    @Nullable
    private volatile VideoTrack currentRemoteVideoTrack;

    @Inject
    public WebRtcClient(
            @ApplicationContext @NotNull Context context,
            @NotNull SocketIoClient socketClient,
            @NotNull UserPreferences userPreferences
    ) {
        this.applicationContext = Objects.requireNonNull(context, "context must not be null")
                .getApplicationContext();
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        this.userPreferences = Objects.requireNonNull(
                userPreferences, "userPreferences must not be null"
        );
        this.config = new WebRtcConfig();
        this.iceNegotiator = new IceNegotiator(this.socketClient, listeners);
        this.sdpNegotiator = new SdpNegotiator(this.socketClient, this.iceNegotiator, listeners);
        this.testMediaSessionFactory = null;
        registerInternalDiagnosticsListener();
    }

    protected WebRtcClient(@NotNull SocketIoClient socketClient) {
        this.applicationContext = null;
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        this.userPreferences = null;
        this.config = new WebRtcConfig();
        this.iceNegotiator = new IceNegotiator(this.socketClient, listeners);
        this.sdpNegotiator = new SdpNegotiator(this.socketClient, this.iceNegotiator, listeners);
        this.testMediaSessionFactory = null;
        registerInternalDiagnosticsListener();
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
        this.applicationContext = null;
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        this.userPreferences = userPreferences;
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.peerConnectionFactory = Objects.requireNonNull(
                peerConnectionFactory, "peerConnectionFactory must not be null"
        );
        this.eglBase = null;
        this.iceNegotiator = new IceNegotiator(this.socketClient, listeners);
        this.sdpNegotiator = new SdpNegotiator(this.socketClient, this.iceNegotiator, listeners);
        this.testMediaSessionFactory = Objects.requireNonNull(
                mediaSessionFactory, "mediaSessionFactory must not be null"
        );
        this.initialized = true;
        registerInternalDiagnosticsListener();
    }

    private void registerInternalDiagnosticsListener() {
        listeners.add(new WebRtcListener() {
            @Override
            public void onRemoteVideoTrack(@NotNull VideoTrack videoTrack) {
                currentRemoteVideoTrack = videoTrack;
            }

            @Override
            public void onIceConnectionStateChanged(@NotNull PeerConnection.IceConnectionState state) {
                if (applicationContext != null) Log.d(TAG, "ICE connection state: " + state);
            }

            @Override
            public void onConnectionStateChanged(@NotNull PeerConnection.PeerConnectionState state) {
                if (applicationContext != null) Log.d(TAG, "PeerConnection state: " + state);
            }

            @Override
            public void onError(@NotNull String message) {
                if (applicationContext != null) Log.w(TAG, "WebRTC error: " + message);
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

    /**
     * Initializes the underlying WebRTC {@link PeerConnectionFactory} and {@link EglBase} once.
     */
    public synchronized void initialize() {
        if (initialized) {
            return;
        }
        if (applicationContext == null) {
            throw new IllegalStateException("Context is not configured for WebRTC initialization");
        }
        var options = PeerConnectionFactory.InitializationOptions.builder(applicationContext)
                .createInitializationOptions();
        PeerConnectionFactory.initialize(options);

        eglBase = EglBase.create();
        var eglContext = eglBase.getEglBaseContext();
        audioDeviceModule = JavaAudioDeviceModule.builder(applicationContext)
                .setUseHardwareAcousticEchoCanceler(
                        JavaAudioDeviceModule.isBuiltInAcousticEchoCancelerSupported()
                )
                .setUseHardwareNoiseSuppressor(
                        JavaAudioDeviceModule.isBuiltInNoiseSuppressorSupported()
                )
                .createAudioDeviceModule();
        peerConnectionFactory = PeerConnectionFactory.builder()
                .setAudioDeviceModule(audioDeviceModule)
                .setVideoEncoderFactory(new DefaultVideoEncoderFactory(eglContext, true, true))
                .setVideoDecoderFactory(new DefaultVideoDecoderFactory(eglContext))
                .createPeerConnectionFactory();
        initialized = true;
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
        initialize();
        closePeerConnection();
        refreshIceServersFromPreferences();

        var observer = new PeerConnectionObserver(
                callId, iceNegotiator, listeners, this::onRemoteDataChannel
        );
        var created = requireFactory().createPeerConnection(config.toRtcConfiguration(), observer);
        if (created == null) {
            throw new IllegalStateException("Failed to create PeerConnection for call " + callId);
        }
        this.activeCallId = callId;
        this.peerConnection = created;
        this.localVideoEnabled = config.isReceiveVideo();
        this.remoteVideoEnabled = true;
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
        if (mediaStateChannel == null) {
            attachMediaStateChannel(
                    activeConnection.createDataChannel(MEDIA_STATE_CHANNEL, new DataChannel.Init())
            );
        }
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
        return iceNegotiator.addRemoteIceCandidate(activeConnection, candidate);
    }

    public synchronized void setMicrophoneEnabled(boolean enabled) {
        if (localMediaSession != null) {
            localMediaSession.setAudioEnabled(enabled);
        }
    }

    public synchronized void setCameraEnabled(boolean enabled) {
        localVideoEnabled = enabled;
        if (localMediaSession != null) {
            localMediaSession.setVideoEnabled(enabled);
        }
        listeners.forEach(listener -> listener.onLocalVideoEnabledChanged(enabled));
        sendLocalVideoState();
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
        closeMediaStateChannel();
        localVideoEnabled = true;
        remoteVideoEnabled = true;
        currentLocalVideoTrack = null;
        currentRemoteVideoTrack = null;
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
        if (peerConnectionFactory != null) {
            peerConnectionFactory.dispose();
            peerConnectionFactory = null;
        }
        if (audioDeviceModule != null) {
            audioDeviceModule.release();
            audioDeviceModule = null;
        }
        if (eglBase != null) {
            eglBase.release();
            eglBase = null;
        }
        initialized = false;
    }

    @Nullable
    public synchronized UUID activeCallId() {
        return activeCallId;
    }

    @Nullable
    public synchronized EglBase.Context eglBaseContext() {
        return eglBase != null ? eglBase.getEglBaseContext() : null;
    }

    public void registerListener(@NotNull WebRtcListener listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        listeners.add(listener);
        var localVideo = currentLocalVideoTrack;
        if (localVideo != null) {
            listener.onLocalVideoTrack(localVideo);
        }
        listener.onLocalVideoEnabledChanged(localVideoEnabled);
        var remoteVideo = currentRemoteVideoTrack;
        if (remoteVideo != null) {
            listener.onRemoteVideoTrack(remoteVideo);
        }
        listener.onRemoteVideoEnabledChanged(remoteVideoEnabled);
    }

    public void unregisterListener(@NotNull WebRtcListener listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        listeners.remove(listener);
    }

    private void startLocalMedia(@NotNull PeerConnection activeConnection) {
        stopLocalMedia();
        LocalMediaSession session;
        if (testMediaSessionFactory != null) {
            session = testMediaSessionFactory.create(
                    activeConnection, config.isReceiveAudio(), config.isReceiveVideo()
            );
        } else if (applicationContext != null && peerConnectionFactory != null && eglBase != null) {
            session = LocalMediaSession.create(
                    applicationContext,
                    peerConnectionFactory,
                    eglBase.getEglBaseContext(),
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
            listeners.forEach(listener -> {
                listener.onLocalVideoTrack(localVideo);
                listener.onLocalVideoEnabledChanged(localVideoEnabled);
            });
        }
    }

    private void onRemoteDataChannel(@NotNull DataChannel dataChannel) {
        if (MEDIA_STATE_CHANNEL.equals(dataChannel.label())) {
            attachMediaStateChannel(dataChannel);
        }
    }

    private synchronized void attachMediaStateChannel(@Nullable DataChannel channel) {
        if (channel == null) return;
        closeMediaStateChannel();
        mediaStateChannel = channel;
        channel.registerObserver(new DataChannel.Observer() {
            @Override
            public void onBufferedAmountChange(long previousAmount) {
            }

            @Override
            public void onStateChange() {
                if (channel.state() == DataChannel.State.OPEN) {
                    sendLocalVideoState();
                }
            }

            @Override
            public void onMessage(DataChannel.Buffer buffer) {
                if (buffer == null || buffer.data == null) return;
                byte[] bytes = new byte[buffer.data.remaining()];
                buffer.data.get(bytes);
                var message = new String(bytes, StandardCharsets.UTF_8);
                if (!VIDEO_ENABLED_MSG.equals(message) && !VIDEO_DISABLED_MSG.equals(message)) return;
                boolean enabled = VIDEO_ENABLED_MSG.equals(message);
                remoteVideoEnabled = enabled;
                listeners.forEach(listener -> listener.onRemoteVideoEnabledChanged(enabled));
            }
        });
    }

    private synchronized void sendLocalVideoState() {
        var channel = mediaStateChannel;
        if (channel == null || channel.state() != DataChannel.State.OPEN) return;
        byte[] payload = (localVideoEnabled ? VIDEO_ENABLED_MSG : VIDEO_DISABLED_MSG)
                .getBytes(StandardCharsets.UTF_8);
        channel.send(new DataChannel.Buffer(ByteBuffer.wrap(payload), false));
    }

    private synchronized void closeMediaStateChannel() {
        if (mediaStateChannel != null) {
            mediaStateChannel.unregisterObserver();
            mediaStateChannel.close();
            mediaStateChannel.dispose();
            mediaStateChannel = null;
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

    @NotNull
    private PeerConnectionFactory requireFactory() {
        if (peerConnectionFactory == null) {
            throw new IllegalStateException("PeerConnectionFactory is not initialized");
        }
        return peerConnectionFactory;
    }
}
