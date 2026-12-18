package com.radicall.app.ui.fragment;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.radicall.app.R;
import com.radicall.app.databinding.FragmentHomeBinding;
import com.radicall.app.domain.users.User;
import com.radicall.app.ui.adapter.UserDirectoryAdapter;
import com.radicall.app.ui.util.AvatarUtils;
import com.radicall.app.ui.viewmodel.HomeViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Main People directory fragment connecting to the signaling server, emitting user presence
 * registration, and listing available peers to call.
 */
@AndroidEntryPoint
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private HomeViewModel viewModel;
    private UserDirectoryAdapter adapter;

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
        viewModel = new ViewModelProvider(this).get(HomeViewModel.class);

        adapter = new UserDirectoryAdapter(this::onCallUserClicked);
        binding.rvUsers.setAdapter(adapter);

        bindSelfProfile();
        binding.btnRefresh.setOnClickListener(this::onRefreshClicked);
        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.setSearchQuery(s != null ? s.toString() : null);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        binding.bottomNavigation.setOnItemSelectedListener(this::onNavItemSelected);

        viewModel.uiState().observe(getViewLifecycleOwner(), this::renderUiState);
        viewModel.startSession(getString(R.string.signaling_server_url));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void bindSelfProfile() {
        String displayName = viewModel.getSelfDisplayName();
        binding.btnSelfProfile.setContentDescription(getString(R.string.home_profile_cd, displayName));
        binding.tvSelfInitials.setText(AvatarUtils.getInitials(displayName));

        Bitmap avatar = AvatarUtils.decodeBase64(viewModel.getSelfImage());
        if (avatar != null) {
            binding.ivSelfAvatar.setImageBitmap(avatar);
            binding.ivSelfAvatar.setVisibility(View.VISIBLE);
            binding.tvSelfInitials.setVisibility(View.GONE);
        } else {
            binding.ivSelfAvatar.setVisibility(View.GONE);
            binding.tvSelfInitials.setVisibility(View.VISIBLE);
        }
    }

    private void onRefreshClicked(@NonNull View view) {
        viewModel.refresh();
    }

    private void onCallUserClicked(@NonNull User user) {
        Toast.makeText(
                requireContext(),
                getString(R.string.home_calling_format, user.displayName()),
                Toast.LENGTH_SHORT
        ).show();
    }

    private boolean onNavItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.nav_people) return true;
        if (id == R.id.nav_recents) {
            NavHostFragment.findNavController(this).navigate(R.id.action_home_to_recents);
            return true;
        }
        Toast.makeText(
                requireContext(),
                getString(R.string.home_tab_coming_soon, item.getTitle()),
                Toast.LENGTH_SHORT
        ).show();
        return false;
    }

    private void renderUiState(@NonNull HomeViewModel.UiState state) {
        binding.tvAvailableCount.setText(
                getString(R.string.home_available_count_format, state.availableCount())
        );
        adapter.submitList(state.users());
        boolean isEmpty = state.users().isEmpty();
        binding.emptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        binding.rvUsers.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }
}
