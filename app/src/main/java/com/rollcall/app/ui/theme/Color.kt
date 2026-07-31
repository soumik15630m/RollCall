package com.rollcall.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.rollcall.app.data.DayCellStatus
import com.rollcall.app.data.SubjectDayStatus
import com.rollcall.app.data.Tone

// Calm Utility (Japandi) Palette
val Oatmeal = Color(0xFFF2F0EA)
val Stone = Color(0xFFE5E2D9)
val Charcoal = Color(0xFF1C1C1E)
val CharcoalSoft = Color(0xFF2C2C2E)

val Sage = Color(0xFF889E81)
val SageSoft = Color(0xFFE3E8E1)
val Terracotta = Color(0xFFC28E7E)
val TerracottaSoft = Color(0xFFF4E9E5)
val Slate = Color(0xFF747B88)
val SlateSoft = Color(0xFFE8E9EB)
val Sand = Color(0xFFD2B48C)
val SandSoft = Color(0xFFF5F0E6)

val GoldLeaf = androidx.compose.ui.graphics.Brush.linearGradient(
    colors = listOf(Color(0xFFD4AF37), Color(0xFFF9E272), Color(0xFFD4AF37))
)

val DarkBackdrop = Brush.verticalGradient(
    colors = listOf(
        Color(0xFF101012),
        Color(0xFF17171A),
        Color(0xFF202024)
    )
)

// Functional Aliases (will be used by the theme)
// Dim/faint alphas raised for WCAG AA legibility of secondary text (was 0.6 / 0.32).
val Ink = Color(0xFF2D2D2D)
val InkDim = Color(0xFF2D2D2D).copy(alpha = 0.72f)
val InkFaint = Color(0xFF2D2D2D).copy(alpha = 0.55f)

// Dark Mode Variants
val InkDark = Color(0xFFECE7DC)
val InkDimDark = Color(0xFFECE7DC).copy(alpha = 0.72f)
val InkFaintDark = Color(0xFFECE7DC).copy(alpha = 0.55f)

/**
 * Theme-aware semantic tokens. These replace the ~200 hand-written
 * `if (isSystemInDarkTheme()) FooDark else Foo` branches scattered across the UI with a
 * single source of truth resolved once by [RollCallTheme]. The values are identical to the
 * old branches, so this is a pure refactor with no visual change.
 */
@Immutable
data class RollCallColors(
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val ink: Color,
    val inkDim: Color,
    val inkFaint: Color,
    val accent: Color,     // primary brand (default Sage)
    val secondary: Color,  // default Terracotta
    val tertiary: Color,   // default Slate
    val warn: Color,       // default Sand
    val onAccent: Color,   // text/icon drawn on top of `accent`
    // Semantic attendance colours — kept green/red/grey by default, customizable in a custom theme.
    val present: Color,
    val absent: Color,
    val void: Color,
    val isDark: Boolean
)

val LightRollCallColors = RollCallColors(
    background = Oatmeal, surface = Stone, surfaceMuted = Stone,
    ink = Ink, inkDim = InkDim, inkFaint = InkFaint,
    accent = Sage, secondary = Terracotta, tertiary = Slate, warn = Sand,
    onAccent = Oatmeal, present = Sage, absent = Terracotta, void = Slate, isDark = false
)
val DarkRollCallColors = RollCallColors(
    background = Charcoal, surface = CharcoalSoft, surfaceMuted = CharcoalSoft,
    ink = InkDark, inkDim = InkDimDark, inkFaint = InkFaintDark,
    accent = Sage, secondary = Terracotta, tertiary = Slate, warn = Sand,
    onAccent = Charcoal, present = Sage, absent = Terracotta, void = Slate, isDark = true
)

val LocalRollCallColors = staticCompositionLocalOf { LightRollCallColors }

/** User-adjustable corner radius for the app's cards (BentoCard). */
val LocalCornerRadius = staticCompositionLocalOf { 24.dp }

/** User-adjustable content-density multiplier for card padding (Compact..Comfortable). */
val LocalDensityScale = staticCompositionLocalOf { 1.0f }

/** Convenience accessor: `colors.ink`, `colors.inkFaint`, … inside any composable. */
val colors: RollCallColors
    @Composable @ReadOnlyComposable
    get() = LocalRollCallColors.current

fun Tone.toColor(): Color = when (this) {
    Tone.PRESENT -> Sage
    Tone.WARN -> Sand
    Tone.ABSENT -> Terracotta
    Tone.NEUTRAL -> Slate
}

fun DayCellStatus.fillColor(isDark: Boolean): Color = when (this) {
    DayCellStatus.PRESENT -> if (isDark) Sage.copy(alpha = 0.2f) else SageSoft
    DayCellStatus.ABSENT -> if (isDark) Terracotta.copy(alpha = 0.2f) else TerracottaSoft
    DayCellStatus.VOID -> if (isDark) Slate.copy(alpha = 0.2f) else SlateSoft
    DayCellStatus.MIXED -> if (isDark) Sand.copy(alpha = 0.2f) else SandSoft
    else -> Color.Transparent
}

fun DayCellStatus.textColor(): Color = when (this) {
    DayCellStatus.PRESENT -> Sage
    DayCellStatus.ABSENT -> Terracotta
    DayCellStatus.VOID -> Slate
    DayCellStatus.MIXED -> Sand
    DayCellStatus.HOLIDAY -> Sand
    DayCellStatus.PENDING -> Slate
    DayCellStatus.BLANK -> Slate
}

fun SubjectDayStatus.fillColor(isDark: Boolean): Color = when (this) {
    SubjectDayStatus.PRESENT -> if (isDark) Sage.copy(alpha = 0.2f) else SageSoft
    SubjectDayStatus.ABSENT -> if (isDark) Terracotta.copy(alpha = 0.2f) else TerracottaSoft
    SubjectDayStatus.VOID -> if (isDark) Slate.copy(alpha = 0.2f) else SlateSoft
    else -> Color.Transparent
}

fun SubjectDayStatus.textColor(): Color = when (this) {
    SubjectDayStatus.PRESENT -> Sage
    SubjectDayStatus.ABSENT -> Terracotta
    SubjectDayStatus.VOID -> Slate
    SubjectDayStatus.HOLIDAY -> Sand
    SubjectDayStatus.PENDING -> Slate
    SubjectDayStatus.NOT_SCHEDULED -> Slate
}

// ---- Theme-aware overloads (use the active palette's status colours) ----

private fun softFill(c: Color, isDark: Boolean) = c.copy(alpha = if (isDark) 0.22f else 0.18f)

fun Tone.toColor(colors: RollCallColors): Color = when (this) {
    Tone.PRESENT -> colors.present
    Tone.WARN -> colors.warn
    Tone.ABSENT -> colors.absent
    Tone.NEUTRAL -> colors.tertiary
}

fun DayCellStatus.fillColor(colors: RollCallColors): Color = when (this) {
    DayCellStatus.PRESENT -> softFill(colors.present, colors.isDark)
    DayCellStatus.ABSENT -> softFill(colors.absent, colors.isDark)
    DayCellStatus.VOID -> softFill(colors.void, colors.isDark)
    DayCellStatus.MIXED -> softFill(colors.warn, colors.isDark)
    else -> Color.Transparent
}

fun DayCellStatus.textColor(colors: RollCallColors): Color = when (this) {
    DayCellStatus.PRESENT -> colors.present
    DayCellStatus.ABSENT -> colors.absent
    DayCellStatus.VOID -> colors.void
    DayCellStatus.MIXED -> colors.warn
    DayCellStatus.HOLIDAY -> colors.warn
    DayCellStatus.PENDING -> colors.tertiary
    DayCellStatus.BLANK -> colors.tertiary
}

fun SubjectDayStatus.fillColor(colors: RollCallColors): Color = when (this) {
    SubjectDayStatus.PRESENT -> softFill(colors.present, colors.isDark)
    SubjectDayStatus.ABSENT -> softFill(colors.absent, colors.isDark)
    SubjectDayStatus.VOID -> softFill(colors.void, colors.isDark)
    else -> Color.Transparent
}

fun SubjectDayStatus.textColor(colors: RollCallColors): Color = when (this) {
    SubjectDayStatus.PRESENT -> colors.present
    SubjectDayStatus.ABSENT -> colors.absent
    SubjectDayStatus.VOID -> colors.void
    SubjectDayStatus.HOLIDAY -> colors.warn
    SubjectDayStatus.PENDING -> colors.tertiary
    SubjectDayStatus.NOT_SCHEDULED -> colors.tertiary
}
