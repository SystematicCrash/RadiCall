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

import com.radicall.app.R;
import com.radicall.app.databinding.FragmentHomeBinding;
import com.radicall.app.domain.users.User;
import com.radicall.app.ui.adapter.UserDirectoryAdapter;
import com.radicall.app.ui.viewmodel.HomeViewModel;
import com.radicall.app.ui.viewmodel.TopBarViewModel;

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
        var topBarViewModel = new ViewModelProvider(requireActivity()).get(TopBarViewModel.class);

        adapter = new UserDirectoryAdapter(this::onCallUserClicked);
        binding.rvUsers.setAdapter(adapter);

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

        viewModel.uiState().observe(getViewLifecycleOwner(), this::renderUiState);
        topBarViewModel.refreshRequested().observe(getViewLifecycleOwner(), requested -> {
            if (Boolean.TRUE.equals(requested)) {
                topBarViewModel.consumeRefreshEvent();
                viewModel.refresh();
            }
        });
        viewModel.startSession(getString(R.string.signaling_server_url));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void onCallUserClicked(@NonNull User user) {
        var args = OutgoingCallFragment.createArgs(
                user.userId(), user.displayName(), user.image()
        );
        Navigation.findNavController(requireActivity(), R.id.fragmentContainer)
                .navigate(R.id.action_main_tabs_to_outgoing_call, args);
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
