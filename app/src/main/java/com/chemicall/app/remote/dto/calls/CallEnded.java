package com.chemicall.app.remote.dto.calls;

import com.chemicall.app.remote.dto.SocketPayload;
import com.chemicall.app.domain.calls.CallOutcome;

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
 * Server-to-client notification emitted when a call finishes.
 */
@Getter
@Accessors(fluent = true)
@AllArgsConstructor
@NoArgsConstructor(force = true, access = AccessLevel.PRIVATE)
@EqualsAndHashCode(callSuper = false)
@ToString
public final class CallEnded extends SocketPayload<CallEnded> {

    @NotNull
    private final UUID callId;

    @NotNull
    private final CallOutcome reason;

    @Nullable
    public static CallEnded fromJson(@Nullable Object... args) {
        return SocketPayload.fromJson(CallEnded.class, args);
    }
}
