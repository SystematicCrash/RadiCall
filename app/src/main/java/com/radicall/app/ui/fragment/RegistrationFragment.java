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
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.radicall.app.R;
import com.radicall.app.databinding.FragmentRegistrationBinding;
import com.radicall.app.ui.viewmodel.RegistrationViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * First-time user registration screen capturing and persisting the user's display name.
 */
@AndroidEntryPoint
public class RegistrationFragment extends Fragment {

    private FragmentRegistrationBinding binding;
    private RegistrationViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentRegistrationBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(RegistrationViewModel.class);
        if (savedInstanceState == null) {
            restoreSavedDisplayName();
        }
        setupInputListeners();
        observeViewModel();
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

    private void setupInputListeners() {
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

    private void observeViewModel() {
        viewModel.validationError().observe(getViewLifecycleOwner(), this::renderValidationError);
        viewModel.isRegistered().observe(getViewLifecycleOwner(), done -> {

            if (Boolean.TRUE.equals(done)) {
                viewModel.resetRegistrationEvent();
                NavHostFragment.findNavController(this)
                        .navigate(R.id.action_registration_to_profile_photo);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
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
