package com.dynobyte.mindscroll.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.data.AppUsageSummary
import com.dynobyte.mindscroll.data.CaptureReadiness
import com.dynobyte.mindscroll.data.DailyTrendPoint
import com.dynobyte.mindscroll.data.LateNightSummary
import com.dynobyte.mindscroll.data.TodayDashboardSnapshot
import com.dynobyte.mindscroll.intelligence.MssBand
import com.dynobyte.mindscroll.intelligence.MssResult
import com.dynobyte.mindscroll.intelligence.PersonalBaseline
import com.dynobyte.mindscroll.intelligence.TopicDistributionSummary
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollDurations
import com.dynobyte.mindscroll.ui.designsystem.MindScrollEasings
import com.dynobyte.mindscroll.ui.designsystem.MindScrollProgressBar
import com.dynobyte.mindscroll.ui.designsystem.MindScrollScoreRing
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSecondaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.designsystem.MindyMascot
import com.dynobyte.mindscroll.ui.designsystem.mindScrollPressScale
import com.dynobyte.mindscroll.ui.designsystem.pickMascotExpressionForState
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurface
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceHighest
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.TimeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: MindScrollViewModel,
    onOpenStatusDiagnostics: () -> Unit,
    onOpenTrends: () -> Unit,
    onOpenGoals: () -> Unit = {},
    onOpenExitMoments: () -> Unit,
    onOpenInterventions: () -> Unit
) {
    val dashboard by viewModel.todayDashboard.collectAsStateWithLifecycle()
    val lateNight by viewModel.lateNightSummary.collectAsStateWithLifecycle()
    val multiDayTrends by viewModel.multiDayTrends.collectAsStateWithLifecycle()
    val personalBaseline by viewModel.personalBaseline.collectAsStateWithLifecycle()
    val mindlessScore by viewModel.mindlessScore.collectAsStateWithLifecycle()
    val topicDistribution by viewModel.topicDistribution.collectAsStateWithLifecycle()
    val pendingNudge by viewModel.pendingNudge.collectAsStateWithLifecycle()
    val readiness by viewModel.captureReadiness.collectAsStateWithLifecycle()
    val displayName by viewModel.userDisplayName.collectAsStateWithLifecycle()
    val dailyTargetMinutes by viewModel.dailyUsageTargetMinutes.collectAsStateWithLifecycle()
    val interventionsEnabled by viewModel.interventionsEnabled.collectAsStateWithLifecycle()
    val personality by viewModel.reminderPersonality.collectAsStateWithLifecycle()
    val alternatives by viewModel.alternativeActivities.collectAsStateWithLifecycle()

    val hasAnyTodayData = dashboard.effectiveTotalDurationMs > 0L ||
        dashboard.reelCount > 0 ||
        dashboard.scrollCount > 0 ||
        dashboard.sessionCount > 0

    val setupComplete = readiness.collectionEnabled &&
        readiness.accessibilityEnabled &&
        readiness.usageAccessEnabled

    val dateLabel = remember {
        DateTimeFormatter.ofPattern("EEE · MMM d", Locale.getDefault())
            .format(LocalDate.now())
            .uppercase(Locale.getDefault())
    }
    val greetingTitle = remember(displayName) {
        if (displayName.isNotBlank()) "Hey $displayName" else greetingForHour(LocalTime.now().hour)
    }

    val (mindyMood, observationHeadline, mindyLine) = remember(
        readiness.collectionEnabled,
        readiness.accessibilityEnabled,
        readiness.usageAccessEnabled,
        hasAnyTodayData,
        dashboard.effectiveTotalDurationMs,
        dashboard.reelCount,
        dashboard.quickSkipCount,
        dashboard.appBreakdowns,
        lateNight.durationMs,
        lateNight.hasData,
        mindlessScore.score,
        mindlessScore.band,
        dailyTargetMinutes,
        multiDayTrends.last7Days,
        personality,
        alternatives
    ) {
        pickHomeObservation(
            readiness = readiness,
            hasAnyTodayData = hasAnyTodayData,
            dashboard = dashboard,
            lateNight = lateNight,
            mss = mindlessScore,
            dailyTargetMinutes = dailyTargetMinutes,
            last7Days = multiDayTrends.last7Days,
            personality = personality,
            alternatives = alternatives
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MindScrollBackground),
        contentPadding = PaddingValues(
            start = MindScrollSpacing.lg,
            end = MindScrollSpacing.lg,
            top = MindScrollSpacing.lg,
            bottom = MindScrollSpacing.lg
        ),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.lg)
    ) {
        // 1. Top personalized Stitch editorial header
        item {
            StitchHomeHeader(
                dateLabel = dateLabel,
                greetingTitle = greetingTitle,
                setupComplete = setupComplete,
                serviceRunning = readiness.serviceRunning,
                interventionsEnabled = interventionsEnabled,
                onStatusOrNudgeClick = {
                    if (setupComplete && readiness.serviceRunning) {
                        onOpenInterventions()
                    } else {
                        onOpenStatusDiagnostics()
                    }
                },
                onOpenExitMoments = onOpenExitMoments
            )
        }

        // Active nudge banner if triggered
        val activeNudge = pendingNudge
        if (activeNudge != null) {
            item {
                LiveNudgeCard(
                    nudge = activeNudge,
                    onAccept = {
                        viewModel.acceptNudge(activeNudge.id)
                        onOpenExitMoments()
                    },
                    onSnooze = { viewModel.snoozeNudge(activeNudge.id) },
                    onDismiss = { viewModel.dismissNudge(activeNudge.id) }
                )
            }
        }

        // 2. Asymmetric Hero: Mindy inside Score Ring + Today vs Daily Goal bar
        item {
            StitchHeroScoreCard(
                mss = mindlessScore,
                baseline = personalBaseline,
                dashboard = dashboard,
                last7Days = multiDayTrends.last7Days,
                dailyTargetMinutes = dailyTargetMinutes,
                collectionEnabled = readiness.collectionEnabled,
                mindyMood = mindyMood
            )
        }

        // 3. Staggered Asymmetric Telemetry Row (Coral Late-night 5 : Weekly 7)
        item {
            StitchAsymmetricTelemetryRow(
                lateNight = lateNight,
                last7Days = multiDayTrends.last7Days,
                last30Days = multiDayTrends.last30Days,
                historicalDayCount = multiDayTrends.historicalDayCount,
                baseline = personalBaseline
            )
        }

        // 4. Expressive 7-Day Arch Bar Chart
        item {
            StitchSevenDayChartCard(
                days = multiDayTrends.last7Days,
                historicalDayCount = multiDayTrends.historicalDayCount,
                onDeepDive = onOpenTrends
            )
        }

        // 5. Behavioral Insight + Personalized Suggestion Card
        item {
            StitchObservationCard(
                expression = mindyMood,
                headline = observationHeadline,
                body = mindyLine,
                primaryLabel = if (setupComplete) "Tune daily goal" else "Open Status & Setup",
                onPrimaryClick = if (setupComplete) onOpenGoals else onOpenStatusDiagnostics,
                secondaryLabel = "Preview Exit Moment",
                onSecondaryClick = onOpenExitMoments
            )
        }

        // 6. Real App Breakdown (or calm Setup card when no today usage yet)
        item {
            TodayAppsOrEmptyCard(
                hasAnyTodayData = hasAnyTodayData,
                setupComplete = setupComplete,
                dashboard = dashboard,
                onViewTrends = onOpenTrends,
                onOpenStatus = onOpenStatusDiagnostics,
                onOpenInterventions = onOpenInterventions
            )
        }

        // 7. Topic distribution (conditional rule-based classifier from captured text/OCR)
        item {
            TopicDistributionCard(topics = topicDistribution)
        }

        // 8. Honest non-clinical transparency footnote
        item {
            Text(
                text = mindlessScore.disclaimer,
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary,
                modifier = Modifier.padding(horizontal = MindScrollSpacing.xxs)
            )
        }
    }
}

@Composable
private fun StitchHomeHeader(
    dateLabel: String,
    greetingTitle: String,
    setupComplete: Boolean,
    serviceRunning: Boolean,
    interventionsEnabled: Boolean,
    onStatusOrNudgeClick: () -> Unit,
    onOpenExitMoments: () -> Unit
) {
    val isLive = setupComplete && serviceRunning
    val pillText = when {
        !isLive -> "Setup"
        interventionsEnabled -> "Nudges on"
        else -> "Nudges off"
    }
    val dotColor = when {
        !isLive -> MindScrollAmber
        interventionsEnabled -> MindScrollLime
        else -> MindScrollTextSecondary
    }
    val statusInteraction = remember { MutableInteractionSource() }
    val exitInteraction = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotion()

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
        ) {
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MindScrollTextSecondary
            )
            Text(
                text = greetingTitle,
                style = MaterialTheme.typography.headlineLarge,
                color = MindScrollTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .mindScrollPressScale(statusInteraction, reducedMotion = reducedMotion)
                    .clip(RoundedCornerShape(MindScrollRadii.pill))
                    .clickable(
                        interactionSource = statusInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onStatusOrNudgeClick
                    ),
                shape = RoundedCornerShape(MindScrollRadii.pill),
                color = MindScrollSurface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (!isLive) MindScrollAmber.copy(alpha = 0.55f) else MindScrollBorder
                )
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = MindScrollSpacing.md,
                        vertical = MindScrollSpacing.xs
                    ),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (!isLive) MindScrollAmber else MindScrollTextPrimary,
                        maxLines = 1
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .size(44.dp)
                    .mindScrollPressScale(exitInteraction, reducedMotion = reducedMotion)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = exitInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onOpenExitMoments
                    ),
                shape = CircleShape,
                color = MindScrollSurface,
                border = BorderStroke(1.dp, MindScrollBorder)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Star,
                        contentDescription = "Open Exit Moments",
                        tint = MindScrollAmber,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StitchHeroScoreCard(
    mss: MssResult,
    baseline: PersonalBaseline,
    dashboard: TodayDashboardSnapshot,
    last7Days: List<DailyTrendPoint>,
    dailyTargetMinutes: Int,
    collectionEnabled: Boolean,
    mindyMood: MindyExpression
) {
    val bandColor = when (mss.band) {
        MssBand.CALM -> MindScrollLime
        MssBand.MODERATE -> MindScrollAmber
        MssBand.HIGH -> MindScrollCoral
        MssBand.UNAVAILABLE -> MindScrollTextSecondary
    }

    val yesterdayComparison = remember(last7Days, dashboard.effectiveTotalDurationMs) {
        if (last7Days.size >= 2) {
            val yesterdayMs = last7Days[last7Days.size - 2].durationMs
            val todayMs = dashboard.effectiveTotalDurationMs
            if (yesterdayMs > 0L && todayMs > 0L) {
                val pctDelta = (((todayMs - yesterdayMs).toDouble() / yesterdayMs.toDouble()) * 100.0).toInt()
                when {
                    pctDelta < -2 -> "${-pctDelta}% lighter than yesterday"
                    pctDelta > 2 -> "+$pctDelta% vs yesterday"
                    else -> "Matching yesterday's pace"
                }
            } else {
                null
            }
        } else {
            null
        }
    }

    val activeFactorsSummary = remember(mss.factors) {
        mss.factors
            .filter { it.available && it.normalizedValue != null }
            .joinToString(" · ") { "${it.code} ${((it.normalizedValue ?: 0.0) * 100).toInt()}%" }
    }

    val heroSubtitle = when {
        mss.score == null && !collectionEnabled ->
            "Turn collection ON to measure your scroll loops."
        mss.score == null ->
            "Baseline ${baseline.observationDays}/${baseline.requiredDays}d · Browse a watched app to compute."
        yesterdayComparison != null ->
            "$yesterdayComparison · ${mss.band.label}"
        else ->
            "${mss.band.label}${if (mss.isEstimate) " (Est.)" else ""} · Baseline ${baseline.observationDays}/${baseline.requiredDays}d"
    }

    val targetMs = (dailyTargetMinutes.coerceAtLeast(15)) * 60_000L
    val usedMs = dashboard.effectiveTotalDurationMs.coerceAtLeast(0L)
    val goalProgress = (usedMs.toFloat() / targetMs.toFloat()).coerceIn(0f, 1f)
    val goalAccent = when {
        usedMs > targetMs -> MindScrollCoral
        goalProgress >= 0.85f -> MindScrollAmber
        else -> MindScrollLime
    }
    val capStatusText = when {
        usedMs == 0L -> "No watched time logged today"
        usedMs <= targetMs -> "${TimeFormat.formatDuration(targetMs - usedMs)} left before your cap"
        else -> "${TimeFormat.formatDuration(usedMs - targetMs)} over today's cap"
    }

    MindScrollCard(
        shape = RoundedCornerShape(MindScrollRadii.xxl),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = MindScrollSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = MindScrollAmberContainer
                ) {
                    Text(
                        text = "Mindless Scroll Score",
                        style = MaterialTheme.typography.labelSmall,
                        color = MindScrollOnAmberContainer,
                        modifier = Modifier.padding(
                            horizontal = MindScrollSpacing.md,
                            vertical = MindScrollSpacing.xxs
                        )
                    )
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    Text(
                        text = mss.score?.toString() ?: "—",
                        style = MaterialTheme.typography.displaySmall,
                        color = if (mss.score != null) bandColor else MindScrollTextSecondary
                    )
                    Text(
                        text = "/ 100",
                        style = MaterialTheme.typography.titleMedium,
                        color = MindScrollTextSecondary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                Text(
                    text = heroSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )

                if (activeFactorsSummary.isNotEmpty()) {
                    Text(
                        text = activeFactorsSummary,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MindScrollAmber
                    )
                }
            }

            MindScrollScoreRing(
                progress = mss.score?.div(100f),
                size = 128.dp,
                strokeWidth = 10.dp,
                accentColor = bandColor,
                trackColor = MindScrollSurfaceElevated
            ) {
                MindyMascot(
                    expression = mindyMood,
                    size = 78.dp,
                    ambientFloat = true
                )
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.md))

        // Embedded Today vs Daily Goal bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(MindScrollRadii.xl),
            color = MindScrollSurfaceElevated,
            border = BorderStroke(1.dp, MindScrollBorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(MindScrollSpacing.md),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                    ) {
                        Text(
                            text = TimeFormat.formatDuration(usedMs),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MindScrollTextPrimary
                        )
                        Text(
                            text = "total today",
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollTextSecondary,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    Text(
                        text = "GOAL ${TimeFormat.formatDuration(targetMs)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = goalAccent
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MindScrollRadii.pill))
                        .background(MindScrollBackground)
                        .padding(2.dp)
                ) {
                    MindScrollProgressBar(
                        progress = goalProgress,
                        accentColor = goalAccent,
                        trackColor = Color.Transparent,
                        height = 10.dp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = capStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollTextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${dashboard.reelCount} reels · ${dashboard.quickSkipCount} skips",
                        style = MaterialTheme.typography.labelSmall,
                        color = MindScrollCoral
                    )
                }
            }
        }
    }
}

@Composable
private fun StitchAsymmetricTelemetryRow(
    lateNight: LateNightSummary,
    last7Days: List<DailyTrendPoint>,
    last30Days: List<DailyTrendPoint>,
    historicalDayCount: Int,
    baseline: PersonalBaseline
) {
    val bedtimeShort = formatHourCompact(lateNight.bedtimeHour)
    val sevenDayTotalMs = remember(last7Days) { last7Days.sumOf { it.durationMs } }
    val sevenDayReels = remember(last7Days) { last7Days.sumOf { it.reelCount } }
    val activeDaysCount = remember(last7Days) { last7Days.count { it.durationMs > 0L } }

    val weekDeltaChip = remember(last30Days, historicalDayCount, baseline) {
        if (last30Days.size >= 14) {
            val currentWeekMs = last30Days.takeLast(7).sumOf { it.durationMs }
            val priorWeekMs = last30Days.dropLast(7).takeLast(7).sumOf { it.durationMs }
            if (priorWeekMs > 0L) {
                val deltaPct = (((currentWeekMs - priorWeekMs).toDouble() / priorWeekMs.toDouble()) * 100.0).toInt()
                if (deltaPct > 0) "+$deltaPct%" else "$deltaPct%"
            } else {
                "${historicalDayCount + 1}d"
            }
        } else {
            "${baseline.observationDays}/${baseline.requiredDays}d"
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
    ) {
        // Left 5 cols: Coral Late-Night card
        Surface(
            modifier = Modifier
                .weight(5f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(MindScrollRadii.xl),
            color = MindScrollCoralContainer,
            border = BorderStroke(1.dp, MindScrollBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(MindScrollSpacing.md),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(MindScrollCoral)
                    )
                    Text(
                        text = ">$bedtimeShort",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MindScrollOnCoralContainer
                    )
                }
                Spacer(Modifier.height(MindScrollSpacing.md))
                Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)) {
                    Text(
                        text = TimeFormat.formatDuration(lateNight.durationMs),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MindScrollOnCoralContainer
                    )
                    Text(
                        text = if (lateNight.hasData) {
                            "${lateNight.sessionCount} late session(s)"
                        } else {
                            "Late-night scroll"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollOnCoralContainer.copy(alpha = 0.88f)
                    )
                }
            }
        }

        // Right 7 cols: 7-Day real usage & baseline summary
        Surface(
            modifier = Modifier
                .weight(7f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(MindScrollRadii.xl),
            color = MindScrollSurface,
            border = BorderStroke(1.dp, MindScrollBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(MindScrollSpacing.md),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (last30Days.size >= 14) "vs. Last Week" else "7-Day Total",
                        style = MaterialTheme.typography.labelMedium,
                        color = MindScrollTextPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(MindScrollRadii.pill),
                        color = MindScrollLimeContainer
                    ) {
                        Text(
                            text = weekDeltaChip,
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollOnLimeContainer,
                            modifier = Modifier.padding(
                                horizontal = MindScrollSpacing.xs,
                                vertical = MindScrollSpacing.xxs
                            )
                        )
                    }
                }
                Spacer(Modifier.height(MindScrollSpacing.md))
                Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)) {
                    Text(
                        text = TimeFormat.formatDuration(sevenDayTotalMs),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MindScrollTextPrimary
                    )
                    Text(
                        text = if (sevenDayReels > 0) {
                            "$sevenDayReels reels · $activeDaysCount active day(s)"
                        } else {
                            "Baseline: ${baseline.status.label}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun StitchSevenDayChartCard(
    days: List<DailyTrendPoint>,
    historicalDayCount: Int,
    onDeepDive: () -> Unit
) {
    val zone = ZoneId.systemDefault()
    val displayDays = remember(days) {
        if (days.size == 7) {
            days.map { point ->
                val label = Instant.ofEpochMilli(point.dayStartMs)
                    .atZone(zone)
                    .toLocalDate()
                    .dayOfWeek
                    .getDisplayName(TextStyle.NARROW, Locale.getDefault())
                label to point.durationMs
            }
        } else {
            val today = LocalDate.now()
            (6 downTo 0).map { offset ->
                val label = today.minusDays(offset.toLong())
                    .dayOfWeek
                    .getDisplayName(TextStyle.NARROW, Locale.getDefault())
                label to 0L
            }
        }
    }

    val maxMs = displayDays.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
    val peakPriorIndex = remember(displayDays) {
        val prior = displayDays.dropLast(1)
        val best = prior.withIndex().maxByOrNull { it.value.second }
        if (best != null && best.value.second > 0L) best.index else -1
    }

    val reducedMotion = rememberReducedMotion()
    var chartVisible by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) { chartVisible = true }
    val growthFactor by animateFloatAsState(
        targetValue = if (chartVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MindScrollDurations.CHART_DRAW_MS,
            delayMillis = if (reducedMotion) 0 else 80,
            easing = MindScrollEasings.ChartDraw
        ),
        label = "stitch7DayArchBars"
    )

    MindScrollCard(
        shape = RoundedCornerShape(MindScrollRadii.xxl),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "7-day scroll rhythm",
                    style = MaterialTheme.typography.titleLarge,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = "Watched time per day",
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }
            Text(
                text = "Deep dive",
                style = MaterialTheme.typography.labelMedium,
                color = MindScrollAmber,
                modifier = Modifier
                    .clip(RoundedCornerShape(MindScrollRadii.pill))
                    .clickable(role = Role.Button, onClick = onDeepDive)
                    .padding(horizontal = MindScrollSpacing.xs, vertical = MindScrollSpacing.xxs)
            )
        }

        Spacer(Modifier.height(MindScrollSpacing.md))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
            verticalAlignment = Alignment.Bottom
        ) {
            displayDays.forEachIndexed { index, (label, durationMs) ->
                val isToday = index == displayDays.lastIndex
                val isPeakPrior = index == peakPriorIndex
                val fraction = (durationMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                val targetHeightDp = if (durationMs > 0L) (22f + fraction * 84f) else 12f
                val animatedHeight = (targetHeightDp * if (durationMs > 0L) growthFactor else 1f).coerceAtLeast(8f).dp

                val barColor = when {
                    isToday && durationMs > 0L -> MindScrollAmber
                    isPeakPrior && durationMs > 0L -> MindScrollCoral
                    durationMs > 0L -> MindScrollLime
                    else -> MindScrollSurfaceHighest
                }
                val labelColor = when {
                    isToday -> MindScrollAmber
                    isPeakPrior -> MindScrollCoral
                    durationMs > 0L -> MindScrollLime
                    else -> MindScrollTextSecondary
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(animatedHeight)
                            .clip(
                                RoundedCornerShape(
                                    topStart = MindScrollRadii.pill,
                                    topEnd = MindScrollRadii.pill
                                )
                            )
                            .background(barColor)
                    )
                    Spacer(Modifier.height(MindScrollSpacing.xxs))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = labelColor
                    )
                }
            }
        }

        if (historicalDayCount == 0) {
            Spacer(Modifier.height(MindScrollSpacing.xs))
            Text(
                text = "Day 1 active — prior days persist automatically via daily rollups after 24h.",
                style = MaterialTheme.typography.bodySmall,
                color = MindScrollTextSecondary
            )
        }
    }
}

@Composable
private fun StitchObservationCard(
    expression: MindyExpression,
    headline: String,
    body: String,
    primaryLabel: String,
    onPrimaryClick: () -> Unit,
    secondaryLabel: String,
    onSecondaryClick: () -> Unit
) {
    MindScrollCard(
        elevated = true,
        shape = RoundedCornerShape(MindScrollRadii.xxl),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MindScrollBackground),
                contentAlignment = Alignment.Center
            ) {
                MindyMascot(expression = expression, size = 40.dp)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
            ) {
                Text(
                    text = "Mindy's observation",
                    style = MaterialTheme.typography.labelSmall,
                    color = MindScrollAmber
                )
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleLarge,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MindScrollTextSecondary
                )
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
        ) {
            Button(
                onClick = onPrimaryClick,
                shape = RoundedCornerShape(MindScrollRadii.pill),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MindScrollAmber,
                    contentColor = MindScrollOnAmber
                ),
                contentPadding = PaddingValues(
                    horizontal = MindScrollSpacing.md,
                    vertical = MindScrollSpacing.xs
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
            ) {
                Text(
                    text = primaryLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onSecondaryClick,
                shape = RoundedCornerShape(MindScrollRadii.pill),
                border = BorderStroke(1.dp, MindScrollBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MindScrollSurface,
                    contentColor = MindScrollTextPrimary
                ),
                contentPadding = PaddingValues(
                    horizontal = MindScrollSpacing.md,
                    vertical = MindScrollSpacing.xs
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
            ) {
                Text(
                    text = secondaryLabel,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TodayAppsOrEmptyCard(
    hasAnyTodayData: Boolean,
    setupComplete: Boolean,
    dashboard: TodayDashboardSnapshot,
    onViewTrends: () -> Unit,
    onOpenStatus: () -> Unit,
    onOpenInterventions: () -> Unit
) {
    MindScrollCard(
        shape = RoundedCornerShape(MindScrollRadii.xl),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        if (!hasAnyTodayData) {
            Text(
                text = if (setupComplete) "Ready to capture today's apps" else "Finish Android capture setup",
                style = MaterialTheme.typography.titleMedium,
                color = MindScrollTextPrimary
            )
            Spacer(Modifier.height(MindScrollSpacing.xxs))
            Text(
                text = if (setupComplete) {
                    "Once you open a watched app, per-app breakdowns, sessions, and reel dwell stats appear here automatically."
                } else {
                    "Enable Collection, Accessibility, and Usage Access in Status & Setup to start logging watched apps locally."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MindScrollTextSecondary
            )
            Spacer(Modifier.height(MindScrollSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                MindScrollSecondaryButton(
                    text = "Open Status & Setup",
                    onClick = onOpenStatus,
                    modifier = Modifier.weight(1f)
                )
                MindScrollSecondaryButton(
                    text = "Nudge Controls",
                    onClick = onOpenInterventions,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Watched apps today",
                    style = MaterialTheme.typography.titleMedium,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = "${dashboard.sessionCount} sessions",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MindScrollTextSecondary
                )
            }
            Spacer(Modifier.height(MindScrollSpacing.xxs))
            Text(
                text = "${dashboard.scrollCount} scrolls · ${dashboard.engagementClickCount} clicks · ${TimeFormat.formatDuration(dashboard.reelDwellMs)} reel dwell",
                style = MaterialTheme.typography.bodySmall,
                color = MindScrollTextSecondary
            )

            if (dashboard.appBreakdowns.isNotEmpty()) {
                Spacer(Modifier.height(MindScrollSpacing.sm))
                val maxDuration = dashboard.appBreakdowns
                    .maxOfOrNull { it.effectiveDurationMs }
                    ?.coerceAtLeast(1L) ?: 1L
                Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
                    dashboard.appBreakdowns.take(4).forEach { app ->
                        AppBreakdownRow(app = app, maxDurationMs = maxDuration)
                    }
                }
            }

            Spacer(Modifier.height(MindScrollSpacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                MindScrollSecondaryButton(
                    text = "Explore Trends",
                    onClick = onViewTrends,
                    modifier = Modifier.weight(1f)
                )
                MindScrollSecondaryButton(
                    text = "Status & Nudges",
                    onClick = onOpenStatus,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AppBreakdownRow(
    app: AppUsageSummary,
    maxDurationMs: Long
) {
    val progress = (app.effectiveDurationMs.toFloat() / maxDurationMs.toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = app.displayName,
                style = MaterialTheme.typography.bodyMedium,
                color = MindScrollTextPrimary
            )
            val detail = if (app.reelCount > 0) {
                "${TimeFormat.formatDuration(app.effectiveDurationMs)} · ${app.reelCount} reels"
            } else {
                TimeFormat.formatDuration(app.effectiveDurationMs)
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.labelMedium,
                color = MindScrollTextSecondary
            )
        }
        MindScrollProgressBar(
            progress = progress,
            accentColor = if (app.reelCount > 0) MindScrollLime else MindScrollAmber,
            height = 6.dp
        )
    }
}

@Composable
private fun TopicDistributionCard(topics: TopicDistributionSummary) {
    MindScrollCard(
        shape = RoundedCornerShape(MindScrollRadii.xl),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Topic distribution",
                style = MaterialTheme.typography.titleMedium,
                color = MindScrollTextPrimary
            )
            Surface(
                shape = RoundedCornerShape(MindScrollRadii.pill),
                color = if (topics.available) MindScrollLimeContainer else MindScrollSurfaceElevated,
                border = BorderStroke(1.dp, MindScrollBorderSubtle)
            ) {
                Text(
                    text = if (topics.available) "${topics.totalSamples} samples" else "Unavailable",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (topics.available) MindScrollOnLimeContainer else MindScrollTextSecondary,
                    modifier = Modifier.padding(
                        horizontal = MindScrollSpacing.xs,
                        vertical = MindScrollSpacing.xxs
                    )
                )
            }
        }
        Spacer(Modifier.height(MindScrollSpacing.xs))
        if (!topics.available) {
            Text(
                text = "No readable captions, hashtags, or OCR snippets captured today. Feeds without accessible metadata remain unavailable.",
                style = MaterialTheme.typography.bodySmall,
                color = MindScrollTextSecondary
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
                topics.slices.take(4).forEach { slice ->
                    val pct = (slice.share * 100).toInt()
                    val isUnknown = slice.topic == "Unknown"
                    Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = slice.topic,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isUnknown) MindScrollTextSecondary else MindScrollTextPrimary
                            )
                            Text(
                                text = "$pct% (${slice.count})",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isUnknown) MindScrollTextSecondary else MindScrollAmber
                            )
                        }
                        MindScrollProgressBar(
                            progress = slice.share,
                            accentColor = if (isUnknown) MindScrollTextSecondary else MindScrollAmber,
                            height = 5.dp
                        )
                    }
                }
            }
            Spacer(Modifier.height(MindScrollSpacing.xs))
            Text(
                text = topics.limitationNote,
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )
        }
    }
}

private data class HomeObservation(
    val expression: MindyExpression,
    val headline: String,
    val body: String
)

private fun pickHomeObservation(
    readiness: CaptureReadiness,
    hasAnyTodayData: Boolean,
    dashboard: TodayDashboardSnapshot,
    lateNight: LateNightSummary,
    mss: MssResult,
    dailyTargetMinutes: Int,
    last7Days: List<DailyTrendPoint>,
    personality: String,
    alternatives: Set<String>
): HomeObservation {
    val altHint = alternatives.firstOrNull()?.let { " Saved reset idea: $it." } ?: ""
    val yesterdayMs = if (last7Days.size >= 2) last7Days[last7Days.size - 2].durationMs else 0L
    val deltaPct = if (yesterdayMs > 0L && dashboard.effectiveTotalDurationMs > 0L) {
        (((dashboard.effectiveTotalDurationMs - yesterdayMs).toDouble() / yesterdayMs.toDouble()) * 100.0).toInt()
    } else {
        null
    }
    val scoreMood = pickMascotExpressionForState(
        mssScore = mss.score,
        mssBand = mss.band,
        collectionEnabled = readiness.collectionEnabled,
        hasAnyTodayData = hasAnyTodayData,
        lateNightDurationMs = lateNight.durationMs,
        quickSkipCount = dashboard.quickSkipCount,
        usedDurationMs = dashboard.effectiveTotalDurationMs,
        dailyTargetMinutes = dailyTargetMinutes,
        deltaVsYesterdayPct = deltaPct
    )

    if (!readiness.collectionEnabled) {
        return HomeObservation(
            expression = scoreMood,
            headline = "Tracking is paused right now",
            body = "Flip Collection back ON in Status & Setup whenever you want live local scroll insights.$altHint"
        )
    }

    if (!readiness.accessibilityEnabled || !readiness.usageAccessEnabled) {
        return HomeObservation(
            expression = scoreMood,
            headline = "Waiting on Android capture permissions",
            body = "Grant Accessibility & Usage Access in Status & Setup so Mindy can track watched sessions on-device."
        )
    }

    if (!hasAnyTodayData) {
        return HomeObservation(
            expression = scoreMood,
            headline = "All quiet on watched feeds today",
            body = "No watched sessions logged yet today. Open a tracked app to begin building your baseline.$altHint"
        )
    }

    if (lateNight.hasData) {
        val lateStr = TimeFormat.formatDuration(lateNight.durationMs)
        val line = when (personality) {
            "Sarcastic" -> "$lateStr past your bedtime already — your pillow filed a missing-person report.$altHint"
            "Minimal" -> "$lateStr logged past bedtime today.$altHint"
            else -> "$lateStr overlapped your bedtime window today. Worth winding down early tonight.$altHint"
        }
        return HomeObservation(
            expression = scoreMood,
            headline = "Late-night scroll window active",
            body = line
        )
    }

    if (dashboard.quickSkipCount >= 10) {
        val line = when (personality) {
            "Sarcastic" -> "${dashboard.quickSkipCount} quick skips today. Still hunting for the one good reel?$altHint"
            "Minimal" -> "${dashboard.quickSkipCount} quick-skip reels logged today.$altHint"
            else -> "Noticed ${dashboard.quickSkipCount} quick skips today — easy sign the feed isn't hitting.$altHint"
        }
        return HomeObservation(
            expression = scoreMood,
            headline = "${dashboard.quickSkipCount} rapid quick-skips spotted",
            body = line
        )
    }

    if (mss.band == MssBand.HIGH) {
        return HomeObservation(
            expression = scoreMood,
            headline = "High scroll drift today (MSS ${mss.score ?: "—"})",
            body = "Sessions have been dense today. Try a quick offline reset before opening the next feed.$altHint"
        )
    }

    val topApp = dashboard.appBreakdowns.firstOrNull()
    val headline = if (topApp != null) {
        "${topApp.displayName} leads today's screen time"
    } else {
        "Steady rhythm across today's sessions"
    }
    val totalStr = TimeFormat.formatDuration(dashboard.effectiveTotalDurationMs)
    return HomeObservation(
        expression = scoreMood,
        headline = headline,
        body = "Logged $totalStr and ${dashboard.reelCount} reel(s) across watched apps so far today.$altHint"
    )
}

private fun greetingForHour(hour24: Int): String = when (hour24) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Late night"
}

private fun formatHourCompact(hour24: Int): String {
    val h = hour24.coerceIn(0, 23)
    return when {
        h == 0 -> "12 AM"
        h < 12 -> "$h AM"
        h == 12 -> "12 PM"
        else -> "${h - 12} PM"
    }
}
