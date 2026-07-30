package com.rollcall.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily

val DisplayFont = FontFamily.Serif
val BodyFont = FontFamily.SansSerif
val MonoFont = FontFamily.Monospace

private val LightColorScheme = lightColorScheme(
    primary = Sage,
    onPrimary = Oatmeal,
    background = Oatmeal,
    onBackground = Ink,
    surface = Stone,
    onSurface = Ink,
    secondary = Terracotta,
    tertiary = Slate
)

private val DarkColorScheme = darkColorScheme(
    primary = Sage,
    onPrimary = Charcoal,
    background = Charcoal,
    onBackground = InkDark,
    surface = CharcoalSoft,
    onSurface = InkDark,
    secondary = Terracotta,
    tertiary = Slate
)

@Composable
fun RollCallTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    CompositionLocalProvider(
        LocalRollCallColors provides if (darkTheme) DarkRollCallColors else LightRollCallColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
