package com.radicall.app.data.local.preferences;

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

    static final String PREFS_NAME = "radicall_user_prefs";
    static final String KEY_USER_ID = "user_id";
    static final String KEY_DISPLAY_NAME = "display_name";
    static final String KEY_USER_IMAGE = "user_image";
    static final String KEY_SIGNALING_URL = "signaling_url";
    static final String KEY_STUN_URL = "stun_url";
    static final String KEY_TURN_URL = "turn_url";
    static final String KEY_TURN_USERNAME = "turn_username";
    static final String KEY_TURN_CREDENTIAL = "turn_credential";
    static final String KEY_THEME_PALETTE = "theme_palette";
    static final String KEY_APPEARANCE_MODE = "appearance_mode";

    public static final String THEME_NORDIC = "nordic";
    public static final String THEME_OCEAN = "ocean";
    public static final String THEME_ORCHID = "orchid";

    public static final String MODE_LIGHT = "light";
    public static final String MODE_DARK = "dark";
    public static final String MODE_SYSTEM = "system";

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

    @Nullable
    public String getUserImage() {
        String image = preferences.getString(KEY_USER_IMAGE, null);
        return image != null && !image.isBlank() ? image : null;
    }

    public void saveUserImage(@Nullable String image) {
        var editor = preferences.edit();
        if (image == null || image.isBlank()) editor.remove(KEY_USER_IMAGE);
        else editor.putString(KEY_USER_IMAGE, image);
        editor.apply();
    }

    @Nullable
    public String getSignalingUrl() {
        String url = preferences.getString(KEY_SIGNALING_URL, null);
        return url != null && !url.isBlank() ? url : null;
    }

    public void saveSignalingUrl(@Nullable String url) {
        var editor = preferences.edit();
        if (url == null || url.isBlank()) editor.remove(KEY_SIGNALING_URL);
        else editor.putString(KEY_SIGNALING_URL, url.trim());
        editor.apply();
    }

    @Nullable
    public String getStunUrl() {
        String url = preferences.getString(KEY_STUN_URL, null);
        return url != null && !url.isBlank() ? url : null;
    }

    public void saveStunUrl(@Nullable String url) {
        var editor = preferences.edit();
        if (url == null || url.isBlank()) editor.remove(KEY_STUN_URL);
        else editor.putString(KEY_STUN_URL, url.trim());
        editor.apply();
    }

    @Nullable
    public String getTurnUrl() {
        String url = preferences.getString(KEY_TURN_URL, null);
        return url != null && !url.isBlank() ? url : null;
    }

    @Nullable
    public String getTurnUsername() {
        String username = preferences.getString(KEY_TURN_USERNAME, null);
        return username != null && !username.isBlank() ? username : null;
    }

    @Nullable
    public String getTurnCredential() {
        String credential = preferences.getString(KEY_TURN_CREDENTIAL, null);
        return credential != null && !credential.isBlank() ? credential : null;
    }

    public void saveTurnServer(
            @Nullable String url, @Nullable String username, @Nullable String credential
    ) {
        var editor = preferences.edit();
        if (url == null || url.isBlank()) {
            editor.remove(KEY_TURN_URL);
            editor.remove(KEY_TURN_USERNAME);
            editor.remove(KEY_TURN_CREDENTIAL);
        } else {
            editor.putString(KEY_TURN_URL, url.trim());
            if (username == null || username.isBlank()) editor.remove(KEY_TURN_USERNAME);
            else editor.putString(KEY_TURN_USERNAME, username.trim());
            if (credential == null || credential.isBlank()) editor.remove(KEY_TURN_CREDENTIAL);
            else editor.putString(KEY_TURN_CREDENTIAL, credential);
        }
        editor.apply();
    }

    public void saveDisplayName(@NotNull String displayName) {
        Objects.requireNonNull(displayName, "displayName must not be null");
        String trimmed = displayName.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("displayName must not be blank");
        }
        preferences.edit().putString(KEY_DISPLAY_NAME, trimmed).apply();
    }

    @NotNull
    public String getThemePalette() {
        String palette = preferences.getString(KEY_THEME_PALETTE, THEME_NORDIC);
        return palette != null ? palette : THEME_NORDIC;
    }

    public void saveThemePalette(@NotNull String palette) {
        Objects.requireNonNull(palette, "palette must not be null");
        preferences.edit().putString(KEY_THEME_PALETTE, palette).apply();
    }

    @NotNull
    public String getAppearanceMode() {
        String mode = preferences.getString(KEY_APPEARANCE_MODE, MODE_SYSTEM);
        return mode != null ? mode : MODE_SYSTEM;
    }

    public void saveAppearanceMode(@NotNull String mode) {
        Objects.requireNonNull(mode, "mode must not be null");
        preferences.edit().putString(KEY_APPEARANCE_MODE, mode).apply();
    }

    public void clear() {
        preferences.edit()
                .remove(KEY_USER_ID)
                .remove(KEY_DISPLAY_NAME)
                .remove(KEY_USER_IMAGE)
                .remove(KEY_SIGNALING_URL)
                .remove(KEY_STUN_URL)
                .remove(KEY_TURN_URL)
                .remove(KEY_TURN_USERNAME)
                .remove(KEY_TURN_CREDENTIAL)
                .remove(KEY_THEME_PALETTE)
                .remove(KEY_APPEARANCE_MODE)
                .apply();
    }
}
