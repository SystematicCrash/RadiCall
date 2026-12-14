package com.smokemeet.app.data.repository;

import com.smokemeet.app.data.local.users.UserDao;
import com.smokemeet.app.data.local.users.UserEntityMapper;
import com.smokemeet.app.domain.users.User;
import com.smokemeet.app.domain.users.UserRepository;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * Default {@link UserRepository} implementation backed by {@link UserDao}.
 */
@Singleton
public class UserRepositoryImpl implements UserRepository {

    private final UserDao userDao;
    private final UserEntityMapper userEntityMapper;

    @Inject
    public UserRepositoryImpl(@NotNull UserDao userDao, @NotNull UserEntityMapper userEntityMapper) {
        this.userDao = Objects.requireNonNull(userDao, "userDao must not be null");
        this.userEntityMapper = Objects.requireNonNull(
                userEntityMapper, "userEntityMapper must not be null"
        );
    }

    @Override
    public void saveUser(@NotNull User user) {
        userDao.upsert(userEntityMapper.toEntity(user));
    }

    @Override
    public void saveUsers(@NotNull List<User> users) {
        userDao.upsertAll(userEntityMapper.toEntityList(users));
    }

    @Override
    @Nullable
    public User getUserById(@NotNull UUID userId) {
        return userEntityMapper.toDomain(userDao.findById(userId));
    }

    @Override
    @NotNull
    public List<User> getAllUsers() {
        return userEntityMapper.toDomainList(userDao.findAll());
    }

    @Override
    @NotNull
    public List<User> getOnlineUsers() {
        return userEntityMapper.toDomainList(userDao.findOnlineUsers());
    }

    @Override
    public void markAllOffline() {
        userDao.markAllOffline();
    }

    @Override
    public void deleteUserById(@NotNull UUID userId) {
        userDao.deleteById(userId);
    }

    @Override
    public void deleteAllUsers() {
        userDao.deleteAll();
    }
}
