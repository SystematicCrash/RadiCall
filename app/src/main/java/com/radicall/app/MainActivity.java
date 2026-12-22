package com.radicall.app;

import android.os.Bundle;
import android.view.View;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.databinding.ActivityMainBinding;
import com.radicall.app.domain.calls.CallRemoteService;
import com.radicall.app.domain.calls.MediaType;
import com.radicall.app.ui.fragment.IncomingCallFragment;
import com.radicall.app.ui.navigation.AppNavGraph;
import com.radicall.app.ui.util.ThemeManager;

import java.util.UUID;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Single-activity host for RadiCall fragments using Jetpack Navigation.
 */
@AndroidEntryPoint
public class MainActivity extends AppCompatActivity {

    @Inject
    CallRemoteService callRemoteService;

    private ActivityMainBinding binding;
    private NavController navController;

    private final CallRemoteService.Listener incomingCallListener = new CallRemoteService.Listener() {
        @Override
        public void onIncomingCall(
                @NonNull UUID callId, @NonNull UUID callerId, @NonNull MediaType mediaType
        ) {
            runOnUiThread(() -> navigateToIncomingCall(callId, callerId, mediaType));
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applySavedTheme(this, new UserPreferences(this));
        super.onCreate(savedInstanceState);
        getWindow().setWindowAnimations(0);
        EdgeToEdge.enable(this);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        ThemeManager.playPendingTransition(this);

        ViewCompat.setOnApplyWindowInsetsListener(binding.fragmentContainer, (view, windowInsets) -> {
            var systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        var navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.fragmentContainer);
        if (navHostFragment != null) {
            navController = navHostFragment.getNavController();
            navController.setGraph(AppNavGraph.create(navController));
        }

        callRemoteService.registerListener(incomingCallListener);
    }

    @Override
    protected void onDestroy() {
        if (callRemoteService != null) {
            callRemoteService.unregisterListener(incomingCallListener);
        }
        super.onDestroy();
    }

    private void navigateToIncomingCall(
            @NonNull UUID callId, @NonNull UUID callerId, @NonNull MediaType mediaType
    ) {
        if (navController == null || isFinishing() || isDestroyed()) return;
        var current = navController.getCurrentDestination();
        if (current != null && current.getId() == R.id.dest_incoming_call) return;

        var args = IncomingCallFragment.createArgs(callId, callerId, mediaType);
        navController.navigate(R.id.action_global_incoming_call, args);
    }
}
