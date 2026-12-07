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
 * Relayed WebRTC SDP offer or answer payload.
 */
@Getter
@Accessors(fluent = true)
@AllArgsConstructor
@NoArgsConstructor(force = true, access = AccessLevel.PRIVATE)
@EqualsAndHashCode(callSuper = false)
@ToString
public final class SessionDescription extends SocketPayload<SessionDescription> {

    public static final int MAX_SDP_LENGTH = 64 * 1024;

    @NotNull
    private final UUID callId;

    @NotNull
    private final String sdp;

    @Nullable
    public static SessionDescription fromJson(@Nullable Object... args) {
        return SocketPayload.fromJson(SessionDescription.class, args);
    }
}
