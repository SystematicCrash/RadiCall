package com.chemicall.app.data.local.users;

import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Upsert;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Data access object for the {@code users} table.
 */
@Dao
public interface UserDao {

    @Upsert
    void upsert(@NotNull UserEntity user);

    @Upsert
    void upsertAll(@NotNull List<UserEntity> users);

    @Nullable
    @Query("SELECT * FROM users WHERE user_id = :userId LIMIT 1")
    UserEntity findById(@NotNull UUID userId);

    @NotNull
    @Query("SELECT * FROM users ORDER BY display_name ASC")
    List<UserEntity> findAll();

    @NotNull
    @Query("SELECT * FROM users WHERE online = 1 ORDER BY display_name ASC")
    List<UserEntity> findOnlineUsers();

    @Query("UPDATE users SET online = 0")
    void markAllOffline();

    @Query("DELETE FROM users WHERE user_id = :userId")
    void deleteById(@NotNull UUID userId);

    @Query("DELETE FROM users")
    void deleteAll();
}
