package com.rollcall.app.ui.theme

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.State

object CalmMotion {
    const val TinyDurationMs = 90
    const val QuickDurationMs = 140
    const val StandardDurationMs = 180
    const val RelaxedDurationMs = 240
    const val SlowDurationMs = 320

    val EaseCrisp = FastOutSlowInEasing
    val EaseSoft = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EaseLinear = LinearEasing

    val PressSpring: SpringSpec<Float> = spring(
        stiffness = Spring.StiffnessLow,
        dampingRatio = Spring.DampingRatioNoBouncy
    )

    val GentleSpring: SpringSpec<Float> = spring(
        stiffness = Spring.StiffnessLow,
        dampingRatio = Spring.DampingRatioMediumBouncy
    )

    val SoftSpring: SpringSpec<Float> = spring(
        stiffness = Spring.StiffnessVeryLow,
        dampingRatio = Spring.DampingRatioMediumBouncy
    )

    fun quickTween(): TweenSpec<Float> = tween(durationMillis = QuickDurationMs, easing = EaseCrisp)
    fun standardTween(): TweenSpec<Float> = tween(durationMillis = StandardDurationMs, easing = EaseCrisp)
    fun relaxedTween(): TweenSpec<Float> = tween(durationMillis = RelaxedDurationMs, easing = EaseSoft)
    fun slowTween(): TweenSpec<Float> = tween(durationMillis = SlowDurationMs, easing = EaseSoft)

    @Composable
    fun pressScale(pressed: Boolean, label: String = "press_scale"): State<Float> {
        return animateFloatAsState(
            targetValue = if (pressed) 0.992f else 1f,
            animationSpec = PressSpring,
            label = label
        )
    }
}

val LocalReducedMotion = compositionLocalOf { false }
