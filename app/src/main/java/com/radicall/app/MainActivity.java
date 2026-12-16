package com.radicall.app;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.radicall.app.databinding.ActivityMainBinding;
import com.radicall.app.ui.fragment.HomeFragment;
import com.radicall.app.ui.fragment.RegistrationFragment;
import com.radicall.app.ui.fragment.SplashFragment;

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
            return windowInsets;
        });

        getSupportFragmentManager().setFragmentResultListener(
                SplashFragment.RESULT_KEY_COMPLETED,
                this,
                (requestKey, result) -> onSplashCompleted(
                        result.getBoolean(SplashFragment.EXTRA_IS_REGISTERED, false)
                )
        );
        getSupportFragmentManager().setFragmentResultListener(
                RegistrationFragment.RESULT_KEY_REGISTERED,
                this,
                (requestKey, result) -> navigateTo(new HomeFragment())
        );

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragmentContainer, new SplashFragment())
                    .commit();
        }
    }

    private void onSplashCompleted(boolean isRegistered) {
        navigateTo(isRegistered ? new HomeFragment() : new RegistrationFragment());
    }

    private void navigateTo(@NonNull Fragment destination) {
        getSupportFragmentManager()
                .beginTransaction()
                .setReorderingAllowed(true)
                .setCustomAnimations(
                        R.anim.fragment_enter,
                        R.anim.fragment_exit,
                        R.anim.fragment_pop_enter,
                        R.anim.fragment_pop_exit
                )
                .replace(R.id.fragmentContainer, destination)
                .commit();
    }
}
