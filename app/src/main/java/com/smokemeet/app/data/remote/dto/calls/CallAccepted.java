package com.smokemeet.app.data.remote.dto.calls;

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
 * Server-to-caller notification emitted when the callee accepts a call.
 */
@Getter
@Accessors(fluent = true)
@AllArgsConstructor
@NoArgsConstructor(force = true, access = AccessLevel.PRIVATE)
@EqualsAndHashCode(callSuper = false)
@ToString
public final class CallAccepted extends SocketPayload<CallAccepted> {

    @NotNull
    private final UUID callId;

    @Nullable
    public static CallAccepted fromJson(@Nullable Object... args) {
        return SocketPayload.fromJson(CallAccepted.class, args);
    }
}
