package com.radicall.app.ui.fragment;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelStoreOwner;

import com.radicall.app.databinding.FragmentTopBarBinding;
import com.radicall.app.ui.contract.BaseFragment;
import com.radicall.app.ui.util.AvatarUtils;
import com.radicall.app.ui.viewmodel.TopBarViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Shared top app bar fragment displaying the app logo, title, and user avatar.
 */
@AndroidEntryPoint
public class TopBarFragment extends BaseFragment<FragmentTopBarBinding, TopBarViewModel> {

    @NonNull
    @Override
    protected FragmentTopBarBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentTopBarBinding.inflate(inflater, container, false);
    }

    @NonNull
    @Override
    protected Class<TopBarViewModel> viewModelClass() {
        return TopBarViewModel.class;
    }

    @NonNull
    @Override
    protected ViewModelStoreOwner viewModelStoreOwner() {
        return requireActivity();
    }

    @Override
    protected void setupViews() {
        bindProfile();
    }

    @Override
    protected void observeViewModel() {
        viewModel.profileVersion().observe(getViewLifecycleOwner(), version -> bindProfile());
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
}
