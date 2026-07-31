package com.rollcall.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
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
    val fontScale by prefs.fontScale.collectAsState(initial = 1.0f)
    val cornerRadius by prefs.cornerRadius.collectAsState(initial = 24)
    val accentIntensity by prefs.accentIntensity.collectAsState(initial = 1.0f)
    val densityScale by prefs.densityScale.collectAsState(initial = 1.0f)
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode) {
        THEME_MODE_LIGHT -> false
        THEME_MODE_DARK -> true
        else -> systemDark
    }
    val useDynamic = selectedTheme == THEME_DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    // Material You path: derive tokens + colorScheme from the wallpaper.
    val dynamicScheme: ColorScheme? = if (useDynamic) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else null

    val rc = remember(selectedTheme, themeMode, customJson, systemDark, accentIntensity, dynamicScheme) {
        val base = dynamicScheme?.let { rollCallColorsFromScheme(it, dark) }
            ?: resolveThemeColors(selectedTheme, themeMode, customJson, systemDark)
        if (accentIntensity == 1.0f) base else base.copy(accent = adjustSaturation(base.accent, accentIntensity))
    }
    val colorScheme = dynamicScheme?.copy(primary = rc.accent) ?: rc.toColorScheme()

    // Apply the user's font-scale multiplier on top of the system setting, app-wide.
    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, fontScale) {
        Density(baseDensity.density, baseDensity.fontScale * fontScale)
    }

    CompositionLocalProvider(
        LocalRollCallColors provides rc,
        LocalCornerRadius provides cornerRadius.dp,
        LocalDensityScale provides densityScale,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
