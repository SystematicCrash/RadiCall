package com.radicall.app.domain.users;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Domain service contract for remote user presence actions and socket event listener registration.
 */
public interface UserRemoteService {

    /**
     * Listener notified of server-side user presence and connection lifecycle events.
     */
    interface Listener {

        /**
         * Called when the server broadcasts an updated list of online users.
         */
        default void onUsersUpdated(@NotNull List<User> users) {
        }

        /**
         * Called when the signaling connection disconnects from the server.
         */
        default void onDisconnected() {
        }
    }

    /**
     * Registers the local user's presence with the signaling server and caches them locally.
     */
    @Nullable
    default User registerUser(@NotNull UUID userId, @NotNull String displayName) {
        return registerUser(userId, displayName, null);
    }

    /**
     * Registers the local user's presence (with optional profile image) with the signaling server
     * and caches them locally.
     */
    @Nullable
    User registerUser(@NotNull UUID userId, @NotNull String displayName, @Nullable String image);

    /**
     * Registers immediately if connected, or queues the profile to register as soon as the
     * socket connection is established.
     */
    default void registerWhenConnected(
            @NotNull UUID userId, @NotNull String displayName, @Nullable String image
    ) {
        if (isConnected()) registerUser(userId, displayName, image);
    }

    /**
     * Returns the currently registered local user ID, or {@code null} if not registered.
     */
    @Nullable
    UUID currentUserId();

    /**
     * Returns whether the client currently has an active connection to the signaling server.
     */
    boolean isConnected();

    /**
     * Registers a listener to receive user presence and connection socket events.
     */
    void registerListener(@NotNull Listener listener);

    /**
     * Unregisters a previously registered user event listener.
     */
    void unregisterListener(@NotNull Listener listener);
}
