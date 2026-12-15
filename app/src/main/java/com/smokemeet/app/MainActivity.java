package com.smokemeet.app;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.smokemeet.app.databinding.ActivityMainBinding;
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
                (requestKey, result) -> onSplashCompleted()
        );

        if (savedInstanceState == null) {
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragmentContainer, new SplashFragment())
                    .commit();
        }
    }

    private void onSplashCompleted() {
        // Navigation to the main connect/users fragment will be wired here next.
    }
}
