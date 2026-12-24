package com.radicall.app.ui.util;

import android.text.Editable;
import android.text.TextWatcher;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.function.Consumer;

/**
 * Lightweight {@link TextWatcher} wrapper that lets callers listen only to the text change
 * callback they care about via concise static factory methods.
 */
public class TextObserver implements TextWatcher {

    @Nullable
    private final Consumer<CharSequence> onChanged;
    @Nullable
    private final OnChange afterChanged;
    @Nullable
    private final OnChange beforeChanged;

    @FunctionalInterface
    public interface OnChange {
        void perform();
    }

    public TextObserver(
            @Nullable OnChange onChanged, @Nullable OnChange afterChanged, @Nullable OnChange beforeChanged
    ) {
        this(onChanged != null ? s -> onChanged.perform() : null, afterChanged, beforeChanged);
    }

    private TextObserver(
            @Nullable Consumer<CharSequence> onChanged,
            @Nullable OnChange afterChanged,
            @Nullable OnChange beforeChanged
    ) {
        this.onChanged = onChanged;
        this.afterChanged = afterChanged;
        this.beforeChanged = beforeChanged;
    }

    @NonNull
    public static TextObserver onTextChanged(@NonNull OnChange fn) {
        return new TextObserver(fn, null, null);
    }

    @NonNull
    public static TextObserver onTextChanged(@NonNull Consumer<CharSequence> fn) {
        return new TextObserver(fn, null, null);
    }

    @NonNull
    public static TextObserver afterTextChanged(@NonNull OnChange fn) {
        return new TextObserver((Consumer<CharSequence>) null, fn, null);
    }

    @NonNull
    public static TextObserver beforeTextChanged(@NonNull OnChange fn) {
        return new TextObserver((Consumer<CharSequence>) null, null, fn);
    }

    @Override
    public void afterTextChanged(Editable s) {
        if (afterChanged != null) afterChanged.perform();
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        if (beforeChanged != null) beforeChanged.perform();
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
        if (onChanged != null) onChanged.accept(s);
    }
}
