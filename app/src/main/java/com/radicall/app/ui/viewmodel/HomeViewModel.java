package com.radicall.app.ui.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.domain.users.User;
import com.radicall.app.domain.users.UserRemoteService;
import com.radicall.app.domain.users.UserRepository;
import com.radicall.app.remote.socketio.SocketIoClient;
import com.radicall.app.remote.socketio.SocketIoEvent;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

import javax.inject.Inject;

import dagger.hilt.android.lifecycle.HiltViewModel;

/**
 * ViewModel for {@link com.radicall.app.ui.fragment.HomeFragment} managing signaling connection,
 * remote registration, user directory updates, and search filtering.
 */
@HiltViewModel
public class HomeViewModel extends ViewModel {

    public record UiState(
            @NotNull List<User> users,
            int availableCount
    ) {
    }

    private final UserPreferences userPreferences;
    private final UserRepository userRepository;
    private final UserRemoteService userRemoteService;
    private final SocketIoClient socketIoClient;
    private final ExecutorService executor;
    private final MutableLiveData<UiState> uiState = new MutableLiveData<>(new UiState(List.of(), 0));
    private final MutableLiveData<Boolean> connectionError = new MutableLiveData<>(false);
    private final AtomicBoolean connectionErrorShown = new AtomicBoolean(false);

    private volatile List<User> allUsers = List.of();
    private volatile String searchQuery = "";
    private volatile String serverUrl;

    private final UserRemoteService.Listener userListener = new UserRemoteService.Listener() {
        @Override
        public void onUsersUpdated(@NotNull List<User> users) {
            updateAllUsers(users);
        }

        @Override
        public void onDisconnected() {
            executor.execute(() -> updateAllUsers(userRepository.getAllUsers()));
        }
    };
    private final io.socket.emitter.Emitter.Listener connectListener =
            args -> connectionErrorShown.set(false);
    private final io.socket.emitter.Emitter.Listener connectErrorListener =
            args -> emitConnectionError();

    @Inject
    public HomeViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull UserRepository userRepository,
            @NotNull UserRemoteService userRemoteService,
            @NotNull SocketIoClient socketIoClient
    ) {
        this(
                userPreferences,
                userRepository,
                userRemoteService,
                socketIoClient,
                Executors.newSingleThreadExecutor()
        );
    }

    HomeViewModel(
            @NotNull UserPreferences userPreferences,
            @NotNull UserRepository userRepository,
            @NotNull UserRemoteService userRemoteService,
            @NotNull SocketIoClient socketIoClient,
            @NotNull ExecutorService executor
    ) {
        this.userPreferences = Objects.requireNonNull(userPreferences, "userPreferences must not be null");
        this.userRepository = Objects.requireNonNull(userRepository, "userRepository must not be null");
        this.userRemoteService = Objects.requireNonNull(userRemoteService, "userRemoteService must not be null");
        this.socketIoClient = Objects.requireNonNull(socketIoClient, "socketIoClient must not be null");
        this.executor = Objects.requireNonNull(executor, "executor must not be null");
        this.userRemoteService.registerListener(userListener);
        this.socketIoClient.on(SocketIoEvent.CONNECT, connectListener);
        this.socketIoClient.on(SocketIoEvent.CONNECT_ERROR, connectErrorListener);
    }

    @NotNull
    public LiveData<UiState> uiState() {
        return uiState;
    }

    @NotNull
    public LiveData<Boolean> connectionError() {
        return connectionError;
    }

    @Nullable
    public String getServerUrl() {
        return serverUrl;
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

    public void startSession(@NotNull String fallbackServerUrl) {
        Objects.requireNonNull(fallbackServerUrl, "fallbackServerUrl must not be null");
        if (executor.isShutdown()) return;
        String configuredUrl = userPreferences.getSignalingUrl();
        this.serverUrl = configuredUrl != null ? configuredUrl : fallbackServerUrl;
        executor.execute(() -> {
            if (!socketIoClient.isConnected()) {
                userRepository.markAllOffline();
            }
            updateAllUsers(userRepository.getAllUsers());
            connectAndRegister(this.serverUrl);
        });
    }

    public void refresh() {
        if (executor.isShutdown()) return;
        connectionErrorShown.set(false);
        String targetUrl = serverUrl;
        executor.execute(() -> {
            if (targetUrl != null) {
                connectAndRegister(targetUrl);
            }
            if (!socketIoClient.isConnected()) {
                updateAllUsers(userRepository.getAllUsers());
            }
        });
    }

    public void setSearchQuery(@Nullable String rawQuery) {
        searchQuery = rawQuery != null ? rawQuery.trim().toLowerCase(Locale.ROOT) : "";
        publishFilteredState();
    }

    @Override
    protected void onCleared() {
        socketIoClient.off(SocketIoEvent.CONNECT, connectListener);
        socketIoClient.off(SocketIoEvent.CONNECT_ERROR, connectErrorListener);
        userRemoteService.unregisterListener(userListener);
        executor.shutdown();
    }

    private void emitConnectionError() {
        if (connectionErrorShown.compareAndSet(false, true)) {
            connectionError.postValue(true);
        }
    }

    private void connectAndRegister(@NotNull String url) {
        UUID userId = userPreferences.getUserId();
        String displayName = userPreferences.getDisplayName();
        if (userId == null || displayName == null) return;
        try {
            userRemoteService.registerWhenConnected(userId, displayName, userPreferences.getUserImage());
            if (!socketIoClient.isConnected()) socketIoClient.connect(url);
        } catch (RuntimeException ignored) {
            emitConnectionError();
        }
    }

    private void updateAllUsers(@NotNull List<User> users) {
        allUsers = filterAndSort(users, userPreferences.getUserId());
        publishFilteredState();
    }

    private void publishFilteredState() {
        uiState.postValue(buildUiState(allUsers, searchQuery));
    }

    @NotNull
    static List<User> filterAndSort(@NotNull List<User> users, @Nullable UUID selfId) {
        return users.stream()
                .filter(user -> !user.userId().equals(selfId))
                .sorted(Comparator.comparing(User::online).reversed()
                        .thenComparing(user -> user.displayName().toLowerCase(Locale.ROOT)))
                .collect(Collectors.toList());
    }

    @NotNull
    static UiState buildUiState(@NotNull List<User> sortedUsers, @Nullable String rawQuery) {
        String query = rawQuery != null ? rawQuery.trim().toLowerCase(Locale.ROOT) : "";
        List<User> filtered = query.isEmpty()
                ? sortedUsers
                : sortedUsers.stream()
                .filter(user -> user.displayName().toLowerCase(Locale.ROOT).contains(query))
                .collect(Collectors.toList());
        int available = (int) sortedUsers.stream().filter(User::online).count();
        return new UiState(filtered, available);
    }
}
