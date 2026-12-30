package com.radicall.app.domain.calls;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Domain and persistence model capturing the full lifecycle and outcome of a call.
 */
public record CallSession(
        @NotNull UUID callId,
        @NotNull UUID callerId,
        @NotNull UUID calleeId,
        @NotNull CallDirection direction,
        @NotNull MediaType mediaType,
        @NotNull CallState state,
        @Nullable CallOutcome outcome,
        long createdAtMillis,
        @Nullable Long acceptedAtMillis,
        @Nullable Long endedAtMillis
) {

    public static final long DEFAULT_RING_TIMEOUT_MS = 30_000L;

    @NotNull
    public static CallSession outgoing(
            @NotNull UUID callId,
            @NotNull UUID callerId,
            @NotNull UUID calleeId,
            @NotNull MediaType mediaType,
            long createdAtMillis
    ) {
        return new CallSession(
                callId,
                callerId,
                calleeId,
                CallDirection.OUTGOING,
                mediaType,
                CallState.RINGING,
                null,
                createdAtMillis,
                null,
                null
        );
    }

    @NotNull
    public static CallSession incoming(
            @NotNull UUID callId,
            @NotNull UUID callerId,
            @NotNull UUID calleeId,
            @NotNull MediaType mediaType,
            long createdAtMillis
    ) {
        return new CallSession(
                callId,
                callerId,
                calleeId,
                CallDirection.INCOMING,
                mediaType,
                CallState.RINGING,
                null,
                createdAtMillis,
                null,
                null
        );
    }

    /**
     * Transitions a ringing call into {@link CallState#ACCEPTED}.
     */
    @NotNull
    public CallSession accept(long acceptedAtMillis) {
        if (state != CallState.RINGING) {
            throw new IllegalStateException("Only a RINGING call can be accepted");
        }
        return new CallSession(
                callId,
                callerId,
                calleeId,
                direction,
                mediaType,
                CallState.ACCEPTED,
                null,
                createdAtMillis,
                acceptedAtMillis,
                null
        );
    }

    /**
     * Finalizes a ringing or accepted call into {@link CallState#ENDED} with a terminal outcome.
     */
    @NotNull
    public CallSession end(@NotNull CallOutcome outcome, long endedAtMillis) {
        if (state == CallState.ENDED) {
            throw new IllegalStateException("Call is already ENDED");
        }
        return new CallSession(
                callId,
                callerId,
                calleeId,
                direction,
                mediaType,
                CallState.ENDED,
                outcome,
                createdAtMillis,
                acceptedAtMillis,
                endedAtMillis
        );
    }

    /**
     * Finalizes a ringing or accepted call into {@link CallState#ENDED} with
     * {@link CallOutcome#FAILED} and clears {@code acceptedAtMillis} so it is never treated as an
     * established call in history.
     */
    @NotNull
    public CallSession fail(long endedAtMillis) {
        if (state == CallState.ENDED) {
            throw new IllegalStateException("Call is already ENDED");
        }
        return new CallSession(
                callId,
                callerId,
                calleeId,
                direction,
                mediaType,
                CallState.ENDED,
                CallOutcome.FAILED,
                createdAtMillis,
                null,
                endedAtMillis
        );
    }

    public boolean wasAnswered() {
        return acceptedAtMillis != null;
    }

    public long durationMillis() {
        if (acceptedAtMillis == null || endedAtMillis == null) {
            return 0L;
        }
        return Math.max(0L, endedAtMillis - acceptedAtMillis);
    }

    /**
     * Returns the peer participant ID for the given call member.
     */
    @NotNull
    public UUID peerOf(@NotNull UUID userId) {
        if (callerId.equals(userId)) {
            return calleeId;
        }
        if (calleeId.equals(userId)) {
            return callerId;
        }
        throw new IllegalArgumentException("userId is not a member of this call");
    }
}
