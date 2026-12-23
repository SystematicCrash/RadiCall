package com.radicall.app.ui.viewmodel;

import android.graphics.Bitmap;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.remote.validation.SignalingServerValidator;
import com.radicall.app.remote.validation.StunServerValidator;
import com.radicall.app.remote.validation.TurnServerValidator;
import com.radicall.app.ui.util.AvatarUtils;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel for {@link com.radicall.app.ui.fragment.SettingsFragment} managing profile,
 * theme/appearance preferences, and parallel validation of WebRTC server addresses.
 */
@HiltViewModel
public class SettingsViewModel extends ViewModel {

    public sealed interface SaveState
            permits SaveState.Idle, SaveState.Saving, SaveState.Saved, SaveState.ValidationErrors {
        record Idle() implements SaveState {
        }

        record Saving() implements SaveState {
        }

        record Saved() implements SaveState {
        }

        record ValidationErrors(
                boolean displayNameEmpty,
                @Nullable String signalingError,
                @Nullable String stunError,
                @Nullable String turnError
        ) implements SaveState {
            public boolean hasAnyError() {
                return displayNameEmpty || signalingError != null || stunError != null || turnError != null;
            }
        }
    }

    private final UserPreferences userPreferences;
    private final SignalingServerValidator validator;
    private final StunServerValidator stunValidator;
    private final TurnServerValidator turnValidator;
    private final ExecutorService executor;
    private final MutableLiveData<SaveState> saveState = new MutableLiveData<>(new SaveState.Idle());

    @Inject
    public SettingsViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull SignalingServerValidator validator,
            @NotNull StunServerValidator stunValidator,
            @NotNull TurnServerValidator turnValidator
    ) {
        this(userPreferences, validator, stunValidator, turnValidator, Executors.newFixedThreadPool(3));
    }

    SettingsViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull SignalingServerValidator validator,
            @NotNull StunServerValidator stunValidator,
            @NotNull TurnServerValidator turnValidator,
            @NotNull ExecutorService executor
    ) {
        this.userPreferences = Objects.requireNonNull(
                userPreferences, "userPreferences must not be null"
        );
        this.validator = Objects.requireNonNull(validator, "validator must not be null");
        this.stunValidator = Objects.requireNonNull(stunValidator, "stunValidator must not be null");
        this.turnValidator = Objects.requireNonNull(turnValidator, "turnValidator must not be null");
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

    @Nullable
    public String getStunUrl() {
        return userPreferences.getStunUrl();
    }

    @Nullable
    public String getTurnUrl() {
        return userPreferences.getTurnUrl();
    }

    @Nullable
    public String getTurnUsername() {
        return userPreferences.getTurnUsername();
    }

    @Nullable
    public String getTurnCredential() {
        return userPreferences.getTurnCredential();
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
        if (saveState.getValue() instanceof SaveState.ValidationErrors) {
            saveState.setValue(new SaveState.Idle());
        }
    }

    public void saveSettings(
            @Nullable String rawDisplayName,
            @Nullable String rawSignalingUrl,
            @Nullable String rawStunUrl,
            @Nullable String rawTurnUrl,
            @Nullable String rawTurnUsername,
            @Nullable String rawTurnCredential
    ) {
        String trimmedName = rawDisplayName != null ? rawDisplayName.trim() : "";
        boolean nameEmpty = trimmedName.isEmpty();

        String trimmedSignaling = rawSignalingUrl != null ? rawSignalingUrl.trim() : "";
        String normalizedSignaling = SignalingServerValidator.normalizeUrl(trimmedSignaling);
        String signalingSyntaxError = normalizedSignaling == null
                ? SignalingServerValidator.INVALID_URL_MESSAGE
                : null;

        String trimmedStun = rawStunUrl != null ? rawStunUrl.trim() : "";
        String normalizedStun = trimmedStun.isEmpty() ? null : StunServerValidator.normalizeUrl(trimmedStun);
        String stunSyntaxError = (!trimmedStun.isEmpty() && normalizedStun == null)
                ? StunServerValidator.INVALID_URL_MESSAGE
                : null;

        String trimmedTurn = rawTurnUrl != null ? rawTurnUrl.trim() : "";
        String normalizedTurn = trimmedTurn.isEmpty() ? null : TurnServerValidator.normalizeUrl(trimmedTurn);
        String turnSyntaxError = (!trimmedTurn.isEmpty() && normalizedTurn == null)
                ? TurnServerValidator.INVALID_URL_MESSAGE
                : null;

        saveState.setValue(new SaveState.Saving());

        CompletableFuture<SignalingServerValidator.ValidationResult> signalingFuture =
                signalingSyntaxError != null
                        ? CompletableFuture.completedFuture(null)
                        : CompletableFuture.supplyAsync(() -> validator.validateServer(trimmedSignaling), executor);

        CompletableFuture<StunServerValidator.ValidationResult> stunFuture =
                normalizedStun == null
                        ? CompletableFuture.completedFuture(null)
                        : CompletableFuture.supplyAsync(() -> stunValidator.probeServer(normalizedStun), executor);

        CompletableFuture<TurnServerValidator.ValidationResult> turnFuture =
                normalizedTurn == null
                        ? CompletableFuture.completedFuture(null)
                        : CompletableFuture.supplyAsync(() -> turnValidator.probeServer(normalizedTurn), executor);

        CompletableFuture.allOf(signalingFuture, stunFuture, turnFuture).whenComplete((ignored, throwable) -> {
            var signalingResult = signalingFuture.join();
            var stunResult = stunFuture.join();
            var turnResult = turnFuture.join();

            String sigErr = signalingSyntaxError;
            String verifiedSignaling = null;
            if (sigErr == null) {
                if (signalingResult == null || !signalingResult.compatible() || signalingResult.normalizedUrl() == null) {
                    sigErr = signalingResult != null
                            ? signalingResult.errorMessage()
                            : SignalingServerValidator.INVALID_URL_MESSAGE;
                } else {
                    verifiedSignaling = signalingResult.normalizedUrl();
                }
            }

            String stunErr = stunSyntaxError;
            String verifiedStun = null;
            if (stunErr == null && normalizedStun != null) {
                if (stunResult == null || !stunResult.reachable() || stunResult.normalizedUrl() == null) {
                    stunErr = stunResult != null
                            ? stunResult.errorMessage()
                            : StunServerValidator.INVALID_URL_MESSAGE;
                } else {
                    verifiedStun = stunResult.normalizedUrl();
                }
            }

            String turnErr = turnSyntaxError;
            String verifiedTurn = null;
            if (turnErr == null && normalizedTurn != null) {
                if (turnResult == null || !turnResult.reachable() || turnResult.normalizedUrl() == null) {
                    turnErr = turnResult != null
                            ? turnResult.errorMessage()
                            : TurnServerValidator.INVALID_URL_MESSAGE;
                } else {
                    verifiedTurn = turnResult.normalizedUrl();
                }
            }

            var errors = new SaveState.ValidationErrors(nameEmpty, sigErr, stunErr, turnErr);
            if (errors.hasAnyError()) {
                saveState.postValue(errors);
                return;
            }

            userPreferences.saveDisplayName(trimmedName);
            userPreferences.saveSignalingUrl(verifiedSignaling);
            userPreferences.saveStunUrl(verifiedStun);
            userPreferences.saveTurnServer(verifiedTurn, rawTurnUsername, rawTurnCredential);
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
