package com.radicall.app.domain.calls;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Domain repository contract for managing local call history persistence.
 */
public interface CallSessionRepository {

    /**
     * Persists or updates a call session in local history storage.
     */
    void saveCallSession(@NotNull CallSession callSession);

    /**
     * Finds a call session by ID in local storage, or returns {@code null} if not present.
     */
    @Nullable
    CallSession getCallSessionById(@NotNull UUID callId);

    /**
     * Returns all locally stored call history ordered from newest to oldest.
     */
    @NotNull
    List<CallSession> getCallHistory();

    /**
     * Returns locally stored call sessions matching the given {@link CallState}.
     */
    @NotNull
    List<CallSession> getCallSessionsByState(@NotNull CallState state);

    /**
     * Returns locally stored call sessions matching the given {@link CallOutcome}.
     */
    @NotNull
    List<CallSession> getCallSessionsByOutcome(@NotNull CallOutcome outcome);

    /**
     * Returns locally stored call sessions involving the given participant user ID.
     */
    @NotNull
    List<CallSession> getCallSessionsByParticipant(@NotNull UUID userId);

    /**
     * Returns locally stored call sessions created within the inclusive timestamp range
     * {@code [fromMillis, toMillis]}, ordered from newest to oldest.
     */
    @NotNull
    List<CallSession> getCallHistoryByDateRange(long fromMillis, long toMillis);

    /**
     * Deletes a call session by ID from local storage.
     */
    void deleteCallSessionById(@NotNull UUID callId);

    /**
     * Clears all call history from local storage.
     */
    void clearCallHistory();
}
