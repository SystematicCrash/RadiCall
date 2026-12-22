package com.radicall.app.remote.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.radicall.app.remote.dto.signaling.SignalingAck;
import com.radicall.app.remote.dto.signaling.SignalingErrorCode;
import com.radicall.app.remote.dto.users.UserDto;
import com.radicall.app.remote.dto.users.UsersUpdate;
import com.radicall.app.remote.socketio.SocketIoClient;
import com.radicall.app.remote.socketio.SocketIoEvent;
import com.radicall.app.remote.service.UserRemoteServiceImpl;
import com.radicall.app.domain.users.User;
import com.radicall.app.domain.users.UserRemoteService;
import com.radicall.app.domain.users.UserRepository;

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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;

import io.socket.client.Ack;
import io.socket.client.IO;
import io.socket.client.Manager;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

/**
 * Unit tests for {@link UserRemoteServiceImpl}.
 */
public class UserRemoteServiceImplTest {

    private static final UUID ALICE_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID BOB_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");

    private FakeSocket fakeSocket;
    private SocketIoClient socketClient;
    private UserRepository userRepository;
    private UserRemoteService userRemoteService;

    @Before
    public void setUp() {
        socketClient = new SocketIoClient((uri, options) -> {
            fakeSocket = new FakeSocket(uri, options);
            return fakeSocket;
        });
        userRepository = new FakeUserRepository();
        userRemoteService = new UserRemoteServiceImpl(userRepository, socketClient);
    }

    @Test
    public void registerUserEmitsRegisterPersistsViaRepositoryAndTracksCurrentUser() throws Exception {
        assertFalse(userRemoteService.isConnected());
        assertNull(userRemoteService.currentUserId());
        assertThrows(
                IllegalStateException.class, () -> userRemoteService.registerUser(ALICE_ID, "Alice")
        );

        socketClient.connect("http://192.168.1.10:3000");
        assertTrue(userRemoteService.isConnected());
        fakeSocket.ackResponder = (eventName, args) -> new Object[]{SignalingAck.success().toJson()};

        User registered = userRemoteService.registerUser(ALICE_ID, "  Alice  ");
        assertEquals(new User(ALICE_ID, "Alice", true), registered);
        assertEquals(ALICE_ID, userRemoteService.currentUserId());
        assertEquals(registered, userRepository.getUserById(ALICE_ID));
        assertEquals("register", fakeSocket.emittedEvents.get(0).eventName);
        var payload = (JSONObject) fakeSocket.emittedEvents.get(0).args[0];
        assertEquals(ALICE_ID.toString(), payload.getString("userId"));
        assertEquals("Alice", payload.getString("displayName"));

        fakeSocket.ackResponder = (eventName, args) ->
                new Object[]{SignalingAck.failure(SignalingErrorCode.DUPLICATE_USER).toJson()};
        assertNull(userRemoteService.registerUser(BOB_ID, "Bob"));
        assertNull(userRepository.getUserById(BOB_ID));
        assertEquals(ALICE_ID, userRemoteService.currentUserId());
    }

    @Test
    public void usersUpdateAndDisconnectSyncRepositoryAndNotifyRegisteredListeners() {
        socketClient.connect("http://192.168.1.10:3000");
        fakeSocket.ackResponder = (eventName, args) -> new Object[]{SignalingAck.success().toJson()};
        userRemoteService.registerUser(ALICE_ID, "Alice");

        List<List<User>> updates = new ArrayList<>();
        var disconnects = new AtomicInteger();
        UserRemoteService.Listener listener = new UserRemoteService.Listener() {
            @Override
            public void onUsersUpdated(@NotNull List<User> users) {
                updates.add(users);
            }

            @Override
            public void onDisconnected() {
                disconnects.incrementAndGet();
            }
        };
        userRemoteService.registerListener(listener);

        fakeSocket.dispatchIncoming(
                SocketIoEvent.USERS_UPDATE,
                new UsersUpdate(List.of(new UserDto(BOB_ID, "Bob", true))).toJson()
        );

        var expectedUsers = List.of(new User(BOB_ID, "Bob", true));
        assertEquals(expectedUsers, userRepository.getOnlineUsers());
        assertEquals(new User(ALICE_ID, "Alice", false), userRepository.getUserById(ALICE_ID));
        assertEquals(List.of(userRepository.getAllUsers()), updates);

        fakeSocket.dispatchIncoming(SocketIoEvent.DISCONNECT);
        assertNull(userRemoteService.currentUserId());
        assertEquals(List.of(), userRepository.getOnlineUsers());
        assertEquals(1, disconnects.get());

        userRemoteService.unregisterListener(listener);
        fakeSocket.dispatchIncoming(SocketIoEvent.DISCONNECT);
        assertEquals(1, disconnects.get());
    }

    @Test
    public void reconnectReRegistersLastProfileAndTriggersDirectorySync() {
        var service = new UserRemoteServiceImpl(userRepository, socketClient, Runnable::run);
        socketClient.connect("http://192.168.1.10:3000");
        fakeSocket.ackResponder = (eventName, args) -> new Object[]{SignalingAck.success().toJson()};

        service.registerUser(ALICE_ID, "Alice");
        assertEquals(1, fakeSocket.emittedEvents.size());

        fakeSocket.dispatchIncoming(SocketIoEvent.DISCONNECT);
        assertNull(service.currentUserId());

        fakeSocket.dispatchIncoming(SocketIoEvent.CONNECT);
        assertEquals(ALICE_ID, service.currentUserId());
        assertEquals(2, fakeSocket.emittedEvents.size());
        assertEquals("register", fakeSocket.emittedEvents.get(1).eventName);
    }

    @Test
    public void registerWhenConnectedQueuesProfileAndRegistersOnInitialConnect() {
        var service = new UserRemoteServiceImpl(userRepository, socketClient, Runnable::run);
        service.registerWhenConnected(ALICE_ID, "Alice", null);
        assertNull(service.currentUserId());

        socketClient.connect("http://192.168.1.10:3000");
        fakeSocket.ackResponder = (eventName, args) -> new Object[]{SignalingAck.success().toJson()};
        fakeSocket.dispatchIncoming(SocketIoEvent.CONNECT);

        assertEquals(ALICE_ID, service.currentUserId());
        assertEquals(1, fakeSocket.emittedEvents.size());
        assertEquals("register", fakeSocket.emittedEvents.get(0).eventName);
    }

    private record EmittedEvent(String eventName, Object[] args) {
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

    private static final class FakeUserRepository implements UserRepository {

        private final Map<UUID, User> store = new LinkedHashMap<>();

        @Override
        public void saveUser(@NotNull User user) {
            store.put(user.userId(), user);
        }

        @Override
        public void saveUsers(@NotNull List<User> users) {
            for (var user : users) {
                saveUser(user);
            }
        }

        @Override
        @Nullable
        public User getUserById(@NotNull UUID userId) {
            return store.get(userId);
        }

        @Override
        @NotNull
        public List<User> getAllUsers() {
            return store.values().stream()
                    .sorted(Comparator.comparing(User::displayName))
                    .toList();
        }

        @Override
        @NotNull
        public List<User> getOnlineUsers() {
            return store.values().stream()
                    .filter(User::online)
                    .sorted(Comparator.comparing(User::displayName))
                    .toList();
        }

        @Override
        public void markAllOffline() {
            for (var entry : store.entrySet()) {
                var user = entry.getValue();
                entry.setValue(new User(user.userId(), user.displayName(), false));
            }
        }

        @Override
        public void deleteUserById(@NotNull UUID userId) {
            store.remove(userId);
        }

        @Override
        public void deleteAllUsers() {
            store.clear();
        }
    }
}
