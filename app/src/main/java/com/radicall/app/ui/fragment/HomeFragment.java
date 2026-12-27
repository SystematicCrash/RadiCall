package com.radicall.app.ui.fragment;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.Navigation;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.snackbar.Snackbar;
import com.radicall.app.R;
import com.radicall.app.databinding.FragmentHomeBinding;
import com.radicall.app.domain.users.User;
import com.radicall.app.ui.CallOverlayHost;
import com.radicall.app.ui.adapter.UserDirectoryAdapter;
import com.radicall.app.ui.contract.BaseFragment;
import com.radicall.app.ui.util.ServerSnackbar;
import com.radicall.app.ui.util.SmoothItemAnimator;
import com.radicall.app.ui.util.TextObserver;
import com.radicall.app.ui.viewmodel.HomeViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Main People directory fragment connecting to the signaling server, emitting user presence
 * registration, and listing available peers to call.
 */
@AndroidEntryPoint
public class HomeFragment extends BaseFragment<FragmentHomeBinding, HomeViewModel> {

    private static final long EMPTY_STATE_DELAY_MS = 240L;

    private UserDirectoryAdapter adapter;
    private Snackbar activeSnackbar;
    private final Runnable showEmptyStateRunnable = () -> {
        if (binding == null) return;
        binding.rvUsers.setVisibility(View.GONE);
        binding.emptyState.setAlpha(0f);
        binding.emptyState.setVisibility(View.VISIBLE);
        binding.emptyState.animate().alpha(1f).setDuration(180L).start();
    };

    @NonNull
    @Override
    protected FragmentHomeBinding inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return FragmentHomeBinding.inflate(inflater, container, false);
    }

    @NonNull
    @Override
    protected Class<HomeViewModel> viewModelClass() {
        return HomeViewModel.class;
    }

    @Override
    protected void setupViews() {
        setupUserList();
        viewModel.startSession();
    }

    @Override
    protected void setupListeners() {
        binding.etSearch.addTextChangedListener(
                TextObserver.onTextChanged(s -> viewModel.setSearchQuery(s != null ? s.toString() : null))
        );
    }

    private void setupUserList() {
        adapter = new UserDirectoryAdapter(this::onCallUserClicked);
        binding.rvUsers.setAdapter(adapter);
        binding.rvUsers.setItemAnimator(new SmoothItemAnimator());
        binding.swipeRefresh.setColorSchemeColors(
                MaterialColors.getColor(binding.swipeRefresh, androidx.appcompat.R.attr.colorPrimary)
        );
        binding.swipeRefresh.setProgressBackgroundColorSchemeColor(
                MaterialColors.getColor(binding.swipeRefresh, com.google.android.material.R.attr.colorSurface)
        );
        binding.swipeRefresh.setOnRefreshListener(viewModel::refresh);
    }

    @Override
    protected void observeViewModel() {
        viewModel.uiState().observe(getViewLifecycleOwner(), this::renderUiState);
        viewModel.hasConnectionError().observe(getViewLifecycleOwner(), this::onConnectionErrorChanged);
    }

    private void onConnectionErrorChanged(@Nullable Boolean hasError) {
        if (!Boolean.TRUE.equals(hasError)) return;
        binding.swipeRefresh.setRefreshing(false);
        viewModel.resetConnectionError();
        activeSnackbar = ServerSnackbar.show(
                binding.getRoot(),
                requireActivity().findViewById(R.id.bottomNavigation),
                getString(R.string.error_server_connection_failed),
                viewModel.getServerUrl(),
                viewModel::refresh
        );
    }

    @Override
    public void onDestroyView() {
        if (activeSnackbar != null) {
            activeSnackbar.dismiss();
            activeSnackbar = null;
        }
        if (binding != null) {
            binding.rvUsers.removeCallbacks(showEmptyStateRunnable);
        }
        super.onDestroyView();
    }

    private void onCallUserClicked(@NonNull User user) {
        var args = OutgoingCallFragment.createArgs(
                user.userId(), user.displayName(), user.image()
        );
        if (getActivity() instanceof CallOverlayHost host) {
            host.showOutgoingCall(args);
            return;
        }
        var navController = Navigation.findNavController(requireActivity(), R.id.fragmentContainer);
        var current = navController.getCurrentDestination();
        if (current != null && current.getId() == R.id.dest_outgoing_call) return;
        navController.navigate(R.id.action_main_tabs_to_outgoing_call, args);
    }

    private void renderUiState(@NonNull HomeViewModel.UiState state) {
        binding.swipeRefresh.setRefreshing(false);
        binding.tvAvailableCount.setText(
                getString(R.string.home_available_count_format, state.availableCount())
        );
        boolean isEmpty = state.users().isEmpty();
        boolean delayEmptyState = shouldDelayEmptyState(isEmpty);
        adapter.submitList(state.users());
        updateEmptyState(isEmpty, delayEmptyState);
    }

    private boolean shouldDelayEmptyState(boolean isEmpty) {
        return isEmpty && binding.rvUsers.getVisibility() == View.VISIBLE && adapter.getItemCount() > 0;
    }

    private void updateEmptyState(boolean isEmpty, boolean delayEmptyState) {
        binding.rvUsers.removeCallbacks(showEmptyStateRunnable);
        binding.emptyState.animate().cancel();
        if (delayEmptyState) {
            binding.rvUsers.postDelayed(showEmptyStateRunnable, EMPTY_STATE_DELAY_MS);
            return;
        }
        binding.emptyState.setAlpha(1f);
        binding.emptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        binding.rvUsers.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }
}
