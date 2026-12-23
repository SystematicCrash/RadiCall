package com.radicall.app.ui.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.remote.validation.StunServerValidator;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel for {@link com.radicall.app.ui.fragment.StunServerFragment} managing optional custom
 * STUN server configuration and UDP reachability probing.
 */
@HiltViewModel
public class StunServerViewModel extends ViewModel {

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
    private final StunServerValidator validator;
    private final ExecutorService executor;
    private final MutableLiveData<UiState> uiState = new MutableLiveData<>(new UiState.Idle());

    @Inject
    public StunServerViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull StunServerValidator validator
    ) {
        this(userPreferences, validator, Executors.newSingleThreadExecutor());
    }

    StunServerViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull StunServerValidator validator,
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
        return userPreferences.getStunUrl();
    }

    public void clearError() {
        var current = uiState.getValue();
        if (current instanceof UiState.Error || current instanceof UiState.Reachable) {
            uiState.setValue(new UiState.Idle());
        }
    }

    public void testStunServer(@Nullable String rawUrl) {
        String trimmed = rawUrl != null ? rawUrl.trim() : "";
        if (!trimmed.isEmpty() && StunServerValidator.normalizeUrl(trimmed) == null) {
            uiState.setValue(new UiState.Error(StunServerValidator.INVALID_URL_MESSAGE));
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

    public void saveAndContinue(@Nullable String rawUrl) {
        String trimmed = rawUrl != null ? rawUrl.trim() : "";
        if (trimmed.isEmpty()) {
            userPreferences.saveStunUrl(null);
            uiState.setValue(new UiState.Completed());
            return;
        }
        String normalized = StunServerValidator.normalizeUrl(trimmed);
        if (normalized == null) {
            uiState.setValue(new UiState.Error(StunServerValidator.INVALID_URL_MESSAGE));
            return;
        }
        uiState.setValue(new UiState.Testing());
        executor.execute(() -> probeAndSave(normalized));
    }

    private void probeAndSave(@NotNull String normalizedUrl) {
        var result = validator.probeServer(normalizedUrl);
        if (!result.reachable() || result.normalizedUrl() == null) {
            uiState.postValue(new UiState.Error(result.errorMessage()));
            return;
        }
        userPreferences.saveStunUrl(result.normalizedUrl());
        uiState.postValue(new UiState.Completed());
    }

    public void skip() {
        userPreferences.saveStunUrl(null);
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
