package com.smokemeet.app;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.smokemeet.app.databinding.ActivityMainBinding;
import com.smokemeet.app.ui.fragment.HomeFragment;
import com.smokemeet.app.ui.fragment.RegistrationFragment;
import com.smokemeet.app.ui.fragment.SplashFragment;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Single-activity host for SmokeMeet fragments.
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
                .setTransition(FragmentTransaction.TRANSIT_FRAGMENT_FADE)
                .replace(R.id.fragmentContainer, destination)
                .commit();
    }
}
