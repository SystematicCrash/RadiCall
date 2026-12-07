package com.smokemeet.app.data.remote.dto.calls;

import com.smokemeet.app.data.remote.dto.SocketPayload;
import com.smokemeet.app.domain.calls.CallSession;
import com.smokemeet.app.domain.calls.MediaType;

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
 * Client-to-server call initiation request payload.
 */
@Getter
@Accessors(fluent = true)
@AllArgsConstructor
@NoArgsConstructor(force = true, access = AccessLevel.PRIVATE)
@EqualsAndHashCode(callSuper = false)
@ToString
public final class MakeCallRequest extends SocketPayload<MakeCallRequest> {

    @NotNull
    private final UUID to;

    @NotNull
    private final MediaType mediaType;

    @Nullable
    public static MakeCallRequest fromJson(@Nullable Object... args) {
        return SocketPayload.fromJson(MakeCallRequest.class, args);
    }

    @NotNull
    public CallSession toDomain(@NotNull UUID callId, @NotNull UUID localUserId, long createdAtMillis) {
        return CallSession.outgoing(callId, localUserId, to, mediaType, createdAtMillis);
    }
}
