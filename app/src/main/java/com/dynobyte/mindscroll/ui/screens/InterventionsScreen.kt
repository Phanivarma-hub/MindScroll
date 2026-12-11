package com.dynobyte.mindscroll.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.dynobyte.mindscroll.data.NudgeEvent
import com.dynobyte.mindscroll.intelligence.MssBand
import com.dynobyte.mindscroll.interventions.NudgeOutcomes
import com.dynobyte.mindscroll.interventions.NudgeReasons
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollChip
import com.dynobyte.mindscroll.ui.designsystem.MindScrollPrimaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSecondaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.designsystem.MindyMascot
import com.dynobyte.mindscroll.ui.designsystem.mindScrollPressScale
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollOnCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollOnCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLime
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurface
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceHighest
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.TimeFormat
import java.util.Locale

private val NudgeThresholdOptions = listOf(5, 10, 15, 20, 30, 45)
private val NudgeCooldownOptions = listOf(10, 15, 30, 60)
private val QuietStartOptions = listOf(21 to "9 PM", 22 to "10 PM", 23 to "11 PM", 0 to "12 AM")
private val QuietEndOptions = listOf(6 to "6 AM", 7 to "7 AM", 8 to "8 AM", 9 to "9 AM")

private enum class InterventionStatePreview(val label: String) {
    GENTLE("Gentle"),
    PROLONGED("Prolonged"),
    LATE_NIGHT("Late-night")
}

private data class InterventionHeroSpec(
    val expression: MindyExpression,
    val tag: String,
    val headline: String,
    val body: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InterventionsScreen(
    viewModel: MindScrollViewModel,
    onBack: () -> Unit,
    onOpenExitMoments: () -> Unit
) {
    val pendingNudge by viewModel.pendingNudge.collectAsStateWithLifecycle()
    val history by viewModel.nudgeHistory.collectAsStateWithLifecycle()
    val enabled by viewModel.interventionsEnabled.collectAsStateWithLifecycle()
    val thresholdMin by viewModel.nudgeThresholdMinutes.collectAsStateWithLifecycle()
    val cooldownMin by viewModel.nudgeCooldownMinutes.collectAsStateWithLifecycle()
    val quietEnabled by viewModel.quietHoursEnabled.collectAsStateWithLifecycle()
    val quietStart by viewModel.quietHoursStartHour.collectAsStateWithLifecycle()
    val quietEnd by viewModel.quietHoursEndHour.collectAsStateWithLifecycle()
    val snoozedUntilMs by viewModel.nudgeSnoozedUntilMs.collectAsStateWithLifecycle()
    val dashboard by viewModel.todayDashboard.collectAsStateWithLifecycle()
    val lateNight by viewModel.lateNightSummary.collectAsStateWithLifecycle()
    val mindlessScore by viewModel.mindlessScore.collectAsStateWithLifecycle()
    val dailyTargetMinutes by viewModel.dailyUsageTargetMinutes.collectAsStateWithLifecycle()
    val bedtimeHour by viewModel.bedtimeHour.collectAsStateWithLifecycle()
    val alternatives by viewModel.alternativeActivities.collectAsStateWithLifecycle()

    var selectedPreview by remember {
        mutableStateOf(
            if (lateNight.hasData) InterventionStatePreview.LATE_NIGHT
            else InterventionStatePreview.PROLONGED
        )
    }
    var userSelectedPreview by remember { mutableStateOf(false) }

    val snoozedNow = snoozedUntilMs > System.currentTimeMillis()
    val active = pendingNudge
    val targetMs = dailyTargetMinutes.coerceAtLeast(15) * 60_000L
    val usedMs = dashboard.effectiveTotalDurationMs.coerceAtLeast(0L)
    val overCap = usedMs > targetMs
    val capDiffMs = if (overCap) usedMs - targetMs else targetMs - usedMs

    val heroSpec = remember(
        active,
        selectedPreview,
        userSelectedPreview,
        thresholdMin,
        bedtimeHour,
        dashboard.appBreakdowns,
        lateNight.durationMs
    ) {
        if (active != null && !userSelectedPreview) {
            val expr = when (active.triggerReason) {
                NudgeReasons.REEL_PACE -> MindyExpression.SAD
                NudgeReasons.MANUAL_PREVIEW -> MindyExpression.CURIOUS
                else -> if (lateNight.hasData) MindyExpression.VERY_SAD else MindyExpression.SAD
            }
            InterventionHeroSpec(
                expression = expr,
                tag = "LIVE · ${reasonLabel(active.triggerReason).uppercase(Locale.getDefault())}",
                headline = "\"${active.headline}\"",
                body = active.body
            )
        } else {
            val focusApp = active?.let { PackageLabels.label(it.packageName) }
                ?: dashboard.appBreakdowns.firstOrNull()?.displayName
                ?: "your feed"
            when (selectedPreview) {
                InterventionStatePreview.GENTLE -> InterventionHeroSpec(
                    expression = MindyExpression.CURIOUS,
                    tag = "${thresholdMin} min check-in",
                    headline = "\"Quick vibe check — still finding stuff you actually came for?\"",
                    body = "Gentle shoulder tap triggered around ${thresholdMin}m inside $focusApp."
                )
                InterventionStatePreview.PROLONGED -> InterventionHeroSpec(
                    expression = MindyExpression.SAD,
                    tag = "Prolonged loop",
                    headline = "\"You've been scrolling for a while. Still looking for something interesting?\"",
                    body = "When rapid scroll pace or long sessions stack up in $focusApp, Mindy suggests an easy pause."
                )
                InterventionStatePreview.LATE_NIGHT -> InterventionHeroSpec(
                    expression = MindyExpression.VERY_SAD,
                    tag = "Past ${formatClockHour(bedtimeHour)} bedtime",
                    headline = "\"Okay, my brain cells are clocking out. Can we wrap up for tonight?\"",
                    body = if (lateNight.hasData) {
                        "${TimeFormat.formatDuration(lateNight.durationMs)} overlapped your late-night window today. Future-you will thank you tomorrow."
                    } else {
                        "Triggers when watched sessions run past your ${formatClockHour(bedtimeHour)} bedtime target."
                    }
                )
            }
        }
    }

    val topEyebrow = remember(active, selectedPreview, thresholdMin, userSelectedPreview) {
        if (active != null && !userSelectedPreview) {
            "${PackageLabels.label(active.packageName).uppercase(Locale.getDefault())} · LIVE NUDGE"
        } else {
            "NUDGE STATE · ${selectedPreview.label.uppercase(Locale.getDefault())}"
        }
    }

    val swapSuggestion = alternatives.firstOrNull()
    val reducedMotion = rememberReducedMotion()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MindScrollBackground)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            horizontal = MindScrollSpacing.lg,
            vertical = MindScrollSpacing.lg
        ),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.lg)
    ) {
        // 1. Top Contextual Bar + State Preview Switcher
        item {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircleNavButton(
                        contentDescription = "Back",
                        onClick = onBack
                    ) {
                        Text(
                            text = "←",
                            style = MaterialTheme.typography.titleLarge,
                            color = MindScrollTextPrimary
                        )
                    }

                    Text(
                        text = topEyebrow,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MindScrollCoral,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = MindScrollSpacing.xs)
                    )

                    CircleNavButton(
                        contentDescription = "Close",
                        onClick = onBack
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = null,
                            tint = MindScrollTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // 3-State Switcher (Gentle / Prolonged / Late-night)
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
                        InterventionStatePreview.entries.forEach { state ->
                            val selected = selectedPreview == state
                            val interaction = remember { MutableInteractionSource() }
                            val pillShape = RoundedCornerShape(MindScrollRadii.pill)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .mindScrollPressScale(interaction, reducedMotion = reducedMotion)
                                    .clip(pillShape)
                                    .background(if (selected) MindScrollCoral else Color.Transparent)
                                    .clickable(
                                        interactionSource = interaction,
                                        indication = null,
                                        role = Role.Tab,
                                        onClick = {
                                            selectedPreview = state
                                            userSelectedPreview = true
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = state.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (selected) MindScrollOnCoral else MindScrollTextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Hero Mascot Stage + Speech Bubble
        item {
            MindScrollCard(
                shape = RoundedCornerShape(MindScrollRadii.xxl),
                contentPadding = PaddingValues(MindScrollSpacing.lg)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)
                ) {
                    Surface(
                        modifier = Modifier.size(144.dp),
                        shape = CircleShape,
                        color = MindScrollBackground,
                        border = BorderStroke(1.dp, MindScrollBorderSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            MindyMascot(
                                expression = heroSpec.expression,
                                size = 118.dp,
                                ambientFloat = true
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(MindScrollRadii.xl),
                        color = MindScrollSurfaceElevated,
                        border = BorderStroke(1.dp, MindScrollBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(MindScrollSpacing.lg),
                            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(MindScrollRadii.pill),
                                color = MindScrollCoralContainer
                            ) {
                                Text(
                                    text = heroSpec.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MindScrollOnCoralContainer,
                                    modifier = Modifier.padding(
                                        horizontal = MindScrollSpacing.md,
                                        vertical = MindScrollSpacing.xxs
                                    )
                                )
                            }
                            Text(
                                text = heroSpec.headline,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MindScrollTextPrimary
                            )
                            Text(
                                text = heroSpec.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MindScrollTextSecondary
                            )
                        }
                    }
                }
            }
        }

        // 3. Compact 2-Column Live Telemetry Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(MindScrollRadii.xl),
                    color = MindScrollSurface,
                    border = BorderStroke(1.dp, MindScrollBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(MindScrollSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
                    ) {
                        Text(
                            text = "Today's MSS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollTextSecondary
                        )
                        val mssColor = when (mindlessScore.band) {
                            MssBand.CALM -> MindScrollLime
                            MssBand.MODERATE -> MindScrollAmber
                            MssBand.HIGH -> MindScrollCoral
                            MssBand.UNAVAILABLE -> MindScrollTextSecondary
                        }
                        Text(
                            text = "${mindlessScore.score ?: "—"} / 100",
                            style = MaterialTheme.typography.headlineMedium,
                            color = mssColor
                        )
                    }
                }

                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(MindScrollRadii.xl),
                    color = MindScrollSurface,
                    border = BorderStroke(1.dp, MindScrollBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(MindScrollSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
                    ) {
                        Text(
                            text = if (overCap) "Over daily cap" else "Cap remaining",
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollTextSecondary
                        )
                        Text(
                            text = TimeFormat.formatDuration(capDiffMs),
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (overCap) MindScrollCoral else MindScrollAmber
                        )
                    }
                }
            }
        }

        // 4. Thumb-Friendly Action Buttons
        item {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
                Button(
                    onClick = {
                        if (active != null) {
                            viewModel.acceptNudge(active.id)
                        }
                        onOpenExitMoments()
                    },
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MindScrollAmber,
                        contentColor = MindScrollOnAmber
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                ) {
                    Text(
                        text = "Take a 5-min break",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Button(
                    onClick = {
                        if (active != null) {
                            viewModel.acceptNudge(active.id)
                        }
                        onOpenExitMoments()
                    },
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MindScrollLime,
                        contentColor = MindScrollOnLime
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    val swapLabel = if (swapSuggestion != null) {
                        "Switch to $swapSuggestion"
                    } else {
                        "Open an Exit Moment"
                    }
                    Text(
                        text = swapLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = MindScrollSpacing.xxs),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    if (active != null) {
                        OutlinedButton(
                            onClick = { viewModel.snoozeNudge(active.id) },
                            shape = RoundedCornerShape(MindScrollRadii.pill),
                            border = BorderStroke(1.dp, MindScrollBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MindScrollSurface,
                                contentColor = MindScrollTextPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Snooze 15m", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { viewModel.dismissNudge(active.id) },
                            shape = RoundedCornerShape(MindScrollRadii.pill),
                            border = BorderStroke(1.dp, MindScrollBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MindScrollSurface,
                                contentColor = MindScrollTextSecondary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Dismiss", style = MaterialTheme.typography.labelMedium)
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                userSelectedPreview = false
                                viewModel.triggerPreviewNudge()
                            },
                            shape = RoundedCornerShape(MindScrollRadii.pill),
                            border = BorderStroke(1.dp, MindScrollBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MindScrollSurface,
                                contentColor = MindScrollTextPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Preview Live Nudge", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = if (snoozedNow) viewModel::clearNudgeSnooze else onBack,
                            shape = RoundedCornerShape(MindScrollRadii.pill),
                            border = BorderStroke(1.dp, MindScrollBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MindScrollSurface,
                                contentColor = MindScrollTextSecondary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (snoozedNow) "Resume Nudges" else "Back to Home",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        // 5. Rate Limits & Quiet Hours Controls
        item {
            MindScrollCard(shape = RoundedCornerShape(MindScrollRadii.xxl)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = MindScrollSpacing.sm)
                    ) {
                        Text(
                            text = "Live nudges enabled",
                            style = MaterialTheme.typography.titleMedium,
                            color = MindScrollTextPrimary
                        )
                        Text(
                            text = "Posts a dismissible local notification when collection is ON.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollTextSecondary
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = viewModel::setInterventionsEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MindScrollOnAmber,
                            checkedTrackColor = MindScrollAmber,
                            uncheckedThumbColor = MindScrollTextSecondary,
                            uncheckedTrackColor = MindScrollSurfaceHighest,
                            uncheckedBorderColor = MindScrollBorder
                        )
                    )
                }

                if (snoozedNow) {
                    Spacer(Modifier.height(MindScrollSpacing.sm))
                    Text(
                        text = "Nudges snoozed until ${TimeFormat.formatClock(snoozedUntilMs)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollAmber
                    )
                    Spacer(Modifier.height(MindScrollSpacing.xxs))
                    MindScrollSecondaryButton(
                        text = "Resume Nudges Now",
                        onClick = viewModel::clearNudgeSnooze,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(MindScrollSpacing.md))
                Text(
                    text = "Trigger after session length",
                    style = MaterialTheme.typography.labelMedium,
                    color = MindScrollTextSecondary
                )
                Spacer(Modifier.height(MindScrollSpacing.xxs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    NudgeThresholdOptions.forEach { min ->
                        MindScrollChip(
                            label = "${min}m",
                            selected = thresholdMin == min,
                            onClick = { viewModel.setNudgeThresholdMinutes(min) }
                        )
                    }
                }

                Spacer(Modifier.height(MindScrollSpacing.md))
                Text(
                    text = "Minimum cooldown between nudges",
                    style = MaterialTheme.typography.labelMedium,
                    color = MindScrollTextSecondary
                )
                Spacer(Modifier.height(MindScrollSpacing.xxs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    NudgeCooldownOptions.forEach { min ->
                        MindScrollChip(
                            label = "${min}m",
                            selected = cooldownMin == min,
                            accentColor = MindScrollLime,
                            onClick = { viewModel.setNudgeCooldownMinutes(min) }
                        )
                    }
                }

                Spacer(Modifier.height(MindScrollSpacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = MindScrollSpacing.sm)
                    ) {
                        Text(
                            text = "Quiet hours",
                            style = MaterialTheme.typography.titleSmall,
                            color = MindScrollTextPrimary
                        )
                        Text(
                            text = "Pause automatic nudges overnight.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollTextSecondary
                        )
                    }
                    Switch(
                        checked = quietEnabled,
                        onCheckedChange = viewModel::setQuietHoursEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MindScrollOnAmber,
                            checkedTrackColor = MindScrollAmber,
                            uncheckedThumbColor = MindScrollTextSecondary,
                            uncheckedTrackColor = MindScrollSurfaceHighest,
                            uncheckedBorderColor = MindScrollBorder
                        )
                    )
                }

                if (quietEnabled) {
                    Spacer(Modifier.height(MindScrollSpacing.xs))
                    Text(
                        text = "Quiet starts",
                        style = MaterialTheme.typography.labelSmall,
                        color = MindScrollTextSecondary
                    )
                    Spacer(Modifier.height(MindScrollSpacing.xxs))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                    ) {
                        QuietStartOptions.forEach { (hour, label) ->
                            MindScrollChip(
                                label = label,
                                selected = quietStart == hour,
                                onClick = { viewModel.setQuietHoursStartHour(hour) }
                            )
                        }
                    }

                    Spacer(Modifier.height(MindScrollSpacing.xs))
                    Text(
                        text = "Quiet ends",
                        style = MaterialTheme.typography.labelSmall,
                        color = MindScrollTextSecondary
                    )
                    Spacer(Modifier.height(MindScrollSpacing.xxs))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                    ) {
                        QuietEndOptions.forEach { (hour, label) ->
                            MindScrollChip(
                                label = label,
                                selected = quietEnd == hour,
                                accentColor = MindScrollLime,
                                onClick = { viewModel.setQuietHoursEndHour(hour) }
                            )
                        }
                    }
                }
            }
        }

        // 6. Nudge history & feedback
        item {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)) {
                Text(
                    text = "Nudge history (${history.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = "Stored locally in Room (24h retention). Rate past nudges to help tune frequency.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }
        }

        if (history.isEmpty()) {
            item {
                MindScrollCard(shape = RoundedCornerShape(MindScrollRadii.xl)) {
                    Text(
                        text = "No nudges logged in the last 24 hours.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MindScrollTextSecondary
                    )
                }
            }
        } else {
            items(history, key = { it.id }) { event ->
                NudgeHistoryRow(
                    event = event,
                    onHelpful = { viewModel.markNudgeFeedback(event.id, helpful = true) },
                    onNotHelpful = { viewModel.markNudgeFeedback(event.id, helpful = false) }
                )
            }
        }
    }
}

@Composable
private fun CircleNavButton(
    contentDescription: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotion()
    Surface(
        modifier = Modifier
            .size(44.dp)
            .mindScrollPressScale(interaction, reducedMotion = reducedMotion)
            .clip(CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            ),
        shape = CircleShape,
        color = MindScrollSurface,
        border = BorderStroke(1.dp, MindScrollBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
fun LiveNudgeCard(
    nudge: NudgeEvent,
    onAccept: () -> Unit,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit
) {
    val expr = when (nudge.triggerReason) {
        NudgeReasons.REEL_PACE -> MindyExpression.SAD
        NudgeReasons.MANUAL_PREVIEW -> MindyExpression.CURIOUS
        else -> MindyExpression.SAD
    }
    MindScrollCard(
        elevated = true,
        shape = RoundedCornerShape(MindScrollRadii.xxl),
        borderColor = MindScrollCoral.copy(alpha = 0.55f),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
        ) {
            MindyMascot(
                expression = expr,
                size = 56.dp,
                showAccentRing = true
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = reasonLabel(nudge.triggerReason) + " · " + PackageLabels.label(nudge.packageName),
                    style = MaterialTheme.typography.labelSmall,
                    color = MindScrollCoral
                )
                Text(
                    text = nudge.headline,
                    style = MaterialTheme.typography.titleMedium,
                    color = MindScrollTextPrimary
                )
            }
        }
        Spacer(Modifier.height(MindScrollSpacing.xs))
        Text(
            text = nudge.body,
            style = MaterialTheme.typography.bodyMedium,
            color = MindScrollTextSecondary
        )
        Spacer(Modifier.height(MindScrollSpacing.md))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
        ) {
            MindScrollPrimaryButton(
                text = "Accept break",
                onClick = onAccept,
                modifier = Modifier.weight(1f)
            )
            MindScrollSecondaryButton(
                text = "Snooze 15m",
                onClick = onSnooze,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Dismiss",
                    style = MaterialTheme.typography.labelMedium,
                    color = MindScrollTextSecondary
                )
            }
        }
    }
}

@Composable
private fun NudgeHistoryRow(
    event: NudgeEvent,
    onHelpful: () -> Unit,
    onNotHelpful: () -> Unit
) {
    val outcomeColor = when (event.outcome) {
        NudgeOutcomes.ACCEPTED, NudgeOutcomes.HELPFUL -> MindScrollLime
        NudgeOutcomes.SNOOZED, NudgeOutcomes.PENDING -> MindScrollAmber
        NudgeOutcomes.NOT_HELPFUL -> MindScrollCoral
        else -> MindScrollTextSecondary
    }

    MindScrollCard(shape = RoundedCornerShape(MindScrollRadii.xl)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = MindScrollSpacing.xs)
            ) {
                Text(
                    text = event.headline,
                    style = MaterialTheme.typography.titleSmall,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = "${PackageLabels.label(event.packageName)} · ${TimeFormat.formatDateTime(event.triggeredAtMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }
            OutcomePill(label = event.outcome, color = outcomeColor)
        }
        if (event.outcome != NudgeOutcomes.HELPFUL && event.outcome != NudgeOutcomes.NOT_HELPFUL) {
            Spacer(Modifier.height(MindScrollSpacing.xs))
            Row(horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
                MindScrollChip(
                    label = "Helpful",
                    selected = false,
                    accentColor = MindScrollLime,
                    onClick = onHelpful
                )
                MindScrollChip(
                    label = "Too frequent",
                    selected = false,
                    accentColor = MindScrollCoral,
                    onClick = onNotHelpful
                )
            }
        }
    }
}

@Composable
private fun OutcomePill(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(MindScrollRadii.pill),
        color = MindScrollBackground,
        border = BorderStroke(1.dp, MindScrollBorderSubtle)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(
                horizontal = MindScrollSpacing.xs,
                vertical = MindScrollSpacing.xxs
            )
        )
    }
}

private fun reasonLabel(reason: String): String = when (reason) {
    NudgeReasons.REEL_PACE -> "Reel pace"
    NudgeReasons.MANUAL_PREVIEW -> "Preview"
    else -> "Session length"
}

private fun formatClockHour(hour24: Int): String {
    val h = hour24.coerceIn(0, 23)
    return when {
        h == 0 -> "12:00 AM"
        h < 12 -> "$h:00 AM"
        h == 12 -> "12:00 PM"
        else -> "${h - 12}:00 PM"
    }
}
