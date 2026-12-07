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
 * Relayed WebRTC ICE candidate payload.
 */
@Getter
@Accessors(fluent = true)
@AllArgsConstructor
@NoArgsConstructor(force = true, access = AccessLevel.PRIVATE)
@EqualsAndHashCode(callSuper = false)
@ToString
public final class IceCandidate extends SocketPayload<IceCandidate> {

    public static final int MAX_CANDIDATE_LENGTH = 4 * 1024;

    @NotNull
    private final UUID callId;

    @NotNull
    private final String candidate;

    @Nullable
    private final String sdpMid;

    private final int sdpMLineIndex;

    @Nullable
    public static IceCandidate fromJson(@Nullable Object... args) {
        return SocketPayload.fromJson(IceCandidate.class, args);
    }
}
