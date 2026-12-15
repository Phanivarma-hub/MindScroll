package com.dynobyte.mindscroll.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.overlay.BreakCardHelper
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.ConfettiBurstOverlay
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollChip
import com.dynobyte.mindscroll.ui.designsystem.MindScrollDurations
import com.dynobyte.mindscroll.ui.designsystem.MindScrollEasings
import com.dynobyte.mindscroll.ui.designsystem.MindScrollProgressBar
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveArtboards
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveAsset
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSecondaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSprings
import com.dynobyte.mindscroll.ui.designsystem.MindyCoreView
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.designsystem.MindyMascot
import com.dynobyte.mindscroll.ui.designsystem.MindyReactions
import com.dynobyte.mindscroll.ui.designsystem.MindyStrings
import com.dynobyte.mindscroll.ui.designsystem.MindyVectorFallback
import com.dynobyte.mindscroll.ui.designsystem.SleepScheduleEditor
import com.dynobyte.mindscroll.ui.designsystem.UiCheckPopFallback
import com.dynobyte.mindscroll.ui.designsystem.drawSparkFourPoint
import com.dynobyte.mindscroll.ui.designsystem.formatScheduleClock
import com.dynobyte.mindscroll.ui.designsystem.mindScrollStaggerEnter
import com.dynobyte.mindscroll.ui.designsystem.personaCodeFor
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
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
import kotlinx.coroutines.launch

private val PresetRedirections = listOf(
    "5-min walk",
    "Water & stretch",
    "Read a few pages",
    "Listen to music",
    "Quick journal",
    "Message a friend"
)

@Composable
fun GoalsScreen(viewModel: MindScrollViewModel) {
    val dashboard by viewModel.todayDashboard.collectAsStateWithLifecycle()
    val lateNight by viewModel.lateNightSummary.collectAsStateWithLifecycle()
    val multiDayTrends by viewModel.multiDayTrends.collectAsStateWithLifecycle()
    val targetMinutes by viewModel.dailyUsageTargetMinutes.collectAsStateWithLifecycle()
    val bedtimeMinutes by viewModel.bedtimeMinutes.collectAsStateWithLifecycle()
    val wakeupMinutes by viewModel.wakeupMinutes.collectAsStateWithLifecycle()
    val alternatives by viewModel.alternativeActivities.collectAsStateWithLifecycle()
    val personality by viewModel.reminderPersonality.collectAsStateWithLifecycle()
    val humorEnabled by viewModel.humorEnabled.collectAsStateWithLifecycle()

    val sparkStreak by viewModel.sparkStreakSummary.collectAsStateWithLifecycle()
    val totalSparks by viewModel.totalSparks.collectAsStateWithLifecycle()
    val preferredLanguage by viewModel.preferredLanguage.collectAsStateWithLifecycle()
    var showStreakSheet by remember { mutableStateOf(false) }

    val reducedMotion = rememberReducedMotion()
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
                        .clickable(role = Role.Button) { showStreakSheet = true }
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

        // 3. Offline Break Swaps (Tactile chips + collapsible custom entry)
        item {
            OfflineSwapsCard(
                selectedAlternatives = alternatives,
                onToggleAlternative = viewModel::toggleAlternativeActivity,
                onAddAlternative = viewModel::addAlternativeActivity,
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
                        "${TimeFormat.formatDuration(todayDurationMs)} today"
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

        MindScrollProgressBar(
            progress = progress,
            accentColor = when {
                overTarget -> MindScrollCoral
                progress >= 0.85f -> MindScrollAmber
                else -> MindScrollLime
            },
            trackColor = MindScrollBackground,
            height = 8.dp
        )

        Spacer(Modifier.height(MindScrollSpacing.xs))

        Slider(
            value = clampedSliderValue,
            onValueChange = { raw ->
                val snapped = ((raw / 15f).roundToInt() * 15).coerceIn(30, 300)
                if (snapped != targetMinutes) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
        ) {
            MindScrollSecondaryButton(
                text = "-15m",
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onChangeMinutes(targetMinutes - 15)
                    reactionTick++
                },
                enabled = targetMinutes > 15,
                modifier = Modifier.weight(1f)
            )
            MindScrollSecondaryButton(
                text = "+15m",
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onChangeMinutes(targetMinutes + 15)
                    reactionTick++
                },
                enabled = targetMinutes < 480,
                modifier = Modifier.weight(1f)
            )
        }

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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfflineSwapsCard(
    selectedAlternatives: Set<String>,
    onToggleAlternative: (String) -> Unit,
    onAddAlternative: (String) -> String?,
    modifier: Modifier = Modifier
) {
    val allRedirections = remember(selectedAlternatives) {
        (PresetRedirections + selectedAlternatives).distinct()
    }
    var showAddDrawer by remember { mutableStateOf(false) }
    var customInput by remember { mutableStateOf("") }
    var customError by remember { mutableStateOf<String?>(null) }
    var previewPropIndex by remember { mutableIntStateOf(0) }
    var propReplayKey by remember { mutableIntStateOf(0) }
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MindScrollRiveAsset(
                    rawResName = "mindy_break",
                    artboardName = MindScrollRiveArtboards.BREAK_MINDY,
                    viewModelName = "BreakMindyVM",
                    playing = !reducedMotion,
                    replayKey = propReplayKey,
                    modifier = Modifier.size(38.dp),
                    bindContent = { vmi ->
                        LaunchedEffect(vmi, previewPropIndex, propReplayKey, reducedMotion) {
                            vmi.setNumber("prop", previewPropIndex.toFloat())
                            vmi.setBoolean("reducedMotion", reducedMotion)
                            vmi.fireTrigger("enter")
                        }
                    },
                    fallbackContent = {
                        MindyVectorFallback(
                            mood = 10f,
                            size = 36.dp,
                            showPropIndex = previewPropIndex,
                            bobPulse = propReplayKey,
                            reducedMotion = reducedMotion
                        )
                    }
                )
                Text(
                    text = "Offline swap ideas",
                    style = MaterialTheme.typography.titleMedium,
                    color = MindScrollTextPrimary
                )
            }
            Surface(
                shape = RoundedCornerShape(MindScrollRadii.pill),
                color = MindScrollAmberContainer,
                modifier = Modifier
                    .clip(RoundedCornerShape(MindScrollRadii.pill))
                    .clickable(role = Role.Button) { showAddDrawer = !showAddDrawer }
            ) {
                Text(
                    text = if (showAddDrawer) "Close" else "+ Custom",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MindScrollOnAmberContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.sm))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
        ) {
            allRedirections.forEach { item ->
                MindScrollChip(
                    label = item,
                    selected = selectedAlternatives.contains(item),
                    accentColor = MindScrollAmber,
                    onClick = {
                        previewPropIndex = BreakCardHelper.mapActivityToBreakProp(item)
                        propReplayKey++
                        onToggleAlternative(item)
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = showAddDrawer,
            enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically(tween(220)) + fadeIn(tween(180)),
            exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically(tween(180)) + fadeOut(tween(120))
        ) {
            Column(modifier = Modifier.padding(top = MindScrollSpacing.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customInput,
                        onValueChange = {
                            customInput = it.take(40)
                            customError = null
                        },
                        singleLine = true,
                        placeholder = { Text("Add a quick break idea") },
                        colors = goalTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    MindScrollSecondaryButton(
                        text = "Save",
                        onClick = {
                            val error = onAddAlternative(customInput)
                            if (error == null) {
                                customInput = ""
                                showAddDrawer = false
                            } else {
                                customError = error
                            }
                        }
                    )
                }
                if (customError != null) {
                    Spacer(Modifier.height(MindScrollSpacing.xxs))
                    Text(
                        text = customError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollCoral
                    )
                }
            }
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

@Composable
private fun goalTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MindScrollAmber,
    unfocusedBorderColor = MindScrollBorder,
    focusedLabelColor = MindScrollAmber,
    unfocusedLabelColor = MindScrollTextSecondary,
    focusedTextColor = MindScrollTextPrimary,
    unfocusedTextColor = MindScrollTextPrimary
)
