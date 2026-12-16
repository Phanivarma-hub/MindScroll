package com.dynobyte.mindscroll.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.intelligence.BaselineTrendFeedback
import com.dynobyte.mindscroll.intelligence.HabitAppBreakdown
import com.dynobyte.mindscroll.intelligence.HabitBaselineEngine
import com.dynobyte.mindscroll.intelligence.HabitBaselineHistoryEntry
import com.dynobyte.mindscroll.intelligence.HabitBaselineUiState
import com.dynobyte.mindscroll.intelligence.HabitDayRecord
import com.dynobyte.mindscroll.intelligence.MeasurementBaselineSummary
import com.dynobyte.mindscroll.intelligence.ReductionOption
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollChip
import com.dynobyte.mindscroll.ui.designsystem.MindScrollConfirmDialog
import com.dynobyte.mindscroll.ui.designsystem.MindScrollDurations
import com.dynobyte.mindscroll.ui.designsystem.MindScrollEasings
import com.dynobyte.mindscroll.ui.designsystem.MindScrollProgressBar
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSecondaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSegmentedPill
import com.dynobyte.mindscroll.ui.designsystem.MindyMascot
import com.dynobyte.mindscroll.ui.designsystem.mindScrollStaggerEnter
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceHighest
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.SoundCue
import com.dynobyte.mindscroll.util.SoundEffects
import com.dynobyte.mindscroll.util.TimeFormat
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PersonalBaselineDetailScreen(
    viewModel: MindScrollViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.habitBaseline.collectAsStateWithLifecycle()
    val dashboard by viewModel.todayDashboard.collectAsStateWithLifecycle()
    val watchedEnabled by viewModel.watchedEnabled.collectAsStateWithLifecycle()
    val reducedMotion = rememberReducedMotion()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showChangeTargetsDialog by remember { mutableStateOf(false) }
    var showTrackedAppsDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var showStartFreshDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MindScrollBackground),
        contentPadding = PaddingValues(
            horizontal = MindScrollSpacing.lg,
            vertical = MindScrollSpacing.lg
        ),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)
    ) {
        // Header bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .mindScrollStaggerEnter(0, reducedMotion),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                MindScrollChip(
                    label = "← Goals",
                    selected = false,
                    accentColor = MindScrollAmber,
                    soundCue = SoundCue.BACK,
                    onClick = onBack
                )
                Text(
                    text = "Your starting point",
                    style = MaterialTheme.typography.titleLarge,
                    color = MindScrollTextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Mascot & Status Hero
        item {
            BaselineHeroCard(
                state = state,
                modifier = Modifier.mindScrollStaggerEnter(1, reducedMotion)
            )
        }

        // Switch between Section 1 (App usage) and Section 2 (Short-form)
        item {
            MindScrollSegmentedPill(
                options = listOf("App usage", "Short-form"),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                accentColor = MindScrollAmber,
                activeContentColor = MindScrollOnAmber,
                modifier = Modifier.mindScrollStaggerEnter(2, reducedMotion)
            )
        }

        if (selectedTab == 0) {
            // Section 1: App Usage
            item {
                MeasurementSectionCard(
                    title = "Total app usage",
                    subtitle = "Time spent across your tracked apps.",
                    isShortForm = false,
                    isEstablished = state.isEstablished,
                    provisionalReady = state.provisionalReady,
                    summary = state.appUsage,
                    todayValueMs = dashboard.effectiveTotalDurationMs,
                    todayReelCount = null,
                    onSelectReduction = viewModel::selectAppReductionPercentage,
                    modifier = Modifier.mindScrollStaggerEnter(3, reducedMotion)
                )
            }

            item {
                TrackedAppsUsageCard(
                    appBreakdowns = state.appBreakdowns,
                    isEstablished = state.isEstablished,
                    provisionalReady = state.provisionalReady,
                    modifier = Modifier.mindScrollStaggerEnter(4, reducedMotion)
                )
            }

            item {
                BaselineTimelineChartCard(
                    state = state,
                    isShortForm = false,
                    modifier = Modifier.mindScrollStaggerEnter(5, reducedMotion)
                )
            }
        } else {
            // Section 2: Short-form Consumption
            item {
                MeasurementSectionCard(
                    title = "Short-form watching",
                    subtitle = "Reels and Shorts — already inside your app time, tracked on its own here.",
                    isShortForm = true,
                    isEstablished = state.isEstablished,
                    provisionalReady = state.provisionalReady,
                    summary = state.shortForm,
                    todayValueMs = dashboard.reelDwellMs,
                    todayReelCount = dashboard.reelCount,
                    onSelectReduction = viewModel::selectShortFormReductionPercentage,
                    modifier = Modifier.mindScrollStaggerEnter(3, reducedMotion)
                )
            }

            item {
                BaselineTimelineChartCard(
                    state = state,
                    isShortForm = true,
                    modifier = Modifier.mindScrollStaggerEnter(4, reducedMotion)
                )
            }
        }

        // Section 3: Manage Baseline
        item {
            ManageBaselineSection(
                isEstablished = state.isEstablished,
                historyCount = state.history.size,
                onChangeTargets = { showChangeTargetsDialog = true },
                onViewTrackedApps = { showTrackedAppsDialog = true },
                onViewHistory = { showHistoryDialog = true },
                onStartFresh = { showStartFreshDialog = true },
                modifier = Modifier.mindScrollStaggerEnter(6, reducedMotion)
            )
        }
    }

    if (showChangeTargetsDialog) {
        ChangeTargetsDialog(
            state = state,
            onSelectAppPct = viewModel::selectAppReductionPercentage,
            onSelectShortFormPct = viewModel::selectShortFormReductionPercentage,
            onDismiss = { showChangeTargetsDialog = false }
        )
    }

    if (showTrackedAppsDialog) {
        TrackedAppsDialog(
            appBreakdowns = state.appBreakdowns,
            enabledPackages = watchedEnabled,
            isEstablished = state.isEstablished,
            onDismiss = { showTrackedAppsDialog = false }
        )
    }

    if (showHistoryDialog) {
        BaselineHistoryDialog(
            state = state,
            onDismiss = { showHistoryDialog = false }
        )
    }

    if (showStartFreshDialog) {
        val message = if (state.isEstablished) {
            "Your current starting point will be saved to your history. MindScroll will spend the next 7 days learning a fresh starting point without deleting your logs."
        } else {
            "This restarts your 7-day learning period from today without deleting any logged usage."
        }
        MindScrollConfirmDialog(
            title = "Start fresh?",
            message = message,
            confirmLabel = "Start fresh",
            onConfirm = {
                showStartFreshDialog = false
                viewModel.startFreshHabitBaseline()
            },
            onDismiss = { showStartFreshDialog = false }
        )
    }
}

@Composable
private fun BaselineHeroCard(
    state: HabitBaselineUiState,
    modifier: Modifier = Modifier
) {
    val (pillLabel, pillBg, pillText) = baselineStatusPill(state)
    val expression = state.mascotState.toMindyExpression()
    val accent = expression.accentColor()

    MindScrollCard(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.xxl),
        borderColor = accent.copy(alpha = 0.5f),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MindyMascot(
                expression = expression,
                size = 86.dp,
                showAccentRing = true,
                ambientFloat = true,
                interactive = true
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = pillBg
                ) {
                    Text(
                        text = pillLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = pillText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = baselineCardCopy(state),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MindScrollTextPrimary
                )
            }
        }

        if (!state.isEstablished) {
            Spacer(Modifier.height(MindScrollSpacing.md))
            val progress = (state.calendarDaysElapsed.toFloat() / state.requiredCalendarDays.coerceAtLeast(1).toFloat())
                .coerceIn(0f, 1f)
            MindScrollProgressBar(
                progress = progress,
                accentColor = MindScrollAmber,
                trackColor = MindScrollSurfaceElevated,
                height = 10.dp
            )
            Spacer(Modifier.height(MindScrollSpacing.xs))
            val missingReason = when {
                state.validDaysCount < state.requiredValidDays && !state.hasWeekendValidDay ->
                    "Needs ${state.requiredValidDays - state.validDaysCount} more active day(s) and 1 weekend day."
                state.validDaysCount < state.requiredValidDays ->
                    "Needs ${state.requiredValidDays - state.validDaysCount} more active day(s)."
                !state.hasWeekendValidDay ->
                    "Needs at least 1 weekend day (Saturday or Sunday)."
                else ->
                    "Finishing your 7-day learning window."
            }
            Text(
                text = "${state.validDaysCount}/${state.requiredValidDays} active days · $missingReason",
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )
        } else if (state.establishedAtMs != null) {
            Spacer(Modifier.height(MindScrollSpacing.sm))
            Text(
                text = "Started on ${formatShortDayLabel(state.collectionStartDayMs)} · ${state.validDaysCount} active days",
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )
        }
    }
}

@Composable
private fun MeasurementSectionCard(
    title: String,
    subtitle: String,
    isShortForm: Boolean,
    isEstablished: Boolean,
    provisionalReady: Boolean,
    summary: MeasurementBaselineSummary,
    todayValueMs: Long,
    todayReelCount: Int?,
    onSelectReduction: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    MindScrollCard(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.xl),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MindScrollTextPrimary
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MindScrollTextSecondary
        )

        Spacer(Modifier.height(MindScrollSpacing.md))

        if (!isEstablished) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(MindScrollRadii.lg),
                color = MindScrollSurfaceElevated,
                border = BorderStroke(1.dp, MindScrollBorderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(MindScrollSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    Text(
                        text = if (provisionalReady) "Early estimate (not locked yet)" else "Still learning",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MindScrollAmber
                    )
                    Text(
                        text = if (provisionalReady) {
                            "${formatBaselineDuration(summary.provisionalDailyMs ?: 0L)}/day"
                        } else {
                            "Check back after 3 active days"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MindScrollTextPrimary
                    )
                    if (isShortForm && provisionalReady) {
                        val clips = summary.provisionalDailyCount ?: 0f
                        Text(
                            text = "${formatClipsPerDay(clips)} on average so far",
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollTextSecondary
                        )
                    } else if (todayValueMs > 0L) {
                        Text(
                            text = "Today so far: ${formatBaselineDuration(todayValueMs)}" +
                                if (todayReelCount != null) " · $todayReelCount clips" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollTextSecondary
                        )
                    }
                }
            }
            return@MindScrollCard
        }

        // Established: 1) Progress vs Starting Point, 2) Daily Goal (displayed separately!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
        ) {
            MetricBox(
                label = "Your starting point",
                value = "${formatBaselineDuration(summary.originalDailyMs)}/day",
                caption = if (isShortForm && summary.originalDailyCount > 0f) {
                    formatClipsPerDay(summary.originalDailyCount)
                } else {
                    "Original 7-day mark"
                },
                accentColor = MindScrollTextPrimary,
                modifier = Modifier.weight(1f)
            )
            val (feedbackText, feedbackColor) = measurementFeedbackText(summary)
            MetricBox(
                label = "Your recent average",
                value = summary.recentRollingAvgMs?.let { "${formatBaselineDuration(it)}/day" } ?: "—",
                caption = feedbackText,
                accentColor = feedbackColor,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(MindScrollSpacing.sm))

        // Improvement banner (vs Starting Point)
        val (statusHeading, statusBody, statusColor) = when (summary.feedback) {
            BaselineTrendFeedback.IMPROVING -> Triple(
                "Improving · ${abs(summary.improvementPct ?: 0)}% less",
                "You're doing better than when you started!",
                MindScrollLime
            )
            BaselineTrendFeedback.INCREASED -> Triple(
                "Usage increased",
                summary.improvementPct?.let {
                    "${abs(it)}% above your starting point recently. Take it one day at a time."
                } ?: "A bit higher than your starting point recently.",
                MindScrollCoral
            )
            BaselineTrendFeedback.NO_CHANGE -> Triple(
                "No change",
                "Right around your starting point.",
                MindScrollAmber
            )
            BaselineTrendFeedback.NO_RECENT_DATA -> Triple(
                "Waiting for recent days",
                "Use your phone normally to see your recent 7-day progress.",
                MindScrollTextSecondary
            )
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(MindScrollRadii.md),
            color = MindScrollSurfaceElevated,
            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
        ) {
            Column(
                modifier = Modifier.padding(MindScrollSpacing.md),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = statusHeading,
                    style = MaterialTheme.typography.titleSmall,
                    color = statusColor
                )
                Text(
                    text = statusBody,
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }
        }

        if (isShortForm) {
            Spacer(Modifier.height(MindScrollSpacing.sm))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(MindScrollRadii.md),
                color = MindScrollSurfaceElevated,
                border = BorderStroke(1.dp, MindScrollBorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(MindScrollSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Reels & Shorts count",
                            style = MaterialTheme.typography.labelMedium,
                            color = MindScrollTextPrimary
                        )
                        Text(
                            text = "Today: ${todayReelCount ?: 0} · Start: ${formatClipsPerDay(summary.originalDailyCount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollTextSecondary
                        )
                    }
                    Text(
                        text = summary.recentRollingAvgCount?.let { formatClipsPerDay(it) } ?: "—",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MindScrollAmber
                    )
                }
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.md))
        HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
        Spacer(Modifier.height(MindScrollSpacing.md))

        // Daily Goal section (kept separate from baseline progress!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Your daily goal",
                    style = MaterialTheme.typography.titleMedium,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = "How much would you like to reduce?",
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }
            Text(
                text = summary.dailyTargetMs?.let { "${formatBaselineDuration(it)}/day" } ?: "Pick below",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (summary.dailyTargetMs != null) MindScrollAmber else MindScrollTextSecondary
            )
        }

        if (summary.dailyTargetMs != null) {
            Spacer(Modifier.height(MindScrollSpacing.xs))
            val withinTodayGoal = todayValueMs <= summary.dailyTargetMs
            Text(
                text = "Today: ${formatBaselineDuration(todayValueMs)} · " +
                    if (withinTodayGoal) "Within today's goal" else "Above today's goal",
                style = MaterialTheme.typography.labelSmall,
                color = if (withinTodayGoal) MindScrollLime else MindScrollCoral
            )
        }

        Spacer(Modifier.height(MindScrollSpacing.sm))

        ReductionOptionGrid(
            originalDailyMs = summary.originalDailyMs,
            selectedPct = summary.selectedReductionPct,
            onSelect = onSelectReduction
        )
    }
}

@Composable
private fun MetricBox(
    label: String,
    value: String,
    caption: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.md),
        color = MindScrollSurfaceElevated,
        border = BorderStroke(1.dp, MindScrollBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(MindScrollSpacing.md),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MindScrollTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun ReductionOptionGrid(
    originalDailyMs: Long,
    selectedPct: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val options = ReductionOption.entries
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
    ) {
        options.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                pair.forEach { option ->
                    val selected = selectedPct == option.percentage
                    val targetPreviewMs = HabitBaselineEngine.targetMsFor(originalDailyMs, option.percentage)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(MindScrollRadii.md))
                            .clickable(role = Role.RadioButton) {
                                SoundEffects.play(SoundCue.CHIP_SELECT)
                                onSelect(option.percentage)
                            },
                        shape = RoundedCornerShape(MindScrollRadii.md),
                        color = if (selected) MindScrollAmber.copy(alpha = 0.16f) else MindScrollSurfaceElevated,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MindScrollAmber else MindScrollBorder
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(MindScrollSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = option.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) MindScrollAmber else MindScrollTextPrimary
                                )
                                Text(
                                    text = formatBaselineDuration(targetPreviewMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) MindScrollAmber else MindScrollTextSecondary
                                )
                            }
                            Text(
                                text = option.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MindScrollTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackedAppsUsageCard(
    appBreakdowns: List<HabitAppBreakdown>,
    isEstablished: Boolean,
    provisionalReady: Boolean,
    modifier: Modifier = Modifier
) {
    MindScrollCard(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.xl),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        Text(
            text = "By tracked app",
            style = MaterialTheme.typography.titleMedium,
            color = MindScrollTextPrimary
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Daily average per app in your tracked list.",
            style = MaterialTheme.typography.bodySmall,
            color = MindScrollTextSecondary
        )
        Spacer(Modifier.height(MindScrollSpacing.md))

        if (appBreakdowns.isEmpty()) {
            Text(
                text = "No tracked apps have logged time yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MindScrollTextSecondary
            )
            return@MindScrollCard
        }

        val maxAppMs = appBreakdowns.maxOf { maxOf(it.baselineDailyMs, it.recentDailyMs ?: 0L) }
            .coerceAtLeast(1L)

        Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
            appBreakdowns.forEach { app ->
                val primaryMs = if (isEstablished) app.recentDailyMs ?: app.baselineDailyMs else app.baselineDailyMs
                val ratio = (primaryMs.toFloat() / maxAppMs.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = app.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MindScrollTextPrimary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val rightText = when {
                            isEstablished -> {
                                val startStr = formatBaselineDuration(app.baselineDailyMs)
                                val recentStr = app.recentDailyMs?.let { formatBaselineDuration(it) } ?: "—"
                                "Now $recentStr · Start $startStr"
                            }
                            provisionalReady -> "${formatBaselineDuration(app.baselineDailyMs)}/day"
                            else -> if (app.validDaysObserved > 0) "${app.validDaysObserved}d active" else "Waiting"
                        }
                        Text(
                            text = rightText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollTextSecondary
                        )
                    }
                    if (isEstablished || provisionalReady) {
                        MindScrollProgressBar(
                            progress = ratio,
                            accentColor = MindScrollAmber,
                            trackColor = MindScrollSurfaceElevated,
                            height = 6.dp
                        )
                    }
                }
            }
        }
    }
}

private data class TimelineDaySlot(
    val dayStartMs: Long,
    val record: HabitDayRecord?,
    val isToday: Boolean,
    val isUpcoming: Boolean,
    val isWeekend: Boolean
) {
    val isValid: Boolean get() = record != null && HabitBaselineEngine.isDayValid(record)
}

@Composable
private fun BaselineTimelineChartCard(
    state: HabitBaselineUiState,
    isShortForm: Boolean,
    modifier: Modifier = Modifier
) {
    val zone = ZoneId.systemDefault()
    val todayStartMs = TimeFormat.todayStart()
    val summary = if (isShortForm) state.shortForm else state.appUsage
    val baselineRefMs = if (state.isEstablished) summary.originalDailyMs else null
    val provisionalRefMs = if (!state.isEstablished && state.provisionalReady) summary.provisionalDailyMs else null
    val targetRefMs = if (state.isEstablished) summary.dailyTargetMs else null
    val primaryRefMs = baselineRefMs ?: provisionalRefMs

    val slots = remember(state, todayStartMs) {
        if (state.isEstablished && state.recent7Days.size == 7) {
            state.recent7Days.map { rec ->
                TimelineDaySlot(
                    dayStartMs = rec.dayStartMs,
                    record = rec,
                    isToday = rec.dayStartMs == todayStartMs,
                    isUpcoming = false,
                    isWeekend = rec.isWeekend
                )
            }
        } else {
            val byStart = state.collectionDays.associateBy { it.dayStartMs }
            val anchorDate = if (state.calendarDaysElapsed > HabitBaselineEngine.REQUIRED_CALENDAR_DAYS) {
                Instant.ofEpochMilli(todayStartMs).atZone(zone).toLocalDate().minusDays(6)
            } else {
                val baseMs = state.collectionStartDayMs.takeIf { it > 0L } ?: todayStartMs
                Instant.ofEpochMilli(baseMs).atZone(zone).toLocalDate()
            }
            (0 until 7).map { offset ->
                val date = anchorDate.plusDays(offset.toLong())
                val dayStart = date.atStartOfDay(zone).toInstant().toEpochMilli()
                val isWeekend = date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
                TimelineDaySlot(
                    dayStartMs = dayStart,
                    record = byStart[dayStart],
                    isToday = dayStart == todayStartMs,
                    isUpcoming = dayStart > todayStartMs,
                    isWeekend = isWeekend
                )
            }
        }
    }

    val defaultSelectedIndex = remember(slots) {
        slots.indexOfLast { it.isValid }.takeIf { it >= 0 }
            ?: slots.indexOfLast { it.isToday }.takeIf { it >= 0 }
            ?: 0
    }
    var selectedIndex by remember(defaultSelectedIndex, isShortForm) {
        mutableIntStateOf(defaultSelectedIndex)
    }
    var showDailyList by remember { mutableStateOf(false) }

    val safeIndex = selectedIndex.coerceIn(0, slots.lastIndex)
    val selectedSlot = slots[safeIndex]

    val maxChartMs = remember(slots, primaryRefMs, targetRefMs, isShortForm) {
        val maxRecorded = slots.maxOfOrNull { slot ->
            val rec = slot.record
            if (rec != null && slot.isValid) {
                if (isShortForm) rec.shortFormDwellMs else rec.appUsageMs
            } else {
                0L
            }
        } ?: 0L
        maxOf(maxRecorded, primaryRefMs ?: 0L, targetRefMs ?: 0L, 60_000L)
    }

    val reducedMotion = rememberReducedMotion()
    var chartRevealed by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(isShortForm) { chartRevealed = true }
    val todayPulse = if (!reducedMotion) {
        val transition = rememberInfiniteTransition(label = "baselineTodayBar")
        val alpha by transition.animateFloat(
            initialValue = 0.84f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "baselineTodayAlpha"
        )
        alpha
    } else {
        1f
    }

    val title = when {
        !state.isEstablished && isShortForm -> "7-day short-form learning"
        !state.isEstablished -> "7-day learning week"
        isShortForm -> "7-day short-form progress"
        else -> "7-day usage progress"
    }
    val subtitle = when {
        !state.isEstablished ->
            "Tap any day to inspect. Missing days stay blank so they never pull your average down."
        isShortForm ->
            "Tap any day to compare your Reels & Shorts time against where you started."
        else ->
            "Tap any day to compare your screen time against where you started."
    }

    val selectedBadgeText = when {
        selectedSlot.isUpcoming -> "Upcoming"
        !selectedSlot.isValid -> "No data"
        isShortForm -> {
            val rec = selectedSlot.record!!
            val clips = if (rec.shortFormCount == 1) "1 clip" else "${rec.shortFormCount} clips"
            "${formatBaselineDuration(rec.shortFormDwellMs)} · $clips"
        }
        else -> formatBaselineDuration(selectedSlot.record!!.appUsageMs)
    }

    MindScrollCard(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.xl),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        // Header row + selected value pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = MindScrollSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }
            Surface(
                shape = RoundedCornerShape(MindScrollRadii.pill),
                color = if (selectedSlot.isValid) MindScrollAmberContainer else MindScrollSurfaceElevated,
                border = BorderStroke(
                    1.dp,
                    if (selectedSlot.isValid) MindScrollAmber.copy(alpha = 0.55f) else MindScrollBorder
                )
            ) {
                Text(
                    text = selectedBadgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selectedSlot.isValid) MindScrollOnAmberContainer else MindScrollTextSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    maxLines = 1
                )
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.sm))

        // Scale & Reference summary row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Scale: 0m – ${formatBaselineDuration(maxChartMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
                primaryRefMs?.takeIf { it > 0L }?.let { ref ->
                    val prefix = if (baselineRefMs != null) "Start" else "Est"
                    Text(
                        text = "$prefix ${formatBaselineDuration(ref)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (baselineRefMs != null) MindScrollTextPrimary else MindScrollAmber
                    )
                }
                targetRefMs?.takeIf { it > 0L }?.let { goal ->
                    Text(
                        text = "· Goal ${formatBaselineDuration(goal)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MindScrollLime
                    )
                }
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.xs))

        // 7-Column Interactive Arch Chart with dashed reference lines
        val barAreaHeightDp = 128.dp
        val bottomLabelSpaceDp = 28.dp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barAreaHeightDp + bottomLabelSpaceDp)
        ) {
            // Dashed Grid + Reference Lines
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barAreaHeightDp)
            ) {
                val midY = size.height * 0.5f
                drawLine(
                    color = MindScrollBorderSubtle,
                    start = Offset(0f, midY),
                    end = Offset(size.width, midY),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = MindScrollBorder,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )

                primaryRefMs?.takeIf { it > 0L }?.let { ref ->
                    val ratio = (ref.toFloat() / maxChartMs.toFloat()).coerceIn(0.05f, 0.96f)
                    val y = size.height * (1f - ratio)
                    drawLine(
                        color = if (baselineRefMs != null) {
                            MindScrollTextPrimary.copy(alpha = 0.55f)
                        } else {
                            MindScrollAmber.copy(alpha = 0.72f)
                        },
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )
                }

                targetRefMs?.takeIf { it > 0L }?.let { goal ->
                    val ratio = (goal.toFloat() / maxChartMs.toFloat()).coerceIn(0.05f, 0.96f)
                    val y = size.height * (1f - ratio)
                    drawLine(
                        color = MindScrollLime.copy(alpha = 0.80f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    )
                }
            }

            // 7 Equal Columns
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                verticalAlignment = Alignment.Bottom
            ) {
                slots.forEachIndexed { index, slot ->
                    val isSelected = index == safeIndex
                    val rec = slot.record
                    val valueMs = if (rec != null && slot.isValid) {
                        if (isShortForm) rec.shortFormDwellMs else rec.appUsageMs
                    } else {
                        0L
                    }

                    val barGrowth by animateFloatAsState(
                        targetValue = if (chartRevealed) 1f else 0f,
                        animationSpec = tween(
                            durationMillis = if (reducedMotion) 0 else MindScrollDurations.CHART_DRAW_MS,
                            delayMillis = if (reducedMotion) 0 else index * MindScrollDurations.BAR_STAGGER_MS,
                            easing = MindScrollEasings.ChartDraw
                        ),
                        label = "baselineBar_$index"
                    )

                    val fraction = (valueMs.toFloat() / maxChartMs.toFloat()).coerceIn(0f, 1f)
                    val barHeightDp = when {
                        slot.isValid && valueMs > 0L -> (22f + fraction * 100f) * barGrowth
                        slot.isValid && valueMs == 0L -> 12f // valid calm day with 0m short-form
                        else -> 12f // missing or upcoming slot
                    }.coerceAtLeast(10f).dp

                    val barColor = when {
                        slot.isUpcoming -> MindScrollBackground
                        !slot.isValid -> MindScrollSurfaceElevated
                        isShortForm && valueMs == 0L -> MindScrollLime
                        baselineRefMs != null && baselineRefMs > 0L && valueMs <= baselineRefMs -> MindScrollLime
                        baselineRefMs != null && baselineRefMs > 0L && valueMs > baselineRefMs -> MindScrollCoral
                        provisionalRefMs != null && provisionalRefMs > 0L && valueMs <= provisionalRefMs -> MindScrollLime
                        else -> MindScrollAmber
                    }

                    val barBorder = when {
                        isSelected -> BorderStroke(1.5.dp, MindScrollTextPrimary)
                        slot.isUpcoming -> BorderStroke(1.dp, MindScrollBorderSubtle)
                        !slot.isValid -> BorderStroke(1.dp, MindScrollBorder)
                        else -> null
                    }

                    val barShape = RoundedCornerShape(
                        topStart = 10.dp,
                        topEnd = 10.dp,
                        bottomStart = 4.dp,
                        bottomEnd = 4.dp
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(MindScrollRadii.md))
                            .clickable(role = Role.Tab) {
                                if (selectedIndex != index) SoundEffects.play(SoundCue.TICK)
                                selectedIndex = index
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .height(barAreaHeightDp)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 28.dp)
                                    .fillMaxWidth(0.76f)
                                    .height(barHeightDp)
                                    .graphicsLayer {
                                        alpha = if (slot.isToday && slot.isValid) todayPulse else 1f
                                    }
                                    .clip(barShape)
                                    .background(barColor)
                                    .then(
                                        if (barBorder != null) {
                                            Modifier.border(barBorder, barShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                if (slot.isValid && valueMs > 0L) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp, vertical = 3.dp)
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(MindScrollRadii.pill))
                                            .background(Color.White.copy(alpha = 0.28f))
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        Column(
                            modifier = Modifier.height(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = formatWeekdayInitial(slot.dayStartMs, zone),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected || slot.isToday) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isSelected -> MindScrollAmber
                                    slot.isToday -> MindScrollTextPrimary
                                    slot.isWeekend -> MindScrollAmber.copy(alpha = 0.8f)
                                    else -> MindScrollTextSecondary
                                }
                            )
                            if (slot.isWeekend) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(MindScrollAmber)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.sm))

        // Inspected Day Detail Strip
        val inspectedDateLabel = buildString {
            append(formatShortDayLabel(selectedSlot.dayStartMs, zone))
            if (selectedSlot.isToday) append(" · Today")
            else if (selectedSlot.isWeekend) append(" · Weekend")
        }
        val inspectedStatus = when {
            selectedSlot.isUpcoming -> "Upcoming day in your 7-day learning week"
            !selectedSlot.isValid -> "No tracking data recorded — not counted as zero"
            baselineRefMs != null && baselineRefMs > 0L -> {
                val valMs = if (isShortForm) selectedSlot.record!!.shortFormDwellMs else selectedSlot.record!!.appUsageMs
                val diffPct = (((baselineRefMs - valMs).toDouble() / baselineRefMs.toDouble()) * 100.0).roundToInt()
                when {
                    diffPct > 0 -> "${diffPct}% below your starting point"
                    diffPct < 0 -> "${abs(diffPct)}% above your starting point"
                    else -> "Same as your starting point"
                }
            }
            provisionalRefMs != null -> "Included in your early estimate"
            else -> "Logged toward your 7-day starting point"
        }
        val inspectedStatusColor = when {
            selectedSlot.isUpcoming || !selectedSlot.isValid -> MindScrollTextSecondary
            baselineRefMs != null && baselineRefMs > 0L -> {
                val valMs = if (isShortForm) selectedSlot.record!!.shortFormDwellMs else selectedSlot.record!!.appUsageMs
                when {
                    valMs < baselineRefMs -> MindScrollLime
                    valMs > baselineRefMs -> MindScrollCoral
                    else -> MindScrollAmber
                }
            }
            else -> MindScrollAmber
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(MindScrollRadii.md),
            color = MindScrollSurfaceElevated,
            border = BorderStroke(1.dp, MindScrollBorderSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MindScrollSpacing.md, vertical = MindScrollSpacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = MindScrollSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = inspectedDateLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MindScrollTextPrimary
                    )
                    Text(
                        text = inspectedStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = inspectedStatusColor
                    )
                }
                Text(
                    text = selectedBadgeText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selectedSlot.isValid) MindScrollTextPrimary else MindScrollTextSecondary
                )
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.sm))

        // Compact Legend + Day-by-Day List Toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (state.isEstablished || state.provisionalReady) {
                    LegendDotItem(color = MindScrollLime, label = if (state.isEstablished) "Below start" else "Lower")
                    LegendDotItem(
                        color = if (state.isEstablished) MindScrollCoral else MindScrollAmber,
                        label = if (state.isEstablished) "Above start" else "Logged"
                    )
                } else {
                    LegendDotItem(color = MindScrollAmber, label = "Logged")
                    LegendDotItem(color = MindScrollSurfaceHighest, label = "Blank / waiting")
                }
            }
            Text(
                text = if (showDailyList) "Hide list" else "Show all 7 days",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MindScrollAmber,
                modifier = Modifier
                    .clip(RoundedCornerShape(MindScrollRadii.pill))
                    .clickable(role = Role.Button) {
                        SoundEffects.play(if (showDailyList) SoundCue.TOGGLE_OFF else SoundCue.TOGGLE_ON)
                        showDailyList = !showDailyList
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        AnimatedVisibility(visible = showDailyList) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = MindScrollSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
                Spacer(Modifier.height(2.dp))
                slots.asReversed().forEach { slot ->
                    val valueMs = if (slot.record != null && slot.isValid) {
                        if (isShortForm) slot.record.shortFormDwellMs else slot.record.appUsageMs
                    } else {
                        0L
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatShortDayLabel(slot.dayStartMs, zone) +
                                if (slot.isToday) " · Today" else if (slot.isWeekend) " · Weekend" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (slot.isUpcoming) MindScrollTextSecondary else MindScrollTextPrimary
                        )
                        Text(
                            text = when {
                                slot.isUpcoming -> "Upcoming"
                                !slot.isValid -> "No tracking data"
                                isShortForm -> {
                                    val c = slot.record!!.shortFormCount
                                    val clips = if (c == 1) "1 clip" else "$c clips"
                                    "${formatBaselineDuration(valueMs)} · $clips"
                                }
                                else -> formatBaselineDuration(valueMs)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (slot.isValid) MindScrollTextPrimary else MindScrollTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDotItem(
    color: Color,
    label: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MindScrollTextSecondary
        )
    }
}

@Composable
private fun ManageBaselineSection(
    isEstablished: Boolean,
    historyCount: Int,
    onChangeTargets: () -> Unit,
    onViewTrackedApps: () -> Unit,
    onViewHistory: () -> Unit,
    onStartFresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    MindScrollCard(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.xl),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        Text(
            text = "Manage your starting point",
            style = MaterialTheme.typography.titleMedium,
            color = MindScrollTextPrimary
        )
        Spacer(Modifier.height(MindScrollSpacing.sm))

        Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
            MindScrollSecondaryButton(
                text = "Change how much you want to reduce",
                soundCue = SoundCue.SHEET_OPEN,
                onClick = onChangeTargets,
                enabled = isEstablished,
                borderColor = if (isEstablished) MindScrollAmber.copy(alpha = 0.55f) else MindScrollBorder,
                contentColor = if (isEstablished) MindScrollAmber else MindScrollTextSecondary,
                modifier = Modifier.fillMaxWidth()
            )
            MindScrollSecondaryButton(
                text = "View tracked apps",
                soundCue = SoundCue.SHEET_OPEN,
                onClick = onViewTrackedApps,
                modifier = Modifier.fillMaxWidth()
            )
            MindScrollSecondaryButton(
                text = if (historyCount > 0) "View past starting points ($historyCount)" else "View past starting points",
                soundCue = SoundCue.SHEET_OPEN,
                onClick = onViewHistory,
                modifier = Modifier.fillMaxWidth()
            )
            MindScrollSecondaryButton(
                text = "Start fresh",
                soundCue = SoundCue.ALERT_SOFT,
                onClick = onStartFresh,
                borderColor = MindScrollCoral.copy(alpha = 0.55f),
                contentColor = MindScrollCoral,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ChangeTargetsDialog(
    state: HabitBaselineUiState,
    onSelectAppPct: (Int) -> Unit,
    onSelectShortFormPct: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {
            SoundEffects.play(SoundCue.BACK)
            onDismiss()
        },
        containerColor = MindScrollSurfaceElevated,
        titleContentColor = MindScrollTextPrimary,
        textContentColor = MindScrollTextSecondary,
        title = {
            Text("How much would you like to reduce?", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
                    Text(
                        text = "Total app usage (${formatBaselineDuration(state.appUsage.originalDailyMs)}/day)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MindScrollTextPrimary
                    )
                    ReductionOptionGrid(
                        originalDailyMs = state.appUsage.originalDailyMs,
                        selectedPct = state.appUsage.selectedReductionPct,
                        onSelect = onSelectAppPct
                    )
                }
                HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
                Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
                    Text(
                        text = "Short-form watching (${formatBaselineDuration(state.shortForm.originalDailyMs)}/day)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MindScrollTextPrimary
                    )
                    ReductionOptionGrid(
                        originalDailyMs = state.shortForm.originalDailyMs,
                        selectedPct = state.shortForm.selectedReductionPct,
                        onSelect = onSelectShortFormPct
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    SoundEffects.play(SoundCue.CONFIRM)
                    onDismiss()
                }
            ) {
                Text("Done", color = MindScrollAmber, style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

@Composable
private fun TrackedAppsDialog(
    appBreakdowns: List<HabitAppBreakdown>,
    enabledPackages: Set<String>,
    isEstablished: Boolean,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {
            SoundEffects.play(SoundCue.BACK)
            onDismiss()
        },
        containerColor = MindScrollSurfaceElevated,
        titleContentColor = MindScrollTextPrimary,
        textContentColor = MindScrollTextSecondary,
        title = {
            Text("Tracked apps", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                Text(
                    text = "These apps make up your total app usage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
                if (appBreakdowns.isEmpty()) {
                    Text(
                        text = "No tracked apps configured.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MindScrollTextPrimary
                    )
                } else {
                    appBreakdowns.forEach { app ->
                        val enabled = enabledPackages.contains(app.packageName)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(MindScrollRadii.md),
                            color = MindScrollBackground,
                            border = BorderStroke(1.dp, MindScrollBorderSubtle)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(MindScrollSpacing.sm),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = app.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MindScrollTextPrimary
                                    )
                                    Text(
                                        text = if (enabled) "Tracking active" else "Tracking paused",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (enabled) MindScrollLime else MindScrollTextSecondary
                                    )
                                }
                                Spacer(Modifier.width(MindScrollSpacing.xs))
                                Text(
                                    text = if (isEstablished) {
                                        "Start ${formatBaselineDuration(app.baselineDailyMs)}/d"
                                    } else if (app.baselineDailyMs > 0L) {
                                        "${formatBaselineDuration(app.baselineDailyMs)}/d"
                                    } else {
                                        "${app.validDaysObserved}d"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MindScrollAmber
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    SoundEffects.play(SoundCue.BACK)
                    onDismiss()
                }
            ) {
                Text("Close", color = MindScrollAmber, style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

@Composable
private fun BaselineHistoryDialog(
    state: HabitBaselineUiState,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {
            SoundEffects.play(SoundCue.BACK)
            onDismiss()
        },
        containerColor = MindScrollSurfaceElevated,
        titleContentColor = MindScrollTextPrimary,
        textContentColor = MindScrollTextSecondary,
        title = {
            Text("Past starting points", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                if (state.isEstablished) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(MindScrollRadii.md),
                        color = MindScrollBackground,
                        border = BorderStroke(1.dp, MindScrollLime.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(MindScrollSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Current starting point",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MindScrollLime
                            )
                            Text(
                                text = "App usage: ${formatBaselineDuration(state.appUsage.originalDailyMs)}/day · " +
                                    "Short-form: ${formatBaselineDuration(state.shortForm.originalDailyMs)}/day",
                                style = MaterialTheme.typography.bodySmall,
                                color = MindScrollTextPrimary
                            )
                            Text(
                                text = "From ${formatShortDayLabel(state.collectionStartDayMs)} (${state.validDaysCount} active days)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MindScrollTextSecondary
                            )
                        }
                    }
                }

                if (state.history.isEmpty()) {
                    Text(
                        text = "No previous starting points saved yet. When you start fresh, your old starting point stays saved here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollTextSecondary
                    )
                } else {
                    state.history.forEach { entry ->
                        HistoryEntryRow(entry)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    SoundEffects.play(SoundCue.BACK)
                    onDismiss()
                }
            ) {
                Text("Close", color = MindScrollAmber, style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

@Composable
private fun HistoryEntryRow(entry: HabitBaselineHistoryEntry) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MindScrollRadii.md),
        color = MindScrollBackground,
        border = BorderStroke(1.dp, MindScrollBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(MindScrollSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "Started ${formatShortDayLabel(entry.collectionStartDayMs)} · Saved ${formatShortDayLabel(entry.archivedAtMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollAmber
            )
            Text(
                text = "App usage: ${formatBaselineDuration(entry.appUsageDailyMs)}/day" +
                    (entry.appReductionPct?.let { " ($it% goal)" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MindScrollTextPrimary
            )
            Text(
                text = "Short-form: ${formatBaselineDuration(entry.shortFormDailyMs)}/day" +
                    (entry.shortFormReductionPct?.let { " ($it% goal)" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MindScrollTextSecondary
            )
            Text(
                text = "${entry.validDaysCount} active days collected",
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )
        }
    }
}
