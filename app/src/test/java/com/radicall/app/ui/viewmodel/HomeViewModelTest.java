package com.radicall.app.ui.viewmodel;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;

import com.radicall.app.data.local.preferences.UserPreferences;
import com.radicall.app.domain.users.User;
import com.radicall.app.domain.users.UserRemoteService;
import com.radicall.app.domain.users.UserRepository;
import com.radicall.app.remote.socketio.SocketIoClient;

import org.junit.Before;
import org.junit.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;

public class HomeViewModelTest {

    private static final UUID SELF_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID MAYA_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");
    private static final UUID LIAM_ID = UUID.fromString("00000000-0000-4000-8000-000000000003");
    private static final UUID SOFIA_ID = UUID.fromString("00000000-0000-4000-8000-000000000004");

    private HomeViewModel viewModel;

    @Before
    public void setUp() {
        viewModel = new HomeViewModel(
                mock(UserPreferences.class),
                mock(UserRepository.class),
                mock(UserRemoteService.class),
                mock(SocketIoClient.class),
                mock(ExecutorService.class)
        );
    }

    @Test
    public void filterAndSortExcludesSelfAndPlacesOnlineUsersFirst() {
        var self = new User(SELF_ID, "Alex Rivera", true);
        var sofia = new User(SOFIA_ID, "Sofia Rossi", false);
        var maya = new User(MAYA_ID, "Maya Chen", true);
        var liam = new User(LIAM_ID, "Liam O'Connor", true);

        List<User> result = viewModel.filterAndSort(List.of(self, sofia, maya, liam), SELF_ID);

        assertEquals(List.of(liam, maya, sofia), result);
    }

    @Test
    public void buildUiStateFiltersByQueryAndPreservesTotalAvailableCount() {
        var liam = new User(LIAM_ID, "Liam O'Connor", true);
        var maya = new User(MAYA_ID, "Maya Chen", true);
        var sofia = new User(SOFIA_ID, "Sofia Rossi", false);
        var sorted = List.of(liam, maya, sofia);

        HomeViewModel.UiState full = viewModel.buildUiState(sorted, "");
        assertEquals(3, full.users().size());
        assertEquals(2, full.availableCount());

        HomeViewModel.UiState filtered = viewModel.buildUiState(sorted, "  maya ");
        assertEquals(List.of(maya), filtered.users());
        assertEquals(2, filtered.availableCount());
    }
}
