package com.rollcall.app.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollcall.app.ui.theme.*
import kotlinx.coroutines.launch

data class OnboardingPage(
    val title: String,
    val description: String,
    val color: Color
)

val pages = listOf(
    OnboardingPage(
        title = "Welcome to Roll Call",
        description = "Your premium digital sanctuary for mindful attendance tracking.",
        color = Sage
    ),
    OnboardingPage(
        title = "Establish Your Spirit",
        description = "Choose your sanctuary name and set your academic target.",
        color = Sand
    ),
    OnboardingPage(
        title = "Master Your Bunk Plan",
        description = "Calculate exactly how many classes you can skip while staying above your target.",
        color = Terracotta
    )
)

@Composable
fun OnboardingScreen(onComplete: (String, Int) -> Unit) {
    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    val isDark = isSystemInDarkTheme()

    // Google-Team Rec: Value-Capture
    var userName by remember { mutableStateOf("") }
    var userTarget by remember { mutableStateOf("75") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isDark) Charcoal else Oatmeal)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f)
            ) { index ->
                val page = pages[index]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (index == 1) {
                        // Capture Identity & Quota
                        Text("IDENTIFY", fontSize = 10.sp, letterSpacing = 2.sp, color = page.color, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(32.dp))
                        TextField(
                            value = userName,
                            onValueChange = { userName = it },
                            label = { Text("Sanctuary Name") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        TextField(
                            value = userTarget,
                            onValueChange = { userTarget = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Target %") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .clip(CircleShape)
                                .background(page.color.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                modifier = Modifier.size(80.dp),
                                shape = CircleShape,
                                color = page.color,
                                shadowElevation = 8.dp
                            ) {}
                        }
                    }

                    Spacer(modifier = Modifier.height(48.dp))

                    Text(
                        text = page.title,
                        fontFamily = DisplayFont,
                        fontSize = 32.sp,
                        color = if (isDark) InkDark else Ink,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Medium
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = page.description,
                        fontFamily = BodyFont,
                        fontSize = 16.sp,
                        color = if (isDark) InkDimDark else InkDim,
                        textAlign = TextAlign.Center,
                        lineHeight = 24.sp
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Page Indicator
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(pages.size) { index ->
                        val active = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .size(if (active) 12.dp else 8.dp)
                                .clip(CircleShape)
                                .background(if (active) MaterialTheme.colorScheme.primary else (if (isDark) InkFaintDark else InkFaint))
                        )
                    }
                }

                // Next/Get Started Button
                Button(
                    onClick = {
                        if (pagerState.currentPage < pages.size - 1) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        } else {
                            onComplete(userName, userTarget.toIntOrNull() ?: 75)
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = if (pagerState.currentPage < pages.size - 1) "Next" else "Get Started",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}
