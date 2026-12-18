package com.radicall.app.ui.fragment;

import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.AttrRes;
import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.button.MaterialButton;
import com.radicall.app.R;
import com.radicall.app.databinding.FragmentRecentsBinding;
import com.radicall.app.ui.adapter.RecentsAdapter;
import com.radicall.app.ui.util.AvatarUtils;
import com.radicall.app.ui.viewmodel.RecentsViewModel;
import com.radicall.app.ui.viewmodel.RecentsViewModel.TimeFilter;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Call history screen displaying date-filterable recent calls and quick call-back actions.
 */
@AndroidEntryPoint
public class RecentsFragment extends Fragment {

    private FragmentRecentsBinding binding;
    private RecentsViewModel viewModel;
    private RecentsAdapter adapter;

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

        bindSelfProfile();
        binding.btnRefresh.setOnClickListener(this::onRefreshClicked);
        binding.chipAll.setOnClickListener(v -> viewModel.setFilter(TimeFilter.ALL));
        binding.chipToday.setOnClickListener(v -> viewModel.setFilter(TimeFilter.TODAY));
        binding.chipWeek.setOnClickListener(v -> viewModel.setFilter(TimeFilter.THIS_WEEK));
        binding.chipMonth.setOnClickListener(v -> viewModel.setFilter(TimeFilter.THIS_MONTH));

        binding.bottomNavigation.setSelectedItemId(R.id.nav_recents);
        binding.bottomNavigation.setOnItemSelectedListener(this::onNavItemSelected);

        viewModel.uiState().observe(getViewLifecycleOwner(), this::renderUiState);
        viewModel.refresh();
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

    private void onCallBackClicked(@NonNull RecentsViewModel.CallHistoryItem item) {
        Toast.makeText(
                requireContext(),
                getString(R.string.home_calling_format, item.peerName()),
                Toast.LENGTH_SHORT
        ).show();
    }

    private boolean onNavItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.nav_recents) return true;
        if (id == R.id.nav_people) {
            NavHostFragment.findNavController(this).navigate(R.id.action_recents_to_home);
            return true;
        }
        Toast.makeText(
                requireContext(),
                getString(R.string.home_tab_coming_soon, item.getTitle()),
                Toast.LENGTH_SHORT
        ).show();
        return false;
    }

    private void renderUiState(@NonNull RecentsViewModel.UiState state) {
        updateFilterChips(state.activeFilter());
        int count = state.items().size();
        binding.tvCallCount.setText(count == 1
                ? getString(R.string.recents_count_single)
                : getString(R.string.recents_count_plural, count));
        adapter.submitList(state.items());
        boolean isEmpty = state.items().isEmpty();
        binding.emptyState.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        binding.rvRecents.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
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
