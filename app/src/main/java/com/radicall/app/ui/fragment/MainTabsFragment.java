package com.radicall.app.ui.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import com.radicall.app.R;
import com.radicall.app.databinding.FragmentMainTabsBinding;
import com.radicall.app.ui.navigation.AppNavGraph;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Shell fragment hosting the main tab destinations ({@link HomeFragment}, {@link RecentsFragment})
 * and a single shared {@link com.google.android.material.bottomnavigation.BottomNavigationView}.
 */
@AndroidEntryPoint
public class MainTabsFragment extends Fragment {

    private FragmentMainTabsBinding binding;
    private NavController tabsNavController;
    private boolean isSyncingSelection;

    private final NavController.OnDestinationChangedListener destinationListener =
            (controller, destination, arguments) -> syncBottomNavSelection(destination);

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentMainTabsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        var navHostFragment = (NavHostFragment) getChildFragmentManager()
                .findFragmentById(R.id.tabsNavHost);
        if (navHostFragment != null) {
            tabsNavController = navHostFragment.getNavController();
            tabsNavController.setGraph(AppNavGraph.createTabsGraph(tabsNavController));
            tabsNavController.addOnDestinationChangedListener(destinationListener);
        }

        binding.bottomNavigation.setOnItemSelectedListener(this::onNavItemSelected);
    }

    @Override
    public void onDestroyView() {
        if (tabsNavController != null) {
            tabsNavController.removeOnDestinationChangedListener(destinationListener);
            tabsNavController = null;
        }
        super.onDestroyView();
        binding = null;
    }

    private boolean onNavItemSelected(@NonNull MenuItem item) {
        if (isSyncingSelection || tabsNavController == null) return true;

        int id = item.getItemId();
        if (id == R.id.nav_people) {
            navigateToTab(R.id.dest_home);
            return true;
        }
        if (id == R.id.nav_recents) {
            navigateToTab(R.id.dest_recents);
            return true;
        }
        if (id == R.id.nav_settings) {
            navigateToTab(R.id.dest_settings);
            return true;
        }

        return false;
    }

    private void navigateToTab(@IdRes int destinationId) {
        var current = tabsNavController.getCurrentDestination();
        if (current != null && current.getId() == destinationId) return;

        var options = new NavOptions.Builder()
                .setLaunchSingleTop(true)
                .setEnterAnim(R.anim.fragment_enter)
                .setExitAnim(R.anim.fragment_exit)
                .setPopEnterAnim(R.anim.fragment_pop_enter)
                .setPopExitAnim(R.anim.fragment_pop_exit)
                .setPopUpTo(R.id.tabs_nav_graph, true)
                .build();
        tabsNavController.navigate(destinationId, null, options);
    }

    private void syncBottomNavSelection(@NonNull NavDestination destination) {
        if (binding == null) return;
        int destId = destination.getId();
        int menuItemId;
        if (destId == R.id.dest_recents) {
            menuItemId = R.id.nav_recents;
        } else if (destId == R.id.dest_settings) {
            menuItemId = R.id.nav_settings;
        } else {
            menuItemId = R.id.nav_people;
        }
        if (binding.bottomNavigation.getSelectedItemId() == menuItemId) return;

        isSyncingSelection = true;
        binding.bottomNavigation.setSelectedItemId(menuItemId);
        isSyncingSelection = false;
    }
}
