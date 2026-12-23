package com.radicall.app.data.local.users;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

/**
 * Room entity persisting user presence records in the {@code users} table.
 */
@Getter
@Setter
@AllArgsConstructor
@EqualsAndHashCode
@Entity(tableName = "users")
public class UserEntity {

    @PrimaryKey
    @NotNull
    @ColumnInfo(name = "user_id")
    private UUID userId;

    @NotNull
    @ColumnInfo(name = "display_name")
    private String displayName;

    @ColumnInfo(name = "online")
    private boolean online;

    @Nullable
    @ColumnInfo(name = "image")
    private String image;
}
