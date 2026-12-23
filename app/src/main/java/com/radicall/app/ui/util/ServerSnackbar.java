package com.radicall.app.ui.util;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.snackbar.Snackbar;
import com.radicall.app.databinding.ViewServerSnackbarBinding;

/**
 * Displays a themed custom snackbar matching the active color palette and light/dark mode.
 */
public final class ServerSnackbar {

    private ServerSnackbar() {
    }

    @NonNull
    public static Snackbar show(
            @NonNull View container,
            @Nullable View anchorView,
            @NonNull String title,
            @Nullable String subtitle,
            @Nullable Runnable onRetry
    ) {
        var snackbar = createSnackbar(container, anchorView);
        var binding = ViewServerSnackbarBinding.inflate(LayoutInflater.from(container.getContext()));
        binding.tvSnackbarTitle.setText(title);
        bindSubtitle(binding, subtitle);
        bindAction(binding, snackbar, onRetry);
        binding.btnSnackbarClose.setOnClickListener(v -> snackbar.dismiss());

        var layout = (ViewGroup) snackbar.getView();
        layout.removeAllViews();
        layout.addView(binding.getRoot());
        snackbar.show();
        return snackbar;
    }

    private static Snackbar createSnackbar(@NonNull View container, @Nullable View anchorView) {
        var snackbar = Snackbar.make(container, "", Snackbar.LENGTH_LONG);
        if (anchorView != null) {
            snackbar.setAnchorView(anchorView);
        }
        var snackbarView = snackbar.getView();
        snackbarView.setBackgroundColor(Color.TRANSPARENT);
        snackbarView.setPadding(0, 0, 0, 0);
        return snackbar;
    }

    private static void bindSubtitle(@NonNull ViewServerSnackbarBinding binding, @Nullable String subtitle) {
        if (subtitle != null && !subtitle.isBlank()) {
            binding.tvSnackbarSubtitle.setText(subtitle);
            binding.tvSnackbarSubtitle.setVisibility(View.VISIBLE);
        } else {
            binding.tvSnackbarSubtitle.setVisibility(View.GONE);
        }
    }

    private static void bindAction(
            @NonNull ViewServerSnackbarBinding binding, @NonNull Snackbar snackbar, @Nullable Runnable onRetry
    ) {
        if (onRetry != null) {
            binding.btnSnackbarAction.setVisibility(View.VISIBLE);
            binding.btnSnackbarAction.setOnClickListener(v -> {
                snackbar.dismiss();
                onRetry.run();
            });
        } else {
            binding.btnSnackbarAction.setVisibility(View.GONE);
        }
    }
}
