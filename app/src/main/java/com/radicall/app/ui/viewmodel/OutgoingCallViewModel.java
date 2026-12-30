package com.radicall.app.ui.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.domain.calls.CallOutcome;
import com.radicall.app.domain.calls.CallRemoteService;
import com.radicall.app.domain.calls.CallSession;
import com.radicall.app.domain.calls.MediaType;
import com.radicall.app.remote.webrtc.WebRtcClient;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLong;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel for {@link com.radicall.app.ui.fragment.OutgoingCallFragment} managing outgoing call
 * initiation, signaling lifecycle events, media controls, and active call duration.
 */
@HiltViewModel
public class OutgoingCallViewModel extends ViewModel {

    public sealed interface CallStage
            permits CallStage.Calling, CallStage.Ringing, CallStage.Connecting, CallStage.Active, CallStage.Ended {
        record Calling() implements CallStage {
        }

        record Ringing() implements CallStage {
        }

        record Connecting() implements CallStage {
        }

        record Active(long elapsedSeconds) implements CallStage {
        }

        record Ended() implements CallStage {
        }
    }

    public record UiState(
            @NotNull CallStage stage,
            boolean muted,
            boolean cameraEnabled,
            boolean speakerOn
    ) {
    }

    private final CallRemoteService callRemoteService;
    private final UserPreferences userPreferences;
    private final WebRtcClient webRtcClient;
    private final ScheduledExecutorService executor;

    private final MutableLiveData<UiState> uiState = new MutableLiveData<>(
            new UiState(new CallStage.Calling(), false, true, true)
    );
    private final MutableLiveData<Boolean> connectionError = new MutableLiveData<>(false);

    @Nullable
    private UUID activeCallId;
    @Nullable
    private ScheduledFuture<?> durationFuture;
    private boolean started;

    private final CallRemoteService.Listener callListener = new CallRemoteService.Listener() {
        @Override
        public void onCallAccepted(@NotNull UUID callId) {
            if (activeCallId != null && !activeCallId.equals(callId)) return;
            activeCallId = callId;
            updateStage(new CallStage.Connecting());
        }

        @Override
        public void onCallEnded(@NotNull UUID callId, @NotNull CallOutcome outcome) {
            if (activeCallId != null && !activeCallId.equals(callId)) return;
            stopDurationTimer();
            updateStage(new CallStage.Ended());
        }
    };

    @Inject
    public OutgoingCallViewModel(
            @NotNull CallRemoteService callRemoteService,
            @NotNull UserPreferences userPreferences,
            @NotNull WebRtcClient webRtcClient
    ) {
        this(
                callRemoteService,
                userPreferences,
                webRtcClient,
                Executors.newSingleThreadScheduledExecutor()
        );
    }

    OutgoingCallViewModel(
            @NotNull CallRemoteService callRemoteService,
            @NotNull UserPreferences userPreferences,
            @NotNull WebRtcClient webRtcClient,
            @NotNull ScheduledExecutorService executor
    ) {
        this.callRemoteService = Objects.requireNonNull(
                callRemoteService, "callRemoteService must not be null"
        );
        this.userPreferences = Objects.requireNonNull(
                userPreferences, "userPreferences must not be null"
        );
        this.webRtcClient = Objects.requireNonNull(webRtcClient, "webRtcClient must not be null");
        this.executor = Objects.requireNonNull(executor, "executor must not be null");
        this.callRemoteService.registerListener(callListener);
    }

    @NotNull
    public LiveData<UiState> uiState() {
        return uiState;
    }

    @NotNull
    public LiveData<Boolean> connectionError() {
        return connectionError;
    }

    public void resetConnectionError() {
        if (Boolean.TRUE.equals(connectionError.getValue())) connectionError.setValue(false);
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

    /** Attaches to an already accepted incoming call and enters {@link CallStage.Connecting} until media connects. */
    public void attachActiveCall(@NotNull UUID callId, boolean cameraEnabled) {
        Objects.requireNonNull(callId, "callId must not be null");
        if (started) return;
        started = true;
        activeCallId = callId;
        webRtcClient.setCameraEnabled(cameraEnabled);
        uiState.setValue(new UiState(new CallStage.Connecting(), false, cameraEnabled, true));
    }

    /** Transitions from {@link CallStage.Connecting} to {@link CallStage.Active} and starts the call timer once media connects. */
    public void onMediaConnected() {
        var current = currentState();
        if (current.stage() instanceof CallStage.Active || current.stage() instanceof CallStage.Ended) {
            return;
        }
        updateStage(new CallStage.Active(0L));
        startDurationTimer();
    }

    /** Starts a new outgoing call to {@code calleeId} on a background thread if no call has been started yet. */
    public void startOutgoingCall(@NotNull UUID calleeId, @NotNull MediaType mediaType) {
        Objects.requireNonNull(calleeId, "calleeId must not be null");
        Objects.requireNonNull(mediaType, "mediaType must not be null");
        if (started) return;
        started = true;

        UUID callerId = userPreferences.getUserId();
        if (callerId == null) {
            updateStage(new CallStage.Ended());
            return;
        }

        executor.execute(() -> initiateCall(callerId, calleeId, mediaType));
    }

    /** Sends the call initiation request via {@link CallRemoteService} and transitions to ringing or ended state. */
    private void initiateCall(@NotNull UUID callerId, @NotNull UUID calleeId, @NotNull MediaType mediaType) {
        try {
            CallSession session = callRemoteService.startCall(callerId, calleeId, mediaType);
            if (session == null) {
                connectionError.postValue(true);
                updateStage(new CallStage.Ended());
                return;
            }
            activeCallId = session.callId();
            updateStage(new CallStage.Ringing());
        } catch (RuntimeException ignored) {
            connectionError.postValue(true);
            updateStage(new CallStage.Ended());
        }
    }

    public void toggleMute() {
        var current = currentState();
        boolean nextMuted = !current.muted();
        webRtcClient.setMicrophoneEnabled(!nextMuted);
        uiState.setValue(new UiState(
                current.stage(), nextMuted, current.cameraEnabled(), current.speakerOn()
        ));
    }

    public void toggleVideo() {
        var current = currentState();
        boolean nextEnabled = !current.cameraEnabled();
        webRtcClient.setCameraEnabled(nextEnabled);
        uiState.setValue(new UiState(
                current.stage(), current.muted(), nextEnabled, current.speakerOn()
        ));
    }

    public void toggleSpeaker() {
        var current = currentState();
        uiState.setValue(new UiState(
                current.stage(), current.muted(), current.cameraEnabled(), !current.speakerOn()
        ));
    }

    public void switchCamera() {
        webRtcClient.switchCamera();
    }

    public void endOrCancelCall() {
        var current = currentState();
        if (current.stage() instanceof CallStage.Ended) return;

        stopDurationTimer();
        UUID callId = activeCallId;
        boolean wasActive = current.stage() instanceof CallStage.Active;
        updateStage(new CallStage.Ended());

        executor.execute(() -> {
            if (callId != null) {
                if (wasActive) callRemoteService.endCall(callId);
                else callRemoteService.cancelCall(callId);
            }
        });
    }

    /** Ends the call after a WebRTC media failure and persists it as {@link CallOutcome#FAILED}. */
    public void failCall() {
        var current = currentState();
        if (current.stage() instanceof CallStage.Ended) return;

        stopDurationTimer();
        UUID callId = activeCallId;
        updateStage(new CallStage.Ended());

        executor.execute(() -> {
            if (callId != null) {
                callRemoteService.failCall(callId);
            }
        });
    }

    @Override
    protected void onCleared() {
        stopDurationTimer();
        callRemoteService.unregisterListener(callListener);
        executor.shutdownNow();
    }

    @NotNull
    private UiState currentState() {
        var value = uiState.getValue();
        return value != null ? value : new UiState(new CallStage.Calling(), false, true, true);
    }

    private void updateStage(@NotNull CallStage stage) {
        var current = currentState();
        uiState.postValue(new UiState(
                stage, current.muted(), current.cameraEnabled(), current.speakerOn()
        ));
    }

    private synchronized void startDurationTimer() {
        stopDurationTimer();
        var elapsed = new AtomicLong(0L);
        durationFuture = executor.scheduleWithFixedDelay(
                () -> updateStage(new CallStage.Active(elapsed.incrementAndGet())),
                1L,
                1L,
                TimeUnit.SECONDS
        );
    }

    private synchronized void stopDurationTimer() {
        if (durationFuture != null) {
            durationFuture.cancel(true);
            durationFuture = null;
        }
    }
}
