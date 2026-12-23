package com.radicall.app.ui.fragment;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.google.android.material.color.MaterialColors;
import com.google.android.material.snackbar.Snackbar;
import com.radicall.app.R;
import com.radicall.app.databinding.FragmentHomeBinding;
import com.radicall.app.domain.users.User;
import com.radicall.app.ui.CallOverlayHost;
import com.radicall.app.ui.adapter.UserDirectoryAdapter;
import com.radicall.app.ui.util.ServerSnackbar;
import com.radicall.app.ui.util.SmoothItemAnimator;
import com.radicall.app.ui.viewmodel.HomeViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Main People directory fragment connecting to the signaling server, emitting user presence
 * registration, and listing available peers to call.
 */
@AndroidEntryPoint
public class HomeFragment extends Fragment {

    private static final long EMPTY_STATE_DELAY_MS = 240L;

    private FragmentHomeBinding binding;
    private HomeViewModel viewModel;
    private UserDirectoryAdapter adapter;
    private Snackbar activeSnackbar;
    private final Runnable showEmptyStateRunnable = () -> {
        if (binding == null) return;
        binding.rvUsers.setVisibility(View.GONE);
        binding.emptyState.setAlpha(0f);
        binding.emptyState.setVisibility(View.VISIBLE);
        binding.emptyState.animate().alpha(1f).setDuration(180L).start();
    };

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

        setupUserList();
        setupSearchWatcher();
        observeViewModel();
        viewModel.startSession(getString(R.string.signaling_server_url));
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

    private void setupSearchWatcher() {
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
    }

    private void observeViewModel() {
        viewModel.uiState().observe(getViewLifecycleOwner(), this::renderUiState);
        viewModel.connectionError().observe(getViewLifecycleOwner(), failed -> {
            if (Boolean.TRUE.equals(failed)) {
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
        });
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
        binding = null;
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
        binding.rvUsers.removeCallbacks(showEmptyStateRunnable);
        binding.emptyState.animate().cancel();
        if (isEmpty && binding.rvUsers.getVisibility() == View.VISIBLE && adapter.getItemCount() > 0) {
            adapter.submitList(state.users());
            binding.rvUsers.postDelayed(showEmptyStateRunnable, EMPTY_STATE_DELAY_MS);
        } else {
            adapter.submitList(state.users());
            binding.emptyState.setAlpha(1f);
            binding.emptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            binding.rvUsers.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        }
    }
}
