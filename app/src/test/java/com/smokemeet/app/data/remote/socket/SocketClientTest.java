package com.smokemeet.app.data.remote.socket;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.smokemeet.app.data.remote.dto.SocketPayload;
import com.smokemeet.app.data.remote.dto.calls.CallAccepted;
import com.smokemeet.app.data.remote.dto.calls.CallActionRequest;
import com.smokemeet.app.data.remote.dto.calls.CallEnded;
import com.smokemeet.app.data.remote.dto.calls.IncomingCall;
import com.smokemeet.app.data.remote.dto.calls.MakeCallRequest;
import com.smokemeet.app.data.remote.dto.health.HealthStatus;
import com.smokemeet.app.data.remote.dto.signaling.IceCandidate;
import com.smokemeet.app.data.remote.dto.signaling.SessionDescription;
import com.smokemeet.app.data.remote.dto.signaling.SignalingAck;
import com.smokemeet.app.data.remote.dto.signaling.SignalingErrorCode;
import com.smokemeet.app.data.remote.dto.users.RegisterRequest;
import com.smokemeet.app.data.remote.dto.users.UserDto;
import com.smokemeet.app.data.remote.dto.users.UsersUpdate;
import com.smokemeet.app.domain.calls.CallOutcome;
import com.smokemeet.app.domain.calls.MediaType;

import org.jetbrains.annotations.NotNull;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;

import io.socket.client.Ack;
import io.socket.client.IO;
import io.socket.client.Manager;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

/**
 * Unit tests for {@link SocketClient}, {@link SocketEvent}, and {@link SocketPayload}.
 */
public class SocketClientTest {

    private static final UUID USER_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID CALL_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");

    @Test
    public void connectEmitListenAndDisconnectUseSocketEventsAndPayloads() throws Exception {
        var createdSockets = new ArrayList<FakeSocket>();
        var client = new SocketClient((uri, options) -> {
            var fakeSocket = new FakeSocket(uri, options);
            createdSockets.add(fakeSocket);
            return fakeSocket;
        });

        assertFalse(client.isConnected());
        assertThrows(IllegalStateException.class, () -> client.emit(SocketEvent.REGISTER));

        // Listeners registered before connect() attach automatically when connect() runs.
        var preConnectedEvents = new AtomicInteger();
        client.on(SocketEvent.CONNECT, args -> preConnectedEvents.incrementAndGet());

        client.connect("http://192.168.1.10:3000");
        assertEquals(1, createdSockets.size());
        var socket = createdSockets.get(0);
        assertEquals(URI.create("http://192.168.1.10:3000"), socket.uri);
        assertTrue(client.isConnected());
        socket.dispatchIncoming(SocketEvent.CONNECT);
        assertEquals(1, preConnectedEvents.get());

        // Connecting again to the same active URL reuses the existing socket.
        client.connect("http://192.168.1.10:3000");
        assertEquals(1, createdSockets.size());

        var register = new RegisterRequest(USER_ID, "Alice");
        client.emit(SocketEvent.REGISTER, register);
        assertEquals(1, socket.emittedEvents.size());
        var emittedRegister = socket.emittedEvents.get(0);
        assertEquals("register", emittedRegister.eventName);
        var registerJson = (JSONObject) emittedRegister.args[0];
        assertEquals(USER_ID.toString(), registerJson.getString("userId"));
        assertEquals("Alice", registerJson.getString("displayName"));

        Ack ack = args -> {
        };
        var makeCall = new MakeCallRequest(USER_ID, MediaType.VIDEO);
        client.emit(SocketEvent.MAKE_CALL, makeCall, ack);
        var emittedCall = socket.emittedEvents.get(1);
        assertEquals("make_call", emittedCall.eventName);
        assertEquals(ack, emittedCall.ack);
        var makeCallJson = (JSONObject) emittedCall.args[0];
        assertEquals(USER_ID.toString(), makeCallJson.getString("to"));
        assertEquals("VIDEO", makeCallJson.getString("mediaType"));

        client.emit(SocketEvent.PING_TEST, new JSONObject());
        assertEquals("ping_test", socket.emittedEvents.get(2).eventName);
        assertEquals(0, ((JSONObject) socket.emittedEvents.get(2).args[0]).length());

        client.emit(SocketEvent.CONNECT);
        assertEquals(Socket.EVENT_CONNECT, socket.emittedEvents.get(3).eventName);
        assertEquals(0, socket.emittedEvents.get(3).args.length);

        Emitter.Listener listener = args -> {
        };
        client.on(SocketEvent.INCOMING_CALL, listener);
        assertTrue(socket.hasListeners(SocketEvent.INCOMING_CALL.eventName()));
        client.off(SocketEvent.INCOMING_CALL, listener);
        assertFalse(socket.hasListeners(SocketEvent.INCOMING_CALL.eventName()));

        client.on(SocketEvent.USERS_UPDATE, listener);
        client.off(SocketEvent.USERS_UPDATE);
        assertFalse(socket.hasListeners(SocketEvent.USERS_UPDATE.eventName()));

        client.disconnect();
        assertFalse(client.isConnected());
        assertTrue(socket.disconnected);
        assertTrue(socket.listenersCleared);
    }

    @Test
    public void emitForAckParsesSuccessAndFailureAcknowledgements() throws Exception {
        FakeSocket[] holder = new FakeSocket[1];
        var client = new SocketClient((uri, options) -> {
            var fakeSocket = new FakeSocket(uri, options);
            fakeSocket.ackResponder = (eventName, args) -> {
                if ("make_call".equals(eventName)) {
                    return new Object[]{SignalingAck.success(CALL_ID).toJson()};
                }
                return new Object[]{SignalingAck.failure(SignalingErrorCode.USER_BUSY).toJson()};
            };
            holder[0] = fakeSocket;
            return fakeSocket;
        });

        assertThrows(
                IllegalStateException.class,
                () -> client.emitForAck(SocketEvent.REGISTER, new RegisterRequest(USER_ID, "Alice"))
        );

        client.connect("http://192.168.1.10:3000");

        SignalingAck success = client.emitForAck(
                SocketEvent.MAKE_CALL, new MakeCallRequest(USER_ID, MediaType.AUDIO)
        );
        assertTrue(success.ok());
        assertEquals(CALL_ID, success.callId());
        assertNull(success.code());

        SignalingAck failure = client.emitForAck(
                SocketEvent.ACCEPT_CALL, new CallActionRequest(CALL_ID)
        );
        assertFalse(failure.ok());
        assertEquals(SignalingErrorCode.USER_BUSY, failure.code());

        holder[0].ackResponder = null;
        assertThrows(
                IllegalStateException.class,
                () -> client.emitForAck(SocketEvent.PING_TEST, new JSONObject(), 25L)
        );
    }

    @Test
    public void connectValidatesUrlAndReconnectsWhenUrlChanges() {
        var createdSockets = new ArrayList<FakeSocket>();
        var client = new SocketClient((uri, options) -> {
            var fakeSocket = new FakeSocket(uri, options);
            createdSockets.add(fakeSocket);
            return fakeSocket;
        });

        assertThrows(IllegalArgumentException.class, () -> client.connect("   "));
        assertThrows(IllegalArgumentException.class, () -> client.connect("not-a-valid-url"));

        client.connect("http://10.0.2.2:3000");
        client.connect("http://10.0.2.3:3000");

        assertEquals(2, createdSockets.size());
        assertTrue(createdSockets.get(0).disconnected);
        assertTrue(createdSockets.get(1).connected);
    }

    @Test
    public void socketPayloadImplementationsSerializeExpectedJson() throws Exception {
        var candidate = new IceCandidate(CALL_ID, "candidate:1 1 UDP 123", null, 0);
        var candidateJson = candidate.toJson();

        assertEquals(CALL_ID.toString(), candidateJson.getString("callId"));
        assertEquals("candidate:1 1 UDP 123", candidateJson.getString("candidate"));
        assertTrue(candidateJson.has("sdpMid"));
        assertTrue(candidateJson.isNull("sdpMid"));
        assertEquals(0, candidateJson.getInt("sdpMLineIndex"));

        var actionJson = new CallActionRequest(CALL_ID).toJson();
        assertEquals(CALL_ID.toString(), actionJson.getString("callId"));

        var sdpJson = new SessionDescription(CALL_ID, "v=0").toJson();
        assertEquals(CALL_ID.toString(), sdpJson.getString("callId"));
        assertEquals("v=0", sdpJson.getString("sdp"));
    }

    @Test
    public void socketPayloadParsesIncomingPayloadsAndRejectsInvalidOnes() throws Exception {
        var expectedUsersUpdate = new UsersUpdate(List.of(new UserDto(USER_ID, "Alice", true)));
        UsersUpdate usersUpdate = UsersUpdate.fromJson(expectedUsersUpdate.toJson());
        assertNotNull(usersUpdate);
        assertEquals(expectedUsersUpdate.users(), usersUpdate.users());

        var expectedIncoming = new IncomingCall(CALL_ID, USER_ID, MediaType.VIDEO);
        assertEquals(expectedIncoming, IncomingCall.fromJson(expectedIncoming.toJson()));

        var expectedAccepted = new CallAccepted(CALL_ID);
        assertEquals(expectedAccepted, CallAccepted.fromJson(expectedAccepted.toJson()));

        var expectedEnded = new CallEnded(CALL_ID, CallOutcome.TIMEOUT);
        assertEquals(expectedEnded, CallEnded.fromJson(expectedEnded.toJson()));

        var expectedSdp = new SessionDescription(CALL_ID, "v=0");
        assertEquals(expectedSdp, SessionDescription.fromJson(expectedSdp.toJson()));

        var expectedCandidate = new IceCandidate(CALL_ID, "cand:1", null, 0);
        assertEquals(expectedCandidate, IceCandidate.fromJson(expectedCandidate.toJson()));

        assertNull(IncomingCall.fromJson(new JSONObject().put("callId", "bad-uuid")));
        assertNull(IceCandidate.fromJson(
                new JSONObject()
                        .put("callId", CALL_ID.toString())
                        .put("candidate", "cand:1")
                        .put("sdpMLineIndex", JSONObject.NULL)
        ));
        assertEquals(
                new CallAccepted(CALL_ID),
                CallAccepted.fromJson("{\"callId\":\"" + CALL_ID + "\",\"extra\":123}")
        );
        assertEquals(new HealthStatus("OK"), HealthStatus.fromJson("{\"status\":\"OK\"}"));
        assertNull(HealthStatus.fromJson("{invalid"));
        assertEquals(
                SignalingAck.success(),
                SignalingAck.fromAck("{\"ok\":true,\"code\":null,\"callId\":null}")
        );
        assertEquals(
                SignalingAck.failure(SignalingErrorCode.INVALID_PAYLOAD),
                SignalingAck.fromAck()
        );
    }

    private record EmittedEvent(String eventName, Object[] args, Ack ack) {
    }

    private static final class FakeSocket extends Socket {

        final URI uri;
        final List<EmittedEvent> emittedEvents = new ArrayList<>();
        BiFunction<String, Object[], Object[]> ackResponder;
        boolean connected;
        boolean disconnected;
        boolean listenersCleared;

        FakeSocket(@NotNull URI uri, @NotNull IO.Options options) {
            super(new Manager(uri, options), "/", options);
            this.uri = uri;
        }

        @Override
        public Socket connect() {
            connected = true;
            return this;
        }

        @Override
        public Socket disconnect() {
            connected = false;
            disconnected = true;
            return this;
        }

        @Override
        public boolean connected() {
            return connected;
        }

        @Override
        public Emitter emit(String event, Object... args) {
            emittedEvents.add(new EmittedEvent(event, args, null));
            return this;
        }

        @Override
        public Emitter emit(String event, Object[] args, Ack ack) {
            emittedEvents.add(new EmittedEvent(event, args, ack));
            if (ack != null && ackResponder != null) {
                ack.call(ackResponder.apply(event, args));
            }
            return this;
        }

        @Override
        public Emitter off() {
            listenersCleared = true;
            return super.off();
        }

        void dispatchIncoming(@NotNull SocketEvent event, Object... args) {
            for (Emitter.Listener listener : listeners(event.eventName())) {
                listener.call(args);
            }
        }
    }
}
