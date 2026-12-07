package com.smokemeet.app.data.remote.dto.users;

import com.smokemeet.app.data.remote.dto.SocketPayload;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * Client-to-server presence registration command payload.
 */
@Getter
@Accessors(fluent = true)
@AllArgsConstructor
@NoArgsConstructor(force = true, access = AccessLevel.PRIVATE)
@EqualsAndHashCode(callSuper = false)
@ToString
public final class RegisterRequest extends SocketPayload<RegisterRequest> {

    public static final int MAX_DISPLAY_NAME_LENGTH = 50;

    @NotNull
    private final UUID userId;

    @NotNull
    private final String displayName;

    @Nullable
    public static RegisterRequest fromJson(@Nullable Object... args) {
        return SocketPayload.fromJson(RegisterRequest.class, args);
    }
}
