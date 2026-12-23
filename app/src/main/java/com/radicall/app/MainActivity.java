package com.radicall.app;

import android.graphics.Outline;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.animation.PathInterpolator;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.constraintlayout.motion.widget.MotionLayout;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.databinding.ActivityMainBinding;
import com.radicall.app.domain.calls.CallRemoteService;
import com.radicall.app.domain.calls.MediaType;
import com.radicall.app.ui.CallOverlayHost;
import com.radicall.app.ui.fragment.IncomingCallFragment;
import com.radicall.app.ui.fragment.OutgoingCallFragment;
import com.radicall.app.ui.navigation.AppNavGraph;
import com.radicall.app.ui.util.ThemeManager;

import java.util.UUID;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Single-activity host for RadiCall fragments using Jetpack Navigation and a floating
 * {@link MotionLayout} overlay for active calls.
 */
@AndroidEntryPoint
public class MainActivity extends AppCompatActivity implements CallOverlayHost {

    private static final float MAX_OVERLAY_CORNER_DP = 20f;
    private static final long CALL_ENTER_DURATION_MS = 320L;
    private static final long CALL_EXIT_DURATION_MS = 220L;
    private static final float CALL_SLIDE_DISTANCE_FRACTION = 0.18f;
    private static final PathInterpolator CALL_ENTER_INTERPOLATOR =
            new PathInterpolator(0.2f, 0f, 0f, 1f);
    private static final PathInterpolator CALL_EXIT_INTERPOLATOR =
            new PathInterpolator(0.3f, 0f, 1f, 1f);

    @Inject
    CallRemoteService callRemoteService;

    private ActivityMainBinding binding;
    private NavController navController;
    private float overlayCornerRadiusPx;
    private boolean callMinimized;
    private int overlayGeneration;
    private Runnable pendingEnterAnimation;

    private final CallRemoteService.Listener incomingCallListener = new CallRemoteService.Listener() {
        @Override
        public void onIncomingCall(
                @NonNull UUID callId, @NonNull UUID callerId, @NonNull MediaType mediaType
        ) {
            runOnUiThread(() -> navigateToIncomingCall(callId, callerId, mediaType));
        }
    };

    private final MotionLayout.TransitionListener overlayTransitionListener =
            new MotionLayout.TransitionListener() {
                @Override
                public void onTransitionStarted(MotionLayout motionLayout, int startId, int endId) {
                }

                @Override
                public void onTransitionChange(
                        MotionLayout motionLayout, int startId, int endId, float progress
                ) {
                    applyOverlayProgress(progress);
                }

                @Override
                public void onTransitionCompleted(MotionLayout motionLayout, int currentId) {
                    callMinimized = currentId == R.id.minimized;
                    applyOverlayProgress(callMinimized ? 1f : 0f);
                }

                @Override
                public void onTransitionTrigger(
                        MotionLayout motionLayout, int triggerId, boolean positive, float progress
                ) {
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

        setupCallOverlay();

        var navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.fragmentContainer);
        if (navHostFragment != null) {
            navController = navHostFragment.getNavController();
            navController.setGraph(AppNavGraph.create(navController));
        }

        callRemoteService.registerListener(incomingCallListener);
    }

    /** Intercepts hardware volume keys to silence an active incoming call ringtone. */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            var navHost = getSupportFragmentManager().findFragmentById(R.id.fragmentContainer);
            if (navHost != null) {
                for (var child : navHost.getChildFragmentManager().getFragments()) {
                    if (child instanceof IncomingCallFragment incoming && incoming.silenceRingtone()) {
                        return true;
                    }
                }
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onDestroy() {
        if (callRemoteService != null) {
            callRemoteService.unregisterListener(incomingCallListener);
        }
        if (binding != null) {
            binding.mainMotionLayout.removeTransitionListener(overlayTransitionListener);
        }
        super.onDestroy();
    }

    @Override
    public void showOutgoingCall(@NonNull Bundle args) {
        if (binding == null || isFinishing() || isDestroyed()) return;
        var overlay = binding.callOverlayContainer;
        cancelPendingEnterAnimation(overlay);
        overlay.animate().cancel();
        int generation = ++overlayGeneration;
        mountOutgoingCallFragment(args);
        prepareOverlayForEnter(overlay);
        scheduleOverlayEnterAnimation(overlay, generation);
    }

    private void mountOutgoingCallFragment(@NonNull Bundle args) {
        var fragment = new OutgoingCallFragment();
        fragment.setArguments(args);
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.callOverlayContainer, fragment, OutgoingCallFragment.TAG)
                .commitNow();
    }

    private void prepareOverlayForEnter(@NonNull View overlay) {
        callMinimized = false;
        binding.mainMotionLayout.setProgress(0f);
        applyOverlayProgress(0f);
        overlay.setVisibility(View.VISIBLE);
        overlay.setScaleX(1f);
        overlay.setScaleY(1f);
        overlay.setAlpha(0f);
    }

    private void scheduleOverlayEnterAnimation(@NonNull View overlay, int generation) {
        pendingEnterAnimation = () -> {
            pendingEnterAnimation = null;
            if (binding == null
                    || generation != overlayGeneration
                    || binding.callOverlayContainer.getVisibility() != View.VISIBLE) {
                return;
            }
            overlay.setTranslationY(overlay.getHeight() * CALL_SLIDE_DISTANCE_FRACTION);
            overlay.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(CALL_ENTER_DURATION_MS)
                    .setInterpolator(CALL_ENTER_INTERPOLATOR)
                    .start();
        };
        overlay.post(pendingEnterAnimation);
    }

    @Override
    public void minimizeCall() {
        if (binding == null || binding.callOverlayContainer.getVisibility() != View.VISIBLE) return;
        callMinimized = true;
        binding.mainMotionLayout.transitionToState(R.id.minimized);
    }

    @Override
    public void maximizeCall() {
        if (binding == null || binding.callOverlayContainer.getVisibility() != View.VISIBLE) return;
        callMinimized = false;
        binding.mainMotionLayout.transitionToState(R.id.expanded);
    }

    @Override
    public void closeCallOverlay() {
        if (binding == null) return;
        var overlay = binding.callOverlayContainer;
        cancelPendingEnterAnimation(overlay);
        int generation = ++overlayGeneration;
        if (overlay.getVisibility() != View.VISIBLE) {
            removeCallOverlayFragment();
            return;
        }
        boolean wasMinimized = callMinimized;
        callMinimized = false;
        overlay.animate().cancel();
        var animator = overlay.animate()
                .alpha(0f)
                .setDuration(CALL_EXIT_DURATION_MS)
                .setInterpolator(CALL_EXIT_INTERPOLATOR);
        if (wasMinimized) {
            animator.scaleX(0.88f).scaleY(0.88f);
        } else {
            animator.translationY(overlay.getHeight() * CALL_SLIDE_DISTANCE_FRACTION);
        }
        animator.withEndAction(() -> {
            if (binding == null || generation != overlayGeneration) return;
            resetOverlayAfterExit(overlay);
        }).start();
    }

    private void resetOverlayAfterExit(@NonNull View overlay) {
        removeCallOverlayFragment();
        overlay.setVisibility(View.GONE);
        overlay.setAlpha(1f);
        overlay.setTranslationY(0f);
        overlay.setScaleX(1f);
        overlay.setScaleY(1f);
        binding.mainMotionLayout.setProgress(0f);
        applyOverlayProgress(0f);
    }

    private void cancelPendingEnterAnimation(@NonNull View overlay) {
        if (pendingEnterAnimation != null) {
            overlay.removeCallbacks(pendingEnterAnimation);
            pendingEnterAnimation = null;
        }
    }

    private void removeCallOverlayFragment() {
        var existing = getSupportFragmentManager().findFragmentByTag(OutgoingCallFragment.TAG);
        if (existing != null) {
            getSupportFragmentManager().beginTransaction().remove(existing).commitAllowingStateLoss();
        }
    }

    @Override
    public boolean isCallMinimized() {
        return callMinimized;
    }

    private void setupCallOverlay() {
        binding.callOverlayContainer.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), overlayCornerRadiusPx);
            }
        });
        binding.callOverlayContainer.setClipToOutline(true);
        binding.mainMotionLayout.setTransitionListener(overlayTransitionListener);
        var restored = getSupportFragmentManager().findFragmentByTag(OutgoingCallFragment.TAG);
        if (restored != null) {
            binding.callOverlayContainer.setVisibility(View.VISIBLE);
        }
    }

    private void applyOverlayProgress(float progress) {
        if (binding == null) return;
        float clamped = Math.max(0f, Math.min(1f, progress));
        float maxRadius = MAX_OVERLAY_CORNER_DP * getResources().getDisplayMetrics().density;
        overlayCornerRadiusPx = clamped * maxRadius;
        binding.callOverlayContainer.invalidateOutline();

        var fragment = getSupportFragmentManager().findFragmentByTag(OutgoingCallFragment.TAG);
        if (fragment instanceof OutgoingCallFragment outgoingCallFragment) {
            outgoingCallFragment.onOverlayMinimizedProgress(clamped);
        }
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
