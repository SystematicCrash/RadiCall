package com.smokemeet.app.di;

import android.content.Context;

import androidx.room.Room;

import com.smokemeet.app.data.local.calls.CallSessionDao;
import com.smokemeet.app.data.local.calls.CallSessionEntityMapper;
import com.smokemeet.app.data.local.database.SmokeMeetDatabase;
import com.smokemeet.app.data.local.users.UserDao;
import com.smokemeet.app.data.local.users.UserEntityMapper;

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
    public static SmokeMeetDatabase provideDatabase(@ApplicationContext @NotNull Context context) {
        return Room.databaseBuilder(
                context, SmokeMeetDatabase.class, SmokeMeetDatabase.DATABASE_NAME
        ).build();
    }

    @Provides
    @NotNull
    public static UserDao provideUserDao(@NotNull SmokeMeetDatabase database) {
        return database.userDao();
    }

    @Provides
    @NotNull
    public static CallSessionDao provideCallSessionDao(@NotNull SmokeMeetDatabase database) {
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
