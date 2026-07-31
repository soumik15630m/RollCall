package com.rollcall.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    version = 10,
    exportSchema = true
)
abstract class RollCallDatabase : RoomDatabase() {
    abstract fun attendanceDao(): AttendanceDao

    companion object {
        @Volatile
        private var INSTANCE: RollCallDatabase? = null

        // 7 -> 8: add a free-text notes column to tasks.
        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
            }
        }

        // 8 -> 9: track when a task was completed, to power productivity stats.
        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN completedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        // 9 -> 10: comma-separated free-text labels on tasks.
        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN labels TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getDatabase(context: Context): RollCallDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    RollCallDatabase::class.java,
                    "rollcall_database"
                )
                    // Never destroy user data on upgrade: every future schema bump must ship a
                    // Migration (schemas are exported to app/schemas for this). Downgrades — which
                    // only happen when a user sideloads an older build — fall back to a rebuild.
                    .addMigrations(MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
