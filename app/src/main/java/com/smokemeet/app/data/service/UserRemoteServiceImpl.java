package com.smokemeet.app.data.service;

import com.smokemeet.app.data.remote.dto.signaling.SignalingAck;
import com.smokemeet.app.data.remote.dto.users.RegisterRequest;
import com.smokemeet.app.data.remote.dto.users.UsersUpdate;
import com.smokemeet.app.data.remote.socket.SocketClient;
import com.smokemeet.app.data.remote.socket.SocketEvent;
import com.smokemeet.app.domain.users.User;
import com.smokemeet.app.domain.users.UserRemoteService;
import com.smokemeet.app.domain.users.UserRepository;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Socket.IO-backed {@link UserRemoteService} that persists server state through {@link UserRepository}.
 */
@Singleton
public class UserRemoteServiceImpl implements UserRemoteService {

    private final UserRepository userRepository;
    private final SocketClient socketClient;
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private volatile UUID currentUserId;

    @Inject
    public UserRemoteServiceImpl(@NotNull UserRepository userRepository, @NotNull SocketClient socketClient) {
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.socketClient = Objects.requireNonNull(socketClient, "socketClient must not be null");
        registerSocketListeners();
    }

    @Override
    @Nullable
    public User registerUser(@NotNull UUID userId, @NotNull String displayName) {
        Objects.requireNonNull(userId, "userId must not be null");
        var normalizedName = Objects.requireNonNull(
                displayName, "displayName must not be null"
        ).trim();
        SignalingAck ack = socketClient.emitForAck(
                SocketEvent.REGISTER, new RegisterRequest(userId, normalizedName)
        );
        if (!ack.ok()) {
            return null;
        }
        currentUserId = userId;
        var registeredUser = new User(userId, normalizedName, true);
        userRepository.saveUser(registeredUser);
        return registeredUser;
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
        socketClient.on(SocketEvent.USERS_UPDATE, args -> {
            var update = UsersUpdate.fromJson(args);
            if (update == null) {
                return;
            }
            List<User> users = update.toDomain();
            userRepository.markAllOffline();
            userRepository.saveUsers(users);
            for (var listener : listeners) {
                listener.onUsersUpdated(users);
            }
        });

        socketClient.on(SocketEvent.DISCONNECT, args -> {
            currentUserId = null;
            userRepository.markAllOffline();
            for (var listener : listeners) {
                listener.onDisconnected();
            }
        });
    }
}
