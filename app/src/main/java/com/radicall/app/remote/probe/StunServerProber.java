package com.radicall.app.remote.probe;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Validates STUN server URLs and probes reachability using a lightweight RFC 5389 UDP
 * Binding Request.
 */
@Singleton
public class StunServerProber {

    public static final String DEFAULT_STUN_URL = "stun:stun.l.google.com:19302";
    public static final String INVALID_URL_MESSAGE =
            "Enter a valid STUN URL (e.g. stun:stun.l.google.com:19302).";

    private static final int DEFAULT_STUN_PORT = 3478;
    private static final int PROBE_TIMEOUT_MS = 3_000;
    private static final byte[] MAGIC_COOKIE = new byte[]{0x21, 0x12, (byte) 0xA4, 0x42};
    private static final SecureRandom RANDOM = new SecureRandom();

    @Inject
    public StunServerProber() {
    }

    @NotNull
    public static String normalizeUrl(@Nullable String rawUrl) {
        return normalizeIceUrl(rawUrl, "stun", "stuns", false, INVALID_URL_MESSAGE);
    }

    static String normalizeIceUrl(
            @Nullable String rawUrl,
            @NotNull String baseScheme,
            @NotNull String tlsScheme,
            boolean allowQuery,
            @NotNull String invalidUrlMessage
    ) {
        if (rawUrl == null) throw new ServerProbeException(invalidUrlMessage);
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) throw new ServerProbeException(invalidUrlMessage);

        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (!lower.startsWith(baseScheme + ":") && !lower.startsWith(tlsScheme + ":")) {
            throw new ServerProbeException(invalidUrlMessage);
        }
        String scheme = lower.startsWith(tlsScheme + ":") ? tlsScheme : baseScheme;
        String remainder = trimmed.substring(scheme.length() + 1).trim();
        if (remainder.isEmpty() || remainder.contains("/") || remainder.contains(" ")) {
            throw new ServerProbeException(invalidUrlMessage);
        }

        int queryIndex = allowQuery ? remainder.indexOf('?') : -1;
        String hostPart = queryIndex >= 0 ? remainder.substring(0, queryIndex) : remainder;
        String queryPart = queryIndex >= 0 ? remainder.substring(queryIndex) : "";

        try {
            var uri = URI.create("http://" + hostPart);
            String host = uri.getHost();
            if (host == null || host.isBlank()) throw new ServerProbeException(invalidUrlMessage);
            int port = uri.getPort();
            if (port != -1 && (port < 1 || port > 65535)) {
                throw new ServerProbeException(invalidUrlMessage);
            }
            String normalizedHost = port != -1 ? host + ":" + port : host;
            return scheme + ":" + normalizedHost + queryPart;
        } catch (IllegalArgumentException e) {
            throw new ServerProbeException(invalidUrlMessage, e);
        }
    }

    record Endpoint(@NotNull String host, int port) {
    }

    static Endpoint parseEndpoint(@NotNull String normalizedUrl, int defaultPort, int defaultTlsPort) {
        boolean isTls = normalizedUrl.startsWith("stuns:") || normalizedUrl.startsWith("turns:");
        String remainder = normalizedUrl.substring(normalizedUrl.indexOf(':') + 1);
        int queryIndex = remainder.indexOf('?');
        String hostPart = queryIndex >= 0 ? remainder.substring(0, queryIndex) : remainder;
        var uri = URI.create("http://" + hostPart);
        int port = uri.getPort() != -1 ? uri.getPort() : (isTls ? defaultTlsPort : defaultPort);
        return new Endpoint(uri.getHost(), port);
    }

    public record ProbeResult(@NotNull String normalizedUrl, long latencyMs) {
    }

    /**
     * Probes the STUN server with a UDP Binding Request and returns the normalized URL and
     * round-trip latency in milliseconds, throwing {@link ServerProbeException} if invalid or
     * unreachable.
     */
    @NotNull
    public ProbeResult probeServer(@Nullable String rawUrl) {
        String effectiveInput = (rawUrl == null || rawUrl.trim().isEmpty())
                ? DEFAULT_STUN_URL
                : rawUrl.trim();
        String normalized = normalizeUrl(effectiveInput);
        var endpoint = parseEndpoint(normalized, DEFAULT_STUN_PORT, DEFAULT_STUN_PORT);
        long latencyMs = probeUdpBinding(endpoint.host(), endpoint.port());
        return new ProbeResult(normalized, latencyMs);
    }

    static long probeUdpBinding(@NotNull String host, int port) {
        long startNanos = System.nanoTime();
        try (var socket = new DatagramSocket()) {
            socket.setSoTimeout(PROBE_TIMEOUT_MS);
            var address = InetAddress.getByName(host);
            byte[] payload = buildBindingRequest();
            socket.send(new DatagramPacket(payload, payload.length, new InetSocketAddress(address, port)));

            byte[] buffer = new byte[128];
            var response = new DatagramPacket(buffer, buffer.length);
            socket.receive(response);
            long latencyMs = Math.max(1L, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos));
            if (response.getLength() >= 20 && buffer[0] == 0x01 && buffer[1] == 0x01) {
                return latencyMs;
            }
            throw new ServerProbeException("Server did not send a valid STUN response.");
        } catch (IOException ex) {
            throw new ServerProbeException("Could not reach STUN server.", ex);
        }
    }

    private static byte[] buildBindingRequest() {
        byte[] packet = new byte[20];
        packet[0] = 0x00;
        packet[1] = 0x01;
        System.arraycopy(MAGIC_COOKIE, 0, packet, 4, MAGIC_COOKIE.length);
        byte[] transactionId = new byte[12];
        RANDOM.nextBytes(transactionId);
        System.arraycopy(transactionId, 0, packet, 8, transactionId.length);
        return packet;
    }
}
