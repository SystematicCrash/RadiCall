package com.radicall.app.data.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.radicall.app.data.local.users.UserDao;
import com.radicall.app.data.local.users.UserEntity;
import com.radicall.app.data.local.users.UserEntityMapper;
import com.radicall.app.domain.users.User;
import com.radicall.app.domain.users.UserRepository;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.Before;
import org.junit.Test;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Unit tests for {@link UserRepositoryImpl}.
 */
public class UserRepositoryImplTest {

    private static final UUID ALICE_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final UUID BOB_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");

    private UserRepository repository;

    @Before
    public void setUp() {
        repository = new UserRepositoryImpl(new FakeUserDao(), UserEntityMapper.INSTANCE);
    }

    @Test
    public void localUserCrudAndPresenceQueriesWorkViaDao() {
        var alice = new User(ALICE_ID, "Alice", true);
        var bob = new User(BOB_ID, "Bob", false);

        repository.saveUser(alice);
        assertEquals(alice, repository.getUserById(ALICE_ID));
        assertNull(repository.getUserById(BOB_ID));

        repository.saveUsers(List.of(alice, bob));
        assertEquals(List.of(alice, bob), repository.getAllUsers());
        assertEquals(List.of(alice), repository.getOnlineUsers());

        repository.markAllOffline();
        assertEquals(List.of(), repository.getOnlineUsers());
        assertEquals(
                List.of(new User(ALICE_ID, "Alice", false), new User(BOB_ID, "Bob", false)),
                repository.getAllUsers()
        );

        repository.deleteUserById(ALICE_ID);
        assertNull(repository.getUserById(ALICE_ID));
        assertEquals(1, repository.getAllUsers().size());

        repository.deleteAllUsers();
        assertEquals(List.of(), repository.getAllUsers());
    }

    private static final class FakeUserDao implements UserDao {

        private final Map<UUID, UserEntity> store = new LinkedHashMap<>();

        @Override
        public void upsert(@NotNull UserEntity user) {
            store.put(user.getUserId(), new UserEntity(
                    user.getUserId(),
                    user.getDisplayName(),
                    user.isOnline(),
                    user.getImage()
            ));
        }

        @Override
        public void upsertAll(@NotNull List<UserEntity> users) {
            for (var user : users) {
                upsert(user);
            }
        }

        @Override
        @Nullable
        public UserEntity findById(@NotNull UUID userId) {
            return store.get(userId);
        }

        @Override
        @NotNull
        public List<UserEntity> findAll() {
            return store.values().stream()
                    .sorted(Comparator.comparing(UserEntity::getDisplayName))
                    .toList();
        }

        @Override
        @NotNull
        public List<UserEntity> findOnlineUsers() {
            return store.values().stream()
                    .filter(UserEntity::isOnline)
                    .sorted(Comparator.comparing(UserEntity::getDisplayName))
                    .toList();
        }

        @Override
        public void markAllOffline() {
            for (var entity : store.values()) {
                entity.setOnline(false);
            }
        }

        @Override
        public void deleteById(@NotNull UUID userId) {
            store.remove(userId);
        }

        @Override
        public void deleteAll() {
            store.clear();
        }
    }
}
