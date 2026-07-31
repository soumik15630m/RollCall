package com.rollcall.app.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceDao {
    // Subjects
    @Query("SELECT * FROM subjects ORDER BY name ASC")
    fun getAllSubjects(): Flow<List<SubjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubject(subject: SubjectEntity)

    @Delete
    suspend fun deleteSubject(subject: SubjectEntity)

    @Query("UPDATE subjects SET name = :newName WHERE id = :id")
    suspend fun renameSubject(id: String, newName: String)

    // Periods (Routine)
    @Query("SELECT * FROM periods")
    fun getAllPeriods(): Flow<List<PeriodEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPeriods(periods: List<PeriodEntity>)

    @Query("DELETE FROM periods")
    suspend fun clearRoutine()

    @Query("UPDATE periods SET subjectId = :subjectId WHERE id = :periodId")
    suspend fun updatePeriodSubject(periodId: String, subjectId: String)

    @Query("UPDATE periods SET subjectId = '' WHERE subjectId = :subjectId")
    suspend fun clearSubjectFromRoutine(subjectId: String)

    // Marks
    @Query("SELECT * FROM marks")
    fun getAllMarks(): Flow<List<MarkEntity>>

    @Query("SELECT * FROM marks WHERE date = :date")
    suspend fun getMarksForDate(date: String): List<MarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMark(mark: MarkEntity)

    @Query("DELETE FROM marks WHERE date = :date AND periodId = :periodId")
    suspend fun deleteMark(date: String, periodId: String)

    @Query("DELETE FROM marks WHERE date = :date")
    suspend fun clearMarksForDate(date: String)

    @Query("DELETE FROM marks WHERE subjectId = :subjectId")
    suspend fun deleteMarksForSubject(subjectId: String)

    @Query("""
        SELECT subjectId,
               SUM(CASE WHEN status = 'present' THEN 1 ELSE 0 END) as present,
               SUM(CASE WHEN status = 'absent' THEN 1 ELSE 0 END) as absent,
               SUM(CASE WHEN status = 'noclass' THEN 1 ELSE 0 END) as noclass,
               SUM(CASE WHEN status IN ('present', 'absent') THEN 1 ELSE 0 END) as conducted,
               SUM(CASE WHEN status = 'present' THEN 1 ELSE 0 END) as attended
        FROM marks
        GROUP BY subjectId
    """)
    fun getSubjectTotals(): Flow<List<SubjectTotalsPojo>>

    // Holidays
    @Query("SELECT * FROM holidays")
    fun getAllHolidays(): Flow<List<HolidayEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHoliday(holiday: HolidayEntity)

    @Delete
    suspend fun deleteHoliday(holiday: HolidayEntity)

    // Settings
    @Query("SELECT * FROM settings WHERE id = 0")
    fun getSettings(): Flow<SettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: SettingsEntity)

    // Tasks
    @Query("SELECT * FROM tasks ORDER BY createdAt DESC")
    fun getAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getTaskById(id: String): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity)

    @Delete
    suspend fun deleteTask(task: TaskEntity)

    @Query("DELETE FROM subtasks WHERE taskId = :taskId")
    suspend fun deleteSubtasksForTask(taskId: String)

    @Query("""
        UPDATE tasks
        SET title = :title,
            dueDate = :dueDate,
            dueTime = :dueTime,
            priority = :priority,
            subjectId = :subjectId,
            isCompleted = :isCompleted,
            isArchived = :isArchived,
            estimatedMinutes = :estimatedMinutes,
            recurrenceInterval = :recurrenceInterval,
            notes = :notes,
            labels = :labels
        WHERE id = :id
    """)
    suspend fun updateTaskDetails(
        id: String,
        title: String,
        dueDate: String,
        dueTime: String,
        priority: Int,
        subjectId: String,
        isCompleted: Boolean,
        isArchived: Boolean,
        estimatedMinutes: Int,
        recurrenceInterval: String,
        notes: String,
        labels: String
    )

    @Query("UPDATE tasks SET isCompleted = :completed, completedAt = :completedAt WHERE id = :id")
    suspend fun updateTaskStatus(id: String, completed: Boolean, completedAt: Long)

    @Query("UPDATE tasks SET isArchived = 1 WHERE id = :id")
    suspend fun archiveTask(id: String)

    @Query("UPDATE tasks SET isArchived = 0 WHERE id = :id")
    suspend fun unarchiveTask(id: String)

    @Query("DELETE FROM tasks WHERE subjectId = :subjectId")
    suspend fun deleteTasksForSubject(subjectId: String)

    // Subtasks
    @Query("SELECT * FROM subtasks WHERE taskId = :taskId")
    fun getSubtasksForTask(taskId: String): Flow<List<SubtaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubtask(subtask: SubtaskEntity)

    @Delete
    suspend fun deleteSubtask(subtask: SubtaskEntity)

    @Query("DELETE FROM subtasks WHERE id = :id")
    suspend fun deleteSubtaskById(id: String)

    @Query("UPDATE subtasks SET isCompleted = :completed WHERE id = :id")
    suspend fun updateSubtaskStatus(id: String, completed: Boolean)

    // Rituals
    @Query("SELECT * FROM rituals")
    fun getAllRituals(): Flow<List<RitualEntity>>

    @Query("SELECT * FROM rituals WHERE id = :id LIMIT 1")
    suspend fun getRitualById(id: String): RitualEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRitual(ritual: RitualEntity)

    @Delete
    suspend fun deleteRitual(ritual: RitualEntity)

    @Query("UPDATE rituals SET lastMarkedDate = :date WHERE id = :id")
    suspend fun markRitualDone(id: String, date: String)

    @Query("UPDATE rituals SET streakShields = streakShields + :delta WHERE id = :id")
    suspend fun updateStreakShields(id: String, delta: Int)

    // Ritual Marks
    @Query("SELECT * FROM ritual_marks")
    fun getAllRitualMarks(): Flow<List<RitualMarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRitualMark(mark: RitualMarkEntity)

    @Query("DELETE FROM ritual_marks WHERE ritualId = :ritualId AND date = :date")
    suspend fun deleteRitualMark(ritualId: String, date: String)

    @Query("SELECT * FROM ritual_marks WHERE ritualId = :ritualId ORDER BY date DESC")
    suspend fun getRitualMarksForRitual(ritualId: String): List<RitualMarkEntity>

    @Query("UPDATE rituals SET currentStreak = :streak, lastMarkedDate = :lastMarkedDate WHERE id = :id")
    suspend fun updateRitualProgress(id: String, streak: Int, lastMarkedDate: String)

    // Focus Sessions
    @Query("SELECT * FROM focus_sessions ORDER BY timestamp DESC")
    fun getAllFocusSessions(): Flow<List<FocusSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFocusSession(session: FocusSessionEntity)

    @Query("DELETE FROM focus_sessions WHERE subjectId = :subjectId")
    suspend fun deleteFocusSessionsForSubject(subjectId: String)

    // Sanctuary Assets
    @Query("SELECT * FROM sanctuary_assets")
    fun getAllSanctuaryAssets(): Flow<List<SanctuaryAssetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSanctuaryAsset(asset: SanctuaryAssetEntity)

    // Journaling
    @Query("SELECT * FROM journal_entries WHERE date = :date")
    fun getJournalEntryForDate(date: String): Flow<JournalEntryEntity?>

    @Query("SELECT * FROM journal_entries ORDER BY date ASC")
    fun getAllJournalEntries(): Flow<List<JournalEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournalEntry(entry: JournalEntryEntity)

    @Query("DELETE FROM subjects")
    suspend fun clearSubjects()

    @Query("DELETE FROM marks")
    suspend fun clearMarks()

    @Query("DELETE FROM holidays")
    suspend fun clearHolidays()

    @Query("DELETE FROM tasks")
    suspend fun clearTasks()

    @Query("DELETE FROM subtasks")
    suspend fun clearSubtasks()

    @Query("DELETE FROM rituals")
    suspend fun clearRituals()

    @Query("DELETE FROM ritual_marks")
    suspend fun clearRitualMarks()

    @Query("DELETE FROM focus_sessions")
    suspend fun clearFocusSessions()

    @Query("DELETE FROM sanctuary_assets")
    suspend fun clearSanctuaryAssets()

    @Query("DELETE FROM journal_entries")
    suspend fun clearJournalEntries()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubjects(subjects: List<SubjectEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMarks(marks: List<MarkEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHolidays(holidays: List<HolidayEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubtasks(subtasks: List<SubtaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRituals(rituals: List<RitualEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRitualMarks(marks: List<RitualMarkEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFocusSessions(sessions: List<FocusSessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSanctuaryAssets(assets: List<SanctuaryAssetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournalEntries(entries: List<JournalEntryEntity>)

    // Parameterized Queries for Performance
    @Query("SELECT * FROM marks WHERE date = :date")
    fun getMarksForDateFlow(date: String): Flow<List<MarkEntity>>

    @Query("SELECT * FROM tasks WHERE dueDate = :date")
    fun getTasksForDate(date: String): Flow<List<TaskEntity>>
}
