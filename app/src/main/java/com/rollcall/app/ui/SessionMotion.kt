package com.rollcall.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.rollcall.app.ui.theme.LocalReducedMotion
import kotlin.math.abs

// Holds a State (not a raw Float) so the live swipe value is read in the draw phase
// only. Providing a stable State object means changing the offset each frame no longer
// re-provides the CompositionLocal — so consumers redraw instead of recomposing.
val LocalSessionSwipeOffset = compositionLocalOf<State<Float>> { mutableFloatStateOf(0f) }

@Composable
fun Modifier.sessionHeroParallax(
    strengthX: Float = 0.08f,
    liftStrength: Float = 0.010f,
    scaleStrength: Float = 0.000025f
): Modifier {
    if (LocalReducedMotion.current) return this

    val offsetState = LocalSessionSwipeOffset.current
    return this.graphicsLayer {
        val offset = offsetState.value // draw-phase read → no per-frame recomposition
        val distance = abs(offset)
        translationX = offset * strengthX
        translationY = -distance * liftStrength
        val scale = 1f - (distance * scaleStrength).coerceAtMost(0.012f)
        scaleX = scale
        scaleY = scale
    }
}
