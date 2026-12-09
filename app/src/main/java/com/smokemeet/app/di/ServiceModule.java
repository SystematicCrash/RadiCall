package com.smokemeet.app.di;

import com.smokemeet.app.remote.service.CallRemoteServiceImpl;
import com.smokemeet.app.remote.service.UserRemoteServiceImpl;
import com.smokemeet.app.domain.calls.CallRemoteService;
import com.smokemeet.app.domain.users.UserRemoteService;

import org.jetbrains.annotations.NotNull;

import javax.inject.Singleton;

import dagger.Binds;
import dagger.Module;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;

/**
 * Hilt module binding domain remote service interfaces to their data-layer implementations.
 */
@Module
@InstallIn(SingletonComponent.class)
public abstract class ServiceModule {

    @Binds
    @Singleton
    @NotNull
    public abstract UserRemoteService bindUserRemoteService(@NotNull UserRemoteServiceImpl implementation);

    @Binds
    @Singleton
    @NotNull
    public abstract CallRemoteService bindCallRemoteService(@NotNull CallRemoteServiceImpl implementation);
}
