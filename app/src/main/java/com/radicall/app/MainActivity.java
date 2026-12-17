package com.radicall.app;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.radicall.app.databinding.ActivityMainBinding;
import com.radicall.app.ui.fragment.HomeFragment;
import com.radicall.app.ui.fragment.ProfilePhotoFragment;
import com.radicall.app.ui.fragment.RegistrationFragment;
import com.radicall.app.ui.fragment.SignalingServerFragment;
import com.radicall.app.ui.fragment.SplashFragment;

import java.util.function.Consumer;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Single-activity host for RadiCall fragments.
 */
@AndroidEntryPoint
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        ViewCompat.setOnApplyWindowInsetsListener(binding.fragmentContainer, (view, windowInsets) -> {
            var systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        registerFragmentResultListener(
                SplashFragment.RESULT_KEY_COMPLETED,
                result -> onSplashCompleted(
                        result.getBoolean(SplashFragment.EXTRA_IS_REGISTERED, false),
                        result.getBoolean(SplashFragment.EXTRA_HAS_SIGNALING_URL, false)
                )
        );
        registerFragmentResultListener(
                RegistrationFragment.RESULT_KEY_REGISTERED,
                result -> navigateTo(new ProfilePhotoFragment(), true)
        );
        registerFragmentResultListener(
                ProfilePhotoFragment.RESULT_KEY_COMPLETED,
                result -> navigateTo(new SignalingServerFragment(), true)
        );
        registerFragmentResultListener(
                SignalingServerFragment.RESULT_KEY_CONFIGURED,
                result -> navigateToRoot(new HomeFragment())
        );

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragmentContainer, new SplashFragment())
                    .commit();
        }
    }

    private void registerFragmentResultListener(
            @NonNull String requestKey,
            @NonNull Consumer<Bundle> onResult
    ) {
        getSupportFragmentManager().setFragmentResultListener(
                requestKey,
                this,
                (key, result) -> onResult.accept(result)
        );
    }

    private void onSplashCompleted(boolean isRegistered, boolean hasSignalingUrl) {
        if (!isRegistered) {
            navigateTo(new RegistrationFragment(), false);
            return;
        }
        navigateTo(hasSignalingUrl ? new HomeFragment() : new SignalingServerFragment(), false);
    }

    private void navigateToRoot(@NonNull Fragment destination) {
        getSupportFragmentManager().popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        navigateTo(destination, false);
    }

    private void navigateTo(@NonNull Fragment destination, boolean addToBackStack) {
        var transaction = getSupportFragmentManager()
                .beginTransaction()
                .setReorderingAllowed(true)
                .setCustomAnimations(
                        R.anim.fragment_enter,
                        R.anim.fragment_exit,
                        R.anim.fragment_pop_enter,
                        R.anim.fragment_pop_exit
                )
                .replace(R.id.fragmentContainer, destination);
        if (addToBackStack) transaction.addToBackStack(null);
        transaction.commit();
    }
}
