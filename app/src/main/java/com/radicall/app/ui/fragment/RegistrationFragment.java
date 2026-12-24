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
import androidx.navigation.fragment.NavHostFragment;

import com.radicall.app.R;
import com.radicall.app.databinding.FragmentRegistrationBinding;
import com.radicall.app.ui.contract.BaseFragment;
import com.radicall.app.ui.viewmodel.RegistrationViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * First-time user registration screen capturing and persisting the user's display name.
 */
@AndroidEntryPoint
public class RegistrationFragment extends BaseFragment<FragmentRegistrationBinding, RegistrationViewModel> {

    @NonNull
    @Override
    protected FragmentRegistrationBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentRegistrationBinding.inflate(inflater, container, false);
    }

    @NonNull
    @Override
    protected Class<RegistrationViewModel> viewModelClass() {
        return RegistrationViewModel.class;
    }

    @Override
    protected void restoreState(@Nullable Bundle savedInstanceState) {
        if (savedInstanceState == null) {
            restoreSavedDisplayName();
        }
    }

    private void restoreSavedDisplayName() {
        String savedName = viewModel.getSavedDisplayName();
        if (savedName != null
            && binding.etDisplayName.getText() != null
            && binding.etDisplayName.getText().length() == 0
        ) {
            binding.etDisplayName.setText(savedName);
        }
    }

    @Override
    protected void setupListeners() {
        binding.btnContinue.setOnClickListener(this::onContinueClicked);
        binding.etDisplayName.setOnEditorActionListener(this::onDisplayNameEditorAction);
        binding.etDisplayName.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.clearValidationError();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    @Override
    protected void observeViewModel() {
        viewModel.validationError().observe(getViewLifecycleOwner(), this::renderValidationError);
        viewModel.isRegistered().observe(getViewLifecycleOwner(), done -> {

            if (Boolean.TRUE.equals(done)) {
                viewModel.resetRegistrationEvent();
                NavHostFragment.findNavController(this)
                        .navigate(R.id.action_registration_to_profile_photo);
            }
        });
    }

    private void onContinueClicked(@NonNull View view) {
        submitDisplayName();
    }

    private boolean onDisplayNameEditorAction(@NonNull TextView view, int actionId, @Nullable KeyEvent event) {
        if (actionId == EditorInfo.IME_ACTION_DONE) {
            submitDisplayName();
            return true;
        }
        return false;
    }

    private void renderValidationError(@Nullable RegistrationViewModel.ValidationError error) {
        if (error == null) {
            binding.tilDisplayName.setError(null);
            return;
        }
        int messageRes = error == RegistrationViewModel.ValidationError.EMPTY
                ? R.string.reg_display_name_error_empty
                : R.string.reg_display_name_error_too_long;
        binding.tilDisplayName.setError(getString(messageRes));
    }

    private void submitDisplayName() {
        var text = binding.etDisplayName.getText();
        viewModel.register(text != null ? text.toString() : null);
    }
}
