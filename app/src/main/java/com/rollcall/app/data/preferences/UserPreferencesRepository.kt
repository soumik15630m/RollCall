package com.rollcall.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.IOException

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "user_preferences")

class UserPreferencesRepository(private val context: Context) {

    private object PreferencesKeys {
        val SHOULD_SHOW_ONBOARDING = booleanPreferencesKey("should_show_onboarding")
        val SELECTED_THEME = androidx.datastore.preferences.core.stringPreferencesKey("selected_theme")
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
    }

    private val json = Json { ignoreUnknownKeys = true }

    val shouldShowOnboarding: Flow<Boolean> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[PreferencesKeys.SHOULD_SHOW_ONBOARDING] ?: true
        }

    val preferencesLoaded: Flow<Boolean> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { true }

    val selectedTheme: Flow<String> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.SELECTED_THEME] ?: "default"
        }

    val sanctuaryName: Flow<String> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.SANCTUARY_NAME] ?: ""
        }

    val focusAmbience: Flow<String> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.FOCUS_AMBIENCE] ?: "none"
        }

    val focusDurationMinutes: Flow<Int> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.FOCUS_DURATION_MINUTES] ?: 25
        }

    val focusPresets: Flow<List<com.rollcall.app.model.FocusPreset>> = context.dataStore.data
        .map { preferences ->
            val raw = preferences[PreferencesKeys.FOCUS_PRESETS] ?: "[]"
            runCatching {
                json.decodeFromString(ListSerializer(com.rollcall.app.model.FocusPreset.serializer()), raw)
            }.getOrDefault(emptyList())
        }

    val reducedMotion: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.REDUCED_MOTION] ?: false
        }

    val taskViewMode: Flow<String> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.TASK_VIEW_MODE] ?: "Active"
        }

    val taskSortMode: Flow<String> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.TASK_SORT_MODE] ?: "DueDate"
        }

    val taskDensity: Flow<String> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.TASK_DENSITY] ?: "Balanced"
        }

    val homeCompactMode: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.HOME_COMPACT_MODE] ?: false
        }

    val homeSummaryOrder: Flow<String> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.HOME_SUMMARY_ORDER] ?: "Balanced"
        }

    val defaultOpeningScreen: Flow<String> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.DEFAULT_OPENING_SCREEN] ?: "home"
        }

    val ritualsShowCompleted: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.RITUALS_SHOW_COMPLETED] ?: true
        }

    val ritualsDensity: Flow<String> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.RITUALS_DENSITY] ?: "Balanced"
        }

    val calendarCompactLegend: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.CALENDAR_COMPACT_LEGEND] ?: false
        }

    val calendarCompactMonth: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.CALENDAR_COMPACT_MONTH] ?: false
        }

    val sanctuaryCompactLogs: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.SANCTUARY_COMPACT_LOGS] ?: false
        }

    val sanctuarySectionOrder: Flow<String> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.SANCTUARY_SECTION_ORDER] ?: "Subjects first"
        }

    val focusShowAssets: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[PreferencesKeys.FOCUS_SHOW_ASSETS] ?: true
        }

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

    suspend fun saveFocusPresets(presets: List<com.rollcall.app.model.FocusPreset>) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.FOCUS_PRESETS] = json.encodeToString(
                ListSerializer(com.rollcall.app.model.FocusPreset.serializer()),
                presets.take(10)
            )
        }
    }
}
