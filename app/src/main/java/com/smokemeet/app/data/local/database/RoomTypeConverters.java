package com.smokemeet.app.data.local.database;

import androidx.room.TypeConverter;

import com.smokemeet.app.domain.calls.CallDirection;
import com.smokemeet.app.domain.calls.CallOutcome;
import com.smokemeet.app.domain.calls.CallState;
import com.smokemeet.app.domain.calls.MediaType;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * Room type converters for UUIDs and domain call enums.
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class RoomTypeConverters {

    @TypeConverter
    @Nullable
    public static String fromUuid(@Nullable UUID value) {
        return value == null ? null : value.toString();
    }

    @TypeConverter
    @Nullable
    public static UUID toUuid(@Nullable String value) {
        return value == null ? null : UUID.fromString(value);
    }

    @TypeConverter
    @Nullable
    public static String fromCallDirection(@Nullable CallDirection value) {
        return enumToString(value);
    }

    @TypeConverter
    @Nullable
    public static CallDirection toCallDirection(@Nullable String value) {
        return stringToEnum(value, CallDirection.class);
    }

    @TypeConverter
    @Nullable
    public static String fromMediaType(@Nullable MediaType value) {
        return enumToString(value);
    }

    @TypeConverter
    @Nullable
    public static MediaType toMediaType(@Nullable String value) {
        return stringToEnum(value, MediaType.class);
    }

    @TypeConverter
    @Nullable
    public static String fromCallState(@Nullable CallState value) {
        return enumToString(value);
    }

    @TypeConverter
    @Nullable
    public static CallState toCallState(@Nullable String value) {
        return stringToEnum(value, CallState.class);
    }

    @TypeConverter
    @Nullable
    public static String fromCallOutcome(@Nullable CallOutcome value) {
        return enumToString(value);
    }

    @TypeConverter
    @Nullable
    public static CallOutcome toCallOutcome(@Nullable String value) {
        return stringToEnum(value, CallOutcome.class);
    }

    @Nullable
    private static <E extends Enum<E>> String enumToString(@Nullable E value) {
        return value == null ? null : value.name();
    }

    @Nullable
    private static <E extends Enum<E>> E stringToEnum(@Nullable String value, Class<E> enumClass) {
        return value == null ? null : Enum.valueOf(enumClass, value);
    }
}
