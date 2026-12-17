package com.radicall.app.ui.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;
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

    public enum Status {
        IDLE,
        VALIDATING,
        VERIFIED,
        ERROR
    }

    public record UiState(
            @NotNull Status status,
            @Nullable String errorMessage,
            boolean completed
    ) {
    }

    private final UserPreferences userPreferences;
    private final SignalingServerValidator validator;
    private final ExecutorService executor;
    private final MutableLiveData<UiState> uiState =
            new MutableLiveData<>(new UiState(Status.IDLE, null, false));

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
        if (current != null && (current.status() == Status.ERROR || current.status() == Status.VERIFIED)) {
            uiState.setValue(new UiState(Status.IDLE, null, false));
        }
    }

    @Override
    protected void onCleared() {
        executor.shutdown();
        super.onCleared();
    }

    private void validate(@Nullable String rawUrl, boolean persistAndComplete) {
        if (SignalingServerValidator.normalizeUrl(rawUrl) == null) {
            var invalidResult = validator.validateServer(rawUrl);
            uiState.setValue(new UiState(Status.ERROR, invalidResult.errorMessage(), false));
            return;
        }
        uiState.setValue(new UiState(Status.VALIDATING, null, false));
        executor.execute(() -> {
            var result = validator.validateServer(rawUrl);
            if (!result.compatible() || result.normalizedUrl() == null) {
                uiState.postValue(new UiState(Status.ERROR, result.errorMessage(), false));
                return;
            }
            if (persistAndComplete) {
                userPreferences.saveSignalingUrl(result.normalizedUrl());
                uiState.postValue(new UiState(Status.VERIFIED, null, true));
            } else {
                uiState.postValue(new UiState(Status.VERIFIED, null, false));
            }
        });
    }
}
