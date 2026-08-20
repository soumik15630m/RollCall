package com.rollcall.app.ui.screens

import android.net.Uri
import android.os.Build
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.pm.PackageManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rollcall.app.data.prettyDate
import com.rollcall.app.data.todayKey
import com.rollcall.app.model.DISPLAY_ORDER
import com.rollcall.app.model.subjectName
import com.rollcall.app.ui.components.BentoCard
import com.rollcall.app.ui.components.DayChip
import com.rollcall.app.ui.theme.*
import com.rollcall.app.ui.util.SanctuaryHaptics
import com.rollcall.app.viewmodel.AttendanceViewModel
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheetContent(
    viewModel: AttendanceViewModel,
    onOpenRoutine: () -> Unit,
    currentRoute: String? = null,
    embedded: Boolean = false
) {
    val state by viewModel.state.collectAsState()
    val isDark = isSystemInDarkTheme()
    val settingsScroll = rememberScrollState()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val json = viewModel.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                    ?: error("Unable to open backup destination.")
            }.onSuccess {
                viewModel.markBackupExported()
                android.widget.Toast.makeText(context, "Backup saved.", android.widget.Toast.LENGTH_SHORT).show()
            }.onFailure {
                android.widget.Toast.makeText(context, "Backup export failed.", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    // Restoring a backup overwrites everything, so we confirm before applying the picked file.
    var pendingBackupUri by remember { mutableStateOf<Uri?>(null) }
    val backupImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        pendingBackupUri = uri
    }
    pendingBackupUri?.let { uri ->
        fun runImport(attendanceOnly: Boolean) {
            pendingBackupUri = null
            scope.launch {
                runCatching {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: error("Unable to read backup file.")
                    viewModel.importBackupJson(raw, attendanceOnly)
                }.onSuccess {
                    android.widget.Toast.makeText(context, "Backup restored.", android.widget.Toast.LENGTH_SHORT).show()
                }.onFailure {
                    android.widget.Toast.makeText(context, "Backup restore failed.", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        }
        AlertDialog(
            onDismissRequest = { pendingBackupUri = null },
            title = { Text("Restore backup?") },
            text = { Text("Restore everything (replaces subjects, attendance, tasks, rituals and more), or attendance only (keeps your existing tasks and rituals). This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { runImport(attendanceOnly = false) }) { Text("Everything") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { runImport(attendanceOnly = true) }) { Text("Attendance only") }
                    TextButton(onClick = { pendingBackupUri = null }) { Text("Cancel") }
                }
            }
        )
    }
    val calendarImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Unable to read calendar file.")
                viewModel.importCalendarIcs(raw)
            }.onSuccess { assignments ->
                val message = if (assignments > 0) {
                    "Imported timetable from calendar file."
                } else {
                    "No recurring class blocks found in that file."
                }
                android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
            }.onFailure {
                android.widget.Toast.makeText(context, "Calendar import failed.", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val message = if (granted) "Notifications enabled." else "Notifications permission not granted."
        android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
    }

    val focusAmbience by viewModel.focusAmbience.collectAsState()
    val focusDurationMinutes by viewModel.focusDurationMinutes.collectAsState()
    val focusPresets by viewModel.focusPresets.collectAsState()
    val focusShowAssets by viewModel.focusShowAssets.collectAsState()
    val homeCompactMode by viewModel.homeCompactMode.collectAsState()
    val homeSummaryOrder by viewModel.homeSummaryOrder.collectAsState()
    val defaultOpeningScreen by viewModel.defaultOpeningScreen.collectAsState()
    val ritualsShowCompleted by viewModel.ritualsShowCompleted.collectAsState()
    val ritualsDensity by viewModel.ritualsDensity.collectAsState()
    val calendarCompactLegend by viewModel.calendarCompactLegend.collectAsState()
    val calendarCompactMonth by viewModel.calendarCompactMonth.collectAsState()
    val sanctuaryCompactLogs by viewModel.sanctuaryCompactLogs.collectAsState()
    val sanctuarySectionOrder by viewModel.sanctuarySectionOrder.collectAsState()
    val taskViewModeName by viewModel.taskViewMode.collectAsState()
    val taskSortModeName by viewModel.taskSortMode.collectAsState()
    val taskDensity by viewModel.taskDensity.collectAsState()
    val backupFrequency by viewModel.backupFrequency.collectAsState()
    val lastAutoBackupAt by viewModel.lastAutoBackupAt.collectAsState()
    val backupEncrypted by viewModel.backupEncrypted.collectAsState()
    val autoMarkEnabled by viewModel.autoMarkEnabled.collectAsState()
    val autoMarkBackground by viewModel.autoMarkBackground.collectAsState()
    val attendanceLocations by viewModel.attendanceLocations.collectAsState()
    val attendanceGraceMinutes by viewModel.attendanceGraceMinutes.collectAsState()
    val locationPerSubject by viewModel.locationPerSubject.collectAsState()
    var showMapPicker by remember { mutableStateOf(false) }
    var mapCenter by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var editingOnMap by remember { mutableStateOf<com.rollcall.app.model.AttendanceLocation?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateInfo by remember { mutableStateOf<com.rollcall.app.data.update.UpdateInfo?>(null) }

    fun requestBatteryExemption() {
        runCatching {
            context.startActivity(
                android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData(Uri.parse("package:${context.packageName}"))
            )
        }
    }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun hasFineLocation(): Boolean =
        androidx.core.content.ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    var pendingLocationAction by remember { mutableStateOf<String?>(null) }
    val fineLocationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            when (pendingLocationAction) {
                "enable" -> { viewModel.setAutoMarkEnabled(true); ensureNotificationPermission() }
                "add" -> viewModel.addCurrentLocationAsFence("") { ok ->
                    android.widget.Toast.makeText(
                        context,
                        if (ok) "Saved this place." else "Couldn't get a location fix.",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
                "map" -> viewModel.fetchCurrentLatLng { lat, lng ->
                    mapCenter = if (lat != null && lng != null) lat to lng else null
                    showMapPicker = true
                }
            }
        } else {
            android.widget.Toast.makeText(context, "Location permission is needed for this.", android.widget.Toast.LENGTH_SHORT).show()
        }
        pendingLocationAction = null
    }
    val backgroundLocationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.setAutoMarkBackground(true)
        else android.widget.Toast.makeText(context, "Allow \"all the time\" location to auto-mark in the background.", android.widget.Toast.LENGTH_LONG).show()
    }
    var showStkRestoreConfirm by remember { mutableStateOf(false) }
    var restorePassphrasePrompt by remember { mutableStateOf(false) }
    val routeKey = currentRouteKey(currentRoute)

    fun handleRestoreResult(result: AttendanceViewModel.RestoreResult) {
        when (result) {
            AttendanceViewModel.RestoreResult.SUCCESS ->
                android.widget.Toast.makeText(context, "Backup restored.", android.widget.Toast.LENGTH_SHORT).show()
            AttendanceViewModel.RestoreResult.NEEDS_PASSPHRASE -> restorePassphrasePrompt = true
            AttendanceViewModel.RestoreResult.FAILED ->
                android.widget.Toast.makeText(context, "No valid backup found.", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    var pendingReset by remember { mutableStateOf<ResetScope?>(null) }
    var presented by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { presented = true }
    val contentAlpha by animateFloatAsState(
        targetValue = if (presented) 1f else 0f,
        animationSpec = tween(220, easing = CalmMotion.EaseSoft),
        label = "settings_sheet_alpha"
    )
    val contentScale by animateFloatAsState(
        targetValue = if (presented) 1f else 0.985f,
        animationSpec = tween(220, easing = CalmMotion.EaseSoft),
        label = "settings_sheet_scale"
    )
    val contentOffsetY by animateFloatAsState(
        targetValue = if (presented) 0f else 10f,
        animationSpec = tween(220, easing = CalmMotion.EaseSoft),
        label = "settings_sheet_offset_y"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            // When hosted inside Sanctuary's scroll, don't add our own (nested same-direction
            // scroll containers crash at measure time).
            .then(if (embedded) Modifier else Modifier.verticalScroll(settingsScroll))
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .graphicsLayer {
                alpha = contentAlpha
                scaleX = contentScale
                scaleY = contentScale
                translationY = contentOffsetY
            }
    ) {
        Text(
            text = "Settings",
            fontFamily = DisplayFont,
            fontSize = 24.sp,
            color = colors.ink,
            fontWeight = FontWeight.Medium
        )

        Text(
            text = "Grouped so you can jump straight to what you need.",
            fontSize = 13.sp,
            color = colors.inkFaint,
            fontFamily = BodyFont,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )

        // Track which categories are open. "This screen" starts open since it's the most contextual.
        var openThisScreen by rememberSaveable { mutableStateOf(true) }
        var openAppearance by rememberSaveable { mutableStateOf(false) }
        var openData by rememberSaveable { mutableStateOf(false) }

        val hasSessionControls = routeKey in setOf("home", "today", "tasks", "focus", "rituals", "calendar", "sanctuary")
        if (hasSessionControls) {
            SettingsCategory(
                title = "This screen · ${currentRouteLabel(currentRoute)}",
                subtitle = currentRouteDescription(currentRoute),
                expanded = openThisScreen,
                onToggle = { openThisScreen = !openThisScreen }
            ) {
                when (routeKey) {
                    "home" -> HomeSessionCard(
                        isDark = isDark,
                        compactMode = homeCompactMode,
                        summaryOrder = homeSummaryOrder,
                        defaultOpeningScreen = defaultOpeningScreen,
                        onToggleCompactMode = viewModel::setHomeCompactMode,
                        onChangeSummaryOrder = viewModel::setHomeSummaryOrder,
                        onChangeDefaultOpeningScreen = viewModel::setDefaultOpeningScreen
                    )
                    "today" -> TodaySessionCard(
                        isDark = isDark,
                        state = state,
                        onUpdateTarget = viewModel::updateTarget,
                        onUpdateSemStart = viewModel::updateSemStart,
                        onUpdateSemEnd = viewModel::updateSemEnd,
                        onToggleWeeklyOff = viewModel::setWeeklyOff,
                        onAddHolidayRange = viewModel::addHolidayRange,
                        onRemoveHoliday = viewModel::removeHoliday
                    )
                    "tasks" -> TaskSessionCard(
                        isDark = isDark,
                        currentViewMode = taskViewModeName,
                        currentSortMode = taskSortModeName,
                        currentDensity = taskDensity,
                        onChangeViewMode = viewModel::setTaskViewMode,
                        onChangeSortMode = viewModel::setTaskSortMode,
                        onChangeDensity = viewModel::setTaskDensity
                    )
                    "focus" -> FocusSessionCard(
                        isDark = isDark,
                        focusAmbience = focusAmbience,
                        focusDurationMinutes = focusDurationMinutes,
                        focusPresets = focusPresets,
                        showAssets = focusShowAssets,
                        onSetAmbience = viewModel::setFocusAmbience,
                        onSetDuration = viewModel::setFocusDuration,
                        onToggleShowAssets = viewModel::setFocusShowAssets
                    )
                    "rituals" -> RitualsSessionCard(
                        isDark = isDark,
                        showCompleted = ritualsShowCompleted,
                        density = ritualsDensity,
                        onToggleShowCompleted = viewModel::setRitualsShowCompleted,
                        onChangeDensity = viewModel::setRitualsDensity
                    )
                    "calendar" -> CalendarSessionCard(
                        isDark = isDark,
                        compactLegend = calendarCompactLegend,
                        compactMonth = calendarCompactMonth,
                        onToggleCompactLegend = viewModel::setCalendarCompactLegend,
                        onToggleCompactMonth = viewModel::setCalendarCompactMonth
                    )
                    "sanctuary" -> SanctuarySessionCard(
                        isDark = isDark,
                        compactLogs = sanctuaryCompactLogs,
                        sectionOrder = sanctuarySectionOrder,
                        onToggleCompactLogs = viewModel::setSanctuaryCompactLogs,
                        onChangeSectionOrder = viewModel::setSanctuarySectionOrder
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        SettingsCategory(
            title = "Appearance & feel",
            subtitle = "Theme, fonts, layout, focus goal, haptics, quiet hours",
            expanded = openAppearance,
            onToggle = { openAppearance = !openAppearance }
        ) {
            BentoCard {
                com.rollcall.app.ui.components.ThemeSettingsSection(viewModel = viewModel)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Spacer(modifier = Modifier.height(10.dp))

        var openLocation by rememberSaveable { mutableStateOf(false) }
        SettingsCategory(
            title = "Automatic attendance (location)",
            subtitle = "Mark present when you're at class — on arrival or with one tap",
            expanded = openLocation,
            onToggle = { openLocation = !openLocation }
        ) {
            LocationAutoMarkCard(
                enabled = autoMarkEnabled,
                background = autoMarkBackground,
                locations = attendanceLocations,
                graceMinutes = attendanceGraceMinutes,
                perSubject = locationPerSubject,
                subjects = state.subjects,
                onTogglePerSubject = { viewModel.setLocationPerSubject(it) },
                onSetGrace = { viewModel.setAttendanceGraceMinutes(it) },
                onUpdateLocation = { viewModel.updateAttendanceLocation(it) },
                onEditOnMap = { editingOnMap = it },
                onPickOnMap = {
                    if (hasFineLocation()) {
                        viewModel.fetchCurrentLatLng { lat, lng ->
                            mapCenter = if (lat != null && lng != null) lat to lng else null
                            showMapPicker = true
                        }
                    } else {
                        pendingLocationAction = "map"
                        fineLocationLauncher.launch(android.Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                },
                onToggleEnabled = { enable ->
                    if (!enable) {
                        viewModel.setAutoMarkEnabled(false)
                    } else if (hasFineLocation()) {
                        viewModel.setAutoMarkEnabled(true)
                        ensureNotificationPermission()
                    } else {
                        pendingLocationAction = "enable"
                        fineLocationLauncher.launch(android.Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                },
                onImproveReliability = { requestBatteryExemption() },
                onToggleBackground = { enable ->
                    if (!enable) {
                        viewModel.setAutoMarkBackground(false)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        backgroundLocationLauncher.launch(android.Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    } else {
                        viewModel.setAutoMarkBackground(true)
                    }
                },
                onAddCurrentLocation = {
                    if (hasFineLocation()) {
                        viewModel.addCurrentLocationAsFence("") { ok ->
                            android.widget.Toast.makeText(
                                context,
                                if (ok) "Saved this place." else "Couldn't get a location fix.",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    } else {
                        pendingLocationAction = "add"
                        fineLocationLauncher.launch(android.Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                },
                onRemoveLocation = { viewModel.removeAttendanceLocation(it) }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        SettingsCategory(
            title = "Data & backup",
            subtitle = "Local .stk backups, encryption, file export/import, resets",
            expanded = openData,
            onToggle = { openData = !openData }
        ) {
        DataManagementCard(
            backupFrequency = backupFrequency,
            lastAutoBackupAt = lastAutoBackupAt,
            encrypted = backupEncrypted,
            onSetFrequency = { viewModel.setBackupFrequency(it) },
            onSetPassphrase = { pass ->
                viewModel.setBackupPassphrase(pass) { ok ->
                    android.widget.Toast.makeText(
                        context,
                        if (ok) "Backups are now encrypted." else "Couldn't set passphrase.",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onRemovePassphrase = {
                viewModel.setBackupPassphrase("") {
                    android.widget.Toast.makeText(context, "Encryption removed.", android.widget.Toast.LENGTH_SHORT).show()
                }
            },
            onBackupNow = {
                viewModel.backupNowStk { ok ->
                    android.widget.Toast.makeText(
                        context,
                        if (ok) "Backed up to Downloads/RollCall." else "Backup failed.",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onRestoreStk = { showStkRestoreConfirm = true },
            onExportFile = { exportLauncher.launch("rollcall-backup-${todayKey()}.json") },
            onImportFile = { backupImportLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
            onImportCalendar = { calendarImportLauncher.launch(arrayOf("text/calendar", "text/*", "*/*")) },
            onReset = { pendingReset = it }
        )
        }

        Spacer(modifier = Modifier.height(10.dp))

        var openUpdates by rememberSaveable { mutableStateOf(false) }
        SettingsCategory(
            title = "App & updates",
            subtitle = "Version ${viewModel.currentVersionName} · check for a new build over the air",
            expanded = openUpdates,
            onToggle = { openUpdates = !openUpdates }
        ) {
            BentoCard {
                Text("SOFTWARE UPDATE", fontSize = 11.sp, letterSpacing = 1.5.sp, color = Sage, fontWeight = FontWeight.Bold)
                Text(
                    text = "Installed: ${viewModel.currentVersionName} (build ${viewModel.currentVersionCode}). Updates download and install straight from here — no sideloading.",
                    fontSize = 13.sp,
                    color = colors.inkDim,
                    fontFamily = BodyFont,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 8.dp, bottom = 12.dp)
                )
                Button(
                    onClick = {
                        if (checkingUpdate) return@Button
                        checkingUpdate = true
                        SanctuaryHaptics.tick(haptic)
                        viewModel.checkForUpdate { info ->
                            checkingUpdate = false
                            if (info != null) updateInfo = info
                            else android.widget.Toast.makeText(context, "You're on the latest version.", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = !checkingUpdate
                ) { Text(if (checkingUpdate) "Checking…" else "Check for updates") }
            }
        }

        Spacer(modifier = Modifier.height(48.dp))
    }

    updateInfo?.let { info ->
        AlertDialog(
            onDismissRequest = { updateInfo = null },
            title = { Text("Update available") },
            text = {
                Column {
                    Text("Version ${info.versionName} (build ${info.versionCode}) is available.", fontFamily = BodyFont)
                    if (info.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(info.notes, fontSize = 13.sp, color = colors.inkDim, fontFamily = BodyFont, lineHeight = 18.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.downloadUpdate(info)
                    updateInfo = null
                    android.widget.Toast.makeText(context, "Downloading update…", android.widget.Toast.LENGTH_SHORT).show()
                }) { Text("Download & install") }
            },
            dismissButton = {
                TextButton(onClick = { updateInfo = null }) { Text("Later") }
            }
        )
    }

    if (showStkRestoreConfirm) {
        AlertDialog(
            onDismissRequest = { showStkRestoreConfirm = false },
            title = { Text("Restore from local backup?") },
            text = { Text("This replaces everything on this device — subjects, attendance, tasks, habits, focus history and settings — with the contents of your latest .stk backup. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    showStkRestoreConfirm = false
                    viewModel.restoreFromStk(null) { handleRestoreResult(it) }
                }) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { showStkRestoreConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showMapPicker) {
        MapPickerDialog(
            initialLat = mapCenter?.first,
            initialLng = mapCenter?.second,
            onDismiss = { showMapPicker = false },
            onSave = { name, lat, lng, radius ->
                viewModel.addPickedLocation(name, lat, lng, radius)
                showMapPicker = false
                android.widget.Toast.makeText(context, "Saved this place.", android.widget.Toast.LENGTH_SHORT).show()
            }
        )
    }

    editingOnMap?.let { loc ->
        MapPickerDialog(
            initialLat = loc.latitude,
            initialLng = loc.longitude,
            existing = loc,
            onDismiss = { editingOnMap = null },
            onDelete = {
                viewModel.removeAttendanceLocation(loc.id)
                editingOnMap = null
                android.widget.Toast.makeText(context, "Place deleted.", android.widget.Toast.LENGTH_SHORT).show()
            },
            onSave = { name, lat, lng, radius ->
                viewModel.updateAttendanceLocation(
                    loc.copy(name = name.ifBlank { loc.name }, latitude = lat, longitude = lng, radiusMeters = radius)
                )
                editingOnMap = null
                android.widget.Toast.makeText(context, "Place updated.", android.widget.Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (restorePassphrasePrompt) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { restorePassphrasePrompt = false },
            title = { Text("Enter backup passphrase") },
            text = {
                Column {
                    Text("This backup is encrypted. Enter the passphrase you set to restore it.")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        singleLine = true,
                        label = { Text("Passphrase") },
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        restorePassphrasePrompt = false
                        viewModel.restoreFromStk(pass) { result ->
                            if (result == AttendanceViewModel.RestoreResult.NEEDS_PASSPHRASE) {
                                android.widget.Toast.makeText(context, "Wrong passphrase.", android.widget.Toast.LENGTH_SHORT).show()
                            } else handleRestoreResult(result)
                        }
                    },
                    enabled = pass.isNotBlank()
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { restorePassphrasePrompt = false }) { Text("Cancel") }
            }
        )
    }

    pendingReset?.let { scope ->
        AlertDialog(
            onDismissRequest = { pendingReset = null },
            title = { Text(scope.title) },
            text = { Text(scope.description, fontFamily = BodyFont) },
            confirmButton = {
                TextButton(onClick = {
                    SanctuaryHaptics.success(haptic)
                    when (scope) {
                        ResetScope.Attendance -> viewModel.resetAttendanceData()
                        ResetScope.Tasks -> viewModel.resetTaskData()
                        ResetScope.Habits -> viewModel.resetHabitData()
                        ResetScope.Focus -> viewModel.resetFocusData()
                        ResetScope.Journal -> viewModel.resetJournalData()
                        ResetScope.AllContent -> viewModel.resetAllContent()
                    }
                    pendingReset = null
                }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = {
                    SanctuaryHaptics.neutral(haptic)
                    pendingReset = null
                }) { Text("Cancel") }
            }
        )
    }
}

private sealed class ResetScope(val title: String, val description: String) {
    data object Attendance : ResetScope(
        "Reset Attendance",
        "This clears marks and holiday overrides only. Your subjects, tasks, habits, and focus history stay intact."
    )

    data object Tasks : ResetScope(
        "Reset Tasks",
        "This clears all tasks and subtasks only. Attendance, habits, focus, and journal entries stay intact."
    )

    data object Habits : ResetScope(
        "Reset Habits",
        "This clears rituals and ritual marks only. Attendance, tasks, focus, and journal entries stay intact."
    )

    data object Focus : ResetScope(
        "Reset Focus",
        "This clears focus sessions only. Attendance, tasks, habits, and journal entries stay intact."
    )

    data object Journal : ResetScope(
        "Reset Journal",
        "This clears all journal entries only. Everything else stays intact."
    )

    data object AllContent : ResetScope(
        "Reset All Content",
        "This clears subjects, routine, attendance, tasks, habits, focus sessions, sanctuary assets, and journal entries."
    )
}

private fun currentRouteLabel(route: String?): String = when {
    route == null -> "All sessions"
    route == "home" -> "Home summary"
    route == "today" -> "Attendance ledger"
    route?.startsWith("tasks") == true -> "Task control room"
    route == "focus" -> "Focus sanctuary"
    route == "rituals" -> "Habit garden"
    route == "sanctuary" -> "Sanctuary"
    route?.startsWith("calendar") == true -> "Calendar"
    route == "routine" -> "Routine editor"
    else -> "Session settings"
}

private fun currentRouteDescription(route: String?): String = when {
    route == null -> "Global settings and context-aware shortcuts for the entire app."
    route == "home" -> "Adjust summary behavior, quick actions, and the calm feel of the dashboard."
    route == "today" -> "Tune how attendance marks, schedule data, and daily controls behave."
    route?.startsWith("tasks") == true -> "Keep task capture, defaults, and focus handoff easy to reach."
    route == "focus" -> "Shape the timer experience, ambience, and motion level for deep work."
    route == "rituals" -> "Refine habit cadence, ritual pace, and completion feedback."
    route == "sanctuary" -> "Tune the wider ecosystem, synced records, and archive controls."
    route?.startsWith("calendar") == true -> "Manage calendar-linked routines and the way the planner feels."
    route == "routine" -> "Edit the timetable and structural settings that power the rest of the app."
    else -> "The sheet adapts to the session you are in."
}

private fun currentRouteHighlights(route: String?): List<String> = when {
    route == null -> listOf("Reduced motion", "Haptics", "Backups")
    route == "home" -> listOf("Summary view", "Quick focus", "Task actions")
    route == "today" -> listOf("P / A / N marks", "Routine grid", "Calendar jump")
    route?.startsWith("tasks") == true -> listOf("Add tasks", "Filters", "Due dates")
    route == "focus" -> listOf("Ambience", "Duration", "DND")
    route == "rituals" -> listOf("Habit cadence", "Streaks", "Completion bloom")
    route == "sanctuary" -> listOf("Ecosystem", "Journal", "Archives")
    route?.startsWith("calendar") == true -> listOf("Legend", "Month view", "Focus timeline")
    route == "routine" -> listOf("Time grid", "Subjects", "Imports")
    else -> listOf("Calm motion", "Context", "Restore")
}

private fun currentRouteKey(route: String?): String = when {
    route?.startsWith("tasks") == true -> "tasks"
    route == "focus" -> "focus"
    route == "today" -> "today"
    route?.startsWith("calendar") == true -> "calendar"
    route == "rituals" -> "rituals"
    route == "sanctuary" -> "sanctuary"
    route == "home" -> "home"
    route == "routine" -> "routine"
    else -> "other"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeSessionCard(
    isDark: Boolean,
    compactMode: Boolean,
    summaryOrder: String,
    defaultOpeningScreen: String,
    onToggleCompactMode: (Boolean) -> Unit,
    onChangeSummaryOrder: (String) -> Unit,
    onChangeDefaultOpeningScreen: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    BentoCard {
        Text(
            text = "HOME SESSION",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Tune the landing page to feel calmer or fuller.",
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 14.dp)
        )
        SettingRow("Compact home mode") {
            Switch(
                checked = compactMode,
                onCheckedChange = {
                    SanctuaryHaptics.success(haptic)
                    onToggleCompactMode(it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = Sage,
                    uncheckedThumbColor = if (isDark) InkDark else Oatmeal,
                    uncheckedTrackColor = colors.surfaceMuted
                )
            )
        }
        Text(
            text = if (compactMode) {
                "The dashboard keeps only the essential summary and removes the larger ecosystem panel."
            } else {
                "The full sanctuary snapshot stays visible for a richer overview."
            },
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Summary order",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Balanced", "Tasks first", "Focus first", "Rituals first").forEach { order ->
                FilterChip(
                    selected = summaryOrder == order,
                    onClick = { onChangeSummaryOrder(order) },
                    label = { Text(order) }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Default opening screen",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "home" to "Home",
                "today" to "Today",
                "tasks" to "Tasks",
                "focus" to "Focus",
                "rituals" to "Habits",
                "sanctuary" to "Sanctuary"
            ).forEach { (routeKey, label) ->
                FilterChip(
                    selected = defaultOpeningScreen == routeKey,
                    onClick = { onChangeDefaultOpeningScreen(routeKey) },
                    label = { Text(label) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodaySessionCard(
    isDark: Boolean,
    state: com.rollcall.app.model.AppState,
    onUpdateTarget: (Int) -> Unit,
    onUpdateSemStart: (String) -> Unit,
    onUpdateSemEnd: (String) -> Unit,
    onToggleWeeklyOff: (String, Boolean) -> Unit,
    onAddHolidayRange: (String, String) -> Unit,
    onRemoveHoliday: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    BentoCard {
        Text(
            text = "ATTENDANCE SESSION",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Tune the attendance lens for this session only.",
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 14.dp)
        )

        SettingRow("Target attendance") {
            TargetInput(value = state.settings.target) { onUpdateTarget(it) }
        }
        DividerSoft()
        SettingRow("Semester start") {
            DatePickerField(dateKey = state.settings.semStart) { onUpdateSemStart(it) }
        }
        DividerSoft()
        SettingRow("Semester end") {
            DatePickerField(dateKey = state.settings.semEnd) { onUpdateSemEnd(it) }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Weekly off days",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DISPLAY_ORDER.forEach { day ->
                val isOff = state.settings.weeklyOff.contains(day)
                DayChip(label = day.take(2), active = isOff) { onToggleWeeklyOff(day, !isOff) }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "One-off holidays",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        var rangeStart by remember { mutableStateOf("") }
        var rangeEnd by remember { mutableStateOf("") }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                DatePickerField(dateKey = rangeStart, label = "From") { rangeStart = it }
            }
            Column(modifier = Modifier.weight(1f)) {
                DatePickerField(dateKey = rangeEnd, label = "To") { rangeEnd = it }
            }
            Button(
                onClick = {
                    if (rangeStart.isNotEmpty() && rangeEnd.isNotEmpty()) {
                        onAddHolidayRange(rangeStart, rangeEnd)
                        rangeStart = ""
                        rangeEnd = ""
                    }
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Text("Bulk Add", fontSize = 11.sp)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        if (state.holidays.isEmpty()) {
            Text(
                text = "No special dates marked yet.",
                fontSize = 13.sp,
                color = colors.inkFaint,
                fontFamily = BodyFont
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.holidays.sorted().forEach { date ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceMuted)
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = prettyDate(date),
                                fontFamily = MonoFont,
                                fontSize = 12.sp,
                                color = colors.ink
                            )
                            IconButton(
                                onClick = {
                                    SanctuaryHaptics.cost(haptic)
                                    onRemoveHoliday(date)
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Text(
                                    text = "×",
                                    fontSize = 16.sp,
                                    color = colors.inkFaint
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskSessionCard(
    isDark: Boolean,
    currentViewMode: String,
    currentSortMode: String,
    currentDensity: String,
    onChangeViewMode: (String) -> Unit,
    onChangeSortMode: (String) -> Unit,
    onChangeDensity: (String) -> Unit
) {
    BentoCard {
        Text(
            text = "TASK SESSION",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Only task-board controls that affect how this session behaves.",
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 14.dp)
        )

        Text(
            text = "Default view",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            enumValues<TaskViewMode>().forEach { mode ->
                FilterChip(
                    selected = currentViewMode == mode.name,
                    onClick = { onChangeViewMode(mode.name) },
                    label = { Text(mode.label) }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Default sort",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            enumValues<TaskSortMode>().forEach { mode ->
                FilterChip(
                    selected = currentSortMode == mode.name,
                    onClick = { onChangeSortMode(mode.name) },
                    label = { Text(mode.label) }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Board density",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Airy", "Balanced", "Compact").forEach { option ->
                FilterChip(
                    selected = currentDensity == option,
                    onClick = { onChangeDensity(option) },
                    label = { Text(option) }
                )
            }
        }
        Text(
            text = if (currentDensity == "Compact") {
                "Cards sit tighter together so the task board feels denser and faster to scan."
            } else if (currentDensity == "Airy") {
                "Cards breathe a little more for a calmer, more spacious board."
            } else {
                "A balanced spacing keeps the board readable without feeling crowded."
            },
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusSessionCard(
    isDark: Boolean,
    focusAmbience: String,
    focusDurationMinutes: Int,
    focusPresets: List<com.rollcall.app.model.FocusPreset>,
    showAssets: Boolean,
    onSetAmbience: (String) -> Unit,
    onSetDuration: (Int) -> Unit,
    onToggleShowAssets: (Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val ambienceOptions = listOf(
        "none" to "Off",
        "rain" to "Rain",
        "wind" to "Wind",
        "sanctuary" to "Sanctuary"
    )
    BentoCard {
        Text(
            text = "FOCUS SESSION",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Tune the timer and ambience for deep work.",
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 14.dp)
        )

        Text(
            text = "Default duration",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 25, 45, 60).forEach { minutes ->
                FilterChip(
                    selected = focusDurationMinutes == minutes,
                    onClick = { onSetDuration(minutes) },
                    label = { Text("${minutes}m") }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Ambience",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ambienceOptions.forEach { (value, label) ->
                FilterChip(
                    selected = focusAmbience == value,
                    onClick = { onSetAmbience(value) },
                    label = { Text(label) }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        SettingRow("Garden assets") {
            Switch(
                checked = showAssets,
                onCheckedChange = {
                    SanctuaryHaptics.success(haptic)
                    onToggleShowAssets(it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = Sage,
                    uncheckedThumbColor = if (isDark) InkDark else Oatmeal,
                    uncheckedTrackColor = colors.surfaceMuted
                )
            )
        }
        Text(
            text = if (showAssets) {
                "The focus garden stays visible behind the timer."
            } else {
                "A cleaner canvas removes background assets for a more minimal focus space."
            },
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 4.dp)
        )

        if (focusPresets.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Saved presets",
                fontSize = 11.sp,
                letterSpacing = 1.5.sp,
                color = Sage,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                focusPresets.take(6).forEach { preset ->
                    AssistChip(
                        onClick = {},
                        enabled = false,
                        label = { Text("${preset.name} · ${preset.durationMinutes}m", fontSize = 11.sp) },
                        colors = AssistChipDefaults.assistChipColors(
                            disabledContainerColor = colors.surfaceMuted,
                            disabledLabelColor = colors.ink
                        )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RitualsSessionCard(
    isDark: Boolean,
    showCompleted: Boolean,
    density: String,
    onToggleShowCompleted: (Boolean) -> Unit,
    onChangeDensity: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    BentoCard {
        Text(
            text = "RITUALS SESSION",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Decide whether completed habits stay in the ritual board.",
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 14.dp)
        )
        SettingRow("Show completed rituals") {
            Switch(
                checked = showCompleted,
                onCheckedChange = {
                    SanctuaryHaptics.success(haptic)
                    onToggleShowCompleted(it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = Sage,
                    uncheckedThumbColor = if (isDark) InkDark else Oatmeal,
                    uncheckedTrackColor = colors.surfaceMuted
                )
            )
        }
        Text(
            text = if (showCompleted) {
                "Completed rituals stay visible so you can revisit streaks and blooms."
            } else {
                "The board stays focused on active habits only."
            },
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Card density",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Airy", "Balanced", "Compact").forEach { option ->
                FilterChip(
                    selected = density == option,
                    onClick = { onChangeDensity(option) },
                    label = { Text(option) }
                )
            }
        }
    }
}

@Composable
private fun CalendarSessionCard(
    isDark: Boolean,
    compactLegend: Boolean,
    compactMonth: Boolean,
    onToggleCompactLegend: (Boolean) -> Unit,
    onToggleCompactMonth: (Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    BentoCard {
        Text(
            text = "CALENDAR SESSION",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Trim the month view down when you want a cleaner calendar read.",
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 14.dp)
        )
        SettingRow("Compact legend") {
            Switch(
                checked = compactLegend,
                onCheckedChange = {
                    SanctuaryHaptics.success(haptic)
                    onToggleCompactLegend(it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = Sage,
                    uncheckedThumbColor = if (isDark) InkDark else Oatmeal,
                    uncheckedTrackColor = colors.surfaceMuted
                )
            )
        }
        Text(
            text = if (compactLegend) {
                "Legend chips hide so the calendar reads like a pure grid."
            } else {
                "Legend chips remain visible below the month grid."
            },
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))
        SettingRow("Compact month grid") {
            Switch(
                checked = compactMonth,
                onCheckedChange = {
                    SanctuaryHaptics.success(haptic)
                    onToggleCompactMonth(it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = Sage,
                    uncheckedThumbColor = if (isDark) InkDark else Oatmeal,
                    uncheckedTrackColor = colors.surfaceMuted
                )
            )
        }
        Text(
            text = if (compactMonth) {
                "The month grid tightens up and reads more like a quiet planner."
            } else {
                "The calendar keeps its roomier spacing."
            },
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SanctuarySessionCard(
    isDark: Boolean,
    compactLogs: Boolean,
    sectionOrder: String,
    onToggleCompactLogs: (Boolean) -> Unit,
    onChangeSectionOrder: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    BentoCard {
        Text(
            text = "SANCTUARY SESSION",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Choose how much of the journal wall and logs should be shown.",
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 14.dp)
        )
        SettingRow("Compact logs") {
            Switch(
                checked = compactLogs,
                onCheckedChange = {
                    SanctuaryHaptics.success(haptic)
                    onToggleCompactLogs(it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = Sage,
                    uncheckedThumbColor = if (isDark) InkDark else Oatmeal,
                    uncheckedTrackColor = colors.surfaceMuted
                )
            )
        }
        Text(
            text = if (compactLogs) {
                "Logs are hidden to keep the sanctuary focused on subjects and settings."
            } else {
                "Logs stay visible for a fuller ecosystem view."
            },
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Section order",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Subjects first", "Logs first", "Settings first").forEach { order ->
                FilterChip(
                    selected = sectionOrder == order,
                    onClick = { onChangeSectionOrder(order) },
                    label = { Text(order) }
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    val isDark = isSystemInDarkTheme()
    Text(
        text = text,
        fontSize = 11.sp,
        letterSpacing = 1.5.sp,
        color = Sage,
        modifier = Modifier.padding(top = 24.dp, bottom = 10.dp),
        fontWeight = FontWeight.Bold
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocationAutoMarkCard(
    enabled: Boolean,
    background: Boolean,
    locations: List<com.rollcall.app.model.AttendanceLocation>,
    graceMinutes: Int,
    perSubject: Boolean,
    subjects: List<com.rollcall.app.model.Subject>,
    onTogglePerSubject: (Boolean) -> Unit,
    onSetGrace: (Int) -> Unit,
    onUpdateLocation: (com.rollcall.app.model.AttendanceLocation) -> Unit,
    onEditOnMap: (com.rollcall.app.model.AttendanceLocation) -> Unit,
    onPickOnMap: () -> Unit,
    onImproveReliability: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleBackground: (Boolean) -> Unit,
    onAddCurrentLocation: () -> Unit,
    onRemoveLocation: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var renaming by remember { mutableStateOf<com.rollcall.app.model.AttendanceLocation?>(null) }
    BentoCard {
        Text("AUTOMATIC ATTENDANCE", fontSize = 11.sp, letterSpacing = 1.5.sp, color = Sage, fontWeight = FontWeight.Bold)
        Text(
            text = "Save the places where your classes happen. RollCall can then mark you present the moment you arrive, or with one tap from the Today screen.",
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)
        )
        SettingRow("Enable location marking") {
            Switch(
                checked = enabled,
                onCheckedChange = {
                    SanctuaryHaptics.success(haptic)
                    onToggleEnabled(it)
                }
            )
        }

        if (enabled) {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Saved places", fontSize = 11.sp, letterSpacing = 1.5.sp, color = Sage, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            if (locations.isEmpty()) {
                Text(
                    "No places saved yet. Stand at your classroom/campus and tap \"Add current location\".",
                    fontSize = 12.sp, color = colors.inkFaint, fontFamily = BodyFont, lineHeight = 17.sp
                )
            } else {
                locations.forEach { loc ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(loc.name, fontSize = 14.sp, color = colors.ink, fontFamily = BodyFont)
                                Text(
                                    "${"%.4f".format(loc.latitude)}, ${"%.4f".format(loc.longitude)}",
                                    fontSize = 11.sp, color = colors.inkFaint, fontFamily = MonoFont
                                )
                            }
                            TextButton(onClick = {
                                SanctuaryHaptics.tick(haptic)
                                onEditOnMap(loc)
                            }) { Text("Map") }
                            TextButton(onClick = {
                                SanctuaryHaptics.tick(haptic)
                                renaming = loc
                            }) { Text("Rename") }
                            TextButton(onClick = {
                                SanctuaryHaptics.cost(haptic)
                                onRemoveLocation(loc.id)
                            }) { Text("Remove") }
                        }
                        // Radius (how close you must be for it to count).
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Radius", fontSize = 12.sp, color = colors.inkDim)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StepButton("−") { onUpdateLocation(loc.copy(radiusMeters = (loc.radiusMeters - 25f).coerceIn(50f, 500f))) }
                                Text("${loc.radiusMeters.toInt()}m", fontSize = 13.sp, fontFamily = MonoFont, color = colors.ink, fontWeight = FontWeight.Bold)
                                StepButton("+") { onUpdateLocation(loc.copy(radiusMeters = (loc.radiusMeters + 25f).coerceIn(50f, 500f))) }
                            }
                        }
                        if (perSubject && subjects.isNotEmpty()) {
                            Text("Applies to", fontSize = 11.sp, color = colors.inkFaint, modifier = Modifier.padding(top = 6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                subjects.forEach { subject ->
                                    val selected = loc.subjectIds.contains(subject.id)
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            SanctuaryHaptics.tick(haptic)
                                            val next = if (selected) loc.subjectIds - subject.id else loc.subjectIds + subject.id
                                            onUpdateLocation(loc.copy(subjectIds = next))
                                        },
                                        label = { Text(subject.name, fontSize = 11.sp) }
                                    )
                                }
                            }
                        }
                    }
                    DividerSoft()
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = {
                    SanctuaryHaptics.tick(haptic)
                    onAddCurrentLocation()
                }) { Text("Add current location") }
                OutlinedButton(onClick = {
                    SanctuaryHaptics.tick(haptic)
                    onPickOnMap()
                }) { Text("Pick on map") }
            }

            Spacer(modifier = Modifier.height(16.dp))
            DividerSoft()
            Spacer(modifier = Modifier.height(12.dp))
            // Per-subject matching (opt-in).
            SettingRow("Match places to subjects") {
                Switch(
                    checked = perSubject,
                    onCheckedChange = {
                        SanctuaryHaptics.tick(haptic)
                        onTogglePerSubject(it)
                    }
                )
            }
            Text(
                text = if (perSubject) {
                    "On: a class is only auto-marked when you're at a place assigned to its subject (places with no subjects still count for any class). Assign subjects under each place above."
                } else {
                    "Off: any saved place counts for whichever class is on now."
                },
                fontSize = 12.sp,
                color = colors.inkFaint,
                fontFamily = BodyFont,
                lineHeight = 17.sp,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
            DividerSoft()
            Spacer(modifier = Modifier.height(12.dp))
            // Late buffer / grace period.
            SettingRow("Late buffer") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StepButton("−") { onSetGrace((graceMinutes - 5).coerceIn(0, 60)) }
                    Text(
                        if (graceMinutes == 0) "Off" else "${graceMinutes}m",
                        fontSize = 14.sp, fontFamily = MonoFont, color = colors.ink, fontWeight = FontWeight.Bold
                    )
                    StepButton("+") { onSetGrace((graceMinutes + 5).coerceIn(0, 60)) }
                }
            }
            Text(
                text = if (graceMinutes == 0) {
                    "No grace window: check-in and auto-mark only count during the class slot itself."
                } else {
                    "You can still be marked present up to ${graceMinutes} min after a class starts. If it's still unmarked by then, you'll get a \"Running late?\" reminder with a one-tap Mark present."
                },
                fontSize = 12.sp,
                color = colors.inkFaint,
                fontFamily = BodyFont,
                lineHeight = 17.sp,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))
            DividerSoft()
            Spacer(modifier = Modifier.height(12.dp))
            SettingRow("Auto-mark in the background") {
                Switch(
                    checked = background,
                    onCheckedChange = {
                        SanctuaryHaptics.tick(haptic)
                        onToggleBackground(it)
                    }
                )
            }
            Text(
                text = if (background) {
                    "On: RollCall marks you present automatically when you arrive, even if the app is closed. Needs \"Allow all the time\" location and may use a little more battery."
                } else {
                    "Off: open the app and use the one-tap check-in on Today. No background location, easiest on battery."
                },
                fontSize = 12.sp,
                color = colors.inkFaint,
                fontFamily = BodyFont,
                lineHeight = 17.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
            if (background) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(onClick = {
                    SanctuaryHaptics.tick(haptic)
                    onImproveReliability()
                }) { Text("Improve background reliability") }
                Text(
                    text = "Some phones aggressively stop background apps. Allowing unrestricted battery use keeps arrivals from being missed. Geofences already run in a low-power mode, so this stays light.",
                    fontSize = 11.sp,
                    color = colors.inkFaint,
                    fontFamily = BodyFont,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }

    renaming?.let { loc ->
        var name by remember(loc.id) { mutableStateOf(loc.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename place") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdateLocation(loc.copy(name = name.trim().ifBlank { loc.name }))
                        renaming = null
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun StepButton(symbol: String, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(colors.surfaceMuted)
            .clickable {
                SanctuaryHaptics.tick(haptic)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Text(symbol, fontSize = 16.sp, color = colors.inkDim)
    }
}

@Composable
private fun SettingsCategory(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceMuted)
                .clickable {
                    SanctuaryHaptics.tick(haptic)
                    onToggle()
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 15.sp, color = colors.ink, fontWeight = FontWeight.Bold, fontFamily = BodyFont)
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        fontSize = 12.sp,
                        color = colors.inkFaint,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = colors.inkDim
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 10.dp)) { content() }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DataManagementCard(
    backupFrequency: String,
    lastAutoBackupAt: Long,
    encrypted: Boolean,
    onSetFrequency: (String) -> Unit,
    onSetPassphrase: (String) -> Unit,
    onRemovePassphrase: () -> Unit,
    onBackupNow: () -> Unit,
    onRestoreStk: () -> Unit,
    onExportFile: () -> Unit,
    onImportFile: () -> Unit,
    onImportCalendar: () -> Unit,
    onReset: (ResetScope) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var passphraseInput by remember { mutableStateOf("") }
    var showPassphraseField by remember { mutableStateOf(false) }
    BentoCard {
        Text(
            text = "YOUR DATA",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Automatic local backups, file export/import, and per-section resets.",
            fontSize = 13.sp,
            color = colors.inkDim,
            fontFamily = BodyFont,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 8.dp, bottom = 14.dp)
        )

        // --- Automatic .stk backup ---
        Text(
            text = "Local backup frequency",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "off" to "Off",
                "daily" to "Daily",
                "3days" to "Every 3 days",
                "weekly" to "Weekly"
            ).forEach { (key, label) ->
                FilterChip(
                    selected = backupFrequency == key,
                    onClick = {
                        SanctuaryHaptics.tick(haptic)
                        onSetFrequency(key)
                    },
                    label = { Text(label) }
                )
            }
        }
        val backupAgo = when {
            lastAutoBackupAt <= 0L -> "No local backup yet."
            else -> {
                val days = ((System.currentTimeMillis() - lastAutoBackupAt) / 86_400_000L).toInt()
                when (days) {
                    0 -> "Last local backup: today."
                    else -> "Last local backup: $days day${if (days == 1) "" else "s"} ago."
                }
            }
        }
        Text(
            text = "$backupAgo Saved to Downloads/RollCall/rollcall_backup.stk (integrity-hashed, overwritten each time, survives reinstalls).",
            fontSize = 12.sp,
            color = colors.inkFaint,
            fontFamily = BodyFont,
            lineHeight = 17.sp,
            modifier = Modifier.padding(top = 10.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = {
                SanctuaryHaptics.success(haptic)
                onBackupNow()
            }) { Text("Back up now") }
            OutlinedButton(onClick = {
                SanctuaryHaptics.tick(haptic)
                onRestoreStk()
            }) { Text("Restore from backup") }
        }

        // --- Encryption (passphrase + AES-256-GCM) ---
        Spacer(modifier = Modifier.height(16.dp))
        SettingRow("Encrypt backups") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (encrypted) "On" else "Off",
                    fontSize = 13.sp,
                    color = if (encrypted) Sage else colors.inkFaint,
                    fontFamily = MonoFont,
                    modifier = Modifier.padding(end = 10.dp)
                )
                TextButton(onClick = {
                    SanctuaryHaptics.tick(haptic)
                    if (encrypted) onRemovePassphrase() else showPassphraseField = !showPassphraseField
                }) { Text(if (encrypted) "Remove" else "Set passphrase") }
            }
        }
        if (encrypted) {
            Text(
                text = "Backups are locked with AES-256. You'll need this passphrase to restore on a new device — it can't be recovered.",
                fontSize = 12.sp,
                color = colors.inkFaint,
                fontFamily = BodyFont,
                lineHeight = 17.sp
            )
        }
        if (!encrypted && showPassphraseField) {
            OutlinedTextField(
                value = passphraseInput,
                onValueChange = { passphraseInput = it },
                singleLine = true,
                label = { Text("Choose a passphrase") },
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
            Text(
                text = "Keep it safe — there's no way to recover an encrypted backup without it.",
                fontSize = 11.sp,
                color = colors.warn,
                modifier = Modifier.padding(top = 6.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            FilledTonalButton(
                onClick = {
                    SanctuaryHaptics.success(haptic)
                    onSetPassphrase(passphraseInput)
                    passphraseInput = ""
                    showPassphraseField = false
                },
                enabled = passphraseInput.trim().length >= 4
            ) { Text("Enable encryption") }
        }

        Spacer(modifier = Modifier.height(18.dp))
        DividerSoft()
        Spacer(modifier = Modifier.height(18.dp))

        // --- File export / import ---
        Text(
            text = "Backup files",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = Sage,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Save or load a portable .json you can move between devices.",
            fontSize = 12.sp,
            color = colors.inkFaint,
            fontFamily = BodyFont,
            lineHeight = 17.sp,
            modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                SanctuaryHaptics.tick(haptic)
                onExportFile()
            }) { Text("Export to file") }
            OutlinedButton(onClick = {
                SanctuaryHaptics.tick(haptic)
                onImportFile()
            }) { Text("Import from file") }
            OutlinedButton(onClick = {
                SanctuaryHaptics.tick(haptic)
                onImportCalendar()
            }) { Text("Import calendar (.ics)") }
        }

        Spacer(modifier = Modifier.height(18.dp))
        DividerSoft()
        Spacer(modifier = Modifier.height(18.dp))

        // --- Resets ---
        Text(
            text = "Reset data",
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = colors.warn,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Clear a single section, or everything. Each asks for confirmation first.",
            fontSize = 12.sp,
            color = colors.inkFaint,
            fontFamily = BodyFont,
            lineHeight = 17.sp,
            modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "Attendance" to ResetScope.Attendance,
                "Tasks" to ResetScope.Tasks,
                "Habits" to ResetScope.Habits,
                "Focus" to ResetScope.Focus,
                "Journal" to ResetScope.Journal,
                "Everything" to ResetScope.AllContent
            ).forEach { (label, scope) ->
                OutlinedButton(onClick = {
                    SanctuaryHaptics.tick(haptic)
                    onReset(scope)
                }) { Text(label) }
            }
        }
    }
}

@Composable
private fun SettingRow(label: String, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val isDark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable {
                SanctuaryHaptics.tick(haptic)
                onClick()
            } else Modifier)
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            color = colors.ink,
            fontFamily = BodyFont
        )
        content()
    }
}

@Composable
private fun DividerSoft() {
    val isDark = isSystemInDarkTheme()
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.surfaceMuted))
}

@Composable
private fun TargetInput(value: Int, onChange: (Int) -> Unit) {
    var text by remember(value) { mutableStateOf(value.toString()) }
    val isDark = isSystemInDarkTheme()
    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(
            value = text,
            onValueChange = { new ->
                val filtered = new.filter { it.isDigit() }.take(3)
                text = filtered
                filtered.toIntOrNull()?.let { onChange(it.coerceIn(0, 100)) }
            },
            textStyle = TextStyle(
                color = colors.ink,
                fontFamily = MonoFont,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.End
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            cursorBrush = SolidColor(Sage),
            modifier = Modifier.width(46.dp)
        )
        Text(
            text = " %",
            fontFamily = MonoFont,
            fontSize = 16.sp,
            color = colors.ink
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerField(dateKey: String, label: String? = null, onDateSelected: (String) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    val isDark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    val displayText = if (dateKey.isEmpty()) (label ?: "Set date") else prettyDate(dateKey)

    Text(
        text = displayText,
        fontFamily = MonoFont,
        fontSize = 14.sp,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable {
            SanctuaryHaptics.tick(haptic)
            showPicker = true
        },
        fontWeight = FontWeight.Bold
    )

    if (showPicker) {
        val initialMillis = if (dateKey.isNotEmpty()) {
            val parts = dateKey.split("-").map { it.toInt() }
            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
            utcCal.set(parts[0], parts[1] - 1, parts[2], 0, 0, 0)
            utcCal.set(Calendar.MILLISECOND, 0)
            utcCal.timeInMillis
        } else System.currentTimeMillis()

        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    SanctuaryHaptics.success(haptic)
                    pickerState.selectedDateMillis?.let { millis ->
                        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
                        utcCal.timeInMillis = millis
                        val key = String.format(
                            Locale.US, "%04d-%02d-%02d",
                            utcCal.get(Calendar.YEAR), utcCal.get(Calendar.MONTH) + 1, utcCal.get(Calendar.DAY_OF_MONTH)
                        )
                        onDateSelected(key)
                    }
                    showPicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = {
                SanctuaryHaptics.neutral(haptic)
                showPicker = false
            }) { Text("Cancel") } },
            colors = DatePickerDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) { DatePicker(state = pickerState) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WidgetInfoRow(name: String, desc: String) {
    val isDark = isSystemInDarkTheme()
    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        Text(
            text = name,
            fontSize = 15.sp,
            color = colors.ink,
            fontWeight = FontWeight.SemiBold,
            fontFamily = BodyFont
        )
        Text(
            text = desc,
            fontSize = 13.sp,
            color = colors.inkDim,
            modifier = Modifier.padding(top = 4.dp),
            lineHeight = 18.sp,
            fontFamily = BodyFont
        )
    }
}

@Composable
private fun OutlinedActionButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val isDark = isSystemInDarkTheme()
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, colors.surfaceMuted, RoundedCornerShape(12.dp))
            .clickable {
                SanctuaryHaptics.tick(haptic)
                onClick()
            }
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            color = colors.ink,
            textAlign = TextAlign.Center,
            fontFamily = BodyFont,
            fontWeight = FontWeight.Medium
        )
    }
}
