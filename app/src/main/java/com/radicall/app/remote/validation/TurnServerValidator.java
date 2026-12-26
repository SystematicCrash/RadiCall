package com.radicall.app.remote.validation;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.util.Locale;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Validates TURN server URLs ({@code turn:} / {@code turns:}) and probes UDP endpoint
 * reachability using a lightweight RFC 5389 Binding Request.
 */
@Singleton
public class TurnServerValidator {

    public static final String INVALID_URL_MESSAGE =
            "Enter a valid TURN URL (e.g. turn:turn.radicall.app:3478).";
    public static final String EMPTY_URL_MESSAGE =
            "Enter a TURN server URL to test reachability.";

    private static final int DEFAULT_TURN_PORT = 3478;
    private static final int DEFAULT_TURNS_PORT = 5349;

    public record ProbeResult(@NotNull String normalizedUrl, long latencyMs) {
    }

    @Inject
    public TurnServerValidator() {
    }

    @NotNull
    public static String normalizeUrl(@Nullable String rawUrl) {
        if (rawUrl == null) throw new InvalidServerException(INVALID_URL_MESSAGE);
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) throw new InvalidServerException(INVALID_URL_MESSAGE);

        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("turn:") && !lower.startsWith("turns:")) {
            throw new InvalidServerException(INVALID_URL_MESSAGE);
        }
        String scheme = lower.startsWith("turns:") ? "turns" : "turn";
        String remainder = trimmed.substring(scheme.length() + 1).trim();
        if (remainder.isEmpty() || remainder.contains("/") || remainder.contains(" ")) {
            throw new InvalidServerException(INVALID_URL_MESSAGE);
        }

        int queryIndex = remainder.indexOf('?');
        String hostPart = queryIndex >= 0 ? remainder.substring(0, queryIndex) : remainder;
        String queryPart = queryIndex >= 0 ? remainder.substring(queryIndex) : "";

        try {
            var uri = URI.create("http://" + hostPart);
            String host = uri.getHost();
            if (host == null || host.isBlank()) throw new InvalidServerException(INVALID_URL_MESSAGE);
            int port = uri.getPort();
            if (port != -1 && (port < 1 || port > 65535)) {
                throw new InvalidServerException(INVALID_URL_MESSAGE);
            }
            String normalizedHost = port != -1 ? host + ":" + port : host;
            return scheme + ":" + normalizedHost + queryPart;
        } catch (IllegalArgumentException e) {
            throw new InvalidServerException(INVALID_URL_MESSAGE, e);
        }
    }

    /**
     * Probes the TURN server endpoint and returns the normalized URL and connection latency in
     * milliseconds, throwing {@link InvalidServerException} if empty, invalid, or unreachable.
     */
    @NotNull
    public ProbeResult probeServer(@Nullable String rawUrl) {
        String trimmed = rawUrl != null ? rawUrl.trim() : "";
        if (trimmed.isEmpty()) {
            throw new InvalidServerException(EMPTY_URL_MESSAGE);
        }
        String normalized = normalizeUrl(trimmed);

        boolean isTls = normalized.startsWith("turns:");
        String remainder = normalized.substring(normalized.indexOf(':') + 1);
        int queryIndex = remainder.indexOf('?');
        String hostPart = queryIndex >= 0 ? remainder.substring(0, queryIndex) : remainder;

        var uri = URI.create("http://" + hostPart);
        String host = uri.getHost();
        int port = uri.getPort() != -1 ? uri.getPort() : (isTls ? DEFAULT_TURNS_PORT : DEFAULT_TURN_PORT);

        try {
            long latencyMs = StunServerValidator.probeUdpBinding(host, port);
            return new ProbeResult(normalized, latencyMs);
        } catch (InvalidServerException ex) {
            String message = ex.getCause() != null
                    ? "Could not reach TURN relay server."
                    : "Server did not send a valid TURN response.";
            throw new InvalidServerException(message, ex.getCause() != null ? ex.getCause() : ex);
        }
    }
}
