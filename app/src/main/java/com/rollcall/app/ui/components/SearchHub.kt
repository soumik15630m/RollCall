package com.rollcall.app.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollcall.app.ui.theme.CalmMotion
import com.rollcall.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SearchHub(
    onCommand: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var presented by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val isDark = isSystemInDarkTheme()
    val scrimAlpha by animateFloatAsState(
        targetValue = if (presented) 0.52f else 0f,
        animationSpec = CalmMotion.quickTween(),
        label = "searchhub_scrim_alpha"
    )
    val panelAlpha by animateFloatAsState(
        targetValue = if (presented) 1f else 0f,
        animationSpec = CalmMotion.quickTween(),
        label = "searchhub_panel_alpha"
    )
    val panelScale by animateFloatAsState(
        targetValue = if (presented) 1f else 0.985f,
        animationSpec = CalmMotion.quickTween(),
        label = "searchhub_panel_scale"
    )
    val panelOffsetY by animateFloatAsState(
        targetValue = if (presented) 0f else 14f,
        animationSpec = CalmMotion.quickTween(),
        label = "searchhub_panel_offset_y"
    )

    LaunchedEffect(Unit) {
        presented = true
    }

    fun dismiss() {
        presented = false
        scope.launch {
            delay(CalmMotion.QuickDurationMs.toLong())
            onDismiss()
        }
    }

    // Command Logic
    val commands = listOf(
        "today" to "Jump to Attendance Ledger",
        "tasks" to "View Tactical Intentions",
        "focus" to "Start Focus Sanctuary",
        "rituals" to "Check Daily Habits",
        "settings" to "Open Sanctuary Routine"
    )

    val filtered = commands.filter { it.first.contains(query, ignoreCase = true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = scrimAlpha))
            .clickable { dismiss() }
            .padding(top = 80.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surface)
                .graphicsLayer {
                    alpha = panelAlpha
                    scaleX = panelScale
                    scaleY = panelScale
                    translationY = panelOffsetY
                }
                .clickable(enabled = false) {}
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = Sage)
                Spacer(modifier = Modifier.width(12.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    textStyle = TextStyle(
                        color = if (isDark) InkDark else Ink,
                        fontSize = 18.sp,
                        fontFamily = BodyFont
                    ),
                    cursorBrush = SolidColor(Sage),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text("Quick command (e.g. 'tasks')", color = if (isDark) InkFaintDark else InkFaint, fontSize = 18.sp)
                        }
                        inner()
                    }
                )
            }

            if (query.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(filtered) { cmd ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onCommand(cmd.first)
                                    dismiss()
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(cmd.first.uppercase(), fontWeight = FontWeight.Bold, color = Sage, letterSpacing = 1.sp, fontSize = 12.sp)
                            Text(cmd.second, fontSize = 12.sp, color = if (isDark) InkDimDark else InkDim)
                        }
                    }
                }
            }
        }
    }
}
