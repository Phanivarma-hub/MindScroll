package com.dynobyte.mindscroll.ui.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dynobyte.mindscroll.R
import com.dynobyte.mindscroll.intelligence.MssBand
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.SoundCue
import com.dynobyte.mindscroll.util.SoundEffects
import kotlinx.coroutines.launch

enum class MindyExpression {
    HAPPY,
    CURIOUS,
    SLEEPY,
    UNIMPRESSED,
    PROUD,
    EXCITED,
    SAD,
    VERY_SAD,
    DRAINED,
    SHOCKED;

    @DrawableRes
    fun drawableRes(): Int = when (this) {
        EXCITED -> R.drawable.mascot_overexcited
        HAPPY, PROUD -> R.drawable.mascot_excited
        CURIOUS, SLEEPY -> R.drawable.mascot_normal
        SAD, UNIMPRESSED, DRAINED -> R.drawable.mascot_sad
        VERY_SAD, SHOCKED -> R.drawable.mascot_depressed
    }

    fun accentColor(): Color = when (this) {
        HAPPY, PROUD, EXCITED -> MindScrollLime
        CURIOUS, SLEEPY, UNIMPRESSED -> MindScrollAmber
        SAD, VERY_SAD, DRAINED, SHOCKED -> MindScrollCoral
    }

    fun accessibleLabel(): String = when (this) {
        HAPPY -> "Mindy looking happy"
        CURIOUS -> "Mindy looking curious"
        SLEEPY -> "Mindy looking calm"
        UNIMPRESSED -> "Mindy looking unimpressed"
        PROUD -> "Mindy looking proud"
        EXCITED -> "Mindy jumping with excitement"
        SAD -> "Mindy looking sad"
        VERY_SAD -> "Mindy looking very sad"
        DRAINED -> "Mindy looking drained"
        SHOCKED -> "Mindy looking shocked"
    }
}

/**
 * Displays the supplied Mindy PNG matching [expression] with smooth crossfade transitions,
 * optional ambient breathing float, and optional tap-to-poke squash-and-stretch bounce.
 * Respects [rememberReducedMotion].
 */
@Composable
fun MindyMascot(
    expression: MindyExpression,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    showAccentRing: Boolean = false,
    ambientFloat: Boolean = false,
    interactive: Boolean = false,
    onTap: (() -> Unit)? = null,
    reactionTick: Int = 0
) {
    val reducedMotion = rememberReducedMotion()
    var localPokeTick by remember { mutableIntStateOf(0) }
    val activeTrigger = reactionTick + localPokeTick

    val floatY: Float
    val floatRot: Float
    if (ambientFloat && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "mindyFloat")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "mindyFloatPhase"
        )
        floatY = -7f * phase
        floatRot = -1.5f + 3f * phase
    } else {
        floatY = 0f
        floatRot = 0f
    }

    val squashX = remember { Animatable(1f) }
    val squashY = remember { Animatable(1f) }
    val pokeTilt = remember { Animatable(0f) }

    LaunchedEffect(activeTrigger) {
        if (activeTrigger > 0 && !reducedMotion) {
            launch {
                squashX.snapTo(1.14f)
                squashX.animateTo(1f, MindScrollSprings.MascotBounce)
            }
            launch {
                squashY.snapTo(0.88f)
                squashY.animateTo(1f, MindScrollSprings.MascotBounce)
            }
            launch {
                pokeTilt.snapTo(-8f)
                pokeTilt.animateTo(6f, tween(90))
                pokeTilt.animateTo(0f, MindScrollSprings.MascotBounce)
            }
        }
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isClickable = interactive || onTap != null
    val tapModifier = if (isClickable) {
        Modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button
            ) {
                SoundEffects.play(SoundCue.MINDY_POKE)
                localPokeTick++
                onTap?.invoke()
            }
    } else {
        Modifier
    }

    val containerModifier = if (showAccentRing) {
        modifier
            .size(size)
            .then(tapModifier)
            .clip(CircleShape)
            .background(MindScrollBackground)
            .padding(2.dp)
    } else {
        modifier
            .size(size)
            .then(tapModifier)
    }

    Surface(
        modifier = containerModifier,
        shape = CircleShape,
        color = if (showAccentRing) MindScrollBackground else Color.Transparent,
        border = if (showAccentRing) {
            BorderStroke(1.5.dp, expression.accentColor().copy(alpha = 0.55f))
        } else {
            null
        }
    ) {
        Box(contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = expression,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        (fadeIn(tween(180)) + scaleIn(initialScale = 0.84f, animationSpec = MindScrollSprings.MascotBounce))
                            .togetherWith(fadeOut(tween(130)) + scaleOut(targetScale = 0.9f))
                    }
                },
                label = "mindyExpressionSwap"
            ) { targetExpression ->
                Image(
                    painter = painterResource(id = targetExpression.drawableRes()),
                    contentDescription = targetExpression.accessibleLabel(),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(if (showAccentRing) size * 0.84f else size)
                        .graphicsLayer {
                            translationY = floatY
                            rotationZ = floatRot + pokeTilt.value
                            scaleX = squashX.value
                            scaleY = squashY.value
                        }
                )
            }
        }
    }
}

@Composable
fun MindyMessageCard(
    expression: MindyExpression,
    message: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    elevated: Boolean = false,
    badge: String? = null,
    onMascotTap: (() -> Unit)? = null
) {
    val accent = expression.accentColor()
    MindScrollCard(
        modifier = modifier,
        elevated = elevated,
        shape = RoundedCornerShape(MindScrollRadii.xl),
        borderColor = accent.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
        ) {
            MindyMascot(
                expression = expression,
                size = 68.dp,
                showAccentRing = true,
                ambientFloat = true,
                interactive = onMascotTap != null,
                onTap = onMascotTap
            )
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(
                    topStart = MindScrollRadii.sm,
                    topEnd = MindScrollRadii.md,
                    bottomEnd = MindScrollRadii.md,
                    bottomStart = MindScrollRadii.md
                ),
                color = if (elevated) MindScrollBackground else MindScrollSurfaceElevated,
                border = BorderStroke(1.dp, MindScrollBorder)
            ) {
                Column(
                    modifier = Modifier.padding(
                        horizontal = MindScrollSpacing.sm,
                        vertical = MindScrollSpacing.xs
                    ),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
                ) {
                    if (!badge.isNullOrBlank()) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MindScrollTextPrimary
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollTextSecondary
                        )
                    }
                }
            }
        }
    }
}

/**
 * Shared 5-state mascot selector driven by live MSS band/score and today's usage signals.
 * Ensures all 5 PNG illustrations (`normal`, `excited`, `overexcited`, `sad`, `depressed`)
 * reflect real user context.
 */
fun pickMascotExpressionForState(
    mssScore: Int?,
    mssBand: MssBand,
    collectionEnabled: Boolean = true,
    hasAnyTodayData: Boolean = false,
    lateNightDurationMs: Long = 0L,
    quickSkipCount: Int = 0,
    usedDurationMs: Long = 0L,
    dailyTargetMinutes: Int = 90,
    deltaVsYesterdayPct: Int? = null
): MindyExpression {
    if (!collectionEnabled) return MindyExpression.SLEEPY

    val targetMs = dailyTargetMinutes.coerceAtLeast(15) * 60_000L
    if ((mssScore != null && mssScore >= 80) ||
        lateNightDurationMs >= 30L * 60_000L ||
        quickSkipCount >= 20 ||
        usedDurationMs >= (targetMs * 3L) / 2L
    ) {
        return MindyExpression.VERY_SAD
    }
    if (lateNightDurationMs > 0L) return MindyExpression.DRAINED
    if (quickSkipCount >= 10) return MindyExpression.UNIMPRESSED
    if (mssBand == MssBand.HIGH || usedDurationMs > targetMs) return MindyExpression.SAD

    if (mssScore == null || mssBand == MssBand.MODERATE) return MindyExpression.CURIOUS

    if ((deltaVsYesterdayPct != null && deltaVsYesterdayPct <= -15 && hasAnyTodayData) ||
        (mssScore <= 15 && hasAnyTodayData && usedDurationMs >= 60_000L)
    ) {
        return MindyExpression.EXCITED
    }
    return MindyExpression.HAPPY
}

/**
 * Rive-powered `MindyAvatar` / `Mindy` hero view (`mindy_core`) with seamless Compose vector
 * fallback when `.riv` binaries are absent. Drives continuous `mood`, `persona`, `waiting`, `pose`,
 * `nightcap`, and `tap` / `giggle` triggers while honoring system reduced motion and Minimal tone.
 */
@Composable
fun MindyCoreView(
    mood: Float,
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    persona: Int = 0,
    waiting: Boolean = false,
    pose: Int = 0,
    nightcap: Boolean = false,
    giggleTick: Int = 0,
    tapTick: Int = 0,
    useAvatarFrame: Boolean = true,
    contentDescription: String? = null,
    onTap: (() -> Unit)? = null
) {
    val systemReduced = rememberReducedMotion()
    val minimalMotion = persona == 2
    val effectiveReduced = systemReduced || minimalMotion
    val haptic = LocalHapticFeedback.current
    var localGiggle by remember { mutableIntStateOf(0) }
    var localTap by remember { mutableIntStateOf(0) }
    val totalGiggle = giggleTick + localGiggle
    val totalTap = tapTick + localTap

    val clickMod = if (onTap != null) {
        Modifier
            .clip(CircleShape)
            .clickable(role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                SoundEffects.play(SoundCue.MINDY_POKE)
                localGiggle++
                localTap++
                onTap()
            }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .then(clickMod),
        contentAlignment = Alignment.Center
    ) {
        val artboard = if (useAvatarFrame) MindScrollRiveArtboards.MINDY_AVATAR else MindScrollRiveArtboards.MINDY
        MindScrollRiveAsset(
            rawResName = "mindy_core",
            artboardName = artboard,
            viewModelName = "MindyCoreVM",
            playing = !effectiveReduced || totalGiggle > 0 || totalTap > 0,
            modifier = Modifier.size(size),
            bindContent = { vmi ->
                LaunchedEffect(vmi, mood, persona, waiting, pose, nightcap, effectiveReduced) {
                    vmi.setNumber("mood", mood.coerceIn(0f, 100f))
                    vmi.setNumber("persona", persona.coerceIn(0, 2).toFloat())
                    vmi.setBoolean("waiting", waiting)
                    vmi.setNumber("pose", pose.toFloat())
                    vmi.setBoolean("nightcap", nightcap)
                    vmi.setBoolean("reducedMotion", effectiveReduced)
                }
                LaunchedEffect(vmi, totalTap) {
                    if (totalTap > 0) vmi.fireTrigger("tap")
                }
                LaunchedEffect(vmi, totalGiggle) {
                    if (totalGiggle > 0) vmi.fireTrigger("giggle")
                }
            },
            fallbackContent = {
                if (pose == 0 && !waiting && !nightcap) {
                    MindyLogo(
                        band = moodBandFor(mood),
                        size = size * 0.9f,
                        contentDescription = contentDescription
                    )
                } else {
                    MindyVectorFallback(
                        mood = mood,
                        size = size * 0.9f,
                        persona = persona,
                        waiting = waiting,
                        dizzyOverride = pose == 4,
                        sleepyOverride = pose == 5,
                        proudOverride = pose == 1,
                        determinedOverride = pose == 2,
                        relaxedOverride = pose == 3,
                        nightcap = nightcap,
                        gigglePulse = totalGiggle,
                        bobPulse = totalTap,
                        reducedMotion = effectiveReduced
                    )
                }
            }
        )
    }
}

