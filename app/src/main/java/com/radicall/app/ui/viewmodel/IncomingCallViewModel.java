package com.radicall.app.ui.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.domain.calls.CallOutcome;
import com.radicall.app.domain.calls.CallRemoteService;
import com.radicall.app.domain.calls.MediaType;
import com.radicall.app.domain.users.User;
import com.radicall.app.domain.users.UserRepository;
import com.radicall.app.remote.webrtc.WebRtcClient;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel for {@link com.radicall.app.ui.fragment.IncomingCallFragment} managing caller profile
 * lookup, call acceptance (video or audio-only), rejection, and remote cancellation events.
 */
@HiltViewModel
public class IncomingCallViewModel extends ViewModel {

    public sealed interface Stage
            permits Stage.Ringing, Stage.Connecting, Stage.Accepted, Stage.Declined {
        record Ringing() implements Stage {
        }

        record Connecting(boolean audioOnly) implements Stage {
        }

        record Accepted(boolean audioOnly) implements Stage {
        }

        record Declined() implements Stage {
        }
    }

    public record UiState(
            @NotNull Stage stage,
            @NotNull String callerName,
            @Nullable String callerImage,
            @NotNull MediaType mediaType
    ) {
    }

    private final CallRemoteService callRemoteService;
    private final UserRepository userRepository;
    private final WebRtcClient webRtcClient;
    private final ExecutorService executor;

    private final MutableLiveData<UiState> uiState = new MutableLiveData<>(
            new UiState(new Stage.Ringing(), "", null, MediaType.VIDEO)
    );

    @Nullable
    private UUID callId;
    private boolean initialized;

    private final CallRemoteService.Listener callListener = new CallRemoteService.Listener() {
        @Override
        public void onCallEnded(@NotNull UUID endedCallId, @NotNull CallOutcome outcome) {
            if (callId == null || !callId.equals(endedCallId)) return;
            updateStage(new Stage.Declined());
        }
    };

    @Inject
    public IncomingCallViewModel(
            @NotNull CallRemoteService callRemoteService,
            @NotNull UserRepository userRepository,
            @NotNull WebRtcClient webRtcClient
    ) {
        this(
                callRemoteService,
                userRepository,
                webRtcClient,
                Executors.newSingleThreadExecutor()
        );
    }

    IncomingCallViewModel(
            @NotNull CallRemoteService callRemoteService,
            @NotNull UserRepository userRepository,
            @NotNull WebRtcClient webRtcClient,
            @NotNull ExecutorService executor
    ) {
        this.callRemoteService = Objects.requireNonNull(
                callRemoteService, "callRemoteService must not be null"
        );
        this.userRepository = Objects.requireNonNull(
                userRepository, "userRepository must not be null"
        );
        this.webRtcClient = Objects.requireNonNull(webRtcClient, "webRtcClient must not be null");
        this.executor = Objects.requireNonNull(executor, "executor must not be null");
        this.callRemoteService.registerListener(callListener);
    }

    @NotNull
    public LiveData<UiState> uiState() {
        return uiState;
    }

    public void init(
            @NotNull UUID incomingCallId,
            @NotNull UUID callerId,
            @NotNull MediaType mediaType
    ) {
        Objects.requireNonNull(incomingCallId, "incomingCallId must not be null");
        Objects.requireNonNull(callerId, "callerId must not be null");
        Objects.requireNonNull(mediaType, "mediaType must not be null");
        if (initialized) return;
        initialized = true;
        this.callId = incomingCallId;

        updateState(new Stage.Ringing(), "", null, mediaType);
        executor.execute(() -> {
            User caller = userRepository.getUserById(callerId);
            if (caller != null) {
                var current = currentState();
                updateState(current.stage(), caller.displayName(), caller.image(), current.mediaType());
            }
        });
    }

    public void acceptCall(boolean audioOnly) {
        var current = currentState();
        if (!(current.stage() instanceof Stage.Ringing) || callId == null) return;
        UUID targetCallId = callId;
        updateStage(new Stage.Connecting(audioOnly));

        executor.execute(() -> {
            var session = callRemoteService.acceptCall(targetCallId);
            if (session == null) {
                updateStage(new Stage.Declined());
                return;
            }
            if (audioOnly) webRtcClient.setCameraEnabled(false);
            updateStage(new Stage.Accepted(audioOnly));
        });
    }

    public void declineCall() {
        var current = currentState();
        if (!(current.stage() instanceof Stage.Ringing) || callId == null) return;
        UUID targetCallId = callId;
        updateStage(new Stage.Declined());

        executor.execute(() -> callRemoteService.rejectCall(targetCallId));
    }

    @Override
    protected void onCleared() {
        callRemoteService.unregisterListener(callListener);
        executor.shutdownNow();
    }

    @NotNull
    private UiState currentState() {
        var value = uiState.getValue();
        return value != null ? value : new UiState(new Stage.Ringing(), "", null, MediaType.VIDEO);
    }

    private void updateStage(@NotNull Stage stage) {
        var current = currentState();
        uiState.postValue(new UiState(
                stage, current.callerName(), current.callerImage(), current.mediaType()
        ));
    }

    private void updateState(
            @NotNull Stage stage,
            @NotNull String callerName,
            @Nullable String callerImage,
            @NotNull MediaType mediaType
    ) {
        uiState.postValue(new UiState(stage, callerName, callerImage, mediaType));
    }
}
