package com.radicall.app.ui.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.radicall.app.databinding.FragmentSplashBinding;
import com.radicall.app.ui.viewmodel.SplashViewModel;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Branded splash screen fragment displaying the RadiCall logo, initialization progress, and
 * security badge before handing off to the main application flow.
 */
@AndroidEntryPoint
public class SplashFragment extends Fragment {

    public static final String RESULT_KEY_COMPLETED = "splash_completed";
    public static final String EXTRA_IS_REGISTERED = "is_registered";
    public static final String EXTRA_HAS_SIGNALING_URL = "has_signaling_url";

    private static final long ENTER_DURATION_MS = 3200L;
    private static final long FADE_UP_DELAY_MS = 80L;

    private FragmentSplashBinding binding;
    private SplashViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentSplashBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        playEntranceAnimations();

        viewModel = new ViewModelProvider(this).get(SplashViewModel.class);
        viewModel.isReady().observe(getViewLifecycleOwner(), ready -> {
            if (Boolean.TRUE.equals(ready)) {
                var result = new Bundle();
                result.putBoolean(EXTRA_IS_REGISTERED, viewModel.isUserRegistered());
                result.putBoolean(EXTRA_HAS_SIGNALING_URL, viewModel.hasSignalingUrl());
                getParentFragmentManager().setFragmentResult(RESULT_KEY_COMPLETED, result);
            }
        });
        viewModel.startInitialization();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void playEntranceAnimations() {
        var interpolator = new PathInterpolator(0.2f, 0f, 0f, 1f);
        float density = getResources().getDisplayMetrics().density;

        binding.ivSplashLogo.setAlpha(0f);
        binding.ivSplashLogo.setScaleX(0.92f);
        binding.ivSplashLogo.setScaleY(0.92f);
        binding.ivSplashLogo.setTranslationY(8f * density);
        binding.ivSplashLogo.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .translationY(0f)
                .setDuration(ENTER_DURATION_MS)
                .setInterpolator(interpolator)
                .start();

        animateFadeUp(binding.titleContainer, 6f * density, interpolator);
        animateFadeUp(binding.footerContainer, 6f * density, interpolator);
    }

    private void animateFadeUp(
            @NonNull View target, float startTranslationY, @NonNull PathInterpolator interpolator
    ) {
        target.setAlpha(0f);
        target.setTranslationY(startTranslationY);
        target.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(FADE_UP_DELAY_MS)
                .setDuration(ENTER_DURATION_MS)
                .setInterpolator(interpolator)
                .start();
    }
}
