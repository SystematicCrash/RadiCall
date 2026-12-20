package com.radicall.app.ui.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.radicall.app.databinding.FragmentTopBarBinding;
import com.radicall.app.ui.util.AvatarUtils;
import com.radicall.app.ui.viewmodel.TopBarViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Shared top app bar fragment displaying the app logo, title, refresh button, and user avatar.
 */
@AndroidEntryPoint
public class TopBarFragment extends Fragment {

    private FragmentTopBarBinding binding;
    private TopBarViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentTopBarBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(requireActivity()).get(TopBarViewModel.class);

        bindProfile();
        viewModel.profileVersion().observe(getViewLifecycleOwner(), version -> bindProfile());
        binding.btnRefresh.setOnClickListener(v -> viewModel.requestRefresh());
    }

    private void bindProfile() {
        if (binding == null) return;
        AvatarUtils.bindSelfProfile(
                binding.btnSelfProfile,
                binding.ivSelfAvatar,
                binding.tvSelfInitials,
                viewModel.getSelfDisplayName(),
                viewModel.getSelfImage()
        );
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
