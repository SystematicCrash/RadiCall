package com.radicall.app;

import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.navigation.fragment.NavHostFragment;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.databinding.ActivityMainBinding;
import com.radicall.app.ui.navigation.AppNavGraph;
import com.radicall.app.ui.util.ThemeManager;

import dagger.hilt.android.AndroidEntryPoint;

/**
 * Single-activity host for RadiCall fragments using Jetpack Navigation.
 */
@AndroidEntryPoint
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeManager.applySavedTheme(this, new UserPreferences(this));
        super.onCreate(savedInstanceState);
        getWindow().setWindowAnimations(0);
        EdgeToEdge.enable(this);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ThemeManager.playPendingTransition(this);

        ViewCompat.setOnApplyWindowInsetsListener(binding.fragmentContainer, (view, windowInsets) -> {
            var systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        var navHostFragment = (NavHostFragment) getSupportFragmentManager()
                .findFragmentById(R.id.fragmentContainer);
        if (navHostFragment != null) {
            var navController = navHostFragment.getNavController();
            navController.setGraph(AppNavGraph.create(navController));
        }
    }
}
