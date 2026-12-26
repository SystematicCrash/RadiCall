package com.radicall.app.remote.validation;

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
public class StunServerValidator {

    public static final String DEFAULT_STUN_URL = "stun:stun.l.google.com:19302";
    public static final String INVALID_URL_MESSAGE =
            "Enter a valid STUN URL (e.g. stun:stun.l.google.com:19302).";

    private static final int DEFAULT_STUN_PORT = 3478;
    private static final int PROBE_TIMEOUT_MS = 3_000;
    private static final byte[] MAGIC_COOKIE = new byte[]{0x21, 0x12, (byte) 0xA4, 0x42};
    private static final SecureRandom RANDOM = new SecureRandom();

    @Inject
    public StunServerValidator() {
    }

    @NotNull
    public static String normalizeUrl(@Nullable String rawUrl) {
        if (rawUrl == null) throw new InvalidServerException(INVALID_URL_MESSAGE);
        String trimmed = rawUrl.trim();
        if (trimmed.isEmpty()) throw new InvalidServerException(INVALID_URL_MESSAGE);

        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("stun:") && !lower.startsWith("stuns:")) {
            throw new InvalidServerException(INVALID_URL_MESSAGE);
        }
        String scheme = lower.startsWith("stuns:") ? "stuns" : "stun";
        String remainder = trimmed.substring(scheme.length() + 1).trim();
        if (remainder.isEmpty() || remainder.contains("/") || remainder.contains(" ")) {
            throw new InvalidServerException(INVALID_URL_MESSAGE);
        }

        try {
            var uri = URI.create("http://" + remainder);
            String host = uri.getHost();
            if (host == null || host.isBlank()) throw new InvalidServerException(INVALID_URL_MESSAGE);
            int port = uri.getPort();
            if (port != -1 && (port < 1 || port > 65535)) {
                throw new InvalidServerException(INVALID_URL_MESSAGE);
            }
            return port != -1
                    ? (scheme + ":" + host + ":" + port)
                    : (scheme + ":" + host);
        } catch (IllegalArgumentException e) {
            throw new InvalidServerException(INVALID_URL_MESSAGE, e);
        }
    }

    public record ProbeResult(@NotNull String normalizedUrl, long latencyMs) {
    }

    /**
     * Probes the STUN server with a UDP Binding Request and returns the normalized URL and
     * round-trip latency in milliseconds, throwing {@link InvalidServerException} if invalid or
     * unreachable.
     */
    @NotNull
    public ProbeResult probeServer(@Nullable String rawUrl) {
        String effectiveInput = (rawUrl == null || rawUrl.trim().isEmpty())
                ? DEFAULT_STUN_URL
                : rawUrl.trim();
        String normalized = normalizeUrl(effectiveInput);

        String remainder = normalized.substring(normalized.indexOf(':') + 1);
        var uri = URI.create("http://" + remainder);
        String host = uri.getHost();
        int port = uri.getPort() != -1 ? uri.getPort() : DEFAULT_STUN_PORT;

        long latencyMs = probeUdpBinding(host, port);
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
            throw new InvalidServerException("Server did not send a valid STUN response.");
        } catch (IOException ex) {
            throw new InvalidServerException("Could not reach STUN server.", ex);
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
