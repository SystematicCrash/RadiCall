package com.radicall.app.ui.fragment;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.transition.TransitionManager;

import com.radicall.app.R;
import com.radicall.app.databinding.FragmentSignalingServerBinding;
import com.radicall.app.ui.viewmodel.SignalingServerViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Onboarding step where the user enters and validates a compatible RadiCall signaling server URL.
 */
@AndroidEntryPoint
public class SignalingServerFragment extends Fragment {

    private FragmentSignalingServerBinding binding;
    private SignalingServerViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentSignalingServerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(SignalingServerViewModel.class);

        String savedUrl = viewModel.getSavedUrl();
        if (savedUrl != null) binding.etSignalingUrl.setText(savedUrl);

        binding.btnBack.setOnClickListener(this::onBackClicked);
        binding.btnConnect.setOnClickListener(this::onConnectClicked);
        binding.btnTestConnection.setOnClickListener(this::onTestClicked);
        binding.etSignalingUrl.setOnEditorActionListener(this::onUrlEditorAction);
        binding.etSignalingUrl.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.clearError();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        viewModel.uiState().observe(getViewLifecycleOwner(), this::renderUiState);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void onBackClicked(@NonNull View view) {
        var navController = NavHostFragment.findNavController(this);
        if (!navController.popBackStack()) {
            navController.navigate(R.id.action_signaling_server_to_profile_photo);
        }
    }

    private void onConnectClicked(@NonNull View view) {
        viewModel.connectAndContinue(getCurrentUrlInput());
    }

    private void onTestClicked(@NonNull View view) {
        viewModel.testConnection(getCurrentUrlInput());
    }

    private boolean onUrlEditorAction(@NonNull TextView view, int actionId, @Nullable KeyEvent event) {
        if (actionId == EditorInfo.IME_ACTION_DONE) {
            viewModel.connectAndContinue(getCurrentUrlInput());
            return true;
        }
        return false;
    }

    @Nullable
    private String getCurrentUrlInput() {
        var text = binding.etSignalingUrl.getText();
        return text != null ? text.toString() : null;
    }

    private void renderUiState(@NonNull SignalingServerViewModel.UiState state) {
        boolean isValidating = state instanceof SignalingServerViewModel.UiState.Validating;
        binding.btnConnect.setEnabled(!isValidating);
        binding.btnTestConnection.setEnabled(!isValidating);

        TransitionManager.beginDelayedTransition((ViewGroup) binding.getRoot());

        if (state instanceof SignalingServerViewModel.UiState.Error error) {
            binding.tilSignalingUrl.setError(error.message());
            setValidationStatusVisible(false);
            return;
        }

        binding.tilSignalingUrl.setError(null);
        if (isValidating) {
            binding.tvValidationStatus.setTextColor(binding.tvSubtitle.getCurrentTextColor());
            binding.tvValidationStatus.setText(R.string.signaling_testing_status);
            setValidationStatusVisible(true);
        } else if (state instanceof SignalingServerViewModel.UiState.Verified verified) {
            binding.tvValidationStatus.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.status_success)
            );
            binding.tvValidationStatus.setText(R.string.signaling_verified_status);
            setValidationStatusVisible(true);
            if (verified.completed()) {
                viewModel.consumeCompletedEvent();
                NavHostFragment.findNavController(this).navigate(R.id.action_signaling_server_to_main_tabs);
            }
        } else {
            setValidationStatusVisible(false);
        }
    }

    private void setValidationStatusVisible(boolean visible) {
        var statusView = binding.tvValidationStatus;
        statusView.animate().cancel();
        if (visible) {
            if (statusView.getVisibility() != View.VISIBLE) {
                statusView.setAlpha(0f);
                statusView.setVisibility(View.VISIBLE);
            }
            statusView.animate().alpha(1f).setDuration(200L).start();
        } else if (statusView.getVisibility() == View.VISIBLE) {
            statusView.animate()
                    .alpha(0f)
                    .setDuration(150L)
                    .withEndAction(() -> {
                        if (binding != null) statusView.setVisibility(View.INVISIBLE);
                    })
                    .start();
        }
    }
}
