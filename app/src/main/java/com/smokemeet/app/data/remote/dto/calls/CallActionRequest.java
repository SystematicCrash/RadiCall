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
 * Call-scoped command payload used for {@code accept_call}, {@code reject_call},
 * {@code cancel_call}, and {@code end_call}.
 */
@Getter
@Accessors(fluent = true)
@AllArgsConstructor
@NoArgsConstructor(force = true, access = AccessLevel.PRIVATE)
@EqualsAndHashCode(callSuper = false)
@ToString
public final class CallActionRequest extends SocketPayload<CallActionRequest> {

    @NotNull
    private final UUID callId;

    @Nullable
    public static CallActionRequest fromJson(@Nullable Object... args) {
        return SocketPayload.fromJson(CallActionRequest.class, args);
    }
}
