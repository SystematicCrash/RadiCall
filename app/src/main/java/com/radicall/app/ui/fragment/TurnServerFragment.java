package com.radicall.app.ui.fragment;

import android.content.res.ColorStateList;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.navigation.fragment.NavHostFragment;
import androidx.transition.TransitionManager;

import com.radicall.app.R;
import com.radicall.app.databinding.FragmentTurnServerBinding;
import com.radicall.app.ui.contract.BaseFragment;
import com.radicall.app.ui.util.TextObserver;
import com.radicall.app.ui.viewmodel.TurnServerViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Onboarding step where the user optionally configures and tests a custom TURN relay server.
 */
@AndroidEntryPoint
public class TurnServerFragment extends BaseFragment<FragmentTurnServerBinding, TurnServerViewModel> {

    @NonNull
    @Override
    protected FragmentTurnServerBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentTurnServerBinding.inflate(inflater, container, false);
    }

    @NonNull
    @Override
    protected Class<TurnServerViewModel> viewModelClass() {
        return TurnServerViewModel.class;
    }

    @Override
    protected void setupViews() {
        restoreSavedFields();
    }

    @Override
    protected void observeViewModel() {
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

    @Override
    protected void setupListeners() {
        binding.btnBack.setOnClickListener(this::onBackClicked);
        binding.btnSkip.setOnClickListener(v -> viewModel.skip());
        binding.btnSaveContinue.setOnClickListener(v -> submit());
        binding.btnTestTurn.setOnClickListener(v -> viewModel.testTurnServer(getText(binding.etTurnUrl)));
        binding.etTurnCredential.setOnEditorActionListener(this::onCredentialEditorAction);
        var clearErrorWatcher = TextObserver.onTextChanged(viewModel::clearError);
        binding.etTurnUrl.addTextChangedListener(clearErrorWatcher);
        binding.etTurnUsername.addTextChangedListener(clearErrorWatcher);
        binding.etTurnCredential.addTextChangedListener(clearErrorWatcher);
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

        TransitionManager.beginDelayedTransition(binding.getRoot());

        if (state instanceof TurnServerViewModel.UiState.Error error) {
            binding.tilTurnUrl.setError(error.message());
            binding.tilTurnUsername.setError(
                    error.usernameEmpty() ? getString(R.string.turn_username_error_required) : null
            );
            binding.tilTurnCredential.setError(
                    error.credentialEmpty() ? getString(R.string.turn_credential_error_required) : null
            );
            return;
        }

        binding.tilTurnUrl.setError(null);
        binding.tilTurnUsername.setError(null);
        binding.tilTurnCredential.setError(null);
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
