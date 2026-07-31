package com.rollcall.app.ui.components

import com.rollcall.app.model.AttendanceStatus

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollcall.app.R
import com.rollcall.app.ui.theme.CalmMotion
import com.rollcall.app.ui.theme.LocalReducedMotion
import com.rollcall.app.ui.theme.*
import com.rollcall.app.ui.util.SanctuaryHaptics

/** Smoothly animates an integer toward [value] for count-up displays (percentages, scores). */
@Composable
fun rememberCountUp(value: Int): Int {
    val animated by animateIntAsState(
        targetValue = value,
        animationSpec = tween(700, easing = CalmMotion.EaseSoft),
        label = "count_up"
    )
    return animated
}

@Composable
fun Modifier.inkStrike(isCompleted: Boolean, color: Color): Modifier {
    val reducedMotion = LocalReducedMotion.current
    if (reducedMotion) {
        return this
    }
    val progress by animateFloatAsState(
        targetValue = if (isCompleted) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessVeryLow),
        label = "ink_strike_progress"
    )

    return this.drawBehind {
        if (progress > 0f) {
            val y = size.height * 0.55f
            drawLine(
                color = color.copy(alpha = 0.3f),
                start = Offset(0f, y),
                end = Offset(size.width * progress, y),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun Modifier.academicShimmer(offsetProvider: () -> Float): Modifier {
    if (LocalReducedMotion.current) return this
    return this.drawWithCache {
        onDrawBehind {
            // Read the animating offset in the draw phase so the shimmer redraws
            // instead of recomposing the whole screen every frame.
            val xOffset = offsetProvider()
            val brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0xFFFFD700).copy(alpha = 0.12f),
                    Color.Transparent
                ),
                start = Offset(xOffset, xOffset),
                end = Offset(xOffset + 300f, xOffset + 300f)
            )
            drawRect(brush = brush)
        }
    }
}

@Composable
fun rememberAcademicShimmerOffset(): State<Float> {
    if (LocalReducedMotion.current) {
        return remember { mutableStateOf(0f) }
    }
    val infiniteTransition = rememberInfiniteTransition(label = "shimmer")
    return infiniteTransition.animateFloat(
        initialValue = -500f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(5000, easing = LinearEasing)
        ),
        label = "xOffset"
    )
}

@Composable
fun ParticleEffect(
    modifier: Modifier = Modifier,
    color: Color = Sage
) {
    if (LocalReducedMotion.current) {
        Spacer(modifier = modifier)
        return
    }
    val infiniteTransition = rememberInfiniteTransition(label = "particles")
    val particles = remember { List(8) { ParticleData() } }

    val time by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing)
        ),
        label = "time"
    )

    Spacer(
        modifier = modifier.drawWithCache {
            onDrawBehind {
                particles.forEach { p ->
                    val progress = (time + p.delay) % 1f
                    // Smoother organic alpha with EaseInOut-like curve
                    val alpha = if (progress < 0.2f) {
                        (progress / 0.2f)
                    } else if (progress > 0.6f) {
                        maxOf(0f, 1f - (progress - 0.6f) / 0.4f)
                    } else 1f

                    val y = size.height - (progress * size.height * 0.9f)
                    val x = p.startX + (Math.sin(progress * Math.PI * 2 + p.phase) * 20f * (1f - progress)).toFloat()
                    val currentSize = p.size * (0.5f + progress * 0.5f)

                    drawCircle(
                        color = color.copy(alpha = alpha * 0.25f),
                        radius = currentSize.dp.toPx(),
                        center = Offset(x, y)
                    )
                }
            }
        }
    )
}

private class ParticleData {
    val startX = (0..300).random().toFloat()
    val size = (1..3).random().toFloat()
    val delay = Math.random().toFloat()
    val phase = Math.random().toFloat() * Math.PI.toFloat() * 2
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SanctuaryHeader(
    title: String,
    subtitle: String,
    overallPct: Int? = null,
    onActionClick: (() -> Unit)? = null,
    onSettingsClick: (() -> Unit)? = null,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val isDark = isSystemInDarkTheme()
    var presented by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { presented = true }
    val headerAlpha by animateFloatAsState(
        targetValue = if (presented) 1f else 0f,
        animationSpec = tween(CalmMotion.StandardDurationMs, easing = CalmMotion.EaseSoft),
        label = "sanctuary_header_alpha"
    )
    val headerOffsetY by animateFloatAsState(
        targetValue = if (presented) 0f else 12f,
        animationSpec = tween(CalmMotion.StandardDurationMs, easing = CalmMotion.EaseSoft),
        label = "sanctuary_header_offset_y"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val withShared = sharedTransitionScope != null && animatedVisibilityScope != null
        val sharedModifier = Modifier.graphicsLayer {
            alpha = headerAlpha
            translationY = headerOffsetY
        }
        if (withShared) {
            with(sharedTransitionScope!!) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .then(sharedModifier)
                ) {
                    Text(
                        text = title,
                        fontFamily = DisplayFont,
                        fontSize = 26.sp,
                        color = colors.ink,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.sharedElement(
                            rememberSharedContentState(key = "main-session-header-title"),
                            animatedVisibilityScope = animatedVisibilityScope!!
                        )
                    )
                    Text(
                        text = subtitle.uppercase(),
                        fontSize = 10.sp,
                        letterSpacing = 1.5.sp,
                        color = colors.inkFaint,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .sharedElement(
                                rememberSharedContentState(key = "main-session-header-subtitle"),
                                animatedVisibilityScope = animatedVisibilityScope
                            ),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(sharedModifier)
            ) {
                Text(
                    text = title,
                    fontFamily = DisplayFont,
                    fontSize = 26.sp,
                    color = colors.ink,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = subtitle.uppercase(),
                    fontSize = 10.sp,
                    letterSpacing = 1.5.sp,
                    color = colors.inkFaint,
                    modifier = Modifier.padding(top = 4.dp),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.graphicsLayer {
                alpha = headerAlpha
                translationY = headerOffsetY * 0.6f
            }
        ) {
            if (overallPct != null) {
                Text(
                    text = "$overallPct%",
                    fontFamily = MonoFont,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }

            if (onActionClick != null) {
                IconButton(onClick = onActionClick) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "Open Calendar",
                        tint = colors.inkDim
                    )
                }
            }

            if (onSettingsClick != null) {
                IconButton(onClick = onSettingsClick) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Open Settings",
                        tint = colors.inkDim
                    )
                }
            }
        }
    }
}

@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    border: androidx.compose.foundation.BorderStroke? = null,
    contentPadding: androidx.compose.ui.unit.Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = LocalReducedMotion.current
    val scaleState = if (reducedMotion) remember { mutableStateOf(1f) } else CalmMotion.pressScale(pressed, label = "bento_press_scale")
    val scale by scaleState
    val shape = RoundedCornerShape(LocalCornerRadius.current)

    val baseModifier = modifier
        .shadow(
            elevation = if (isDark) 0.dp else 2.dp,
            shape = shape,
            clip = false
        )
        .clip(shape)
        .background(MaterialTheme.colorScheme.surface)
        .then(if (border != null) Modifier.border(border, shape) else {
            if (isDark) Modifier.border(1.dp, Color.White.copy(alpha = 0.05f), shape) else Modifier
        })
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }

    val finalModifier = if (onClick != null) {
        baseModifier.clickable(
            interactionSource = interactionSource,
            indication = null
        ) { onClick() }
    } else baseModifier

    Column(
        modifier = finalModifier.padding(contentPadding * LocalDensityScale.current)
    ) {
        content()
    }
}

@Composable
fun PanControl(status: AttendanceStatus?, onSet: (AttendanceStatus) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val isDark = isSystemInDarkTheme()

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceMuted.copy(alpha = 0.5f))
            .padding(4.dp)
            .semantics {
                contentDescription = "Attendance marking: currently ${status?.key ?: "unmarked"}"
                role = Role.RadioButton
                customActions = listOf(
                    CustomAccessibilityAction("Mark as Present") {
                        SanctuaryHaptics.success(haptic)
                        onSet(AttendanceStatus.PRESENT)
                        true
                    },
                    CustomAccessibilityAction("Mark as Absent") {
                        SanctuaryHaptics.cost(haptic)
                        onSet(AttendanceStatus.ABSENT)
                        true
                    },
                    CustomAccessibilityAction("Mark as No Class") {
                        SanctuaryHaptics.neutral(haptic)
                        onSet(AttendanceStatus.NOCLASS)
                        true
                    }
                )
            }
    ) {
        PanSegment("P", status == AttendanceStatus.PRESENT, colors.present) {
            SanctuaryHaptics.success(haptic)
            onSet(AttendanceStatus.PRESENT)
        }
        PanSegment("A", status == AttendanceStatus.ABSENT, colors.absent) {
            SanctuaryHaptics.cost(haptic)
            onSet(AttendanceStatus.ABSENT)
        }
        PanSegment("N", status == AttendanceStatus.NOCLASS, colors.void) {
            SanctuaryHaptics.neutral(haptic)
            onSet(AttendanceStatus.NOCLASS)
        }
    }
}

@Composable
private fun PanSegment(
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val bgColor = if (active) activeColor.copy(alpha = 0.15f) else Color.Transparent
    val contentColor = if (active) activeColor else (colors.inkFaint)

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = contentColor,
            fontFamily = MonoFont,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
        )
    }
}

@Composable
fun GhostButton(text: String, active: Boolean = false, onClick: () -> Unit) {
    val isDark = isSystemInDarkTheme()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = LocalReducedMotion.current
    val scaleState = if (reducedMotion) remember { mutableStateOf(1f) } else CalmMotion.pressScale(pressed, label = "ghost_button_press_scale")
    val scale by scaleState
    val haptic = LocalHapticFeedback.current

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else Color.Transparent)
            .border(
                1.dp,
                if (active) MaterialTheme.colorScheme.primary else (if (isDark) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.1f)),
                RoundedCornerShape(999.dp)
            )
            .clickable(interactionSource = interactionSource, indication = null) {
                SanctuaryHaptics.tick(haptic)
                onClick()
            }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            color = if (active) MaterialTheme.colorScheme.primary else (colors.inkDim),
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
fun DayChip(label: String, active: Boolean, onClick: () -> Unit) {
    val isDark = isSystemInDarkTheme()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = LocalReducedMotion.current
    val scaleState = if (reducedMotion) remember { mutableStateOf(1f) } else CalmMotion.pressScale(pressed, label = "day_chip_press_scale")
    val scale by scaleState
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) MaterialTheme.colorScheme.primary else (colors.surfaceMuted))
            .clickable(interactionSource = interactionSource, indication = null) {
                SanctuaryHaptics.tick(haptic)
                onClick()
            }
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = if (active) MaterialTheme.colorScheme.onPrimary else (colors.ink),
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
fun EmptyState(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            color = if (isSystemInDarkTheme()) InkFaintDark else InkFaint,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp,
            fontFamily = BodyFont
        )
    }
}
