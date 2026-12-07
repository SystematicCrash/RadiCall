package com.smokemeet.app.data.remote.socket;

import com.smokemeet.app.data.remote.dto.SocketPayload;
import com.smokemeet.app.data.remote.dto.signaling.SignalingAck;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.json.JSONObject;

import java.net.URI;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import javax.inject.Inject;
import javax.inject.Singleton;

import io.socket.client.Ack;
import io.socket.client.IO;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

/**
 * Socket.IO client wrapper responsible for connecting to a signaling server and emitting events.
 */
@Singleton
public class SocketClient {

    public static final long DEFAULT_ACK_TIMEOUT_MS = 5_000L;

    private static final IO.Options DEFAULT_OPTIONS = IO.Options.builder()
            .setForceNew(true)
            .setReconnection(true)
            .build();

    /**
     * Factory abstraction allowing tests to supply a fake or stub {@link Socket}.
     */
    @FunctionalInterface
    public interface SocketFactory {
        @NotNull
        Socket create(@NotNull URI uri, @NotNull IO.Options options);
    }

    private final SocketFactory socketFactory;
    private final Map<SocketEvent, List<Emitter.Listener>> registeredListeners =
            new EnumMap<>(SocketEvent.class);
    private Socket socket;
    private URI connectedUri;

    @Inject
    public SocketClient() {
        this(IO::socket);
    }

    public SocketClient(@NotNull SocketFactory socketFactory) {
        this.socketFactory = Objects.requireNonNull(socketFactory, "socketFactory must not be null");
    }

    /**
     * Connects to the given Socket.IO server URL using default options.
     */
    public synchronized void connect(@NotNull String serverUrl) {
        connect(serverUrl, DEFAULT_OPTIONS);
    }

    /**
     * Connects to the given Socket.IO server URL with explicit {@link IO.Options}.
     */
    public synchronized void connect(@NotNull String serverUrl, @NotNull IO.Options options) {
        var targetUri = parseServerUri(serverUrl);
        Objects.requireNonNull(options, "options must not be null");

        if (socket != null && targetUri.equals(connectedUri) && socket.connected()) {
            return;
        }

        disconnect();
        var created = socketFactory.create(targetUri, options);
        attachRegisteredListeners(created);
        socket = created;
        connectedUri = targetUri;
        socket.connect();
    }

    /**
     * Disconnects and detaches listeners from the current Socket.IO connection, if any.
     */
    public synchronized void disconnect() {
        if (socket != null) {
            socket.off();
            socket.disconnect();
            socket = null;
        }
        connectedUri = null;
    }

    /**
     * Returns whether a Socket.IO connection is currently active.
     */
    public synchronized boolean isConnected() {
        return socket != null && socket.connected();
    }

    /**
     * Emits an event without a payload to the connected server.
     */
    public void emit(@NotNull SocketEvent event) {
        emit(event, (JSONObject) null, null);
    }

    /**
     * Emits an event with the given {@link SocketPayload} to the connected server.
     */
    public void emit(@NotNull SocketEvent event, @Nullable SocketPayload<?> payload) {
        emit(event, payload, null);
    }

    /**
     * Emits an event with the given raw {@link JSONObject} payload to the connected server.
     */
    public void emit(@NotNull SocketEvent event, @Nullable JSONObject payload) {
        emit(event, payload, null);
    }

    /**
     * Emits an event with the given {@link SocketPayload} and optional acknowledgement callback.
     */
    public void emit(@NotNull SocketEvent event, @Nullable SocketPayload<?> payload, @Nullable Ack ack) {
        emit(event, payload != null ? payload.toJson() : null, ack);
    }

    /**
     * Emits an event with the given raw {@link JSONObject} payload and optional acknowledgement callback.
     */
    public void emit(@NotNull SocketEvent event, @Nullable JSONObject payload, @Nullable Ack ack) {
        Objects.requireNonNull(event, "event must not be null");
        var activeSocket = requireSocket();
        emitOnSocket(activeSocket, event, payload, ack);
    }

    /**
     * Emits an event with the given {@link SocketPayload} and awaits the server {@link SignalingAck}
     * using {@link #DEFAULT_ACK_TIMEOUT_MS}.
     */
    @NotNull
    public SignalingAck emitForAck(@NotNull SocketEvent event, @Nullable SocketPayload<?> payload) {
        return emitForAck(event, payload, DEFAULT_ACK_TIMEOUT_MS);
    }

    /**
     * Emits an event with the given {@link SocketPayload} and awaits the server {@link SignalingAck}
     * up to {@code timeoutMillis}.
     */
    @NotNull
    public SignalingAck emitForAck(@NotNull SocketEvent event, @Nullable SocketPayload<?> payload, long timeoutMillis) {
        return emitForAck(event, payload != null ? payload.toJson() : null, timeoutMillis);
    }

    /**
     * Emits an event with the given raw {@link JSONObject} payload and awaits the server
     * {@link SignalingAck} up to {@code timeoutMillis}.
     */
    @NotNull
    public SignalingAck emitForAck(@NotNull SocketEvent event, @Nullable JSONObject payload, long timeoutMillis) {
        Objects.requireNonNull(event, "event must not be null");
        if (timeoutMillis <= 0L) {
            throw new IllegalArgumentException("timeoutMillis must be positive");
        }
        var activeSocket = requireConnectedSocket();

        var ackFuture = new CompletableFuture<SignalingAck>();
        emitOnSocket(
                activeSocket,
                event,
                payload,
                args -> ackFuture.complete(SignalingAck.fromAck(args))
        );

        try {
            return ackFuture.get(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "Interrupted waiting for acknowledgement for " + event.eventName(), e
            );
        } catch (ExecutionException | TimeoutException e) {
            throw new IllegalStateException(
                    "Timed out waiting for acknowledgement for " + event.eventName(), e
            );
        }
    }

    /**
     * Registers a listener for the given {@link SocketEvent}. If not connected yet, the listener is
     * retained and attached automatically when {@link #connect(String)} is called.
     */
    public synchronized void on(@NotNull SocketEvent event, @NotNull Emitter.Listener listener) {
        Objects.requireNonNull(event, "event must not be null");
        Objects.requireNonNull(listener, "listener must not be null");
        registeredListeners
                .computeIfAbsent(event, ignored -> new ArrayList<>())
                .add(listener);
        if (socket != null) {
            socket.on(event.eventName(), listener);
        }
    }

    /**
     * Removes all listeners for the given {@link SocketEvent}.
     */
    public synchronized void off(@NotNull SocketEvent event) {
        Objects.requireNonNull(event, "event must not be null");
        registeredListeners.remove(event);
        if (socket != null) {
            socket.off(event.eventName());
        }
    }

    /**
     * Removes a specific listener for the given {@link SocketEvent}.
     */
    public synchronized void off(@NotNull SocketEvent event, @NotNull Emitter.Listener listener) {
        Objects.requireNonNull(event, "event must not be null");
        Objects.requireNonNull(listener, "listener must not be null");
        var listeners = registeredListeners.get(event);
        if (listeners != null) {
            listeners.remove(listener);
            if (listeners.isEmpty()) {
                registeredListeners.remove(event);
            }
        }
        if (socket != null) {
            socket.off(event.eventName(), listener);
        }
    }

    private void attachRegisteredListeners(@NotNull Socket targetSocket) {
        for (var entry : registeredListeners.entrySet()) {
            var eventName = entry.getKey().eventName();
            for (var listener : entry.getValue()) {
                targetSocket.on(eventName, listener);
            }
        }
    }

    private static void emitOnSocket(
            @NotNull Socket targetSocket,
            @NotNull SocketEvent event,
            @Nullable JSONObject payload,
            @Nullable Ack ack
    ) {
        var eventName = event.eventName();
        if (payload == null) {
            if (ack != null) {
                targetSocket.emit(eventName, new Object[0], ack);
            } else {
                targetSocket.emit(eventName);
            }
            return;
        }

        if (ack != null) {
            targetSocket.emit(eventName, new Object[]{payload}, ack);
        } else {
            targetSocket.emit(eventName, payload);
        }
    }

    @NotNull
    private synchronized Socket requireSocket() {
        if (socket == null) {
            throw new IllegalStateException("Socket is not initialized. Call connect() first.");
        }
        return socket;
    }

    @NotNull
    private synchronized Socket requireConnectedSocket() {
        var activeSocket = requireSocket();
        if (!activeSocket.connected()) {
            throw new IllegalStateException("Socket is not connected.");
        }
        return activeSocket;
    }

    @NotNull
    private static URI parseServerUri(@NotNull String serverUrl) {
        Objects.requireNonNull(serverUrl, "serverUrl must not be null");
        var normalizedUrl = serverUrl.trim();
        if (normalizedUrl.isEmpty()) {
            throw new IllegalArgumentException("serverUrl must not be blank");
        }
        var uri = URI.create(normalizedUrl);
        if (uri.getScheme() == null || uri.getHost() == null) {
            throw new IllegalArgumentException("Invalid Socket.IO server URL: " + serverUrl);
        }
        return uri;
    }
}
