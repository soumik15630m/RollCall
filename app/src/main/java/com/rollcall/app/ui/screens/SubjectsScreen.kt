package com.rollcall.app.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rollcall.app.R
import com.rollcall.app.data.computeConducted
import com.rollcall.app.data.pctOf
import com.rollcall.app.data.toneForPct
import com.rollcall.app.model.subjectName
import com.rollcall.app.ui.components.BentoCard
import com.rollcall.app.ui.components.EmptyState
import com.rollcall.app.ui.components.academicShimmer
import com.rollcall.app.ui.components.rememberAcademicShimmerOffset
import com.rollcall.app.ui.theme.*
import com.rollcall.app.viewmodel.AttendanceViewModel

@OptIn(ExperimentalMaterial3AdaptiveApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SubjectsScreen(
    viewModel: AttendanceViewModel,
    onOpenSubject: (String) -> Unit, // Legacy for single pane navigation if needed
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    embedded: Boolean = false
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isPerfectWeek by viewModel.isPerfectWeek.collectAsStateWithLifecycle()

    // When embedded inside Sanctuary's vertical scroll, the ListDetailPaneScaffold cannot be used
    // (it fills available height, which is infinite in a scroll and crashes at measure). Render the
    // wrap-height list directly and defer detail navigation to the host via [onOpenSubject].
    if (embedded) {
        SubjectsList(
            viewModel = viewModel,
            isPerfectWeek = isPerfectWeek,
            onSubjectClick = onOpenSubject,
            sharedTransitionScope = sharedTransitionScope,
            animatedVisibilityScope = animatedVisibilityScope
        )
        return
    }

    val navigator = rememberListDetailPaneScaffoldNavigator<String>()

    ListDetailPaneScaffold(
        directive = navigator.scaffoldDirective,
        value = navigator.scaffoldValue,
        listPane = {
            AnimatedPane {
                SubjectsList(
                    viewModel = viewModel,
                    isPerfectWeek = isPerfectWeek,
                    onSubjectClick = { sid ->
                        navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, sid)
                    },
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope
                )
            }
        },
        detailPane = {
            AnimatedPane {
                navigator.currentDestination?.content?.let { sid ->
                    SubjectDetailScreen(
                        viewModel = viewModel,
                        subjectId = sid,
                        onBack = {
                            navigator.navigateBack()
                        },
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope
                    )
                }
            }
        }
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SubjectsList(
    viewModel: AttendanceViewModel,
    isPerfectWeek: Boolean,
    onSubjectClick: (String) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val subjectTotals by viewModel.subjectTotals.collectAsStateWithLifecycle()
    val isFocusRunning by viewModel.isFocusRunning.collectAsStateWithLifecycle()
    val focusSubjectId = viewModel.focusSubjectId

    val subjectIds = state.subjects.map { it.id }.sortedBy { state.subjectName(it) }
    val isDark = isSystemInDarkTheme()
    val shimmerOffset = rememberAcademicShimmerOffset()

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        if (subjectIds.isEmpty()) {
            EmptyState(text = stringResource(R.string.no_attendance_recorded))
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                subjectIds.forEach { sid ->
                    val cd = subjectTotals[sid] ?: com.rollcall.app.data.SubjectTotals()
                    val pct = pctOf(cd.attended, cd.conducted)
                    val color = toneForPct(cd.conducted, pct, state.settings.target).toColor(colors)

                    val isStudying = isFocusRunning && focusSubjectId == sid

                    with(sharedTransitionScope) {
                        BentoCard(
                            onClick = { onSubjectClick(sid) },
                            border = when {
                                isStudying -> androidx.compose.foundation.BorderStroke(2.dp, Sage)
                                isPerfectWeek -> androidx.compose.foundation.BorderStroke(2.dp, GoldLeaf)
                                else -> null
                            },
                            modifier = Modifier.sharedElement(
                                rememberSharedContentState(key = "subject-card-$sid"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = state.subjectName(sid),
                                        fontSize = 18.sp,
                                        color = colors.ink,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = BodyFont,
                                        modifier = Modifier
                                            .sharedElement(
                                                rememberSharedContentState(key = "subject-name-$sid"),
                                                animatedVisibilityScope = animatedVisibilityScope
                                            )
                                            .then(if (isPerfectWeek) Modifier.academicShimmer { shimmerOffset.value } else Modifier)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.7f)
                                            .height(4.dp)
                                            .background(colors.surfaceMuted, RoundedCornerShape(2.dp))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(fraction = (pct / 100.0).toFloat().coerceIn(0f, 1f))
                                                .height(4.dp)
                                                .background(color, RoundedCornerShape(2.dp))
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${pct.toInt()}%",
                                        fontFamily = MonoFont,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = color
                                    )
                                    Text(
                                        text = "${cd.attended}/${cd.conducted}",
                                        fontSize = 12.sp,
                                        color = colors.inkFaint,
                                        fontFamily = MonoFont
                                    )
                                }
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = colors.inkFaint,
                                    modifier = Modifier.padding(start = 12.dp).size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
