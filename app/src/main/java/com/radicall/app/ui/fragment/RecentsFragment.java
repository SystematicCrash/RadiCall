package com.radicall.app.ui.fragment;

import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.AttrRes;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.Navigation;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.snackbar.Snackbar;
import com.radicall.app.R;
import com.radicall.app.databinding.FragmentRecentsBinding;
import com.radicall.app.ui.CallOverlayHost;
import com.radicall.app.ui.adapter.RecentsAdapter;
import com.radicall.app.ui.util.ServerSnackbar;
import com.radicall.app.ui.util.SmoothItemAnimator;
import com.radicall.app.ui.viewmodel.RecentsViewModel;
import com.radicall.app.ui.viewmodel.RecentsViewModel.TimeFilter;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Call history screen displaying date-filterable recent calls and quick call-back actions.
 */
@AndroidEntryPoint
public class RecentsFragment extends Fragment {

    private static final long EMPTY_STATE_DELAY_MS = 240L;

    private FragmentRecentsBinding binding;
    private RecentsViewModel viewModel;
    private RecentsAdapter adapter;
    private Snackbar activeSnackbar;
    private final Runnable showEmptyStateRunnable = () -> {
        if (binding == null) return;
        binding.rvRecents.setVisibility(View.GONE);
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
        binding = FragmentRecentsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(RecentsViewModel.class);

        adapter = new RecentsAdapter(this::onCallBackClicked);
        binding.rvRecents.setAdapter(adapter);
        binding.rvRecents.setItemAnimator(new SmoothItemAnimator());

        binding.swipeRefresh.setColorSchemeColors(
                MaterialColors.getColor(binding.swipeRefresh, androidx.appcompat.R.attr.colorPrimary)
        );
        binding.swipeRefresh.setProgressBackgroundColorSchemeColor(
                MaterialColors.getColor(binding.swipeRefresh, com.google.android.material.R.attr.colorSurface)
        );
        binding.swipeRefresh.setOnRefreshListener(viewModel::refresh);

        binding.chipAll.setOnClickListener(v -> viewModel.setFilter(TimeFilter.ALL));
        binding.chipToday.setOnClickListener(v -> viewModel.setFilter(TimeFilter.TODAY));
        binding.chipWeek.setOnClickListener(v -> viewModel.setFilter(TimeFilter.THIS_WEEK));
        binding.chipMonth.setOnClickListener(v -> viewModel.setFilter(TimeFilter.THIS_MONTH));
        binding.btnClearHistory.setOnClickListener(v -> viewModel.clearHistory());

        viewModel.uiState().observe(getViewLifecycleOwner(), this::renderUiState);
        viewModel.refresh();
    }

    @Override
    public void onDestroyView() {
        if (activeSnackbar != null) {
            activeSnackbar.dismiss();
            activeSnackbar = null;
        }
        if (binding != null) {
            binding.rvRecents.removeCallbacks(showEmptyStateRunnable);
        }
        super.onDestroyView();
        binding = null;
    }

    private void onCallBackClicked(@NonNull RecentsViewModel.CallHistoryItem item) {
        if (!item.peerOnline()) {
            activeSnackbar = ServerSnackbar.show(
                    binding.getRoot(),
                    requireActivity().findViewById(R.id.bottomNavigation),
                    getString(R.string.recents_peer_offline_format, item.peerName()),
                    null,
                    null
            );
            return;
        }
        var args = OutgoingCallFragment.createArgs(
                item.peerId(), item.peerName(), item.peerImage()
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

    private void renderUiState(@NonNull RecentsViewModel.UiState state) {
        binding.swipeRefresh.setRefreshing(false);
        updateFilterChips(state.activeFilter());
        int count = state.items().size();
        binding.tvCallCount.setText(count == 1
                ? getString(R.string.recents_count_single)
                : getString(R.string.recents_count_plural, count));
        boolean isEmpty = state.items().isEmpty();
        binding.rvRecents.removeCallbacks(showEmptyStateRunnable);
        binding.emptyState.animate().cancel();
        if (isEmpty && binding.rvRecents.getVisibility() == View.VISIBLE && adapter.getItemCount() > 0) {
            adapter.submitList(state.items());
            binding.rvRecents.postDelayed(showEmptyStateRunnable, EMPTY_STATE_DELAY_MS);
        } else {
            adapter.submitList(state.items());
            binding.emptyState.setAlpha(1f);
            binding.emptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
            binding.rvRecents.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        }
        binding.btnClearHistory.setEnabled(!isEmpty);
        binding.btnClearHistory.setAlpha(isEmpty ? 0.4f : 1f);
    }

    private void updateFilterChips(@NonNull TimeFilter active) {
        styleChip(binding.chipAll, active == TimeFilter.ALL);
        styleChip(binding.chipToday, active == TimeFilter.TODAY);
        styleChip(binding.chipWeek, active == TimeFilter.THIS_WEEK);
        styleChip(binding.chipMonth, active == TimeFilter.THIS_MONTH);
    }

    private void styleChip(@NonNull MaterialButton chip, boolean selected) {
        if (selected) {
            chip.setBackgroundTintList(ColorStateList.valueOf(
                    resolveColor(androidx.appcompat.R.attr.colorPrimary)
            ));
            chip.setTextColor(resolveColor(com.google.android.material.R.attr.colorOnPrimary));
            chip.setStrokeWidth(0);
            return;
        }
        chip.setBackgroundTintList(ColorStateList.valueOf(
                resolveColor(com.google.android.material.R.attr.colorSurface)
        ));
        chip.setTextColor(resolveColor(com.google.android.material.R.attr.colorOnSurfaceVariant));
        chip.setStrokeColor(ColorStateList.valueOf(
                resolveColor(com.google.android.material.R.attr.colorOutlineVariant)
        ));
        chip.setStrokeWidth((int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, 1f, getResources().getDisplayMetrics()
        ));
    }

    @ColorInt
    private int resolveColor(@AttrRes int attr) {
        var typedValue = new TypedValue();
        requireContext().getTheme().resolveAttribute(attr, typedValue, true);
        return typedValue.data;
    }
}
