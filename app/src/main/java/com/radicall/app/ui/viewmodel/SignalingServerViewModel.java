package com.radicall.app.ui.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.remote.validation.InvalidServerException;
import com.radicall.app.remote.validation.SignalingServerValidator;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel for {@link com.radicall.app.ui.fragment.SignalingServerFragment} validating that the
 * user-supplied URL points to a compatible RadiCall signaling server via OpenAPI inspection.
 */
@HiltViewModel
public class SignalingServerViewModel extends ViewModel {

    public sealed interface UiState permits UiState.Idle, UiState.Validating, UiState.Verified, UiState.Error {
        record Idle() implements UiState {
        }

        record Validating() implements UiState {
        }

        record Verified(boolean completed) implements UiState {
        }

        record Error(@Nullable String message) implements UiState {
        }
    }

    private final UserPreferences userPreferences;
    private final SignalingServerValidator validator;
    private final ExecutorService executor;
    private final MutableLiveData<UiState> uiState = new MutableLiveData<>(new UiState.Idle());

    @Inject
    public SignalingServerViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull SignalingServerValidator validator
    ) {
        this(userPreferences, validator, Executors.newSingleThreadExecutor());
    }

    SignalingServerViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull SignalingServerValidator validator,
            @NotNull ExecutorService executor
    ) {
        this.userPreferences = Objects.requireNonNull(userPreferences, "userPreferences must not be null");
        this.validator = Objects.requireNonNull(validator, "validator must not be null");
        this.executor = Objects.requireNonNull(executor, "executor must not be null");
    }

    @NotNull
    public LiveData<UiState> uiState() {
        return uiState;
    }

    @Nullable
    public String getSavedUrl() {
        return userPreferences.getSignalingUrl();
    }

    public void testConnection(@Nullable String rawUrl) {
        validate(rawUrl, false);
    }

    public void connectAndContinue(@Nullable String rawUrl) {
        validate(rawUrl, true);
    }

    public void clearError() {
        UiState current = uiState.getValue();
        if (current instanceof UiState.Error || current instanceof UiState.Verified) {
            uiState.setValue(new UiState.Idle());
        }
    }

    public void resetCompletedEvent() {
        UiState current = uiState.getValue();
        if (current instanceof UiState.Verified verified && verified.completed()) {
            uiState.setValue(new UiState.Verified(false));
        }
    }

    @Override
    protected void onCleared() {
        executor.shutdown();
    }

    private void validate(@Nullable String rawUrl, boolean persistAndComplete) {
        try {
            SignalingServerValidator.normalizeUrl(rawUrl);
        } catch (InvalidServerException e) {
            uiState.setValue(new UiState.Error(e.getMessage()));
            return;
        }
        uiState.setValue(new UiState.Validating());
        executor.execute(() -> performValidation(rawUrl, persistAndComplete));
    }

    private void performValidation(@Nullable String rawUrl, boolean persistAndComplete) {
        String normalizedUrl;
        try {
            normalizedUrl = validator.validateServer(rawUrl);
        } catch (InvalidServerException e) {
            uiState.postValue(new UiState.Error(e.getMessage()));
            return;
        }
        if (persistAndComplete) {
            userPreferences.saveSignalingUrl(normalizedUrl);
            uiState.postValue(new UiState.Verified(true));
        } else {
            uiState.postValue(new UiState.Verified(false));
        }
    }
}
