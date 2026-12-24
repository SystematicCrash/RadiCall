package com.radicall.app.remote.validation;

import androidx.annotation.NonNull;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Validates that a user-supplied signaling server URL points to a compatible RadiCall signaling
 * server by checking {@code /health} and verifying the {@code /openapi.json} contract.
 */
@Singleton
public class SignalingServerValidator {

    public static final String INVALID_URL_MESSAGE =
            "Enter a valid RadiCall signaling server URL (e.g. https://signal.radicall.app:8443).";

    private static final int CONNECT_TIMEOUT_MS = 5_000;
    private static final int READ_TIMEOUT_MS = 5_000;
    private static final Set<String> SUPPORTED_SCHEMES = Set.of("http", "https", "ws", "wss");

    private static final List<String> REQUIRED_PATHS = List.of("/health", "/openapi.json");
    private static final List<String> REQUIRED_SCHEMAS = List.of(
            "HealthResponse",
            "SuccessAck",
            "FailureAck",
            "RegisterPayload",
            "PublicUser",
            "UsersUpdatePayload",
            "MediaType",
            "CallIdPayload",
            "MakeCallPayload",
            "MakeCallSuccessAck",
            "IncomingCallPayload",
            "CallEndReason",
            "CallEndedPayload",
            "SessionDescriptionPayload",
            "IceCandidatePayload"
    );
    private static final List<String> REQUIRED_SOCKET_EVENTS = List.of(
            "ping_test",
            "register",
            "users_update",
            "make_call",
            "incoming_call",
            "accept_call",
            "call_accepted",
            "reject_call",
            "cancel_call",
            "end_call",
            "call_ended",
            "offer",
            "answer",
            "ice_candidate"
    );

    @FunctionalInterface
    public interface HttpFetcher {
        @NotNull
        String get(@NotNull String url) throws IOException;
    }

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private final HttpFetcher httpFetcher;

    @Inject
    public SignalingServerValidator() {
        this(SignalingServerValidator::fetchUrl);
    }

    public SignalingServerValidator(@NotNull HttpFetcher httpFetcher) {
        this.httpFetcher = Objects.requireNonNull(httpFetcher, "httpFetcher must not be null");
    }

    @NotNull
    public String validateServer(@Nullable String rawUrl) {
        String normalizedUrl = normalizeUrl(rawUrl);

        try {
            String healthJson = httpFetcher.get(normalizedUrl + "/health");
            if (!isHealthy(healthJson)) {
                throw new InvalidServerException(
                        "Server health check failed. Make sure this is a running RadiCall signaling server."
                );
            }

            String openApiJson = httpFetcher.get(normalizedUrl + "/openapi.json");
            validateOpenApiSpec(openApiJson);
            return normalizedUrl;
        } catch (IOException e) {
            throw new InvalidServerException(
                    "Unable to reach RadiCall signaling server (" + e.getMessage() + ").", e
            );
        }
    }

    @NotNull
    public static String normalizeUrl(@Nullable String rawUrl) {
        if (rawUrl == null) throw new InvalidServerException(INVALID_URL_MESSAGE);
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) throw new InvalidServerException(INVALID_URL_MESSAGE);

        try {
            URI parsed = new URI(trimmed);
            String scheme = parsed.getScheme();
            String host = parsed.getHost();
            var normalized = getUri(scheme, host, parsed);
            return normalized.toString().replaceAll("/+$", "");
        } catch (URISyntaxException e) {
            throw new InvalidServerException(INVALID_URL_MESSAGE, e);
        }
    }

    @NonNull
    private static URI getUri(String scheme, String host, URI parsed) throws URISyntaxException {
        if (scheme == null || host == null || host.isBlank()) {
            throw new InvalidServerException(INVALID_URL_MESSAGE);
        }

        String lowerScheme = scheme.toLowerCase(Locale.ROOT);
        if (!SUPPORTED_SCHEMES.contains(lowerScheme)) {
            throw new InvalidServerException(INVALID_URL_MESSAGE);
        }

        String httpScheme = switch (lowerScheme) {
            case "wss" -> "https";
            case "ws" -> "http";
            default -> lowerScheme;
        };

        String path = parsed.getPath();
        if (path != null) path = path.replaceAll("/+$", "");
        return new URI(httpScheme, null, host, parsed.getPort(), path, null, null);
    }

    static boolean isHealthy(@Nullable String healthJson) {
        if (healthJson == null || healthJson.isBlank()) return false;
        try {
            JsonNode root = OBJECT_MAPPER.readTree(healthJson);
            return "OK".equals(root.path("status").asText());
        } catch (IOException ignored) {
            return false;
        }
    }

    public static void validateOpenApiSpec(@Nullable String openApiJson) {
        if (openApiJson == null || openApiJson.isBlank()) {
            throw new InvalidServerException("Server returned an empty OpenAPI document.");
        }
        try {
            JsonNode root = OBJECT_MAPPER.readTree(openApiJson);
            validateRequiredKeys(root.path("paths"), REQUIRED_PATHS, "missing OpenAPI path");
            validateRequiredKeys(
                    root.path("components").path("schemas"), REQUIRED_SCHEMAS, "missing schema"
            );
            validateSocketIoExtension(root.path("x-socket-io-events"));
        } catch (IOException e) {
            throw new InvalidServerException("Invalid OpenAPI JSON returned by server.", e);
        }
    }

    private static void validateSocketIoExtension(@NotNull JsonNode socketExtension) {
        String endpoint = socketExtension.path("connection").path("endpoint").asText();
        if (!"/socket.io".equals(endpoint)) {
            throw new InvalidServerException(
                    "Incompatible server: expected Socket.IO endpoint '/socket.io'."
            );
        }
        validateRequiredKeys(
                socketExtension.path("events"), REQUIRED_SOCKET_EVENTS, "missing Socket.IO event"
        );
    }

    private static void validateRequiredKeys(
            @NotNull JsonNode container, @NotNull List<String> requiredKeys, @NotNull String label
    ) {
        for (String key : requiredKeys) {
            if (!container.has(key)) {
                throw new InvalidServerException("Incompatible server: " + label + " '" + key + "'.");
            }
        }
    }

    @NotNull
    private static String fetchUrl(@NotNull String targetUrl) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) URI.create(targetUrl).toURL().openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(READ_TIMEOUT_MS);
        connection.setRequestProperty("Accept", "application/json");
        try {
            int code = connection.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new IOException("HTTP " + code);
            }
            try (InputStream stream = connection.getInputStream();
                 var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                var builder = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    builder.append(line).append('\n');
                }
                return builder.toString();
            }
        } finally {
            connection.disconnect();
        }
    }
}
