package com.rollcall.app.ui.onboarding

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollcall.app.ui.theme.BodyFont
import com.rollcall.app.ui.theme.Charcoal
import com.rollcall.app.ui.theme.DarkBackdrop
import com.rollcall.app.ui.theme.DisplayFont
import com.rollcall.app.ui.theme.InkDark
import com.rollcall.app.ui.theme.Oatmeal
import com.rollcall.app.ui.theme.Sage
import com.rollcall.app.ui.theme.Sand
import com.rollcall.app.ui.theme.Terracotta

@Composable
fun StartupSplashScreen() {
    val glow = rememberInfiniteTransition(label = "splash_glow")
    val haloScale by glow.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_scale"
    )
    val haloAlpha by glow.animateFloat(
        initialValue = 0.62f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "halo_alpha"
    )
    val orbit by glow.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit"
    )
    val breathe by glow.animateFloat(
        initialValue = 0.98f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackdrop)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(320.dp)
                .graphicsLayer {
                    alpha = haloAlpha
                    rotationZ = orbit
                    scaleX = haloScale
                    scaleY = haloScale
                }
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Sage.copy(alpha = 0.20f),
                            Sand.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
        )

        Surface(
            shape = CircleShape,
            color = Charcoal.copy(alpha = 0.88f),
            tonalElevation = 6.dp,
            shadowElevation = 18.dp,
            modifier = Modifier
                .size(168.dp)
                .graphicsLayer {
                    scaleX = breathe
                    scaleY = breathe
                }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Surface(
                    shape = CircleShape,
                    color = Color.Transparent,
                    modifier = Modifier
                        .size(112.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Sage.copy(alpha = 0.26f),
                                    Terracotta.copy(alpha = 0.18f),
                                    Sand.copy(alpha = 0.22f)
                                )
                            )
                        )
                ) {}

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "ROLL CALL",
                        fontFamily = DisplayFont,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = Oatmeal,
                        letterSpacing = 2.4.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "A calm sanctuary for your day",
                        fontFamily = BodyFont,
                        fontSize = 12.sp,
                        color = InkDark.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 44.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = Sage
            )
            Spacer(modifier = Modifier.size(12.dp))
            Text(
                text = "Preparing your sanctuary",
                fontFamily = BodyFont,
                fontSize = 13.sp,
                color = Oatmeal.copy(alpha = 0.82f)
            )
        }
    }
}
