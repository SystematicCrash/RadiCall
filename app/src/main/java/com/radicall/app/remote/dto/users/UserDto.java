package com.radicall.app.remote.dto.users;

import com.radicall.app.remote.dto.SocketPayload;
import com.radicall.app.domain.users.User;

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
 * Wire DTO representing a public user in {@code users_update} payloads.
 */
@Getter
@Accessors(fluent = true)
@AllArgsConstructor
@NoArgsConstructor(force = true, access = AccessLevel.PRIVATE)
@EqualsAndHashCode(callSuper = false)
@ToString
public final class UserDto extends SocketPayload<UserDto> {

    @NotNull
    private final UUID userId;

    @NotNull
    private final String displayName;

    private final boolean online;

    @Nullable
    private final String image;

    public UserDto(@NotNull UUID userId, @NotNull String displayName, boolean online) {
        this(userId, displayName, online, null);
    }

    @Nullable
    public static UserDto fromJson(@Nullable Object... args) {
        return SocketPayload.fromJson(UserDto.class, args);
    }

    @NotNull
    public User toDomain() {
        return new User(userId, displayName, online, image);
    }
}
