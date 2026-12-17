package com.radicall.app.ui.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.remote.webrtc.WebRtcClient;
import com.radicall.app.ui.fragment.SplashFragment;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel for {@link SplashFragment} responsible for warming up WebRTC initialization and
 * enforcing a minimum splash display duration before navigating onward.
 */
@HiltViewModel
public class SplashViewModel extends ViewModel {

    static final long MIN_SPLASH_DURATION_MS = 1_400L;

    private final WebRtcClient webRtcClient;
    private final UserPreferences userPreferences;
    private final MutableLiveData<Boolean> ready = new MutableLiveData<>(false);
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();
    private boolean started;

    @Inject
    public SplashViewModel(
            @NotNull WebRtcClient webRtcClient, @NotNull UserPreferences userPreferences
    ) {
        this.webRtcClient = Objects.requireNonNull(webRtcClient, "webRtcClient must not be null");
        this.userPreferences = Objects.requireNonNull(
                userPreferences, "userPreferences must not be null"
        );
    }

    public boolean isUserRegistered() {
        return userPreferences.isRegistered();
    }

    public boolean hasSignalingUrl() {
        return userPreferences.getSignalingUrl() != null;
    }

    @NotNull
    public LiveData<Boolean> isReady() {
        return ready;
    }

    public void startInitialization() {
        if (started) {
            return;
        }
        started = true;
        var startedAtNanos = System.nanoTime();
        executor.execute(() -> {
            webRtcClient.initialize();
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAtNanos);
            long remainingMs = Math.max(0L, MIN_SPLASH_DURATION_MS - elapsedMs);
            executor.schedule(() -> ready.postValue(true), remainingMs, TimeUnit.MILLISECONDS);
        });
    }

    @Override
    protected void onCleared() {
        executor.shutdownNow();
        super.onCleared();
    }
}
