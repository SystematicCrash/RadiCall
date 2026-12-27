package com.radicall.app.remote.webrtc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.domain.calls.MediaType;
import com.radicall.app.remote.dto.signaling.IceCandidate;
import com.radicall.app.remote.dto.signaling.SessionDescription;
import com.radicall.app.remote.socketio.SocketIoClient;
import com.radicall.app.remote.socketio.SocketIoEvent;

import org.jetbrains.annotations.NotNull;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.webrtc.IceCandidateErrorEvent;
import org.webrtc.MediaConstraints;
import org.webrtc.PeerConnection;
import org.webrtc.PeerConnectionFactory;
import org.webrtc.SdpObserver;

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
    private static final String OFFER_SDP = "v=0\r\no=- 1 2 IN IP4 127.0.0.1\r\n";
    private static final String ANSWER_SDP = "v=0\r\no=- 3 4 IN IP4 127.0.0.1\r\n";

    private FakeSocket fakeSocket;
    private SocketIoClient socketClient;
    private PeerConnectionFactory factory;
    private PeerConnection peerConnection;
    private LocalMediaSession mediaSession;
    private PeerConnection.Observer capturedObserver;
    private boolean lastAudioEnabled;
    private boolean lastVideoEnabled;
    private boolean failCreateOffer;
    private boolean failCreateAnswer;
    private boolean failSetLocal;
    private boolean failSetRemote;
    private WebRtcClient webRtcClient;

    @Before
    public void setUp() {
        socketClient = new SocketIoClient((uri, options) -> {
            fakeSocket = new FakeSocket(uri, options);
            return fakeSocket;
        });
        socketClient.connect("https://signaling.example.com");

        factory = mock(PeerConnectionFactory.class);

        when(factory.createPeerConnection(any(PeerConnection.RTCConfiguration.class), any(PeerConnection.Observer.class)))
                .thenAnswer(invocation -> {
                    capturedObserver = invocation.getArgument(1);
                    peerConnection = createMockPeerConnection();
                    return peerConnection;
                });

        webRtcClient = new WebRtcClient(
                socketClient,
                new WebRtcConfig(),
                factory,
                (pc, enableAudio, enableVideo) -> {
                    lastAudioEnabled = enableAudio;
                    lastVideoEnabled = enableVideo;
                    mediaSession = mock(LocalMediaSession.class);
                    return mediaSession;
                }
        );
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
        var captor = ArgumentCaptor.forClass(MediaConstraints.class);
        verify(peerConnection).createOffer(any(SdpObserver.class), captor.capture());
        assertEquals("false", captor.getValue().mandatory.get(1).getValue());
    }

    @Test
    public void initializePeerConnectionPassesStunServersToFactory() {
        webRtcClient.initializePeerConnection(CALL_ID);
        assertEquals(CALL_ID, webRtcClient.activeCallId());
        var configCaptor = ArgumentCaptor.forClass(PeerConnection.RTCConfiguration.class);
        verify(factory).createPeerConnection(configCaptor.capture(), any(PeerConnection.Observer.class));
        assertEquals(2, configCaptor.getValue().iceServers.size());
        assertTrue(configCaptor.getValue().iceServers.get(0).urls.contains("stun:stun.l.google.com:19302"));
    }

    @Test
    public void buildIceServersFallsBackToDefaultStunAndAppendsTurnWithCredentials() {
        var fallback = WebRtcConfig.buildIceServers(null, "  ", null, null);
        assertEquals(2, fallback.size());
        assertTrue(fallback.get(0).urls.contains("stun:stun.l.google.com:19302"));
        assertTrue(fallback.get(1).urls.contains("stun:stun1.l.google.com:19302"));

        var custom = WebRtcConfig.buildIceServers(
                " stun:stun.custom.example:3478 ",
                " turn:turn.custom.example:3478?transport=tcp ",
                " alice ",
                " secret-pass "
        );
        assertEquals(2, custom.size());
        assertTrue(custom.get(0).urls.contains("stun:stun.custom.example:3478"));
        assertTrue(custom.get(1).urls.contains("turn:turn.custom.example:3478?transport=tcp"));
        assertEquals("alice", custom.get(1).username);
        assertEquals(" secret-pass ", custom.get(1).password);

        var incompleteTurn = WebRtcConfig.buildIceServers(
                "stun:stun.custom.example:3478",
                "turn:turn.custom.example:3478",
                "alice",
                "  "
        );
        assertEquals(1, incompleteTurn.size());
        assertTrue(incompleteTurn.get(0).urls.contains("stun:stun.custom.example:3478"));
    }

    @Test
    public void initializePeerConnectionRefreshesIceServersFromUserPreferences() {
        var prefs = mock(UserPreferences.class);
        when(prefs.getStunUrl()).thenReturn("stun:stun.example.org:3478");
        when(prefs.getTurnUrl()).thenReturn("turns:turn.example.org:5349");
        when(prefs.getTurnUsername()).thenReturn("bob");
        when(prefs.getTurnCredential()).thenReturn("pw123");

        var clientWithPrefs = new WebRtcClient(
                socketClient,
                new WebRtcConfig(),
                factory,
                (pc, enableAudio, enableVideo) -> mock(LocalMediaSession.class),
                prefs
        );

        clientWithPrefs.initializePeerConnection(CALL_ID);

        var configCaptor = ArgumentCaptor.forClass(PeerConnection.RTCConfiguration.class);
        verify(factory).createPeerConnection(configCaptor.capture(), any(PeerConnection.Observer.class));
        var servers = configCaptor.getValue().iceServers;
        assertEquals(2, servers.size());
        assertTrue(servers.get(0).urls.contains("stun:stun.example.org:3478"));
        assertTrue(servers.get(1).urls.contains("turns:turn.example.org:5349"));
        assertEquals("bob", servers.get(1).username);
        assertEquals("pw123", servers.get(1).password);
    }

    @Test
    public void createOfferSetsLocalDescriptionAndEmitsOfferOverSocket() {
        List<SessionDescription> offered = new ArrayList<>();
        webRtcClient.registerListener(new WebRtcListener() {
            @Override
            public void onOfferCreated(@NotNull SessionDescription offer) {
                offered.add(offer);
            }
        });

        webRtcClient.initializePeerConnection(CALL_ID);
        webRtcClient.createOffer();

        var sdpCaptor = ArgumentCaptor.forClass(org.webrtc.SessionDescription.class);
        verify(peerConnection).setLocalDescription(any(SdpObserver.class), sdpCaptor.capture());
        assertEquals(org.webrtc.SessionDescription.Type.OFFER, sdpCaptor.getValue().type);

        assertEquals(1, fakeSocket.emittedEvents.size());
        var emitted = fakeSocket.emittedEvents.get(0);
        assertEquals(SocketIoEvent.OFFER.eventName(), emitted.eventName);
        var payload = (JSONObject) emitted.args[0];
        assertEquals(CALL_ID.toString(), payload.optString("callId"));
        assertEquals(OFFER_SDP, payload.optString("sdp"));
        assertEquals(1, offered.size());
    }

    @Test
    public void onIceCandidateEmitsCandidateOverSocketAndNotifiesListener() {
        List<IceCandidate> sentCandidates = new ArrayList<>();
        webRtcClient.registerListener(new WebRtcListener() {
            @Override
            public void onIceCandidateSent(@NotNull IceCandidate candidate) {
                sentCandidates.add(candidate);
            }
        });

        webRtcClient.initializePeerConnection(CALL_ID);
        assertNotNull(capturedObserver);

        var webrtcCandidate = new org.webrtc.IceCandidate(
                "audio",
                0,
                "candidate:1 1 UDP 2122252543 203.0.113.10 54321 typ srflx raddr 192.168.1.5 rport 54321"
        );
        capturedObserver.onIceCandidate(webrtcCandidate);

        assertEquals(1, fakeSocket.emittedEvents.size());
        var emitted = fakeSocket.emittedEvents.get(0);
        assertEquals(SocketIoEvent.ICE_CANDIDATE.eventName(), emitted.eventName);
        var payload = (JSONObject) emitted.args[0];
        assertEquals(CALL_ID.toString(), payload.optString("callId"));
        assertEquals("audio", payload.optString("sdpMid"));
        assertEquals(0, payload.optInt("sdpMLineIndex"));
        assertTrue(payload.optString("candidate").contains("typ srflx"));
        assertEquals(1, sentCandidates.size());
    }

    @Test
    public void createOfferBeforePeerConnectionThrowsAndDisposeCleansUp() {
        assertThrows(IllegalStateException.class, () -> webRtcClient.createOffer());

        webRtcClient.initializePeerConnection(CALL_ID);
        var firstConnection = peerConnection;
        assertNotNull(firstConnection);

        webRtcClient.dispose();
        verify(firstConnection).close();
        verify(firstConnection).dispose();
        verify(factory).dispose();
        assertNull(webRtcClient.activeCallId());
    }

    @Test
    public void createOfferFailureNotifiesErrorListener() {
        List<String> errors = new ArrayList<>();
        webRtcClient.registerListener(new WebRtcListener() {
            @Override
            public void onError(@NotNull String message) {
                errors.add(message);
            }
        });

        failCreateOffer = true;
        webRtcClient.initializePeerConnection(CALL_ID);
        webRtcClient.createOffer();

        assertFalse(errors.isEmpty());
        assertTrue(errors.get(0).contains("Failed to create SDP offer"));
        assertTrue(fakeSocket.emittedEvents.isEmpty());
    }

    @Test
    public void handleRemoteOfferSetsRemoteOfferCreatesAnswerAndEmitsAnswer() {
        List<SessionDescription> answers = new ArrayList<>();
        webRtcClient.registerListener(new WebRtcListener() {
            @Override
            public void onAnswerCreated(@NotNull SessionDescription answer) {
                answers.add(answer);
            }
        });

        webRtcClient.initializePeerConnection(CALL_ID);
        webRtcClient.handleRemoteOffer(OFFER_SDP);

        var remoteCaptor = ArgumentCaptor.forClass(org.webrtc.SessionDescription.class);
        verify(peerConnection).setRemoteDescription(any(SdpObserver.class), remoteCaptor.capture());
        assertEquals(org.webrtc.SessionDescription.Type.OFFER, remoteCaptor.getValue().type);

        var localCaptor = ArgumentCaptor.forClass(org.webrtc.SessionDescription.class);
        verify(peerConnection).setLocalDescription(any(SdpObserver.class), localCaptor.capture());
        assertEquals(org.webrtc.SessionDescription.Type.ANSWER, localCaptor.getValue().type);

        assertEquals(1, fakeSocket.emittedEvents.size());
        var emitted = fakeSocket.emittedEvents.get(0);
        assertEquals(SocketIoEvent.ANSWER.eventName(), emitted.eventName);
        assertEquals(1, answers.size());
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

        var added = new ArrayList<org.webrtc.IceCandidate>();
        when(peerConnection.addIceCandidate(any(org.webrtc.IceCandidate.class))).thenAnswer(inv -> {
            added.add(inv.getArgument(0));
            return true;
        });

        webRtcClient.handleRemoteAnswer(ANSWER_SDP);
        assertEquals(1, added.size());
        assertEquals("audio", added.get(0).sdpMid);

        assertTrue(webRtcClient.addIceCandidate(lateCandidate));
        assertEquals(2, added.size());
        assertEquals("video", added.get(1).sdpMid);
    }

    @Test
    public void handleRemoteAnswerSetsRemoteAnswerDescriptionAndNotifiesListener() {
        List<UUID> appliedCallIds = new ArrayList<>();
        webRtcClient.registerListener(new WebRtcListener() {
            @Override
            public void onRemoteAnswerApplied(@NotNull UUID callId) {
                appliedCallIds.add(callId);
            }
        });

        webRtcClient.initializePeerConnection(CALL_ID);
        webRtcClient.handleRemoteAnswer(ANSWER_SDP);

        var captor = ArgumentCaptor.forClass(org.webrtc.SessionDescription.class);
        verify(peerConnection).setRemoteDescription(any(SdpObserver.class), captor.capture());
        assertEquals(org.webrtc.SessionDescription.Type.ANSWER, captor.getValue().type);
        assertEquals(ANSWER_SDP, captor.getValue().description);
        assertEquals(List.of(CALL_ID), appliedCallIds);
    }

    @Test
    public void handleRemoteOfferAndAnswerFailuresNotifyErrorAndDoNotEmit() {
        List<String> errors = new ArrayList<>();
        List<UUID> appliedCallIds = new ArrayList<>();
        webRtcClient.registerListener(new WebRtcListener() {
            @Override
            public void onRemoteAnswerApplied(@NotNull UUID callId) {
                appliedCallIds.add(callId);
            }

            @Override
            public void onError(@NotNull String message) {
                errors.add(message);
            }
        });

        failSetRemote = true;
        webRtcClient.initializePeerConnection(CALL_ID);
        webRtcClient.handleRemoteOffer("offer-sdp");
        assertTrue(errors.get(0).contains("Failed to set remote SDP offer"));

        webRtcClient.handleRemoteAnswer("answer-sdp");
        assertTrue(appliedCallIds.isEmpty());
        assertTrue(errors.get(1).contains("Failed to set remote SDP answer"));

        failSetRemote = false;
        failCreateAnswer = true;
        webRtcClient.initializePeerConnection(CALL_ID);
        webRtcClient.handleRemoteOffer("offer-sdp");
        assertTrue(errors.get(2).contains("Failed to create SDP answer"));
        assertTrue(fakeSocket.emittedEvents.isEmpty());
    }

    @Test
    public void setLocalDescriptionFailureNotifiesErrorAndDoesNotEmitOfferOrAnswer() {
        List<String> errors = new ArrayList<>();
        webRtcClient.registerListener(new WebRtcListener() {
            @Override
            public void onError(@NotNull String message) {
                errors.add(message);
            }
        });

        failSetLocal = true;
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
        var firstConnection = peerConnection;

        webRtcClient.initializePeerConnection(call2Id);
        verify(firstConnection).close();
        verify(firstConnection).dispose();
        assertEquals(call2Id, webRtcClient.activeCallId());

        var added = new ArrayList<org.webrtc.IceCandidate>();
        when(peerConnection.addIceCandidate(any(org.webrtc.IceCandidate.class))).thenAnswer(inv -> {
            added.add(inv.getArgument(0));
            return true;
        });

        webRtcClient.handleRemoteAnswer(ANSWER_SDP);
        assertTrue(added.isEmpty());
    }

    @Test
    public void observerForwardsConnectionAndIceStatesAndIgnoresNullCallbacks() {
        List<PeerConnection.IceConnectionState> iceStates = new ArrayList<>();
        List<PeerConnection.PeerConnectionState> peerStates = new ArrayList<>();
        List<PeerConnection.IceGatheringState> gatheringStates = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        webRtcClient.registerListener(new WebRtcListener() {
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
        assertNotNull(capturedObserver);

        capturedObserver.onIceConnectionChange(null);
        capturedObserver.onConnectionChange(null);
        capturedObserver.onIceGatheringChange(null);
        capturedObserver.onIceCandidate(null);
        capturedObserver.onIceCandidateError(null);

        capturedObserver.onIceConnectionChange(PeerConnection.IceConnectionState.CONNECTED);
        capturedObserver.onConnectionChange(PeerConnection.PeerConnectionState.CONNECTED);
        capturedObserver.onIceGatheringChange(PeerConnection.IceGatheringState.COMPLETE);
        capturedObserver.onIceCandidateError(
                new IceCandidateErrorEvent("0.0.0.0", 0, "stun:stun.l.google.com:19302", 701, "STUN timeout")
        );

        assertEquals(List.of(PeerConnection.IceConnectionState.CONNECTED), iceStates);
        assertEquals(List.of(PeerConnection.PeerConnectionState.CONNECTED), peerStates);
        assertEquals(List.of(PeerConnection.IceGatheringState.COMPLETE), gatheringStates);
        assertEquals(1, errors.size());
        assertTrue(errors.get(0).contains("701"));
    }

    @Test
    public void unregisterListenerStopsNotificationsAndUninitializedCallsThrow() {
        List<SessionDescription> offers = new ArrayList<>();
        WebRtcListener listener = new WebRtcListener() {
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
        var audioSession = mediaSession;
        assertTrue(lastAudioEnabled);
        assertFalse(lastVideoEnabled);

        webRtcClient.initializePeerConnection(CALL_ID, MediaType.VIDEO);
        verify(audioSession).dispose();
        var videoSession = mediaSession;
        assertTrue(lastAudioEnabled);
        assertTrue(lastVideoEnabled);

        webRtcClient.setMicrophoneEnabled(false);
        webRtcClient.setCameraEnabled(false);
        webRtcClient.switchCamera();
        verify(videoSession).setAudioEnabled(false);
        verify(videoSession).setVideoEnabled(false);
        verify(videoSession).switchCamera();

        webRtcClient.closePeerConnection();
        verify(videoSession).dispose();
    }

    private PeerConnection createMockPeerConnection() {
        var mockPc = mock(PeerConnection.class);
        doAnswer(inv -> {
            SdpObserver observer = inv.getArgument(0);
            if (failCreateOffer) {
                observer.onCreateFailure("simulated offer failure");
            } else {
                observer.onCreateSuccess(
                        new org.webrtc.SessionDescription(org.webrtc.SessionDescription.Type.OFFER, OFFER_SDP)
                );
            }
            return null;
        }).when(mockPc).createOffer(any(SdpObserver.class), any(MediaConstraints.class));

        doAnswer(inv -> {
            SdpObserver observer = inv.getArgument(0);
            if (failCreateAnswer) {
                observer.onCreateFailure("simulated answer failure");
            } else {
                observer.onCreateSuccess(
                        new org.webrtc.SessionDescription(org.webrtc.SessionDescription.Type.ANSWER, ANSWER_SDP)
                );
            }
            return null;
        }).when(mockPc).createAnswer(any(SdpObserver.class), any(MediaConstraints.class));

        doAnswer(inv -> {
            SdpObserver observer = inv.getArgument(0);
            if (failSetLocal) {
                observer.onSetFailure("simulated setLocal failure");
            } else {
                observer.onSetSuccess();
            }
            return null;
        }).when(mockPc).setLocalDescription(any(SdpObserver.class), any(org.webrtc.SessionDescription.class));

        doAnswer(inv -> {
            SdpObserver observer = inv.getArgument(0);
            if (failSetRemote) {
                observer.onSetFailure("simulated setRemote failure");
            } else {
                observer.onSetSuccess();
            }
            return null;
        }).when(mockPc).setRemoteDescription(any(SdpObserver.class), any(org.webrtc.SessionDescription.class));

        return mockPc;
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
