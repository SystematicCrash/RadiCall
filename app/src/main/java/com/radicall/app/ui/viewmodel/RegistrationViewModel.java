package com.radicall.app.ui.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel for {@link com.radicall.app.ui.fragment.RegistrationFragment} validating and
 * persisting the user's display name and generated {@link UUID} into {@link UserPreferences}.
 */
@HiltViewModel
public class RegistrationViewModel extends ViewModel {

    public static final int MAX_DISPLAY_NAME_LENGTH = 40;

    public enum ValidationError {
        EMPTY,
        TOO_LONG
    }

    private final UserPreferences userPreferences;
    private final MutableLiveData<ValidationError> validationError = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> registered = new MutableLiveData<>(false);

    @Inject
    public RegistrationViewModel(@NotNull UserPreferences userPreferences) {
        this.userPreferences = Objects.requireNonNull(
                userPreferences, "userPreferences must not be null"
        );
    }

    @NotNull
    public LiveData<ValidationError> validationError() {
        return validationError;
    }

    @NotNull
    public LiveData<Boolean> isRegistered() {
        return registered;
    }

    public void register(@Nullable String rawDisplayName) {
        String normalized = rawDisplayName != null ? rawDisplayName.trim() : "";
        if (normalized.isEmpty()) {
            validationError.setValue(ValidationError.EMPTY);
            return;
        }
        if (normalized.length() > MAX_DISPLAY_NAME_LENGTH) {
            validationError.setValue(ValidationError.TOO_LONG);
            return;
        }

        validationError.setValue(null);
        UUID userId = userPreferences.getUserId();
        if (userId == null) userId = UUID.randomUUID();
        userPreferences.saveUser(userId, normalized);
        registered.setValue(true);
    }

    @Nullable
    public String getSavedDisplayName() {
        return userPreferences.getDisplayName();
    }

    public void consumeRegistrationEvent() {
        if (Boolean.TRUE.equals(registered.getValue())) registered.setValue(false);
    }

    public void clearValidationError() {
        if (validationError.getValue() != null) validationError.setValue(null);
    }
}
