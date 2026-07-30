package com.rollcall.app.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.rollcall.app.ui.theme.LocalReducedMotion

@Composable
fun GoldenHaze() {
    if (LocalReducedMotion.current) return
    val infiniteTransition = rememberInfiniteTransition(label = "golden_haze")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.02f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "haze_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                // Ensure GPU acceleration
                this.renderEffect = null
            }
            .drawWithCache {
                val brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFD700),
                        Color.Transparent
                    )
                )
                onDrawBehind {
                    drawRect(
                        brush = brush,
                        alpha = alpha
                    )
                }
            }
    )
}
