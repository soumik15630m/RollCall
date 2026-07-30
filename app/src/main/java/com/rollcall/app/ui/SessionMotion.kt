package com.rollcall.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.rollcall.app.ui.theme.LocalReducedMotion
import kotlin.math.abs

val LocalSessionSwipeOffset = compositionLocalOf { 0f }

@Composable
fun Modifier.sessionHeroParallax(
    strengthX: Float = 0.08f,
    liftStrength: Float = 0.010f,
    scaleStrength: Float = 0.000025f
): Modifier {
    if (LocalReducedMotion.current) return this

    val offset = LocalSessionSwipeOffset.current
    return this.graphicsLayer {
        val distance = abs(offset)
        translationX = offset * strengthX
        translationY = -distance * liftStrength
        val scale = 1f - (distance * scaleStrength).coerceAtMost(0.012f)
        scaleX = scale
        scaleY = scale
    }
}
