package com.dynobyte.mindscroll.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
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
import com.dynobyte.mindscroll.ui.designsystem.ConfettiBurstOverlay
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollDurations
import com.dynobyte.mindscroll.ui.designsystem.MindScrollEasings
import com.dynobyte.mindscroll.ui.designsystem.MindScrollExpandableSection
import com.dynobyte.mindscroll.ui.designsystem.formatScheduleCompact
import com.dynobyte.mindscroll.ui.designsystem.MindScrollProgressBar
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveArtboards
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveAsset
import com.dynobyte.mindscroll.ui.designsystem.MindScrollScoreRing
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSecondaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollStateCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollStateKind
import com.dynobyte.mindscroll.ui.designsystem.MindyCoreView
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.designsystem.MindyMascot
import com.dynobyte.mindscroll.ui.designsystem.MindyReactions
import com.dynobyte.mindscroll.ui.designsystem.UiLockUnlockFallback
import com.dynobyte.mindscroll.ui.designsystem.UiMoonStarsFallback
import com.dynobyte.mindscroll.ui.designsystem.UiRefreshMindyFallback
import com.dynobyte.mindscroll.ui.designsystem.UiSleepingMiniFallback
import com.dynobyte.mindscroll.ui.designsystem.computeContinuousMood
import com.dynobyte.mindscroll.ui.designsystem.isMinimalTone
import com.dynobyte.mindscroll.ui.designsystem.mindScrollPressScale
import com.dynobyte.mindscroll.ui.designsystem.mindScrollStaggerEnter
import com.dynobyte.mindscroll.ui.designsystem.personaCodeFor
import com.dynobyte.mindscroll.ui.designsystem.rememberCountUpInt
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.util.SoundCue
import com.dynobyte.mindscroll.util.SoundEffects
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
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
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceHighest
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.Permissions
import com.dynobyte.mindscroll.util.TimeFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HomeScreen(
    viewModel: MindScrollViewModel,
    onOpenStatusDiagnostics: () -> Unit,
    onOpenTrends: () -> Unit
) {
    val dashboard by viewModel.todayDashboard.collectAsStateWithLifecycle()
    val lateNight by viewModel.lateNightSummary.collectAsStateWithLifecycle()
    val multiDayTrends by viewModel.multiDayTrends.collectAsStateWithLifecycle()
    val personalBaseline by viewModel.personalBaseline.collectAsStateWithLifecycle()
    val mindlessScore by viewModel.mindlessScore.collectAsStateWithLifecycle()
    val topicDistribution by viewModel.topicDistribution.collectAsStateWithLifecycle()
    val readiness by viewModel.captureReadiness.collectAsStateWithLifecycle()
    val displayName by viewModel.userDisplayName.collectAsStateWithLifecycle()
    val dailyTargetMinutes by viewModel.dailyUsageTargetMinutes.collectAsStateWithLifecycle()
    val personality by viewModel.reminderPersonality.collectAsStateWithLifecycle()
    val language by viewModel.preferredLanguage.collectAsStateWithLifecycle()
    val humorEnabled by viewModel.humorEnabled.collectAsStateWithLifecycle()
    val sparkStreak by viewModel.sparkStreakSummary.collectAsStateWithLifecycle()

    val reducedMotion = rememberReducedMotion()
    val context = LocalContext.current
    var showDisclaimerDialog by remember { mutableStateOf(false) }

    val hasAnyTodayData = dashboard.effectiveTotalDurationMs > 0L ||
        dashboard.reelCount > 0 ||
        dashboard.scrollCount > 0 ||
        dashboard.sessionCount > 0

    val setupComplete = readiness.collectionEnabled &&
        readiness.accessibilityEnabled &&
        readiness.usageAccessEnabled

    val greetingTitle = remember(displayName) {
        if (displayName.isNotBlank()) "Hey $displayName" else greetingForHour(LocalTime.now().hour)
    }

    val yesterdayMs = remember(multiDayTrends.last7Days) {
        val days = multiDayTrends.last7Days
        if (days.size >= 2) days[days.size - 2].durationMs else 0L
    }
    val deltaVsYesterdayPct = remember(yesterdayMs, dashboard.effectiveTotalDurationMs) {
        if (yesterdayMs > 0L && dashboard.effectiveTotalDurationMs > 0L) {
            (((dashboard.effectiveTotalDurationMs - yesterdayMs).toDouble() / yesterdayMs.toDouble()) * 100.0).toInt()
        } else {
            null
        }
    }

    val missingPermissions = remember(
        readiness.usageAccessEnabled,
        readiness.accessibilityEnabled,
        readiness.overlayEnabled,
        readiness.batteryUnrestricted,
        context
    ) {
        buildList {
            if (!readiness.usageAccessEnabled) {
                add(
                    MissingPermissionItem(
                        title = "Usage Access",
                        reason = "Reads daily watched-app durations locally",
                        onEnable = {
                            Permissions.safeStart(context, Permissions.usageAccessSettingsIntent(context))
                        }
                    )
                )
            }
            if (!readiness.accessibilityEnabled) {
                add(
                    MissingPermissionItem(
                        title = "Accessibility Service",
                        reason = "Detects Reels pace & scroll loops",
                        onEnable = {
                            Permissions.safeStart(context, Permissions.accessibilitySettingsIntent())
                        }
                    )
                )
            }
            if (!readiness.overlayEnabled) {
                add(
                    MissingPermissionItem(
                        title = "Display Over Apps",
                        reason = "Shows Mindy's floating overlay & break card",
                        onEnable = {
                            Permissions.safeStart(context, Permissions.overlaySettingsIntent(context))
                        }
                    )
                )
            }
            if (!readiness.batteryUnrestricted) {
                add(
                    MissingPermissionItem(
                        title = "Battery Unrestricted",
                        reason = "Keeps Mindy active without OS background kills",
                        onEnable = {
                            Permissions.safeStart(context, Permissions.batteryOptimizationSettingsIntent())
                        }
                    )
                )
            }
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val maxPullPx = remember(density) { with(density) { 78.dp.toPx() } }
    val triggerPullPx = remember(density) { with(density) { 54.dp.toPx() } }
    var pullOffsetPx by remember { mutableFloatStateOf(0f) }
    var isRefreshing by remember { mutableStateOf(false) }

    val pullNestedConnection = remember(maxPullPx, triggerPullPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && pullOffsetPx > 0f && available.y < 0f) {
                    val consumed = available.y.coerceAtLeast(-pullOffsetPx)
                    pullOffsetPx = (pullOffsetPx + consumed).coerceAtLeast(0f)
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                val atTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                if (source == NestedScrollSource.UserInput && atTop && available.y > 0f && !isRefreshing) {
                    pullOffsetPx = (pullOffsetPx + available.y * 0.55f).coerceIn(0f, maxPullPx)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                if (pullOffsetPx >= triggerPullPx && !isRefreshing) {
                    isRefreshing = true
                    pullOffsetPx = triggerPullPx * 0.85f
                    scope.launch {
                        viewModel.refreshConsumerSignals()
                        delay(520L)
                        isRefreshing = false
                        pullOffsetPx = 0f
                    }
                } else if (!isRefreshing) {
                    pullOffsetPx = 0f
                }
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }

    val pullProgress = (pullOffsetPx / triggerPullPx).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MindScrollBackground)
            .nestedScroll(pullNestedConnection)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, pullOffsetPx.roundToInt()) },
            contentPadding = PaddingValues(
                start = MindScrollSpacing.lg,
                end = MindScrollSpacing.lg,
                top = MindScrollSpacing.md,
                bottom = MindScrollSpacing.xl
            ),
            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)
        ) {
        // 1. Visual greeting header
        item {
            HomeHeroHeader(
                greetingTitle = greetingTitle,
                modifier = Modifier.mindScrollStaggerEnter(0, reducedMotion)
            )
        }

        // 1b. Missing permissions card (hidden automatically once all 4 permissions are approved)
        if (missingPermissions.isNotEmpty()) {
            item(key = "missing_permissions") {
                HomeMissingPermissionsCard(
                    missingPermissions = missingPermissions,
                    totalCount = 4,
                    reducedMotion = reducedMotion,
                    modifier = Modifier.mindScrollStaggerEnter(1, reducedMotion)
                )
            }
        }

        // 2. Hero stage: Oversized animated MSS + Ring with interactive Mindy + Daily Goal bar
        item {
            HomeVisualHeroCard(
                mss = mindlessScore,
                baseline = personalBaseline,
                dashboard = dashboard,
                dailyTargetMinutes = dailyTargetMinutes,
                collectionEnabled = readiness.collectionEnabled,
                setupComplete = setupComplete,
                hasAnyTodayData = hasAnyTodayData,
                personality = personality,
                language = language,
                humorEnabled = humorEnabled,
                displayName = displayName,
                streakDays = sparkStreak.currentStreak,
                yesterdayMs = yesterdayMs,
                lateNightHasData = lateNight.hasData,
                nightcapUnlocked = sparkStreak.clearEveningsCount >= 7,
                deltaVsYesterdayPct = deltaVsYesterdayPct,
                reducedMotion = reducedMotion,
                onOpenDisclaimer = { showDisclaimerDialog = true },
                modifier = Modifier.mindScrollStaggerEnter(1, reducedMotion)
            )
        }

        // 3. Visual telemetry pair: Late-Night gauge + 7-Day active dots
        item {
            HomeTelemetryPair(
                lateNight = lateNight,
                last7Days = multiDayTrends.last7Days,
                last30Days = multiDayTrends.last30Days,
                historicalDayCount = multiDayTrends.historicalDayCount,
                baseline = personalBaseline,
                modifier = Modifier.mindScrollStaggerEnter(2, reducedMotion)
            )
        }

        // 4. Interactive 7-day arch bar chart (tap bar to inspect, expandable rollup detail)
        item {
            HomeSevenDayChartCard(
                days = multiDayTrends.last7Days,
                dailyTargetMinutes = dailyTargetMinutes,
                historicalDayCount = multiDayTrends.historicalDayCount,
                onDeepDive = onOpenTrends,
                modifier = Modifier.mindScrollStaggerEnter(3, reducedMotion)
            )
        }

        // 5. Demoted 4-node setup path card when incomplete
        if (!setupComplete) {
            item {
                HomeSetupPathCard(
                    readiness = readiness,
                    onOpenSetup = onOpenStatusDiagnostics,
                    modifier = Modifier.mindScrollStaggerEnter(4, reducedMotion)
                )
            }
        }

        // 6. Expandable today app breakdown (monograms + proportional bars)
        item {
            HomeAppsSection(
                hasAnyTodayData = hasAnyTodayData,
                setupComplete = setupComplete,
                dashboard = dashboard,
                onViewTrends = onOpenTrends,
                onOpenStatus = onOpenStatusDiagnostics,
                modifier = Modifier.mindScrollStaggerEnter(5, reducedMotion)
            )
        }

        // 7. Expandable topic distribution (visual pill bars + honest unavailable state)
        item {
            HomeTopicsSection(
                topics = topicDistribution,
                modifier = Modifier.mindScrollStaggerEnter(6, reducedMotion)
            )
        }
        }

        if (pullOffsetPx > 2f || isRefreshing) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = MindScrollSpacing.xs),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = MindScrollSurfaceElevated,
                    border = BorderStroke(1.dp, MindScrollAmber.copy(alpha = 0.45f))
                ) {
                    MindScrollRiveAsset(
                        rawResName = "mindy_ui",
                        artboardName = MindScrollRiveArtboards.UI_REFRESH_MINDY,
                        viewModelName = "UiIconsVM",
                        playing = !reducedMotion && (isRefreshing || pullProgress > 0.05f),
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .size(32.dp),
                        bindContent = { vmi ->
                            LaunchedEffect(vmi, pullProgress, isRefreshing, reducedMotion) {
                                vmi.setNumber("pullProgress", pullProgress)
                                vmi.setBoolean("refreshing", isRefreshing)
                                vmi.setBoolean("reducedMotion", reducedMotion)
                            }
                        },
                        fallbackContent = {
                            UiRefreshMindyFallback(
                                pullProgress = pullProgress,
                                refreshing = isRefreshing,
                                size = 28.dp
                            )
                        }
                    )
                }
            }
        }
    }

    if (showDisclaimerDialog) {
        MindScrollScoreInfoDialog(
            mss = mindlessScore,
            baseline = personalBaseline,
            onDismiss = { showDisclaimerDialog = false }
        )
    }
}

@Composable
private fun HomeHeroHeader(
    greetingTitle: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = greetingTitle,
            style = MaterialTheme.typography.headlineLarge,
            color = MindScrollTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private data class MissingPermissionItem(
    val title: String,
    val reason: String,
    val onEnable: () -> Unit
)

@Composable
private fun HomeMissingPermissionsCard(
    missingPermissions: List<MissingPermissionItem>,
    totalCount: Int,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val approvedCount = (totalCount - missingPermissions.size).coerceIn(0, totalCount)

    MindScrollCard(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.xxl),
        borderColor = MindScrollAmber.copy(alpha = 0.50f),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MindyMascot(
                expression = MindyExpression.CURIOUS,
                size = 48.dp,
                showAccentRing = true,
                ambientFloat = !reducedMotion
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (missingPermissions.size == 1) {
                        "One permission still needed"
                    } else {
                        "Mindy needs ${missingPermissions.size} permissions"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = if (missingPermissions.size == 1) {
                        "Please grant this permission so MindScroll works fully."
                    } else {
                        "Please grant these missing permissions to keep tracking accurate."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }

            Surface(
                shape = RoundedCornerShape(MindScrollRadii.pill),
                color = MindScrollAmberContainer
            ) {
                Text(
                    text = "$approvedCount/$totalCount",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MindScrollOnAmberContainer,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.md))

        Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
            missingPermissions.forEach { item ->
                key(item.title) {
                    val rowInteraction = remember { MutableInteractionSource() }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .mindScrollPressScale(rowInteraction, reducedMotion = reducedMotion)
                            .clip(RoundedCornerShape(MindScrollRadii.lg))
                            .clickable(
                                interactionSource = rowInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    SoundEffects.play(SoundCue.TAP_PRIMARY)
                                    item.onEnable()
                                }
                            ),
                        shape = RoundedCornerShape(MindScrollRadii.lg),
                        color = MindScrollSurfaceElevated,
                        border = BorderStroke(1.dp, MindScrollAmber.copy(alpha = 0.30f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = MindScrollSpacing.md,
                                    vertical = MindScrollSpacing.sm
                                ),
                            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.size(32.dp),
                                shape = CircleShape,
                                color = MindScrollAmberContainer
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = MindScrollOnAmberContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MindScrollTextPrimary
                                )
                                Text(
                                    text = item.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MindScrollTextSecondary
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(MindScrollRadii.pill),
                                color = MindScrollAmber
                            ) {
                                Text(
                                    text = "Allow",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MindScrollOnAmber,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeVisualHeroCard(
    mss: MssResult,
    baseline: PersonalBaseline,
    dashboard: TodayDashboardSnapshot,
    dailyTargetMinutes: Int,
    collectionEnabled: Boolean,
    setupComplete: Boolean,
    hasAnyTodayData: Boolean,
    personality: String,
    language: String,
    humorEnabled: Boolean,
    displayName: String,
    streakDays: Int,
    yesterdayMs: Long,
    lateNightHasData: Boolean,
    nightcapUnlocked: Boolean,
    deltaVsYesterdayPct: Int?,
    reducedMotion: Boolean,
    onOpenDisclaimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bandColor = when {
        mss.score == null -> MindScrollTextSecondary
        mss.score <= 30 -> MindScrollLime
        mss.score <= 60 -> MindScrollAmber
        else -> MindScrollCoral
    }
    val bandChipBg = when (mss.band) {
        MssBand.CALM -> MindScrollLimeContainer
        MssBand.MODERATE -> MindScrollAmberContainer
        MssBand.HIGH -> MindScrollCoralContainer
        MssBand.UNAVAILABLE -> MindScrollSurfaceElevated
    }
    val bandChipText = when (mss.band) {
        MssBand.CALM -> MindScrollOnLimeContainer
        MssBand.MODERATE -> MindScrollOnAmberContainer
        MssBand.HIGH -> MindScrollOnCoralContainer
        MssBand.UNAVAILABLE -> MindScrollTextSecondary
    }

    val targetMs = dailyTargetMinutes.coerceAtLeast(15) * 60_000L
    val usedMs = dashboard.effectiveTotalDurationMs.coerceAtLeast(0L)
    val goalProgress = (usedMs.toFloat() / targetMs.toFloat()).coerceIn(0f, 1f)
    val goalAccent = when {
        usedMs > targetMs -> MindScrollCoral
        goalProgress >= 0.80f -> MindScrollAmber
        else -> MindScrollLime
    }
    val nearTarget = goalProgress >= 0.80f && usedMs <= targetMs

    val animatedScore = rememberCountUpInt(
        target = mss.score ?: 0,
        durationMillis = MindScrollDurations.SCORE_RING_SWEEP_MS
    )
    var pokeCount by remember { mutableIntStateOf(0) }
    var confettiTick by remember { mutableIntStateOf(0) }

    MindScrollCard(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.xxl),
        borderColor = bandColor.copy(alpha = 0.35f),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        // Top strip: Band badge + Score/Yesterday chip + Info button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = bandChipBg
                ) {
                    Text(
                        text = if (mss.score != null) mss.band.label else "No data",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = bandChipText,
                        modifier = Modifier.padding(horizontal = MindScrollSpacing.sm, vertical = 5.dp)
                    )
                }

                if (deltaVsYesterdayPct != null) {
                    val deltaColor = if (deltaVsYesterdayPct <= 0) MindScrollLime else MindScrollCoral
                    val deltaLabel = if (deltaVsYesterdayPct > 0) "+$deltaVsYesterdayPct% vs yday" else "$deltaVsYesterdayPct% vs yday"
                    Surface(
                        shape = RoundedCornerShape(MindScrollRadii.pill),
                        color = MindScrollSurfaceElevated
                    ) {
                        Text(
                            text = deltaLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = deltaColor,
                            modifier = Modifier.padding(horizontal = MindScrollSpacing.xs, vertical = 5.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(MindScrollRadii.pill),
                        color = MindScrollSurfaceElevated
                    ) {
                        Text(
                            text = "MindScroll Score",
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollTextSecondary,
                            modifier = Modifier.padding(horizontal = MindScrollSpacing.xs, vertical = 5.dp)
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) {
                        SoundEffects.play(SoundCue.SHEET_OPEN)
                        onOpenDisclaimer()
                    },
                shape = CircleShape,
                color = MindScrollSurfaceElevated
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = "How MindScroll Score is calculated",
                        tint = MindScrollTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.md))

        // Hero Row: Oversized animated MSS readout + Interactive Mindy inside Score Ring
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
                    text = "MINDSCROLL SCORE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MindScrollTextSecondary
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
                ) {
                    Text(
                        text = if (mss.score != null) animatedScore.toString() else "—",
                        style = MaterialTheme.typography.displayLarge,
                        color = if (mss.score != null) bandColor else MindScrollTextSecondary
                    )
                    Text(
                        text = "/100",
                        style = MaterialTheme.typography.titleMedium,
                        color = MindScrollTextSecondary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                if (mss.score == null) {
                    Text(
                        text = if (collectionEnabled) "Scroll a tracked app" else "Collection paused",
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollTextSecondary
                    )
                }
            }

            Box(contentAlignment = Alignment.Center) {
                MindScrollScoreRing(
                    progress = mss.score?.div(100f),
                    size = 152.dp,
                    strokeWidth = 13.dp,
                    accentColor = bandColor,
                    trackColor = MindScrollSurfaceElevated,
                    pulseNearTarget = nearTarget
                ) {
                    val skipRate = if (dashboard.reelCount > 0) {
                        dashboard.quickSkipCount.toFloat() / dashboard.reelCount.toFloat()
                    } else {
                        0f
                    }
                    val continuousMood = maxOf(
                        computeContinuousMood(dashboard.reelCount, skipRate),
                        (mss.score ?: 0).toFloat()
                    )
                    val atFullTarget = usedMs >= targetMs && targetMs > 0L
                    MindyCoreView(
                        mood = if (!setupComplete) 0f else continuousMood,
                        size = 104.dp,
                        persona = personaCodeFor(personality),
                        waiting = !setupComplete,
                        pose = if (atFullTarget) 4 else 0,
                        nightcap = nightcapUnlocked,
                        giggleTick = pokeCount,
                        useAvatarFrame = true,
                        onTap = {
                            pokeCount++
                            if (mss.band == MssBand.CALM && usedMs <= targetMs && hasAnyTodayData) {
                                confettiTick++
                            }
                        }
                    )
                }
                ConfettiBurstOverlay(
                    trigger = confettiTick,
                    modifier = Modifier.size(164.dp)
                )
            }
        }

        val activeBubbleLine = remember(
            language,
            personality,
            humorEnabled,
            setupComplete,
            hasAnyTodayData,
            usedMs,
            targetMs,
            lateNightHasData,
            streakDays,
            yesterdayMs,
            dashboard.reelCount,
            displayName,
            pokeCount,
            mss.band
        ) {
            if (pokeCount > 0) {
                val expr = when (mss.band) {
                    MssBand.CALM -> MindyExpression.HAPPY
                    MssBand.MODERATE -> MindyExpression.CURIOUS
                    MssBand.HIGH -> MindyExpression.SAD
                    MssBand.UNAVAILABLE -> MindyExpression.CURIOUS
                }
                MindyReactions.pokeCaption(
                    personality = personality,
                    humorEnabled = humorEnabled,
                    expression = expr,
                    tapCount = pokeCount
                )
            } else {
                MindyReactions.homeLine(
                    language = language,
                    personality = personality,
                    humorEnabled = humorEnabled,
                    setupComplete = setupComplete,
                    hasAnyTodayData = hasAnyTodayData,
                    usedMs = usedMs,
                    targetMs = targetMs,
                    lateNightHasData = lateNightHasData,
                    streakDays = streakDays,
                    yesterdayMs = yesterdayMs,
                    reelCount = dashboard.reelCount,
                    displayName = displayName
                )
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.sm))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(MindScrollRadii.lg),
            color = MindScrollSurfaceElevated,
            border = BorderStroke(1.dp, bandColor.copy(alpha = 0.28f))
        ) {
            AnimatedContent(
                targetState = activeBubbleLine,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                    }
                },
                label = "homeMindyBubble"
            ) { line ->
                Text(
                    text = line,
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

        Spacer(Modifier.height(MindScrollSpacing.xs))

        Text(
            text = "Tracks autopilot scrolling (0–100) — lower is calmer.",
            style = MaterialTheme.typography.bodySmall,
            color = MindScrollTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(MindScrollSpacing.md))

        // Daily Goal Progress Meter + Reel / Quick-Skip Visual Counters
        Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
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
                        style = MaterialTheme.typography.headlineLarge,
                        color = MindScrollTextPrimary
                    )
                    Text(
                        text = "/ ${TimeFormat.formatDuration(targetMs)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = goalAccent,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatMicroPill(
                        label = "${dashboard.reelCount} reels",
                        accent = MindScrollAmber
                    )
                    if (dashboard.quickSkipCount > 0) {
                        StatMicroPill(
                            label = "${dashboard.quickSkipCount} skips",
                            accent = MindScrollCoral
                        )
                    }
                }
            }

            MindScrollProgressBar(
                progress = goalProgress,
                accentColor = goalAccent,
                trackColor = MindScrollSurfaceElevated,
                height = 12.dp,
                useSpring = true,
                sparkAtHead = hasAnyTodayData,
                warnEdgeAbove80 = true
            )
        }
    }
}

@Composable
private fun MindScrollScoreInfoDialog(
    mss: MssResult,
    baseline: PersonalBaseline,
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
            Text("How MindScroll Score works", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                Text(
                    text = "MindScroll Score (0–100) estimates how much of today's scrolling is on autopilot. Lower is calmer (0–33 Calm, 34–66 Moderate, 67–100 High drift).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = "How it's calculated",
                    style = MaterialTheme.typography.titleSmall,
                    color = MindScrollAmber
                )
                Text(
                    text = "• Scroll pace: how fast you swipe through posts and skip videos without watching.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "• Late-night: time spent scrolling during your set bedtime hours.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "• Repeat visits: how often you reopen tracked apps for quick check-ins today.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "Learning your habits: ${baseline.observationDays} of ${baseline.requiredDays} days recorded${if (mss.isEstimate) " (using starter defaults for now)" else " (personalized to you)"}.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MindScrollLime
                )
                Text(
                    text = mss.disclaimer,
                    style = MaterialTheme.typography.labelSmall,
                    color = MindScrollTextSecondary
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    SoundEffects.play(SoundCue.BACK)
                    onDismiss()
                }
            ) {
                Text("Got it", color = MindScrollAmber, style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

@Composable
private fun StatMicroPill(
    label: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(MindScrollRadii.pill),
        color = accent.copy(alpha = 0.14f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = accent,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

@Composable
private fun HomeTelemetryPair(
    lateNight: LateNightSummary,
    last7Days: List<DailyTrendPoint>,
    last30Days: List<DailyTrendPoint>,
    historicalDayCount: Int,
    baseline: PersonalBaseline,
    modifier: Modifier = Modifier
) {
    val bedtimeShort = formatScheduleCompact(lateNight.bedtimeMinutes)
    val sevenDayTotalMs = remember(last7Days) { last7Days.sumOf { it.durationMs } }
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
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
    ) {
        // Left 5 cols: Coral Late-Night 3D card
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
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val reduced = rememberReducedMotion()
                                MindScrollRiveAsset(
                                    rawResName = "mindy_ui",
                                    artboardName = MindScrollRiveArtboards.UI_MOON_STARS,
                                    viewModelName = "UiIconsVM",
                                    playing = !reduced,
                                    modifier = Modifier.size(22.dp),
                                    bindContent = { vmi ->
                                        LaunchedEffect(vmi, lateNight.hasData, reduced) {
                                            vmi.setBoolean("breached", lateNight.hasData)
                                            vmi.setBoolean("reducedMotion", reduced)
                                        }
                                    },
                                    fallbackContent = {
                                        UiMoonStarsFallback(breached = lateNight.hasData, size = 20.dp)
                                    }
                                )
                                Text(
                                    text = "Late night",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MindScrollOnCoralContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(MindScrollRadii.pill),
                                color = MindScrollCoral.copy(alpha = if (lateNight.hasData) 0.36f else 0.22f)
                            ) {
                                Text(
                                    text = "After $bedtimeShort",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MindScrollOnCoralContainer,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(MindScrollSpacing.sm))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = TimeFormat.formatDuration(lateNight.durationMs),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = MindScrollOnCoralContainer
                                )
                                Text(
                                    text = if (lateNight.hasData) {
                                        "${lateNight.sessionCount} late session(s)"
                                    } else {
                                        "Evening intact"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MindScrollOnCoralContainer.copy(alpha = 0.85f)
                                )
                            }
                            if (lateNight.hasData) {
                                MindyCoreView(
                                    mood = 68f,
                                    size = 34.dp,
                                    pose = 5,
                                    useAvatarFrame = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Right 7 cols: 7-Day Total + Active Day Dots
        MindScrollCard(
            modifier = Modifier
                .weight(7f)
                .fillMaxHeight(),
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
                    Text(
                        text = if (last30Days.size >= 14) "vs Last Week" else "7-Day Pulse",
                        style = MaterialTheme.typography.labelMedium,
                        color = MindScrollTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(MindScrollRadii.pill),
                        color = MindScrollLimeContainer
                    ) {
                        Text(
                            text = weekDeltaChip,
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollOnLimeContainer,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(Modifier.height(MindScrollSpacing.sm))

                Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
                    Text(
                        text = TimeFormat.formatDuration(sevenDayTotalMs),
                        style = MaterialTheme.typography.displaySmall,
                        color = MindScrollTextPrimary
                    )
                    // 7 visual activity dots
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val paddedDays = if (last7Days.size == 7) {
                            last7Days.map { it.durationMs > 0L }
                        } else {
                            List(7) { idx -> idx == 6 && activeDaysCount > 0 }
                        }
                        paddedDays.forEachIndexed { idx, active ->
                            val isToday = idx == paddedDays.lastIndex
                            Box(
                                modifier = Modifier
                                    .size(if (isToday) 10.dp else 8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isToday && active -> MindScrollAmber
                                            active -> MindScrollLime
                                            else -> MindScrollSurfaceHighest
                                        }
                                    )
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "$activeDaysCount/7 active",
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeSevenDayChartCard(
    days: List<DailyTrendPoint>,
    dailyTargetMinutes: Int,
    historicalDayCount: Int,
    onDeepDive: () -> Unit,
    modifier: Modifier = Modifier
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
                Triple(label, point.durationMs, point.reelCount)
            }
        } else {
            val today = LocalDate.now()
            (6 downTo 0).map { offset ->
                val label = today.minusDays(offset.toLong())
                    .dayOfWeek
                    .getDisplayName(TextStyle.NARROW, Locale.getDefault())
                Triple(label, 0L, 0)
            }
        }
    }

    var selectedDayIndex by remember { mutableIntStateOf(displayDays.lastIndex) }
    var expanded by remember { mutableStateOf(false) }

    val targetMs = dailyTargetMinutes.coerceAtLeast(15) * 60_000L
    val maxMs = (displayDays.maxOfOrNull { it.second } ?: 0L).coerceAtLeast(targetMs).coerceAtLeast(1L)
    val peakPriorIndex = remember(displayDays) {
        val prior = displayDays.dropLast(1)
        val best = prior.withIndex().maxByOrNull { it.value.second }
        if (best != null && best.value.second > 0L) best.index else -1
    }

    val reducedMotion = rememberReducedMotion()
    var chartVisible by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) { chartVisible = true }
    val todayBreathe = if (!reducedMotion) {
        val t = rememberInfiniteTransition(label = "todayBarBreathe")
        val a by t.animateFloat(
            initialValue = 0.86f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "todayBarAlpha"
        )
        a
    } else {
        1f
    }

    val inspected = displayDays.getOrNull(selectedDayIndex)

    MindScrollExpandableSection(
        title = "7-day rhythm",
        badge = if (inspected != null && inspected.second > 0L) {
            TimeFormat.formatDuration(inspected.second)
        } else if (historicalDayCount == 0) {
            "Day 1"
        } else {
            null
        },
        accentColor = MindScrollAmber,
        expanded = expanded,
        onToggle = { expanded = !expanded },
        modifier = modifier,
        summaryContent = {
            val targetRatio = (targetMs.toFloat() / maxMs.toFloat()).coerceIn(0.05f, 0.95f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(MindScrollSpacing.chartCompactHeight)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 20.dp)
                ) {
                    val targetY = size.height * (1f - targetRatio)
                    drawLine(
                        color = MindScrollAmber.copy(alpha = 0.45f),
                        start = Offset(0f, targetY),
                        end = Offset(size.width, targetY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalAlignment = Alignment.Bottom
                ) {
                    displayDays.forEachIndexed { index, (label, durationMs, _) ->
                        val isToday = index == displayDays.lastIndex
                        val isSelected = index == selectedDayIndex
                        val isPeakPrior = index == peakPriorIndex
                        val barGrowth by animateFloatAsState(
                            targetValue = if (chartVisible) 1f else 0f,
                            animationSpec = tween(
                                durationMillis = if (reducedMotion) 0 else MindScrollDurations.CHART_DRAW_MS,
                                delayMillis = if (reducedMotion) 0 else index * MindScrollDurations.BAR_STAGGER_MS,
                                easing = MindScrollEasings.ChartDraw
                            ),
                            label = "home7DayBar_$index"
                        )
                        val fraction = (durationMs.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                        val targetHeightDp = if (durationMs > 0L) (24f + fraction * 96f) else 28f
                        val animatedHeight = (targetHeightDp * if (durationMs > 0L) barGrowth else 1f)
                            .coerceAtLeast(10f)
                            .dp

                        val barColor = when {
                            isSelected && durationMs > 0L -> MindScrollAmber
                            isPeakPrior && durationMs > 0L -> MindScrollCoral
                            durationMs > 0L -> MindScrollLime
                            isSelected -> MindScrollBorder
                            else -> MindScrollSurfaceHighest
                        }
                        val labelColor = when {
                            isSelected -> MindScrollAmber
                            isPeakPrior -> MindScrollCoral
                            isToday -> MindScrollTextPrimary
                            else -> MindScrollTextSecondary
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(MindScrollRadii.default))
                                .clickable(role = Role.Button) {
                                    if (selectedDayIndex != index) {
                                        SoundEffects.play(SoundCue.TICK)
                                    }
                                    selectedDayIndex = index
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            if (durationMs > 0L) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(animatedHeight)
                                        .graphicsLayer {
                                            if (isToday && !reducedMotion) {
                                                alpha = todayBreathe
                                                scaleY = 0.97f + (todayBreathe - 0.86f) * 0.2f
                                            }
                                        }
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = MindScrollRadii.pill,
                                                topEnd = MindScrollRadii.pill,
                                                bottomStart = MindScrollRadii.sm,
                                                bottomEnd = MindScrollRadii.sm
                                            )
                                        )
                                        .background(barColor)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(26.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawRoundRect(
                                            color = MindScrollBorder,
                                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                                            style = Stroke(
                                                width = 1.4.dp.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                                            )
                                        )
                                    }
                                    MindScrollRiveAsset(
                                        rawResName = "mindy_ui",
                                        artboardName = MindScrollRiveArtboards.UI_SLEEPING_MINI,
                                        viewModelName = "UiIconsVM",
                                        playing = !reducedMotion,
                                        modifier = Modifier.size(16.dp),
                                        fallbackContent = {
                                            UiSleepingMiniFallback(size = 15.dp)
                                        }
                                    )
                                }
                            }
                            Spacer(Modifier.height(MindScrollSpacing.xxs))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = labelColor
                            )
                        }
                    }
                }
            }
        }
    ) {
        if (inspected != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (inspected.second > 0L) {
                        "${inspected.first}: ${TimeFormat.formatDuration(inspected.second)} · ${inspected.third} reels"
                    } else {
                        "${inspected.first}: No activity recorded"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
                Text(
                    text = "Trends →",
                    style = MaterialTheme.typography.labelMedium,
                    color = MindScrollAmber,
                    modifier = Modifier
                        .clip(RoundedCornerShape(MindScrollRadii.pill))
                        .clickable(role = Role.Button) {
                            SoundEffects.play(SoundCue.TAP_SOFT)
                            onDeepDive()
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        if (historicalDayCount == 0) {
            Spacer(Modifier.height(MindScrollSpacing.xxs))
            Text(
                text = "Prior days accumulate automatically via daily rollups.",
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )
        }
    }
}

@Composable
private fun HomeSetupPathCard(
    readiness: CaptureReadiness,
    onOpenSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val steps = remember(readiness) {
        listOf(
            "Consent" to readiness.consentGiven,
            "Collect" to readiness.collectionEnabled,
            "Access" to readiness.accessibilityEnabled,
            "Usage" to readiness.usageAccessEnabled
        )
    }
    val completedCount = steps.count { it.second }.coerceAtLeast(1)
    val reducedMotion = rememberReducedMotion()

    MindScrollCard(
        modifier = modifier,
        elevated = false,
        onClick = onOpenSetup,
        shape = RoundedCornerShape(MindScrollRadii.xl),
        borderColor = MindScrollBorder,
        contentPadding = PaddingValues(MindScrollSpacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Setup path",
                style = MaterialTheme.typography.titleSmall,
                color = MindScrollTextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Surface(
                shape = RoundedCornerShape(MindScrollRadii.pill),
                color = MindScrollAmberContainer
            ) {
                Text(
                    text = "$completedCount/4 filled",
                    style = MaterialTheme.typography.labelSmall,
                    color = MindScrollOnAmberContainer,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
        Spacer(Modifier.height(MindScrollSpacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { idx, (label, unlocked) ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (unlocked) MindScrollLime.copy(alpha = 0.18f) else MindScrollSurfaceElevated,
                        border = BorderStroke(1.5.dp, if (unlocked) MindScrollLime else MindScrollBorder)
                    ) {
                        MindScrollRiveAsset(
                            rawResName = "mindy_ui",
                            artboardName = MindScrollRiveArtboards.UI_LOCK_UNLOCK,
                            viewModelName = "UiIconsVM",
                            playing = !reducedMotion,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(22.dp),
                            bindContent = { vmi ->
                                LaunchedEffect(vmi, unlocked, reducedMotion) {
                                    vmi.setBoolean("unlocked", unlocked)
                                    vmi.setBoolean("reducedMotion", reducedMotion)
                                }
                            },
                            fallbackContent = {
                                UiLockUnlockFallback(unlocked = unlocked, size = 20.dp)
                            }
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unlocked) MindScrollLime else MindScrollTextSecondary
                    )
                }
                if (idx < steps.lastIndex) {
                    val connectorActive = steps[idx].second && steps[idx + 1].second
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 16.dp, start = 4.dp, end = 4.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(MindScrollRadii.pill))
                            .background(if (connectorActive) MindScrollLime else MindScrollBorder)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeAppsSection(
    hasAnyTodayData: Boolean,
    setupComplete: Boolean,
    dashboard: TodayDashboardSnapshot,
    onViewTrends: () -> Unit,
    onOpenStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!hasAnyTodayData) {
        MindScrollStateCard(
            title = if (setupComplete) "Ready for today's apps" else "Finish Android setup",
            message = if (setupComplete) {
                "Open a tracked app to see live time, reels, and dwell bars here."
            } else {
                "Enable Collection, Accessibility, and Usage Access to log locally."
            },
            kind = MindScrollStateKind.EMPTY,
            expression = if (setupComplete) MindyExpression.CURIOUS else MindyExpression.SLEEPY,
            actionLabel = "Open Status & Setup",
            onAction = onOpenStatus,
            modifier = modifier
        )
        return
    }

    var expanded by remember { mutableStateOf(false) }
    val maxDuration = remember(dashboard.appBreakdowns) {
        dashboard.appBreakdowns.maxOfOrNull { it.effectiveDurationMs }?.coerceAtLeast(1L) ?: 1L
    }

    MindScrollExpandableSection(
        title = "Watched apps today",
        badge = "${dashboard.sessionCount} sessions",
        accentColor = MindScrollLime,
        expanded = expanded,
        onToggle = { expanded = !expanded },
        modifier = modifier,
        summaryContent = {
            if (dashboard.appBreakdowns.isEmpty()) {
                Text(
                    text = "${dashboard.scrollCount} scrolls logged today",
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
                    dashboard.appBreakdowns.take(3).forEachIndexed { idx, app ->
                        AppBreakdownRow(
                            app = app,
                            maxDurationMs = maxDuration,
                            accentColor = when (idx) {
                                0 -> MindScrollCoral
                                1 -> MindScrollAmber
                                else -> MindScrollLime
                            }
                        )
                    }
                }
            }
        }
    ) {
        if (dashboard.appBreakdowns.size > 3) {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
                dashboard.appBreakdowns.drop(3).forEach { app ->
                    AppBreakdownRow(
                        app = app,
                        maxDurationMs = maxDuration,
                        accentColor = MindScrollAmber
                    )
                }
            }
            Spacer(Modifier.height(MindScrollSpacing.sm))
        }

        Text(
            text = "${dashboard.scrollCount} scrolls · ${TimeFormat.formatDuration(dashboard.reelDwellMs)} reel dwell",
            style = MaterialTheme.typography.labelMedium,
            color = MindScrollTextSecondary
        )
        Spacer(Modifier.height(MindScrollSpacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
        ) {
            MindScrollSecondaryButton(
                text = "Explore Trends",
                onClick = onViewTrends,
                modifier = Modifier.weight(1f)
            )
            MindScrollSecondaryButton(
                text = "Status & Setup",
                onClick = onOpenStatus,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun AppBreakdownRow(
    app: AppUsageSummary,
    maxDurationMs: Long,
    accentColor: Color
) {
    val progress = (app.effectiveDurationMs.toFloat() / maxDurationMs.toFloat()).coerceIn(0f, 1f)
    val monogram = remember(app.displayName) {
        app.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(34.dp),
            shape = CircleShape,
            color = accentColor.copy(alpha = 0.18f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = monogram,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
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
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MindScrollTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val detail = if (app.reelCount > 0) {
                    "${TimeFormat.formatDuration(app.effectiveDurationMs)} · ${app.reelCount}r"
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
                accentColor = accentColor,
                height = 8.dp
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeTopicsSection(
    topics: TopicDistributionSummary,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    MindScrollExpandableSection(
        title = "Topics",
        badge = if (topics.available) "${topics.totalSamples} samples" else "Unavailable",
        accentColor = if (topics.available) MindScrollLime else MindScrollTextSecondary,
        expanded = expanded,
        onToggle = { expanded = !expanded },
        modifier = modifier,
        summaryContent = {
            if (!topics.available) {
                Text(
                    text = "No readable captions or OCR snippets captured yet today.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    topics.slices.take(4).forEachIndexed { idx, slice ->
                        val pct = (slice.share * 100).toInt()
                        val isUnknown = slice.topic == "Unknown"
                        val accent = when {
                            isUnknown -> MindScrollTextSecondary
                            idx == 0 -> MindScrollAmber
                            idx == 1 -> MindScrollLime
                            else -> MindScrollCoral
                        }
                        Surface(
                            shape = RoundedCornerShape(MindScrollRadii.pill),
                            color = accent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "${slice.topic} $pct%",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    ) {
        if (topics.available) {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
                topics.slices.forEach { slice ->
                    val pct = (slice.share * 100).toInt()
                    val isUnknown = slice.topic == "Unknown"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = slice.topic,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isUnknown) MindScrollTextSecondary else MindScrollTextPrimary,
                            modifier = Modifier.weight(0.42f)
                        )
                        MindScrollProgressBar(
                            progress = slice.share,
                            accentColor = if (isUnknown) MindScrollTextSecondary else MindScrollAmber,
                            height = 6.dp,
                            modifier = Modifier
                                .weight(0.42f)
                                .padding(horizontal = MindScrollSpacing.xs)
                        )
                        Text(
                            text = "$pct% (${slice.count})",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUnknown) MindScrollTextSecondary else MindScrollAmber
                        )
                    }
                }
            }
            Spacer(Modifier.height(MindScrollSpacing.xs))
        }
        Text(
            text = topics.limitationNote,
            style = MaterialTheme.typography.labelSmall,
            color = MindScrollTextSecondary
        )
    }
}

private fun greetingForHour(hour24: Int): String = when (hour24) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Late night"
}
