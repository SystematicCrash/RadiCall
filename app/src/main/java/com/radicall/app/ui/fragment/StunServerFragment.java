package com.radicall.app.ui.fragment;

import android.content.res.ColorStateList;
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
import com.radicall.app.databinding.FragmentStunServerBinding;
import com.radicall.app.ui.viewmodel.StunServerViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Onboarding step where the user optionally configures and tests a custom STUN server URL.
 */
@AndroidEntryPoint
public class StunServerFragment extends Fragment {

    private FragmentStunServerBinding binding;
    private StunServerViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentStunServerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(StunServerViewModel.class);

        String savedUrl = viewModel.getSavedUrl();
        if (savedUrl != null) binding.etStunUrl.setText(savedUrl);

        binding.btnBack.setOnClickListener(this::onBackClicked);
        binding.btnSkip.setOnClickListener(v -> viewModel.skip());
        binding.btnSaveContinue.setOnClickListener(v -> viewModel.saveAndContinue(getCurrentUrlInput()));
        binding.btnTestStun.setOnClickListener(v -> viewModel.testStunServer(getCurrentUrlInput()));
        binding.etStunUrl.setOnEditorActionListener(this::onUrlEditorAction);
        binding.etStunUrl.addTextChangedListener(new TextWatcher() {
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
            navController.navigate(R.id.action_stun_server_to_signaling_server);
        }
    }

    private boolean onUrlEditorAction(@NonNull TextView view, int actionId, @Nullable KeyEvent event) {
        if (actionId == EditorInfo.IME_ACTION_DONE) {
            viewModel.saveAndContinue(getCurrentUrlInput());
            return true;
        }
        return false;
    }

    @Nullable
    private String getCurrentUrlInput() {
        var text = binding.etStunUrl.getText();
        return text != null ? text.toString() : null;
    }

    private void renderUiState(@NonNull StunServerViewModel.UiState state) {
        boolean isTesting = state instanceof StunServerViewModel.UiState.Testing;
        binding.btnSaveContinue.setEnabled(!isTesting);
        binding.btnTestStun.setEnabled(!isTesting);
        binding.btnSkip.setEnabled(!isTesting);

        TransitionManager.beginDelayedTransition(binding.getRoot());

        if (state instanceof StunServerViewModel.UiState.Error error) {
            renderErrorState(error);
            return;
        }

        binding.tilStunUrl.setError(null);
        if (isTesting) {
            renderTestingState();
        } else if (state instanceof StunServerViewModel.UiState.Reachable reachable) {
            renderReachableState(reachable);
        } else if (state instanceof StunServerViewModel.UiState.Completed) {
            renderCompletedState();
        } else {
            resetHelperText();
        }
    }

    private void renderErrorState(@NonNull StunServerViewModel.UiState.Error error) {
        binding.tilStunUrl.setError(error.message());
        resetHelperText();
    }

    private void renderTestingState() {
        binding.tilStunUrl.setHelperTextColor(ColorStateList.valueOf(
                binding.tvSubtitle.getCurrentTextColor()
        ));
        binding.tilStunUrl.setHelperText(getString(R.string.stun_testing_status));
    }

    private void renderReachableState(@NonNull StunServerViewModel.UiState.Reachable reachable) {
        binding.tilStunUrl.setHelperTextColor(ColorStateList.valueOf(
                ContextCompat.getColor(requireContext(), R.color.status_success)
        ));
        binding.tilStunUrl.setHelperText(
                getString(R.string.stun_reachable_status_format, reachable.latencyMs())
        );
    }

    private void renderCompletedState() {
        viewModel.resetCompletedEvent();
        NavHostFragment.findNavController(this).navigate(R.id.action_stun_server_to_turn_server);
    }

    private void resetHelperText() {
        binding.tilStunUrl.setHelperTextColor(ColorStateList.valueOf(
                binding.tvSubtitle.getCurrentTextColor()
        ));
        binding.tilStunUrl.setHelperText(getString(R.string.stun_url_helper));
    }
}
