package com.radicall.app.domain.users;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Public user presence model broadcast via {@code users_update}.
 */
public record User(
        @NotNull UUID userId,
        @NotNull String displayName,
        boolean online,
        @Nullable String image
) {

    public static final int MAX_DISPLAY_NAME_LENGTH = 50;

    public User(@NotNull UUID userId, @NotNull String displayName, boolean online) {
        this(userId, displayName, online, null);
    }
}
