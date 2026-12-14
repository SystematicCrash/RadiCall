package com.smokemeet.app.remote.socketio;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;

import io.socket.client.Socket;

/**
 * Strongly typed Socket.IO event names for connection lifecycle and signaling.
 */
public enum SocketIoEvent {
    CONNECT(Socket.EVENT_CONNECT),
    DISCONNECT(Socket.EVENT_DISCONNECT),
    CONNECT_ERROR(Socket.EVENT_CONNECT_ERROR),

    PING_TEST("ping_test"),
    REGISTER("register"),
    USERS_UPDATE("users_update"),
    MAKE_CALL("make_call"),
    INCOMING_CALL("incoming_call"),
    ACCEPT_CALL("accept_call"),
    REJECT_CALL("reject_call"),
    CANCEL_CALL("cancel_call"),
    END_CALL("end_call"),
    CALL_ACCEPTED("call_accepted"),
    CALL_ENDED("call_ended"),
    OFFER("offer"),
    ANSWER("answer"),
    ICE_CANDIDATE("ice_candidate");

    private final String eventName;

    SocketIoEvent(@NotNull String eventName) {
        this.eventName = Objects.requireNonNull(eventName, "eventName must not be null");
    }

    /**
     * Returns the exact Socket.IO wire event name.
     */
    @NotNull
    public String eventName() {
        return eventName;
    }
}
