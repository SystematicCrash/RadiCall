package com.radicall.app.ui.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.util.Base64;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import com.radicall.app.R;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;

/**
 * Shared UI helpers for deriving user initials and decoding Base64 avatar images.
 */
public final class AvatarUtils {

    private static final int MAX_AVATAR_DIMENSION_PX = 256;
    private static final int JPEG_QUALITY = 80;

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

    /**
     * Decodes a gallery {@link Uri} into a {@link Bitmap} using {@link ImageDecoder} on API 28+
     * and {@link BitmapFactory} on older devices.
     */
    @NotNull
    public static Bitmap decodeUri(@NotNull Context context, @NotNull Uri uri) throws IOException {
        var resolver = context.getContentResolver();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri));
        }
        try (var stream = resolver.openInputStream(uri)) {
            if (stream == null) throw new IOException("Unable to open image stream");
            Bitmap bitmap = BitmapFactory.decodeStream(stream);
            if (bitmap == null) throw new IOException("Unable to decode image stream");
            return bitmap;
        }
    }

    /**
     * Scales down and JPEG-encodes a bitmap into a Base64 string for local persistence.
     */
    @NotNull
    public static String encodeBitmapToBase64(@NotNull Bitmap source) {
        Bitmap scaled = scaleDown(source);
        var outputStream = new ByteArrayOutputStream();
        scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, outputStream);
        return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP);
    }

    /** Scales {@code source} down proportionally so its longest side fits within {@value #MAX_AVATAR_DIMENSION_PX}px. */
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
