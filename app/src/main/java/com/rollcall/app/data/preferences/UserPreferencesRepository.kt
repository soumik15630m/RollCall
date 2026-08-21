package com.rollcall.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

class UserPreferencesRepository(private val context: Context) {

    private object PreferencesKeys {
        val SHOULD_SHOW_ONBOARDING = booleanPreferencesKey("should_show_onboarding")
        val SELECTED_THEME = androidx.datastore.preferences.core.stringPreferencesKey("selected_theme")
        val THEME_MODE = androidx.datastore.preferences.core.stringPreferencesKey("theme_mode")
        val CUSTOM_THEME = androidx.datastore.preferences.core.stringPreferencesKey("custom_theme")
        val FONT_SCALE = androidx.datastore.preferences.core.floatPreferencesKey("font_scale")
        val REMINDER_LEAD_MINUTES = intPreferencesKey("reminder_lead_minutes")
        val WEEK_START_MONDAY = booleanPreferencesKey("week_start_monday")
        val QUIET_START_HOUR = intPreferencesKey("quiet_start_hour")
        val QUIET_END_HOUR = intPreferencesKey("quiet_end_hour")
        val CORNER_RADIUS = intPreferencesKey("corner_radius")
        val ACCENT_INTENSITY = androidx.datastore.preferences.core.floatPreferencesKey("accent_intensity")
        val DENSITY_SCALE = androidx.datastore.preferences.core.floatPreferencesKey("density_scale")
        val LAST_EXPORTED_AT = androidx.datastore.preferences.core.longPreferencesKey("last_exported_at")
        val SECTION_BACKGROUNDS = androidx.datastore.preferences.core.stringPreferencesKey("section_backgrounds")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val FOCUS_DAILY_GOAL = intPreferencesKey("focus_daily_goal")
        val SANCTUARY_NAME = androidx.datastore.preferences.core.stringPreferencesKey("sanctuary_name")
        val FOCUS_AMBIENCE = androidx.datastore.preferences.core.stringPreferencesKey("focus_ambience")
        val FOCUS_DURATION_MINUTES = intPreferencesKey("focus_duration_minutes")
        val FOCUS_PRESETS = androidx.datastore.preferences.core.stringPreferencesKey("focus_presets")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val TASK_VIEW_MODE = androidx.datastore.preferences.core.stringPreferencesKey("task_view_mode")
        val TASK_SORT_MODE = androidx.datastore.preferences.core.stringPreferencesKey("task_sort_mode")
        val TASK_DENSITY = androidx.datastore.preferences.core.stringPreferencesKey("task_density")
        val HOME_COMPACT_MODE = booleanPreferencesKey("home_compact_mode")
        val HOME_SUMMARY_ORDER = androidx.datastore.preferences.core.stringPreferencesKey("home_summary_order")
        val DEFAULT_OPENING_SCREEN = androidx.datastore.preferences.core.stringPreferencesKey("default_opening_screen")
        val RITUALS_SHOW_COMPLETED = booleanPreferencesKey("rituals_show_completed")
        val RITUALS_DENSITY = androidx.datastore.preferences.core.stringPreferencesKey("rituals_density")
        val CALENDAR_COMPACT_LEGEND = booleanPreferencesKey("calendar_compact_legend")
        val CALENDAR_COMPACT_MONTH = booleanPreferencesKey("calendar_compact_month")
        val SANCTUARY_COMPACT_LOGS = booleanPreferencesKey("sanctuary_compact_logs")
        val SANCTUARY_SECTION_ORDER = androidx.datastore.preferences.core.stringPreferencesKey("sanctuary_section_order")
        val FOCUS_SHOW_ASSETS = booleanPreferencesKey("focus_show_assets")
        val POMODORO_ENABLED = booleanPreferencesKey("pomodoro_enabled")
        val POMODORO_WORK_MINUTES = intPreferencesKey("pomodoro_work_minutes")
        val POMODORO_BREAK_MINUTES = intPreferencesKey("pomodoro_break_minutes")
        val POMODORO_LONG_BREAK_MINUTES = intPreferencesKey("pomodoro_long_break_minutes")
        val POMODORO_CYCLES = intPreferencesKey("pomodoro_cycles")
        val FOCUS_STRICT_MODE = booleanPreferencesKey("focus_strict_mode")
        val BACKUP_FREQUENCY = androidx.datastore.preferences.core.stringPreferencesKey("backup_frequency")
        val LAST_AUTO_BACKUP_AT = longPreferencesKey("last_auto_backup_at")
        // Keystore-sealed backup passphrase (base64). Blank = backups are unencrypted.
        val BACKUP_PASSPHRASE_ENC = androidx.datastore.preferences.core.stringPreferencesKey("backup_passphrase_enc")
        val ATTENDANCE_LOCATIONS = androidx.datastore.preferences.core.stringPreferencesKey("attendance_locations")
        val AUTO_MARK_ENABLED = booleanPreferencesKey("auto_mark_enabled")
        val AUTO_MARK_BACKGROUND = booleanPreferencesKey("auto_mark_background")
        // Minutes after a class starts during which you can still be marked present / get a late nudge.
        val ATTENDANCE_GRACE_MINUTES = intPreferencesKey("attendance_grace_minutes")
        // Opt-in: only auto-mark a class when you're at a place assigned to that class's subject.
        val LOCATION_PER_SUBJECT = booleanPreferencesKey("location_per_subject")
        // Once the user dismisses the "restore backup?" launch prompt, stop asking on this install.
        val RESTORE_PROMPT_DISMISSED = booleanPreferencesKey("restore_prompt_dismissed")
    }

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Single source for all preference reads. A failed/corrupt DataStore read surfaces as an
     * IOException inside the flow, which would otherwise crash every collecting composable —
     * so we recover to empty preferences here, once, for every derived flow below.
     */
    private val prefs: Flow<Preferences> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }

    val shouldShowOnboarding: Flow<Boolean> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.SHOULD_SHOW_ONBOARDING] ?: true
        }

    val preferencesLoaded: Flow<Boolean> = prefs
        .map { true }

    val selectedTheme: Flow<String> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.SELECTED_THEME] ?: "japandi"
        }

    val themeMode: Flow<String> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.THEME_MODE] ?: "system"
        }

    val customTheme: Flow<String> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.CUSTOM_THEME] ?: ""
        }

    val fontScale: Flow<Float> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.FONT_SCALE] ?: 1.0f
        }

    val reminderLeadMinutes: Flow<Int> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.REMINDER_LEAD_MINUTES] ?: 5
        }

    val weekStartMonday: Flow<Boolean> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.WEEK_START_MONDAY] ?: false
        }

    // -1 == disabled. When both are set, notifications are suppressed inside [start, end).
    val quietStartHour: Flow<Int> = prefs.map { it[PreferencesKeys.QUIET_START_HOUR] ?: -1 }
    val quietEndHour: Flow<Int> = prefs.map { it[PreferencesKeys.QUIET_END_HOUR] ?: -1 }
    val cornerRadius: Flow<Int> = prefs.map { it[PreferencesKeys.CORNER_RADIUS] ?: 24 }
    val accentIntensity: Flow<Float> = prefs.map { it[PreferencesKeys.ACCENT_INTENSITY] ?: 1.0f }
    val densityScale: Flow<Float> = prefs.map { it[PreferencesKeys.DENSITY_SCALE] ?: 1.0f }
    val lastExportedAt: Flow<Long> = prefs.map { it[PreferencesKeys.LAST_EXPORTED_AT] ?: 0L }

    val hapticsEnabled: Flow<Boolean> = prefs.map { it[PreferencesKeys.HAPTICS_ENABLED] ?: true }
    val focusDailyGoal: Flow<Int> = prefs.map { it[PreferencesKeys.FOCUS_DAILY_GOAL] ?: 60 }

    val sectionBackgrounds: Flow<Map<String, String>> = prefs.map { preferences ->
        runCatching {
            json.decodeFromString<Map<String, String>>(preferences[PreferencesKeys.SECTION_BACKGROUNDS] ?: "{}")
        }.getOrDefault(emptyMap())
    }

    val sanctuaryName: Flow<String> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.SANCTUARY_NAME] ?: ""
        }

    val focusAmbience: Flow<String> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.FOCUS_AMBIENCE] ?: "none"
        }

    val focusDurationMinutes: Flow<Int> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.FOCUS_DURATION_MINUTES] ?: 25
        }

    val focusPresets: Flow<List<com.rollcall.app.model.FocusPreset>> = prefs
        .map { preferences ->
            val raw = preferences[PreferencesKeys.FOCUS_PRESETS] ?: "[]"
            runCatching {
                json.decodeFromString(ListSerializer(com.rollcall.app.model.FocusPreset.serializer()), raw)
            }.getOrDefault(emptyList())
        }

    val reducedMotion: Flow<Boolean> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.REDUCED_MOTION] ?: false
        }

    val taskViewMode: Flow<String> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.TASK_VIEW_MODE] ?: "Active"
        }

    val taskSortMode: Flow<String> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.TASK_SORT_MODE] ?: "DueDate"
        }

    val taskDensity: Flow<String> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.TASK_DENSITY] ?: "Balanced"
        }

    val homeCompactMode: Flow<Boolean> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.HOME_COMPACT_MODE] ?: false
        }

    val homeSummaryOrder: Flow<String> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.HOME_SUMMARY_ORDER] ?: "Balanced"
        }

    val defaultOpeningScreen: Flow<String> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.DEFAULT_OPENING_SCREEN] ?: "home"
        }

    val ritualsShowCompleted: Flow<Boolean> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.RITUALS_SHOW_COMPLETED] ?: true
        }

    val ritualsDensity: Flow<String> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.RITUALS_DENSITY] ?: "Balanced"
        }

    val calendarCompactLegend: Flow<Boolean> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.CALENDAR_COMPACT_LEGEND] ?: false
        }

    val calendarCompactMonth: Flow<Boolean> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.CALENDAR_COMPACT_MONTH] ?: false
        }

    val sanctuaryCompactLogs: Flow<Boolean> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.SANCTUARY_COMPACT_LOGS] ?: false
        }

    val sanctuarySectionOrder: Flow<String> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.SANCTUARY_SECTION_ORDER] ?: "Subjects first"
        }

    val focusShowAssets: Flow<Boolean> = prefs
        .map { preferences ->
            preferences[PreferencesKeys.FOCUS_SHOW_ASSETS] ?: true
        }

    val pomodoroEnabled: Flow<Boolean> = prefs.map { it[PreferencesKeys.POMODORO_ENABLED] ?: false }
    val pomodoroWorkMinutes: Flow<Int> = prefs.map { it[PreferencesKeys.POMODORO_WORK_MINUTES] ?: 25 }
    val pomodoroBreakMinutes: Flow<Int> = prefs.map { it[PreferencesKeys.POMODORO_BREAK_MINUTES] ?: 5 }
    val pomodoroLongBreakMinutes: Flow<Int> = prefs.map { it[PreferencesKeys.POMODORO_LONG_BREAK_MINUTES] ?: 15 }
    val pomodoroCycles: Flow<Int> = prefs.map { it[PreferencesKeys.POMODORO_CYCLES] ?: 4 }
    val focusStrictMode: Flow<Boolean> = prefs.map { it[PreferencesKeys.FOCUS_STRICT_MODE] ?: false }
    val backupFrequency: Flow<String> = prefs.map { it[PreferencesKeys.BACKUP_FREQUENCY] ?: "off" }
    val lastAutoBackupAt: Flow<Long> = prefs.map { it[PreferencesKeys.LAST_AUTO_BACKUP_AT] ?: 0L }
    val backupPassphraseEnc: Flow<String> = prefs.map { it[PreferencesKeys.BACKUP_PASSPHRASE_ENC] ?: "" }

    val attendanceLocations: Flow<List<com.rollcall.app.model.AttendanceLocation>> = prefs.map { preferences ->
        val raw = preferences[PreferencesKeys.ATTENDANCE_LOCATIONS] ?: "[]"
        runCatching {
            json.decodeFromString(ListSerializer(com.rollcall.app.model.AttendanceLocation.serializer()), raw)
        }.getOrDefault(emptyList())
    }
    val autoMarkEnabled: Flow<Boolean> = prefs.map { it[PreferencesKeys.AUTO_MARK_ENABLED] ?: false }
    val autoMarkBackground: Flow<Boolean> = prefs.map { it[PreferencesKeys.AUTO_MARK_BACKGROUND] ?: false }
    val attendanceGraceMinutes: Flow<Int> = prefs.map { it[PreferencesKeys.ATTENDANCE_GRACE_MINUTES] ?: 10 }
    val locationPerSubject: Flow<Boolean> = prefs.map { it[PreferencesKeys.LOCATION_PER_SUBJECT] ?: false }
    val restorePromptDismissed: Flow<Boolean> = prefs.map { it[PreferencesKeys.RESTORE_PROMPT_DISMISSED] ?: false }

    suspend fun setOnboardingShown() {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.SHOULD_SHOW_ONBOARDING] = false
        }
    }

    suspend fun setSelectedTheme(theme: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.SELECTED_THEME] = theme
        }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.THEME_MODE] = mode
        }
    }

    suspend fun setCustomTheme(json: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.CUSTOM_THEME] = json
        }
    }

    suspend fun setFontScale(scale: Float) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.FONT_SCALE] = scale.coerceIn(0.8f, 1.4f)
        }
    }

    suspend fun setReminderLeadMinutes(minutes: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.REMINDER_LEAD_MINUTES] = minutes.coerceIn(0, 120)
        }
    }

    suspend fun setWeekStartMonday(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.WEEK_START_MONDAY] = enabled
        }
    }

    suspend fun setQuietHours(startHour: Int, endHour: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.QUIET_START_HOUR] = startHour
            preferences[PreferencesKeys.QUIET_END_HOUR] = endHour
        }
    }

    suspend fun setCornerRadius(dp: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.CORNER_RADIUS] = dp.coerceIn(0, 40)
        }
    }

    suspend fun setAccentIntensity(value: Float) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.ACCENT_INTENSITY] = value.coerceIn(0.4f, 1.4f)
        }
    }

    suspend fun setDensityScale(value: Float) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.DENSITY_SCALE] = value.coerceIn(0.7f, 1.3f)
        }
    }

    suspend fun setLastExportedAt(timestamp: Long) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.LAST_EXPORTED_AT] = timestamp
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setFocusDailyGoal(minutes: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.FOCUS_DAILY_GOAL] = minutes.coerceIn(15, 480)
        }
    }

    suspend fun setSectionBackground(section: String, uri: String?) {
        context.dataStore.edit { preferences ->
            val current = runCatching {
                json.decodeFromString<Map<String, String>>(preferences[PreferencesKeys.SECTION_BACKGROUNDS] ?: "{}")
            }.getOrDefault(emptyMap()).toMutableMap()
            if (uri.isNullOrBlank()) current.remove(section) else current[section] = uri
            preferences[PreferencesKeys.SECTION_BACKGROUNDS] = json.encodeToString(current)
        }
    }

    suspend fun setSanctuaryName(name: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.SANCTUARY_NAME] = name.trim()
        }
    }

    suspend fun setFocusAmbience(value: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.FOCUS_AMBIENCE] = value
        }
    }

    suspend fun setFocusDurationMinutes(minutes: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.FOCUS_DURATION_MINUTES] = minutes.coerceIn(5, 180)
        }
    }

    suspend fun setReducedMotion(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.REDUCED_MOTION] = enabled
        }
    }

    suspend fun setTaskViewMode(mode: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.TASK_VIEW_MODE] = mode
        }
    }

    suspend fun setTaskSortMode(mode: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.TASK_SORT_MODE] = mode
        }
    }

    suspend fun setTaskDensity(density: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.TASK_DENSITY] = density
        }
    }

    suspend fun setHomeCompactMode(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.HOME_COMPACT_MODE] = enabled
        }
    }

    suspend fun setHomeSummaryOrder(order: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.HOME_SUMMARY_ORDER] = order
        }
    }

    suspend fun setDefaultOpeningScreen(routeKey: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.DEFAULT_OPENING_SCREEN] = routeKey
        }
    }

    suspend fun setRitualsShowCompleted(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.RITUALS_SHOW_COMPLETED] = enabled
        }
    }

    suspend fun setRitualsDensity(density: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.RITUALS_DENSITY] = density
        }
    }

    suspend fun setCalendarCompactLegend(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.CALENDAR_COMPACT_LEGEND] = enabled
        }
    }

    suspend fun setCalendarCompactMonth(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.CALENDAR_COMPACT_MONTH] = enabled
        }
    }

    suspend fun setSanctuaryCompactLogs(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.SANCTUARY_COMPACT_LOGS] = enabled
        }
    }

    suspend fun setSanctuarySectionOrder(order: String) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.SANCTUARY_SECTION_ORDER] = order
        }
    }

    suspend fun setFocusShowAssets(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.FOCUS_SHOW_ASSETS] = enabled
        }
    }

    suspend fun setPomodoroEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.POMODORO_ENABLED] = enabled }
    }

    suspend fun setPomodoroWorkMinutes(minutes: Int) {
        context.dataStore.edit { it[PreferencesKeys.POMODORO_WORK_MINUTES] = minutes.coerceIn(5, 90) }
    }

    suspend fun setPomodoroBreakMinutes(minutes: Int) {
        context.dataStore.edit { it[PreferencesKeys.POMODORO_BREAK_MINUTES] = minutes.coerceIn(1, 30) }
    }

    suspend fun setPomodoroLongBreakMinutes(minutes: Int) {
        context.dataStore.edit { it[PreferencesKeys.POMODORO_LONG_BREAK_MINUTES] = minutes.coerceIn(5, 45) }
    }

    suspend fun setPomodoroCycles(cycles: Int) {
        context.dataStore.edit { it[PreferencesKeys.POMODORO_CYCLES] = cycles.coerceIn(2, 8) }
    }

    suspend fun setFocusStrictMode(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.FOCUS_STRICT_MODE] = enabled }
    }

    suspend fun setBackupFrequency(value: String) {
        context.dataStore.edit { it[PreferencesKeys.BACKUP_FREQUENCY] = value }
    }

    suspend fun setLastAutoBackupAt(timestamp: Long) {
        context.dataStore.edit { it[PreferencesKeys.LAST_AUTO_BACKUP_AT] = timestamp }
    }

    suspend fun setBackupPassphraseEnc(sealed: String) {
        context.dataStore.edit { it[PreferencesKeys.BACKUP_PASSPHRASE_ENC] = sealed }
    }

    suspend fun saveAttendanceLocations(locations: List<com.rollcall.app.model.AttendanceLocation>) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.ATTENDANCE_LOCATIONS] = json.encodeToString(
                ListSerializer(com.rollcall.app.model.AttendanceLocation.serializer()),
                locations
            )
        }
    }

    suspend fun setAutoMarkEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.AUTO_MARK_ENABLED] = enabled }
    }

    suspend fun setAutoMarkBackground(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.AUTO_MARK_BACKGROUND] = enabled }
    }

    suspend fun setAttendanceGraceMinutes(minutes: Int) {
        context.dataStore.edit { it[PreferencesKeys.ATTENDANCE_GRACE_MINUTES] = minutes.coerceIn(0, 60) }
    }

    suspend fun setLocationPerSubject(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.LOCATION_PER_SUBJECT] = enabled }
    }

    suspend fun setRestorePromptDismissed(dismissed: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.RESTORE_PROMPT_DISMISSED] = dismissed }
    }

    /**
     * Snapshot of every stored preference as type-tagged strings ("b:"/"i:"/"f:"/"l:"/"s:"),
     * so a full backup can restore the exact look & behaviour on a new install.
     */
    suspend fun exportPreferences(): Map<String, String> {
        val snapshot = context.dataStore.data.first()
        return snapshot.asMap().mapNotNull { (key, value) ->
            val encoded = when (value) {
                is Boolean -> "b:$value"
                is Int -> "i:$value"
                is Float -> "f:$value"
                is Long -> "l:$value"
                is String -> "s:$value"
                else -> return@mapNotNull null
            }
            key.name to encoded
        }.toMap()
    }

    suspend fun importPreferences(values: Map<String, String>) {
        if (values.isEmpty()) return
        context.dataStore.edit { prefs ->
            values.forEach { (name, encoded) ->
                val type = encoded.substringBefore(':', "")
                val raw = encoded.substringAfter(':', "")
                when (type) {
                    "b" -> prefs[booleanPreferencesKey(name)] = raw.toBoolean()
                    "i" -> raw.toIntOrNull()?.let { prefs[intPreferencesKey(name)] = it }
                    "f" -> raw.toFloatOrNull()?.let { prefs[floatPreferencesKey(name)] = it }
                    "l" -> raw.toLongOrNull()?.let { prefs[longPreferencesKey(name)] = it }
                    "s" -> prefs[stringPreferencesKey(name)] = raw
                }
            }
        }
    }

    suspend fun saveFocusPresets(presets: List<com.rollcall.app.model.FocusPreset>) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.FOCUS_PRESETS] = json.encodeToString(
                ListSerializer(com.rollcall.app.model.FocusPreset.serializer()),
                presets.take(10)
            )
        }
    }
}
