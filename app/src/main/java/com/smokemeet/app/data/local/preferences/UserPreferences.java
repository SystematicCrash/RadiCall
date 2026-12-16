package com.smokemeet.app.data.local.preferences;

import android.content.Context;
import android.content.SharedPreferences;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

import javax.inject.Inject;
import javax.inject.Singleton;

import dagger.hilt.android.qualifiers.ApplicationContext;

/**
 * Persists local user registration state ({@code userId} and {@code displayName}) in
 * {@link SharedPreferences}.
 */
@Singleton
public class UserPreferences {

    static final String PREFS_NAME = "smokemeet_user_prefs";
    static final String KEY_USER_ID = "user_id";
    static final String KEY_DISPLAY_NAME = "display_name";

    private final SharedPreferences preferences;

    @Inject
    public UserPreferences(@ApplicationContext @NotNull Context context) {
        this(Objects.requireNonNull(context, "context must not be null")
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE));
    }

    public UserPreferences(@NotNull SharedPreferences preferences) {
        this.preferences = Objects.requireNonNull(preferences, "preferences must not be null");
    }

    public boolean isRegistered() {
        return getUserId() != null && getDisplayName() != null;
    }

    @Nullable
    public UUID getUserId() {
        String raw = preferences.getString(KEY_USER_ID, null);
        if (raw == null || raw.isBlank()) return null;
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    @Nullable
    public String getDisplayName() {
        String name = preferences.getString(KEY_DISPLAY_NAME, null);
        if (name == null) return null;
        String trimmed = name.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public void saveUser(@NotNull UUID userId, @NotNull String displayName) {
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(displayName, "displayName must not be null");
        String trimmed = displayName.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("displayName must not be blank");
        }
        preferences.edit()
                .putString(KEY_USER_ID, userId.toString())
                .putString(KEY_DISPLAY_NAME, trimmed)
                .apply();
    }

    public void clear() {
        preferences.edit()
                .remove(KEY_USER_ID)
                .remove(KEY_DISPLAY_NAME)
                .apply();
    }
}
