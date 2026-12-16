package com.chemicall.app.remote.socketio;

import com.chemicall.app.remote.dto.SocketPayload;
import com.chemicall.app.remote.dto.signaling.SignalingAck;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.json.JSONObject;

import java.net.URI;
import java.util.Objects;

import javax.inject.Inject;
import javax.inject.Singleton;

import io.socket.client.Ack;
import io.socket.client.IO;
import io.socket.client.Socket;
import io.socket.emitter.Emitter;

/**
 * Socket.IO client wrapper managing connection lifecycle and delegating event emission and
 * listener registration.
 */
@Singleton
public class SocketIoClient {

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
    private final SocketIoListenerRegistry listenerRegistry = new SocketIoListenerRegistry();
    private final SocketIoEmitter emitter = new SocketIoEmitter();
    private Socket socket;
    private URI connectedUri;

    @Inject
    public SocketIoClient() {
        this(IO::socket);
    }

    public SocketIoClient(@NotNull SocketFactory socketFactory) {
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
        listenerRegistry.attachAll(created);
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
    public void emit(@NotNull SocketIoEvent event) {
        emit(event, (JSONObject) null, null);
    }

    /**
     * Emits an event with the given {@link SocketPayload} to the connected server.
     */
    public void emit(@NotNull SocketIoEvent event, @Nullable SocketPayload<?> payload) {
        emit(event, payload, null);
    }

    /**
     * Emits an event with the given raw {@link JSONObject} payload to the connected server.
     */
    public void emit(@NotNull SocketIoEvent event, @Nullable JSONObject payload) {
        emit(event, payload, null);
    }

    /**
     * Emits an event with the given {@link SocketPayload} and optional acknowledgement callback.
     */
    public void emit(@NotNull SocketIoEvent event, @Nullable SocketPayload<?> payload, @Nullable Ack ack) {
        emit(event, payload != null ? payload.toJson() : null, ack);
    }

    /**
     * Emits an event with the given raw {@link JSONObject} payload and optional acknowledgement callback.
     */
    public void emit(@NotNull SocketIoEvent event, @Nullable JSONObject payload, @Nullable Ack ack) {
        Objects.requireNonNull(event, "event must not be null");
        emitter.emit(requireSocket(), event, payload, ack);
    }

    /**
     * Emits an event with the given {@link SocketPayload} and awaits the server {@link SignalingAck}
     * using {@link #DEFAULT_ACK_TIMEOUT_MS}.
     */
    @NotNull
    public SignalingAck emitForAck(@NotNull SocketIoEvent event, @Nullable SocketPayload<?> payload) {
        return emitForAck(event, payload, DEFAULT_ACK_TIMEOUT_MS);
    }

    /**
     * Emits an event with the given {@link SocketPayload} and awaits the server {@link SignalingAck}
     * up to {@code timeoutMillis}.
     */
    @NotNull
    public SignalingAck emitForAck(@NotNull SocketIoEvent event, @Nullable SocketPayload<?> payload, long timeoutMillis) {
        return emitForAck(event, payload != null ? payload.toJson() : null, timeoutMillis);
    }

    /**
     * Emits an event with the given raw {@link JSONObject} payload and awaits the server
     * {@link SignalingAck} up to {@code timeoutMillis}.
     */
    @NotNull
    public SignalingAck emitForAck(@NotNull SocketIoEvent event, @Nullable JSONObject payload, long timeoutMillis) {
        Objects.requireNonNull(event, "event must not be null");
        if (timeoutMillis <= 0L) {
            throw new IllegalArgumentException("timeoutMillis must be positive");
        }
        return emitter.emitForAck(requireConnectedSocket(), event, payload, timeoutMillis);
    }

    /**
     * Registers a listener for the given {@link SocketIoEvent}. If not connected yet, the listener is
     * retained and attached automatically when {@link #connect(String)} is called.
     */
    public synchronized void on(@NotNull SocketIoEvent event, @NotNull Emitter.Listener listener) {
        listenerRegistry.register(event, listener, socket);
    }

    /**
     * Removes all listeners for the given {@link SocketIoEvent}.
     */
    public synchronized void off(@NotNull SocketIoEvent event) {
        listenerRegistry.unregisterAll(event, socket);
    }

    /**
     * Removes a specific listener for the given {@link SocketIoEvent}.
     */
    public synchronized void off(@NotNull SocketIoEvent event, @NotNull Emitter.Listener listener) {
        listenerRegistry.unregister(event, listener, socket);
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
