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
 * Server-to-callee notification emitted when a call begins ringing.
 */
@Getter
@Accessors(fluent = true)
@AllArgsConstructor
@NoArgsConstructor(force = true, access = AccessLevel.PRIVATE)
@EqualsAndHashCode(callSuper = false)
@ToString
public final class IncomingCall extends SocketPayload<IncomingCall> {

    @NotNull
    private final UUID callId;

    @NotNull
    private final UUID from;

    @NotNull
    private final MediaType mediaType;

    @Nullable
    public static IncomingCall fromJson(@Nullable Object... args) {
        return SocketPayload.fromJson(IncomingCall.class, args);
    }

    @NotNull
    public CallSession toDomain(@NotNull UUID localUserId, long createdAtMillis) {
        return CallSession.incoming(callId, from, localUserId, mediaType, createdAtMillis);
    }
}
