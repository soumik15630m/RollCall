package com.rollcall.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Scales the saturation of a colour (accent intensity). factor 1.0 = unchanged. */
fun adjustSaturation(color: Color, factor: Float): Color {
    if (factor == 1.0f) return color
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    hsv[1] = (hsv[1] * factor).coerceIn(0f, 1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

const val THEME_MODE_SYSTEM = "system"
const val THEME_MODE_LIGHT = "light"
const val THEME_MODE_DARK = "dark"

const val THEME_CUSTOM = "custom"
const val THEME_DYNAMIC = "dynamic" // Material You (wallpaper-derived, Android 12+)

data class ThemePreset(val key: String, val label: String)

/** Built-in palettes. "custom" is handled separately via [CustomThemeSpec]. */
val THEME_PRESETS = listOf(
    ThemePreset("japandi", "Japandi"),
    ThemePreset("nightfall", "Nightfall"),
    ThemePreset("sepia", "Sepia"),
    ThemePreset("mono", "Mono")
)

private fun onColorFor(color: Color): Color =
    if (color.luminance() > 0.5f) Color(0xFF1C1C1E) else Color(0xFFF2F0EA)

/** Preset accents layered on the calm Japandi neutrals (which read well in both modes). */
fun presetColors(key: String, dark: Boolean): RollCallColors {
    val base = if (dark) DarkRollCallColors else LightRollCallColors
    return when (key) {
        "nightfall" -> base.copy(
            accent = Color(0xFF7C89C9), secondary = Color(0xFFC97C93),
            tertiary = Color(0xFF6E8B9E), warn = Color(0xFFC9A96A),
            onAccent = onColorFor(Color(0xFF7C89C9))
        )
        "sepia" -> base.copy(
            accent = Color(0xFFB08968), secondary = Color(0xFFA9744F),
            tertiary = Color(0xFF8A7E6B), warn = Color(0xFFC9A227),
            onAccent = onColorFor(Color(0xFFB08968))
        )
        "mono" -> base.copy(
            accent = Color(0xFF808080), secondary = Color(0xFF9A9A9A),
            tertiary = Color(0xFF6A6A6A), warn = Color(0xFF8A8A8A),
            onAccent = onColorFor(Color(0xFF808080))
        )
        else -> base // japandi (default)
    }
}

/** A fully user-defined palette, stored as ARGB ints in DataStore. */
@Serializable
data class CustomThemeSpec(
    val background: Int = 0xFFF2F0EA.toInt(),
    val surface: Int = 0xFFE5E2D9.toInt(),
    val ink: Int = 0xFF2D2D2D.toInt(),
    val accent: Int = 0xFF889E81.toInt(),
    val secondary: Int = 0xFFC28E7E.toInt(),
    val tertiary: Int = 0xFF747B88.toInt(),
    val warn: Int = 0xFFD2B48C.toInt(),
    // Attendance status colours default to the semantic green/red/grey.
    val present: Int = 0xFF889E81.toInt(),
    val absent: Int = 0xFFC28E7E.toInt(),
    val void: Int = 0xFF747B88.toInt()
) {
    fun toColors(): RollCallColors {
        val bg = Color(background)
        val surf = Color(surface)
        val inkC = Color(ink)
        val acc = Color(accent)
        return RollCallColors(
            background = bg,
            surface = surf,
            surfaceMuted = surf,
            ink = inkC,
            inkDim = inkC.copy(alpha = 0.72f),
            inkFaint = inkC.copy(alpha = 0.55f),
            accent = acc,
            secondary = Color(secondary),
            tertiary = Color(tertiary),
            warn = Color(warn),
            onAccent = onColorFor(acc),
            present = Color(present),
            absent = Color(absent),
            void = Color(void),
            isDark = bg.luminance() < 0.5f
        )
    }
}

private val themeJson = Json { ignoreUnknownKeys = true }

fun parseCustomTheme(raw: String): CustomThemeSpec =
    runCatching { themeJson.decodeFromString<CustomThemeSpec>(raw) }.getOrDefault(CustomThemeSpec())

fun encodeCustomTheme(spec: CustomThemeSpec): String =
    themeJson.encodeToString(CustomThemeSpec.serializer(), spec)

/** Resolves the active palette from the persisted theme prefs. */
fun resolveThemeColors(
    selectedTheme: String,
    themeMode: String,
    customJson: String,
    systemDark: Boolean
): RollCallColors {
    if (selectedTheme == THEME_CUSTOM) return parseCustomTheme(customJson).toColors()
    val dark = when (themeMode) {
        THEME_MODE_LIGHT -> false
        THEME_MODE_DARK -> true
        else -> systemDark
    }
    return presetColors(selectedTheme, dark)
}

/** Derives the token palette from a (Material You / dynamic) ColorScheme. Status colours
 *  stay semantic so present/absent never get lost in the wallpaper accent. */
fun rollCallColorsFromScheme(scheme: ColorScheme, dark: Boolean): RollCallColors {
    val inkC = scheme.onBackground
    return RollCallColors(
        background = scheme.background,
        surface = scheme.surface,
        surfaceMuted = scheme.surfaceVariant,
        ink = inkC,
        inkDim = inkC.copy(alpha = 0.72f),
        inkFaint = inkC.copy(alpha = 0.55f),
        accent = scheme.primary,
        secondary = scheme.secondary,
        tertiary = scheme.tertiary,
        warn = Sand,
        onAccent = scheme.onPrimary,
        present = Sage,
        absent = Terracotta,
        void = Slate,
        isDark = dark
    )
}

/** Bridges the token palette into the Material3 ColorScheme used by m3 components. */
fun RollCallColors.toColorScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        secondary = secondary,
        tertiary = tertiary,
        background = background,
        onBackground = ink,
        surface = surface,
        onSurface = ink
    )
}
