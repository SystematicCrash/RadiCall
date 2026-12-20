package com.radicall.app.ui.fragment;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.radicall.app.R;
import com.radicall.app.databinding.FragmentProfilePhotoBinding;
import com.radicall.app.ui.util.AvatarPicker;
import com.radicall.app.ui.viewmodel.ProfilePhotoViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Profile image selection screen allowing the user to pick from Gallery, capture via Camera, or
 * skip before entering the main application.
 */
@AndroidEntryPoint
public class ProfilePhotoFragment extends Fragment {

    private FragmentProfilePhotoBinding binding;
    private ProfilePhotoViewModel viewModel;
    private final AvatarPicker avatarPicker = new AvatarPicker(
            this, bitmap -> viewModel.setAvatarBitmap(bitmap)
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
        avatarPicker.pickFromGallery();
    }

    private void onCameraClicked(@NonNull View view) {
        avatarPicker.captureWithCamera();
    }

    private void onSaveContinueClicked(@NonNull View view) {
        viewModel.saveAndContinue();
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
}
