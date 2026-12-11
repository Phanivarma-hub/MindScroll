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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollChip
import com.dynobyte.mindscroll.ui.designsystem.MindScrollProgressBar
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
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurface
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceHighest
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.TimeFormat
import kotlin.math.roundToInt

private val GoalBedtimeOptions = listOf(
    21 to "9:00 PM",
    22 to "10:00 PM",
    23 to "11:00 PM",
    0 to "12:00 AM",
    1 to "1:00 AM",
    2 to "2:00 AM"
)

private val PresetRedirections = listOf(
    "5-min walk",
    "Water & stretch",
    "Read a few pages",
    "Listen to music",
    "Quick journal",
    "Message a friend"
)

private val GoalPersonalityOptions = listOf("Supportive", "Sarcastic", "Minimal")
private val GoalFrequencyOptions = listOf("Gentle", "Balanced", "Proactive")
private val GoalLanguageOptions = listOf(
    "English",
    "English + Hinglish",
    "Hindi",
    "Telugu",
    "Tamil"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalsScreen(viewModel: MindScrollViewModel) {
    val dashboard by viewModel.todayDashboard.collectAsStateWithLifecycle()
    val lateNight by viewModel.lateNightSummary.collectAsStateWithLifecycle()
    val multiDayTrends by viewModel.multiDayTrends.collectAsStateWithLifecycle()
    val targetMinutes by viewModel.dailyUsageTargetMinutes.collectAsStateWithLifecycle()
    val bedtimeHour by viewModel.bedtimeHour.collectAsStateWithLifecycle()
    val watchedEnabled by viewModel.watchedEnabled.collectAsStateWithLifecycle()
    val customPackages by viewModel.customPackages.collectAsStateWithLifecycle()
    val alternatives by viewModel.alternativeActivities.collectAsStateWithLifecycle()
    val personality by viewModel.reminderPersonality.collectAsStateWithLifecycle()
    val frequency by viewModel.reminderFrequency.collectAsStateWithLifecycle()
    val language by viewModel.preferredLanguage.collectAsStateWithLifecycle()
    val humorEnabled by viewModel.humorEnabled.collectAsStateWithLifecycle()
    val exitMomentsDismissedCount by viewModel.exitMomentsDismissedCount.collectAsStateWithLifecycle()

    var customPkgInput by remember { mutableStateOf("") }
    var customPkgError by remember { mutableStateOf<String?>(null) }

    var customActivityInput by remember { mutableStateOf("") }
    var customActivityError by remember { mutableStateOf<String?>(null) }

    var showBedtimePicker by remember { mutableStateOf(false) }

    val targetMs = targetMinutes.coerceAtLeast(15) * 60_000L
    val progress = (dashboard.effectiveTotalDurationMs.toFloat() / targetMs.toFloat()).coerceIn(0f, 1f)
    val overTarget = dashboard.effectiveTotalDurationMs > targetMs

    val headerBadge = remember(multiDayTrends.last7Days, targetMs) {
        val activeDays = multiDayTrends.last7Days.filter { it.durationMs > 0L }
        if (activeDays.isEmpty()) {
            "Day 1 ready"
        } else {
            val metDays = activeDays.count { it.durationMs <= targetMs }
            "$metDays / ${activeDays.size} days met"
        }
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
        // 1. Stitch Editorial Header
        item {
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
                        text = "Goals",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MindScrollTextPrimary
                    )
                    Text(
                        text = "Flexible targets. Zero guilt streaks.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollTextSecondary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = MindScrollLimeContainer
                ) {
                    Text(
                        text = headerBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MindScrollOnLimeContainer,
                        modifier = Modifier.padding(
                            horizontal = MindScrollSpacing.md,
                            vertical = MindScrollSpacing.xs
                        )
                    )
                }
            }
        }

        // 2. Interactive Daily Target Card with Live Mindy Slider Reaction
        item {
            StitchDailyTargetSliderCard(
                targetMinutes = targetMinutes,
                todayDurationMs = dashboard.effectiveTotalDurationMs,
                progress = progress,
                overTarget = overTarget,
                onChangeMinutes = viewModel::setDailyUsageTargetMinutes
            )
        }

        // 3. Bedtime & Wind-Down Window
        item {
            StitchBedtimeCard(
                bedtimeHour = bedtimeHour,
                expanded = showBedtimePicker,
                onToggleExpand = { showBedtimePicker = !showBedtimePicker },
                onSelectHour = { hour ->
                    viewModel.setBedtimeHour(hour)
                    showBedtimePicker = false
                }
            )
        }

        // 4. Tracked Apps with Stitch Switch Toggles + Custom Package Add
        item {
            val allPackages = (WatchedApps.DEFAULT_PACKAGES + customPackages).toList()
            val usageByPkg = remember(dashboard.appBreakdowns) {
                dashboard.appBreakdowns.associateBy { it.packageName }
            }

            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tracked apps",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MindScrollTextPrimary
                    )
                    Text(
                        text = "${watchedEnabled.size} active",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MindScrollAmber
                    )
                }

                allPackages.forEach { pkg ->
                    val isSelected = watchedEnabled.contains(pkg)
                    val isCustom = !WatchedApps.isDefaultPackage(pkg)
                    val usedToday = usageByPkg[pkg]?.effectiveDurationMs ?: 0L
                    val subtitle = if (usedToday > 0L) {
                        "${TimeFormat.formatDuration(usedToday)} used today · $pkg"
                    } else {
                        pkg
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(MindScrollRadii.xl),
                        color = MindScrollSurface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) MindScrollBorder else MindScrollBorderSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = MindScrollSpacing.lg,
                                    vertical = MindScrollSpacing.md
                                ),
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
                                    text = PackageLabels.label(pkg),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MindScrollTextPrimary
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MindScrollTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
                            ) {
                                if (isCustom) {
                                    IconButton(onClick = { viewModel.removeCustomPackage(pkg) }) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Remove $pkg",
                                            tint = MindScrollCoral
                                        )
                                    }
                                }
                                Switch(
                                    checked = isSelected,
                                    onCheckedChange = { viewModel.toggleWatched(pkg) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = MindScrollOnAmber,
                                        checkedTrackColor = MindScrollAmber,
                                        uncheckedThumbColor = MindScrollTextSecondary,
                                        uncheckedTrackColor = MindScrollSurfaceHighest,
                                        uncheckedBorderColor = MindScrollBorder
                                    )
                                )
                            }
                        }
                    }
                }

                MindScrollCard(shape = RoundedCornerShape(MindScrollRadii.xl)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = customPkgInput,
                            onValueChange = {
                                customPkgInput = it
                                customPkgError = null
                            },
                            singleLine = true,
                            placeholder = { Text("Add package (e.g. com.example.app)") },
                            colors = goalTextFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        MindScrollSecondaryButton(
                            text = "Add",
                            onClick = {
                                val error = viewModel.addCustomPackage(customPkgInput)
                                if (error == null) {
                                    customPkgInput = ""
                                } else {
                                    customPkgError = error
                                }
                            }
                        )
                    }
                    if (customPkgError != null) {
                        Spacer(Modifier.height(MindScrollSpacing.xxs))
                        Text(
                            text = customPkgError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollCoral
                        )
                    }
                }
            }
        }

        // 5. Offline Swap Ideas (Solid Amber Selected Pills matching Stitch)
        item {
            val allRedirections = (PresetRedirections + alternatives).distinct()
            val reducedMotion = rememberReducedMotion()

            MindScrollCard(
                elevated = true,
                shape = RoundedCornerShape(MindScrollRadii.xxl),
                contentPadding = PaddingValues(MindScrollSpacing.lg)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Offline swap ideas",
                        style = MaterialTheme.typography.titleLarge,
                        color = MindScrollTextPrimary
                    )
                    Text(
                        text = "Shown in nudges",
                        style = MaterialTheme.typography.labelSmall,
                        color = MindScrollAmber
                    )
                }
                Spacer(Modifier.height(MindScrollSpacing.sm))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    allRedirections.forEach { item ->
                        val selected = alternatives.contains(item)
                        val interaction = remember { MutableInteractionSource() }
                        val shape = RoundedCornerShape(MindScrollRadii.pill)
                        Surface(
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .mindScrollPressScale(interaction, reducedMotion = reducedMotion)
                                .clip(shape)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    role = Role.Checkbox,
                                    onClick = { viewModel.toggleAlternativeActivity(item) }
                                ),
                            shape = shape,
                            color = if (selected) MindScrollAmber else MindScrollSurface,
                            border = if (selected) null else BorderStroke(1.dp, MindScrollBorder)
                        ) {
                            Box(
                                modifier = Modifier.padding(
                                    horizontal = MindScrollSpacing.md,
                                    vertical = MindScrollSpacing.xs
                                ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = item,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MindScrollOnAmber else MindScrollTextPrimary
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(MindScrollSpacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customActivityInput,
                        onValueChange = {
                            customActivityInput = it.take(40)
                            customActivityError = null
                        },
                        singleLine = true,
                        placeholder = { Text("Add a quick break idea") },
                        colors = goalTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    MindScrollSecondaryButton(
                        text = "Save",
                        onClick = {
                            val error = viewModel.addAlternativeActivity(customActivityInput)
                            if (error == null) {
                                customActivityInput = ""
                            } else {
                                customActivityError = error
                            }
                        }
                    )
                }
                if (customActivityError != null) {
                    Spacer(Modifier.height(MindScrollSpacing.xxs))
                    Text(
                        text = customActivityError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollCoral
                    )
                }
            }
        }

        // 6. Nudge, Humor & Regional Language Preferences
        item {
            MindScrollCard(shape = RoundedCornerShape(MindScrollRadii.xxl)) {
                Text(
                    text = "Nudge, humor & language",
                    style = MaterialTheme.typography.titleLarge,
                    color = MindScrollTextPrimary
                )
                Spacer(Modifier.height(MindScrollSpacing.sm))
                Text(
                    text = "Mindy tone",
                    style = MaterialTheme.typography.labelMedium,
                    color = MindScrollTextSecondary
                )
                Spacer(Modifier.height(MindScrollSpacing.xxs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    GoalPersonalityOptions.forEach { option ->
                        MindScrollChip(
                            label = option,
                            selected = personality == option,
                            onClick = { viewModel.setReminderPersonality(option) }
                        )
                    }
                }

                Spacer(Modifier.height(MindScrollSpacing.sm))
                Text(
                    text = "Nudge frequency",
                    style = MaterialTheme.typography.labelMedium,
                    color = MindScrollTextSecondary
                )
                Spacer(Modifier.height(MindScrollSpacing.xxs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    GoalFrequencyOptions.forEach { option ->
                        MindScrollChip(
                            label = option,
                            selected = frequency == option,
                            onClick = { viewModel.setReminderFrequency(option) }
                        )
                    }
                }

                Spacer(Modifier.height(MindScrollSpacing.sm))
                Text(
                    text = "Content language",
                    style = MaterialTheme.typography.labelMedium,
                    color = MindScrollTextSecondary
                )
                Spacer(Modifier.height(MindScrollSpacing.xxs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    GoalLanguageOptions.forEach { option ->
                        MindScrollChip(
                            label = option,
                            selected = language == option,
                            accentColor = MindScrollLime,
                            onClick = { viewModel.setPreferredLanguage(option) }
                        )
                    }
                }

                Spacer(Modifier.height(MindScrollSpacing.sm))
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
                            text = "Playful humor",
                            style = MaterialTheme.typography.titleSmall,
                            color = MindScrollTextPrimary
                        )
                        Text(
                            text = "Include lighthearted streaks in Mindy's feedback (never shaming).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollTextSecondary
                        )
                    }
                    Switch(
                        checked = humorEnabled,
                        onCheckedChange = viewModel::setHumorEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MindScrollOnAmber,
                            checkedTrackColor = MindScrollAmber,
                            uncheckedThumbColor = MindScrollTextSecondary,
                            uncheckedTrackColor = MindScrollSurfaceHighest,
                            uncheckedBorderColor = MindScrollBorder
                        )
                    )
                }
            }
        }

        // 7. Gentle Progress / Milestone Card (Real data only)
        item {
            StitchMilestoneProgressCard(
                exitMomentsDismissedCount = exitMomentsDismissedCount,
                hasLateNight = lateNight.hasData,
                bedtimeHour = bedtimeHour,
                hasTodayData = dashboard.effectiveTotalDurationMs > 0L
            )
        }
    }
}

@Composable
private fun StitchDailyTargetSliderCard(
    targetMinutes: Int,
    todayDurationMs: Long,
    progress: Float,
    overTarget: Boolean,
    onChangeMinutes: (Int) -> Unit
) {
    val (mindyMood, reactionText, reactionColor) = remember(targetMinutes) {
        when {
            targetMinutes <= 120 -> Triple(MindyExpression.EXCITED, "Ambitious! Love it", MindScrollLime)
            targetMinutes <= 210 -> Triple(MindyExpression.HAPPY, "Sweet spot!", MindScrollAmber)
            else -> Triple(MindyExpression.CURIOUS, "Chill & realistic", MindScrollTextSecondary)
        }
    }
    val sliderMin = 30f
    val sliderMax = 300f
    val clampedSliderValue = targetMinutes.coerceIn(30, 300).toFloat()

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
                    text = "Daily screen-time target",
                    style = MaterialTheme.typography.labelSmall,
                    color = MindScrollAmber
                )
                Text(
                    text = formatTargetHoursMinutes(targetMinutes),
                    style = MaterialTheme.typography.displaySmall,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = if (todayDurationMs > 0L) {
                        "${TimeFormat.formatDuration(todayDurationMs)} watched today"
                    } else {
                        "No watched usage logged yet today"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }

            MindyMascot(
                expression = mindyMood,
                size = 80.dp,
                ambientFloat = true
            )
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
            height = 6.dp
        )

        Spacer(Modifier.height(MindScrollSpacing.sm))

        Slider(
            value = clampedSliderValue,
            onValueChange = { raw ->
                val snapped = ((raw / 15f).roundToInt() * 15).coerceIn(30, 300)
                if (snapped != targetMinutes) {
                    onChangeMinutes(snapped)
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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "30m",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MindScrollTextSecondary
            )
            Text(
                text = reactionText,
                style = MaterialTheme.typography.labelSmall,
                color = reactionColor
            )
            Text(
                text = "5h 00m",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MindScrollTextSecondary
            )
        }

        Spacer(Modifier.height(MindScrollSpacing.sm))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
        ) {
            MindScrollSecondaryButton(
                text = "-15m",
                onClick = { onChangeMinutes(targetMinutes - 15) },
                enabled = targetMinutes > 15,
                modifier = Modifier.weight(1f)
            )
            MindScrollSecondaryButton(
                text = "+15m",
                onClick = { onChangeMinutes(targetMinutes + 15) },
                enabled = targetMinutes < 480,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StitchBedtimeCard(
    bedtimeHour: Int,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectHour: (Int) -> Unit
) {
    val label = GoalBedtimeOptions.firstOrNull { it.first == bedtimeHour }?.second
        ?: formatBedtimeHour(bedtimeHour)

    MindScrollCard(
        shape = RoundedCornerShape(MindScrollRadii.xl),
        onClick = onToggleExpand,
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
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MindScrollCoralContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(MindScrollCoral)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Preferred bedtime",
                        style = MaterialTheme.typography.titleMedium,
                        color = MindScrollTextPrimary
                    )
                    Text(
                        text = "Tap to adjust · tracks late-night through 6 AM",
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollTextSecondary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(MindScrollRadii.pill),
                color = MindScrollSurfaceElevated,
                border = BorderStroke(1.dp, MindScrollBorder)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    color = MindScrollAmber,
                    modifier = Modifier.padding(
                        horizontal = MindScrollSpacing.md,
                        vertical = MindScrollSpacing.xs
                    )
                )
            }
        }

        if (expanded) {
            Spacer(Modifier.height(MindScrollSpacing.md))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                GoalBedtimeOptions.forEach { (hour, optionLabel) ->
                    MindScrollChip(
                        label = optionLabel,
                        selected = bedtimeHour == hour,
                        accentColor = MindScrollLime,
                        onClick = { onSelectHour(hour) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StitchMilestoneProgressCard(
    exitMomentsDismissedCount: Int,
    hasLateNight: Boolean,
    bedtimeHour: Int,
    hasTodayData: Boolean
) {
    val (mood, title, body, badgeColor) = when {
        exitMomentsDismissedCount > 0 -> Quad(
            MindyExpression.EXCITED,
            "Mindful pauses logged",
            "$exitMomentsDismissedCount Exit Moment break(s) completed — calm habits stacking up.",
            MindScrollLime
        )
        !hasLateNight && hasTodayData -> Quad(
            MindyExpression.HAPPY,
            "Evening boundary intact",
            "Zero late-night sessions past ${formatBedtimeHour(bedtimeHour)} today.",
            MindScrollLime
        )
        else -> Quad(
            MindyExpression.CURIOUS,
            "Zero-guilt progress",
            "Targets stay flexible anytime — no broken streaks or shame counters.",
            MindScrollAmber
        )
    }

    MindScrollCard(
        shape = RoundedCornerShape(MindScrollRadii.xl),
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
                MindyMascot(expression = mood, size = 48.dp)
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
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = title,
                tint = badgeColor
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun formatTargetHoursMinutes(totalMinutes: Int): String {
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return if (h > 0) "${h}h ${m.toString().padStart(2, '0')}m" else "${m}m"
}

private fun formatBedtimeHour(hour24: Int): String {
    val h = hour24.coerceIn(0, 23)
    return when {
        h == 0 -> "12:00 AM"
        h < 12 -> "$h:00 AM"
        h == 12 -> "12:00 PM"
        else -> "${h - 12}:00 PM"
    }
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
