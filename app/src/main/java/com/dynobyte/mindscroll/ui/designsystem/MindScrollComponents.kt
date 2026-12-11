package com.dynobyte.mindscroll.ui.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurface
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary

/**
 * Standard warm-charcoal surface card with subtle hairline border.
 */
@Composable
fun MindScrollCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    borderColor: Color = MindScrollBorder,
    shape: Shape = RoundedCornerShape(MindScrollRadii.xl),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(MindScrollSpacing.md),
    content: @Composable ColumnScope.() -> Unit
) {
    val containerColor = if (elevated) MindScrollSurfaceElevated else MindScrollSurface
    val interactionSource = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotion()

    val cardModifier = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .mindScrollPressScale(interactionSource, reducedMotion = reducedMotion)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    } else {
        modifier.fillMaxWidth()
    }

    Surface(
        modifier = cardModifier,
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun MindScrollPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    containerColor: Color = MindScrollAmber,
    contentColor: Color = MindScrollOnAmber
) {
    val interactionSource = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotion()
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(MindScrollRadii.pill),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = MindScrollSurfaceElevated,
            disabledContentColor = MindScrollTextSecondary
        ),
        contentPadding = PaddingValues(
            horizontal = MindScrollSpacing.xl,
            vertical = MindScrollSpacing.md
        ),
        modifier = modifier
            .heightIn(min = 52.dp)
            .mindScrollPressScale(
                interactionSource = interactionSource,
                enabled = enabled && !loading,
                reducedMotion = reducedMotion
            )
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = contentColor
            )
            Spacer(Modifier.width(MindScrollSpacing.xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun MindScrollSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    borderColor: Color = MindScrollBorder,
    contentColor: Color = MindScrollTextPrimary
) {
    val interactionSource = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotion()
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(MindScrollRadii.pill),
        border = BorderStroke(1.dp, if (enabled) borderColor else MindScrollBorderSubtle),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = contentColor,
            disabledContentColor = MindScrollTextSecondary
        ),
        contentPadding = PaddingValues(
            horizontal = MindScrollSpacing.xl,
            vertical = MindScrollSpacing.sm
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .mindScrollPressScale(
                interactionSource = interactionSource,
                enabled = enabled,
                reducedMotion = reducedMotion
            )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun MindScrollChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MindScrollAmber
) {
    val shape = RoundedCornerShape(MindScrollRadii.pill)
    val bgColor = if (selected) accentColor.copy(alpha = 0.16f) else MindScrollSurfaceElevated
    val borderColor = if (selected) accentColor else MindScrollBorder
    val textColor = if (selected) accentColor else MindScrollTextPrimary
    val interactionSource = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotion()

    Surface(
        modifier = modifier
            .heightIn(min = 40.dp)
            .mindScrollPressScale(interactionSource, reducedMotion = reducedMotion)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Checkbox,
                onClick = onClick
            ),
        shape = shape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier.padding(
                horizontal = MindScrollSpacing.md,
                vertical = MindScrollSpacing.xs
            ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}

@Composable
fun MindScrollProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    accentColor: Color = MindScrollAmber,
    trackColor: Color = MindScrollSurfaceElevated,
    height: Dp = 8.dp
) {
    val clamped = progress.coerceIn(0f, 1f)
    val reducedMotion = rememberReducedMotion()
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MindScrollDurations.STANDARD_MS,
            easing = FastOutSlowInEasing
        ),
        label = "mindScrollProgress"
    )
    val shape = RoundedCornerShape(MindScrollRadii.pill)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(trackColor)
    ) {
        if (animatedProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .height(height)
                    .clip(shape)
                    .background(accentColor)
            )
        }
    }
}

/**
 * Circular ring indicator for scores or daily goal progress.
 * Pass [progress] = null for an uncomputed/prototype state.
 */
@Composable
fun MindScrollScoreRing(
    progress: Float?,
    modifier: Modifier = Modifier,
    size: Dp = 120.dp,
    strokeWidth: Dp = 10.dp,
    accentColor: Color = MindScrollAmber,
    trackColor: Color = MindScrollSurfaceElevated,
    centerContent: @Composable BoxScope.() -> Unit
) {
    val target = (progress ?: 0f).coerceIn(0f, 1f)
    val reducedMotion = rememberReducedMotion()
    val animatedProgress by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MindScrollDurations.EMPHASIZED_MS,
            easing = FastOutSlowInEasing
        ),
        label = "mindScrollScoreRing"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (progress != null && animatedProgress > 0f) {
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        centerContent()
    }
}

enum class MindScrollStateKind { EMPTY, LOADING, ERROR, PROTOTYPE }

@Composable
fun MindScrollStateCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    kind: MindScrollStateKind = MindScrollStateKind.EMPTY,
    expression: MindyExpression? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val badgeColor = when (kind) {
        MindScrollStateKind.EMPTY -> MindScrollTextSecondary
        MindScrollStateKind.LOADING -> MindScrollAmber
        MindScrollStateKind.ERROR -> MindScrollCoral
        MindScrollStateKind.PROTOTYPE -> MindScrollAmber
    }
    val resolvedExpression = expression ?: when (kind) {
        MindScrollStateKind.EMPTY -> MindyExpression.CURIOUS
        MindScrollStateKind.LOADING -> MindyExpression.SLEEPY
        MindScrollStateKind.ERROR -> MindyExpression.SAD
        MindScrollStateKind.PROTOTYPE -> MindyExpression.CURIOUS
    }

    MindScrollCard(
        modifier = modifier,
        borderColor = if (kind == MindScrollStateKind.ERROR) {
            MindScrollCoral.copy(alpha = 0.6f)
        } else {
            MindScrollBorder
        }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
        ) {
            if (kind == MindScrollStateKind.LOADING) {
                CircularProgressIndicator(
                    modifier = Modifier.size(36.dp),
                    color = MindScrollAmber,
                    strokeWidth = 3.dp
                )
            } else {
                MindyMascot(expression = resolvedExpression, size = 56.dp)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MindScrollTextPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = if (kind == MindScrollStateKind.ERROR) badgeColor else MindScrollTextSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(MindScrollSpacing.xxs))
                MindScrollSecondaryButton(
                    text = actionLabel,
                    onClick = onAction
                )
            }
        }
    }
}

@Composable
fun MindScrollConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "Cancel",
    destructive: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MindScrollSurfaceElevated,
        titleContentColor = MindScrollTextPrimary,
        textContentColor = MindScrollTextSecondary,
        title = {
            Text(title, style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Text(message, style = MaterialTheme.typography.bodyMedium)
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmLabel,
                    color = if (destructive) MindScrollCoral else MindScrollAmber,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = dismissLabel,
                    color = MindScrollTextSecondary,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    )
}
