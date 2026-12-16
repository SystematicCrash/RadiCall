package com.smokemeet.app.ui.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.smokemeet.app.R;
import com.smokemeet.app.data.local.preferences.UserPreferences;
import com.smokemeet.app.databinding.FragmentHomeBinding;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Placeholder landing fragment after splash/registration until the users &amp; call lobby is built.
 */
@AndroidEntryPoint
public class HomeFragment extends Fragment {

    @Inject
    UserPreferences userPreferences;

    private FragmentHomeBinding binding;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        String name = userPreferences.getDisplayName();
        binding.tvWelcomeUser.setText(getString(R.string.home_welcome_format, name != null ? name : ""));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
