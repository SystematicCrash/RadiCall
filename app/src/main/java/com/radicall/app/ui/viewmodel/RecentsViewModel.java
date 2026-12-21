package com.radicall.app.ui.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.domain.calls.CallDirection;
import com.radicall.app.domain.calls.CallOutcome;
import com.radicall.app.domain.calls.CallSession;
import com.radicall.app.domain.calls.CallSessionRepository;
import com.radicall.app.domain.users.User;
import com.radicall.app.domain.users.UserRemoteService;
import com.radicall.app.domain.users.UserRepository;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.stream.Collectors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel for {@link com.radicall.app.ui.fragment.RecentsFragment} loading and date-filtering
 * local call history from {@link CallSessionRepository}.
 */
@HiltViewModel
public class RecentsViewModel extends ViewModel {

    public enum TimeFilter {
        ALL,
        TODAY,
        THIS_WEEK,
        THIS_MONTH
    }

    public record CallHistoryItem(
            @NotNull CallSession session,
            @NotNull UUID peerId,
            @NotNull String peerName,
            @Nullable String peerImage,
            boolean missed,
            boolean peerOnline
    ) {
    }

    public record UiState(
            @NotNull TimeFilter activeFilter,
            @NotNull List<CallHistoryItem> items
    ) {
    }

    private final CallSessionRepository callSessionRepository;
    private final UserRepository userRepository;
    private final UserPreferences userPreferences;
    private final UserRemoteService userRemoteService;
    private final ExecutorService executor;
    private final MutableLiveData<UiState> uiState =
            new MutableLiveData<>(new UiState(TimeFilter.ALL, List.of()));

    private final UserRemoteService.Listener userListener = new UserRemoteService.Listener() {
        @Override
        public void onUsersUpdated(@NotNull List<User> users) {
            refresh();
        }

        @Override
        public void onDisconnected() {
            refresh();
        }
    };

    private volatile TimeFilter currentFilter = TimeFilter.ALL;

    @Inject
    public RecentsViewModel(
            @NotNull CallSessionRepository callSessionRepository,
            @NotNull UserRepository userRepository,
            @NotNull UserPreferences userPreferences,
            @NotNull UserRemoteService userRemoteService
    ) {
        this(
                callSessionRepository,
                userRepository,
                userPreferences,
                userRemoteService,
                Executors.newSingleThreadExecutor()
        );
    }

    RecentsViewModel(
            @NotNull CallSessionRepository callSessionRepository,
            @NotNull UserRepository userRepository,
            @NotNull UserPreferences userPreferences,
            @NotNull UserRemoteService userRemoteService,
            @NotNull ExecutorService executor
    ) {
        this.callSessionRepository = Objects.requireNonNull(
                callSessionRepository, "callSessionRepository must not be null"
        );
        this.userRepository = Objects.requireNonNull(
                userRepository, "userRepository must not be null"
        );
        this.userPreferences = Objects.requireNonNull(
                userPreferences, "userPreferences must not be null"
        );
        this.userRemoteService = Objects.requireNonNull(
                userRemoteService, "userRemoteService must not be null"
        );
        this.executor = Objects.requireNonNull(executor, "executor must not be null");
        this.userRemoteService.registerListener(userListener);
    }

    @NotNull
    public LiveData<UiState> uiState() {
        return uiState;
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

    public void setFilter(@NotNull TimeFilter filter) {
        currentFilter = Objects.requireNonNull(filter, "filter must not be null");
        refresh();
    }

    public void refresh() {
        TimeFilter filter = currentFilter;
        executor.execute(() -> {
            long now = System.currentTimeMillis();
            List<CallSession> sessions = loadSessionsForFilter(filter, now);
            Map<UUID, User> usersById = userRepository.getAllUsers().stream()
                    .collect(Collectors.toMap(User::userId, Function.identity(), (a, b) -> a));
            List<CallHistoryItem> items = sessions.stream()
                    .map(session -> toHistoryItem(session, usersById))
                    .collect(Collectors.toList());
            uiState.postValue(new UiState(filter, items));
        });
    }

    public void clearHistory() {
        executor.execute(() -> {
            callSessionRepository.clearCallHistory();
            uiState.postValue(new UiState(currentFilter, List.of()));
        });
    }

    @Override
    protected void onCleared() {
        userRemoteService.unregisterListener(userListener);
        executor.shutdown();
        // TODO this super method has empty body, you don't need to call it on each view model
        super.onCleared();
    }

    @NotNull
    private List<CallSession> loadSessionsForFilter(@NotNull TimeFilter filter, long nowMillis) {
        if (filter == TimeFilter.ALL) {
            return callSessionRepository.getCallHistory();
        }
        long fromMillis = computeStartMillis(filter, nowMillis);
        return callSessionRepository.getCallHistoryByDateRange(fromMillis, nowMillis);
    }

    static long computeStartMillis(@NotNull TimeFilter filter, long nowMillis) {
        var cal = Calendar.getInstance();
        cal.setTimeInMillis(nowMillis);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);

        if (filter == TimeFilter.THIS_WEEK) {
            cal.set(Calendar.DAY_OF_WEEK, cal.getFirstDayOfWeek());
        } else if (filter == TimeFilter.THIS_MONTH) {
            cal.set(Calendar.DAY_OF_MONTH, 1);
        }
        return cal.getTimeInMillis();
    }

    @NotNull
    static CallHistoryItem toHistoryItem(
            @NotNull CallSession session,
            @NotNull Map<UUID, User> usersById
    ) {
        UUID peerId = session.direction() == CallDirection.OUTGOING
                ? session.calleeId()
                : session.callerId();
        User peer = usersById.get(peerId);
        String peerName = peer != null
                ? peer.displayName()
                : peerId.toString().substring(0, 8);
        String peerImage = peer != null ? peer.image() : null;
        boolean peerOnline = peer != null && peer.online();
        boolean missed = isMissed(session);
        return new CallHistoryItem(session, peerId, peerName, peerImage, missed, peerOnline);
    }

    private static boolean isMissed(@NotNull CallSession session) {
        if (session.direction() == CallDirection.OUTGOING || session.acceptedAtMillis() != null) {
            return false;
        }
        CallOutcome outcome = session.outcome();
        return outcome == CallOutcome.TIMEOUT
                || outcome == CallOutcome.REJECTED
                || outcome == CallOutcome.CANCELED
                || outcome == CallOutcome.PEER_DISCONNECTED;
    }
}
