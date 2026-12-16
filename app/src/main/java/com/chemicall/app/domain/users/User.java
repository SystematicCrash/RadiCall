package com.chemicall.app.domain.users;

import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Public user presence model broadcast via {@code users_update}.
 */
public record User(
        @NotNull UUID userId,
        @NotNull String displayName,
        boolean online
) {

    public static final int MAX_DISPLAY_NAME_LENGTH = 50;
}
