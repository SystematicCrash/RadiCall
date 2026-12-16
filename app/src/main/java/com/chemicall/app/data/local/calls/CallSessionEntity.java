package com.chemicall.app.data.local.calls;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.chemicall.app.domain.calls.CallDirection;
import com.chemicall.app.domain.calls.CallOutcome;
import com.chemicall.app.domain.calls.CallState;
import com.chemicall.app.domain.calls.MediaType;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

/**
 * Room entity persisting complete call lifecycle and history in {@code call_sessions}.
 */
@Getter
@Setter
@AllArgsConstructor
@EqualsAndHashCode
@Entity(
        tableName = "call_sessions",
        indices = {
                @Index(value = "caller_id"),
                @Index(value = "callee_id"),
                @Index(value = "created_at_millis")
        }
)
public class CallSessionEntity {

    @PrimaryKey
    @NotNull
    @ColumnInfo(name = "call_id")
    private UUID callId;

    @NotNull
    @ColumnInfo(name = "caller_id")
    private UUID callerId;

    @NotNull
    @ColumnInfo(name = "callee_id")
    private UUID calleeId;

    @NotNull
    @ColumnInfo(name = "direction")
    private CallDirection direction;

    @NotNull
    @ColumnInfo(name = "media_type")
    private MediaType mediaType;

    @NotNull
    @ColumnInfo(name = "state")
    private CallState state;

    @Nullable
    @ColumnInfo(name = "outcome")
    private CallOutcome outcome;

    @ColumnInfo(name = "created_at_millis")
    private long createdAtMillis;

    @Nullable
    @ColumnInfo(name = "accepted_at_millis")
    private Long acceptedAtMillis;

    @Nullable
    @ColumnInfo(name = "ended_at_millis")
    private Long endedAtMillis;
}
