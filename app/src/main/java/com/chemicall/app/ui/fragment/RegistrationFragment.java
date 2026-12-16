package com.chemicall.app.ui.fragment;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.chemicall.app.R;
import com.chemicall.app.databinding.FragmentRegistrationBinding;
import com.chemicall.app.ui.viewmodel.RegistrationViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * First-time user registration screen capturing and persisting the user's display name.
 */
@AndroidEntryPoint
public class RegistrationFragment extends Fragment {

    public static final String RESULT_KEY_REGISTERED = "user_registered";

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

        binding.btnContinue.setOnClickListener(v -> submitDisplayName());
        binding.etDisplayName.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitDisplayName();
                return true;
            }
            return false;
        });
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

        viewModel.validationError().observe(getViewLifecycleOwner(), error -> {
            if (error == null) {
                binding.tilDisplayName.setError(null);
            } else if (error == RegistrationViewModel.ValidationError.EMPTY) {
                binding.tilDisplayName.setError(getString(R.string.reg_display_name_error_empty));
            } else {
                binding.tilDisplayName.setError(getString(R.string.reg_display_name_error_too_long));
            }
        });

        viewModel.isRegistered().observe(getViewLifecycleOwner(), done -> {
            if (Boolean.TRUE.equals(done)) {
                getParentFragmentManager().setFragmentResult(RESULT_KEY_REGISTERED, Bundle.EMPTY);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void submitDisplayName() {
        var text = binding.etDisplayName.getText();
        viewModel.register(text != null ? text.toString() : null);
    }
}
