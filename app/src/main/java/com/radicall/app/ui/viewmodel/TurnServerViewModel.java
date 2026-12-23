package com.radicall.app.ui.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.remote.validation.TurnServerValidator;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel for {@link com.radicall.app.ui.fragment.TurnServerFragment} managing optional custom
 * TURN relay configuration and reachability probing.
 */
@HiltViewModel
public class TurnServerViewModel extends ViewModel {

    public sealed interface UiState
            permits UiState.Idle, UiState.Testing, UiState.Reachable, UiState.Error, UiState.Completed {
        record Idle() implements UiState {
        }

        record Testing() implements UiState {
        }

        record Reachable(long latencyMs) implements UiState {
        }

        record Error(@Nullable String message) implements UiState {
        }

        record Completed() implements UiState {
        }
    }

    private final UserPreferences userPreferences;
    private final TurnServerValidator validator;
    private final ExecutorService executor;
    private final MutableLiveData<UiState> uiState = new MutableLiveData<>(new UiState.Idle());

    @Inject
    public TurnServerViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull TurnServerValidator validator
    ) {
        this(userPreferences, validator, Executors.newSingleThreadExecutor());
    }

    TurnServerViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull TurnServerValidator validator,
            @NotNull ExecutorService executor
    ) {
        this.userPreferences = Objects.requireNonNull(
                userPreferences, "userPreferences must not be null"
        );
        this.validator = Objects.requireNonNull(validator, "validator must not be null");
        this.executor = Objects.requireNonNull(executor, "executor must not be null");
    }

    @NotNull
    public LiveData<UiState> uiState() {
        return uiState;
    }

    @Nullable
    public String getSavedUrl() {
        return userPreferences.getTurnUrl();
    }

    @Nullable
    public String getSavedUsername() {
        return userPreferences.getTurnUsername();
    }

    @Nullable
    public String getSavedCredential() {
        return userPreferences.getTurnCredential();
    }

    public void clearError() {
        var current = uiState.getValue();
        if (current instanceof UiState.Error || current instanceof UiState.Reachable) {
            uiState.setValue(new UiState.Idle());
        }
    }

    public void testTurnServer(@Nullable String rawUrl) {
        String trimmed = rawUrl != null ? rawUrl.trim() : "";
        if (trimmed.isEmpty()) {
            uiState.setValue(new UiState.Error(TurnServerValidator.EMPTY_URL_MESSAGE));
            return;
        }
        if (TurnServerValidator.normalizeUrl(trimmed) == null) {
            uiState.setValue(new UiState.Error(TurnServerValidator.INVALID_URL_MESSAGE));
            return;
        }
        uiState.setValue(new UiState.Testing());
        executor.execute(() -> {
            var result = validator.probeServer(trimmed);
            if (result.reachable()) {
                uiState.postValue(new UiState.Reachable(result.latencyMs()));
            } else {
                uiState.postValue(new UiState.Error(result.errorMessage()));
            }
        });
    }

    public void saveAndContinue(
            @Nullable String rawUrl, @Nullable String rawUsername, @Nullable String rawCredential
    ) {
        String trimmed = rawUrl != null ? rawUrl.trim() : "";
        if (trimmed.isEmpty()) {
            userPreferences.saveTurnServer(null, null, null);
            uiState.setValue(new UiState.Completed());
            return;
        }
        String normalized = TurnServerValidator.normalizeUrl(trimmed);
        if (normalized == null) {
            uiState.setValue(new UiState.Error(TurnServerValidator.INVALID_URL_MESSAGE));
            return;
        }
        uiState.setValue(new UiState.Testing());
        executor.execute(() -> probeAndSave(normalized, rawUsername, rawCredential));
    }

    private void probeAndSave(
            @NotNull String normalizedUrl, @Nullable String rawUsername, @Nullable String rawCredential
    ) {
        var result = validator.probeServer(normalizedUrl);
        if (!result.reachable() || result.normalizedUrl() == null) {
            uiState.postValue(new UiState.Error(result.errorMessage()));
            return;
        }
        userPreferences.saveTurnServer(result.normalizedUrl(), rawUsername, rawCredential);
        uiState.postValue(new UiState.Completed());
    }

    public void skip() {
        userPreferences.saveTurnServer(null, null, null);
        uiState.setValue(new UiState.Completed());
    }

    public void resetCompletedEvent() {
        if (uiState.getValue() instanceof UiState.Completed) {
            uiState.setValue(new UiState.Idle());
        }
    }

    @Override
    protected void onCleared() {
        executor.shutdownNow();
    }
}
