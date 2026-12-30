package com.radicall.app.domain.calls;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Domain service contract for remote call signaling actions and socket event listener registration.
 */
public interface CallRemoteService {

    /**
     * Listener notified of server-emitted call lifecycle events.
     */
    interface Listener {

        /**
         * Called when the server delivers an incoming call notification.
         */
        default void onIncomingCall(@NotNull UUID callId, @NotNull UUID callerId, @NotNull MediaType mediaType) {
        }

        /**
         * Called when the remote callee accepts an outgoing call.
         */
        default void onCallAccepted(@NotNull UUID callId) {
        }

        /**
         * Called when the server ends a call with a terminal {@link CallOutcome}.
         */
        default void onCallEnded(@NotNull UUID callId, @NotNull CallOutcome outcome) {
        }
    }

    /**
     * Initiates an outgoing call on the signaling server and persists the session locally.
     */
    @Nullable
    CallSession startCall(@NotNull UUID callerId, @NotNull UUID calleeId, @NotNull MediaType mediaType);

    /**
     * Accepts a ringing incoming call on the signaling server and updates local call history.
     */
    @Nullable
    CallSession acceptCall(@NotNull UUID callId);

    /**
     * Rejects a ringing incoming call on the signaling server and updates local call history.
     */
    @Nullable
    CallSession rejectCall(@NotNull UUID callId);

    /**
     * Cancels a ringing outgoing call on the signaling server and updates local call history.
     */
    @Nullable
    CallSession cancelCall(@NotNull UUID callId);

    /**
     * Ends an active call on the signaling server and updates local call history.
     */
    @Nullable
    CallSession endCall(@NotNull UUID callId);

    /**
     * Ends a call whose media connection failed and records it as {@link CallOutcome#FAILED}.
     */
    @Nullable
    CallSession failCall(@NotNull UUID callId);

    /**
     * Registers a listener to receive call signaling socket events.
     */
    void registerListener(@NotNull Listener listener);

    /**
     * Unregisters a previously registered call event listener.
     */
    void unregisterListener(@NotNull Listener listener);
}
