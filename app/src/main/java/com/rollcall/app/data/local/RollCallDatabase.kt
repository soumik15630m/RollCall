package com.rollcall.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SubjectEntity::class,
        PeriodEntity::class,
        MarkEntity::class,
        HolidayEntity::class,
        SettingsEntity::class,
        TaskEntity::class,
        RitualEntity::class,
        FocusSessionEntity::class,
        SanctuaryAssetEntity::class,
        JournalEntryEntity::class,
        SubtaskEntity::class,
        RitualMarkEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class RollCallDatabase : RoomDatabase() {
    abstract fun attendanceDao(): AttendanceDao

    companion object {
        @Volatile
        private var INSTANCE: RollCallDatabase? = null

        fun getDatabase(context: Context): RollCallDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    RollCallDatabase::class.java,
                    "rollcall_database"
                )
                .fallbackToDestructiveMigration() // Professional apps use migrations, but we use this during rapid evolution
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
