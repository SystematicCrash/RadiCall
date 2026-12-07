package com.smokemeet.app.data.remote.dto.signaling;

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
 * Socket.IO acknowledgement returned by client-to-server signaling commands.
 */
@Getter
@Accessors(fluent = true)
@AllArgsConstructor
@NoArgsConstructor(force = true, access = AccessLevel.PRIVATE)
@EqualsAndHashCode(callSuper = false)
@ToString
public final class SignalingAck extends SocketPayload<SignalingAck> {

    private final boolean ok;

    @Nullable
    private final SignalingErrorCode code;

    @Nullable
    private final UUID callId;

    @Nullable
    public static SignalingAck fromJson(@Nullable Object... args) {
        return SocketPayload.fromJson(SignalingAck.class, args);
    }

    /**
     * Parses a Socket.IO acknowledgement callback payload, falling back to
     * {@link SignalingErrorCode#INVALID_PAYLOAD} when malformed.
     */
    @NotNull
    public static SignalingAck fromAck(@Nullable Object... args) {
        SignalingAck ack = fromJson(args);
        if (ack == null) {
            return failure(SignalingErrorCode.INVALID_PAYLOAD);
        }
        if (ack.ok()) {
            return ack.callId() != null ? success(ack.callId()) : success();
        }
        return failure(ack.code() != null ? ack.code() : SignalingErrorCode.INVALID_PAYLOAD);
    }

    @NotNull
    public static SignalingAck success() {
        return new SignalingAck(true, null, null);
    }

    @NotNull
    public static SignalingAck success(@NotNull UUID callId) {
        return new SignalingAck(true, null, callId);
    }

    @NotNull
    public static SignalingAck failure(@NotNull SignalingErrorCode code) {
        return new SignalingAck(false, code, null);
    }
}
