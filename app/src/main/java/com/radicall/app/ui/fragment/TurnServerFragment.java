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
import com.radicall.app.databinding.FragmentTurnServerBinding;
import com.radicall.app.ui.viewmodel.TurnServerViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Onboarding step where the user optionally configures and tests a custom TURN relay server.
 */
@AndroidEntryPoint
public class TurnServerFragment extends Fragment {

    private FragmentTurnServerBinding binding;
    private TurnServerViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentTurnServerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(TurnServerViewModel.class);

        restoreSavedFields();
        setupListeners();
        viewModel.uiState().observe(getViewLifecycleOwner(), this::renderUiState);
    }

    private void restoreSavedFields() {
        String savedUrl = viewModel.getSavedUrl();
        String savedUsername = viewModel.getSavedUsername();
        String savedCredential = viewModel.getSavedCredential();
        if (savedUrl != null) binding.etTurnUrl.setText(savedUrl);
        if (savedUsername != null) binding.etTurnUsername.setText(savedUsername);
        if (savedCredential != null) binding.etTurnCredential.setText(savedCredential);
    }

    private void setupListeners() {
        binding.btnBack.setOnClickListener(this::onBackClicked);
        binding.btnSkip.setOnClickListener(v -> viewModel.skip());
        binding.btnSaveContinue.setOnClickListener(v -> submit());
        binding.btnTestTurn.setOnClickListener(v -> viewModel.testTurnServer(getText(binding.etTurnUrl)));
        binding.etTurnCredential.setOnEditorActionListener(this::onCredentialEditorAction);
        binding.etTurnUrl.addTextChangedListener(new TextWatcher() {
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
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void onBackClicked(@NonNull View view) {
        var navController = NavHostFragment.findNavController(this);
        if (!navController.popBackStack()) {
            navController.navigate(R.id.action_turn_server_to_stun_server);
        }
    }

    private boolean onCredentialEditorAction(@NonNull TextView view, int actionId, @Nullable KeyEvent event) {
        if (actionId == EditorInfo.IME_ACTION_DONE) {
            submit();
            return true;
        }
        return false;
    }

    private void submit() {
        viewModel.saveAndContinue(
                getText(binding.etTurnUrl),
                getText(binding.etTurnUsername),
                getText(binding.etTurnCredential)
        );
    }

    @Nullable
    private static String getText(@NonNull TextView view) {
        var text = view.getText();
        return text != null ? text.toString() : null;
    }

    private void renderUiState(@NonNull TurnServerViewModel.UiState state) {
        boolean isTesting = state instanceof TurnServerViewModel.UiState.Testing;
        binding.btnSaveContinue.setEnabled(!isTesting);
        binding.btnTestTurn.setEnabled(!isTesting);
        binding.btnSkip.setEnabled(!isTesting);

        TransitionManager.beginDelayedTransition((ViewGroup) binding.getRoot());

        if (state instanceof TurnServerViewModel.UiState.Error error) {
            renderErrorState(error);
            return;
        }

        binding.tilTurnUrl.setError(null);
        if (isTesting) {
            renderTestingState();
        } else if (state instanceof TurnServerViewModel.UiState.Reachable reachable) {
            renderReachableState(reachable);
        } else if (state instanceof TurnServerViewModel.UiState.Completed) {
            renderCompletedState();
        } else {
            resetHelperText();
        }
    }

    private void renderErrorState(@NonNull TurnServerViewModel.UiState.Error error) {
        binding.tilTurnUrl.setError(error.message());
        resetHelperText();
    }

    private void renderTestingState() {
        binding.tilTurnUrl.setHelperTextColor(ColorStateList.valueOf(
                binding.tvSubtitle.getCurrentTextColor()
        ));
        binding.tilTurnUrl.setHelperText(getString(R.string.turn_testing_status));
    }

    private void renderReachableState(@NonNull TurnServerViewModel.UiState.Reachable reachable) {
        binding.tilTurnUrl.setHelperTextColor(ColorStateList.valueOf(
                ContextCompat.getColor(requireContext(), R.color.status_success)
        ));
        binding.tilTurnUrl.setHelperText(
                getString(R.string.turn_reachable_status_format, reachable.latencyMs())
        );
    }

    private void renderCompletedState() {
        viewModel.resetCompletedEvent();
        NavHostFragment.findNavController(this).navigate(R.id.action_turn_server_to_main_tabs);
    }

    private void resetHelperText() {
        binding.tilTurnUrl.setHelperTextColor(ColorStateList.valueOf(
                binding.tvSubtitle.getCurrentTextColor()
        ));
        binding.tilTurnUrl.setHelperText(getString(R.string.turn_url_helper));
    }
}
