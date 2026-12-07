package com.smokemeet.app.data.remote.dto.health;

import com.smokemeet.app.data.remote.dto.SocketPayload;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * Response model returned by the signaling server's health endpoint.
 */
@Getter
@Accessors(fluent = true)
@AllArgsConstructor
@NoArgsConstructor(force = true, access = AccessLevel.PRIVATE)
@EqualsAndHashCode(callSuper = false)
@ToString
public final class HealthStatus extends SocketPayload<HealthStatus> {

    public static final String STATUS_OK = "OK";

    @NotNull
    private final String status;

    @Nullable
    public static HealthStatus fromJson(@Nullable Object... args) {
        return SocketPayload.fromJson(HealthStatus.class, args);
    }

    public boolean isHealthy() {
        return STATUS_OK.equals(status);
    }
}
