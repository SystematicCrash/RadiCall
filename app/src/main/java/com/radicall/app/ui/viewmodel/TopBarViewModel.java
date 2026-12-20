package com.radicall.app.ui.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * Shared ViewModel for {@link com.radicall.app.ui.fragment.TopBarFragment} and main tab
 * fragments, providing self-profile data and refresh events.
 */
@HiltViewModel
public class TopBarViewModel extends ViewModel {

    private final UserPreferences userPreferences;
    private final MutableLiveData<Boolean> refreshRequested = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> profileVersion = new MutableLiveData<>(0);

    @Inject
    public TopBarViewModel(@NotNull UserPreferences userPreferences) {
        this.userPreferences = Objects.requireNonNull(
                userPreferences, "userPreferences must not be null"
        );
    }

    @NotNull
    public String getSelfDisplayName() {
        String name = userPreferences.getDisplayName();
        return name != null ? name : "";
    }

    @Nullable
    public String getSelfImage() {
        return userPreferences.getUserImage();
    }

    @NotNull
    public LiveData<Boolean> refreshRequested() {
        return refreshRequested;
    }

    public void requestRefresh() {
        refreshRequested.setValue(true);
    }

    public void consumeRefreshEvent() {
        refreshRequested.setValue(false);
    }

    @NotNull
    public LiveData<Integer> profileVersion() {
        return profileVersion;
    }

    public void notifyProfileUpdated() {
        Integer current = profileVersion.getValue();
        profileVersion.setValue((current != null ? current : 0) + 1);
    }
}
