package com.radicall.app.remote.validation;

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

    public record ValidationResult(
            boolean compatible,
            @Nullable String normalizedUrl,
            @Nullable String errorMessage
    ) {
        public static ValidationResult success(@NotNull String normalizedUrl) {
            return new ValidationResult(true, normalizedUrl, null);
        }

        public static ValidationResult failure(@NotNull String errorMessage) {
            return new ValidationResult(false, null, errorMessage);
        }
    }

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
    public ValidationResult validateServer(@Nullable String rawUrl) {
        String normalizedUrl = normalizeUrl(rawUrl);
        if (normalizedUrl == null) {
            return ValidationResult.failure(INVALID_URL_MESSAGE);
        }

        try {
            String healthJson = httpFetcher.get(normalizedUrl + "/health");
            if (!isHealthy(healthJson)) {
                return ValidationResult.failure(
                        "Server health check failed. Make sure this is a running RadiCall signaling server."
                );
            }

            String openApiJson = httpFetcher.get(normalizedUrl + "/openapi.json");
            String specError = validateOpenApiSpec(openApiJson);
            if (specError != null) {
                return ValidationResult.failure(specError);
            }
            return ValidationResult.success(normalizedUrl);
        } catch (IOException e) {
            return ValidationResult.failure(
                    "Unable to reach RadiCall signaling server (" + e.getMessage() + ")."
            );
        }
    }

    @Nullable
    public static String normalizeUrl(@Nullable String rawUrl) {
        if (rawUrl == null) return null;
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) return null;

        try {
            URI parsed = new URI(trimmed);
            String scheme = parsed.getScheme();
            String host = parsed.getHost();
            if (scheme == null || host == null || host.isBlank()) return null;

            String lowerScheme = scheme.toLowerCase(Locale.ROOT);
            if (!SUPPORTED_SCHEMES.contains(lowerScheme)) return null;

            String httpScheme = switch (lowerScheme) {
                case "wss" -> "https";
                case "ws" -> "http";
                default -> lowerScheme;
            };

            String path = parsed.getPath();
            if (path != null) path = path.replaceAll("/+$", "");
            var normalized = new URI(httpScheme, null, host, parsed.getPort(), path, null, null);
            return normalized.toString().replaceAll("/+$", "");
        } catch (URISyntaxException ignored) {
            return null;
        }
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

    @Nullable
    public static String validateOpenApiSpec(@Nullable String openApiJson) {
        if (openApiJson == null || openApiJson.isBlank()) {
            return "Server returned an empty OpenAPI document.";
        }
        try {
            JsonNode root = OBJECT_MAPPER.readTree(openApiJson);
            String pathError = validateRequiredKeys(
                    root.path("paths"), REQUIRED_PATHS, "missing OpenAPI path"
            );
            if (pathError != null) return pathError;

            String schemaError = validateRequiredKeys(
                    root.path("components").path("schemas"), REQUIRED_SCHEMAS, "missing schema"
            );
            if (schemaError != null) return schemaError;

            return validateSocketIoExtension(root.path("x-socket-io-events"));
        } catch (IOException e) {
            return "Invalid OpenAPI JSON returned by server.";
        }
    }

    @Nullable
    private static String validateSocketIoExtension(@NotNull JsonNode socketExtension) {
        String endpoint = socketExtension.path("connection").path("endpoint").asText();
        if (!"/socket.io".equals(endpoint)) {
            return "Incompatible server: expected Socket.IO endpoint '/socket.io'.";
        }
        return validateRequiredKeys(
                socketExtension.path("events"), REQUIRED_SOCKET_EVENTS, "missing Socket.IO event"
        );
    }

    @Nullable
    private static String validateRequiredKeys(
            @NotNull JsonNode container, @NotNull List<String> requiredKeys, @NotNull String label
    ) {
        for (String key : requiredKeys) {
            if (!container.has(key)) {
                return "Incompatible server: " + label + " '" + key + "'.";
            }
        }
        return null;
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
