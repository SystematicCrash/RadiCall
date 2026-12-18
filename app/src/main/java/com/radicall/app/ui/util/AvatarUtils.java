package com.radicall.app.ui.util;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import com.radicall.app.R;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Shared UI helpers for deriving user initials and decoding Base64 avatar images.
 */
public final class AvatarUtils {

    private AvatarUtils() {
    }

    @NotNull
    public static String getInitials(@Nullable String displayName) {
        String trimmed = displayName != null ? displayName.trim() : "";
        if (trimmed.isEmpty()) return "?";
        String[] parts = trimmed.split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, 1).toUpperCase(Locale.ROOT);
        }
        String first = parts[0].substring(0, 1).toUpperCase(Locale.ROOT);
        String last = parts[parts.length - 1].substring(0, 1).toUpperCase(Locale.ROOT);
        return first + last;
    }

    @Nullable
    public static Bitmap decodeBase64(@Nullable String base64) {
        if (base64 == null || base64.isBlank()) return null;
        try {
            byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    /**
     * Binds a user's display name initials and optional Base64 avatar into a profile button.
     */
    public static void bindSelfProfile(
            @NotNull View container,
            @NotNull ImageView avatarView,
            @NotNull TextView initialsView,
            @NotNull String displayName,
            @Nullable String base64Image
    ) {
        container.setContentDescription(container.getContext().getString(R.string.home_profile_cd, displayName));
        initialsView.setText(getInitials(displayName));

        var avatar = decodeBase64(base64Image);
        if (avatar != null) {
            avatarView.setImageBitmap(avatar);
            avatarView.setVisibility(View.VISIBLE);
            initialsView.setVisibility(View.GONE);
        } else {
            avatarView.setVisibility(View.GONE);
            initialsView.setVisibility(View.VISIBLE);
        }
    }
}
