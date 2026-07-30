package com.rollcall.app.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollcall.app.ui.util.SanctuaryHaptics
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import com.rollcall.app.R
import com.rollcall.app.ui.components.SearchHub
import com.rollcall.app.ui.components.GoldenHaze
import com.rollcall.app.ui.onboarding.OnboardingScreen
import com.rollcall.app.ui.onboarding.StartupSplashScreen
import com.rollcall.app.ui.LocalSessionSwipeOffset
import com.rollcall.app.ui.screens.*
import com.rollcall.app.ui.theme.CalmMotion
import com.rollcall.app.ui.theme.LocalReducedMotion
import com.rollcall.app.ui.theme.*
import com.rollcall.app.viewmodel.AttendanceViewModel

sealed class Screen(val route: String, val labelRes: Int, val icon: ImageVector) {
    object Home : Screen("home", R.string.tab_home, Icons.Default.Home)
    object Today : Screen("today", R.string.tab_today, Icons.Default.Today)
    object Tasks : Screen("tasks?subjectId={subjectId}", R.string.tab_tasks, Icons.Default.Checklist) {
        fun routeFor(subjectId: String? = null): String {
            return if (subjectId.isNullOrBlank()) "tasks?subjectId=" else "tasks?subjectId=$subjectId"
        }
    }
    object Focus : Screen("focus", R.string.tab_focus, Icons.Default.Timer)
    object Rituals : Screen("rituals", R.string.tab_rituals, Icons.Default.Spa)
    object Sanctuary : Screen("sanctuary", R.string.tab_sanctuary, Icons.AutoMirrored.Filled.LibraryBooks)
    object Calendar : Screen("calendar/{mode}", R.string.tab_calendar, Icons.Default.CalendarMonth)
    object Routine : Screen("routine", R.string.tab_subjects, Icons.Default.Settings)
    object SubjectSchedule : Screen("subject_schedule/{subjectId}", R.string.tab_subjects, Icons.Default.Schedule)
}

private enum class LaunchPhase {
    Splash,
    Onboarding,
    App
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun RollCallApp() {
    val viewModel: AttendanceViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val subjectTotals by viewModel.subjectTotals.collectAsStateWithLifecycle()
    val shouldShowOnboarding by viewModel.shouldShowOnboarding.collectAsStateWithLifecycle()
    val preferencesLoaded by viewModel.preferencesLoaded.collectAsStateWithLifecycle()
    val defaultOpeningScreen by viewModel.defaultOpeningScreen.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    var showSearch by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    val isDark = isSystemInDarkTheme()
    var launchPhase by remember { mutableStateOf(LaunchPhase.Splash) }
    var openingRouteApplied by remember { mutableStateOf(false) }

    var inkRippleSubjectId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.inkRippleTrigger.collect { subjectId ->
            inkRippleSubjectId = subjectId
            kotlinx.coroutines.delay(2000)
            inkRippleSubjectId = null
        }
    }

    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        viewModel.dangerTrigger.collect {
            SanctuaryHaptics.danger(haptic)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.focusHeartbeat.collect {
            SanctuaryHaptics.heartbeat(haptic)
        }
    }

    val reducedMotion by viewModel.reducedMotion.collectAsStateWithLifecycle()
    LaunchedEffect(preferencesLoaded, reducedMotion, shouldShowOnboarding) {
        if (preferencesLoaded && launchPhase == LaunchPhase.Splash) {
            kotlinx.coroutines.delay(if (reducedMotion) 600L else 1000L)
            launchPhase = if (shouldShowOnboarding) LaunchPhase.Onboarding else LaunchPhase.App
        }
    }

    AnimatedContent(
        targetState = launchPhase,
        transitionSpec = {
            (fadeIn(animationSpec = tween(420, easing = CalmMotion.EaseSoft)) +
                scaleIn(initialScale = 0.985f, animationSpec = tween(420, easing = CalmMotion.EaseSoft)))
                .togetherWith(
                    fadeOut(animationSpec = tween(260, easing = CalmMotion.EaseSoft)) +
                        scaleOut(targetScale = 1.01f, animationSpec = tween(260, easing = CalmMotion.EaseSoft))
                )
        },
        label = "launch_phase_transition"
    ) { phase ->
        when (phase) {
            LaunchPhase.Splash -> StartupSplashScreen()
            LaunchPhase.Onboarding -> OnboardingScreen(onComplete = { name, target ->
                viewModel.updateTarget(target)
                viewModel.setSanctuaryName(name)
                viewModel.setOnboardingShown()
                launchPhase = LaunchPhase.App
            })
            LaunchPhase.App -> {
        LaunchedEffect(launchPhase) {
            if (!openingRouteApplied) {
                openingRouteApplied = true
                val route = openingRouteFor(defaultOpeningScreen)
                if (route != Screen.Home.route) {
                    navController.navigate(route) {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        }
        val rituals by viewModel.rituals.collectAsStateWithLifecycle()
        val routine by viewModel.routine.collectAsStateWithLifecycle()
        val attendance by viewModel.attendance.collectAsStateWithLifecycle()
        val holidays by viewModel.holidays.collectAsStateWithLifecycle()

        // Re-evaluate the night-time glow roughly every minute so it can turn on/off with
        // the clock, not only when attendance/ritual state happens to change.
        var minuteTick by remember { mutableStateOf(0) }
        LaunchedEffect(Unit) {
            while (true) {
                kotlinx.coroutines.delay(60_000L)
                minuteTick++
            }
        }
        val synergyGlow by remember(rituals, routine, attendance, minuteTick) {
            derivedStateOf {
                val now = java.time.LocalTime.now()
                val isNight = now.isAfter(java.time.LocalTime.of(21, 0))
                val today = com.rollcall.app.data.todayKey()
                val dayKey = com.rollcall.app.data.dayKeyFromDateKey(today)

                val scheduled = routine[dayKey]?.filter { it.subjectId.isNotEmpty() } ?: emptyList()
                val marksToday = attendance[today] ?: emptyMap()

                val allMarked = scheduled.isNotEmpty() && scheduled.all { marksToday.containsKey(it.id) }
                val allRitualsDone = rituals.isNotEmpty() && rituals.all { it.isDone }

                isNight && allMarked && allRitualsDone
            }
        }

        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route
        val currentMainRoute = currentSessionRoute(currentRoute)
        val mainTabs = mainSessionRoutes
        val scope = rememberCoroutineScope()
        var swipePreviewRoute by remember { mutableStateOf<String?>(null) }
        // Driven imperatively during drag and settled with animateTo — its value is read
        // only inside graphicsLayer/draw lambdas, so swiping never recomposes the shell.
        val swipeOffset = remember { Animatable(0f) }
        val swipeOffsetState = remember { derivedStateOf { swipeOffset.value } }
        var previousMainRoute by remember { mutableStateOf<String?>(currentMainRoute) }
        var handoffPulse by remember { mutableStateOf(0) }
        var handoffDirection by remember { mutableStateOf(AnimatedContentTransitionScope.SlideDirection.Left) }

        LaunchedEffect(currentMainRoute) {
            if (currentMainRoute != null && currentMainRoute != previousMainRoute) {
                handoffDirection = sessionDirection(previousMainRoute, currentMainRoute)
                handoffPulse += 1
                previousMainRoute = currentMainRoute
                kotlinx.coroutines.delay(160)
                if (handoffPulse > 0) handoffPulse = 0
            }
        }

        CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
            CompositionLocalProvider(LocalSessionSwipeOffset provides swipeOffsetState) {
                SharedTransitionLayout {
                    Scaffold(
                        bottomBar = {
                            if (currentRoute in mainTabs) {
                                FloatingIsland(navController, synergyGlow)
                            }
                        },
                        containerColor = Color.Transparent
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (isDark) Modifier.background(DarkBackdrop)
                                    else Modifier.background(MaterialTheme.colorScheme.background)
                                )
                                .padding(bottom = innerPadding.calculateBottomPadding())
                                .graphicsLayer {
                                    val o = swipeOffset.value
                                    translationX = o
                                    val scale = 1f - (kotlin.math.abs(o) / 24000f).coerceAtMost(0.012f)
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .pointerInput(currentMainRoute, showSearch, showSettingsSheet) {
                                    // One gesture loop that locks to a single axis after touch slop, so
                                    // horizontal tab-swipe and vertical pull-to-search never fight each
                                    // other (or inner scrolling) on diagonal drags.
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        var dragTotal = 0f
                                        var axis = 0 // 0 = undecided, 1 = horizontal, 2 = vertical
                                        var searchTriggered = false
                                        val slop = viewConfiguration.touchSlop
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) break
                                            if (axis == 0) {
                                                val dx = change.position.x - down.position.x
                                                val dy = change.position.y - down.position.y
                                                if (kotlin.math.abs(dx) > slop || kotlin.math.abs(dy) > slop) {
                                                    axis = if (kotlin.math.abs(dx) > kotlin.math.abs(dy)) 1 else 2
                                                }
                                            }
                                            when (axis) {
                                                1 -> {
                                                    val delta = change.positionChange().x
                                                    if (delta != 0f) change.consume()
                                                    dragTotal += delta
                                                    val route = currentMainRoute
                                                    if (route != null) {
                                                        val currentIndex = mainSessionRoutes.indexOf(route)
                                                        val previewIndex = if (dragTotal > 0) currentIndex + 1 else currentIndex - 1
                                                        val preview = mainSessionRoutes.getOrNull(previewIndex)
                                                        if (preview != swipePreviewRoute) swipePreviewRoute = preview
                                                    }
                                                    val resistance = dragTotal / (1f + (kotlin.math.abs(dragTotal) / 280f))
                                                    scope.launch { swipeOffset.snapTo(resistance * 0.75f) }
                                                }
                                                2 -> {
                                                    // Only open search if a child (e.g. a scrolling list) hasn't
                                                    // already claimed the vertical drag.
                                                    val dyTotal = change.position.y - down.position.y
                                                    if (!searchTriggered && !change.isConsumed &&
                                                        dyTotal > 80f && !showSearch && !showSettingsSheet
                                                    ) {
                                                        searchTriggered = true
                                                        change.consume()
                                                        showSearch = true
                                                        SanctuaryHaptics.neutral(haptic)
                                                    }
                                                }
                                            }
                                        }
                                        if (axis == 1) {
                                            if (!showSearch && !showSettingsSheet) {
                                                val route = currentMainRoute
                                                val nextRoute = route?.let {
                                                    val currentIndex = mainSessionRoutes.indexOf(it)
                                                    val nextIndex = if (dragTotal > 0) currentIndex + 1 else currentIndex - 1
                                                    mainSessionRoutes.getOrNull(nextIndex)
                                                }
                                                if (route != null && kotlin.math.abs(dragTotal) >= 120f && nextRoute != null && nextRoute != route) {
                                                    SanctuaryHaptics.tick(haptic)
                                                    navigateTo(navController, nextRoute)
                                                }
                                            }
                                            swipePreviewRoute = null
                                            scope.launch {
                                                swipeOffset.animateTo(0f, tween(220, easing = CalmMotion.EaseSoft))
                                            }
                                        }
                                    }
                                }
                        ) {
                            AppNavigation(
                                navController = navController,
                                viewModel = viewModel,
                                sharedTransitionScope = this@SharedTransitionLayout,
                                onOpenSettingsSheet = { showSettingsSheet = true }
                            )

                            if (synergyGlow) {
                                GoldenHaze()
                            }

                            SessionHandoffVeil(
                                pulse = handoffPulse,
                                direction = handoffDirection
                            )

                            if (swipePreviewRoute != null) {
                                SwipePreviewBanner(
                                    route = swipePreviewRoute!!,
                                    progressProvider = { (kotlin.math.abs(swipeOffset.value) / 96f).coerceIn(0f, 1f) }
                                )
                            }

                            if (showSearch) {
                                SearchHub(
                                    onCommand = { cmd ->
                                        when (cmd) {
                                            "today" -> navController.navigate(Screen.Today.route)
                                            "tasks" -> navController.navigate(Screen.Tasks.routeFor())
                                            "focus" -> navController.navigate(Screen.Focus.route)
                                            "rituals" -> navController.navigate(Screen.Rituals.route)
                                            "settings" -> showSettingsSheet = true
                                        }
                                    },
                                    onDismiss = { showSearch = false }
                                )
                            }

                            inkRippleSubjectId?.let { id ->
                                val subjectName = state.subjects.find { it.id == id }?.name ?: ""
                                InkRippleOverlay(subjectName = subjectName)
                            }
                        }
                    }
                }
            }
        }

        if (showSettingsSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showSettingsSheet = false },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface,
                dragHandle = { BottomSheetDefaults.DragHandle(color = if (isDark) InkFaintDark else InkFaint) }
            ) {
                SettingsSheetContent(
                    viewModel = viewModel,
                    onOpenRoutine = {
                        showSettingsSheet = false
                        navController.navigate(Screen.Routine.route)
                    },
                    currentRoute = currentRoute
                )
    }
}

}

}

}

}

@Composable
private fun SessionHandoffVeil(
    pulse: Int,
    direction: AnimatedContentTransitionScope.SlideDirection
) {
    val visible = pulse > 0
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(220, easing = CalmMotion.EaseSoft),
        label = "session_handoff_alpha"
    )
    if (!visible && alpha <= 0.01f) return

    val edgeBrush = when (direction) {
        AnimatedContentTransitionScope.SlideDirection.Left -> Brush.horizontalGradient(
            listOf(
                Sage.copy(alpha = 0.18f),
                Color.Transparent,
                Color.Transparent
            )
        )
        AnimatedContentTransitionScope.SlideDirection.Right -> Brush.horizontalGradient(
            listOf(
                Color.Transparent,
                Color.Transparent,
                Sage.copy(alpha = 0.18f)
            )
        )
        else -> Brush.radialGradient(
            listOf(Sage.copy(alpha = 0.14f), Color.Transparent)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(alpha)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.04f))
        )
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(240.dp)
                .graphicsLayer {
                    scaleX = 1f + (0.04f * alpha)
                    scaleY = 1f + (0.04f * alpha)
                }
                .background(edgeBrush, CircleShape)
        )
    }
}

@Composable
private fun SwipePreviewBanner(route: String, progressProvider: () -> Float) {
    val description = when (route) {
        Screen.Home.route -> "Home summary"
        Screen.Today.route -> "Attendance ledger"
        Screen.Tasks.route -> "Task control room"
        Screen.Focus.route -> "Focus sanctuary"
        Screen.Rituals.route -> "Habit garden"
        Screen.Sanctuary.route -> "Sanctuary"
        else -> "Session"
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 60.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            tonalElevation = 6.dp,
            modifier = Modifier
                .graphicsLayer { alpha = progressProvider() } // live offset read in draw phase
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Sage)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Release to open $description",
                    fontSize = 12.sp,
                    color = Ink,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun InkRippleOverlay(subjectName: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Sage.copy(alpha = 0.8f))
            .padding(40.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "COURSE COMPLETE",
                fontSize = 12.sp,
                letterSpacing = 3.sp,
                color = Oatmeal,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = subjectName,
                fontSize = 34.sp,
                color = Oatmeal,
                fontFamily = DisplayFont,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun AppNavigation(
    navController: NavHostController,
    viewModel: AttendanceViewModel,
    sharedTransitionScope: SharedTransitionScope,
    onOpenSettingsSheet: () -> Unit
) {
    NavHost(navController, startDestination = Screen.Home.route) {
        composable(
            route = Screen.Home.route,
            enterTransition = sessionEnterTransition(),
            exitTransition = sessionExitTransition(),
            popEnterTransition = sessionPopEnterTransition(),
            popExitTransition = sessionPopExitTransition()
        ) {
            HomeScreen(
                viewModel = viewModel,
                onNavigateToFocus = {
                    navController.navigate(Screen.Focus.route) {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onOpenTasks = { navController.navigate(Screen.Tasks.routeFor()) },
                onOpenRituals = { navController.navigate(Screen.Rituals.route) },
                onOpenSettings = onOpenSettingsSheet,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = this
            )
        }
        composable(
            route = Screen.Today.route,
            enterTransition = sessionEnterTransition(),
            exitTransition = sessionExitTransition(),
            popEnterTransition = sessionPopEnterTransition(),
            popExitTransition = sessionPopExitTransition()
        ) {
            TodayScreen(
                viewModel,
                onOpenCalendar = { navController.navigate("calendar/LEDGER") },
                onOpenTasks = { subjectId ->
                    navController.navigate(Screen.Tasks.routeFor(subjectId))
                },
                onOpenSettings = onOpenSettingsSheet,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = this
            )
        }
        composable(
            route = Screen.Tasks.route,
            arguments = listOf(navArgument("subjectId") {
                type = NavType.StringType
                defaultValue = ""
            }),
            enterTransition = sessionEnterTransition(),
            exitTransition = sessionExitTransition(),
            popEnterTransition = sessionPopEnterTransition(),
            popExitTransition = sessionPopExitTransition()
        ) { backStackEntry ->
            val subjectId = backStackEntry.arguments?.getString("subjectId").orEmpty().ifBlank { null }
            TasksScreen(
                viewModel,
                onOpenCalendar = { navController.navigate("calendar/TACTICAL") },
                initialSubjectFilter = subjectId,
                onOpenSettings = onOpenSettingsSheet,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = this
            )
        }
        composable(
            route = Screen.Focus.route,
            enterTransition = sessionEnterTransition(),
            exitTransition = sessionExitTransition(),
            popEnterTransition = sessionPopEnterTransition(),
            popExitTransition = sessionPopExitTransition()
        ) { FocusScreen(
                viewModel,
                onOpenSettings = onOpenSettingsSheet,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = this
            ) }
        composable(
            route = Screen.Rituals.route,
            enterTransition = sessionEnterTransition(),
            exitTransition = sessionExitTransition(),
            popEnterTransition = sessionPopEnterTransition(),
            popExitTransition = sessionPopExitTransition()
        ) {
            RitualsScreen(
                viewModel,
                onOpenCalendar = { navController.navigate("calendar/SPIRIT") },
                onOpenSettings = onOpenSettingsSheet,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = this
            )
        }
        composable(
            route = Screen.Calendar.route,
            arguments = listOf(navArgument("mode") { type = NavType.StringType; defaultValue = "LEDGER" }),
            enterTransition = sessionEnterTransition(),
            exitTransition = sessionExitTransition(),
            popEnterTransition = sessionPopEnterTransition(),
            popExitTransition = sessionPopExitTransition()
        ) { backStackEntry ->
            val mode = backStackEntry.arguments?.getString("mode") ?: "LEDGER"
            CalendarScreen(
                viewModel,
                mode,
                onOpenSettings = onOpenSettingsSheet,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = this
            )
        }
        composable(
            route = Screen.Sanctuary.route,
            enterTransition = sessionEnterTransition(),
            exitTransition = sessionExitTransition(),
            popEnterTransition = sessionPopEnterTransition(),
            popExitTransition = sessionPopExitTransition()
        ) {
            SanctuaryScreen(
                viewModel = viewModel,
                onOpenRoutine = { navController.navigate(Screen.Routine.route) },
                onOpenSettings = onOpenSettingsSheet,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = this
            )
        }
        composable(
            route = Screen.Routine.route,
            enterTransition = sessionEnterTransition(),
            exitTransition = sessionExitTransition(),
            popEnterTransition = sessionPopEnterTransition(),
            popExitTransition = sessionPopExitTransition()
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp).statusBarsPadding()) {
                RoutineScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenSubject = { sid -> navController.navigate("subject_schedule/$sid") }
                )
            }
        }
        composable(
            route = Screen.SubjectSchedule.route,
            arguments = listOf(navArgument("subjectId") { type = NavType.StringType }),
            enterTransition = sessionEnterTransition(),
            exitTransition = sessionExitTransition(),
            popEnterTransition = sessionPopEnterTransition(),
            popExitTransition = sessionPopExitTransition()
        ) { backStackEntry ->
            val subjectId = backStackEntry.arguments?.getString("subjectId") ?: ""
            Box(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp).statusBarsPadding()) {
                SubjectScheduleScreen(
                    viewModel = viewModel,
                    subjectId = subjectId,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

private fun sessionEnterTransition(): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    val slideDirection = sessionDirection(initialState.destination.route, targetState.destination.route)
    fadeIn(animationSpec = tween(180, easing = CalmMotion.EaseSoft)) +
        scaleIn(
            initialScale = 0.992f,
            animationSpec = tween(180, easing = CalmMotion.EaseSoft)
        ) +
        slideIntoContainer(
            towards = slideDirection,
            animationSpec = tween(160, easing = CalmMotion.EaseSoft)
        )
}

private fun sessionExitTransition(): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    val slideDirection = sessionDirection(initialState.destination.route, targetState.destination.route)
    fadeOut(animationSpec = tween(140, easing = CalmMotion.EaseSoft)) +
        scaleOut(
            targetScale = 1.004f,
            animationSpec = tween(140, easing = CalmMotion.EaseSoft)
        ) +
        slideOutOfContainer(
            towards = slideDirection,
            animationSpec = tween(160, easing = CalmMotion.EaseSoft)
        )
}

private fun sessionPopEnterTransition(): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    fadeIn(animationSpec = tween(160, easing = CalmMotion.EaseSoft)) +
        scaleIn(
            initialScale = 0.994f,
            animationSpec = tween(160, easing = CalmMotion.EaseSoft)
        ) +
        slideIntoContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.Right,
            animationSpec = tween(160, easing = CalmMotion.EaseSoft)
        )
}

private fun sessionPopExitTransition(): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    fadeOut(animationSpec = tween(140, easing = CalmMotion.EaseSoft)) +
        scaleOut(
            targetScale = 1.002f,
            animationSpec = tween(140, easing = CalmMotion.EaseSoft)
        ) +
        slideOutOfContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.Right,
            animationSpec = tween(160, easing = CalmMotion.EaseSoft)
        )
}

private val mainSessionRoutes = listOf(
    Screen.Today.route,
    Screen.Tasks.route,
    Screen.Home.route,
    Screen.Focus.route,
    Screen.Rituals.route,
    Screen.Sanctuary.route
)

private fun currentSessionRoute(route: String?): String? = when {
    route == Screen.Home.route -> Screen.Home.route
    route == Screen.Today.route -> Screen.Today.route
    route?.startsWith("tasks") == true -> Screen.Tasks.route
    route == Screen.Focus.route -> Screen.Focus.route
    route == Screen.Rituals.route -> Screen.Rituals.route
    route == Screen.Sanctuary.route -> Screen.Sanctuary.route
    else -> null
}

private fun sessionDirection(
    initialRoute: String?,
    targetRoute: String?
): AnimatedContentTransitionScope.SlideDirection {
    val initialIndex = mainSessionRoutes.indexOf(currentSessionRoute(initialRoute))
    val targetIndex = mainSessionRoutes.indexOf(currentSessionRoute(targetRoute))
    if (initialIndex == -1 || targetIndex == -1 || initialIndex == targetIndex) {
        return AnimatedContentTransitionScope.SlideDirection.Left
    }
    return if (targetIndex > initialIndex) {
        AnimatedContentTransitionScope.SlideDirection.Left
    } else {
        AnimatedContentTransitionScope.SlideDirection.Right
    }
}

@Composable
private fun FloatingIsland(
    navController: NavHostController,
    synergyGlow: Boolean
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val isDark = isSystemInDarkTheme()
    val selectedIndex = mainSessionRoutes.indexOf(currentSessionRoute(currentRoute))

    val leftItems = listOf(Screen.Today, Screen.Tasks)
    val centerItem = Screen.Home
    val rightItems = listOf(Screen.Focus, Screen.Rituals)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            tonalElevation = 12.dp,
            shadowElevation = if (isDark) 0.dp else 8.dp,
            modifier = Modifier
                .then(if (synergyGlow) Modifier.shadow(16.dp, RoundedCornerShape(32.dp), spotColor = Sage, ambientColor = Sage) else Modifier)
                .border(
                    width = 1.dp,
                    color = if (synergyGlow) Sage else (if (isDark) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.05f)),
                    shape = RoundedCornerShape(32.dp)
                )
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .padding(8.dp)
                    .wrapContentWidth()
            ) {
                val navGap = 4.dp
                val tabWidth = 72.dp
                val centerWidth = 56.dp
                val targetOffset = when (selectedIndex) {
                    0 -> 0.dp
                    1 -> tabWidth + navGap
                    2 -> (tabWidth + navGap) * 2
                    3 -> (tabWidth + navGap) * 2 + centerWidth + navGap
                    4 -> (tabWidth + navGap) * 3 + centerWidth + navGap
                    5 -> (tabWidth + navGap) * 4 + centerWidth + navGap
                    else -> 0.dp
                }
                val pillOffset by animateDpAsState(
                    targetValue = targetOffset,
                    animationSpec = tween(CalmMotion.StandardDurationMs, easing = CalmMotion.EaseSoft),
                    label = "nav_pill_offset"
                )
                val pillWidth by animateDpAsState(
                    targetValue = if (selectedIndex == 2) centerWidth else tabWidth,
                    animationSpec = tween(CalmMotion.StandardDurationMs, easing = CalmMotion.EaseSoft),
                    label = "nav_pill_width"
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                        modifier = Modifier
                            .offset(x = pillOffset)
                            .width(pillWidth)
                            .height(48.dp)
                            .alpha(if (selectedIndex >= 0) 1f else 0f)
                    ) {}

                    Row(
                        modifier = Modifier
                            .padding(0.dp)
                            .wrapContentWidth(),
                        horizontalArrangement = Arrangement.spacedBy(navGap),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        leftItems.forEach { screen ->
                            IslandItem(
                                modifier = Modifier.width(tabWidth),
                                icon = screen.icon,
                                label = stringResource(screen.labelRes),
                                active = currentRoute == screen.route,
                                onClick = { navigateTo(navController, screen.route) }
                            )
                        }

                        Box(modifier = Modifier.width(centerWidth)) {
                            val active = currentRoute == centerItem.route
                            val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                            Surface(
                                shape = CircleShape,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable {
                                        SanctuaryHaptics.tick(haptic)
                                        navigateTo(navController, centerItem.route)
                                    },
                                contentColor = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                            ) {
                                Icon(
                                    imageVector = centerItem.icon,
                                    contentDescription = stringResource(centerItem.labelRes),
                                    modifier = Modifier.padding(12.dp).size(24.dp)
                                )
                            }
                        }

                        rightItems.forEach { screen ->
                            IslandItem(
                                modifier = Modifier.width(tabWidth),
                                icon = screen.icon,
                                label = stringResource(screen.labelRes),
                                active = currentRoute == screen.route,
                                onClick = { navigateTo(navController, screen.route) }
                            )
                        }
                    }
                }
        }
    }

}

}

private fun openingRouteFor(routeKey: String): String = when (routeKey) {
    "today" -> Screen.Today.route
    "tasks" -> Screen.Tasks.routeFor()
    "focus" -> Screen.Focus.route
    "rituals" -> Screen.Rituals.route
    "sanctuary" -> Screen.Sanctuary.route
    "home" -> Screen.Home.route
    else -> Screen.Home.route
}

private fun navigateTo(navController: NavHostController, route: String) {
    if (navController.currentDestination?.route != route) {
        navController.navigate(route) {
            popUpTo(navController.graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
}

@Composable
private fun IslandItem(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val contentColor by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primary else (if (isDark) InkFaintDark else InkFaint),
        animationSpec = tween(CalmMotion.StandardDurationMs, easing = CalmMotion.EaseCrisp),
        label = "island_item_color"
    )
    val bgColor by animateColorAsState(
        targetValue = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else Color.Transparent,
        animationSpec = tween(CalmMotion.StandardDurationMs, easing = CalmMotion.EaseCrisp),
        label = "island_item_bg"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(bgColor)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .height(44.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
        AnimatedVisibility(
            visible = active,
            enter = expandHorizontally(tween(CalmMotion.StandardDurationMs, easing = CalmMotion.EaseCrisp)) + fadeIn(animationSpec = CalmMotion.quickTween()),
            exit = shrinkHorizontally(tween(CalmMotion.StandardDurationMs, easing = CalmMotion.EaseCrisp)) + fadeOut(animationSpec = CalmMotion.quickTween())
        ) {
            Text(
                text = label.uppercase(),
                fontSize = 9.sp,
                color = contentColor,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp),
                fontFamily = BodyFont,
                letterSpacing = 1.sp
            )
        }
    }
}
