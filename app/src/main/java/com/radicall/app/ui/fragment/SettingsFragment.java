package com.radicall.app.ui.fragment;

import android.Manifest;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.transition.TransitionManager;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.radicall.app.R;
import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.databinding.FragmentSettingsBinding;
import com.radicall.app.ui.util.AvatarUtils;
import com.radicall.app.ui.util.ThemeManager;
import com.radicall.app.ui.util.ViewUtils;
import com.radicall.app.ui.viewmodel.SettingsViewModel;
import com.radicall.app.ui.viewmodel.TopBarViewModel;

import java.io.IOException;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Settings screen allowing the user to update their profile, immediately switch theme
 * palettes and appearance modes, and configure the WebRTC signaling server address.
 */
@AndroidEntryPoint
public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;
    private SettingsViewModel viewModel;
    private TopBarViewModel topBarViewModel;

    // TODO Duplicated between ProfilePhotoFragment and this Fragment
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
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(SettingsViewModel.class);
        topBarViewModel = new ViewModelProvider(requireActivity()).get(TopBarViewModel.class);

        bindInitialState(savedInstanceState == null);
        setupListeners();

        viewModel.saveState().observe(getViewLifecycleOwner(), this::renderSaveState);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void bindInitialState(boolean populateInputs) {
        String displayName = viewModel.getDisplayName();
        binding.tvProfileName.setText(displayName);
        renderAvatar(displayName, viewModel.getUserImage());

        String signalingUrl = viewModel.getSignalingUrl();
        binding.tvSignalingBadge.setText(signalingUrl != null
                ? R.string.settings_signaling_connected
                : R.string.settings_signaling_not_configured);

        if (populateInputs) {
            binding.etDisplayName.setText(displayName);
            if (signalingUrl != null) binding.etSignalingUrl.setText(signalingUrl);
        }

        renderThemeSelection(viewModel.getThemePalette());
        renderAppearanceSelection(viewModel.getAppearanceMode());
    }

    private void setupListeners() {
        binding.btnChangePhoto.setOnClickListener(v -> showPhotoSourceDialog());

        var clearErrorWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.clearValidationErrors();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        };
        binding.etDisplayName.addTextChangedListener(clearErrorWatcher);
        binding.etSignalingUrl.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.clearValidationErrors();
                ViewUtils.setStatusVisible(binding.tvValidationStatus, false);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        binding.cardThemeCyberpunk.setOnClickListener(
                v -> onThemePaletteSelected(UserPreferences.THEME_CYBERPUNK)
        );
        binding.cardThemeCrimson.setOnClickListener(
                v -> onThemePaletteSelected(UserPreferences.THEME_CRIMSON)
        );
        binding.cardThemeArctic.setOnClickListener(
                v -> onThemePaletteSelected(UserPreferences.THEME_ARCTIC)
        );

        binding.btnModeLight.setOnClickListener(
                v -> onAppearanceModeSelected(UserPreferences.MODE_LIGHT)
        );
        binding.btnModeDark.setOnClickListener(
                v -> onAppearanceModeSelected(UserPreferences.MODE_DARK)
        );
        binding.btnModeSystem.setOnClickListener(
                v -> onAppearanceModeSelected(UserPreferences.MODE_SYSTEM)
        );

        binding.btnSaveSettings.setOnClickListener(v -> {
            var nameText = binding.etDisplayName.getText();
            var urlText = binding.etSignalingUrl.getText();
            viewModel.saveSettings(
                    nameText != null ? nameText.toString() : null,
                    urlText != null ? urlText.toString() : null
            );
        });
    }

    private void onThemePaletteSelected(@NonNull String palette) {
        if (palette.equals(viewModel.getThemePalette())) return;
        viewModel.saveThemePalette(palette);
        ThemeManager.prepareThemeTransition(requireActivity());
        requireActivity().recreate();
    }

    private void onAppearanceModeSelected(@NonNull String mode) {
        if (mode.equals(viewModel.getAppearanceMode())) return;
        viewModel.saveAppearanceMode(mode);
        renderAppearanceSelection(mode);
        ThemeManager.prepareThemeTransition(requireActivity());
        ThemeManager.applyAppearanceMode(requireContext(), mode);
        if (binding != null) {
            binding.getRoot().postDelayed(ThemeManager::clearPendingTransition, 300L);
        }
    }

    private void renderThemeSelection(@NonNull String activePalette) {
        applyThemeOptionStyle(
                binding.cardThemeCyberpunk,
                binding.tvThemeCyberpunk,
                binding.ivCheckCyberpunk,
                UserPreferences.THEME_CYBERPUNK.equals(activePalette)
        );
        applyThemeOptionStyle(
                binding.cardThemeCrimson,
                binding.tvThemeCrimson,
                binding.ivCheckCrimson,
                UserPreferences.THEME_CRIMSON.equals(activePalette)
        );
        applyThemeOptionStyle(
                binding.cardThemeArctic,
                binding.tvThemeArctic,
                binding.ivCheckArctic,
                UserPreferences.THEME_ARCTIC.equals(activePalette)
        );
    }

    private void applyThemeOptionStyle(
            @NonNull MaterialCardView card,
            @NonNull TextView label,
            @NonNull ImageView checkIcon,
            boolean selected
    ) {
        int bgColor = MaterialColors.getColor(
                card,
                selected ? com.google.android.material.R.attr.colorSecondaryContainer : android.R.attr.colorBackground
        );
        int strokeColor = MaterialColors.getColor(
                card,
                selected ? androidx.appcompat.R.attr.colorPrimary : com.google.android.material.R.attr.colorOutlineVariant
        );
        int textColor = MaterialColors.getColor(
                card,
                selected ? com.google.android.material.R.attr.colorOnSecondaryContainer : com.google.android.material.R.attr.colorOnSurface
        );

        card.setCardBackgroundColor(bgColor);
        card.setStrokeColor(strokeColor);
        label.setTextColor(textColor);
        checkIcon.setVisibility(selected ? View.VISIBLE : View.GONE);
    }

    private void renderAppearanceSelection(@NonNull String activeMode) {
        applyModeButtonStyle(binding.btnModeLight, UserPreferences.MODE_LIGHT.equals(activeMode));
        applyModeButtonStyle(binding.btnModeDark, UserPreferences.MODE_DARK.equals(activeMode));
        applyModeButtonStyle(binding.btnModeSystem, UserPreferences.MODE_SYSTEM.equals(activeMode));
    }

    private void applyModeButtonStyle(@NonNull MaterialButton button, boolean selected) {
        int bgColor = selected
                ? MaterialColors.getColor(button, androidx.appcompat.R.attr.colorPrimary)
                : Color.TRANSPARENT;
        int textColor = MaterialColors.getColor(
                button,
                selected ? com.google.android.material.R.attr.colorOnPrimary : com.google.android.material.R.attr.colorOnSurfaceVariant
        );
        button.setBackgroundTintList(ColorStateList.valueOf(bgColor));
        button.setTextColor(textColor);
    }

    private void renderSaveState(@NonNull SettingsViewModel.SaveState state) {
        boolean isSaving = state instanceof SettingsViewModel.SaveState.Saving;
        binding.btnSaveSettings.setEnabled(!isSaving);

        TransitionManager.beginDelayedTransition((ViewGroup) binding.getRoot());

        if (state instanceof SettingsViewModel.SaveState.DisplayNameError) {
            binding.tilDisplayName.setError(getString(R.string.reg_display_name_error_empty));
            binding.tilSignalingUrl.setError(null);
            ViewUtils.setStatusVisible(binding.tvValidationStatus, false);
            return;
        }
        if (state instanceof SettingsViewModel.SaveState.SignalingError error) {
            binding.tilDisplayName.setError(null);
            binding.tilSignalingUrl.setError(error.message());
            ViewUtils.setStatusVisible(binding.tvValidationStatus, false);
            return;
        }

        binding.tilDisplayName.setError(null);
        binding.tilSignalingUrl.setError(null);

        if (isSaving) {
            binding.tvValidationStatus.setTextColor(MaterialColors.getColor(
                    binding.tvValidationStatus,
                    com.google.android.material.R.attr.colorOnSurfaceVariant
            ));
            binding.tvValidationStatus.setText(R.string.signaling_testing_status);
            ViewUtils.setStatusVisible(binding.tvValidationStatus, true);
        } else if (state instanceof SettingsViewModel.SaveState.Saved) {
            viewModel.consumeSaveEvent();
            String updatedName = viewModel.getDisplayName();
            binding.tvProfileName.setText(updatedName);
            renderAvatar(updatedName, viewModel.getUserImage());
            String signalingUrl = viewModel.getSignalingUrl();
            binding.tvSignalingBadge.setText(signalingUrl != null
                    ? R.string.settings_signaling_connected
                    : R.string.settings_signaling_not_configured);
            if (signalingUrl != null) {
                binding.tvValidationStatus.setTextColor(
                        ContextCompat.getColor(requireContext(), R.color.status_success)
                );
                binding.tvValidationStatus.setText(R.string.signaling_verified_status);
                ViewUtils.setStatusVisible(binding.tvValidationStatus, true);
            } else {
                ViewUtils.setStatusVisible(binding.tvValidationStatus, false);
            }
            topBarViewModel.notifyProfileUpdated();
            Toast.makeText(requireContext(), R.string.settings_saved_toast, Toast.LENGTH_SHORT).show();
        }
    }

    private void renderAvatar(@NonNull String displayName, @Nullable String base64Image) {
        binding.tvAvatarInitials.setText(AvatarUtils.getInitials(displayName));
        Bitmap avatar = AvatarUtils.decodeBase64(base64Image);
        if (avatar != null) {
            binding.ivAvatarPreview.setImageBitmap(avatar);
            binding.ivAvatarPreview.setVisibility(View.VISIBLE);
            binding.tvAvatarInitials.setVisibility(View.GONE);
        } else {
            binding.ivAvatarPreview.setVisibility(View.GONE);
            binding.tvAvatarInitials.setVisibility(View.VISIBLE);
        }
    }

    private void showPhotoSourceDialog() {
        CharSequence[] options = {
                getString(R.string.settings_photo_gallery),
                getString(R.string.settings_photo_camera)
        };
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_photo_picker_title)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        pickMediaLauncher.launch(new PickVisualMediaRequest.Builder()
                                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                                .build());
                    } else if (ContextCompat.checkSelfPermission(
                            requireContext(), Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED) {
                        takePhotoLauncher.launch(null);
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
                    }
                })
                .show();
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
            onNewAvatarBitmap(bitmap);
        } catch (IOException e) {
            Toast.makeText(requireContext(), R.string.profile_photo_load_failed, Toast.LENGTH_SHORT)
                    .show();
        }
    }

    private void onCameraPhotoCaptured(@Nullable Bitmap bitmap) {
        if (bitmap != null) onNewAvatarBitmap(bitmap);
    }

    private void onNewAvatarBitmap(@NonNull Bitmap bitmap) {
        viewModel.saveAvatar(bitmap);
        renderAvatar(viewModel.getDisplayName(), viewModel.getUserImage());
        topBarViewModel.notifyProfileUpdated();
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
