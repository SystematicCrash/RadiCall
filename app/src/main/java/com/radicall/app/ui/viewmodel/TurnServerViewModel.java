package com.radicall.app.ui.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.remote.probe.ServerProbeException;
import com.radicall.app.remote.probe.StunServerProber;
import com.radicall.app.remote.probe.TurnServerProber;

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

        record Error(@Nullable String message, boolean usernameEmpty, boolean credentialEmpty) implements UiState {
            public Error(@Nullable String message) {
                this(message, false, false);
            }
        }

        record Completed() implements UiState {
        }
    }

    private final UserPreferences userPreferences;
    private final TurnServerProber validator;
    private final ExecutorService executor;
    private final MutableLiveData<UiState> uiState = new MutableLiveData<>(new UiState.Idle());

    @Inject
    public TurnServerViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull TurnServerProber validator
    ) {
        this(userPreferences, validator, Executors.newSingleThreadExecutor());
    }

    TurnServerViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull TurnServerProber validator,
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
            uiState.setValue(new UiState.Error(TurnServerProber.EMPTY_URL_MESSAGE));
            return;
        }
        uiState.setValue(new UiState.Testing());
        executor.execute(() -> {
            try {
                var result = validator.probeServer(trimmed);
                uiState.postValue(new UiState.Reachable(result.latencyMs()));
            } catch (ServerProbeException e) {
                uiState.postValue(new UiState.Error(e.getMessage()));
            }
        });
    }

    public void saveAndContinue(
            @Nullable String rawUrl,
            @Nullable String rawUsername,
            @Nullable String rawCredential
    ) {
        String trimmed = rawUrl != null ? rawUrl.trim() : "";
        if (trimmed.isEmpty()) {
            userPreferences.saveTurnServer(null, null, null);
            uiState.setValue(new UiState.Completed());
            return;
        }
        boolean usernameEmpty = rawUsername == null || rawUsername.isBlank();
        boolean credentialEmpty = rawCredential == null || rawCredential.isBlank();
        if (usernameEmpty || credentialEmpty) {
            uiState.setValue(new UiState.Error(null, usernameEmpty, credentialEmpty));
            return;
        }
        uiState.setValue(new UiState.Testing());
        executor.execute(() -> probeAndSave(trimmed, rawUsername, rawCredential));
    }

    private void probeAndSave(
            @NotNull String rawUrl,
            @Nullable String rawUsername,
            @Nullable String rawCredential
    ) {
        StunServerProber.ProbeResult result;
        try {
            result = validator.probeServer(rawUrl);
        } catch (ServerProbeException e) {
            uiState.postValue(new UiState.Error(e.getMessage()));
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
