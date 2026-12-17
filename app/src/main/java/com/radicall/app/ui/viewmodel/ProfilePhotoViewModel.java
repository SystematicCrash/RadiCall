package com.radicall.app.ui.viewmodel;

import android.graphics.Bitmap;
import android.util.Base64;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.util.Locale;
import java.util.Objects;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel for {@link com.radicall.app.ui.fragment.ProfilePhotoFragment} managing avatar preview,
 * initials derivation, and Base64 image persistence into {@link UserPreferences}.
 */
@HiltViewModel
public class ProfilePhotoViewModel extends ViewModel {

    private static final int MAX_AVATAR_DIMENSION_PX = 256;
    private static final int JPEG_QUALITY = 80;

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
        String name = getDisplayName().trim();
        if (name.isEmpty()) return "?";
        String[] parts = name.split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, 1).toUpperCase(Locale.ROOT);
        }
        String first = parts[0].substring(0, 1).toUpperCase(Locale.ROOT);
        String last = parts[parts.length - 1].substring(0, 1).toUpperCase(Locale.ROOT);
        return first + last;
    }

    public void setAvatarBitmap(@Nullable Bitmap bitmap) {
        selectedAvatar.setValue(bitmap);
    }

    public void saveAndContinue() {
        Bitmap bitmap = selectedAvatar.getValue();
        userPreferences.saveUserImage(bitmap != null ? encodeBitmapToBase64(bitmap) : null);
        completed.setValue(true);
    }

    public void skip() {
        userPreferences.saveUserImage(null);
        completed.setValue(true);
    }

    @NotNull
    private static String encodeBitmapToBase64(@NotNull Bitmap source) {
        Bitmap scaled = scaleDown(source);
        var outputStream = new ByteArrayOutputStream();
        scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream);
        return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP);
    }

    @NotNull
    private static Bitmap scaleDown(@NotNull Bitmap source) {
        int width = source.getWidth();
        int height = source.getHeight();
        int maxSide = Math.max(width, height);
        if (maxSide <= MAX_AVATAR_DIMENSION_PX) return source;
        float ratio = (float) MAX_AVATAR_DIMENSION_PX / maxSide;
        int targetWidth = Math.max(1, Math.round(width * ratio));
        int targetHeight = Math.max(1, Math.round(height * ratio));
        return Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true);
    }
}
