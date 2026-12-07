package com.smokemeet.app.data.remote.dto;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Base class for remote DTOs that serialize to and deserialize from Socket.IO JSON payloads.
 *
 * @param <T> concrete DTO subtype
 */
public abstract class SocketPayload<T extends SocketPayload<T>> {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper()
            .setVisibility(PropertyAccessor.FIELD, JsonAutoDetect.Visibility.ANY)
            .setVisibility(PropertyAccessor.CREATOR, JsonAutoDetect.Visibility.ANY)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .configure(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES, true);

    /**
     * Serializes this DTO instance into a {@link JSONObject}.
     */
    @NotNull
    public JSONObject toJson() {
        try {
            var json = OBJECT_MAPPER.writeValueAsString(this);
            return new JSONObject(json);
        } catch (JsonProcessingException | JSONException e) {
            throw new IllegalStateException("Failed to serialize " + getClass().getSimpleName(), e);
        }
    }

    /**
     * Deserializes a Socket.IO event argument list or raw JSON string into the given DTO type.
     */
    @Nullable
    public static <T extends SocketPayload<T>> T fromJson(
            @NotNull Class<T> payloadClass, @Nullable Object... args
    ) {
        String rawJson = extractJsonString(args);
        if (rawJson == null) {
            return null;
        }
        try {
            return OBJECT_MAPPER.readValue(rawJson, payloadClass);
        } catch (JsonProcessingException ignored) {
            return null;
        }
    }

    @Nullable
    private static String extractJsonString(@Nullable Object... args) {
        if (args == null || args.length == 0) {
            return null;
        }
        Object first = args[0];
        if (first instanceof JSONObject json) {
            return json.toString();
        }
        if (first instanceof String rawJson) {
            return rawJson;
        }
        return null;
    }
}
