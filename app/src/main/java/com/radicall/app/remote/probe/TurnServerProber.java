package com.radicall.app.remote.probe;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Validates TURN server URLs ({@code turn:} / {@code turns:}) and probes UDP endpoint
 * reachability using the shared RFC 5389 Binding Request logic in {@link StunServerProber}.
 */
@Singleton
public class TurnServerProber {

    public static final String INVALID_URL_MESSAGE =
            "Enter a valid TURN URL (e.g. turn:turn.radicall.app:3478).";
    public static final String EMPTY_URL_MESSAGE =
            "Enter a TURN server URL to test reachability.";

    private static final int DEFAULT_TURN_PORT = 3478;
    private static final int DEFAULT_TURNS_PORT = 5349;

    @Inject
    public TurnServerProber() {
    }

    @NotNull
    public static String normalizeUrl(@Nullable String rawUrl) {
        return StunServerProber.normalizeIceUrl(rawUrl, "turn", "turns", true, INVALID_URL_MESSAGE);
    }

    /**
     * Probes the TURN server endpoint and returns the normalized URL and connection latency in
     * milliseconds, throwing {@link ServerProbeException} if empty, invalid, or unreachable.
     */
    @NotNull
    public StunServerProber.ProbeResult probeServer(@Nullable String rawUrl) {
        String trimmed = rawUrl != null ? rawUrl.trim() : "";
        if (trimmed.isEmpty()) {
            throw new ServerProbeException(EMPTY_URL_MESSAGE);
        }
        String normalized = normalizeUrl(trimmed);
        var endpoint = StunServerProber.parseEndpoint(normalized, DEFAULT_TURN_PORT, DEFAULT_TURNS_PORT);

        try {
            long latencyMs = StunServerProber.probeUdpBinding(endpoint.host(), endpoint.port());
            return new StunServerProber.ProbeResult(normalized, latencyMs);
        } catch (ServerProbeException ex) {
            String message = ex.getCause() != null
                    ? "Could not reach TURN relay server."
                    : "Server did not send a valid TURN response.";
            throw new ServerProbeException(message, ex.getCause() != null ? ex.getCause() : ex);
        }
    }
}
