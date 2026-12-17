package com.radicall.app.data.local.calls;

import androidx.room.Dao;
import androidx.room.Query;
import androidx.room.Upsert;

import com.radicall.app.domain.calls.CallOutcome;
import com.radicall.app.domain.calls.CallState;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Data access object for the {@code call_sessions} history table.
 */
@Dao
public interface CallSessionDao {

    @Upsert
    void upsert(@NotNull CallSessionEntity callSession);

    @Nullable
    @Query("SELECT * FROM call_sessions WHERE call_id = :callId LIMIT 1")
    CallSessionEntity findById(@NotNull UUID callId);

    @NotNull
    @Query("SELECT * FROM call_sessions ORDER BY created_at_millis DESC")
    List<CallSessionEntity> findAllHistory();

    @NotNull
    @Query("SELECT * FROM call_sessions WHERE state = :state ORDER BY created_at_millis DESC")
    List<CallSessionEntity> findByState(@NotNull CallState state);

    @NotNull
    @Query("SELECT * FROM call_sessions WHERE outcome = :outcome ORDER BY created_at_millis DESC")
    List<CallSessionEntity> findByOutcome(@NotNull CallOutcome outcome);

    @NotNull
    @Query("SELECT * FROM call_sessions WHERE caller_id = :userId OR callee_id = :userId ORDER BY created_at_millis DESC")
    List<CallSessionEntity> findByParticipant(@NotNull UUID userId);

    @NotNull
    @Query("SELECT * FROM call_sessions WHERE created_at_millis >= :fromMillis AND created_at_millis <= :toMillis ORDER BY created_at_millis DESC")
    List<CallSessionEntity> findByDateRange(long fromMillis, long toMillis);

    @Query("DELETE FROM call_sessions WHERE call_id = :callId")
    void deleteById(@NotNull UUID callId);

    @Query("DELETE FROM call_sessions")
    void clearHistory();
}
