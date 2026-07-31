package com.rollcall.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import com.rollcall.app.data.preferences.UserPreferencesRepository

val DisplayFont = FontFamily.Serif
val BodyFont = FontFamily.SansSerif
val MonoFont = FontFamily.Monospace

@Composable
fun RollCallTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    // Reads the same DataStore the settings screen writes, so theme changes apply live.
    // (context.dataStore is a process singleton, so this shares state with the injected repo.)
    val prefs = remember { UserPreferencesRepository(context) }
    val selectedTheme by prefs.selectedTheme.collectAsState(initial = "japandi")
    val themeMode by prefs.themeMode.collectAsState(initial = THEME_MODE_SYSTEM)
    val customJson by prefs.customTheme.collectAsState(initial = "")
    val systemDark = isSystemInDarkTheme()

    val rc = remember(selectedTheme, themeMode, customJson, systemDark) {
        resolveThemeColors(selectedTheme, themeMode, customJson, systemDark)
    }

    CompositionLocalProvider(LocalRollCallColors provides rc) {
        MaterialTheme(
            colorScheme = rc.toColorScheme(),
            content = content
        )
    }
}
