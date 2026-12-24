package com.radicall.app.ui.viewmodel;

import android.graphics.Bitmap;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.remote.validation.InvalidServerException;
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

    private record ParsedInputs(
            @NotNull String displayName,
            boolean nameEmpty,
            @NotNull String rawSignaling,
            @Nullable String signalingSyntaxError,
            @Nullable String normalizedStun,
            @Nullable String stunSyntaxError,
            @Nullable String normalizedTurn,
            @Nullable String turnSyntaxError,
            @Nullable String turnUsername,
            @Nullable String turnCredential
    ) {
    }

    public void saveSettings(
            @Nullable String rawDisplayName,
            @Nullable String rawSignalingUrl,
            @Nullable String rawStunUrl,
            @Nullable String rawTurnUrl,
            @Nullable String rawTurnUsername,
            @Nullable String rawTurnCredential
    ) {
        var inputs = parseInputs(
                rawDisplayName,
                rawSignalingUrl,
                rawStunUrl,
                rawTurnUrl,
                rawTurnUsername,
                rawTurnCredential
        );
        saveState.setValue(new SaveState.Saving());

        var signalingFuture = validateSignalingAsync(inputs);
        var stunFuture = validateStunAsync(inputs);
        var turnFuture = validateTurnAsync(inputs);

        CompletableFuture.allOf(signalingFuture, stunFuture, turnFuture).whenComplete(
                (ignored, throwable) -> onValidationComplete(
                        inputs, signalingFuture.join(), stunFuture.join(), turnFuture.join()
                )
        );
    }

    private ParsedInputs parseInputs(
            @Nullable String rawDisplayName,
            @Nullable String rawSignalingUrl,
            @Nullable String rawStunUrl,
            @Nullable String rawTurnUrl,
            @Nullable String rawTurnUsername,
            @Nullable String rawTurnCredential
    ) {
        var trimmedName = trimOrEmpty(rawDisplayName);
        var trimmedSignaling = trimOrEmpty(rawSignalingUrl);
        String signalingSyntaxError = null;
        try {
            SignalingServerValidator.normalizeUrl(trimmedSignaling);
        } catch (InvalidServerException e) {
            signalingSyntaxError = e.getMessage();
        }

        var trimmedStun = trimOrEmpty(rawStunUrl);
        var normalizedStun = trimmedStun.isEmpty() ? null : StunServerValidator.normalizeUrl(trimmedStun);
        var stunSyntaxError = syntaxErrorIfInvalid(
                trimmedStun, normalizedStun, StunServerValidator.INVALID_URL_MESSAGE
        );

        var trimmedTurn = trimOrEmpty(rawTurnUrl);
        var normalizedTurn = trimmedTurn.isEmpty() ? null : TurnServerValidator.normalizeUrl(trimmedTurn);
        var turnSyntaxError = syntaxErrorIfInvalid(
                trimmedTurn, normalizedTurn, TurnServerValidator.INVALID_URL_MESSAGE
        );

        return new ParsedInputs(
                trimmedName,
                trimmedName.isEmpty(),
                trimmedSignaling,
                signalingSyntaxError,
                normalizedStun,
                stunSyntaxError,
                normalizedTurn,
                turnSyntaxError,
                rawTurnUsername,
                rawTurnCredential
        );
    }

    @NotNull
    private static String trimOrEmpty(@Nullable String value) {
        return value != null ? value.trim() : "";
    }

    @Nullable
    private static String syntaxErrorIfInvalid(
            @NotNull String trimmed, @Nullable String normalized, @NotNull String errorMessage
    ) {
        return (!trimmed.isEmpty() && normalized == null) ? errorMessage : null;
    }

    private record SignalingOutcome(@Nullable String normalizedUrl, @Nullable String errorMessage) {
    }

    private CompletableFuture<SignalingOutcome> validateSignalingAsync(ParsedInputs inputs) {
        if (inputs.signalingSyntaxError() != null) {
            return CompletableFuture.completedFuture(new SignalingOutcome(null, inputs.signalingSyntaxError()));
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                return new SignalingOutcome(validator.validateServer(inputs.rawSignaling()), null);
            } catch (InvalidServerException e) {
                return new SignalingOutcome(null, e.getMessage());
            }
        }, executor);
    }

    private CompletableFuture<StunServerValidator.ValidationResult> validateStunAsync(ParsedInputs inputs) {
        var normalizedStun = inputs.normalizedStun();
        if (normalizedStun == null) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.supplyAsync(() -> stunValidator.probeServer(normalizedStun), executor);
    }

    private CompletableFuture<TurnServerValidator.ValidationResult> validateTurnAsync(ParsedInputs inputs) {
        var normalizedTurn = inputs.normalizedTurn();
        if (normalizedTurn == null) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.supplyAsync(() -> turnValidator.probeServer(normalizedTurn), executor);
    }

    private void onValidationComplete(
            ParsedInputs inputs,
            @Nullable SignalingOutcome signalingOutcome,
            @Nullable StunServerValidator.ValidationResult stunResult,
            @Nullable TurnServerValidator.ValidationResult turnResult
    ) {
        var sigErr = resolveSignalingError(inputs.signalingSyntaxError(), signalingOutcome);
        var stunErr = resolveStunError(inputs, stunResult);
        var turnErr = resolveTurnError(inputs, turnResult);

        var errors = new SaveState.ValidationErrors(inputs.nameEmpty(), sigErr, stunErr, turnErr);
        if (errors.hasAnyError()) {
            saveState.postValue(errors);
            return;
        }

        userPreferences.saveDisplayName(inputs.displayName());
        userPreferences.saveSignalingUrl(signalingOutcome != null ? signalingOutcome.normalizedUrl() : null);
        userPreferences.saveStunUrl(stunResult != null ? stunResult.normalizedUrl() : null);
        userPreferences.saveTurnServer(
                turnResult != null ? turnResult.normalizedUrl() : null,
                inputs.turnUsername(),
                inputs.turnCredential()
        );
        saveState.postValue(new SaveState.Saved());
    }

    @Nullable
    private String resolveSignalingError(
            @Nullable String syntaxError, @Nullable SignalingOutcome outcome
    ) {
        if (syntaxError != null) return syntaxError;
        if (outcome == null || outcome.normalizedUrl() == null) {
            return outcome != null ? outcome.errorMessage() : SignalingServerValidator.INVALID_URL_MESSAGE;
        }
        return null;
    }

    @Nullable
    private String resolveStunError(
            ParsedInputs inputs, @Nullable StunServerValidator.ValidationResult result
    ) {
        if (inputs.stunSyntaxError() != null) return inputs.stunSyntaxError();
        if (inputs.normalizedStun() == null) return null;
        if (result == null || !result.reachable() || result.normalizedUrl() == null) {
            return result != null ? result.errorMessage() : StunServerValidator.INVALID_URL_MESSAGE;
        }
        return null;
    }

    @Nullable
    private String resolveTurnError(
            ParsedInputs inputs, @Nullable TurnServerValidator.ValidationResult result
    ) {
        if (inputs.turnSyntaxError() != null) return inputs.turnSyntaxError();
        if (inputs.normalizedTurn() == null) return null;
        if (result == null || !result.reachable() || result.normalizedUrl() == null) {
            return result != null ? result.errorMessage() : TurnServerValidator.INVALID_URL_MESSAGE;
        }
        return null;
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
