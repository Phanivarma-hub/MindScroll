package com.dynobyte.mindscroll.ui.screens

import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.data.AppUsageSummary
import com.dynobyte.mindscroll.data.DailyTrendPoint
import com.dynobyte.mindscroll.data.LateNightSummary
import com.dynobyte.mindscroll.data.SessionOverview
import com.dynobyte.mindscroll.data.TodayDashboardSnapshot
import com.dynobyte.mindscroll.debug.Exporter
import com.dynobyte.mindscroll.intelligence.BaselineStatus
import com.dynobyte.mindscroll.intelligence.MssBand
import com.dynobyte.mindscroll.intelligence.MssResult
import com.dynobyte.mindscroll.intelligence.PersonalBaseline
import com.dynobyte.mindscroll.intelligence.TopicDistributionSummary
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollDurations
import com.dynobyte.mindscroll.ui.designsystem.MindScrollEasings
import com.dynobyte.mindscroll.ui.designsystem.MindScrollPrimaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollProgressBar
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSecondaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollStateCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollStateKind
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
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class TrendsWindow(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

private val ThreeHourLabels = listOf("12a", "3a", "6a", "9a", "12p", "3p", "6p", "9p")

@Composable
fun TrendsScreen(
    viewModel: MindScrollViewModel,
    onOpenSessionDetail: (Long) -> Unit,
    onOpenLogsExportDiagnostics: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val dashboard by viewModel.todayDashboard.collectAsStateWithLifecycle()
    val lateNight by viewModel.lateNightSummary.collectAsStateWithLifecycle()
    val sessions by viewModel.recentSessionOverviews.collectAsStateWithLifecycle()
    val multiDayTrends by viewModel.multiDayTrends.collectAsStateWithLifecycle()
    val personalBaseline by viewModel.personalBaseline.collectAsStateWithLifecycle()
    val mindlessScore by viewModel.mindlessScore.collectAsStateWithLifecycle()
    val topicDistribution by viewModel.topicDistribution.collectAsStateWithLifecycle()
    val dailyTargetMinutes by viewModel.dailyUsageTargetMinutes.collectAsStateWithLifecycle()
    val readiness by viewModel.captureReadiness.collectAsStateWithLifecycle()

    val scoreExpression = remember(
        mindlessScore,
        readiness.collectionEnabled,
        dashboard,
        lateNight,
        dailyTargetMinutes,
        multiDayTrends.last7Days
    ) {
        val prevDayMs = if (multiDayTrends.last7Days.size >= 2) {
            multiDayTrends.last7Days[multiDayTrends.last7Days.size - 2].durationMs
        } else {
            0L
        }
        val deltaPct = if (prevDayMs > 0L && dashboard.effectiveTotalDurationMs > 0L) {
            (((dashboard.effectiveTotalDurationMs - prevDayMs).toDouble() / prevDayMs.toDouble()) * 100.0).toInt()
        } else {
            null
        }
        val hasData = dashboard.effectiveTotalDurationMs > 0L ||
            dashboard.sessionCount > 0 ||
            dashboard.reelCount > 0 ||
            dashboard.scrollCount > 0
        pickMascotExpressionForState(
            mssScore = mindlessScore.score,
            mssBand = mindlessScore.band,
            collectionEnabled = readiness.collectionEnabled,
            hasAnyTodayData = hasData,
            lateNightDurationMs = lateNight.durationMs,
            quickSkipCount = dashboard.quickSkipCount,
            usedDurationMs = dashboard.effectiveTotalDurationMs,
            dailyTargetMinutes = dailyTargetMinutes,
            deltaVsYesterdayPct = deltaPct
        )
    }

    var selectedWindow by remember { mutableStateOf(TrendsWindow.DAILY) }
    var busyExportKind by remember { mutableStateOf<String?>(null) }
    var exportStatus by remember { mutableStateOf<String?>(null) }
    var exportError by remember { mutableStateOf(false) }

    fun launchShare(files: List<java.io.File>, mimeType: String, title: String) {
        val intent = Exporter.shareIntent(context, files, mimeType)
        context.startActivity(Intent.createChooser(intent, title))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MindScrollBackground),
        contentPadding = PaddingValues(
            horizontal = MindScrollSpacing.lg,
            vertical = MindScrollSpacing.lg
        ),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.lg)
    ) {
        // 1. Editorial Header & 3-Tab Pill Control
        item {
            StitchTrendsHeader(
                selectedWindow = selectedWindow,
                onSelectWindow = { selectedWindow = it }
            )
        }

        // 2. Smooth Bezier Trend Curve + Mindy Commentary
        item {
            StitchTrendCurveHeroCard(
                selectedWindow = selectedWindow,
                dashboard = dashboard,
                sessions = sessions,
                last7Days = multiDayTrends.last7Days,
                last30Days = multiDayTrends.last30Days,
                historicalDayCount = multiDayTrends.historicalDayCount,
                lateNight = lateNight,
                mss = mindlessScore,
                dailyExpression = scoreExpression
            )
        }

        when (selectedWindow) {
            TrendsWindow.DAILY -> {
                // 3. Proportional Ribbon + Borderless Ranked App Breakdown
                item {
                    AppProportionBreakdownCard(
                        dashboard = dashboard,
                        breakdowns = dashboard.appBreakdowns
                    )
                }

                // 4. Asymmetric Pair: Coral Late-Night + 3-Day Baseline Stepper
                item {
                    LateNightAndBaselinePair(
                        lateNight = lateNight,
                        baseline = personalBaseline
                    )
                }

                // 5. Organized SLR + Disabled E/N MSS Signal Meter
                item {
                    MindlessScoreMeterCard(
                        mss = mindlessScore,
                        scoreExpression = scoreExpression
                    )
                }

                // 6. Organic Pill Topic Cluster
                item { TopicPillClusterSection(topics = topicDistribution) }

                // 7. Editorial Timeline Session History Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent sessions",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MindScrollTextPrimary
                        )
                        Text(
                            text = "${sessions.size} retained (24h)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollTextSecondary
                        )
                    }
                }

                if (sessions.isEmpty()) {
                    item {
                        MindScrollStateCard(
                            title = "No sessions recorded yet",
                            message = "Once Usage Access is granted and collection is ON, foreground sessions for watched apps appear here.",
                            kind = MindScrollStateKind.EMPTY,
                            expression = MindyExpression.CURIOUS
                        )
                    }
                } else {
                    itemsIndexed(sessions, key = { _, item -> item.id }) { index, session ->
                        SessionTimelineRow(
                            session = session,
                            bedtimeHour = lateNight.bedtimeHour,
                            isLast = index == sessions.lastIndex,
                            onClick = { onOpenSessionDetail(session.id) }
                        )
                    }
                }
            }

            TrendsWindow.WEEKLY, TrendsWindow.MONTHLY -> {
                val points = if (selectedWindow == TrendsWindow.WEEKLY) {
                    multiDayTrends.last7Days
                } else {
                    multiDayTrends.last30Days
                }
                item {
                    MultiDayTrendsSection(
                        title = "${selectedWindow.label} summary",
                        points = points,
                        historicalDayCount = multiDayTrends.historicalDayCount
                    )
                }

                item {
                    LateNightAndBaselinePair(
                        lateNight = lateNight,
                        baseline = personalBaseline
                    )
                }

                item {
                    MindlessScoreMeterCard(
                        mss = mindlessScore,
                        scoreExpression = scoreExpression
                    )
                }
            }
        }

        item {
            ExportEntryCard(
                busyKind = busyExportKind,
                statusMessage = exportStatus,
                isError = exportError,
                onExportJson = {
                    scope.launch {
                        busyExportKind = "json"
                        exportStatus = null
                        exportError = false
                        try {
                            val file = viewModel.exportJson()
                            launchShare(listOf(file), "application/json", "Share MindScroll JSON")
                            exportStatus = "Exported ${file.name}"
                        } catch (t: Throwable) {
                            if (t is CancellationException) throw t
                            exportError = true
                            exportStatus = "JSON export failed: ${t.message ?: "unknown error"}"
                        } finally {
                            busyExportKind = null
                        }
                    }
                },
                onExportCsv = {
                    scope.launch {
                        busyExportKind = "csv"
                        exportStatus = null
                        exportError = false
                        try {
                            val files = viewModel.exportCsv()
                            launchShare(files, "text/csv", "Share MindScroll CSV")
                            exportStatus = "Exported ${files.size} CSV files"
                        } catch (t: Throwable) {
                            if (t is CancellationException) throw t
                            exportError = true
                            exportStatus = "CSV export failed: ${t.message ?: "unknown error"}"
                        } finally {
                            busyExportKind = null
                        }
                    }
                },
                onOpenLogs = onOpenLogsExportDiagnostics
            )
        }
    }
}

@Composable
private fun StitchTrendsHeader(
    selectedWindow: TrendsWindow,
    onSelectWindow: (TrendsWindow) -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Trends",
                style = MaterialTheme.typography.headlineLarge,
                color = MindScrollTextPrimary
            )
            Text(
                text = "LOCAL TELEMETRY",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MindScrollTextSecondary
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(MindScrollRadii.pill),
            color = MindScrollSurface,
            border = BorderStroke(1.dp, MindScrollBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(MindScrollSpacing.xxs),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrendsWindow.entries.forEach { window ->
                    val selected = selectedWindow == window
                    val interactionSource = remember { MutableInteractionSource() }
                    val pillShape = RoundedCornerShape(MindScrollRadii.pill)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .mindScrollPressScale(interactionSource, reducedMotion = reducedMotion)
                            .clip(pillShape)
                            .background(if (selected) MindScrollAmber else Color.Transparent)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelectWindow(window) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = window.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (selected) MindScrollOnAmber else MindScrollTextSecondary
                        )
                    }
                }
            }
        }
    }
}

private data class TrendHeroModel(
    val eyebrow: String,
    val totalLabel: String,
    val badgeText: String?,
    val badgeColor: Color,
    val points: List<Float>,
    val axisLabels: List<String>,
    val peakIndex: Int,
    val commentary: String,
    val expression: MindyExpression
)

@Composable
private fun StitchTrendCurveHeroCard(
    selectedWindow: TrendsWindow,
    dashboard: TodayDashboardSnapshot,
    sessions: List<SessionOverview>,
    last7Days: List<DailyTrendPoint>,
    last30Days: List<DailyTrendPoint>,
    historicalDayCount: Int,
    lateNight: LateNightSummary,
    mss: MssResult,
    dailyExpression: MindyExpression
) {
    val zone = ZoneId.systemDefault()
    val model = remember(
        selectedWindow,
        dashboard,
        sessions,
        last7Days,
        last30Days,
        historicalDayCount,
        lateNight,
        mss,
        dailyExpression
    ) {
        when (selectedWindow) {
            TrendsWindow.DAILY -> {
                val buckets = computeThreeHourBuckets(dashboard.dayStartEpochMs, sessions)
                val maxBucket = buckets.maxOrNull() ?: 0L
                val peakIdx = if (maxBucket > 0L) buckets.indexOfFirst { it == maxBucket } else -1
                val deltaTuple = computeDelta(
                    currentMs = dashboard.effectiveTotalDurationMs,
                    previousMs = if (last7Days.size >= 2) last7Days[last7Days.size - 2].durationMs else 0L
                )
                val commentary = when {
                    dashboard.effectiveTotalDurationMs == 0L && buckets.all { it == 0L } ->
                        "No watched scroll loops recorded yet today. Curve updates live as sessions close."
                    lateNight.hasData ->
                        "Late-night scroll detected (${TimeFormat.formatDuration(lateNight.durationMs)}). Early wind-down helps tomorrow's baseline."
                    peakIdx >= 0 ->
                        "Peak window around ${ThreeHourLabels[peakIdx]} (${TimeFormat.formatDuration(buckets[peakIdx])}) with ${dashboard.reelCount} reel(s) and ${dashboard.quickSkipCount} quick skip(s)."
                    else ->
                        "Logged ${TimeFormat.formatDuration(dashboard.effectiveTotalDurationMs)} across ${dashboard.appBreakdowns.size} watched app(s) today."
                }
                TrendHeroModel(
                    eyebrow = "Today's scroll trend",
                    totalLabel = TimeFormat.formatDuration(dashboard.effectiveTotalDurationMs),
                    badgeText = deltaTuple?.first ?: "${dashboard.reelCount} reels",
                    badgeColor = deltaTuple?.second ?: MindScrollAmber,
                    points = buckets.map { it.toFloat() },
                    axisLabels = listOf(
                        "12AM",
                        if (peakIdx >= 0) "${ThreeHourLabels[peakIdx].uppercase(Locale.getDefault())} PEAK" else "MIDDAY",
                        "NOW"
                    ),
                    peakIndex = peakIdx,
                    commentary = commentary,
                    expression = dailyExpression
                )
            }

            TrendsWindow.WEEKLY -> {
                val totalMs = last7Days.sumOf { it.durationMs }
                val totalReels = last7Days.sumOf { it.reelCount }
                val maxDay = last7Days.maxOfOrNull { it.durationMs } ?: 0L
                val peakIdx = if (maxDay > 0L) last7Days.indexOfFirst { it.durationMs == maxDay } else -1
                val deltaTuple = if (last30Days.size >= 14) {
                    val prev7 = last30Days.dropLast(7).takeLast(7).sumOf { it.durationMs }
                    computeDelta(totalMs, prev7)
                } else {
                    null
                }
                val startLabel = last7Days.firstOrNull()?.let { dayShort(it.dayStartMs, zone) } ?: "START"
                val endLabel = last7Days.lastOrNull()?.let { dayShort(it.dayStartMs, zone) } ?: "TODAY"
                val peakLabel = if (peakIdx >= 0) {
                    "${dayShort(last7Days[peakIdx].dayStartMs, zone)} PEAK"
                } else {
                    "7 DAYS"
                }
                val commentary = when {
                    totalMs == 0L ->
                        "No multi-day scroll totals yet. Daily totals lock in automatically as sessions pass 24 hours."
                    historicalDayCount == 0 ->
                        "Day 1 live total (${TimeFormat.formatDuration(totalMs)}). Prior days roll up automatically after 24 hours."
                    peakIdx >= 0 -> {
                        val peakDayName = Instant.ofEpochMilli(last7Days[peakIdx].dayStartMs)
                            .atZone(zone)
                            .toLocalDate()
                            .dayOfWeek
                            .getDisplayName(TextStyle.FULL, Locale.getDefault())
                        "$peakDayName saw your highest loop (${TimeFormat.formatDuration(maxDay)}), with $totalReels reels across 7 days."
                    }
                    else -> "Combined $historicalDayCount rolled-up day(s) with today's live activity."
                }
                val weeklyMood = when {
                    totalMs == 0L -> MindyExpression.CURIOUS
                    deltaTuple != null && deltaTuple.first.startsWith("-") -> MindyExpression.EXCITED
                    deltaTuple != null && deltaTuple.first.startsWith("+") -> MindyExpression.SAD
                    mss.band == MssBand.CALM -> MindyExpression.HAPPY
                    mss.band == MssBand.HIGH -> MindyExpression.VERY_SAD
                    else -> MindyExpression.CURIOUS
                }
                TrendHeroModel(
                    eyebrow = "7-day scroll trend",
                    totalLabel = TimeFormat.formatDuration(totalMs),
                    badgeText = deltaTuple?.first ?: "${historicalDayCount + 1}d active",
                    badgeColor = deltaTuple?.second ?: MindScrollLime,
                    points = if (last7Days.isEmpty()) List(7) { 0f } else last7Days.map { it.durationMs.toFloat() },
                    axisLabels = listOf(startLabel, peakLabel, endLabel),
                    peakIndex = peakIdx,
                    commentary = commentary,
                    expression = weeklyMood
                )
            }

            TrendsWindow.MONTHLY -> {
                val totalMs = last30Days.sumOf { it.durationMs }
                val totalReels = last30Days.sumOf { it.reelCount }
                val activeDays = last30Days.count { it.durationMs > 0L }
                val maxDay = last30Days.maxOfOrNull { it.durationMs } ?: 0L
                val peakIdx = if (maxDay > 0L) last30Days.indexOfFirst { it.durationMs == maxDay } else -1
                val commentary = when {
                    totalMs == 0L ->
                        "Monthly archive ready. Keep tracking enabled to build your 30-day trend curve."
                    historicalDayCount == 0 ->
                        "Day 1 active (${TimeFormat.formatDuration(totalMs)}). 30-day rollups preserve totals even after raw logs prune."
                    else ->
                        "Across $activeDays active day(s): ${TimeFormat.formatDuration(totalMs)} watched and $totalReels reels logged."
                }
                val monthlyMood = when {
                    totalMs == 0L -> MindyExpression.CURIOUS
                    mss.band == MssBand.CALM -> MindyExpression.HAPPY
                    mss.band == MssBand.HIGH -> MindyExpression.SAD
                    else -> MindyExpression.CURIOUS
                }
                TrendHeroModel(
                    eyebrow = "30-day scroll trend",
                    totalLabel = TimeFormat.formatDuration(totalMs),
                    badgeText = "$activeDays active d",
                    badgeColor = MindScrollLime,
                    points = if (last30Days.isEmpty()) List(14) { 0f } else last30Days.map { it.durationMs.toFloat() },
                    axisLabels = listOf("30D AGO", "PEAK", "TODAY"),
                    peakIndex = peakIdx,
                    commentary = commentary,
                    expression = monthlyMood
                )
            }
        }
    }

    val reducedMotion = rememberReducedMotion()
    var revealed by remember(selectedWindow) { mutableStateOf(reducedMotion) }
    LaunchedEffect(selectedWindow) { revealed = true }
    val drawProgress by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MindScrollDurations.CHART_DRAW_MS,
            delayMillis = if (reducedMotion) 0 else 80,
            easing = MindScrollEasings.ChartDraw
        ),
        label = "stitchTrendCurve"
    )

    MindScrollCard(
        shape = RoundedCornerShape(MindScrollRadii.xxl),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
            ) {
                Text(
                    text = model.eyebrow,
                    style = MaterialTheme.typography.labelSmall,
                    color = MindScrollCoral
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    Text(
                        text = model.totalLabel,
                        style = MaterialTheme.typography.displaySmall,
                        color = MindScrollTextPrimary
                    )
                    if (model.badgeText != null) {
                        Text(
                            text = model.badgeText,
                            style = MaterialTheme.typography.labelMedium,
                            color = model.badgeColor,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
            }

            MindyMascot(
                expression = model.expression,
                size = 64.dp,
                ambientFloat = true
            )
        }

        Spacer(Modifier.height(MindScrollSpacing.md))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(MindScrollRadii.xl),
            color = MindScrollBackground,
            border = BorderStroke(1.dp, MindScrollBorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(MindScrollSpacing.md),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                TrendAreaCanvas(
                    values = model.points,
                    peakIndex = model.peakIndex,
                    revealProgress = drawProgress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = model.axisLabels[0],
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MindScrollTextSecondary
                    )
                    Text(
                        text = model.axisLabels[1],
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = if (model.peakIndex >= 0) MindScrollCoral else MindScrollTextSecondary
                    )
                    Text(
                        text = model.axisLabels[2],
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = if (model.points.any { it > 0f }) MindScrollLime else MindScrollTextSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.md))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(MindScrollRadii.xl),
            color = MindScrollSurfaceElevated,
            border = BorderStroke(1.dp, MindScrollBorder)
        ) {
            Text(
                text = model.commentary,
                style = MaterialTheme.typography.bodyMedium,
                color = MindScrollTextSecondary,
                modifier = Modifier.padding(
                    horizontal = MindScrollSpacing.lg,
                    vertical = MindScrollSpacing.md
                )
            )
        }
    }
}

@Composable
private fun TrendAreaCanvas(
    values: List<Float>,
    peakIndex: Int,
    revealProgress: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val maxVal = values.maxOrNull()?.takeIf { it > 0f }
        if (values.size < 2 || maxVal == null) {
            val y = size.height * 0.8f
            drawLine(
                color = MindScrollBorder,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            return@Canvas
        }

        val padX = 6.dp.toPx()
        val topPad = 10.dp.toPx()
        val bottomPad = 8.dp.toPx()
        val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
        val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

        val coords = values.mapIndexed { idx, value ->
            val x = padX + usableW * (idx.toFloat() / (values.size - 1).toFloat())
            val norm = (value / maxVal).coerceIn(0f, 1f)
            val y = topPad + usableH * (1f - norm)
            Offset(x, y)
        }

        val strokePath = Path().apply {
            moveTo(coords.first().x, coords.first().y)
            for (i in 0 until coords.size - 1) {
                val p0 = coords[i]
                val p1 = coords[i + 1]
                val midX = (p0.x + p1.x) / 2f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(strokePath)
            lineTo(coords.last().x, size.height)
            lineTo(coords.first().x, size.height)
            close()
        }

        clipRect(right = size.width * revealProgress.coerceIn(0f, 1f)) {
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        MindScrollAmber.copy(alpha = 0.35f),
                        MindScrollAmber.copy(alpha = 0.0f)
                    ),
                    startY = 0f,
                    endY = size.height
                )
            )
            drawPath(
                path = strokePath,
                color = MindScrollAmber,
                style = Stroke(
                    width = 3.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }

        if (revealProgress >= 0.85f) {
            if (peakIndex in coords.indices) {
                val peakPt = coords[peakIndex]
                drawCircle(color = MindScrollBackground, radius = 6.5.dp.toPx(), center = peakPt)
                drawCircle(color = MindScrollCoral, radius = 4.5.dp.toPx(), center = peakPt)
            }
            val lastPt = coords.last()
            drawCircle(color = MindScrollBackground, radius = 6.5.dp.toPx(), center = lastPt)
            drawCircle(color = MindScrollLime, radius = 4.5.dp.toPx(), center = lastPt)
        }
    }
}

@Composable
private fun AppProportionBreakdownCard(
    dashboard: TodayDashboardSnapshot,
    breakdowns: List<AppUsageSummary>
) {
    val totalMs = breakdowns.sumOf { it.effectiveDurationMs }.coerceAtLeast(1L)
    val palette = listOf(
        Triple(MindScrollCoral, MindScrollCoralContainer, MindScrollOnCoralContainer),
        Triple(MindScrollAmber, MindScrollAmberContainer, MindScrollOnAmberContainer),
        Triple(MindScrollLime, MindScrollLimeContainer, MindScrollOnLimeContainer)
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
                    text = "App-wise breakdown",
                    style = MaterialTheme.typography.titleLarge,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = if (breakdowns.isNotEmpty()) {
                        "Share of today's ${TimeFormat.formatDuration(dashboard.effectiveTotalDurationMs)}"
                    } else {
                        "Watched apps since midnight"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }
            Surface(
                shape = RoundedCornerShape(MindScrollRadii.pill),
                color = MindScrollSurfaceElevated,
                border = BorderStroke(1.dp, MindScrollBorder)
            ) {
                Text(
                    text = "${breakdowns.size} APPS",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MindScrollTextSecondary,
                    modifier = Modifier.padding(
                        horizontal = MindScrollSpacing.md,
                        vertical = MindScrollSpacing.xxs
                    )
                )
            }
        }

        if (breakdowns.isEmpty()) {
            Spacer(Modifier.height(MindScrollSpacing.sm))
            Text(
                text = "No watched app activity recorded today yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MindScrollTextSecondary
            )
            return@MindScrollCard
        }

        Spacer(Modifier.height(MindScrollSpacing.md))

        // Segmented Proportion Ribbon
        val activeApps = breakdowns.filter { it.effectiveDurationMs > 0L }
        if (activeApps.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp)
                    .clip(RoundedCornerShape(MindScrollRadii.pill))
                    .background(MindScrollBackground)
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
            ) {
                activeApps.forEachIndexed { idx, app ->
                    val weight = (app.effectiveDurationMs.toFloat() / totalMs.toFloat()).coerceAtLeast(0.04f)
                    val color = palette[idx % palette.size].first
                    val shape = when {
                        activeApps.size == 1 -> RoundedCornerShape(MindScrollRadii.pill)
                        idx == 0 -> RoundedCornerShape(topStart = MindScrollRadii.pill, bottomStart = MindScrollRadii.pill)
                        idx == activeApps.lastIndex -> RoundedCornerShape(topEnd = MindScrollRadii.pill, bottomEnd = MindScrollRadii.pill)
                        else -> RoundedCornerShape(2.dp)
                    }
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxHeight()
                            .clip(shape)
                            .background(color)
                    )
                }
            }
            Spacer(Modifier.height(MindScrollSpacing.md))
        }

        // Borderless Ranked List
        breakdowns.forEachIndexed { idx, app ->
            val (accent, badgeBg, badgeFg) = palette[idx % palette.size]
            val sharePct = ((app.effectiveDurationMs.toDouble() / totalMs.toDouble()) * 100.0).toInt()
            val detail = buildString {
                append("${app.sessionCount} sessions")
                if (app.reelCount > 0) append(" · ${app.reelCount} reels")
                else if (app.scrollCount > 0) append(" · ${app.scrollCount} scrolls")
            }

            if (idx > 0) {
                HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = MindScrollSpacing.sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = MindScrollSpacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(badgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = appMonogram(app.displayName),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg
                        )
                    }
                    Column {
                        Text(
                            text = app.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MindScrollTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = TimeFormat.formatDuration(app.effectiveDurationMs),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                        color = MindScrollTextPrimary
                    )
                    Text(
                        text = "$sharePct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
            }
        }
    }
}

@Composable
private fun LateNightAndBaselinePair(
    lateNight: LateNightSummary,
    baseline: PersonalBaseline
) {
    val bedtimeCompact = formatHourCompactLabel(lateNight.bedtimeHour).uppercase(Locale.getDefault())
    val statusBadge = baseline.status.label
    val required = baseline.requiredDays.coerceAtLeast(1)
    val observed = baseline.observationDays.coerceIn(0, required)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
    ) {
        // Left (5f): Late-Night Pattern in Coral Container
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
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MindScrollBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(MindScrollCoral)
                        )
                    }
                    Text(
                        text = "$bedtimeCompact+",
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
                        text = "Late-night pattern",
                        style = MaterialTheme.typography.labelLarge,
                        color = MindScrollOnCoralContainer
                    )
                    Text(
                        text = if (lateNight.hasData) {
                            "${lateNight.sessionCount} session(s) overlapped"
                        } else {
                            "No overlap tonight"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollOnCoralContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // Right (7f): Personal Baseline 3-Day Calibration Stepper
        Surface(
            modifier = Modifier
                .weight(7f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(MindScrollRadii.xl),
            color = MindScrollSurfaceElevated,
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
                    Surface(
                        shape = RoundedCornerShape(MindScrollRadii.pill),
                        color = if (baseline.status == BaselineStatus.COLLECTING) {
                            MindScrollAmberContainer
                        } else {
                            MindScrollLimeContainer
                        }
                    ) {
                        Text(
                            text = statusBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (baseline.status == BaselineStatus.COLLECTING) {
                                MindScrollOnAmberContainer
                            } else {
                                MindScrollOnLimeContainer
                            },
                            modifier = Modifier.padding(
                                horizontal = MindScrollSpacing.md,
                                vertical = MindScrollSpacing.xxs
                            )
                        )
                    }

                    MindyMascot(
                        expression = if (baseline.status == BaselineStatus.READY) {
                            MindyExpression.PROUD
                        } else {
                            MindyExpression.CURIOUS
                        },
                        size = 34.dp
                    )
                }

                Spacer(Modifier.height(MindScrollSpacing.sm))

                Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
                    Text(
                        text = "Personal baseline",
                        style = MaterialTheme.typography.titleMedium,
                        color = MindScrollTextPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
                    ) {
                        repeat(required) { step ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(MindScrollRadii.pill))
                                    .background(if (step < observed) MindScrollLime else MindScrollBorder)
                            )
                        }
                    }
                    val detailLine = if (baseline.totalSessionsObserved > 0) {
                        "$observed / $required days · ${baseline.totalSessionsObserved} sessions (${TimeFormat.formatDuration(baseline.typicalDailyDurationMs)}/day)"
                    } else {
                        "$observed / $required days observed from closed sessions."
                    }
                    Text(
                        text = detailLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollTextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun MindlessScoreMeterCard(
    mss: MssResult,
    scoreExpression: MindyExpression
) {
    val (badgeBg, badgeFg) = when (mss.band) {
        MssBand.CALM -> MindScrollLimeContainer to MindScrollOnLimeContainer
        MssBand.MODERATE -> MindScrollAmberContainer to MindScrollOnAmberContainer
        MssBand.HIGH -> MindScrollCoralContainer to MindScrollOnCoralContainer
        MssBand.UNAVAILABLE -> MindScrollSurfaceElevated to MindScrollTextSecondary
    }
    val badgeText = if (mss.score != null) {
        val estSuffix = if (mss.isEstimate) " · Est." else ""
        "${mss.score} · ${mss.band.label}$estSuffix"
    } else {
        "No data today"
    }
    val slrFactors = remember(mss.factors) {
        listOf("S", "L", "R").mapNotNull { code -> mss.factors.find { it.code == code } }
    }
    val disabledFactors = remember(mss.factors) {
        listOf("E", "N").mapNotNull { code -> mss.factors.find { it.code == code && !it.available } }
    }
    val factorColors = mapOf(
        "S" to MindScrollAmber,
        "L" to MindScrollCoral,
        "R" to MindScrollLime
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
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = MindScrollSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
            ) {
                Text(
                    text = "Mindless Scroll Score",
                    style = MaterialTheme.typography.titleLarge,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = "MSS = w1·S + w2·E + w3·L + w4·R + w5·N",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MindScrollTextSecondary
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MindyMascot(expression = scoreExpression, size = 34.dp)
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = badgeBg
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeFg,
                        modifier = Modifier.padding(
                            horizontal = MindScrollSpacing.md,
                            vertical = MindScrollSpacing.xxs
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.md))

        Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
            slrFactors.forEach { factor ->
                val pct = factor.normalizedValue?.let { (it * 100).toInt() }
                val isReady = factor.available && pct != null
                val barColor = factorColors[factor.code] ?: MindScrollAmber
                Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = buildAnnotatedString {
                                append("${factor.code} · ${factor.label} ")
                                withStyle(
                                    SpanStyle(
                                        fontFamily = FontFamily.Monospace,
                                        color = MindScrollTextSecondary
                                    )
                                ) {
                                    append("(w=${"%.2f".format(factor.weight)})")
                                }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MindScrollTextPrimary,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = MindScrollSpacing.xs),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isReady) "$pct%" else "Pending",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                            color = if (isReady) barColor else MindScrollTextSecondary
                        )
                    }
                    MindScrollProgressBar(
                        progress = if (isReady) (factor.normalizedValue ?: 0.0).toFloat() else 0f,
                        accentColor = barColor,
                        trackColor = MindScrollBackground,
                        height = 8.dp
                    )
                    if (!isReady) {
                        Text(
                            text = factor.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollTextSecondary
                        )
                    }
                }
            }
        }

        if (disabledFactors.isNotEmpty()) {
            Spacer(Modifier.height(MindScrollSpacing.md))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(MindScrollRadii.md),
                color = MindScrollBackground,
                border = BorderStroke(1.dp, MindScrollBorderSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MindScrollSpacing.md, vertical = MindScrollSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
                ) {
                    disabledFactors.forEach { factor ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${factor.code} · ${factor.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MindScrollTextSecondary,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = MindScrollSpacing.xs),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "w=0.00 · OFF",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = MindScrollTextSecondary
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.xs))
        Text(
            text = mss.disclaimer,
            style = MaterialTheme.typography.labelSmall,
            color = MindScrollTextSecondary
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicPillClusterSection(topics: TopicDistributionSummary) {
    val pillStyles = listOf(
        MindScrollCoralContainer to MindScrollOnCoralContainer,
        MindScrollAmberContainer to MindScrollOnAmberContainer,
        MindScrollLimeContainer to MindScrollOnLimeContainer
    )

    Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Topic distribution",
                style = MaterialTheme.typography.headlineSmall,
                color = MindScrollTextPrimary
            )
            Text(
                text = if (topics.available) "ON-DEVICE OCR · ${topics.totalSamples}" else "UNAVAILABLE",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = if (topics.available) MindScrollLime else MindScrollTextSecondary
            )
        }

        if (!topics.available) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(MindScrollRadii.xl),
                color = MindScrollSurface,
                border = BorderStroke(1.dp, MindScrollBorder)
            ) {
                Text(
                    text = "No accessible captions, hashtags, or OCR snippets captured today. Feeds without readable metadata remain unavailable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary,
                    modifier = Modifier.padding(MindScrollSpacing.lg)
                )
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                topics.slices.forEachIndexed { idx, slice ->
                    val pct = (slice.share * 100).toInt()
                    val isUnknown = slice.topic == "Unknown"
                    val (bg, fg) = if (isUnknown) {
                        MindScrollSurface to MindScrollTextSecondary
                    } else {
                        pillStyles[idx % pillStyles.size]
                    }
                    Surface(
                        shape = RoundedCornerShape(MindScrollRadii.pill),
                        color = bg,
                        border = if (isUnknown) BorderStroke(1.dp, MindScrollBorder) else null
                    ) {
                        val confNote = if (isUnknown) "" else " · ${(slice.averageConfidence * 100).toInt()}%"
                        Text(
                            text = "${slice.topic} · $pct%$confNote",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isUnknown) FontWeight.SemiBold else FontWeight.Bold,
                            color = fg,
                            modifier = Modifier.padding(
                                horizontal = MindScrollSpacing.lg,
                                vertical = MindScrollSpacing.xs
                            )
                        )
                    }
                }
            }
            Text(
                text = "${topics.sentimentNote} ${topics.limitationNote}",
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )
        }
    }
}

@Composable
private fun SessionTimelineRow(
    session: SessionOverview,
    bedtimeHour: Int,
    isLast: Boolean,
    onClick: () -> Unit
) {
    val startHour = remember(session.startTime) {
        Instant.ofEpochMilli(session.startTime).atZone(ZoneId.systemDefault()).hour
    }
    val isLateNight = startHour >= bedtimeHour || startHour < 6
    val dotColor = when {
        isLateNight -> MindScrollCoral
        session.correlatedReelCount > 0 -> MindScrollAmber
        else -> MindScrollLime
    }
    val (pillBg, pillFg) = if (isLateNight || session.correlatedReelCount >= 10) {
        MindScrollCoralContainer to MindScrollOnCoralContainer
    } else {
        MindScrollAmberContainer to MindScrollOnAmberContainer
    }
    val subtitle = buildString {
        append(TimeFormat.formatDateTime(session.startTime))
        if (session.correlatedReelCount > 0) append(" · ${session.correlatedReelCount} reels")
        if (isLateNight) append(" · Late-night")
    }
    val interactionSource = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotion()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .mindScrollPressScale(interactionSource, reducedMotion = reducedMotion)
            .clip(RoundedCornerShape(MindScrollRadii.md))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(vertical = MindScrollSpacing.xxs),
        verticalAlignment = Alignment.Top
    ) {
        // Timeline vertical rail & dot
        Box(
            modifier = Modifier
                .width(24.dp)
                .fillMaxHeight(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(MindScrollBorder)
                )
            }
            Box(
                modifier = Modifier
                    .offset(y = 6.dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(dotColor)
                    .border(3.dp, MindScrollBackground, CircleShape)
            )
        }

        Spacer(Modifier.width(MindScrollSpacing.xs))

        Row(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 0.dp else MindScrollSpacing.md),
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
                    text = session.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MindScrollTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = RoundedCornerShape(MindScrollRadii.pill),
                color = pillBg
            ) {
                Text(
                    text = TimeFormat.formatDuration(session.durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = pillFg,
                    modifier = Modifier.padding(
                        horizontal = MindScrollSpacing.md,
                        vertical = MindScrollSpacing.xxs
                    )
                )
            }
        }
    }
}

@Composable
private fun MultiDayTrendsSection(
    title: String,
    points: List<DailyTrendPoint>,
    historicalDayCount: Int
) {
    val totalDurationMs = points.sumOf { it.durationMs }
    val totalReels = points.sumOf { it.reelCount }
    val totalSessions = points.sumOf { it.sessionCount }
    val totalLateNightMs = points.sumOf { it.lateNightDurationMs }
    val hasAny = totalDurationMs > 0L || totalReels > 0 || totalSessions > 0
    val reducedMotion = rememberReducedMotion()

    Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)) {
        MindScrollCard(elevated = true, shape = RoundedCornerShape(MindScrollRadii.xl)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MindScrollTextPrimary
            )
            Spacer(Modifier.height(MindScrollSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                TrendsStatBox(
                    label = "Total time",
                    value = TimeFormat.formatDuration(totalDurationMs),
                    accent = MindScrollAmber,
                    modifier = Modifier.weight(1f)
                )
                TrendsStatBox(
                    label = "Reels",
                    value = totalReels.toString(),
                    accent = MindScrollLime,
                    modifier = Modifier.weight(1f)
                )
                TrendsStatBox(
                    label = "Sessions",
                    value = totalSessions.toString(),
                    accent = MindScrollCoral,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(MindScrollSpacing.xs))
            Text(
                text = if (totalLateNightMs > 0L) {
                    "Late-night rolled-up total: ${TimeFormat.formatDuration(totalLateNightMs)}"
                } else if (historicalDayCount == 0) {
                    "Day 1 active — prior days roll up automatically after 24 hours."
                } else {
                    "Combines $historicalDayCount rolled-up day(s) with today's live usage."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MindScrollTextSecondary
            )
        }

        if (!hasAny) {
            MindScrollStateCard(
                title = "No multi-day history yet",
                message = "Keep tracking enabled across days; MindScroll rolls up counts and durations into daily_summary automatically.",
                kind = MindScrollStateKind.EMPTY,
                expression = MindyExpression.CURIOUS
            )
        } else {
            val chartPoints = points.takeLast(14)
            val maxMs = chartPoints.maxOfOrNull { it.durationMs }?.coerceAtLeast(1L) ?: 1L
            val zone = ZoneId.systemDefault()
            MindScrollCard(shape = RoundedCornerShape(MindScrollRadii.xl)) {
                Text(
                    text = if (points.size <= 7) "Daily bars (Last 7 days)" else "Daily bars (Last 14 days)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MindScrollTextPrimary
                )
                Spacer(Modifier.height(MindScrollSpacing.sm))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs),
                    verticalAlignment = Alignment.Bottom
                ) {
                    chartPoints.forEachIndexed { idx, point ->
                        val isToday = idx == chartPoints.lastIndex
                        val target = (point.durationMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                        val animated by animateFloatAsState(
                            targetValue = target,
                            animationSpec = tween(
                                durationMillis = if (reducedMotion) 0 else MindScrollDurations.CHART_DRAW_MS,
                                easing = FastOutSlowInEasing
                            ),
                            label = "multiDayArchBar$idx"
                        )
                        val heightDp = if (point.durationMs > 0L) (14f + animated * 54f).dp else 8.dp
                        val label = Instant.ofEpochMilli(point.dayStartMs)
                            .atZone(zone)
                            .toLocalDate()
                            .dayOfWeek
                            .getDisplayName(TextStyle.NARROW, Locale.getDefault())
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(heightDp)
                                    .clip(
                                        RoundedCornerShape(
                                            topStart = MindScrollRadii.pill,
                                            topEnd = MindScrollRadii.pill
                                        )
                                    )
                                    .background(
                                        when {
                                            isToday && point.durationMs > 0L -> MindScrollAmber
                                            point.durationMs > 0L -> MindScrollLime.copy(alpha = 0.8f)
                                            else -> MindScrollSurfaceHighest
                                        }
                                    )
                            )
                            Spacer(Modifier.height(MindScrollSpacing.xxs))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = if (isToday) MindScrollAmber else MindScrollTextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportEntryCard(
    busyKind: String?,
    statusMessage: String?,
    isError: Boolean,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onOpenLogs: () -> Unit
) {
    val isBusy = busyKind != null
    MindScrollCard(shape = RoundedCornerShape(MindScrollRadii.xl)) {
        Text(
            text = "Data export",
            style = MaterialTheme.typography.titleMedium,
            color = MindScrollTextPrimary
        )
        Text(
            text = "Export all collected Room tables and diagnostics locally via Android share.",
            style = MaterialTheme.typography.bodySmall,
            color = MindScrollTextSecondary
        )
        Spacer(Modifier.height(MindScrollSpacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
        ) {
            MindScrollPrimaryButton(
                text = "Export JSON",
                onClick = onExportJson,
                enabled = !isBusy,
                loading = busyKind == "json",
                modifier = Modifier.weight(1f)
            )
            MindScrollSecondaryButton(
                text = if (busyKind == "csv") "Exporting..." else "Export CSV",
                onClick = onExportCsv,
                enabled = !isBusy,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(MindScrollSpacing.xs))
        MindScrollSecondaryButton(
            text = "Open Export & Data Tools",
            onClick = onOpenLogs,
            modifier = Modifier.fillMaxWidth()
        )
        if (statusMessage != null) {
            Spacer(Modifier.height(MindScrollSpacing.xs))
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MindScrollCoral else MindScrollLime
            )
        }
    }
}

@Composable
private fun TrendsStatBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.md),
        color = MindScrollBackground,
        border = BorderStroke(1.dp, MindScrollBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(MindScrollSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )
        }
    }
}

private fun appMonogram(displayName: String): String {
    val words = displayName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        words.size >= 2 -> "${words[0].first()}${words[1].first()}".uppercase(Locale.getDefault())
        words.size == 1 && words[0].length >= 2 -> words[0].take(2).uppercase(Locale.getDefault())
        words.size == 1 -> words[0].uppercase(Locale.getDefault())
        else -> "AP"
    }
}

private fun computeThreeHourBuckets(
    dayStartMs: Long,
    sessions: List<SessionOverview>
): List<Long> {
    val buckets = LongArray(8)
    val zone = ZoneId.systemDefault()
    sessions.forEach { session ->
        if (session.startTime >= dayStartMs) {
            val hour = Instant.ofEpochMilli(session.startTime).atZone(zone).hour
            val bucketIdx = (hour / 3).coerceIn(0, 7)
            buckets[bucketIdx] += session.durationMs.coerceAtLeast(0L)
        }
    }
    return buckets.toList()
}

private fun computeDelta(currentMs: Long, previousMs: Long): Pair<String, Color>? {
    if (currentMs <= 0L || previousMs <= 0L) return null
    val pct = (((currentMs - previousMs).toDouble() / previousMs.toDouble()) * 100.0).toInt()
    return when {
        pct < 0 -> "$pct%" to MindScrollLime
        pct > 0 -> "+$pct%" to MindScrollCoral
        else -> "0%" to MindScrollTextSecondary
    }
}

private fun dayShort(epochMs: Long, zone: ZoneId): String =
    Instant.ofEpochMilli(epochMs)
        .atZone(zone)
        .toLocalDate()
        .dayOfWeek
        .getDisplayName(TextStyle.SHORT, Locale.getDefault())
        .uppercase(Locale.getDefault())

private fun formatHourCompactLabel(hour24: Int): String {
    val h = hour24.coerceIn(0, 23)
    return when {
        h == 0 -> "12 AM"
        h < 12 -> "$h AM"
        h == 12 -> "12 PM"
        else -> "${h - 12} PM"
    }
}
