package com.rollcall.app.di

import android.content.Context
import com.rollcall.app.data.local.AttendanceDao
import com.rollcall.app.data.local.RollCallDatabase
import com.rollcall.app.data.preferences.UserPreferencesRepository
import com.rollcall.app.data.repository.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): RollCallDatabase {
        return RollCallDatabase.getDatabase(context)
    }

    @Provides
    fun provideAttendanceDao(database: RollCallDatabase): AttendanceDao {
        return database.attendanceDao()
    }

    @Provides
    @Singleton
    fun provideRepository(dao: AttendanceDao): AttendanceRepository {
        return AttendanceRepository(dao)
    }

    @Provides
    @Singleton
    fun provideTaskRepository(dao: AttendanceDao): TaskRepository {
        return TaskRepository(dao)
    }

    @Provides
    @Singleton
    fun provideRitualRepository(dao: AttendanceDao): RitualRepository {
        return RitualRepository(dao)
    }

    @Provides
    @Singleton
    fun provideFocusRepository(dao: AttendanceDao): FocusRepository {
        return FocusRepository(dao)
    }

    @Provides
    @Singleton
    fun provideUserPreferencesRepository(@ApplicationContext context: Context): UserPreferencesRepository {
        return UserPreferencesRepository(context)
    }

    @Provides
    @Singleton
    fun provideJournalRepository(dao: AttendanceDao): JournalRepository {
        return JournalRepository(dao)
    }

    @Provides
    @Singleton
    fun provideSanctuaryAssetRepository(dao: AttendanceDao): SanctuaryAssetRepository {
        return SanctuaryAssetRepository(dao)
    }
}
