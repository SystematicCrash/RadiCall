package com.chemicall.app.di;

import com.chemicall.app.data.repository.CallSessionRepositoryImpl;
import com.chemicall.app.data.repository.UserRepositoryImpl;
import com.chemicall.app.domain.calls.CallSessionRepository;
import com.chemicall.app.domain.users.UserRepository;

import org.jetbrains.annotations.NotNull;

import javax.inject.Singleton;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

/**
 * Hilt module binding domain repository interfaces to their data-layer implementations.
 */
@Module
@InstallIn(SingletonComponent.class)
public abstract class RepositoryModule {

    @Binds
    @Singleton
    @NotNull
    public abstract UserRepository bindUserRepository(@NotNull UserRepositoryImpl implementation);

    @Binds
    @Singleton
    @NotNull
    public abstract CallSessionRepository bindCallSessionRepository(@NotNull CallSessionRepositoryImpl implementation);
}
