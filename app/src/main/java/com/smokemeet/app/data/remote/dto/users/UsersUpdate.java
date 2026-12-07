package com.smokemeet.app.data.remote.dto.users;

import com.smokemeet.app.data.remote.dto.SocketPayload;
import com.smokemeet.app.domain.users.User;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * Server-to-client snapshot DTO of currently registered online users.
 */
@Getter
@Accessors(fluent = true)
@AllArgsConstructor
@NoArgsConstructor(force = true, access = AccessLevel.PRIVATE)
@EqualsAndHashCode(callSuper = false)
@ToString
public final class UsersUpdate extends SocketPayload<UsersUpdate> {

    @NotNull
    private final List<UserDto> users;

    @Nullable
    public static UsersUpdate fromJson(@Nullable Object... args) {
        return SocketPayload.fromJson(UsersUpdate.class, args);
    }

    @NotNull
    public List<User> toDomain() {
        List<User> mapped = new ArrayList<>(users.size());
        for (var user : users) {
            mapped.add(user.toDomain());
        }
        return Collections.unmodifiableList(mapped);
    }
}
