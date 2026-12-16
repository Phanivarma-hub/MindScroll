package com.dynobyte.mindscroll.ui.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollOnCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurface
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.SoundCue
import com.dynobyte.mindscroll.util.SoundEffects

private const val MINUTES_PER_DAY = 24 * 60

private val BedtimeQuickPicks = listOf(
    21 * 60 + 30,
    22 * 60,
    22 * 60 + 30,
    23 * 60,
    23 * 60 + 30,
    0,
    1 * 60
)

private val WakeupQuickPicks = listOf(
    5 * 60,
    5 * 60 + 30,
    6 * 60,
    6 * 60 + 30,
    7 * 60,
    7 * 60 + 30,
    8 * 60,
    9 * 60
)

private enum class SleepPickerTarget {
    BEDTIME,
    WAKEUP
}

/**
 * Formats a minute-of-day (0..1439) into a 12-hour consumer clock string, e.g. "11:00 PM" or "6:30 AM".
 */
fun formatScheduleClock(minutesOfDay: Int): String {
    val safe = ((minutesOfDay % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
    val hour24 = safe / 60
    val minute = safe % 60
    val suffix = if (hour24 < 12) "AM" else "PM"
    val hour12 = when (val mod = hour24 % 12) {
        0 -> 12
        else -> mod
    }
    return "$hour12:${minute.toString().padStart(2, '0')} $suffix"
}

/**
 * Formats a minute-of-day (0..1439) into a compact 12-hour string, e.g. "11 PM", "11:30 PM", "6 AM", "6:15 AM".
 */
fun formatScheduleCompact(minutesOfDay: Int): String {
    val safe = ((minutesOfDay % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
    val hour24 = safe / 60
    val minute = safe % 60
    val suffix = if (hour24 < 12) "AM" else "PM"
    val hour12 = when (val mod = hour24 % 12) {
        0 -> 12
        else -> mod
    }
    return if (minute == 0) {
        "$hour12 $suffix"
    } else {
        "$hour12:${minute.toString().padStart(2, '0')} $suffix"
    }
}

/**
 * Formats the duration between [bedtimeMinutes] and [wakeupMinutes] across midnight or same-day.
 */
fun sleepWindowDurationLabel(bedtimeMinutes: Int, wakeupMinutes: Int): String {
    val bed = ((bedtimeMinutes % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
    val wake = ((wakeupMinutes % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
    val diff = (wake - bed + MINUTES_PER_DAY) % MINUTES_PER_DAY
    if (diff == 0) return "0m"
    val hours = diff / 60
    val mins = diff % 60
    return when {
        hours > 0 && mins > 0 -> "${hours}h ${mins}m"
        hours > 0 -> "${hours}h"
        else -> "${mins}m"
    }
}

/**
 * Interactive Sleep Schedule selector displaying customizable Bedtime and Wake-up tiles and
 * opening a custom dark-charcoal time picker dialog on tap.
 */
@Composable
fun SleepScheduleEditor(
    bedtimeMinutes: Int,
    wakeupMinutes: Int,
    onUpdateBedtime: (Int) -> Unit,
    onUpdateWakeup: (Int) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Sleep schedule",
    bedtimeAccent: Color = MindScrollCoral,
    wakeupAccent: Color = MindScrollLime,
    pillContainerColor: Color = MindScrollCoralContainer,
    pillContentColor: Color = MindScrollOnCoralContainer
) {
    var editingTarget by remember { mutableStateOf<SleepPickerTarget?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MindScrollTextPrimary
            )
            Surface(
                shape = RoundedCornerShape(MindScrollRadii.pill),
                color = pillContainerColor
            ) {
                Text(
                    text = "${formatScheduleClock(bedtimeMinutes)} – ${formatScheduleClock(wakeupMinutes)} · ${
                        sleepWindowDurationLabel(bedtimeMinutes, wakeupMinutes)
                    }",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = pillContentColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.xs))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
        ) {
            ScheduleTimeTile(
                label = "BEDTIME",
                formattedTime = formatScheduleClock(bedtimeMinutes),
                accentColor = bedtimeAccent,
                onClick = {
                    SoundEffects.play(SoundCue.SHEET_OPEN)
                    editingTarget = SleepPickerTarget.BEDTIME
                },
                modifier = Modifier.weight(1f)
            )
            ScheduleTimeTile(
                label = "WAKE UP",
                formattedTime = formatScheduleClock(wakeupMinutes),
                accentColor = wakeupAccent,
                onClick = {
                    SoundEffects.play(SoundCue.SHEET_OPEN)
                    editingTarget = SleepPickerTarget.WAKEUP
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    when (editingTarget) {
        SleepPickerTarget.BEDTIME -> {
            SleepTimePickerDialog(
                title = "Set bedtime",
                initialMinutes = bedtimeMinutes,
                otherBoundaryMinutes = wakeupMinutes,
                isBedtime = true,
                accentColor = bedtimeAccent,
                quickPicks = BedtimeQuickPicks,
                onConfirm = { chosen ->
                    onUpdateBedtime(chosen)
                    editingTarget = null
                },
                onDismiss = { editingTarget = null }
            )
        }
        SleepPickerTarget.WAKEUP -> {
            SleepTimePickerDialog(
                title = "Set wake-up time",
                initialMinutes = wakeupMinutes,
                otherBoundaryMinutes = bedtimeMinutes,
                isBedtime = false,
                accentColor = wakeupAccent,
                quickPicks = WakeupQuickPicks,
                onConfirm = { chosen ->
                    onUpdateWakeup(chosen)
                    editingTarget = null
                },
                onDismiss = { editingTarget = null }
            )
        }
        null -> Unit
    }
}

@Composable
private fun ScheduleTimeTile(
    label: String,
    formattedTime: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotion()
    val shape = RoundedCornerShape(MindScrollRadii.lg)

    Surface(
        modifier = modifier
            .heightIn(min = 68.dp)
            .mindScrollPressScale(interactionSource, reducedMotion = reducedMotion)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics {
                contentDescription = "$label $formattedTime. Tap to customize."
            },
        shape = shape,
        color = MindScrollSurfaceElevated,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = MindScrollSpacing.md,
                vertical = MindScrollSpacing.sm
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = formattedTime,
                style = MaterialTheme.typography.titleMedium,
                color = MindScrollTextPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Tap to edit",
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SleepTimePickerDialog(
    title: String,
    initialMinutes: Int,
    otherBoundaryMinutes: Int,
    isBedtime: Boolean,
    accentColor: Color,
    quickPicks: List<Int>,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val safeInitial = ((initialMinutes % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
    var selectedMinutes by remember(initialMinutes) { mutableIntStateOf(safeInitial) }

    val hour24 = selectedMinutes / 60
    val minute = selectedMinutes % 60
    val isPm = hour24 >= 12
    val hour12 = when (val mod = hour24 % 12) {
        0 -> 12
        else -> mod
    }
    val matchesOtherBoundary = selectedMinutes ==
        ((otherBoundaryMinutes % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY

    val previewBed = if (isBedtime) selectedMinutes else otherBoundaryMinutes
    val previewWake = if (isBedtime) otherBoundaryMinutes else selectedMinutes

    AlertDialog(
        onDismissRequest = {
            SoundEffects.play(SoundCue.BACK)
            onDismiss()
        },
        containerColor = MindScrollSurfaceElevated,
        titleContentColor = MindScrollTextPrimary,
        textContentColor = MindScrollTextSecondary,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MindScrollTextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(MindScrollRadii.lg),
                    color = MindScrollSurface,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(MindScrollSpacing.md),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                    ) {
                        Text(
                            text = formatScheduleClock(selectedMinutes),
                            style = MaterialTheme.typography.displaySmall,
                            color = MindScrollTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (matchesOtherBoundary) {
                                "Choose a time different from ${if (isBedtime) "wake-up" else "bedtime"}."
                            } else {
                                "Window: ${formatScheduleClock(previewBed)} – ${formatScheduleClock(previewWake)} (${
                                    sleepWindowDurationLabel(previewBed, previewWake)
                                })"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (matchesOtherBoundary) MindScrollCoral else MindScrollTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Hour, Minute, and AM/PM controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TimeUnitStepper(
                        label = "HOUR",
                        valueText = hour12.toString().padStart(2, '0'),
                        accentColor = accentColor,
                        onDecrement = {
                            val newHour12 = if (hour12 == 1) 12 else hour12 - 1
                            selectedMinutes = composeMinutesOfDay(newHour12, minute, isPm)
                        },
                        onIncrement = {
                            val newHour12 = if (hour12 == 12) 1 else hour12 + 1
                            selectedMinutes = composeMinutesOfDay(newHour12, minute, isPm)
                        },
                        modifier = Modifier.weight(1f)
                    )

                    TimeUnitStepper(
                        label = "MINUTE",
                        valueText = minute.toString().padStart(2, '0'),
                        accentColor = accentColor,
                        onDecrement = {
                            val nextMin = (minute - 5 + 60) % 60
                            selectedMinutes = hour24 * 60 + nextMin
                        },
                        onIncrement = {
                            val nextMin = (minute + 5) % 60
                            selectedMinutes = hour24 * 60 + nextMin
                        },
                        onFineDecrement = {
                            val nextMin = (minute - 1 + 60) % 60
                            selectedMinutes = hour24 * 60 + nextMin
                        },
                        onFineIncrement = {
                            val nextMin = (minute + 1) % 60
                            selectedMinutes = hour24 * 60 + nextMin
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    MindScrollChip(
                        label = "AM",
                        selected = !isPm,
                        accentColor = accentColor,
                        onClick = {
                            if (isPm) {
                                selectedMinutes = composeMinutesOfDay(hour12, minute, isPm = false)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    MindScrollChip(
                        label = "PM",
                        selected = isPm,
                        accentColor = accentColor,
                        onClick = {
                            if (!isPm) {
                                selectedMinutes = composeMinutesOfDay(hour12, minute, isPm = true)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Quick picks",
                    style = MaterialTheme.typography.labelSmall,
                    color = MindScrollTextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    quickPicks.forEach { preset ->
                        MindScrollChip(
                            label = formatScheduleClock(preset),
                            selected = selectedMinutes == preset,
                            accentColor = accentColor,
                            onClick = { selectedMinutes = preset }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    SoundEffects.play(SoundCue.CONFIRM)
                    onConfirm(selectedMinutes)
                },
                enabled = !matchesOtherBoundary
            ) {
                Text(
                    text = "Save",
                    color = if (matchesOtherBoundary) MindScrollTextSecondary else accentColor,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    SoundEffects.play(SoundCue.BACK)
                    onDismiss()
                }
            ) {
                Text(
                    text = "Cancel",
                    color = MindScrollTextSecondary,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    )
}

@Composable
private fun TimeUnitStepper(
    label: String,
    valueText: String,
    accentColor: Color,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    onFineDecrement: (() -> Unit)? = null,
    onFineIncrement: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.md),
        color = MindScrollSurface,
        border = BorderStroke(1.dp, MindScrollBorder)
    ) {
        Column(
            modifier = Modifier.padding(MindScrollSpacing.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StepperButton(
                    text = if (onFineDecrement != null) "-5" else "−",
                    a11yLabel = "Decrease $label",
                    onClick = onDecrement
                )
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.headlineSmall,
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )
                StepperButton(
                    text = if (onFineIncrement != null) "+5" else "+",
                    a11yLabel = "Increase $label",
                    onClick = onIncrement
                )
            }
            if (onFineDecrement != null && onFineIncrement != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StepperButton(
                        text = "-1m",
                        a11yLabel = "Decrease $label by 1 minute",
                        onClick = onFineDecrement
                    )
                    StepperButton(
                        text = "+1m",
                        a11yLabel = "Increase $label by 1 minute",
                        onClick = onFineIncrement
                    )
                }
            }
        }
    }
}

@Composable
private fun StepperButton(
    text: String,
    a11yLabel: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(MindScrollRadii.sm)
    Surface(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(shape)
            .clickable(role = Role.Button) {
                SoundEffects.play(SoundCue.TICK)
                onClick()
            }
            .semantics { contentDescription = a11yLabel },
        shape = shape,
        color = MindScrollSurfaceElevated,
        border = BorderStroke(1.dp, MindScrollBorder)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = MindScrollTextPrimary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun composeMinutesOfDay(hour12: Int, minute: Int, isPm: Boolean): Int {
    val normalizedHour12 = hour12.coerceIn(1, 12)
    val hour24 = when {
        !isPm && normalizedHour12 == 12 -> 0
        !isPm -> normalizedHour12
        isPm && normalizedHour12 == 12 -> 12
        else -> normalizedHour12 + 12
    }
    return hour24 * 60 + minute.coerceIn(0, 59)
}
