package com.dynobyte.mindscroll.ui.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dynobyte.mindscroll.R
import com.dynobyte.mindscroll.intelligence.MssBand
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary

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
 * Displays the supplied Mindy illustration matching [expression], with optional Stitch
 * ambient float motion (disabled automatically when reduced motion is enabled).
 */
@Composable
fun MindyMascot(
    expression: MindyExpression,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    showAccentRing: Boolean = false,
    ambientFloat: Boolean = false
) {
    val reducedMotion = rememberReducedMotion()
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
        floatY = -8f * phase
        floatRot = -1.5f + 3f * phase
    } else {
        floatY = 0f
        floatRot = 0f
    }

    val containerModifier = if (showAccentRing) {
        modifier
            .size(size)
            .clip(CircleShape)
            .background(MindScrollBackground)
            .padding(2.dp)
    } else {
        modifier.size(size)
    }

    Surface(
        modifier = containerModifier,
        shape = CircleShape,
        color = if (showAccentRing) MindScrollBackground else Color.Transparent,
        border = if (showAccentRing) BorderStroke(1.dp, MindScrollBorderSubtle) else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(id = expression.drawableRes()),
                contentDescription = expression.accessibleLabel(),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(if (showAccentRing) size * 0.84f else size)
                    .graphicsLayer {
                        translationY = floatY
                        rotationZ = floatRot
                    }
            )
        }
    }
}

@Composable
fun MindyMessageCard(
    expression: MindyExpression,
    message: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    elevated: Boolean = false
) {
    MindScrollCard(
        modifier = modifier,
        elevated = elevated,
        shape = RoundedCornerShape(MindScrollRadii.xl),
        borderColor = expression.accentColor().copy(alpha = 0.45f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
        ) {
            MindyMascot(
                expression = expression,
                size = 64.dp,
                showAccentRing = true
            )
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(MindScrollRadii.md),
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
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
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
