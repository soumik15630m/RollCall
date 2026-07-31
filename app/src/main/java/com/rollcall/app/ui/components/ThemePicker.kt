package com.rollcall.app.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollcall.app.ui.theme.CustomThemeSpec
import com.rollcall.app.ui.theme.MonoFont
import android.os.Build
import com.rollcall.app.ui.theme.THEME_CUSTOM
import com.rollcall.app.ui.theme.THEME_DYNAMIC
import com.rollcall.app.ui.theme.THEME_MODE_DARK
import com.rollcall.app.ui.theme.THEME_MODE_LIGHT
import com.rollcall.app.ui.theme.THEME_MODE_SYSTEM
import com.rollcall.app.ui.theme.THEME_PRESETS
import com.rollcall.app.ui.theme.colors
import com.rollcall.app.ui.theme.encodeCustomTheme
import com.rollcall.app.ui.theme.parseCustomTheme
import com.rollcall.app.ui.theme.presetColors
import com.rollcall.app.ui.SECTION_KEYS
import com.rollcall.app.viewmodel.AttendanceViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeSettingsSection(viewModel: AttendanceViewModel) {
    val selectedTheme by viewModel.selectedTheme.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val customJson by viewModel.customTheme.collectAsState()
    val fontScale by viewModel.fontScale.collectAsState()
    val reminderLead by viewModel.reminderLeadMinutes.collectAsState()
    val weekStartMonday by viewModel.weekStartMonday.collectAsState()
    val quietStart by viewModel.quietStartHour.collectAsState()
    val quietEnd by viewModel.quietEndHour.collectAsState()
    val quietEnabled = quietStart >= 0 && quietEnd >= 0
    val cornerRadius by viewModel.cornerRadius.collectAsState()
    val accentIntensity by viewModel.accentIntensity.collectAsState()
    val densityScale by viewModel.densityScale.collectAsState()
    val lastExportedAt by viewModel.lastExportedAt.collectAsState()
    val backgrounds by viewModel.sectionBackgrounds.collectAsState()
    val hapticsEnabled by viewModel.hapticsEnabled.collectAsState()
    val focusDailyGoal by viewModel.focusDailyGoal.collectAsState()

    Column {
        Text("APPEARANCE", fontSize = 10.5.sp, letterSpacing = 1.5.sp, color = colors.accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                THEME_MODE_SYSTEM to "System",
                THEME_MODE_LIGHT to "Light",
                THEME_MODE_DARK to "Dark"
            ).forEach { (key, label) ->
                ChoiceChip(label = label, selected = themeMode == key) { viewModel.setThemeMode(key) }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text("THEME", fontSize = 10.5.sp, letterSpacing = 1.5.sp, color = colors.accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            THEME_PRESETS.forEach { preset ->
                ThemeChip(
                    label = preset.label,
                    dot = presetColors(preset.key, colors.isDark).accent,
                    selected = selectedTheme == preset.key
                ) { viewModel.setSelectedTheme(preset.key) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ThemeChip(
                    label = "Dynamic",
                    dot = colors.accent,
                    selected = selectedTheme == THEME_DYNAMIC
                ) { viewModel.setSelectedTheme(THEME_DYNAMIC) }
            }
            ThemeChip(
                label = "Custom",
                dot = if (customJson.isBlank()) colors.accent else parseCustomTheme(customJson).toColors().accent,
                selected = selectedTheme == THEME_CUSTOM
            ) { viewModel.setSelectedTheme(THEME_CUSTOM) }
        }

        if (selectedTheme == THEME_CUSTOM) {
            val spec = remember(customJson) { parseCustomTheme(customJson) }
            Spacer(Modifier.height(14.dp))
            Text(
                "Enter any 6-digit hex. Status colours (present/absent) stay fixed for clarity.",
                fontSize = 11.5.sp, color = colors.inkFaint
            )
            Spacer(Modifier.height(8.dp))
            ColorPickerRow("Background", spec.background) { viewModel.setCustomTheme(encodeCustomTheme(spec.copy(background = it))) }
            ColorPickerRow("Surface", spec.surface) { viewModel.setCustomTheme(encodeCustomTheme(spec.copy(surface = it))) }
            ColorPickerRow("Text", spec.ink) { viewModel.setCustomTheme(encodeCustomTheme(spec.copy(ink = it))) }
            ColorPickerRow("Accent", spec.accent) { viewModel.setCustomTheme(encodeCustomTheme(spec.copy(accent = it))) }
            ColorPickerRow("Present", spec.present) { viewModel.setCustomTheme(encodeCustomTheme(spec.copy(present = it))) }
            ColorPickerRow("Absent", spec.absent) { viewModel.setCustomTheme(encodeCustomTheme(spec.copy(absent = it))) }
            ColorPickerRow("No class", spec.void) { viewModel.setCustomTheme(encodeCustomTheme(spec.copy(void = it))) }
        }

        Spacer(Modifier.height(18.dp))
        Text("CORNERS", fontSize = 10.5.sp, letterSpacing = 1.5.sp, color = colors.accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(8 to "Sharp", 16 to "Soft", 24 to "Rounded", 36 to "Pill").forEach { (value, label) ->
                ChoiceChip(label = label, selected = cornerRadius == value) { viewModel.setCornerRadius(value) }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text("ACCENT INTENSITY", fontSize = 10.5.sp, letterSpacing = 1.5.sp, color = colors.accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.7f to "Subtle", 1.0f to "Default", 1.2f to "Vivid").forEach { (value, label) ->
                ChoiceChip(label = label, selected = kotlin.math.abs(accentIntensity - value) < 0.001f) { viewModel.setAccentIntensity(value) }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text("DENSITY", fontSize = 10.5.sp, letterSpacing = 1.5.sp, color = colors.accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.8f to "Compact", 1.0f to "Default", 1.2f to "Comfortable").forEach { (value, label) ->
                ChoiceChip(label = label, selected = kotlin.math.abs(densityScale - value) < 0.001f) { viewModel.setDensityScale(value) }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text("TEXT SIZE", fontSize = 10.5.sp, letterSpacing = 1.5.sp, color = colors.accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.9f to "Small", 1.0f to "Default", 1.15f to "Large", 1.3f to "XL").forEach { (value, label) ->
                ChoiceChip(label = label, selected = kotlin.math.abs(fontScale - value) < 0.001f) { viewModel.setFontScale(value) }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text("DAILY FOCUS GOAL", fontSize = 10.5.sp, letterSpacing = 1.5.sp, color = colors.accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(30, 60, 90, 120).forEach { mins ->
                ChoiceChip(label = "${mins}m", selected = focusDailyGoal == mins) { viewModel.setFocusDailyGoal(mins) }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text("HAPTIC FEEDBACK", fontSize = 10.5.sp, letterSpacing = 1.5.sp, color = colors.accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(label = "On", selected = hapticsEnabled) { viewModel.setHapticsEnabled(true) }
            ChoiceChip(label = "Off", selected = !hapticsEnabled) { viewModel.setHapticsEnabled(false) }
        }

        Spacer(Modifier.height(18.dp))
        Text("CLASS REMINDER", fontSize = 10.5.sp, letterSpacing = 1.5.sp, color = colors.accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text("How long before each class to notify.", fontSize = 11.5.sp, color = colors.inkFaint)
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "Off", 5 to "5 min", 10 to "10 min", 15 to "15 min", 30 to "30 min").forEach { (value, label) ->
                ChoiceChip(label = label, selected = reminderLead == value) { viewModel.setReminderLeadMinutes(value) }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text("WEEK STARTS ON", fontSize = 10.5.sp, letterSpacing = 1.5.sp, color = colors.accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(label = "Sunday", selected = !weekStartMonday) { viewModel.setWeekStartMonday(false) }
            ChoiceChip(label = "Monday", selected = weekStartMonday) { viewModel.setWeekStartMonday(true) }
        }

        Spacer(Modifier.height(18.dp))
        Text("QUIET HOURS", fontSize = 10.5.sp, letterSpacing = 1.5.sp, color = colors.accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text("Silence class & ritual reminders during this window.", fontSize = 11.5.sp, color = colors.inkFaint)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(label = "Off", selected = !quietEnabled) { viewModel.setQuietHours(-1, -1) }
            ChoiceChip(label = "On", selected = quietEnabled) { if (!quietEnabled) viewModel.setQuietHours(22, 7) }
        }
        if (quietEnabled) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                HourField("From", quietStart) { viewModel.setQuietHours(it, quietEnd) }
                HourField("To", quietEnd) { viewModel.setQuietHours(quietStart, it) }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text("SECTION BACKGROUNDS", fontSize = 10.5.sp, letterSpacing = 1.5.sp, color = colors.accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text("Set a photo behind each section.", fontSize = 11.5.sp, color = colors.inkFaint)
        Spacer(Modifier.height(8.dp))
        val context = LocalContext.current
        var pickingSection by remember { mutableStateOf<String?>(null) }
        val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            val section = pickingSection
            if (uri != null && section != null) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                viewModel.setSectionBackground(section, uri.toString())
            }
            pickingSection = null
        }
        SECTION_KEYS.forEach { (key, label) ->
            val has = backgrounds.containsKey(key)
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(label, fontSize = 13.5.sp, color = colors.inkDim)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (has) {
                        Text(
                            "Remove",
                            fontSize = 12.sp,
                            color = colors.warn,
                            modifier = Modifier.clickable { viewModel.setSectionBackground(key, null) }.padding(end = 14.dp)
                        )
                    }
                    Text(
                        if (has) "Change" else "Set image",
                        fontSize = 12.sp,
                        color = colors.accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            pickingSection = key
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text("BACKUP", fontSize = 10.5.sp, letterSpacing = 1.5.sp, color = colors.accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        val days = if (lastExportedAt <= 0L) -1 else ((System.currentTimeMillis() - lastExportedAt) / 86_400_000L).toInt()
        Text(
            text = when {
                days < 0 -> "No backup yet — export one from Your Data below to be safe."
                days == 0 -> "Last backup: today."
                else -> "Last backup: $days day${if (days == 1) "" else "s"} ago." +
                    if (days > 14) " Consider exporting a fresh one." else ""
            },
            fontSize = 11.5.sp,
            color = if (days < 0 || days > 14) colors.warn else colors.inkFaint
        )
    }
}

@Composable
private fun HourField(label: String, hour: Int, onChange: (Int) -> Unit) {
    Column {
        Text(label, fontSize = 11.sp, color = colors.inkFaint)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StepButton("−") { onChange((hour + 23) % 24) }
            Text(
                "%02d:00".format(hour),
                fontFamily = MonoFont, fontSize = 15.sp, color = colors.ink, fontWeight = FontWeight.Bold
            )
            StepButton("+") { onChange((hour + 1) % 24) }
        }
    }
}

@Composable
private fun StepButton(symbol: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(30.dp).clip(CircleShape).background(colors.surfaceMuted).clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, fontSize = 16.sp, color = colors.inkDim)
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) colors.accent else colors.surfaceMuted)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(
            label,
            fontSize = 12.sp,
            color = if (selected) colors.onAccent else colors.ink,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun ThemeChip(label: String, dot: Color, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(colors.surfaceMuted)
            .border(1.5.dp, if (selected) colors.accent else Color.Transparent, RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 12.sp, color = colors.ink, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun ColorPickerRow(label: String, argb: Int, onColor: (Int) -> Unit) {
    val hex = remember(argb) { (argb and 0xFFFFFF).toString(16).padStart(6, '0').uppercase() }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 13.5.sp, color = colors.inkDim)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(22.dp).clip(RoundedCornerShape(6.dp))
                    .background(Color(argb))
                    .border(1.dp, colors.inkFaint, RoundedCornerShape(6.dp))
            )
            Spacer(Modifier.width(10.dp))
            Text("#", fontFamily = MonoFont, fontSize = 14.sp, color = colors.inkFaint)
            BasicTextField(
                value = hex,
                onValueChange = { new ->
                    val cleaned = new.filter { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }.take(6)
                    if (cleaned.length == 6) {
                        cleaned.toIntOrNull(16)?.let { rgb -> onColor((0xFF000000.toInt()) or rgb) }
                    }
                },
                singleLine = true,
                textStyle = TextStyle(color = colors.ink, fontFamily = MonoFont, fontSize = 14.sp),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.width(84.dp)
            )
        }
    }
}
