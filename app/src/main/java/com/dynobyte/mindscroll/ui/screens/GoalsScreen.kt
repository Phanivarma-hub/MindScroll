package com.dynobyte.mindscroll.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.intelligence.HabitBaselineUiState
import com.dynobyte.mindscroll.intelligence.MeasurementBaselineSummary
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.ConfettiBurstOverlay
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollDurations
import com.dynobyte.mindscroll.ui.designsystem.MindScrollEasings
import com.dynobyte.mindscroll.ui.designsystem.MindScrollProgressBar
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveArtboards
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveAsset
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSprings
import com.dynobyte.mindscroll.ui.designsystem.MindyCoreView
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.designsystem.MindyMascot
import com.dynobyte.mindscroll.ui.designsystem.MindyReactions
import com.dynobyte.mindscroll.ui.designsystem.MindyStrings
import com.dynobyte.mindscroll.ui.designsystem.SleepScheduleEditor
import com.dynobyte.mindscroll.ui.designsystem.UiCheckPopFallback
import com.dynobyte.mindscroll.ui.designsystem.drawSparkFourPoint
import com.dynobyte.mindscroll.ui.designsystem.formatScheduleClock
import com.dynobyte.mindscroll.ui.designsystem.mindScrollStaggerEnter
import com.dynobyte.mindscroll.ui.designsystem.personaCodeFor
import com.dynobyte.mindscroll.util.SoundCue
import com.dynobyte.mindscroll.util.SoundEffects
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollError
import com.dynobyte.mindscroll.ui.theme.MindScrollErrorContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.TimeFormat
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
fun GoalsScreen(
    viewModel: MindScrollViewModel,
    onOpenBaselineDetail: () -> Unit = {}
) {
    val dashboard by viewModel.todayDashboard.collectAsStateWithLifecycle()
    val lateNight by viewModel.lateNightSummary.collectAsStateWithLifecycle()
    val multiDayTrends by viewModel.multiDayTrends.collectAsStateWithLifecycle()
    val habitBaseline by viewModel.habitBaseline.collectAsStateWithLifecycle()
    val targetMinutes by viewModel.dailyUsageTargetMinutes.collectAsStateWithLifecycle()
    val bedtimeMinutes by viewModel.bedtimeMinutes.collectAsStateWithLifecycle()
    val wakeupMinutes by viewModel.wakeupMinutes.collectAsStateWithLifecycle()
    val personality by viewModel.reminderPersonality.collectAsStateWithLifecycle()
    val humorEnabled by viewModel.humorEnabled.collectAsStateWithLifecycle()

    val sparkStreak by viewModel.sparkStreakSummary.collectAsStateWithLifecycle()
    val totalSparks by viewModel.totalSparks.collectAsStateWithLifecycle()
    val preferredLanguage by viewModel.preferredLanguage.collectAsStateWithLifecycle()
    var showStreakSheet by remember { mutableStateOf(false) }

    val reducedMotion = rememberReducedMotion()
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(isResumed) {
        if (!isResumed) return@LaunchedEffect
        while (isActive) {
            viewModel.refreshLiveUsageTotals()
            delay(1_000L)
        }
    }

    val targetMs = targetMinutes.coerceAtLeast(15) * 60_000L
    val progress = (dashboard.effectiveTotalDurationMs.toFloat() / targetMs.toFloat()).coerceIn(0f, 1f)
    val overTarget = dashboard.effectiveTotalDurationMs > targetMs

    val headerBadge = remember(sparkStreak, multiDayTrends.last7Days, targetMs, preferredLanguage) {
        val activeDays = multiDayTrends.last7Days.filter { it.durationMs > 0L }
        when {
            sparkStreak.brokenFromPriorStreak -> MindyStrings.brokenStreakMessage(preferredLanguage)
            sparkStreak.currentStreak > 0 -> "${sparkStreak.currentStreak}d streak · ${sparkStreak.metDaysInWindow}/${sparkStreak.activeDaysInWindow} met"
            activeDays.isEmpty() -> "Day 1 ready"
            else -> "${sparkStreak.metDaysInWindow}/${sparkStreak.activeDaysInWindow} days met"
        }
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
        // 1. Clean Visual Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .mindScrollStaggerEnter(0, reducedMotion),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Goals",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MindScrollTextPrimary
                )
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = if (sparkStreak.currentStreak > 0) MindScrollAmberContainer else MindScrollLimeContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(MindScrollRadii.pill))
                        .clickable(role = Role.Button) {
                            SoundEffects.play(SoundCue.SHEET_OPEN)
                            showStreakSheet = true
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = MindScrollSpacing.md,
                            vertical = MindScrollSpacing.xs
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Canvas(modifier = Modifier.size(12.dp)) {
                            drawSparkFourPoint(
                                center = center,
                                radius = size.minDimension * 0.48f,
                                color = if (sparkStreak.currentStreak > 0) MindScrollAmber else MindScrollLime
                            )
                        }
                        Text(
                            text = headerBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (sparkStreak.currentStreak > 0) MindScrollOnAmberContainer else MindScrollOnLimeContainer
                        )
                    }
                }
            }
        }

        // 2. Interactive Limits Stage: Target Slider + Live Mindy + Bedtime Strip
        item {
            GoalLimitsHeroCard(
                targetMinutes = targetMinutes,
                todayDurationMs = dashboard.effectiveTotalDurationMs,
                progress = progress,
                overTarget = overTarget,
                bedtimeMinutes = bedtimeMinutes,
                wakeupMinutes = wakeupMinutes,
                personality = personality,
                humorEnabled = humorEnabled,
                nightcapUnlocked = sparkStreak.clearEveningsCount >= 7,
                onChangeMinutes = viewModel::setDailyUsageTargetMinutes,
                onUpdateBedtime = viewModel::setBedtimeMinutes,
                onUpdateWakeup = viewModel::setWakeupMinutes,
                modifier = Modifier.mindScrollStaggerEnter(1, reducedMotion)
            )
        }

        // 3. Interactive Personal Baseline ("Your starting point") Card
        item {
            HabitBaselineCard(
                state = habitBaseline,
                onClick = onOpenBaselineDetail,
                modifier = Modifier.mindScrollStaggerEnter(2, reducedMotion)
            )
        }

        // 4. Gentle Progress / Milestone Card (Real data + tap confetti when intact)
        item {
            GoalMilestoneCard(
                hasLateNight = lateNight.hasData,
                bedtimeMinutes = bedtimeMinutes,
                wakeupMinutes = wakeupMinutes,
                hasTodayData = dashboard.effectiveTotalDurationMs > 0L,
                nightcapUnlocked = sparkStreak.clearEveningsCount >= 7,
                modifier = Modifier.mindScrollStaggerEnter(3, reducedMotion)
            )
        }
    }

    if (showStreakSheet) {
        StreakWeekSheet(
            streakSummary = sparkStreak,
            totalSparks = totalSparks,
            language = preferredLanguage,
            personality = personality,
            onDismiss = { showStreakSheet = false }
        )
    }
}

@Composable
private fun GoalLimitsHeroCard(
    targetMinutes: Int,
    todayDurationMs: Long,
    progress: Float,
    overTarget: Boolean,
    bedtimeMinutes: Int,
    wakeupMinutes: Int,
    personality: String,
    humorEnabled: Boolean,
    nightcapUnlocked: Boolean,
    onChangeMinutes: (Int) -> Unit,
    onUpdateBedtime: (Int) -> Unit,
    onUpdateWakeup: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val haptics = LocalHapticFeedback.current
    var reactionTick by remember { mutableIntStateOf(0) }

    val mindyMood = remember(targetMinutes) {
        when {
            targetMinutes <= 90 -> MindyExpression.EXCITED
            targetMinutes <= 150 -> MindyExpression.HAPPY
            targetMinutes <= 240 -> MindyExpression.CURIOUS
            else -> MindyExpression.SAD
        }
    }
    val heroPose = remember(targetMinutes) {
        when {
            targetMinutes <= 75 -> 2 // tight -> determined
            targetMinutes <= 150 -> 1 // balanced -> proud
            else -> 3 // loose -> relaxed
        }
    }
    val heroMoodScore = remember(targetMinutes) {
        when {
            targetMinutes <= 75 -> 38f
            targetMinutes <= 150 -> 16f
            else -> 6f
        }
    }
    val mindyQuip = remember(targetMinutes, personality, humorEnabled) {
        MindyReactions.goalSliderLine(
            personality = personality,
            humorEnabled = humorEnabled,
            targetMinutes = targetMinutes
        )
    }

    val sliderMin = 30f
    val sliderMax = 300f
    val clampedSliderValue = targetMinutes.coerceIn(30, 300).toFloat()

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
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = MindScrollSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "DAILY TARGET",
                    style = MaterialTheme.typography.labelSmall,
                    color = MindScrollAmber
                )
                AnimatedContent(
                    targetState = targetMinutes,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            val dir = if (targetState >= initialState) 1 else -1
                            (slideInVertically(tween(MindScrollDurations.ODOMETER_ROLL_MS, easing = MindScrollEasings.Standard)) { dir * it / 2 } + fadeIn(tween(110))) togetherWith
                                (slideOutVertically(tween(MindScrollDurations.ODOMETER_ROLL_MS, easing = MindScrollEasings.Standard)) { -dir * it / 2 } + fadeOut(tween(90)))
                        }
                    },
                    label = "goalTargetOdometer"
                ) { mins ->
                    Text(
                        text = formatTargetHoursMinutes(mins),
                        style = MaterialTheme.typography.displayLarge,
                        color = MindScrollTextPrimary
                    )
                }
                Text(
                    text = if (todayDurationMs > 0L) {
                        "${TimeFormat.formatHoursMinutes(todayDurationMs)} today"
                    } else {
                        "No watched time yet today"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (overTarget) MindScrollCoral else MindScrollTextSecondary
                )
            }

            MindyCoreView(
                mood = heroMoodScore,
                size = 90.dp,
                persona = personaCodeFor(personality),
                pose = heroPose,
                nightcap = nightcapUnlocked,
                giggleTick = reactionTick,
                useAvatarFrame = true,
                onTap = { reactionTick++ }
            )
        }

        Spacer(Modifier.height(MindScrollSpacing.sm))

        // Live short Mindy reaction bubble
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(MindScrollRadii.md),
            color = MindScrollSurfaceElevated,
            border = BorderStroke(1.dp, mindyMood.accentColor().copy(alpha = 0.4f))
        ) {
            AnimatedContent(
                targetState = mindyQuip,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        fadeIn(tween(160)) togetherWith fadeOut(tween(100))
                    }
                },
                label = "goalSliderQuip"
            ) { quip ->
                Text(
                    text = quip,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MindScrollTextPrimary,
                    modifier = Modifier.padding(
                        horizontal = MindScrollSpacing.md,
                        vertical = MindScrollSpacing.xs
                    )
                )
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.sm))

        val targetMs = targetMinutes.coerceAtLeast(15) * 60_000L
        val remainingMs = (targetMs - todayDurationMs).coerceAtLeast(0L)
        val overMs = (todayDurationMs - targetMs).coerceAtLeast(0L)
        val remainingProgress = (1f - progress).coerceIn(0f, 1f)
        val warningColor = when {
            overTarget || remainingProgress <= 0.25f -> MindScrollError
            remainingProgress <= 0.60f -> MindScrollCoral
            else -> MindScrollAmber
        }
        val warningTrackColor = when {
            overTarget || remainingProgress <= 0.25f -> MindScrollErrorContainer.copy(alpha = 0.55f)
            remainingProgress <= 0.60f -> MindScrollCoralContainer.copy(alpha = 0.40f)
            else -> MindScrollAmberContainer.copy(alpha = 0.38f)
        }

        val liveDotAlpha = if (!reducedMotion) {
            val pulseTransition = rememberInfiniteTransition(label = "liveCounterDot")
            val alpha by pulseTransition.animateFloat(
                initialValue = 1f,
                targetValue = 0.35f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 950),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "liveCounterDotAlpha"
            )
            alpha
        } else {
            1f
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .graphicsLayer { alpha = liveDotAlpha }
                        .clip(CircleShape)
                        .background(warningColor)
                )
                Text(
                    text = if (overTarget) "Daily limit reached" else "Time left today",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = warningColor
                )
            }
            Text(
                text = if (overTarget) {
                    "${TimeFormat.formatCountdownDuration(overMs)} over"
                } else {
                    val displayRemainingMs = if (remainingMs > 0L) {
                        ((remainingMs + 59_999L) / 60_000L) * 60_000L
                    } else {
                        0L
                    }
                    "${TimeFormat.formatCountdownDuration(displayRemainingMs)} left"
                },
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = warningColor
            )
        }

        Spacer(Modifier.height(MindScrollSpacing.xs))

        MindScrollProgressBar(
            progress = remainingProgress,
            accentColor = warningColor,
            trackColor = warningTrackColor,
            height = 10.dp
        )

        Spacer(Modifier.height(MindScrollSpacing.xs))

        Slider(
            value = clampedSliderValue,
            onValueChange = { raw ->
                val snapped = ((raw / 15f).roundToInt() * 15).coerceIn(30, 300)
                if (snapped != targetMinutes) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    SoundEffects.play(
                        cue = if (snapped % 60 == 0) SoundCue.CHIP_SELECT else SoundCue.TICK
                    )
                    onChangeMinutes(snapped)
                    if (snapped % 60 == 0) reactionTick++
                }
            },
            valueRange = sliderMin..sliderMax,
            steps = ((300 - 30) / 15) - 1,
            colors = SliderDefaults.colors(
                thumbColor = MindScrollAmber,
                activeTrackColor = MindScrollAmber,
                inactiveTrackColor = MindScrollSurfaceElevated,
                activeTickColor = MindScrollAmber.copy(alpha = 0.45f),
                inactiveTickColor = MindScrollBorder
            )
        )

        Spacer(Modifier.height(MindScrollSpacing.md))
        HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
        Spacer(Modifier.height(MindScrollSpacing.sm))

        SleepScheduleEditor(
            bedtimeMinutes = bedtimeMinutes,
            wakeupMinutes = wakeupMinutes,
            onUpdateBedtime = onUpdateBedtime,
            onUpdateWakeup = onUpdateWakeup
        )
    }
}

@Composable
private fun HabitBaselineCard(
    state: HabitBaselineUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (statusLabel, pillBg, pillText) = baselineStatusPill(state)
    val mascotExpression = state.mascotState.toMindyExpression()
    val accent = mascotExpression.accentColor()

    MindScrollCard(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.xl),
        borderColor = accent.copy(alpha = 0.48f),
        onClick = onClick,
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
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = pillBg
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = pillText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "Your starting point",
                    style = MaterialTheme.typography.titleLarge,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = baselineCardCopy(state),
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            MindyMascot(
                expression = mascotExpression,
                size = 64.dp,
                showAccentRing = true,
                ambientFloat = true
            )
        }

        Spacer(Modifier.height(MindScrollSpacing.md))

        if (!state.isEstablished) {
            val totalSteps = state.requiredCalendarDays.coerceAtLeast(1)
            val filledSteps = state.calendarDaysElapsed.coerceIn(0, totalSteps)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(totalSteps) { step ->
                    val active = step < filledSteps
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(8.dp)
                            .clip(RoundedCornerShape(MindScrollRadii.pill))
                            .background(if (active) MindScrollAmber else MindScrollBorder)
                    )
                }
            }

            Spacer(Modifier.height(MindScrollSpacing.xs))

            val requirementHint = buildString {
                append("${state.calendarDaysElapsed}/${state.requiredCalendarDays} days")
                append(" · ${state.validDaysCount}/${state.requiredValidDays} active days")
                if (state.hasWeekendValidDay) {
                    append(" · Weekend ok")
                } else {
                    append(" · Needs 1 weekend day")
                }
            }
            Text(
                text = requirementHint,
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )

            Spacer(Modifier.height(MindScrollSpacing.sm))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                CollectingMetricTile(
                    title = "App usage",
                    value = if (state.provisionalReady) {
                        "${formatBaselineDuration(state.appUsage.provisionalDailyMs ?: 0L)}/day"
                    } else {
                        "Collecting..."
                    },
                    subtitle = if (state.provisionalReady) {
                        "Early estimate"
                    } else {
                        "Shows after 3 active days"
                    },
                    modifier = Modifier.weight(1f)
                )
                CollectingMetricTile(
                    title = "Short-form",
                    value = if (state.provisionalReady) {
                        "${formatBaselineDuration(state.shortForm.provisionalDailyMs ?: 0L)}/day"
                    } else {
                        "Collecting..."
                    },
                    subtitle = if (state.provisionalReady) {
                        val clips = state.shortForm.provisionalDailyCount ?: 0f
                        if (clips > 0f) "Early · ${formatClipsPerDay(clips)}" else "Early estimate"
                    } else {
                        "Reels & Shorts"
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                EstablishedMetricTile(
                    title = "App usage",
                    summary = state.appUsage,
                    modifier = Modifier.weight(1f)
                )
                EstablishedMetricTile(
                    title = "Short-form",
                    summary = state.shortForm,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (state.isEstablished &&
                    (state.appUsage.selectedReductionPct == null || state.shortForm.selectedReductionPct == null)
                ) {
                    "Set your goals →"
                } else {
                    "See your progress →"
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun CollectingMetricTile(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.md),
        color = MindScrollSurfaceElevated,
        border = BorderStroke(1.dp, MindScrollBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(MindScrollSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MindScrollTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollAmber,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EstablishedMetricTile(
    title: String,
    summary: MeasurementBaselineSummary,
    modifier: Modifier = Modifier
) {
    val (trendLabel, trendColor) = measurementFeedbackText(summary)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.md),
        color = MindScrollSurfaceElevated,
        border = BorderStroke(1.dp, MindScrollBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(MindScrollSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MindScrollTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = trendLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = trendColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${formatBaselineDuration(summary.originalDailyMs)}/day",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MindScrollTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = summary.recentRollingAvgMs?.let {
                    "Recent: ${formatBaselineDuration(it)}/day"
                } ?: "Recent: waiting",
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = summary.dailyTargetMs?.let {
                    "Goal: ${formatBaselineDuration(it)} (${summary.selectedReductionPct}% less)"
                } ?: "Goal: not set yet",
                style = MaterialTheme.typography.labelSmall,
                color = if (summary.dailyTargetMs != null) MindScrollAmber else MindScrollTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GoalMilestoneCard(
    hasLateNight: Boolean,
    bedtimeMinutes: Int,
    wakeupMinutes: Int,
    hasTodayData: Boolean,
    nightcapUnlocked: Boolean,
    modifier: Modifier = Modifier
) {
    val boundaryIntact = !hasLateNight && hasTodayData
    var confettiTick by remember { mutableIntStateOf(0) }
    val (mood, title, body, badgeColor) = when {
        boundaryIntact -> Quad(
            MindyExpression.PROUD,
            "Evening boundary intact",
            "Zero sessions during ${formatScheduleClock(bedtimeMinutes)} – ${
                formatScheduleClock(wakeupMinutes)
            } today.",
            MindScrollLime
        )
        else -> Quad(
            MindyExpression.CURIOUS,
            "Zero-guilt targets",
            "Adjust limits anytime — no broken streaks.",
            MindScrollAmber
        )
    }

    Box(modifier = modifier.fillMaxWidth()) {
        MindScrollCard(
            shape = RoundedCornerShape(MindScrollRadii.xl),
            borderColor = badgeColor.copy(alpha = 0.45f),
            soundCue = SoundCue.CELEBRATE,
            onClick = if (boundaryIntact) {
                { confettiTick++ }
            } else {
                null
            },
            contentPadding = PaddingValues(MindScrollSpacing.lg)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                    MindyCoreView(
                        mood = if (boundaryIntact) 10f else 25f,
                        size = 56.dp,
                        pose = 5,
                        nightcap = nightcapUnlocked,
                        giggleTick = confettiTick,
                        useAvatarFrame = true
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MindScrollTextPrimary
                        )
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollTextSecondary
                        )
                    }
                }
                val reduced = rememberReducedMotion()
                MindScrollRiveAsset(
                    rawResName = "mindy_ui",
                    artboardName = MindScrollRiveArtboards.UI_CHECK_POP,
                    viewModelName = "UiIconsVM",
                    playing = !reduced,
                    replayKey = if (boundaryIntact) 1 else 0,
                    modifier = Modifier.size(26.dp),
                    bindContent = { vmi ->
                        LaunchedEffect(vmi, boundaryIntact, reduced) {
                            vmi.setBoolean("checked", boundaryIntact)
                            vmi.setBoolean("reducedMotion", reduced)
                            if (boundaryIntact) vmi.fireTrigger("check")
                        }
                    },
                    fallbackContent = {
                        UiCheckPopFallback(checked = boundaryIntact, size = 24.dp)
                    }
                )
            }
        }
        ConfettiBurstOverlay(
            trigger = confettiTick,
            modifier = Modifier.matchParentSize()
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun formatTargetHoursMinutes(totalMinutes: Int): String {
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return if (h > 0) "${h}h ${m.toString().padStart(2, '0')}m" else "${m}m"
}
