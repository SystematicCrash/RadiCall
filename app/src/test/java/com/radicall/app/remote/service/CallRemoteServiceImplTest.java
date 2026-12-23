package com.radicall.app.remote.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.radicall.app.remote.dto.calls.CallAccepted;
import com.radicall.app.remote.dto.calls.CallEnded;
import com.radicall.app.remote.dto.calls.IncomingCall;
import com.radicall.app.remote.dto.signaling.IceCandidate;
import com.radicall.app.remote.dto.signaling.SessionDescription;
import com.radicall.app.remote.dto.signaling.SignalingAck;
import com.radicall.app.remote.dto.signaling.SignalingErrorCode;
import com.radicall.app.remote.socketio.SocketIoClient;
import com.radicall.app.remote.socketio.SocketIoEvent;
import com.radicall.app.remote.webrtc.WebRtcClient;
import com.radicall.app.domain.calls.CallDirection;
import com.radicall.app.domain.calls.CallOutcome;
import com.radicall.app.domain.calls.CallRemoteService;
import com.radicall.app.domain.calls.CallSession;
import com.radicall.app.domain.calls.CallSessionRepository;
import com.radicall.app.domain.calls.CallState;
import com.radicall.app.domain.calls.MediaType;
import com.radicall.app.domain.users.User;
import com.radicall.app.domain.users.UserRemoteService;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;

import io.socket.client.Ack;
import io.socket.client.IO;
import io.socket.client.Manager;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

/**
 * Unit tests for {@link CallRemoteServiceImpl}.
 */
public class CallRemoteServiceImplTest {

    private static final UUID ALICE_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID BOB_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID CHARLIE_ID = UUID.fromString("00000000-0000-4000-8000-000000000003");
    private static final UUID CALL_1_ID = UUID.fromString("00000000-0000-4000-8000-000000000011");
    private static final UUID CALL_2_ID = UUID.fromString("00000000-0000-4000-8000-000000000012");

    private FakeSocket fakeSocket;
    private SocketIoClient socketClient;
    private FakeWebRtcClient webRtcClient;
    private AtomicLong clock;
    private CallSessionRepository callSessionRepository;
    private CallRemoteService callRemoteService;

    @Before
    public void setUp() {
        clock = new AtomicLong(1000L);
        socketClient = new SocketIoClient((uri, options) -> {
            fakeSocket = new FakeSocket(uri, options);
            return fakeSocket;
        });
        webRtcClient = new FakeWebRtcClient(socketClient);
        callSessionRepository = new FakeCallSessionRepository();
        UserRemoteService userRemoteService = new StubUserRemoteService(ALICE_ID);
        callRemoteService = new CallRemoteServiceImpl(
                callSessionRepository,
                userRemoteService,
                socketClient,
                webRtcClient,
                clock::get
        );
    }

    @Test
    public void startAcceptAndEndCallCommandsEmitEventsAndPersistViaRepository() {
        socketClient.connect("http://192.168.1.10:3000");
        fakeSocket.ackResponder = (eventName, args) -> {
            if ("make_call".equals(eventName)) {
                return new Object[]{SignalingAck.success(CALL_1_ID).toJson()};
            }
            return new Object[]{SignalingAck.success().toJson()};
        };

        CallSession started = callRemoteService.startCall(ALICE_ID, BOB_ID, MediaType.VIDEO);
        assertEquals(
                new CallSession(
                        CALL_1_ID,
                        ALICE_ID,
                        BOB_ID,
                        CallDirection.OUTGOING,
                        MediaType.VIDEO,
                        CallState.RINGING,
                        null,
                        1000L,
                        null,
                        null
                ),
                started
        );
        assertEquals(started, callSessionRepository.getCallSessionById(CALL_1_ID));

        clock.set(2500L);
        CallSession accepted = callRemoteService.acceptCall(CALL_1_ID);
        assertEquals(CallState.ACCEPTED, accepted.state());
        assertEquals(Long.valueOf(2500L), accepted.acceptedAtMillis());
        assertEquals(accepted, callSessionRepository.getCallSessionById(CALL_1_ID));

        clock.set(7500L);
        CallSession ended = callRemoteService.endCall(CALL_1_ID);
        assertEquals(CallState.ENDED, ended.state());
        assertEquals(CallOutcome.ENDED, ended.outcome());
        assertEquals(5000L, ended.durationMillis());
        assertEquals(ended, callSessionRepository.getCallSessionById(CALL_1_ID));

        assertEquals(
                List.of("make_call", "accept_call", "end_call"),
                fakeSocket.emittedEvents.stream().map(EmittedEvent::eventName).toList()
        );
    }

    @Test
    public void rejectCancelAndFailedAcksUpdateRepositoryOnlyOnSuccess() {
        socketClient.connect("http://192.168.1.10:3000");
        var incoming = CallSession.incoming(
                CALL_1_ID, BOB_ID, ALICE_ID, MediaType.AUDIO, 1000L
        );
        var outgoing = CallSession.outgoing(
                CALL_2_ID, ALICE_ID, CHARLIE_ID, MediaType.VIDEO, 2000L
        );
        callSessionRepository.saveCallSession(incoming);
        callSessionRepository.saveCallSession(outgoing);

        fakeSocket.ackResponder = (eventName, args) ->
                new Object[]{SignalingAck.failure(SignalingErrorCode.INVALID_STATE).toJson()};
        assertNull(callRemoteService.rejectCall(CALL_1_ID));
        assertEquals(CallState.RINGING, callSessionRepository.getCallSessionById(CALL_1_ID).state());
        assertNull(callRemoteService.startCall(ALICE_ID, BOB_ID, MediaType.AUDIO));

        fakeSocket.ackResponder = (eventName, args) -> new Object[]{SignalingAck.success().toJson()};
        clock.set(3000L);
        CallSession rejected = callRemoteService.rejectCall(CALL_1_ID);
        assertEquals(CallOutcome.REJECTED, rejected.outcome());
        assertEquals(rejected, callSessionRepository.getCallSessionById(CALL_1_ID));

        clock.set(4000L);
        CallSession canceled = callRemoteService.cancelCall(CALL_2_ID);
        assertEquals(CallOutcome.CANCELED, canceled.outcome());
        assertEquals(canceled, callSessionRepository.getCallSessionById(CALL_2_ID));
    }

    @Test
    public void incomingCallAcceptedAndEndedEventsPersistAndNotifyListeners() {
        socketClient.connect("http://192.168.1.10:3000");

        List<String> events = new ArrayList<>();
        CallRemoteService.Listener listener = new CallRemoteService.Listener() {
            @Override
            public void onIncomingCall(@NotNull UUID callId, @NotNull UUID callerId, @NotNull MediaType mediaType) {
                events.add("incoming:" + callId + ":" + callerId + ":" + mediaType);
            }

            @Override
            public void onCallAccepted(@NotNull UUID callId) {
                events.add("accepted:" + callId);
            }

            @Override
            public void onCallEnded(@NotNull UUID callId, @NotNull CallOutcome outcome) {
                events.add("ended:" + callId + ":" + outcome);
            }
        };
        callRemoteService.registerListener(listener);

        clock.set(1500L);
        fakeSocket.dispatchIncoming(
                SocketIoEvent.INCOMING_CALL,
                new IncomingCall(CALL_1_ID, BOB_ID, MediaType.AUDIO).toJson()
        );
        CallSession persistedIncoming = callSessionRepository.getCallSessionById(CALL_1_ID);
        assertNotNull(persistedIncoming);
        assertEquals(CallDirection.INCOMING, persistedIncoming.direction());
        assertEquals(BOB_ID, persistedIncoming.callerId());
        assertEquals(ALICE_ID, persistedIncoming.calleeId());

        clock.set(2500L);
        fakeSocket.dispatchIncoming(
                SocketIoEvent.CALL_ACCEPTED, new CallAccepted(CALL_1_ID).toJson()
        );
        CallSession accepted = callSessionRepository.getCallSessionById(CALL_1_ID);
        assertEquals(CallState.ACCEPTED, accepted.state());
        assertEquals(Long.valueOf(2500L), accepted.acceptedAtMillis());
        assertEquals(List.of(CALL_1_ID), webRtcClient.initializedCallIds);
        assertEquals(1, webRtcClient.createOfferCount);

        fakeSocket.dispatchIncoming(
                SocketIoEvent.ANSWER,
                new SessionDescription(CALL_1_ID, "answer-sdp").toJson()
        );
        fakeSocket.dispatchIncoming(
                SocketIoEvent.ANSWER,
                new SessionDescription(CALL_2_ID, "stale-answer-sdp").toJson()
        );
        assertEquals(List.of("answer-sdp"), webRtcClient.handledAnswers);

        clock.set(6500L);
        fakeSocket.dispatchIncoming(
                SocketIoEvent.CALL_ENDED,
                new CallEnded(CALL_1_ID, CallOutcome.PEER_DISCONNECTED).toJson()
        );
        assertEquals(1, webRtcClient.closeCount);
        assertNull(webRtcClient.activeCallId());
        CallSession ended = callSessionRepository.getCallSessionById(CALL_1_ID);
        assertEquals(CallState.ENDED, ended.state());
        assertEquals(CallOutcome.PEER_DISCONNECTED, ended.outcome());
        assertEquals(4000L, ended.durationMillis());

        assertEquals(
                List.of(
                        "incoming:" + CALL_1_ID + ":" + BOB_ID + ":AUDIO",
                        "accepted:" + CALL_1_ID,
                        "ended:" + CALL_1_ID + ":PEER_DISCONNECTED"
                ),
                events
        );

        callRemoteService.unregisterListener(listener);
        fakeSocket.dispatchIncoming(
                SocketIoEvent.CALL_ENDED,
                new CallEnded(CALL_1_ID, CallOutcome.ENDED).toJson()
        );
        assertEquals(3, events.size());
    }

    @Test
    public void calleeAcceptInitializesPeerConnectionAndHandlesOfferAndIceCandidate() {
        socketClient.connect("http://192.168.1.10:3000");
        fakeSocket.ackResponder = (eventName, args) -> new Object[]{SignalingAck.success().toJson()};

        fakeSocket.dispatchIncoming(
                SocketIoEvent.INCOMING_CALL,
                new IncomingCall(CALL_2_ID, BOB_ID, MediaType.VIDEO).toJson()
        );
        callRemoteService.acceptCall(CALL_2_ID);

        assertEquals(List.of(CALL_2_ID), webRtcClient.initializedCallIds);
        assertEquals(0, webRtcClient.createOfferCount);

        fakeSocket.dispatchIncoming(
                SocketIoEvent.OFFER,
                new SessionDescription(CALL_2_ID, "offer-sdp").toJson()
        );
        assertEquals(List.of("offer-sdp"), webRtcClient.handledOffers);

        var candidate = new IceCandidate(CALL_2_ID, "cand", "video", 1);
        fakeSocket.dispatchIncoming(SocketIoEvent.ICE_CANDIDATE, candidate.toJson());
        assertEquals(List.of(candidate), webRtcClient.addedCandidates);
    }

    @Test
    public void failedAcceptDoesNotInitializeWebRtcAndEndCallClosesOnlyOnSuccess() {
        socketClient.connect("http://192.168.1.10:3000");
        fakeSocket.ackResponder = (eventName, args) ->
                new Object[]{SignalingAck.failure(SignalingErrorCode.INVALID_STATE).toJson()};

        assertNull(callRemoteService.acceptCall(CALL_2_ID));
        assertEquals(List.of(), webRtcClient.initializedCallIds);

        fakeSocket.ackResponder = (eventName, args) -> new Object[]{SignalingAck.success().toJson()};
        callRemoteService.acceptCall(CALL_2_ID);
        assertEquals(CALL_2_ID, webRtcClient.activeCallId());

        fakeSocket.ackResponder = (eventName, args) ->
                new Object[]{SignalingAck.failure(SignalingErrorCode.CALL_NOT_FOUND).toJson()};
        assertNull(callRemoteService.endCall(CALL_2_ID));
        assertEquals(0, webRtcClient.closeCount);
        assertEquals(CALL_2_ID, webRtcClient.activeCallId());

        fakeSocket.ackResponder = (eventName, args) -> new Object[]{SignalingAck.success().toJson()};
        callRemoteService.endCall(CALL_2_ID);
        assertEquals(1, webRtcClient.closeCount);
        assertNull(webRtcClient.activeCallId());
    }

    @Test
    public void staleOrMalformedSignalingEventsAreIgnoredWithoutTouchingActiveCall() {
        socketClient.connect("http://192.168.1.10:3000");
        fakeSocket.ackResponder = (eventName, args) -> new Object[]{SignalingAck.success().toJson()};
        callRemoteService.acceptCall(CALL_1_ID);

        fakeSocket.dispatchIncoming(
                SocketIoEvent.OFFER,
                new SessionDescription(CALL_2_ID, "stale-offer").toJson()
        );
        fakeSocket.dispatchIncoming(
                SocketIoEvent.ICE_CANDIDATE,
                new IceCandidate(CALL_2_ID, "stale-cand", "audio", 0).toJson()
        );
        fakeSocket.dispatchIncoming(
                SocketIoEvent.CALL_ENDED,
                new CallEnded(CALL_2_ID, CallOutcome.ENDED).toJson()
        );
        fakeSocket.dispatchIncoming(SocketIoEvent.OFFER, new JSONObject());
        fakeSocket.dispatchIncoming(SocketIoEvent.ANSWER, new JSONObject());
        fakeSocket.dispatchIncoming(SocketIoEvent.ICE_CANDIDATE, new JSONObject());

        assertEquals(List.of(), webRtcClient.handledOffers);
        assertEquals(List.of(), webRtcClient.handledAnswers);
        assertEquals(List.of(), webRtcClient.addedCandidates);
        assertEquals(0, webRtcClient.closeCount);
        assertEquals(CALL_1_ID, webRtcClient.activeCallId());
    }

    private record EmittedEvent(String eventName, Object[] args) {
    }

    private static final class FakeWebRtcClient extends WebRtcClient {

        final List<UUID> initializedCallIds = new ArrayList<>();
        final List<MediaType> initializedMediaTypes = new ArrayList<>();
        final List<String> handledOffers = new ArrayList<>();
        final List<String> handledAnswers = new ArrayList<>();
        final List<IceCandidate> addedCandidates = new ArrayList<>();
        int createOfferCount;
        int closeCount;
        @Nullable
        private UUID activeCallId;

        FakeWebRtcClient(@NotNull SocketIoClient socketClient) {
            super(socketClient);
        }

        @Override
        public synchronized void initializePeerConnection(
                @NotNull UUID callId, @NotNull MediaType mediaType
        ) {
            initializedMediaTypes.add(mediaType);
            initializePeerConnection(callId);
        }

        @Override
        public synchronized void initializePeerConnection(@NotNull UUID callId) {
            initializedCallIds.add(callId);
            activeCallId = callId;
        }

        @Override
        public synchronized void createOffer() {
            createOfferCount++;
        }

        @Override
        public synchronized void handleRemoteOffer(@NotNull String offerSdp) {
            handledOffers.add(offerSdp);
        }

        @Override
        public synchronized void handleRemoteAnswer(@NotNull String answerSdp) {
            handledAnswers.add(answerSdp);
        }

        @Override
        public synchronized boolean addIceCandidate(@NotNull IceCandidate candidate) {
            addedCandidates.add(candidate);
            return true;
        }

        @Override
        public synchronized void closePeerConnection() {
            closeCount++;
            activeCallId = null;
        }

        @Override
        @Nullable
        public synchronized UUID activeCallId() {
            return activeCallId;
        }
    }

    private static final class StubUserRemoteService implements UserRemoteService {

        private final UUID userId;

        StubUserRemoteService(@NotNull UUID userId) {
            this.userId = userId;
        }

        @Override
        @Nullable
        public User registerUser(@NotNull UUID userId, @NotNull String displayName, @Nullable String image) {
            return new User(userId, displayName, true, image);
        }

        @Override
        @Nullable
        public UUID currentUserId() {
            return userId;
        }

        @Override
        public boolean isConnected() {
            return true;
        }

        @Override
        public void registerListener(@NotNull Listener listener) {
        }

        @Override
        public void unregisterListener(@NotNull Listener listener) {
        }
    }

    private static final class FakeSocket extends Socket {

        final List<EmittedEvent> emittedEvents = new ArrayList<>();
        BiFunction<String, Object[], Object[]> ackResponder;
        boolean connected;

        FakeSocket(@NotNull URI uri, @NotNull IO.Options options) {
            super(new Manager(uri, options), "/", options);
        }

        @Override
        public Socket connect() {
            connected = true;
            return this;
        }

        @Override
        public Socket disconnect() {
            connected = false;
            return this;
        }

        @Override
        public boolean connected() {
            return connected;
        }

        @Override
        public Emitter emit(String event, Object... args) {
            emittedEvents.add(new EmittedEvent(event, args));
            return this;
        }

        @Override
        public Emitter emit(String event, Object[] args, Ack ack) {
            emittedEvents.add(new EmittedEvent(event, args));
            if (ack != null && ackResponder != null) {
                ack.call(ackResponder.apply(event, args));
            }
            return this;
        }

        void dispatchIncoming(@NotNull SocketIoEvent event, Object... args) {
            for (var listener : listeners(event.eventName())) {
                listener.call(args);
            }
        }
    }

    private static final class FakeCallSessionRepository implements CallSessionRepository {

        private final Map<UUID, CallSession> store = new LinkedHashMap<>();

        @Override
        public void saveCallSession(@NotNull CallSession callSession) {
            store.put(callSession.callId(), callSession);
        }

        @Override
        @Nullable
        public CallSession getCallSessionById(@NotNull UUID callId) {
            return store.get(callId);
        }

        @Override
        @NotNull
        public List<CallSession> getCallHistory() {
            return store.values().stream()
                    .sorted(Comparator.comparingLong(CallSession::createdAtMillis).reversed())
                    .toList();
        }

        @Override
        @NotNull
        public List<CallSession> getCallSessionsByState(@NotNull CallState state) {
            return getCallHistory().stream()
                    .filter(session -> session.state() == state)
                    .toList();
        }

        @Override
        @NotNull
        public List<CallSession> getCallSessionsByOutcome(@NotNull CallOutcome outcome) {
            return getCallHistory().stream()
                    .filter(session -> session.outcome() == outcome)
                    .toList();
        }

        @Override
        @NotNull
        public List<CallSession> getCallSessionsByParticipant(@NotNull UUID userId) {
            return getCallHistory().stream()
                    .filter(session -> userId.equals(session.callerId())
                            || userId.equals(session.calleeId()))
                    .toList();
        }

        @Override
        @NotNull
        public List<CallSession> getCallHistoryByDateRange(long fromMillis, long toMillis) {
            return getCallHistory().stream()
                    .filter(session -> session.createdAtMillis() >= fromMillis
                            && session.createdAtMillis() <= toMillis)
                    .toList();
        }

        @Override
        public void deleteCallSessionById(@NotNull UUID callId) {
            store.remove(callId);
        }

        @Override
        public void clearCallHistory() {
            store.clear();
        }
    }
}
