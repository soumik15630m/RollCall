package com.rollcall.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollcall.app.ui.theme.LocalReducedMotion
import com.rollcall.app.ui.theme.Oatmeal
import com.rollcall.app.ui.theme.Sage
import com.rollcall.app.ui.theme.Sand
import com.rollcall.app.ui.theme.Terracotta
import com.rollcall.app.ui.theme.colors
import com.rollcall.app.ui.util.SanctuaryHaptics
import com.rollcall.app.viewmodel.AttendanceViewModel
import kotlin.random.Random

/**
 * App-wide host for one-shot milestone celebrations. Collects [AttendanceViewModel.celebration]
 * and shows a brief confetti burst plus a message banner. Honours reduced-motion by dropping the
 * confetti and only showing the banner.
 */
@Composable
fun CelebrationHost(viewModel: AttendanceViewModel) {
    var message by remember { mutableStateOf<String?>(null) }
    var burstKey by remember { mutableStateOf(0) }
    val haptic = LocalHapticFeedback.current
    val reducedMotion = LocalReducedMotion.current

    LaunchedEffect(Unit) {
        viewModel.celebration.collect { msg ->
            message = msg
            burstKey++
            SanctuaryHaptics.success(haptic)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    LaunchedEffect(burstKey) {
        if (burstKey > 0) {
            kotlinx.coroutines.delay(2600)
            message = null
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (!reducedMotion && message != null) {
            Confetti(key = burstKey)
        }
        AnimatedVisibility(
            visible = message != null,
            enter = fadeIn() + scaleIn(initialScale = 0.9f),
            exit = fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Sage,
                shadowElevation = 8.dp,
                modifier = Modifier.padding(top = 80.dp)
            ) {
                Text(
                    text = message.orEmpty(),
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                    color = Oatmeal,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private data class Particle(
    val startX: Float,
    val color: Color,
    val size: Float,
    val drift: Float,
    val rotationSpeed: Float
)

@Composable
private fun Confetti(key: Int) {
    val palette = listOf(Sage, Terracotta, Sand, colors.ink)
    val particles = remember(key) {
        List(46) {
            Particle(
                startX = Random.nextFloat(),
                color = palette[Random.nextInt(palette.size)],
                size = 6f + Random.nextFloat() * 8f,
                drift = (Random.nextFloat() - 0.5f) * 0.3f,
                rotationSpeed = (Random.nextFloat() - 0.5f) * 720f
            )
        }
    }
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(2400, easing = LinearEasing))
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val t = progress.value
        particles.forEach { p ->
            val x = (p.startX + p.drift * t) * size.width
            val y = (t * 1.15f) * size.height - 40f
            val alpha = (1f - t).coerceIn(0f, 1f)
            rotate(degrees = p.rotationSpeed * t, pivot = Offset(x, y)) {
                drawRect(
                    color = p.color.copy(alpha = alpha),
                    topLeft = Offset(x, y),
                    size = androidx.compose.ui.geometry.Size(p.size, p.size * 0.6f)
                )
            }
        }
    }
}
