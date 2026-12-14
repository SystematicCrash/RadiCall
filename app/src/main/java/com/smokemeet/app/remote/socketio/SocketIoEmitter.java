package com.smokemeet.app.remote.socketio;

import com.smokemeet.app.remote.dto.signaling.SignalingAck;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.json.JSONObject;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import io.socket.client.Ack;
import io.socket.client.Socket;

/**
 * Handles Socket.IO event emission and blocking acknowledgement parsing.
 */
final class SocketIoEmitter {

    void emit(
            @NotNull Socket targetSocket,
            @NotNull SocketIoEvent event,
            @Nullable JSONObject payload,
            @Nullable Ack ack
    ) {
        Objects.requireNonNull(targetSocket, "targetSocket must not be null");
        Objects.requireNonNull(event, "event must not be null");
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
    SignalingAck emitForAck(
            @NotNull Socket targetSocket,
            @NotNull SocketIoEvent event,
            @Nullable JSONObject payload,
            long timeoutMillis
    ) {
        Objects.requireNonNull(targetSocket, "targetSocket must not be null");
        Objects.requireNonNull(event, "event must not be null");
        if (timeoutMillis <= 0L) {
            throw new IllegalArgumentException("timeoutMillis must be positive");
        }

        var ackFuture = new CompletableFuture<SignalingAck>();
        emit(targetSocket, event, payload, args -> ackFuture.complete(SignalingAck.fromAck(args)));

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
}
