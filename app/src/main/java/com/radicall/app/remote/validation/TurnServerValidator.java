package com.radicall.app.remote.validation;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Validates TURN server URLs ({@code turn:} / {@code turns:}) and probes TCP/TLS endpoint
 * reachability.
 */
@Singleton
public class TurnServerValidator {

    public static final String INVALID_URL_MESSAGE =
            "Enter a valid TURN URL (e.g. turn:turn.radicall.app:3478).";
    public static final String EMPTY_URL_MESSAGE =
            "Enter a TURN server URL to test reachability.";

    private static final int DEFAULT_TURN_PORT = 3478;
    private static final int DEFAULT_TURNS_PORT = 5349;
    private static final int PROBE_TIMEOUT_MS = 3_000;

    public record ValidationResult(
            boolean reachable,
            @Nullable String normalizedUrl,
            long latencyMs,
            @Nullable String errorMessage
    ) {
    }

    @Inject
    public TurnServerValidator() {
    }

    @Nullable
    public static String normalizeUrl(@Nullable String rawUrl) {
        if (rawUrl == null) return null;
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) return null;

        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("turn:") && !lower.startsWith("turns:")) {
            return null;
        }
        String scheme = lower.startsWith("turns:") ? "turns" : "turn";
        String remainder = trimmed.substring(scheme.length() + 1).trim();
        if (remainder.isEmpty() || remainder.contains("/") || remainder.contains(" ")) {
            return null;
        }

        int queryIndex = remainder.indexOf('?');
        String hostPart = queryIndex >= 0 ? remainder.substring(0, queryIndex) : remainder;
        String queryPart = queryIndex >= 0 ? remainder.substring(queryIndex) : "";

        try {
            var uri = URI.create("http://" + hostPart);
            String host = uri.getHost();
            if (host == null || host.isBlank()) return null;
            int port = uri.getPort();
            if (port != -1 && (port < 1 || port > 65535)) return null;
            String normalizedHost = port != -1 ? host + ":" + port : host;
            return scheme + ":" + normalizedHost + queryPart;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    @NotNull
    public ValidationResult probeServer(@Nullable String rawUrl) {
        String trimmed = rawUrl != null ? rawUrl.trim() : "";
        if (trimmed.isEmpty()) {
            return new ValidationResult(false, null, 0L, EMPTY_URL_MESSAGE);
        }
        String normalized = normalizeUrl(trimmed);
        if (normalized == null) {
            return new ValidationResult(false, null, 0L, INVALID_URL_MESSAGE);
        }

        boolean isTls = normalized.startsWith("turns:");
        String remainder = normalized.substring(normalized.indexOf(':') + 1);
        int queryIndex = remainder.indexOf('?');
        String hostPart = queryIndex >= 0 ? remainder.substring(0, queryIndex) : remainder;

        var uri = URI.create("http://" + hostPart);
        String host = uri.getHost();
        int port = uri.getPort() != -1 ? uri.getPort() : (isTls ? DEFAULT_TURNS_PORT : DEFAULT_TURN_PORT);

        long startNanos = System.nanoTime();
        try (var socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), PROBE_TIMEOUT_MS);
            long latencyMs = Math.max(1L, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos));
            return new ValidationResult(true, normalized, latencyMs, null);
        } catch (IOException ex) {
            return new ValidationResult(false, normalized, 0L, "Could not reach TURN relay server.");
        }
    }
}
