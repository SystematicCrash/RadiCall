package com.radicall.app.ui.fragment;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.radicall.app.R;
import com.radicall.app.databinding.FragmentProfilePhotoBinding;
import com.radicall.app.ui.viewmodel.ProfilePhotoViewModel;

import java.io.IOException;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Profile image selection screen allowing the user to pick from Gallery, capture via Camera, or
 * skip before entering the main application.
 */
@AndroidEntryPoint
public class ProfilePhotoFragment extends Fragment {

    private FragmentProfilePhotoBinding binding;
    private ProfilePhotoViewModel viewModel;

    private final ActivityResultLauncher<PickVisualMediaRequest> pickMediaLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.PickVisualMedia(),
                    this::onGalleryImagePicked
            );

    private final ActivityResultLauncher<Void> takePhotoLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.TakePicturePreview(),
                    this::onCameraPhotoCaptured
            );

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    this::onCameraPermissionResult
            );

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentProfilePhotoBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(ProfilePhotoViewModel.class);

        binding.tvDisplayName.setText(viewModel.getDisplayName());
        binding.tvAvatarInitials.setText(viewModel.getInitials());

        binding.btnBack.setOnClickListener(this::onBackClicked);
        binding.btnSkip.setOnClickListener(this::onSkipClicked);
        binding.btnEditAvatar.setOnClickListener(this::onGalleryClicked);
        binding.cardGallery.setOnClickListener(this::onGalleryClicked);
        binding.cardCamera.setOnClickListener(this::onCameraClicked);
        binding.btnSaveContinue.setOnClickListener(this::onSaveContinueClicked);

        viewModel.selectedAvatar().observe(getViewLifecycleOwner(), this::renderAvatar);
        viewModel.isCompleted().observe(getViewLifecycleOwner(), this::onCompletedChanged);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void onBackClicked(@NonNull View view) {
        var navController = NavHostFragment.findNavController(this);
        if (!navController.popBackStack()) {
            navController.navigate(R.id.action_profile_photo_to_registration);
        }
    }

    private void onSkipClicked(@NonNull View view) {
        viewModel.skip();
    }

    private void onGalleryClicked(@NonNull View view) {
        pickMediaLauncher.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
    }

    private void onCameraClicked(@NonNull View view) {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            takePhotoLauncher.launch(null);
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void onSaveContinueClicked(@NonNull View view) {
        viewModel.saveAndContinue();
    }

    private void onCameraPermissionResult(boolean granted) {
        if (granted) {
            takePhotoLauncher.launch(null);
        } else {
            Toast.makeText(
                    requireContext(),
                    R.string.profile_photo_camera_permission_denied,
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void onGalleryImagePicked(@Nullable Uri uri) {
        if (uri == null) return;
        try {
            Bitmap bitmap = decodeUri(uri);
            viewModel.setAvatarBitmap(bitmap);
        } catch (IOException e) {
            Toast.makeText(requireContext(), R.string.profile_photo_load_failed, Toast.LENGTH_SHORT)
                    .show();
        }
    }

    private void onCameraPhotoCaptured(@Nullable Bitmap bitmap) {
        if (bitmap != null) viewModel.setAvatarBitmap(bitmap);
    }

    private void renderAvatar(@Nullable Bitmap bitmap) {
        if (bitmap == null) {
            binding.ivAvatarPreview.setVisibility(View.GONE);
            binding.tvAvatarInitials.setVisibility(View.VISIBLE);
            return;
        }
        binding.ivAvatarPreview.setImageBitmap(bitmap);
        binding.ivAvatarPreview.setVisibility(View.VISIBLE);
        binding.tvAvatarInitials.setVisibility(View.GONE);
    }

    private void onCompletedChanged(@Nullable Boolean completed) {
        if (Boolean.TRUE.equals(completed)) {
            viewModel.consumeCompletedEvent();
            NavHostFragment.findNavController(this).navigate(R.id.action_profile_photo_to_signaling_server);
        }
    }

    @NonNull
    private Bitmap decodeUri(@NonNull Uri uri) throws IOException {
        var resolver = requireContext().getContentResolver();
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
}
