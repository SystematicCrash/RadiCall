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
import com.radicall.app.ui.fragment.IncomingCallFragment;
import com.radicall.app.ui.fragment.MainTabsFragment;
import com.radicall.app.ui.fragment.OutgoingCallFragment;
import com.radicall.app.ui.fragment.ProfilePhotoFragment;
import com.radicall.app.ui.fragment.RecentsFragment;
import com.radicall.app.ui.fragment.RegistrationFragment;
import com.radicall.app.ui.fragment.SettingsFragment;
import com.radicall.app.ui.fragment.SignalingServerFragment;
import com.radicall.app.ui.fragment.SplashFragment;
import com.radicall.app.ui.fragment.StunServerFragment;
import com.radicall.app.ui.fragment.TurnServerFragment;

/**
 * Programmatic Jetpack Navigation graphs defining all fragment destinations,
 * connections, back-stack policies, and transition animations.
 */
public final class AppNavGraph {

    private AppNavGraph() {
    }

    /**
     * Builds the application's root {@link NavGraph} for {@link com.radicall.app.MainActivity}.
     */
    @NonNull
    public static NavGraph create(@NonNull NavController navController) {
        var provider = navController.getNavigatorProvider();
        var fragmentNavigator = provider.getNavigator(FragmentNavigator.class);
        var graphNavigator = provider.getNavigator(NavGraphNavigator.class);

        var graph = new NavGraph(graphNavigator);
        graph.setId(R.id.nav_graph);

        var splash = addDestination(graph, fragmentNavigator, R.id.dest_splash, SplashFragment.class);
        var registration = addDestination(graph, fragmentNavigator, R.id.dest_registration, RegistrationFragment.class);
        var profilePhoto = addDestination(graph, fragmentNavigator, R.id.dest_profile_photo, ProfilePhotoFragment.class);
        var signalingServer = addDestination(
                graph, fragmentNavigator, R.id.dest_signaling_server, SignalingServerFragment.class
        );
        var stunServer = addDestination(graph, fragmentNavigator, R.id.dest_stun_server, StunServerFragment.class);
        var turnServer = addDestination(graph, fragmentNavigator, R.id.dest_turn_server, TurnServerFragment.class);
        addDestination(graph, fragmentNavigator, R.id.dest_main_tabs, MainTabsFragment.class);
        addDestination(graph, fragmentNavigator, R.id.dest_outgoing_call, OutgoingCallFragment.class);
        var incomingCall = addDestination(graph, fragmentNavigator, R.id.dest_incoming_call, IncomingCallFragment.class);

        connectOnboardingActions(splash, registration, profilePhoto, signalingServer, stunServer, turnServer);
        connectCallActions(graph, incomingCall);
        graph.setStartDestination(R.id.dest_splash);

        return graph;
    }

    private static void connectOnboardingActions(
            @NonNull NavDestination splash,
            @NonNull NavDestination registration,
            @NonNull NavDestination profilePhoto,
            @NonNull NavDestination signalingServer,
            @NonNull NavDestination stunServer,
            @NonNull NavDestination turnServer
    ) {
        connect(splash, R.id.action_splash_to_registration, R.id.dest_registration, R.id.dest_splash, true);
        connect(splash, R.id.action_splash_to_signaling_server, R.id.dest_signaling_server, R.id.dest_splash, true);
        connect(splash, R.id.action_splash_to_main_tabs, R.id.dest_main_tabs, R.id.dest_splash, true);

        connect(registration, R.id.action_registration_to_profile_photo, R.id.dest_profile_photo);
        connect(profilePhoto, R.id.action_profile_photo_to_signaling_server, R.id.dest_signaling_server);
        connect(profilePhoto, R.id.action_profile_photo_to_registration, R.id.dest_registration, R.id.dest_profile_photo, true);
        connect(signalingServer, R.id.action_signaling_server_to_stun_server, R.id.dest_stun_server);
        connect(signalingServer, R.id.action_signaling_server_to_main_tabs, R.id.dest_main_tabs, R.id.nav_graph, true);
        connect(signalingServer, R.id.action_signaling_server_to_profile_photo, R.id.dest_profile_photo, R.id.dest_signaling_server, true);
        connect(stunServer, R.id.action_stun_server_to_turn_server, R.id.dest_turn_server);
        connect(stunServer, R.id.action_stun_server_to_main_tabs, R.id.dest_main_tabs, R.id.nav_graph, true);
        connect(stunServer, R.id.action_stun_server_to_signaling_server, R.id.dest_signaling_server, R.id.dest_stun_server, true);
        connect(turnServer, R.id.action_turn_server_to_main_tabs, R.id.dest_main_tabs, R.id.nav_graph, true);
        connect(turnServer, R.id.action_turn_server_to_stun_server, R.id.dest_stun_server, R.id.dest_turn_server, true);
    }

    private static void connectCallActions(@NonNull NavGraph graph, @NonNull NavDestination incomingCall) {
        connect(graph, R.id.action_main_tabs_to_outgoing_call, R.id.dest_outgoing_call);
        connect(incomingCall, R.id.action_incoming_call_to_outgoing_call, R.id.dest_outgoing_call, R.id.dest_incoming_call, true);
        connectCall(graph, R.id.action_global_incoming_call, R.id.dest_incoming_call);
    }

    @NonNull
    private static FragmentNavigator.Destination addDestination(
            @NonNull NavGraph graph,
            @NonNull FragmentNavigator navigator,
            @IdRes int id,
            @NonNull Class<? extends Fragment> fragmentClass
    ) {
        var destination = createDestination(navigator, id, fragmentClass);
        graph.addDestination(destination);
        return destination;
    }

    /**
     * Builds the nested {@link NavGraph} for the bottom-navigation tabs inside {@link MainTabsFragment}.
     */
    @NonNull
    public static NavGraph createTabsGraph(@NonNull NavController navController) {
        var provider = navController.getNavigatorProvider();
        var fragmentNavigator = provider.getNavigator(FragmentNavigator.class);
        var graphNavigator = provider.getNavigator(NavGraphNavigator.class);

        var graph = new NavGraph(graphNavigator);
        graph.setId(R.id.tabs_nav_graph);

        var home = createDestination(fragmentNavigator, R.id.dest_home, HomeFragment.class);
        var recents = createDestination(fragmentNavigator, R.id.dest_recents, RecentsFragment.class);
        var settings = createDestination(fragmentNavigator, R.id.dest_settings, SettingsFragment.class);

        graph.addDestination(home);
        graph.addDestination(recents);
        graph.addDestination(settings);
        graph.setStartDestination(R.id.dest_home);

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
        connect(source, actionId, destinationId, 0, false);
    }

    private static void connect(
            @NonNull NavDestination source,
            @IdRes int actionId,
            @IdRes int destinationId,
            @IdRes int popUpToId,
            boolean inclusive
    ) {
        var optionsBuilder = new NavOptions.Builder()
                .setEnterAnim(R.anim.fragment_enter)
                .setExitAnim(R.anim.fragment_exit)
                .setPopEnterAnim(R.anim.fragment_pop_enter)
                .setPopExitAnim(R.anim.fragment_pop_exit);
        if (popUpToId != 0) {
            optionsBuilder.setPopUpTo(popUpToId, inclusive);
        }
        source.putAction(actionId, new NavAction(destinationId, optionsBuilder.build()));
    }

    private static void connectCall(
            @NonNull NavDestination source,
            @IdRes int actionId,
            @IdRes int destinationId
    ) {
        var options = new NavOptions.Builder()
                .setEnterAnim(R.anim.call_enter)
                .setExitAnim(R.anim.fragment_exit)
                .setPopEnterAnim(R.anim.fragment_pop_enter)
                .setPopExitAnim(R.anim.call_exit)
                .build();
        source.putAction(actionId, new NavAction(destinationId, options));
    }
}
