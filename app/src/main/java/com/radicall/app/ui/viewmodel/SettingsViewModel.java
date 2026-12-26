package com.radicall.app.ui.viewmodel;

import android.graphics.Bitmap;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.remote.probe.ServerProbeException;
import com.radicall.app.remote.probe.SignalingServerProber;
import com.radicall.app.remote.probe.StunServerProber;
import com.radicall.app.remote.probe.TurnServerProber;
import com.radicall.app.ui.util.AvatarUtils;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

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
                @Nullable String turnError,
                boolean turnUsernameEmpty,
                boolean turnCredentialEmpty
        ) implements SaveState {
            public boolean hasAnyError() {
                return displayNameEmpty
                        || signalingError != null
                        || stunError != null
                        || turnError != null
                        || turnUsernameEmpty
                        || turnCredentialEmpty;
            }
        }
    }

    private final UserPreferences userPreferences;
    private final SignalingServerProber validator;
    private final StunServerProber stunValidator;
    private final TurnServerProber turnValidator;
    private final ExecutorService executor;
    private final MutableLiveData<SaveState> saveState = new MutableLiveData<>(new SaveState.Idle());

    @Inject
    public SettingsViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull SignalingServerProber validator,
            @NotNull StunServerProber stunValidator,
            @NotNull TurnServerProber turnValidator
    ) {
        this(userPreferences, validator, stunValidator, turnValidator, Executors.newFixedThreadPool(3));
    }

    SettingsViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull SignalingServerProber validator,
            @NotNull StunServerProber stunValidator,
            @NotNull TurnServerProber turnValidator,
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

    private record ValidationOutcome(@Nullable String normalizedUrl, @Nullable String errorMessage) {
        static ValidationOutcome empty() {
            return new ValidationOutcome(null, null);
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
        var displayName = trimOrEmpty(rawDisplayName);
        var rawSignaling = trimOrEmpty(rawSignalingUrl);
        var rawStun = trimOrEmpty(rawStunUrl);
        var rawTurn = trimOrEmpty(rawTurnUrl);
        saveState.setValue(new SaveState.Saving());

        var sigFuture = validateAsync(() -> validator.validateServer(rawSignaling));
        var stunFuture = rawStun.isEmpty()
                ? CompletableFuture.completedFuture(ValidationOutcome.empty())
                : validateAsync(() -> stunValidator.probeServer(rawStun).normalizedUrl());
        var turnFuture = rawTurn.isEmpty()
                ? CompletableFuture.completedFuture(ValidationOutcome.empty())
                : validateAsync(() -> turnValidator.probeServer(rawTurn).normalizedUrl());

        boolean turnUsernameEmpty = !rawTurn.isEmpty() && (rawTurnUsername == null || rawTurnUsername.isBlank());
        boolean turnCredentialEmpty = !rawTurn.isEmpty() && (rawTurnCredential == null || rawTurnCredential.isBlank());

        CompletableFuture.allOf(sigFuture, stunFuture, turnFuture).whenComplete(
                (ignored, throwable) -> onValidationComplete(
                        displayName,
                        rawTurnUsername,
                        rawTurnCredential,
                        turnUsernameEmpty,
                        turnCredentialEmpty,
                        sigFuture.join(),
                        stunFuture.join(),
                        turnFuture.join()
                )
        );
    }

    private CompletableFuture<ValidationOutcome> validateAsync(@NotNull Supplier<String> task) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return new ValidationOutcome(task.get(), null);
            } catch (ServerProbeException e) {
                return new ValidationOutcome(null, e.getMessage());
            }
        }, executor);
    }

    private void onValidationComplete(
            @NotNull String displayName,
            @Nullable String turnUsername,
            @Nullable String turnCredential,
            boolean turnUsernameEmpty,
            boolean turnCredentialEmpty,
            @NotNull ValidationOutcome sig,
            @NotNull ValidationOutcome stun,
            @NotNull ValidationOutcome turn
    ) {
        var errors = new SaveState.ValidationErrors(
                displayName.isEmpty(),
                sig.errorMessage(),
                stun.errorMessage(),
                turn.errorMessage(),
                turnUsernameEmpty,
                turnCredentialEmpty
        );
        if (errors.hasAnyError()) {
            saveState.postValue(errors);
            return;
        }

        userPreferences.saveDisplayName(displayName);
        userPreferences.saveSignalingUrl(sig.normalizedUrl());
        userPreferences.saveStunUrl(stun.normalizedUrl());
        userPreferences.saveTurnServer(turn.normalizedUrl(), turnUsername, turnCredential);
        saveState.postValue(new SaveState.Saved());
    }

    @NotNull
    private static String trimOrEmpty(@Nullable String value) {
        return value != null ? value.trim() : "";
    }

    @Override
    protected void onCleared() {
        executor.shutdownNow();
    }
}
