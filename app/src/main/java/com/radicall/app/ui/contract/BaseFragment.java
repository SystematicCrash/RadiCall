package com.radicall.app.ui.contract;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;
import androidx.lifecycle.ViewModelStoreOwner;
import androidx.viewbinding.ViewBinding;

/**
 * Base fragment managing {@link ViewBinding} lifecycle and {@link ViewModel} creation,
 * providing optional setup hooks invoked in a consistent order during {@link #onViewCreated}.
 */
public abstract class BaseFragment<VB extends ViewBinding, VM extends ViewModel> extends Fragment {

    protected VB binding;
    protected VM viewModel;

    @NonNull
    protected abstract VB inflateBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container);

    @Nullable
    protected Class<VM> viewModelClass() {
        return null;
    }

    @NonNull
    protected ViewModelStoreOwner viewModelStoreOwner() {
        return this;
    }

    protected void restoreState(@Nullable Bundle savedInstanceState) {
    }

    protected void setupViews() {
    }

    protected void setupListeners() {
    }

    protected void observeViewModel() {
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = inflateBinding(inflater, container);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        var vmClass = viewModelClass();
        if (vmClass != null) {
            viewModel = new ViewModelProvider(viewModelStoreOwner()).get(vmClass);
        }
        restoreState(savedInstanceState);
        setupViews();
        setupListeners();
        observeViewModel();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
