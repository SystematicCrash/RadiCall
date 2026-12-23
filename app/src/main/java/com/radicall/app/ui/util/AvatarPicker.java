package com.radicall.app.ui.util;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.radicall.app.R;

import java.io.IOException;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Reusable gallery and camera avatar picker for fragments, encapsulating permission checks,
 * activity result launchers, and URI decoding.
 */
public final class AvatarPicker {

    private final Fragment fragment;
    private final Consumer<Bitmap> onBitmapPicked;

    private final ActivityResultLauncher<PickVisualMediaRequest> pickMediaLauncher;
    private final ActivityResultLauncher<Void> takePhotoLauncher;
    private final ActivityResultLauncher<String> cameraPermissionLauncher;

    public AvatarPicker(@NonNull Fragment fragment, @NonNull Consumer<Bitmap> onBitmapPicked) {
        this.fragment = Objects.requireNonNull(fragment, "fragment must not be null");
        this.onBitmapPicked = Objects.requireNonNull(onBitmapPicked, "onBitmapPicked must not be null");

        this.pickMediaLauncher = fragment.registerForActivityResult(
                new ActivityResultContracts.PickVisualMedia(),
                this::onGalleryImagePicked
        );
        this.takePhotoLauncher = fragment.registerForActivityResult(
                new ActivityResultContracts.TakePicturePreview(),
                this::onCameraPhotoCaptured
        );
        this.cameraPermissionLauncher = fragment.registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                this::onCameraPermissionResult
        );
    }

    public void pickFromGallery() {
        pickMediaLauncher.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
    }

    public void captureWithCamera() {
        if (ContextCompat.checkSelfPermission(fragment.requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            takePhotoLauncher.launch(null);
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void onCameraPermissionResult(boolean granted) {
        if (granted) {
            takePhotoLauncher.launch(null);
        } else {
            Toast.makeText(
                    fragment.requireContext(),
                    R.string.profile_photo_camera_permission_denied,
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void onGalleryImagePicked(@Nullable Uri uri) {
        if (uri == null) return;
        try {
            Bitmap bitmap = AvatarUtils.decodeUri(fragment.requireContext(), uri);
            onBitmapPicked.accept(bitmap);
        } catch (IOException e) {
            Toast.makeText(
                    fragment.requireContext(),
                    R.string.profile_photo_load_failed,
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void onCameraPhotoCaptured(@Nullable Bitmap bitmap) {
        if (bitmap != null) onBitmapPicked.accept(bitmap);
    }
}
