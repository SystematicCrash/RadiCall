package com.radicall.app.ui.util;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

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
}
