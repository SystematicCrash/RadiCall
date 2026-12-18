package com.radicall.app.ui.navigation;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavAction;
import androidx.navigation.NavController;
import androidx.navigation.NavDestination;
import androidx.navigation.NavGraph;
import androidx.navigation.NavGraphNavigator;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.FragmentNavigator;

import com.radicall.app.R;
import com.radicall.app.ui.fragment.HomeFragment;
import com.radicall.app.ui.fragment.ProfilePhotoFragment;
import com.radicall.app.ui.fragment.RecentsFragment;
import com.radicall.app.ui.fragment.RegistrationFragment;
import com.radicall.app.ui.fragment.SignalingServerFragment;
import com.radicall.app.ui.fragment.SplashFragment;

/**
 * Programmatic Jetpack Navigation graph defining all fragment destinations,
 * connections, back-stack policies, and transition animations.
 */
public final class AppNavGraph {

    private AppNavGraph() {
    }

    /**
     * Builds the application's root {@link NavGraph} using the supplied {@link NavController}'s
     * navigator provider.
     */
    @NonNull
    public static NavGraph create(@NonNull NavController navController) {
        var provider = navController.getNavigatorProvider();
        var fragmentNavigator = provider.getNavigator(FragmentNavigator.class);
        var graphNavigator = provider.getNavigator(NavGraphNavigator.class);

        var graph = new NavGraph(graphNavigator);
        graph.setId(R.id.nav_graph);

        var splash = createDestination(fragmentNavigator, R.id.dest_splash, SplashFragment.class);
        var registration = createDestination(
                fragmentNavigator, R.id.dest_registration, RegistrationFragment.class
        );
        var profilePhoto = createDestination(
                fragmentNavigator, R.id.dest_profile_photo, ProfilePhotoFragment.class
        );
        var signalingServer = createDestination(
                fragmentNavigator, R.id.dest_signaling_server, SignalingServerFragment.class
        );
        var home = createDestination(fragmentNavigator, R.id.dest_home, HomeFragment.class);
        var recents = createDestination(fragmentNavigator, R.id.dest_recents, RecentsFragment.class);

        connect(splash, R.id.action_splash_to_registration, R.id.dest_registration, R.id.dest_splash, true, false);
        connect(splash, R.id.action_splash_to_signaling_server, R.id.dest_signaling_server, R.id.dest_splash, true, false);
        connect(splash, R.id.action_splash_to_home, R.id.dest_home, R.id.dest_splash, true, false);

        connect(registration, R.id.action_registration_to_profile_photo, R.id.dest_profile_photo);
        connect(profilePhoto, R.id.action_profile_photo_to_signaling_server, R.id.dest_signaling_server);
        connect(profilePhoto, R.id.action_profile_photo_to_registration, R.id.dest_registration, R.id.dest_profile_photo, true, false);
        connect(signalingServer, R.id.action_signaling_server_to_home, R.id.dest_home, R.id.nav_graph, true, false);
        connect(signalingServer, R.id.action_signaling_server_to_profile_photo, R.id.dest_profile_photo, R.id.dest_signaling_server, true, false);

        connect(home, R.id.action_home_to_recents, R.id.dest_recents, R.id.dest_home, true, true);
        connect(recents, R.id.action_recents_to_home, R.id.dest_home, R.id.dest_recents, true, true);

        graph.addDestination(splash);
        graph.addDestination(registration);
        graph.addDestination(profilePhoto);
        graph.addDestination(signalingServer);
        graph.addDestination(home);
        graph.addDestination(recents);
        graph.setStartDestination(R.id.dest_splash);

        return graph;
    }

    @NonNull
    private static FragmentNavigator.Destination createDestination(
            @NonNull FragmentNavigator navigator,
            @IdRes int id,
            @NonNull Class<? extends Fragment> fragmentClass
    ) {
        var destination = navigator.createDestination();
        destination.setId(id);
        destination.setClassName(fragmentClass.getName());
        return destination;
    }

    private static void connect(
            @NonNull NavDestination source,
            @IdRes int actionId,
            @IdRes int destinationId
    ) {
        connect(source, actionId, destinationId, 0, false, false);
    }

    private static void connect(
            @NonNull NavDestination source,
            @IdRes int actionId,
            @IdRes int destinationId,
            @IdRes int popUpToId,
            boolean inclusive,
            boolean singleTop
    ) {
        var optionsBuilder = defaultAnimationsBuilder().setLaunchSingleTop(singleTop);
        if (popUpToId != 0) {
            optionsBuilder.setPopUpTo(popUpToId, inclusive);
        }
        source.putAction(actionId, new NavAction(destinationId, optionsBuilder.build()));
    }

    @NonNull
    private static NavOptions.Builder defaultAnimationsBuilder() {
        return new NavOptions.Builder()
                .setEnterAnim(R.anim.fragment_enter)
                .setExitAnim(R.anim.fragment_exit)
                .setPopEnterAnim(R.anim.fragment_pop_enter)
                .setPopExitAnim(R.anim.fragment_pop_exit);
    }
}
