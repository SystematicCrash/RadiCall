package com.radicall.app.ui.viewmodel;

import android.graphics.Bitmap;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.remote.validation.SignalingServerValidator;
import com.radicall.app.ui.util.AvatarUtils;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel for {@link com.radicall.app.ui.fragment.SettingsFragment} managing profile,
 * theme/appearance preferences, and signaling server address updates.
 */
@HiltViewModel
public class SettingsViewModel extends ViewModel {

    public sealed interface SaveState
            permits SaveState.Idle, SaveState.Saving, SaveState.Saved,
            SaveState.DisplayNameError, SaveState.SignalingError {
        record Idle() implements SaveState {
        }

        record Saving() implements SaveState {
        }

        record Saved() implements SaveState {
        }

        record DisplayNameError() implements SaveState {
        }

        record SignalingError(@Nullable String message) implements SaveState {
        }
    }

    private final UserPreferences userPreferences;
    private final SignalingServerValidator validator;
    private final ExecutorService executor;
    private final MutableLiveData<SaveState> saveState = new MutableLiveData<>(new SaveState.Idle());

    @Inject
    public SettingsViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull SignalingServerValidator validator
    ) {
        this(userPreferences, validator, Executors.newSingleThreadExecutor());
    }

    SettingsViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull SignalingServerValidator validator,
            @NotNull ExecutorService executor
    ) {
        this.userPreferences = Objects.requireNonNull(
                userPreferences, "userPreferences must not be null"
        );
        this.validator = Objects.requireNonNull(validator, "validator must not be null");
        this.executor = Objects.requireNonNull(executor, "executor must not be null");
    }

    @NotNull
    public LiveData<SaveState> saveState() {
        return saveState;
    }

    @NotNull
    public String getDisplayName() {
        String name = userPreferences.getDisplayName();
        return name != null ? name : "";
    }

    @Nullable
    public String getUserImage() {
        return userPreferences.getUserImage();
    }

    @Nullable
    public String getSignalingUrl() {
        return userPreferences.getSignalingUrl();
    }

    @NotNull
    public String getThemePalette() {
        return userPreferences.getThemePalette();
    }

    @NotNull
    public String getAppearanceMode() {
        return userPreferences.getAppearanceMode();
    }

    public void saveThemePalette(@NotNull String palette) {
        userPreferences.saveThemePalette(palette);
    }

    public void saveAppearanceMode(@NotNull String mode) {
        userPreferences.saveAppearanceMode(mode);
    }

    public void saveAvatar(@NotNull Bitmap bitmap) {
        Objects.requireNonNull(bitmap, "bitmap must not be null");
        userPreferences.saveUserImage(AvatarUtils.encodeBitmapToBase64(bitmap));
    }

    public void removeAvatar() {
        userPreferences.saveUserImage(null);
    }

    public void clearValidationErrors() {
        var current = saveState.getValue();
        if (current instanceof SaveState.DisplayNameError || current instanceof SaveState.SignalingError) {
            saveState.setValue(new SaveState.Idle());
        }
    }

    public void saveSettings(@Nullable String rawDisplayName, @Nullable String rawSignalingUrl) {
        String trimmedName = rawDisplayName != null ? rawDisplayName.trim() : "";
        if (trimmedName.isEmpty()) {
            saveState.setValue(new SaveState.DisplayNameError());
            return;
        }

        String trimmedUrl = rawSignalingUrl != null ? rawSignalingUrl.trim() : "";
        if (SignalingServerValidator.normalizeUrl(trimmedUrl) == null) {
            saveState.setValue(new SaveState.SignalingError(SignalingServerValidator.INVALID_URL_MESSAGE));
            return;
        }

        saveState.setValue(new SaveState.Saving());
        executor.execute(() -> {
            var result = validator.validateServer(trimmedUrl);
            if (!result.compatible() || result.normalizedUrl() == null) {
                saveState.postValue(new SaveState.SignalingError(result.errorMessage()));
                return;
            }
            userPreferences.saveDisplayName(trimmedName);
            userPreferences.saveSignalingUrl(result.normalizedUrl());
            saveState.postValue(new SaveState.Saved());
        });
    }

    public void resetSaveEvent() {
        if (saveState.getValue() instanceof SaveState.Saved) {
            saveState.setValue(new SaveState.Idle());
        }
    }

    @Override
    protected void onCleared() {
        executor.shutdownNow();
    }
}
