package com.radicall.app.di;

import android.content.Context;

import androidx.room.Room;

import com.radicall.app.data.local.calls.CallSessionDao;
import com.radicall.app.data.local.calls.CallSessionEntityMapper;
import com.radicall.app.data.local.database.RadiCallDatabase;
import com.radicall.app.data.local.users.UserDao;
import com.radicall.app.data.local.users.UserEntityMapper;

import org.jetbrains.annotations.NotNull;

import javax.inject.Singleton;

import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;

/**
 * Hilt module providing the Room database, DAOs, and MapStruct mappers.
 */
@Module
@InstallIn(SingletonComponent.class)
public final class DatabaseModule {

    private DatabaseModule() {
    }

    @Provides
    @Singleton
    @NotNull
    public static RadiCallDatabase provideDatabase(@ApplicationContext @NotNull Context context) {
        return Room.databaseBuilder(
                context, RadiCallDatabase.class, RadiCallDatabase.DATABASE_NAME
        ).fallbackToDestructiveMigration().build();
    }

    @Provides
    @NotNull
    public static UserDao provideUserDao(@NotNull RadiCallDatabase database) {
        return database.userDao();
    }

    @Provides
    @NotNull
    public static CallSessionDao provideCallSessionDao(@NotNull RadiCallDatabase database) {
        return database.callSessionDao();
    }

    @Provides
    @NotNull
    public static UserEntityMapper provideUserEntityMapper() {
        return UserEntityMapper.INSTANCE;
    }

    @Provides
    @NotNull
    public static CallSessionEntityMapper provideCallSessionEntityMapper() {
        return CallSessionEntityMapper.INSTANCE;
    }
}
