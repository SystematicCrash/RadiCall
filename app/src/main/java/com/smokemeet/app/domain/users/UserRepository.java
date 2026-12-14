package com.smokemeet.app.domain.users;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Domain repository contract for managing local user persistence.
 */
public interface UserRepository {

    /**
     * Persists or updates a user in local storage.
     */
    void saveUser(@NotNull User user);

    /**
     * Persists or updates multiple users in local storage.
     */
    void saveUsers(@NotNull List<User> users);

    /**
     * Finds a cached user by ID, or returns {@code null} if not present.
     */
    @Nullable
    User getUserById(@NotNull UUID userId);

    /**
     * Returns all locally cached users.
     */
    @NotNull
    List<User> getAllUsers();

    /**
     * Returns all locally cached users currently marked online.
     */
    @NotNull
    List<User> getOnlineUsers();

    /**
     * Marks all cached users as offline in local storage.
     */
    void markAllOffline();

    /**
     * Removes a cached user by ID from local storage.
     */
    void deleteUserById(@NotNull UUID userId);

    /**
     * Clears all cached users from local storage.
     */
    void deleteAllUsers();
}
