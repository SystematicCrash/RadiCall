package com.radicall.app.ui.viewmodel;

import android.graphics.Bitmap;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.ui.util.AvatarUtils;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel for {@link com.radicall.app.ui.fragment.ProfilePhotoFragment} managing avatar preview,
 * initials derivation, and Base64 image persistence into {@link UserPreferences}.
 */
@HiltViewModel
public class ProfilePhotoViewModel extends ViewModel {

    private final UserPreferences userPreferences;
    private final MutableLiveData<Bitmap> selectedAvatar = new MutableLiveData<>(null);
    private final MutableLiveData<Boolean> completed = new MutableLiveData<>(false);

    @Inject
    public ProfilePhotoViewModel(@NotNull UserPreferences userPreferences) {
        this.userPreferences = Objects.requireNonNull(
                userPreferences, "userPreferences must not be null"
        );
    }

    @NotNull
    public LiveData<Bitmap> selectedAvatar() {
        return selectedAvatar;
    }

    @NotNull
    public LiveData<Boolean> isCompleted() {
        return completed;
    }

    @NotNull
    public String getDisplayName() {
        String name = userPreferences.getDisplayName();
        return name != null ? name : "";
    }

    @NotNull
    public String getInitials() {
        return AvatarUtils.getInitials(getDisplayName());
    }

    public void setAvatarBitmap(@Nullable Bitmap bitmap) {
        selectedAvatar.setValue(bitmap);
    }

    public void saveAndContinue() {
        Bitmap bitmap = selectedAvatar.getValue();
        userPreferences.saveUserImage(
                bitmap != null ? AvatarUtils.encodeBitmapToBase64(bitmap) : null
        );
        completed.setValue(true);
    }

    public void skip() {
        userPreferences.saveUserImage(null);
        completed.setValue(true);
    }

    public void consumeCompletedEvent() {
        if (Boolean.TRUE.equals(completed.getValue())) completed.setValue(false);
    }
}
