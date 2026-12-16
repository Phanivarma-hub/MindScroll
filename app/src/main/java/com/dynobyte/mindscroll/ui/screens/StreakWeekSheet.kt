package com.dynobyte.mindscroll.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dynobyte.mindscroll.intelligence.SparkStreakCalculator
import com.dynobyte.mindscroll.intelligence.SparkStreakSummary
import com.dynobyte.mindscroll.ui.designsystem.MindScrollChip
import com.dynobyte.mindscroll.ui.designsystem.MindScrollPrimaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSprings
import com.dynobyte.mindscroll.ui.designsystem.MindyCoreView
import com.dynobyte.mindscroll.ui.designsystem.MindyStrings
import com.dynobyte.mindscroll.ui.designsystem.drawSparkFourPoint
import com.dynobyte.mindscroll.ui.designsystem.personaCodeFor
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurface
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.SoundCue
import com.dynobyte.mindscroll.util.SoundEffects
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreakWeekSheet(
    streakSummary: SparkStreakSummary,
    totalSparks: Int,
    language: String,
    personality: String,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val reducedMotion = rememberReducedMotion()
    val nightcapUnlocked = streakSummary.clearEveningsCount >= 7

    val headline = when {
        streakSummary.brokenFromPriorStreak -> MindyStrings.brokenStreakMessage(language)
        streakSummary.currentStreak > 0 -> "${streakSummary.currentStreak}-day Spark streak"
        else -> "Start a Spark streak"
    }

    ModalBottomSheet(
        onDismissRequest = {
            SoundEffects.play(SoundCue.SHEET_CLOSE)
            onDismiss()
        },
        sheetState = sheetState,
        containerColor = MindScrollSurface,
        contentColor = MindScrollTextPrimary,
        shape = RoundedCornerShape(topStart = MindScrollRadii.xxl, topEnd = MindScrollRadii.xxl)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MindScrollSpacing.xl, vertical = MindScrollSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MindyCoreView(
                    mood = if (streakSummary.currentStreak > 0) 8f else 22f,
                    size = 64.dp,
                    persona = personaCodeFor(personality),
                    pose = if (streakSummary.currentStreak > 0) 1 else 0,
                    nightcap = nightcapUnlocked,
                    useAvatarFrame = true
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleLarge,
                        color = MindScrollTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${streakSummary.metDaysInWindow}/${streakSummary.activeDaysInWindow.coerceAtLeast(1)} active days met · $totalSparks total Sparks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollTextSecondary
                    )
                }
            }

            // 7-day Spark row with filling dots & pulsing today
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(MindScrollRadii.xl),
                color = MindScrollSurfaceElevated,
                border = BorderStroke(1.dp, MindScrollBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MindScrollSpacing.md, vertical = MindScrollSpacing.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val week = streakSummary.weekDays
                    if (week.isEmpty()) {
                        Text(
                            text = "Your 7-day Spark dots will fill as days wrap.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollTextSecondary
                        )
                    } else {
                        val pulseScale = if (!reducedMotion) {
                            val inf = rememberInfiniteTransition(label = "todaySparkPulse")
                            val s by inf.animateFloat(
                                initialValue = 1f,
                                targetValue = 1.15f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(1100, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "todaySparkScale"
                            )
                            s
                        } else {
                            1f
                        }

                        week.forEachIndexed { idx, day ->
                            val fillPop = remember(day.dateIso) { Animatable(if (reducedMotion) 1f else 0.4f) }
                            LaunchedEffect(day.dateIso, day.met, reducedMotion) {
                                if (!reducedMotion) {
                                    delay(idx * 45L)
                                    fillPop.animateTo(1f, MindScrollSprings.Pop)
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = when {
                                        day.met -> MindScrollLimeContainer
                                        day.isToday -> MindScrollAmberContainer
                                        else -> MindScrollSurface
                                    },
                                    border = BorderStroke(
                                        width = if (day.isToday) 1.5.dp else 1.dp,
                                        color = when {
                                            day.met -> MindScrollLime
                                            day.isToday -> MindScrollAmber
                                            else -> MindScrollBorder
                                        }
                                    ),
                                    modifier = Modifier
                                        .size(34.dp)
                                        .graphicsLayer {
                                            val mult = if (day.isToday) pulseScale else 1f
                                            scaleX = fillPop.value * mult
                                            scaleY = fillPop.value * mult
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Canvas(modifier = Modifier.size(16.dp)) {
                                            when {
                                                day.met -> drawSparkFourPoint(center, size.minDimension * 0.48f, MindScrollLime)
                                                day.hasUsage -> drawCircle(
                                                    color = MindScrollAmber,
                                                    radius = size.minDimension * 0.24f,
                                                    style = Stroke(1.6.dp.toPx())
                                                )
                                                else -> drawCircle(
                                                    color = MindScrollBorder,
                                                    radius = size.minDimension * 0.16f
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(
                                    text = day.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (day.isToday) MindScrollAmber else MindScrollTextSecondary,
                                    fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Milestones + Nightcap unlock progress
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                SparkStreakCalculator.STREAK_MILESTONES.forEach { milestone ->
                    val reached = streakSummary.currentStreak >= milestone
                    MindScrollChip(
                        label = "${milestone}d",
                        selected = reached,
                        accentColor = MindScrollAmber,
                        onClick = {},
                        soundCue = null,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (nightcapUnlocked) {
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = MindScrollLimeContainer
                ) {
                    Text(
                        text = "Nightcap unlocked · 7 quiet evenings kept",
                        style = MaterialTheme.typography.labelSmall,
                        color = MindScrollOnLimeContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            } else {
                Text(
                    text = "Every completed break and quiet evening adds a Spark. No guilt on reset days.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }

            MindScrollPrimaryButton(
                text = MindyStrings.rewardContinue(language),
                soundCue = SoundCue.SHEET_CLOSE,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(MindScrollSpacing.md))
        }
    }
}
