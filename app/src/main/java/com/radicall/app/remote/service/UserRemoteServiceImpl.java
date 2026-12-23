package com.radicall.app.remote.service;

import com.radicall.app.domain.users.User;
import com.radicall.app.domain.users.UserRemoteService;
import com.radicall.app.domain.users.UserRepository;
import com.radicall.app.remote.dto.signaling.SignalingAck;
import com.radicall.app.remote.dto.users.RegisterRequest;
import com.radicall.app.remote.dto.users.UsersUpdate;
import com.radicall.app.remote.socketio.SocketIoClient;
import com.radicall.app.remote.socketio.SocketIoEvent;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Socket.IO-backed {@link UserRemoteService} that persists server state through {@link UserRepository}.
 */
@Singleton
public class UserRemoteServiceImpl implements UserRemoteService {

    private final UserRepository userRepository;
    private final SocketIoClient socketClient;
    private final Executor executor;
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private volatile UUID currentUserId;
    private volatile User lastRegisteredUser;

    @Inject
    public UserRemoteServiceImpl(@NotNull UserRepository userRepository, @NotNull SocketIoClient socketClient) {
        this(userRepository, socketClient, Executors.newSingleThreadExecutor());
    }

    UserRemoteServiceImpl(
            @NotNull UserRepository userRepository,
            @NotNull SocketIoClient socketClient,
            @NotNull Executor reconnectExecutor
    ) {
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        this.executor = Objects.requireNonNull(
                reconnectExecutor, "reconnectExecutor must not be null"
        );
        registerSocketListeners();
    }

    @Override
    @Nullable
    public User registerUser(@NotNull UUID userId, @NotNull String displayName, @Nullable String image) {
        Objects.requireNonNull(userId, "userId must not be null");
        var normalizedName = Objects.requireNonNull(
                displayName, "displayName must not be null"
        ).trim();
        var normalizedImage = image != null && !image.isBlank() ? image : null;
        SignalingAck ack = socketClient.emitForAck(
                SocketIoEvent.REGISTER, new RegisterRequest(userId, normalizedName)
        );
        if (!ack.ok()) return null;
        currentUserId = userId;
        var registeredUser = new User(userId, normalizedName, true, normalizedImage);
        lastRegisteredUser = registeredUser;
        userRepository.saveUser(registeredUser);
        return registeredUser;
    }

    @Override
    public void registerWhenConnected(
            @NotNull UUID userId, @NotNull String displayName, @Nullable String image
    ) {
        Objects.requireNonNull(userId, "userId must not be null");
        var normalizedName = Objects.requireNonNull(
                displayName, "displayName must not be null"
        ).trim();
        var normalizedImage = image != null && !image.isBlank() ? image : null;
        lastRegisteredUser = new User(userId, normalizedName, true, normalizedImage);
        if (isConnected()) {
            registerUser(userId, normalizedName, normalizedImage);
        }
    }

    @Override
    @Nullable
    public UUID currentUserId() {
        return currentUserId;
    }

    @Override
    public boolean isConnected() {
        return socketClient.isConnected();
    }

    @Override
    public void registerListener(@NotNull Listener listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        if (!listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    @Override
    public void unregisterListener(@NotNull Listener listener) {
        Objects.requireNonNull(listener, "listener must not be null");
        listeners.remove(listener);
    }

    private void registerSocketListeners() {
        socketClient.on(SocketIoEvent.CONNECT, args -> onSocketConnected());
        socketClient.on(SocketIoEvent.USERS_UPDATE, this::onUsersUpdateReceived);
        socketClient.on(SocketIoEvent.DISCONNECT, args -> onSocketDisconnected());
    }

    private void onSocketConnected() {
        var profile = lastRegisteredUser;
        if (profile == null || currentUserId != null) return;
        executor.execute(() -> {
            try {
                registerUser(profile.userId(), profile.displayName(), profile.image());
            } catch (RuntimeException ignored) {
                // Keep cached state intact if re-registration fails during reconnect.
            }
        });
    }

    private void onUsersUpdateReceived(@NotNull Object[] args) {
        var update = UsersUpdate.fromJson(args);
        if (update == null) {
            return;
        }
        List<User> users = update.toDomain();
        userRepository.markAllOffline();
        userRepository.saveUsers(users);
        var persistedUsers = userRepository.getAllUsers();
        for (var listener : listeners) {
            listener.onUsersUpdated(persistedUsers);
        }
    }

    private void onSocketDisconnected() {
        currentUserId = null;
        userRepository.markAllOffline();
        for (var listener : listeners) {
            listener.onDisconnected();
        }
    }
}
