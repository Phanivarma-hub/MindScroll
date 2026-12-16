package com.dynobyte.mindscroll.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dynobyte.mindscroll.ui.designsystem.MindScrollChip
import com.dynobyte.mindscroll.ui.designsystem.MindScrollDurations
import com.dynobyte.mindscroll.ui.designsystem.MindScrollEasings
import com.dynobyte.mindscroll.ui.designsystem.MindScrollPrimaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveAsset
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSprings
import com.dynobyte.mindscroll.ui.designsystem.MindyCoreView
import com.dynobyte.mindscroll.ui.designsystem.MindyStrings
import com.dynobyte.mindscroll.ui.designsystem.UiCheckPopFallback
import com.dynobyte.mindscroll.ui.designsystem.UiMoonStarsFallback
import com.dynobyte.mindscroll.ui.designsystem.drawSparkFourPoint
import com.dynobyte.mindscroll.ui.designsystem.isMinimalTone
import com.dynobyte.mindscroll.ui.designsystem.personaCodeFor
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.SoundCue
import com.dynobyte.mindscroll.util.SoundEffects
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * Shared ~2.5s choreographed reward overlay for completed breaks, quiet evenings,
 * daily goal targets, streak milestones, 3-day baseline readiness, and setup completion.
 */
@Composable
fun RewardScreen(
    reward: AppPrefs.PendingRewardEntry,
    language: String,
    tone: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val systemReduced = rememberReducedMotion()
    val minimalTone = isMinimalTone(tone)
    val calmMode = systemReduced || minimalTone
    val haptics = LocalHapticFeedback.current

    var beat by remember(reward.epochMs, reward.kind) { mutableIntStateOf(if (calmMode) 4 else 0) }
    var skippable by remember(reward.epochMs, reward.kind) { mutableStateOf(calmMode) }
    var confettiProgress by remember(reward.epochMs, reward.kind) { mutableStateOf(if (calmMode) 1f else 0f) }

    val confettiAnim = remember(reward.epochMs, reward.kind) { Animatable(0f) }

    LaunchedEffect(reward.epochMs, reward.kind, calmMode) {
        if (calmMode) {
            beat = 4
            skippable = true
            confettiProgress = 1f
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            SoundEffects.play(SoundCue.CELEBRATE)
            return@LaunchedEffect
        }
        beat = 0 // 0-200ms: dim + amber glow
        delay(200L)
        beat = 1 // 200-600ms: Mindy burst + confetti + light haptic
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        SoundEffects.play(SoundCue.CELEBRATE)
        confettiAnim.animateTo(1f, tween(900, easing = MindScrollEasings.Standard))
        confettiProgress = confettiAnim.value
    }

    LaunchedEffect(reward.epochMs, reward.kind, calmMode) {
        if (calmMode) return@LaunchedEffect
        delay(600L)
        skippable = true
        beat = maxOf(beat, 2) // 600-1200ms: headline + number count-up
        delay(600L)
        beat = maxOf(beat, 3) // 1200-1800ms: staggered chips
        delay(600L)
        beat = 4 // 1800ms+: Continue button pops in
    }

    val scrimAlpha by animateFloatAsState(
        targetValue = 0.94f,
        animationSpec = tween(if (calmMode) 200 else 200, easing = MindScrollEasings.Standard),
        label = "rewardScrim"
    )
    val glowScale by animateFloatAsState(
        targetValue = if (beat >= 1 || calmMode) 1f else 0.35f,
        animationSpec = if (calmMode) tween(200) else tween(450, easing = MindScrollEasings.Standard),
        label = "rewardGlow"
    )

    val countTarget = when (reward.kind) {
        0 -> reward.value.coerceAtLeast(1)
        3 -> reward.tier.coerceAtLeast(3)
        4 -> 3
        5 -> 4
        else -> 1
    }
    val countedValue by animateIntAsState(
        targetValue = if (beat >= 2) countTarget else 0,
        animationSpec = tween(if (calmMode) 0 else 560, easing = MindScrollEasings.Standard),
        label = "rewardCountUp"
    )

    val personaCode = personaCodeFor(tone)
    val glowTint = when (reward.kind) {
        1, 2, 5 -> MindScrollLime
        else -> MindScrollAmber
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MindScrollBackground.copy(alpha = scrimAlpha))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = skippable
            ) {
                SoundEffects.play(SoundCue.TAP_SOFT)
                onDismiss()
            }
            .safeDrawingPadding()
            .padding(horizontal = MindScrollSpacing.xl, vertical = MindScrollSpacing.lg),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)
        ) {
            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier.size(210.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = glowScale
                            scaleY = glowScale
                        }
                ) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(glowTint.copy(alpha = 0.34f), Color.Transparent),
                            center = center,
                            radius = size.minDimension * 0.52f
                        )
                    )
                    if (!minimalTone && (beat >= 1 || confettiAnim.value > 0f)) {
                        val t = confettiAnim.value.coerceIn(0f, 1f)
                        val colors = listOf(MindScrollAmber, MindScrollCoral, MindScrollLime)
                        for (i in 0 until 12) {
                            val angle = (i * 30.0) * (PI / 180.0)
                            val radius = size.minDimension * (0.22f + 0.24f * t)
                            val px = center.x + (radius * cos(angle)).toFloat()
                            val py = center.y + (radius * sin(angle)).toFloat()
                            val c = colors[i % colors.size].copy(alpha = (1f - t * 0.35f).coerceIn(0.25f, 1f))
                            when (i % 3) {
                                0 -> drawSparkFourPoint(Offset(px, py), 8.dp.toPx(), c)
                                1 -> drawCircle(c, 4.5.dp.toPx(), Offset(px, py))
                                else -> drawSparkFourPoint(Offset(px, py), 5.5.dp.toPx(), c)
                            }
                        }
                    }
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = beat >= 1,
                    enter = if (calmMode) fadeIn(tween(200))
                    else scaleIn(initialScale = 0.65f, animationSpec = MindScrollSprings.Pop) + fadeIn(tween(220)),
                    exit = fadeOut(tween(150))
                ) {
                    val settledByRive = remember(reward.epochMs) { mutableStateOf(false) }
                    MindScrollRiveAsset(
                        rawResName = "mindy_reward",
                        artboardName = "Reward",
                        viewModelName = "RewardVM",
                        modifier = Modifier.size(164.dp),
                        playing = !calmMode,
                        replayKey = reward.epochMs.toInt(),
                        bindContent = { vmi ->
                            LaunchedEffect(vmi, reward.kind, reward.tier, calmMode) {
                                vmi.setNumber("kind", reward.kind.toFloat())
                                vmi.setNumber("tier", reward.tier.toFloat())
                                vmi.setBoolean("reducedMotion", calmMode)
                                vmi.fireTrigger("play")
                            }
                            LaunchedEffect(vmi) {
                                vmi.getTriggerFlow("settled").collectLatest {
                                    settledByRive.value = true
                                }
                            }
                        },
                        fallbackContent = {
                            Box(contentAlignment = Alignment.Center) {
                                MindyCoreView(
                                    mood = if (reward.kind == 1) 10f else 5f,
                                    size = 136.dp,
                                    persona = personaCode,
                                    pose = if (reward.kind == 1) 5 else 1,
                                    giggleTick = if (reward.kind != 1) 1 else 0
                                )
                                if (reward.kind == 1) {
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        UiMoonStarsFallback(breached = false, size = 26.dp)
                                        UiCheckPopFallback(checked = true, size = 22.dp)
                                    }
                                } else if (reward.kind == 2 || reward.kind == 5) {
                                    Surface(
                                        modifier = Modifier.align(Alignment.TopEnd),
                                        shape = CircleShape,
                                        color = MindScrollBackground
                                    ) {
                                        UiCheckPopFallback(
                                            checked = true,
                                            size = 26.dp,
                                            modifier = Modifier.padding(2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            }

            AnimatedVisibility(
                visible = beat >= 2,
                enter = if (calmMode) fadeIn(tween(180))
                else slideInVertically(
                    initialOffsetY = { it / 4 },
                    animationSpec = tween(MindScrollDurations.EMPHASIS_MS, easing = MindScrollEasings.Standard)
                ) + fadeIn(tween(260))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    val metricLabel = when (reward.kind) {
                        0 -> MindyStrings.rewardReclaimedChip(countedValue, language)
                        3 -> "$countedValue-day streak"
                        4 -> "$countedValue/3 days"
                        5 -> "$countedValue/4 checks"
                        else -> MindyStrings.rewardSparkChip(language)
                    }
                    Text(
                        text = metricLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = glowTint,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = MindyStrings.rewardHeadline(
                            kind = reward.kind,
                            lang = language,
                            tone = tone,
                            minutes = countedValue,
                            tier = reward.tier
                        ),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MindScrollTextPrimary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            AnimatedVisibility(
                visible = beat >= 3,
                enter = fadeIn(tween(120))
            ) {
                var showSecondChip by remember(reward.epochMs, calmMode) { mutableStateOf(calmMode) }
                LaunchedEffect(beat >= 3, calmMode) {
                    if (beat >= 3 && !calmMode) {
                        delay(160L)
                        showSecondChip = true
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val secondaryText = if (reward.kind == 0) {
                        MindyStrings.rewardReclaimedChip(reward.value.coerceAtLeast(1), language)
                    } else {
                        MindyStrings.rewardSecondaryStatChip(reward.kind, reward.tier, language)
                    }
                    MindScrollChip(
                        label = secondaryText,
                        selected = true,
                        onClick = {},
                        accentColor = MindScrollLime,
                        popOnSelect = !calmMode,
                        soundCue = null
                    )
                    AnimatedVisibility(
                        visible = showSecondChip,
                        enter = if (calmMode) fadeIn(tween(120))
                        else scaleIn(initialScale = 0.78f, animationSpec = MindScrollSprings.Pop) + fadeIn(tween(180))
                    ) {
                        MindScrollChip(
                            label = MindyStrings.rewardSparkChip(language),
                            selected = true,
                            onClick = {},
                            accentColor = MindScrollAmber,
                            popOnSelect = !calmMode,
                            soundCue = null
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            AnimatedVisibility(
                visible = beat >= 4,
                enter = if (calmMode) fadeIn(tween(160))
                else scaleIn(initialScale = 0.9f, animationSpec = MindScrollSprings.Pop) + fadeIn(tween(200))
            ) {
                MindScrollPrimaryButton(
                    text = MindyStrings.rewardContinue(language),
                    soundCue = SoundCue.CONFIRM,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (skippable && beat < 4) {
                Text(
                    text = MindyStrings.rewardTapToSkip(language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            } else {
                Spacer(Modifier.height(MindScrollSpacing.md))
            }
        }
    }
}
