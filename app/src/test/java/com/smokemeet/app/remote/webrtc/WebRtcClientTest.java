package com.smokemeet.app.remote.webrtc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.smokemeet.app.domain.calls.MediaType;
import com.smokemeet.app.remote.dto.signaling.IceCandidate;
import com.smokemeet.app.remote.dto.signaling.SessionDescription;
import com.smokemeet.app.remote.socketio.SocketIoClient;
import com.smokemeet.app.remote.socketio.SocketIoEvent;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.webrtc.EglBase;
import org.webrtc.IceCandidateErrorEvent;
import org.webrtc.MediaConstraints;
import org.webrtc.MediaStreamTrack;
import org.webrtc.PeerConnection;
import org.webrtc.SdpObserver;
import org.webrtc.VideoTrack;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import io.socket.client.Ack;
import io.socket.client.IO;
import io.socket.client.Manager;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

public class WebRtcClientTest {

    private static final UUID CALL_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    private FakeSocket fakeSocket;
    private SocketIoClient socketClient;
    private FakeWebRtcBackend backend;
    private WebRtcClient webRtcClient;

    @Before
    public void setUp() {
        socketClient = new SocketIoClient((uri, options) -> {
            fakeSocket = new FakeSocket(uri, options);
            return fakeSocket;
        });
        socketClient.connect("https://signaling.example.com");

        backend = new FakeWebRtcBackend();
        webRtcClient = new WebRtcClient(socketClient, new WebRtcConfig(), backend);
    }

    @Test
    public void defaultIceServersIncludeStunServersAndRtcConfigurationUsesUnifiedPlan() {
        var iceServers = WebRtcConfig.defaultIceServers();
        assertEquals(2, iceServers.size());
        assertTrue(iceServers.get(0).urls.contains("stun:stun.l.google.com:19302"));
        assertTrue(iceServers.get(1).urls.contains("stun:stun1.l.google.com:19302"));

        var rtcConfig = WebRtcConfig.createRtcConfiguration(iceServers);
        assertEquals(PeerConnection.SdpSemantics.UNIFIED_PLAN, rtcConfig.sdpSemantics);
        assertEquals(PeerConnection.IceTransportsType.ALL, rtcConfig.iceTransportsType);
        assertEquals(2, rtcConfig.iceServers.size());
    }

    @Test
    public void webRtcConfigSupportsDeclarativeAudioOnlyVideoOnlyAndMediaTypeSetters() {
        var voipConfig = new WebRtcConfig()
                .setReceiveAudio(true)
                .setReceiveVideo(false);
        var voipConstraints = voipConfig.toMediaConstraints();
        assertEquals("OfferToReceiveAudio", voipConstraints.mandatory.get(0).getKey());
        assertEquals("true", voipConstraints.mandatory.get(0).getValue());
        assertEquals("OfferToReceiveVideo", voipConstraints.mandatory.get(1).getKey());
        assertEquals("false", voipConstraints.mandatory.get(1).getValue());

        var videoOnlyConfig = new WebRtcConfig()
                .setReceiveAudio(false)
                .setReceiveVideo(true);
        assertEquals("false", videoOnlyConfig.toMediaConstraints().mandatory.get(0).getValue());
        assertEquals("true", videoOnlyConfig.toMediaConstraints().mandatory.get(1).getValue());

        var audioMediaTypeConfig = new WebRtcConfig().setMediaType(MediaType.AUDIO);
        assertTrue(audioMediaTypeConfig.isReceiveAudio());
        assertFalse(audioMediaTypeConfig.isReceiveVideo());

        webRtcClient.setConfig(voipConfig);
        webRtcClient.initializePeerConnection(CALL_ID);
        webRtcClient.createOffer();
        assertEquals("false", backend.lastPeerConnection.lastOfferConstraints.mandatory.get(1).getValue());
    }

    @Test
    public void initializeIsIdempotentAndInitializePeerConnectionPassesStunServers() {
        webRtcClient.initialize();
        webRtcClient.initialize();
        assertEquals(1, backend.initializeCount);

        webRtcClient.initializePeerConnection(CALL_ID);
        assertEquals(CALL_ID, webRtcClient.activeCallId());
        assertNotNull(backend.lastPeerConnection);
        assertEquals(2, backend.lastIceServers.size());
        assertTrue(backend.lastIceServers.get(0).urls.contains("stun:stun.l.google.com:19302"));
    }

    @Test
    public void createOfferSetsLocalDescriptionAndEmitsOfferOverSocket() {
        List<SessionDescription> offered = new ArrayList<>();
        webRtcClient.registerListener(new WebRtcClient.Listener() {
            @Override
            public void onOfferCreated(@NotNull SessionDescription offer) {
                offered.add(offer);
            }
        });

        webRtcClient.initializePeerConnection(CALL_ID);
        webRtcClient.createOffer();

        var peerConnection = backend.lastPeerConnection;
        assertNotNull(peerConnection);
        assertNotNull(peerConnection.lastOfferConstraints);
        assertNotNull(peerConnection.lastLocalSdp);
        assertEquals(org.webrtc.SessionDescription.Type.OFFER, peerConnection.lastLocalSdp.type);

        assertEquals(1, fakeSocket.emittedEvents.size());
        var emitted = fakeSocket.emittedEvents.get(0);
        assertEquals(SocketIoEvent.OFFER.eventName(), emitted.eventName);
        var payload = (JSONObject) emitted.args[0];
        assertEquals(CALL_ID.toString(), payload.optString("callId"));
        assertEquals("v=0\r\no=- 1 2 IN IP4 127.0.0.1\r\n", payload.optString("sdp"));

        assertEquals(1, offered.size());
        assertEquals(CALL_ID, offered.get(0).callId());
    }

    @Test
    public void onIceCandidateEmitsCandidateOverSocketAndNotifiesListener() {
        List<IceCandidate> sentCandidates = new ArrayList<>();
        webRtcClient.registerListener(new WebRtcClient.Listener() {
            @Override
            public void onIceCandidateSent(@NotNull IceCandidate candidate) {
                sentCandidates.add(candidate);
            }
        });

        webRtcClient.initializePeerConnection(CALL_ID);
        assertNotNull(backend.lastObserver);

        var webrtcCandidate = new org.webrtc.IceCandidate(
                "audio",
                0,
                "candidate:1 1 UDP 2122252543 203.0.113.10 54321 typ srflx raddr 192.168.1.5 rport 54321"
        );
        backend.lastObserver.onIceCandidate(webrtcCandidate);

        assertEquals(1, fakeSocket.emittedEvents.size());
        var emitted = fakeSocket.emittedEvents.get(0);
        assertEquals(SocketIoEvent.ICE_CANDIDATE.eventName(), emitted.eventName);
        var payload = (JSONObject) emitted.args[0];
        assertEquals(CALL_ID.toString(), payload.optString("callId"));
        assertEquals("audio", payload.optString("sdpMid"));
        assertEquals(0, payload.optInt("sdpMLineIndex"));
        assertTrue(payload.optString("candidate").contains("typ srflx"));

        assertEquals(1, sentCandidates.size());
        assertEquals(CALL_ID, sentCandidates.get(0).callId());
    }

    @Test
    public void createOfferBeforePeerConnectionThrowsAndDisposeCleansUp() {
        assertThrows(IllegalStateException.class, () -> webRtcClient.createOffer());

        webRtcClient.initializePeerConnection(CALL_ID);
        var firstConnection = backend.lastPeerConnection;
        assertNotNull(firstConnection);

        webRtcClient.dispose();
        assertTrue(firstConnection.closed);
        assertTrue(firstConnection.disposed);
        assertTrue(backend.disposed);
        assertNull(webRtcClient.activeCallId());
    }

    @Test
    public void createOfferFailureNotifiesErrorListener() {
        List<String> errors = new ArrayList<>();
        webRtcClient.registerListener(new WebRtcClient.Listener() {
            @Override
            public void onError(@NotNull String message) {
                errors.add(message);
            }
        });

        backend.failCreateOffer = true;
        webRtcClient.initializePeerConnection(CALL_ID);
        webRtcClient.createOffer();

        assertFalse(errors.isEmpty());
        assertTrue(errors.get(0).contains("Failed to create SDP offer"));
        assertTrue(fakeSocket.emittedEvents.isEmpty());
    }

    @Test
    public void handleRemoteOfferSetsRemoteOfferCreatesAnswerAndEmitsAnswer() {
        List<SessionDescription> answers = new ArrayList<>();
        webRtcClient.registerListener(new WebRtcClient.Listener() {
            @Override
            public void onAnswerCreated(@NotNull SessionDescription answer) {
                answers.add(answer);
            }
        });

        webRtcClient.initializePeerConnection(CALL_ID);
        webRtcClient.handleRemoteOffer("v=0\r\no=- 1 2 IN IP4 127.0.0.1\r\n");

        var peerConnection = backend.lastPeerConnection;
        assertNotNull(peerConnection);
        assertNotNull(peerConnection.lastRemoteSdp);
        assertEquals(org.webrtc.SessionDescription.Type.OFFER, peerConnection.lastRemoteSdp.type);
        assertNotNull(peerConnection.lastAnswerConstraints);
        assertNotNull(peerConnection.lastLocalSdp);
        assertEquals(org.webrtc.SessionDescription.Type.ANSWER, peerConnection.lastLocalSdp.type);

        assertEquals(1, fakeSocket.emittedEvents.size());
        var emitted = fakeSocket.emittedEvents.get(0);
        assertEquals(SocketIoEvent.ANSWER.eventName(), emitted.eventName);
        var payload = (JSONObject) emitted.args[0];
        assertEquals(CALL_ID.toString(), payload.optString("callId"));
        assertEquals("v=0\r\no=- 3 4 IN IP4 127.0.0.1\r\n", payload.optString("sdp"));

        assertEquals(1, answers.size());
        assertEquals(CALL_ID, answers.get(0).callId());
    }

    @Test
    public void addIceCandidateBuffersBeforeRemoteDescriptionAndFlushesAfter() {
        var earlyCandidate = new IceCandidate(
                CALL_ID, "candidate:1 1 UDP 1 203.0.113.10 5000 typ srflx", "audio", 0
        );
        var lateCandidate = new IceCandidate(
                CALL_ID, "candidate:2 1 UDP 1 203.0.113.11 5001 typ srflx", "video", 1
        );
        assertFalse(webRtcClient.addIceCandidate(earlyCandidate));

        webRtcClient.initializePeerConnection(CALL_ID);
        assertTrue(webRtcClient.addIceCandidate(earlyCandidate));
        assertTrue(backend.lastPeerConnection.addedCandidates.isEmpty());

        webRtcClient.handleRemoteAnswer("v=0\r\no=- 3 4 IN IP4 127.0.0.1\r\n");
        assertEquals(1, backend.lastPeerConnection.addedCandidates.size());
        assertEquals("audio", backend.lastPeerConnection.addedCandidates.get(0).sdpMid);

        assertTrue(webRtcClient.addIceCandidate(lateCandidate));
        assertEquals(2, backend.lastPeerConnection.addedCandidates.size());
        assertEquals("video", backend.lastPeerConnection.addedCandidates.get(1).sdpMid);
    }

    @Test
    public void handleRemoteAnswerSetsRemoteAnswerDescriptionAndNotifiesListener() {
        List<UUID> appliedCallIds = new ArrayList<>();
        webRtcClient.registerListener(new WebRtcClient.Listener() {
            @Override
            public void onRemoteAnswerApplied(@NotNull UUID callId) {
                appliedCallIds.add(callId);
            }
        });

        webRtcClient.initializePeerConnection(CALL_ID);
        webRtcClient.handleRemoteAnswer("v=0\r\no=- 3 4 IN IP4 127.0.0.1\r\n");

        var peerConnection = backend.lastPeerConnection;
        assertNotNull(peerConnection);
        assertNotNull(peerConnection.lastRemoteSdp);
        assertEquals(org.webrtc.SessionDescription.Type.ANSWER, peerConnection.lastRemoteSdp.type);
        assertEquals("v=0\r\no=- 3 4 IN IP4 127.0.0.1\r\n", peerConnection.lastRemoteSdp.description);
        assertEquals(List.of(CALL_ID), appliedCallIds);
    }

    @Test
    public void handleRemoteOfferAndAnswerFailuresNotifyErrorAndDoNotEmit() {
        List<String> errors = new ArrayList<>();
        List<UUID> appliedCallIds = new ArrayList<>();
        webRtcClient.registerListener(new WebRtcClient.Listener() {
            @Override
            public void onRemoteAnswerApplied(@NotNull UUID callId) {
                appliedCallIds.add(callId);
            }

            @Override
            public void onError(@NotNull String message) {
                errors.add(message);
            }
        });

        backend.failSetRemoteDescription = true;
        webRtcClient.initializePeerConnection(CALL_ID);
        webRtcClient.handleRemoteOffer("offer-sdp");
        assertNull(backend.lastPeerConnection.lastAnswerConstraints);
        assertTrue(errors.get(0).contains("Failed to set remote SDP offer"));

        webRtcClient.handleRemoteAnswer("answer-sdp");
        assertTrue(appliedCallIds.isEmpty());
        assertTrue(errors.get(1).contains("Failed to set remote SDP answer"));

        backend.failSetRemoteDescription = false;
        backend.failCreateAnswer = true;
        webRtcClient.initializePeerConnection(CALL_ID);
        webRtcClient.handleRemoteOffer("offer-sdp");
        assertTrue(errors.get(2).contains("Failed to create SDP answer"));
        assertTrue(fakeSocket.emittedEvents.isEmpty());
    }

    @Test
    public void setLocalDescriptionFailureNotifiesErrorAndDoesNotEmitOfferOrAnswer() {
        List<String> errors = new ArrayList<>();
        webRtcClient.registerListener(new WebRtcClient.Listener() {
            @Override
            public void onError(@NotNull String message) {
                errors.add(message);
            }
        });

        backend.failSetLocalDescription = true;
        webRtcClient.initializePeerConnection(CALL_ID);
        webRtcClient.createOffer();
        webRtcClient.handleRemoteOffer("offer-sdp");

        assertEquals(2, errors.size());
        assertTrue(errors.get(0).contains("Failed to set local SDP offer"));
        assertTrue(errors.get(1).contains("Failed to set local SDP answer"));
        assertTrue(fakeSocket.emittedEvents.isEmpty());
    }

    @Test
    public void closePeerConnectionResetsPendingIceCandidatesAcrossCalls() {
        var call2Id = UUID.fromString("22222222-2222-2222-2222-222222222222");
        var staleCandidate = new IceCandidate(CALL_ID, "stale-cand", "audio", 0);

        webRtcClient.initializePeerConnection(CALL_ID);
        assertTrue(webRtcClient.addIceCandidate(staleCandidate));
        var firstConnection = backend.lastPeerConnection;

        webRtcClient.initializePeerConnection(call2Id);
        assertTrue(firstConnection.closed);
        assertTrue(firstConnection.disposed);
        assertEquals(call2Id, webRtcClient.activeCallId());

        webRtcClient.handleRemoteAnswer("v=0\r\no=- 3 4 IN IP4 127.0.0.1\r\n");
        assertTrue(backend.lastPeerConnection.addedCandidates.isEmpty());
    }

    @Test
    public void observerForwardsConnectionAndIceStatesAndIgnoresNullCallbacks() {
        List<PeerConnection.IceConnectionState> iceStates = new ArrayList<>();
        List<PeerConnection.PeerConnectionState> peerStates = new ArrayList<>();
        List<PeerConnection.IceGatheringState> gatheringStates = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        webRtcClient.registerListener(new WebRtcClient.Listener() {
            @Override
            public void onIceConnectionStateChanged(@NotNull PeerConnection.IceConnectionState state) {
                iceStates.add(state);
            }

            @Override
            public void onConnectionStateChanged(@NotNull PeerConnection.PeerConnectionState state) {
                peerStates.add(state);
            }

            @Override
            public void onIceGatheringStateChanged(@NotNull PeerConnection.IceGatheringState state) {
                gatheringStates.add(state);
            }

            @Override
            public void onError(@NotNull String message) {
                errors.add(message);
            }
        });

        webRtcClient.initializePeerConnection(CALL_ID);
        var observer = backend.lastObserver;
        assertNotNull(observer);

        observer.onIceConnectionChange(null);
        observer.onConnectionChange(null);
        observer.onIceGatheringChange(null);
        observer.onIceCandidate(null);
        observer.onIceCandidateError(null);

        observer.onIceConnectionChange(PeerConnection.IceConnectionState.CONNECTED);
        observer.onConnectionChange(PeerConnection.PeerConnectionState.CONNECTED);
        observer.onIceGatheringChange(PeerConnection.IceGatheringState.COMPLETE);
        observer.onIceCandidateError(new IceCandidateErrorEvent("0.0.0.0", 0, "stun:stun.l.google.com:19302", 701, "STUN timeout"));

        assertEquals(List.of(PeerConnection.IceConnectionState.CONNECTED), iceStates);
        assertEquals(List.of(PeerConnection.PeerConnectionState.CONNECTED), peerStates);
        assertEquals(List.of(PeerConnection.IceGatheringState.COMPLETE), gatheringStates);
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).contains("701"));
    }

    @Test
    public void unregisterListenerStopsNotificationsAndUninitializedCallsThrow() {
        List<SessionDescription> offers = new ArrayList<>();
        WebRtcClient.Listener listener = new WebRtcClient.Listener() {
            @Override
            public void onOfferCreated(@NotNull SessionDescription offer) {
                offers.add(offer);
            }
        };

        assertThrows(IllegalStateException.class, () -> webRtcClient.handleRemoteOffer("offer"));
        assertThrows(IllegalStateException.class, () -> webRtcClient.handleRemoteAnswer("answer"));

        webRtcClient.registerListener(listener);
        webRtcClient.unregisterListener(listener);
        webRtcClient.initializePeerConnection(CALL_ID);
        webRtcClient.createOffer();
        assertTrue(offers.isEmpty());
    }

    @Test
    public void mediaTypeControlsLocalMediaSessionAndMediaControlsDelegateCleanly() {
        webRtcClient.initializePeerConnection(CALL_ID, MediaType.AUDIO);
        var audioSession = backend.lastMediaSession;
        assertNotNull(audioSession);
        assertTrue(audioSession.audioEnabled);
        assertFalse(audioSession.videoEnabled);

        webRtcClient.initializePeerConnection(CALL_ID, MediaType.VIDEO);
        assertTrue(audioSession.disposed);
        var videoSession = backend.lastMediaSession;
        assertNotNull(videoSession);
        assertTrue(videoSession.audioEnabled);
        assertTrue(videoSession.videoEnabled);

        webRtcClient.setMicrophoneEnabled(false);
        webRtcClient.setCameraEnabled(false);
        webRtcClient.switchCamera();
        assertFalse(videoSession.currentAudioEnabled);
        assertFalse(videoSession.currentVideoEnabled);
        assertEquals(1, videoSession.switchCameraCount);

        webRtcClient.closePeerConnection();
        assertTrue(videoSession.disposed);
    }

    private static final class FakeWebRtcBackend implements WebRtcBackend {

        int initializeCount;
        boolean disposed;
        boolean failCreateOffer;
        boolean failCreateAnswer;
        boolean failSetLocalDescription;
        boolean failSetRemoteDescription;
        List<PeerConnection.IceServer> lastIceServers;
        PeerConnection.Observer lastObserver;
        FakeRtcPeerConnection lastPeerConnection;
        FakeLocalMediaSession lastMediaSession;

        @Override
        public void initialize() {
            initializeCount++;
        }

        @Override
        @Nullable
        public RtcPeerConnection createPeerConnection(
                @NotNull List<PeerConnection.IceServer> iceServers,
                @NotNull PeerConnection.Observer observer
        ) {
            this.lastIceServers = iceServers;
            this.lastObserver = observer;
            this.lastPeerConnection = new FakeRtcPeerConnection(
                    failCreateOffer,
                    failCreateAnswer,
                    failSetLocalDescription,
                    failSetRemoteDescription
            );
            return lastPeerConnection;
        }

        @Override
        @Nullable
        public LocalMediaSession startLocalMedia(
                @NotNull RtcPeerConnection peerConnection,
                boolean enableAudio,
                boolean enableVideo
        ) {
            this.lastMediaSession = new FakeLocalMediaSession(enableAudio, enableVideo);
            return lastMediaSession;
        }

        @Override
        @Nullable
        public EglBase.Context eglBaseContext() {
            return null;
        }

        @Override
        public void dispose() {
            disposed = true;
        }
    }

    private static final class FakeRtcPeerConnection implements RtcPeerConnection {

        private final boolean failCreateOffer;
        private final boolean failCreateAnswer;
        private final boolean failSetLocalDescription;
        private final boolean failSetRemoteDescription;
        MediaConstraints lastOfferConstraints;
        MediaConstraints lastAnswerConstraints;
        org.webrtc.SessionDescription lastLocalSdp;
        org.webrtc.SessionDescription lastRemoteSdp;
        final List<org.webrtc.IceCandidate> addedCandidates = new ArrayList<>();
        boolean closed;
        boolean disposed;

        private FakeRtcPeerConnection(
                boolean failCreateOffer,
                boolean failCreateAnswer,
                boolean failSetLocalDescription,
                boolean failSetRemoteDescription
        ) {
            this.failCreateOffer = failCreateOffer;
            this.failCreateAnswer = failCreateAnswer;
            this.failSetLocalDescription = failSetLocalDescription;
            this.failSetRemoteDescription = failSetRemoteDescription;
        }

        @Override
        public void addTrack(@NotNull MediaStreamTrack track, @NotNull List<String> streamIds) {
        }

        @Override
        public void createOffer(@NotNull SdpObserver observer, @NotNull MediaConstraints constraints) {
            this.lastOfferConstraints = constraints;
            if (failCreateOffer) {
                observer.onCreateFailure("simulated offer failure");
                return;
            }
            var sdp = new org.webrtc.SessionDescription(
                    org.webrtc.SessionDescription.Type.OFFER,
                    "v=0\r\no=- 1 2 IN IP4 127.0.0.1\r\n"
            );
            observer.onCreateSuccess(sdp);
        }

        @Override
        public void createAnswer(@NotNull SdpObserver observer, @NotNull MediaConstraints constraints) {
            this.lastAnswerConstraints = constraints;
            if (failCreateAnswer) {
                observer.onCreateFailure("simulated answer failure");
                return;
            }
            var sdp = new org.webrtc.SessionDescription(
                    org.webrtc.SessionDescription.Type.ANSWER,
                    "v=0\r\no=- 3 4 IN IP4 127.0.0.1\r\n"
            );
            observer.onCreateSuccess(sdp);
        }

        @Override
        public void setLocalDescription(
                @NotNull SdpObserver observer, @NotNull org.webrtc.SessionDescription sessionDescription
        ) {
            this.lastLocalSdp = sessionDescription;
            if (failSetLocalDescription) {
                observer.onSetFailure("simulated setLocal failure");
                return;
            }
            observer.onSetSuccess();
        }

        @Override
        public void setRemoteDescription(
                @NotNull SdpObserver observer, @NotNull org.webrtc.SessionDescription sessionDescription
        ) {
            this.lastRemoteSdp = sessionDescription;
            if (failSetRemoteDescription) {
                observer.onSetFailure("simulated setRemote failure");
                return;
            }
            observer.onSetSuccess();
        }

        @Override
        public boolean addIceCandidate(@NotNull org.webrtc.IceCandidate candidate) {
            addedCandidates.add(candidate);
            return true;
        }

        @Override
        public void close() {
            closed = true;
        }

        @Override
        public void dispose() {
            disposed = true;
        }
    }

    private static final class FakeLocalMediaSession implements LocalMediaSession {

        final boolean audioEnabled;
        final boolean videoEnabled;
        boolean currentAudioEnabled;
        boolean currentVideoEnabled;
        int switchCameraCount;
        boolean disposed;

        FakeLocalMediaSession(boolean audioEnabled, boolean videoEnabled) {
            this.audioEnabled = audioEnabled;
            this.videoEnabled = videoEnabled;
            this.currentAudioEnabled = audioEnabled;
            this.currentVideoEnabled = videoEnabled;
        }

        @Override
        @Nullable
        public VideoTrack localVideoTrack() {
            return null;
        }

        @Override
        public void setAudioEnabled(boolean enabled) {
            this.currentAudioEnabled = enabled;
        }

        @Override
        public void setVideoEnabled(boolean enabled) {
            this.currentVideoEnabled = enabled;
        }

        @Override
        public void switchCamera() {
            switchCameraCount++;
        }

        @Override
        public void dispose() {
            disposed = true;
        }
    }

    private record EmittedEvent(String eventName, Object[] args) {
    }

    private static final class FakeSocket extends Socket {

        final List<EmittedEvent> emittedEvents = new ArrayList<>();

        FakeSocket(@NotNull URI uri, @NotNull IO.Options options) {
            super(new Manager(uri, options), "/", options);
        }

        @Override
        public Socket connect() {
            return this;
        }

        @Override
        public boolean connected() {
            return true;
        }

        @Override
        public Emitter emit(String event, Object... args) {
            emittedEvents.add(new EmittedEvent(event, args));
            return this;
        }

        @Override
        public Emitter emit(String event, Object[] args, Ack ack) {
            emittedEvents.add(new EmittedEvent(event, args));
            return this;
        }
    }
}
