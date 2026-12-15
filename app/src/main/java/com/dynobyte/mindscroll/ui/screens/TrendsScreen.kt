package com.dynobyte.mindscroll.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.data.AppUsageSummary
import com.dynobyte.mindscroll.data.DailyTrendPoint
import com.dynobyte.mindscroll.data.LateNightSummary
import com.dynobyte.mindscroll.data.SessionOverview
import com.dynobyte.mindscroll.data.TodayDashboardSnapshot
import com.dynobyte.mindscroll.data.isEpochInSleepWindow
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
import com.dynobyte.mindscroll.ui.designsystem.MindScrollExpandableSection
import com.dynobyte.mindscroll.ui.designsystem.MindScrollPrimaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollProgressBar
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveArtboards
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveAsset
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSecondaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSegmentedPill
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSprings
import com.dynobyte.mindscroll.ui.designsystem.MindScrollStateCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollStateKind
import com.dynobyte.mindscroll.ui.designsystem.MindyCoreView
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.designsystem.MindyMascot
import com.dynobyte.mindscroll.ui.designsystem.MindyReactions
import com.dynobyte.mindscroll.ui.designsystem.UiSparkBurstFallback
import com.dynobyte.mindscroll.ui.designsystem.formatScheduleCompact
import com.dynobyte.mindscroll.ui.designsystem.mindScrollPressScale
import com.dynobyte.mindscroll.ui.designsystem.mindScrollStaggerEnter
import com.dynobyte.mindscroll.ui.designsystem.personaCodeFor
import com.dynobyte.mindscroll.ui.designsystem.pickMascotExpressionForState
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import kotlinx.coroutines.delay
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollCoralLip
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceHighest
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.TimeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class TrendsWindow(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

private val ThreeHourLabels = listOf(
    "12a–3a",
    "3a–6a",
    "6a–9a",
    "9a–12p",
    "12p–3p",
    "3p–6p",
    "6p–9p",
    "9p–12a"
)

@Composable
fun TrendsScreen(
    viewModel: MindScrollViewModel,
    onOpenSessionDetail: (Long) -> Unit,
    onOpenLogsExportDiagnostics: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()

    val dashboard by viewModel.todayDashboard.collectAsStateWithLifecycle()
    val lateNight by viewModel.lateNightSummary.collectAsStateWithLifecycle()
    val sessions by viewModel.recentSessionOverviews.collectAsStateWithLifecycle()
    val multiDayTrends by viewModel.multiDayTrends.collectAsStateWithLifecycle()
    val personalBaseline by viewModel.personalBaseline.collectAsStateWithLifecycle()
    val mindlessScore by viewModel.mindlessScore.collectAsStateWithLifecycle()
    val topicDistribution by viewModel.topicDistribution.collectAsStateWithLifecycle()
    val dailyTargetMinutes by viewModel.dailyUsageTargetMinutes.collectAsStateWithLifecycle()
    val readiness by viewModel.captureReadiness.collectAsStateWithLifecycle()
    val personality by viewModel.reminderPersonality.collectAsStateWithLifecycle()
    val humorEnabled by viewModel.humorEnabled.collectAsStateWithLifecycle()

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
            vertical = MindScrollSpacing.md
        ),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)
    ) {
        // 1. Compact Header + Sliding Segmented Pill
        item {
            TrendsWindowHeader(
                selectedWindow = selectedWindow,
                onSelectWindow = { selectedWindow = it },
                modifier = Modifier.mindScrollStaggerEnter(0, reducedMotion)
            )
        }

        // 2. Scrubbable & Expandable Trend Curve + Mindy Live Reaction
        item {
            TrendsCurveHeroCard(
                selectedWindow = selectedWindow,
                dashboard = dashboard,
                sessions = sessions,
                last7Days = multiDayTrends.last7Days,
                last30Days = multiDayTrends.last30Days,
                historicalDayCount = multiDayTrends.historicalDayCount,
                dailyTargetMinutes = dailyTargetMinutes,
                lateNight = lateNight,
                mss = mindlessScore,
                dailyExpression = scoreExpression,
                personality = personality,
                humorEnabled = humorEnabled,
                modifier = Modifier.mindScrollStaggerEnter(1, reducedMotion)
            )
        }

        when (selectedWindow) {
            TrendsWindow.DAILY -> {
                // 3. App Proportion Ranked Visual Bars (expandable if > 3 apps)
                item {
                    AppProportionBreakdownCard(
                        dashboard = dashboard,
                        breakdowns = dashboard.appBreakdowns,
                        modifier = Modifier.mindScrollStaggerEnter(2, reducedMotion)
                    )
                }

                // 4. Rhythm Pair: 3D Coral Late-Night + 3-Day Baseline Stepper
                item {
                    TrendsRhythmPair(
                        lateNight = lateNight,
                        baseline = personalBaseline,
                        modifier = Modifier.mindScrollStaggerEnter(3, reducedMotion)
                    )
                }

                // 5. Expandable MSS Breakdown (S/L/R visual bars + E/N details)
                item {
                    MindlessScoreMeterCard(
                        mss = mindlessScore,
                        scoreExpression = scoreExpression,
                        modifier = Modifier.mindScrollStaggerEnter(4, reducedMotion)
                    )
                }

                // 6. Expandable Topic Pill Cluster
                item {
                    TopicPillClusterSection(
                        topics = topicDistribution,
                        modifier = Modifier.mindScrollStaggerEnter(5, reducedMotion)
                    )
                }

                // 7. Compact Horizontal Sessions by 3-Hour Timestamp Windows
                item {
                    SessionsByTimeHorizontalSection(
                        sessions = sessions,
                        bedtimeMinutes = lateNight.bedtimeMinutes,
                        wakeupMinutes = lateNight.wakeupMinutes,
                        onOpenSession = onOpenSessionDetail,
                        modifier = Modifier.mindScrollStaggerEnter(6, reducedMotion)
                    )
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
                    TrendsRhythmPair(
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

        // 8. Export JSON / CSV / Diagnostics Tools (preserved on Trends)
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
private fun TrendsWindowHeader(
    selectedWindow: TrendsWindow,
    onSelectWindow: (TrendsWindow) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
    ) {
        Text(
            text = "Trends",
            style = MaterialTheme.typography.headlineLarge,
            color = MindScrollTextPrimary
        )
        MindScrollSegmentedPill(
            options = TrendsWindow.entries.map { it.label },
            selectedIndex = TrendsWindow.entries.indexOf(selectedWindow),
            onSelect = { idx -> onSelectWindow(TrendsWindow.entries[idx]) }
        )
    }
}

private data class TrendHeroModel(
    val eyebrow: String,
    val purposeSubtitle: String,
    val totalLabel: String,
    val badgeText: String?,
    val badgeColor: Color,
    val points: List<Float>,
    val scrubLabels: List<String>,
    val axisLabels: List<String>,
    val maxScaleLabel: String?,
    val goalRatio: Float?,
    val peakIndex: Int,
    val commentary: String,
    val expression: MindyExpression
)

@Composable
private fun TrendsCurveHeroCard(
    selectedWindow: TrendsWindow,
    dashboard: TodayDashboardSnapshot,
    sessions: List<SessionOverview>,
    last7Days: List<DailyTrendPoint>,
    last30Days: List<DailyTrendPoint>,
    historicalDayCount: Int,
    dailyTargetMinutes: Int,
    lateNight: LateNightSummary,
    mss: MssResult,
    dailyExpression: MindyExpression,
    personality: String,
    humorEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val zone = ZoneId.systemDefault()
    val targetMs = dailyTargetMinutes.coerceAtLeast(15) * 60_000L
    val model = remember(
        selectedWindow,
        dashboard,
        sessions,
        last7Days,
        last30Days,
        historicalDayCount,
        targetMs,
        lateNight,
        mss,
        dailyExpression,
        personality,
        humorEnabled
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
                val peakDuration = if (peakIdx >= 0) TimeFormat.formatDuration(maxBucket) else null
                val commentary = when {
                    maxBucket > 0L && lateNight.hasData ->
                        "${TimeFormat.formatDuration(lateNight.durationMs)} in sleep window · Biggest pull ${ThreeHourLabels[peakIdx]} ($peakDuration)."
                    maxBucket > 0L ->
                        "Biggest pull was ${ThreeHourLabels[peakIdx]} ($peakDuration) — drag curve to inspect each 3h block."
                    dashboard.effectiveTotalDurationMs > 0L ->
                        "${TimeFormat.formatDuration(dashboard.effectiveTotalDurationMs)} live screen time today; 3-hour blocks appear as sessions close."
                    else ->
                        "No scroll blocks yet today — open a tracked app to map your peak hours."
                }
                TrendHeroModel(
                    eyebrow = "TODAY'S SCROLL TIMELINE",
                    purposeSubtitle = "Spot which 3-hour window pulls you in most today",
                    totalLabel = TimeFormat.formatDuration(dashboard.effectiveTotalDurationMs),
                    badgeText = deltaTuple?.first ?: "${dashboard.reelCount} reels",
                    badgeColor = deltaTuple?.second ?: MindScrollAmber,
                    points = buckets.map { it.toFloat() },
                    scrubLabels = ThreeHourLabels,
                    axisLabels = listOf(
                        "12a",
                        if (peakIdx >= 0) "${ThreeHourLabels[peakIdx]} peak" else "Midday",
                        "9p–12a"
                    ),
                    maxScaleLabel = if (maxBucket > 0L) TimeFormat.formatDuration(maxBucket) else null,
                    goalRatio = null,
                    peakIndex = peakIdx,
                    commentary = commentary,
                    expression = dailyExpression
                )
            }

            TrendsWindow.WEEKLY -> {
                val totalMs = last7Days.sumOf { it.durationMs }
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
                    "${dayShort(last7Days[peakIdx].dayStartMs, zone)} (${TimeFormat.formatDuration(maxDay)})"
                } else {
                    "7 DAYS"
                }
                val scrubLabels = if (last7Days.isEmpty()) {
                    List(7) { "Day ${it + 1}" }
                } else {
                    last7Days.map { dayShort(it.dayStartMs, zone) }
                }
                val commentary = when {
                    totalMs == 0L -> "7-day curve fills as daily rollups build."
                    peakIdx >= 0 -> MindyReactions.trendsPeakLine(
                        personality = personality,
                        humorEnabled = humorEnabled,
                        peakLabel = dayShort(last7Days[peakIdx].dayStartMs, zone),
                        peakMinutes = ((maxDay + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
                    )
                    else -> "Combined $historicalDayCount rolled-up day(s) with today."
                }
                val weeklyMood = when {
                    totalMs == 0L -> MindyExpression.CURIOUS
                    deltaTuple != null && deltaTuple.first.startsWith("-") -> MindyExpression.EXCITED
                    deltaTuple != null && deltaTuple.first.startsWith("+") -> MindyExpression.SAD
                    mss.band == MssBand.CALM -> MindyExpression.HAPPY
                    mss.band == MssBand.HIGH -> MindyExpression.VERY_SAD
                    else -> MindyExpression.CURIOUS
                }
                val goalRatio = if (maxDay > 0L) (targetMs.toFloat() / maxDay.toFloat()).takeIf { it in 0.05f..0.95f } else null
                TrendHeroModel(
                    eyebrow = "7-DAY HABIT TREND",
                    purposeSubtitle = "Compare daily scroll time against your ${TimeFormat.formatDuration(targetMs)} goal",
                    totalLabel = TimeFormat.formatDuration(totalMs),
                    badgeText = deltaTuple?.first ?: "${historicalDayCount + 1}d",
                    badgeColor = deltaTuple?.second ?: MindScrollLime,
                    points = if (last7Days.isEmpty()) List(7) { 0f } else last7Days.map { it.durationMs.toFloat() },
                    scrubLabels = scrubLabels,
                    axisLabels = listOf(startLabel, peakLabel, endLabel),
                    maxScaleLabel = if (maxDay > 0L) TimeFormat.formatDuration(maxDay) else null,
                    goalRatio = goalRatio,
                    peakIndex = peakIdx,
                    commentary = commentary,
                    expression = weeklyMood
                )
            }

            TrendsWindow.MONTHLY -> {
                val totalMs = last30Days.sumOf { it.durationMs }
                val activeDays = last30Days.count { it.durationMs > 0L }
                val maxDay = last30Days.maxOfOrNull { it.durationMs } ?: 0L
                val peakIdx = if (maxDay > 0L) last30Days.indexOfFirst { it.durationMs == maxDay } else -1
                val scrubLabels = if (last30Days.isEmpty()) {
                    List(14) { "D${it + 1}" }
                } else {
                    last30Days.map { dayShort(it.dayStartMs, zone) }
                }
                val commentary = when {
                    totalMs == 0L -> "30-day archive ready — keep tracking enabled across days."
                    peakIdx >= 0 -> MindyReactions.trendsPeakLine(
                        personality = personality,
                        humorEnabled = humorEnabled,
                        peakLabel = dayShort(last30Days[peakIdx].dayStartMs, zone),
                        peakMinutes = ((maxDay + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
                    )
                    else -> "$activeDays active day(s) across the last 30 days."
                }
                val monthlyMood = when {
                    totalMs == 0L -> MindyExpression.CURIOUS
                    mss.band == MssBand.CALM -> MindyExpression.HAPPY
                    mss.band == MssBand.HIGH -> MindyExpression.SAD
                    else -> MindyExpression.CURIOUS
                }
                val goalRatio = if (maxDay > 0L) (targetMs.toFloat() / maxDay.toFloat()).takeIf { it in 0.05f..0.95f } else null
                TrendHeroModel(
                    eyebrow = "30-DAY CONSISTENCY",
                    purposeSubtitle = "Track long-term scroll volume across the past month",
                    totalLabel = TimeFormat.formatDuration(totalMs),
                    badgeText = "$activeDays active",
                    badgeColor = MindScrollLime,
                    points = if (last30Days.isEmpty()) List(14) { 0f } else last30Days.map { it.durationMs.toFloat() },
                    scrubLabels = scrubLabels,
                    axisLabels = listOf(
                        "30D AGO",
                        if (peakIdx >= 0) "PEAK ${TimeFormat.formatDuration(maxDay)}" else "PEAK",
                        "TODAY"
                    ),
                    maxScaleLabel = if (maxDay > 0L) TimeFormat.formatDuration(maxDay) else null,
                    goalRatio = goalRatio,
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
            durationMillis = if (reducedMotion) 0 else MindScrollDurations.TREND_CURVE_DRAW_MS,
            delayMillis = if (reducedMotion) 0 else 80,
            easing = MindScrollEasings.ChartDraw
        ),
        label = "trendsCurveDraw"
    )

    var chartExpanded by remember { mutableStateOf(false) }
    var scrubIndex by remember(selectedWindow) { mutableStateOf<Int?>(null) }
    var pokeTick by remember { mutableIntStateOf(0) }
    var showGraphInfoDialog by remember { mutableStateOf(false) }

    val canvasHeight by animateDpAsState(
        targetValue = if (chartExpanded) MindScrollSpacing.chartExpandedHeight else MindScrollSpacing.chartCompactHeight,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else MindScrollDurations.STANDARD_MS),
        label = "chartExpandHeight"
    )

    val activeScrubLabel = scrubIndex?.let { idx ->
        val label = model.scrubLabels.getOrNull(idx)
        val ms = model.points.getOrNull(idx)?.toLong() ?: 0L
        if (label != null) "$label · ${TimeFormat.formatDuration(ms)}" else null
    }

    val bubbleText = remember(scrubIndex, activeScrubLabel, pokeTick, model.commentary, personality, humorEnabled, model.expression) {
        when {
            activeScrubLabel != null -> "Inspecting $activeScrubLabel"
            pokeTick > 0 -> MindyReactions.pokeCaption(
                personality = personality,
                humorEnabled = humorEnabled,
                expression = model.expression,
                tapCount = pokeTick
            )
            else -> model.commentary
        }
    }

    MindScrollCard(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.xxl),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    Text(
                        text = model.eyebrow,
                        style = MaterialTheme.typography.labelSmall,
                        color = MindScrollCoral
                    )
                    Surface(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { showGraphInfoDialog = true },
                        shape = CircleShape,
                        color = MindScrollSurfaceElevated
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = "How this graph is calculated",
                                tint = MindScrollTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                Text(
                    text = model.purposeSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    Text(
                        text = model.totalLabel,
                        style = MaterialTheme.typography.displayMedium,
                        color = MindScrollTextPrimary
                    )
                    if (model.badgeText != null) {
                        Surface(
                            shape = RoundedCornerShape(MindScrollRadii.pill),
                            color = model.badgeColor.copy(alpha = 0.16f),
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            Text(
                                text = model.badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = model.badgeColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }

            MindyMascot(
                expression = model.expression,
                size = 68.dp,
                ambientFloat = true,
                interactive = true,
                reactionTick = pokeTick,
                onTap = { pokeTick++ }
            )
        }

        Spacer(Modifier.height(MindScrollSpacing.sm))

        // Interactive scrubbable & expandable curve box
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
                val peakValue = model.points.getOrNull(model.peakIndex) ?: 0f
                val isScrubNearPeak = scrubIndex != null && model.peakIndex >= 0 && peakValue > 0f &&
                    kotlin.math.abs(scrubIndex!! - model.peakIndex) <= 1

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (activeScrubLabel != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MindyCoreView(
                                mood = if (isScrubNearPeak) 78f else 22f,
                                size = 24.dp,
                                persona = personaCodeFor(personality),
                                tapTick = scrubIndex ?: 0,
                                useAvatarFrame = false
                            )
                            Text(
                                text = activeScrubLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isScrubNearPeak) MindScrollCoral else MindScrollAmber
                            )
                        }
                    } else {
                        Text(
                            text = "Drag curve to inspect",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MindScrollTextSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (scrubIndex != null) {
                            Surface(
                                shape = RoundedCornerShape(MindScrollRadii.pill),
                                color = MindScrollSurfaceElevated,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(MindScrollRadii.pill))
                                    .clickable(role = Role.Button) { scrubIndex = null }
                            ) {
                                Text(
                                    text = "Clear",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MindScrollTextSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(MindScrollRadii.pill),
                            color = MindScrollSurfaceElevated,
                            modifier = Modifier
                                .clip(RoundedCornerShape(MindScrollRadii.pill))
                                .clickable(role = Role.Button) { chartExpanded = !chartExpanded }
                        ) {
                            Text(
                                text = if (chartExpanded) "Compact" else "Expand",
                                style = MaterialTheme.typography.labelSmall,
                                color = MindScrollAmber,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                if (model.maxScaleLabel != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Peak scale: ${model.maxScaleLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollTextSecondary
                        )
                        if (model.goalRatio != null) {
                            Text(
                                text = "Dashed line = daily goal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MindScrollLime
                            )
                        }
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(canvasHeight)
                ) {
                    InteractiveTrendCanvas(
                        values = model.points,
                        peakIndex = model.peakIndex,
                        scrubIndex = scrubIndex,
                        goalRatio = model.goalRatio,
                        revealProgress = drawProgress,
                        onScrubIndex = { scrubIndex = it },
                        modifier = Modifier.fillMaxSize()
                    )

                    val peakPtVal = model.points.getOrNull(model.peakIndex) ?: 0f
                    val maxChartVal = model.points.maxOrNull() ?: 0f
                    if (drawProgress >= 0.88f && model.peakIndex in model.points.indices && maxChartVal > 0f && peakPtVal > 0f) {
                        val fracX = if (model.points.size > 1) model.peakIndex.toFloat() / (model.points.size - 1).toFloat() else 0.5f
                        val padPx = with(androidx.compose.ui.platform.LocalDensity.current) { 8.dp.toPx() }
                        val usableW = (constraints.maxWidth.toFloat() - padPx * 2f).coerceAtLeast(1f)
                        val sparkSizePx = with(androidx.compose.ui.platform.LocalDensity.current) { 22.dp.toPx() }
                        val xPx = (padPx + usableW * fracX - sparkSizePx / 2f).roundToInt()
                        Box(
                            modifier = Modifier
                                .offset { IntOffset(xPx, 0) }
                        ) {
                            MindScrollRiveAsset(
                                rawResName = "mindy_ui",
                                artboardName = MindScrollRiveArtboards.UI_SPARK_BURST,
                                viewModelName = "UiIconsVM",
                                playing = !reducedMotion,
                                replayKey = model.peakIndex + selectedWindow.ordinal * 100,
                                modifier = Modifier.size(22.dp),
                                bindContent = { vmi ->
                                    LaunchedEffect(vmi, selectedWindow) {
                                        vmi.setBoolean("reducedMotion", reducedMotion)
                                        vmi.fireTrigger("burst")
                                    }
                                },
                                fallbackContent = {
                                    UiSparkBurstFallback(
                                        burstKey = selectedWindow.ordinal,
                                        size = 20.dp
                                    )
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = model.axisLabels[0],
                        style = MaterialTheme.typography.labelSmall,
                        color = MindScrollTextSecondary
                    )
                    Text(
                        text = model.axisLabels[1],
                        style = MaterialTheme.typography.labelSmall,
                        color = if (model.peakIndex >= 0) MindScrollCoral else MindScrollTextSecondary
                    )
                    Text(
                        text = model.axisLabels[2],
                        style = MaterialTheme.typography.labelSmall,
                        color = if (model.points.any { it > 0f }) MindScrollLime else MindScrollTextSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.sm))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(MindScrollRadii.md),
            color = MindScrollSurfaceElevated,
            border = BorderStroke(1.dp, model.expression.accentColor().copy(alpha = 0.4f))
        ) {
            AnimatedContent(
                targetState = bubbleText,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        fadeIn(tween(160)) togetherWith fadeOut(tween(100))
                    }
                },
                label = "trendsMindyComment"
            ) { text ->
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MindScrollTextPrimary,
                    modifier = Modifier.padding(
                        horizontal = MindScrollSpacing.md,
                        vertical = MindScrollSpacing.sm
                    )
                )
            }
        }
    }

    if (showGraphInfoDialog) {
        TrendsGraphInfoDialog(
            selectedWindow = selectedWindow,
            dailyTargetMinutes = dailyTargetMinutes,
            onDismiss = { showGraphInfoDialog = false }
        )
    }
}

@Composable
private fun TrendsGraphInfoDialog(
    selectedWindow: TrendsWindow,
    dailyTargetMinutes: Int,
    onDismiss: () -> Unit
) {
    val targetText = TimeFormat.formatDuration(dailyTargetMinutes.coerceAtLeast(15) * 60_000L)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MindScrollSurfaceElevated,
        titleContentColor = MindScrollTextPrimary,
        textContentColor = MindScrollTextSecondary,
        title = {
            Text("How this graph works", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                Text(
                    text = when (selectedWindow) {
                        TrendsWindow.DAILY ->
                            "Today's timeline maps when you spend time in watched apps so you can spot your highest-pull hours."
                        TrendsWindow.WEEKLY ->
                            "The 7-day trend compares your daily watched-app total against your $targetText daily goal."
                        TrendsWindow.MONTHLY ->
                            "The 30-day trend tracks daily watched-app volume over the past month to show long-term consistency."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = "How it's calculated",
                    style = MaterialTheme.typography.titleSmall,
                    color = MindScrollAmber
                )
                Text(
                    text = "• Daily (3-hour blocks): Groups today's logged watched-app sessions into eight 3-hour windows (12a–3a through 9p–12a) by session start time and sums each block's duration.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "• Peak & markers: The coral dot highlights your highest-usage window/day; the lime dot marks the end of the range. Drag or tap anywhere along the curve to inspect exact durations.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "• Weekly & Monthly: Combines archived daily summaries with raw sessions and today's live foreground usage (taking the max of closed sessions and Android UsageStats so live time isn't missed).",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Got it", color = MindScrollAmber, style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

@Composable
private fun InteractiveTrendCanvas(
    values: List<Float>,
    peakIndex: Int,
    scrubIndex: Int?,
    goalRatio: Float?,
    revealProgress: Float,
    onScrubIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val canScrub = values.size >= 2 && values.any { it > 0f }
    val latestScrubIndex by rememberUpdatedState(scrubIndex)
    val latestOnScrubIndex by rememberUpdatedState(onScrubIndex)
    val reducedMotion = rememberReducedMotion()

    // Smooth morph across time window switches by interpolating previous normalized profile
    val maxCurrent = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    val targetNorms = remember(values, maxCurrent) {
        if (values.isEmpty()) emptyList() else values.map { (it / maxCurrent).coerceIn(0f, 1f) }
    }
    var prevNorms by remember { mutableStateOf(targetNorms) }
    val morphAnim = remember { Animatable(1f) }
    LaunchedEffect(values, reducedMotion) {
        if (!reducedMotion && prevNorms.isNotEmpty() && prevNorms != targetNorms) {
            morphAnim.snapTo(0f)
            morphAnim.animateTo(1f, tween(MindScrollDurations.STANDARD_MS, easing = MindScrollEasings.Standard))
        } else {
            morphAnim.snapTo(1f)
        }
        prevNorms = targetNorms
    }

    Canvas(
        modifier = modifier
            .pointerInput(values.size, canScrub) {
                if (!canScrub) return@pointerInput
                detectTapGestures { offset ->
                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                    val idx = ((offset.x / widthPx) * (values.size - 1))
                        .roundToInt()
                        .coerceIn(0, values.lastIndex)
                    latestOnScrubIndex(if (latestScrubIndex == idx) null else idx)
                }
            }
            .pointerInput(values.size, canScrub) {
                if (!canScrub) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val idx = ((offset.x / widthPx) * (values.size - 1))
                            .roundToInt()
                            .coerceIn(0, values.lastIndex)
                        latestOnScrubIndex(idx)
                    },
                    onHorizontalDrag = { change, _ ->
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        val idx = ((change.position.x / widthPx) * (values.size - 1))
                            .roundToInt()
                            .coerceIn(0, values.lastIndex)
                        latestOnScrubIndex(idx)
                    }
                )
            }
    ) {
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

        val padX = 8.dp.toPx()
        val topPad = 12.dp.toPx()
        val bottomPad = 10.dp.toPx()
        val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
        val usableH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

        val morphT = morphAnim.value.coerceIn(0f, 1f)

        if (goalRatio != null && goalRatio in 0.05f..0.95f) {
            val goalY = topPad + usableH * (1f - goalRatio)
            drawLine(
                color = MindScrollLime.copy(alpha = 0.5f),
                start = Offset(padX, goalY),
                end = Offset(size.width - padX, goalY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            )
        }
        val coords = values.mapIndexed { idx, value ->
            val x = padX + usableW * (idx.toFloat() / (values.size - 1).toFloat())
            val targetNorm = (value / maxVal).coerceIn(0f, 1f)
            val fromNorm = if (prevNorms.isNotEmpty()) {
                val frac = idx.toFloat() / (values.size - 1).coerceAtLeast(1).toFloat()
                val mappedIdx = (frac * (prevNorms.size - 1)).roundToInt().coerceIn(0, prevNorms.lastIndex)
                prevNorms[mappedIdx]
            } else {
                targetNorm
            }
            val norm = fromNorm + (targetNorm - fromNorm) * morphT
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
                        MindScrollAmber.copy(alpha = 0.36f),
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

            if (scrubIndex != null && scrubIndex in coords.indices) {
                val scrubPt = coords[scrubIndex]
                drawLine(
                    color = MindScrollAmber.copy(alpha = 0.55f),
                    start = Offset(scrubPt.x, topPad * 0.5f),
                    end = Offset(scrubPt.x, size.height),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(color = MindScrollAmber.copy(alpha = 0.28f), radius = 11.dp.toPx(), center = scrubPt)
                drawCircle(color = MindScrollAmber, radius = 5.5.dp.toPx(), center = scrubPt)
            }
        }
    }
}

@Composable
private fun AppProportionBreakdownCard(
    dashboard: TodayDashboardSnapshot,
    breakdowns: List<AppUsageSummary>,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val totalMs = breakdowns.sumOf { it.effectiveDurationMs }.coerceAtLeast(1L)
    val palette = listOf(
        Triple(MindScrollCoral, MindScrollCoralContainer, MindScrollOnCoralContainer),
        Triple(MindScrollAmber, MindScrollAmberContainer, MindScrollOnAmberContainer),
        Triple(MindScrollLime, MindScrollLimeContainer, MindScrollOnLimeContainer)
    )

    MindScrollExpandableSection(
        title = "Where time went",
        badge = if (breakdowns.isNotEmpty()) TimeFormat.formatDuration(dashboard.effectiveTotalDurationMs) else "0 apps",
        accentColor = MindScrollAmber,
        expanded = expanded,
        onToggle = { expanded = !expanded },
        modifier = modifier,
        summaryContent = {
            if (breakdowns.isEmpty()) {
                Text(
                    text = "No watched app activity recorded today yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
                    breakdowns.take(3).forEachIndexed { idx, app ->
                        TrendAppBarRow(
                            app = app,
                            totalMs = totalMs,
                            accent = palette[idx % palette.size].first,
                            badgeBg = palette[idx % palette.size].second,
                            badgeFg = palette[idx % palette.size].third
                        )
                    }
                }
            }
        }
    ) {
        if (breakdowns.size > 3) {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
                breakdowns.drop(3).forEachIndexed { idx, app ->
                    val style = palette[(idx + 3) % palette.size]
                    TrendAppBarRow(
                        app = app,
                        totalMs = totalMs,
                        accent = style.first,
                        badgeBg = style.second,
                        badgeFg = style.third
                    )
                }
            }
        } else {
            Text(
                text = "${breakdowns.size} tracked app(s) active since midnight.",
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )
        }
    }
}

@Composable
private fun TrendAppBarRow(
    app: AppUsageSummary,
    totalMs: Long,
    accent: Color,
    badgeBg: Color,
    badgeFg: Color
) {
    val share = (app.effectiveDurationMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    val sharePct = (share * 100f).roundToInt()
    val detail = buildString {
        append("${app.sessionCount}s")
        if (app.reelCount > 0) append(" · ${app.reelCount}r")
        else if (app.scrollCount > 0) append(" · ${app.scrollCount} sc")
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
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

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = app.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MindScrollTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = MindScrollTextSecondary
                    )
                    Text(
                        text = "${TimeFormat.formatDuration(app.effectiveDurationMs)} ($sharePct%)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                }
            }
            MindScrollProgressBar(
                progress = share,
                accentColor = accent,
                height = 7.dp
            )
        }
    }
}

@Composable
private fun TrendsRhythmPair(
    lateNight: LateNightSummary,
    baseline: PersonalBaseline,
    modifier: Modifier = Modifier
) {
    val bedtimeCompact = formatScheduleCompact(lateNight.bedtimeMinutes)
    val required = baseline.requiredDays.coerceAtLeast(1)
    val observed = baseline.observationDays.coerceIn(0, required)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
    ) {
        Surface(
            modifier = Modifier
                .weight(5f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(MindScrollRadii.xl),
            color = MindScrollCoralLip,
            border = BorderStroke(1.dp, MindScrollCoral.copy(alpha = 0.35f))
        ) {
            Box(modifier = Modifier.padding(bottom = 3.dp)) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(MindScrollRadii.xl),
                    color = MindScrollCoralContainer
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
                                text = "Late night",
                                style = MaterialTheme.typography.labelMedium,
                                color = MindScrollOnCoralContainer
                            )
                            Text(
                                text = ">$bedtimeCompact",
                                style = MaterialTheme.typography.labelSmall,
                                color = MindScrollOnCoralContainer.copy(alpha = 0.9f)
                            )
                        }
                        Spacer(Modifier.height(MindScrollSpacing.sm))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = TimeFormat.formatDuration(lateNight.durationMs),
                                style = MaterialTheme.typography.displaySmall,
                                color = MindScrollOnCoralContainer
                            )
                            Text(
                                text = if (lateNight.hasData) {
                                    "${lateNight.sessionCount} session(s)"
                                } else {
                                    "Evening clear"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MindScrollOnCoralContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }

        MindScrollCard(
            modifier = Modifier
                .weight(7f)
                .fillMaxHeight(),
            elevated = true,
            shape = RoundedCornerShape(MindScrollRadii.xl),
            contentPadding = PaddingValues(MindScrollSpacing.md)
        ) {
            Column(
                modifier = Modifier.fillMaxHeight(),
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
                            text = baseline.status.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (baseline.status == BaselineStatus.COLLECTING) {
                                MindScrollOnAmberContainer
                            } else {
                                MindScrollOnLimeContainer
                            },
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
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
                        style = MaterialTheme.typography.titleSmall,
                        color = MindScrollTextPrimary
                    )
                    val reducedMotion = rememberReducedMotion()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(required) { step ->
                            val filled = step < observed
                            val popScale = remember { Animatable(1f) }
                            LaunchedEffect(filled, reducedMotion) {
                                if (filled && !reducedMotion) {
                                    delay(step * 70L)
                                    popScale.snapTo(1.18f)
                                    popScale.animateTo(1f, MindScrollSprings.Pop)
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(8.dp)
                                    .graphicsLayer {
                                        scaleX = popScale.value
                                        scaleY = popScale.value
                                    }
                                    .clip(RoundedCornerShape(MindScrollRadii.pill))
                                    .background(if (filled) MindScrollLime else MindScrollBorder)
                            )
                        }
                        if (observed >= required) {
                            UiSparkBurstFallback(burstKey = observed, size = 16.dp)
                        }
                    }
                    Text(
                        text = if (baseline.totalSessionsObserved > 0) {
                            "$observed/$required d · ${TimeFormat.formatDuration(baseline.typicalDailyDurationMs)}/day"
                        } else {
                            "$observed/$required days observed"
                        },
                        style = MaterialTheme.typography.labelSmall,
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
    scoreExpression: MindyExpression,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val badgeColor = when (mss.band) {
        MssBand.CALM -> MindScrollLime
        MssBand.MODERATE -> MindScrollAmber
        MssBand.HIGH -> MindScrollCoral
        MssBand.UNAVAILABLE -> MindScrollTextSecondary
    }
    val badgeText = if (mss.score != null) {
        "${mss.score}/100 · ${mss.band.label}"
    } else {
        "No data"
    }
    val slrFactors = remember(mss.factors) {
        listOf("S", "L", "R").mapNotNull { code -> mss.factors.find { it.code == code } }
    }
    val factorColors = mapOf(
        "S" to MindScrollAmber,
        "L" to MindScrollCoral,
        "R" to MindScrollLime
    )
    val factorPlainNames = mapOf(
        "S" to "Scroll pace",
        "L" to "Late-night",
        "R" to "Repeat visits"
    )

    MindScrollExpandableSection(
        title = "Score breakdown",
        badge = badgeText,
        accentColor = badgeColor,
        expanded = expanded,
        onToggle = { expanded = !expanded },
        modifier = modifier,
        summaryContent = {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MindyMascot(expression = scoreExpression, size = 38.dp)
                    Text(
                        text = "What drives today's score (lower is calmer)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollTextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
                val reduced = rememberReducedMotion()
                slrFactors.forEachIndexed { idx, factor ->
                    val pct = factor.normalizedValue?.let { (it * 100).toInt() }
                    val isReady = factor.available && pct != null
                    val barColor = factorColors[factor.code] ?: MindScrollAmber
                    var stepRevealed by remember(factor.code, isReady) { mutableStateOf(reduced) }
                    LaunchedEffect(isReady, reduced) {
                        if (isReady && !reduced) {
                            delay(idx * 90L)
                            stepRevealed = true
                        }
                    }
                    val targetBar = if (isReady && (stepRevealed || reduced)) {
                        (factor.normalizedValue ?: 0.0).toFloat()
                    } else {
                        0f
                    }
                    val displayLabel = factorPlainNames[factor.code] ?: factor.label
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = displayLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = barColor,
                            modifier = Modifier.width(96.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        MindScrollProgressBar(
                            progress = targetBar,
                            accentColor = barColor,
                            trackColor = MindScrollBackground,
                            height = 8.dp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (isReady) "$pct%" else "—",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isReady) barColor else MindScrollTextSecondary,
                            modifier = Modifier.width(36.dp)
                        )
                    }
                }
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
            slrFactors.forEach { factor ->
                val weightPct = (factor.weight * 100).roundToInt()
                Text(
                    text = "${factor.label} ($weightPct% weight): ${factor.detail}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }
            Spacer(Modifier.height(MindScrollSpacing.xxs))
            Text(
                text = mss.disclaimer,
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TopicPillClusterSection(
    topics: TopicDistributionSummary,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val pillStyles = listOf(
        MindScrollCoralContainer to MindScrollOnCoralContainer,
        MindScrollAmberContainer to MindScrollOnAmberContainer,
        MindScrollLimeContainer to MindScrollOnLimeContainer
    )

    MindScrollExpandableSection(
        title = "Topic breakdown",
        badge = if (topics.available) "${topics.totalSamples} on-device" else "Unavailable",
        accentColor = if (topics.available) MindScrollLime else MindScrollTextSecondary,
        expanded = expanded,
        onToggle = { expanded = !expanded },
        modifier = modifier,
        summaryContent = {
            if (!topics.available) {
                Text(
                    text = "No accessible captions or OCR snippets captured today.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            } else {
                val reduced = rememberReducedMotion()
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    topics.slices.forEachIndexed { idx, slice ->
                        val pct = (slice.share * 100).toInt()
                        val isUnknown = slice.topic == "Unknown"
                        val (bg, fg) = if (isUnknown) {
                            MindScrollSurfaceElevated to MindScrollTextSecondary
                        } else {
                            pillStyles[idx % pillStyles.size]
                        }
                        var chipVisible by remember(slice.topic) { mutableStateOf(reduced) }
                        LaunchedEffect(slice.topic, reduced) {
                            if (!reduced) {
                                delay(idx * MindScrollDurations.TOPIC_STAGGER_MS.toLong())
                                chipVisible = true
                            }
                        }
                        AnimatedVisibility(
                            visible = chipVisible,
                            enter = if (reduced) fadeIn(tween(0))
                            else scaleIn(initialScale = 0.78f, animationSpec = MindScrollSprings.Pop) + fadeIn(tween(150))
                        ) {
                            Surface(
                                shape = RoundedCornerShape(MindScrollRadii.pill),
                                color = bg,
                                border = if (isUnknown) BorderStroke(1.dp, MindScrollBorder) else null
                            ) {
                                Text(
                                    text = "${slice.topic} · $pct%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = fg,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    ) {
        if (topics.available) {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)) {
                topics.slices.forEach { slice ->
                    val conf = (slice.averageConfidence * 100).toInt()
                    Text(
                        text = "${slice.topic}: ${slice.count} sample(s) · $conf% confidence",
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollTextSecondary
                    )
                }
            }
            Spacer(Modifier.height(MindScrollSpacing.xs))
            Text(
                text = "${topics.sentimentNote} ${topics.limitationNote}",
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )
        } else {
            Text(
                text = topics.limitationNote,
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )
        }
    }
}

private data class SessionTimeBlock(
    val key: String,
    val label: String,
    val totalDurationMs: Long,
    val totalReels: Int,
    val hasLateNight: Boolean,
    val distinctApps: List<String>,
    val sessions: List<SessionOverview>
)

private val sessionVisitClockFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

private fun formatVisitClock(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).format(sessionVisitClockFmt)

private fun formatThreeHourWindowLabel(bucketStartHour: Int): String {
    val start = formatHourCompactLabel(bucketStartHour)
    val endHour = (bucketStartHour + 3) % 24
    val end = formatHourCompactLabel(endHour)
    return "$start – $end"
}

private fun groupSessionsByTimeWindow(
    sessions: List<SessionOverview>,
    bedtimeMinutes: Int,
    wakeupMinutes: Int
): List<SessionTimeBlock> {
    if (sessions.isEmpty()) return emptyList()
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)

    val grouped = linkedMapOf<String, MutableList<SessionOverview>>()
    val meta = mutableMapOf<String, String>()

    sessions.sortedByDescending { it.startTime }.forEach { session ->
        val zoned = Instant.ofEpochMilli(session.startTime).atZone(zone)
        val date = zoned.toLocalDate()
        val bucketStart = (zoned.hour / 3) * 3
        val key = "$date-$bucketStart"
        if (!meta.containsKey(key)) {
            val range = formatThreeHourWindowLabel(bucketStart)
            meta[key] = when {
                date == today -> range
                date == today.minusDays(1) -> "Yesterday · $range"
                else -> "${date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())} · $range"
            }
        }
        grouped.getOrPut(key) { mutableListOf() }.add(session)
    }

    return grouped.entries.map { (key, list) ->
        val hasLate = list.any { s ->
            isEpochInSleepWindow(
                epochMs = s.startTime,
                bedtimeMinutes = bedtimeMinutes,
                wakeupMinutes = wakeupMinutes,
                zoneId = zone
            )
        }
        SessionTimeBlock(
            key = key,
            label = meta[key] ?: key,
            totalDurationMs = list.sumOf { it.durationMs.coerceAtLeast(0L) },
            totalReels = list.sumOf { it.correlatedReelCount },
            hasLateNight = hasLate,
            distinctApps = list.map { it.displayName }.distinct(),
            sessions = list
        )
    }
}

@Composable
private fun SessionsByTimeHorizontalSection(
    sessions: List<SessionOverview>,
    bedtimeMinutes: Int,
    wakeupMinutes: Int,
    onOpenSession: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val sessionBlocks = remember(sessions, bedtimeMinutes, wakeupMinutes) {
        groupSessionsByTimeWindow(
            sessions = sessions,
            bedtimeMinutes = bedtimeMinutes,
            wakeupMinutes = wakeupMinutes
        )
    }
    if (sessionBlocks.isEmpty()) {
        MindScrollStateCard(
            title = "No sessions recorded yet",
            message = "Open a tracked app with Usage Access ON to populate your time windows.",
            kind = MindScrollStateKind.EMPTY,
            expression = MindyExpression.CURIOUS,
            modifier = modifier
        )
        return
    }

    val maxBlockDurationMs = remember(sessionBlocks) {
        sessionBlocks.maxOfOrNull { it.totalDurationMs }?.coerceAtLeast(1L) ?: 1L
    }
    var selectedBlockKey by remember(sessionBlocks) { mutableStateOf<String?>(null) }
    val activeBlock = sessionBlocks.firstOrNull { it.key == selectedBlockKey }
    val reducedMotion = rememberReducedMotion()

    MindScrollCard(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.xxl),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Sessions by time",
                style = MaterialTheme.typography.titleMedium,
                color = MindScrollTextPrimary
            )
            Surface(
                shape = RoundedCornerShape(MindScrollRadii.pill),
                color = MindScrollSurfaceElevated
            ) {
                Text(
                    text = "${sessionBlocks.size} windows · ${sessions.size} visits",
                    style = MaterialTheme.typography.labelSmall,
                    color = MindScrollAmber,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.sm))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
        ) {
            items(sessionBlocks, key = { it.key }) { block ->
                val selected = block.key == selectedBlockKey
                val blockAccent = when {
                    block.hasLateNight -> MindScrollCoral
                    block.totalReels > 0 -> MindScrollAmber
                    else -> MindScrollLime
                }
                val progress = (block.totalDurationMs.toFloat() / maxBlockDurationMs.toFloat())
                    .coerceIn(0.08f, 1f)
                val interactionSource = remember { MutableInteractionSource() }

                Surface(
                    modifier = Modifier
                        .width(154.dp)
                        .mindScrollPressScale(interactionSource, reducedMotion = reducedMotion)
                        .clip(RoundedCornerShape(MindScrollRadii.xl))
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Button
                        ) {
                            selectedBlockKey = if (selected) null else block.key
                        },
                    shape = RoundedCornerShape(MindScrollRadii.xl),
                    color = if (selected) blockAccent.copy(alpha = 0.16f) else MindScrollBackground,
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) blockAccent else MindScrollBorderSubtle
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(MindScrollSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = block.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) blockAccent else MindScrollTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(blockAccent)
                            )
                        }

                        Text(
                            text = TimeFormat.formatDuration(block.totalDurationMs),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MindScrollTextPrimary,
                            maxLines = 1
                        )

                        val visitWord = if (block.sessions.size == 1) "visit" else "visits"
                        Text(
                            text = buildString {
                                append("${block.sessions.size} $visitWord")
                                if (block.totalReels > 0) append(" · ${block.totalReels}r")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollTextSecondary,
                            maxLines = 1
                        )

                        MindScrollProgressBar(
                            progress = progress,
                            accentColor = blockAccent,
                            trackColor = MindScrollSurfaceElevated,
                            height = 5.dp
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = activeBlock != null,
            enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically(tween(220)) + fadeIn(tween(180)),
            exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically(tween(180)) + fadeOut(tween(120))
        ) {
            if (activeBlock != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = MindScrollSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${activeBlock.label} visits",
                            style = MaterialTheme.typography.labelMedium,
                            color = MindScrollAmber
                        )
                        Text(
                            text = "Tap a visit →",
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollTextSecondary
                        )
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                    ) {
                        items(activeBlock.sessions, key = { it.id }) { session ->
                            SessionVisitChipCard(
                                session = session,
                                bedtimeMinutes = bedtimeMinutes,
                                wakeupMinutes = wakeupMinutes,
                                onClick = { onOpenSession(session.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionVisitChipCard(
    session: SessionOverview,
    bedtimeMinutes: Int,
    wakeupMinutes: Int,
    onClick: () -> Unit
) {
    val isLateNight = remember(session.startTime, bedtimeMinutes, wakeupMinutes) {
        isEpochInSleepWindow(
            epochMs = session.startTime,
            bedtimeMinutes = bedtimeMinutes,
            wakeupMinutes = wakeupMinutes
        )
    }
    val accent = when {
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
        append(formatVisitClock(session.startTime))
        if (session.correlatedReelCount > 0) append(" · ${session.correlatedReelCount}r")
        if (isLateNight) append(" · Late")
    }
    val interactionSource = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotion()

    Surface(
        modifier = Modifier
            .widthIn(min = 148.dp, max = 186.dp)
            .mindScrollPressScale(interactionSource, reducedMotion = reducedMotion)
            .clip(RoundedCornerShape(MindScrollRadii.lg))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        shape = RoundedCornerShape(MindScrollRadii.lg),
        color = MindScrollSurfaceElevated,
        border = BorderStroke(1.dp, MindScrollBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = MindScrollSpacing.sm, vertical = MindScrollSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = session.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MindScrollTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = pillBg
                ) {
                    Text(
                        text = TimeFormat.formatDuration(session.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = pillFg,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                TrendsStatBox(
                    label = "Total",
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
            if (totalLateNightMs > 0L || historicalDayCount == 0) {
                Spacer(Modifier.height(MindScrollSpacing.xs))
                Text(
                    text = if (totalLateNightMs > 0L) {
                        "Late-night rolled-up: ${TimeFormat.formatDuration(totalLateNightMs)}"
                    } else {
                        "Day 1 active — prior days roll up automatically after 24h."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MindScrollTextSecondary
                )
            }
        }

        if (!hasAny) {
            MindScrollStateCard(
                title = "No multi-day history yet",
                message = "Keep tracking enabled across days; daily rollups build automatically.",
                kind = MindScrollStateKind.EMPTY,
                expression = MindyExpression.CURIOUS
            )
        } else {
            val chartPoints = points.takeLast(14)
            val maxMs = chartPoints.maxOfOrNull { it.durationMs }?.coerceAtLeast(1L) ?: 1L
            val zone = ZoneId.systemDefault()
            var selectedIdx by remember(chartPoints.size) { mutableIntStateOf(chartPoints.lastIndex) }
            val selectedPoint = chartPoints.getOrNull(selectedIdx)

            MindScrollCard(shape = RoundedCornerShape(MindScrollRadii.xl)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (points.size <= 7) "Daily bars (7d)" else "Daily bars (14d)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MindScrollTextPrimary
                    )
                    if (selectedPoint != null) {
                        Text(
                            text = "${dayShort(selectedPoint.dayStartMs, zone)} · ${TimeFormat.formatDuration(selectedPoint.durationMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MindScrollAmber
                        )
                    }
                }
                Spacer(Modifier.height(MindScrollSpacing.sm))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs),
                    verticalAlignment = Alignment.Bottom
                ) {
                    chartPoints.forEachIndexed { idx, point ->
                        val isToday = idx == chartPoints.lastIndex
                        val isSelected = idx == selectedIdx
                        val target = (point.durationMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                        val animated by animateFloatAsState(
                            targetValue = target,
                            animationSpec = tween(
                                durationMillis = if (reducedMotion) 0 else MindScrollDurations.CHART_DRAW_MS,
                                easing = FastOutSlowInEasing
                            ),
                            label = "multiDayArchBar$idx"
                        )
                        val heightDp = if (point.durationMs > 0L) (16f + animated * 64f).dp else 8.dp
                        val label = Instant.ofEpochMilli(point.dayStartMs)
                            .atZone(zone)
                            .toLocalDate()
                            .dayOfWeek
                            .getDisplayName(TextStyle.NARROW, Locale.getDefault())
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(MindScrollRadii.sm))
                                .clickable(role = Role.Button) { selectedIdx = idx },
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
                                            isSelected && point.durationMs > 0L -> MindScrollAmber
                                            point.durationMs > 0L -> MindScrollLime.copy(alpha = 0.85f)
                                            isSelected -> MindScrollBorder
                                            else -> MindScrollSurfaceHighest
                                        }
                                    )
                            )
                            Spacer(Modifier.height(MindScrollSpacing.xxs))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected || isToday) MindScrollAmber else MindScrollTextSecondary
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
    var expanded by remember { mutableStateOf(false) }

    MindScrollExpandableSection(
        title = "Data export",
        badge = "JSON · CSV",
        accentColor = MindScrollLime,
        expanded = expanded || statusMessage != null,
        onToggle = { expanded = !expanded },
        summaryContent = {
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
        }
    ) {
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
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary,
                maxLines = 1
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
