package com.chemicall.app.remote.socketio;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import io.socket.client.Socket;
import io.socket.emitter.Emitter;

/**
 * Tracks registered {@link SocketIoEvent} listeners and attaches/detaches them on active
 * {@link Socket} instances across reconnects.
 */
final class SocketIoListenerRegistry {

    private final Map<SocketIoEvent, List<Emitter.Listener>> registeredListeners =
            new EnumMap<>(SocketIoEvent.class);

    void register(
            @NotNull SocketIoEvent event,
            @NotNull Emitter.Listener listener,
            @Nullable Socket activeSocket
    ) {
        Objects.requireNonNull(event, "event must not be null");
        Objects.requireNonNull(listener, "listener must not be null");
        registeredListeners
                .computeIfAbsent(event, ignored -> new ArrayList<>())
                .add(listener);
        if (activeSocket != null) {
            activeSocket.on(event.eventName(), listener);
        }
    }

    void unregisterAll(@NotNull SocketIoEvent event, @Nullable Socket activeSocket) {
        Objects.requireNonNull(event, "event must not be null");
        registeredListeners.remove(event);
        if (activeSocket != null) {
            activeSocket.off(event.eventName());
        }
    }

    void unregister(
            @NotNull SocketIoEvent event,
            @NotNull Emitter.Listener listener,
            @Nullable Socket activeSocket
    ) {
        Objects.requireNonNull(event, "event must not be null");
        Objects.requireNonNull(listener, "listener must not be null");
        var listeners = registeredListeners.get(event);
        if (listeners != null) {
            listeners.remove(listener);
            if (listeners.isEmpty()) {
                registeredListeners.remove(event);
            }
        }
        if (activeSocket != null) {
            activeSocket.off(event.eventName(), listener);
        }
    }

    void attachAll(@NotNull Socket targetSocket) {
        for (var entry : registeredListeners.entrySet()) {
            var eventName = entry.getKey().eventName();
            for (var listener : entry.getValue()) {
                targetSocket.on(eventName, listener);
            }
        }
    }
}
