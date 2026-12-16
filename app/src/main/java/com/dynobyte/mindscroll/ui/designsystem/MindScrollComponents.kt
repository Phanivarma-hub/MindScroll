package com.dynobyte.mindscroll.ui.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollAmberLip
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollCoralLip
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeLip
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurface
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevatedLip
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceLip
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.SoundCue
import com.dynobyte.mindscroll.util.SoundEffects

private fun defaultLipColor(containerColor: Color): Color = when (containerColor) {
    MindScrollAmber -> MindScrollAmberLip
    MindScrollCoral -> MindScrollCoralLip
    MindScrollLime -> MindScrollLimeLip
    MindScrollSurfaceElevated -> MindScrollSurfaceElevatedLip
    else -> MindScrollSurfaceLip
}

/**
 * Tactile warm-charcoal surface card with crisp 3D bottom lip and optional click depression.
 */
@Composable
fun MindScrollCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    borderColor: Color = MindScrollBorder,
    shape: Shape = RoundedCornerShape(MindScrollRadii.xl),
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(MindScrollSpacing.lg),
    lipHeight: Dp = 3.dp,
    lipColor: Color = if (elevated) MindScrollSurfaceElevatedLip else MindScrollSurfaceLip,
    soundCue: SoundCue? = SoundCue.TAP_SOFT,
    content: @Composable ColumnScope.() -> Unit
) {
    val containerColor = if (elevated) MindScrollSurfaceElevated else MindScrollSurface
    val interactionSource = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotion()
    val pressed by interactionSource.collectIsPressedAsState()

    val pressShift by animateDpAsState(
        targetValue = if (onClick != null && pressed && !reducedMotion && lipHeight > 0.dp) {
            (lipHeight - 1.dp).coerceAtLeast(0.dp)
        } else {
            0.dp
        },
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MindScrollDurations.TAP_FEEDBACK_MS,
            easing = MindScrollEasings.TapFeedback
        ),
        label = "cardPressShift"
    )

    val clickableModifier = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .mindScrollPressScale(interactionSource, reducedMotion = reducedMotion)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    if (soundCue != null) SoundEffects.play(soundCue)
                    onClick()
                }
            )
    } else {
        modifier.fillMaxWidth()
    }

    if (lipHeight <= 0.dp) {
        Surface(
            modifier = clickableModifier,
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    } else {
        Surface(
            modifier = clickableModifier,
            shape = shape,
            color = lipColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Box(
                modifier = Modifier.padding(
                    top = pressShift,
                    bottom = (lipHeight - pressShift).coerceAtLeast(0.dp)
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = shape,
                    color = containerColor
                ) {
                    Column(
                        modifier = Modifier.padding(contentPadding),
                        content = content
                    )
                }
            }
        }
    }
}

/**
 * Duolingo-style tactile 3D pill button whose bottom lip depresses on press.
 */
@Composable
fun MindScrollPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    containerColor: Color = MindScrollAmber,
    contentColor: Color = MindScrollOnAmber,
    lipHeight: Dp = MindScrollSpacing.lip,
    lipColor: Color? = null,
    soundCue: SoundCue? = SoundCue.TAP_PRIMARY
) {
    val interactionSource = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotion()
    val isEnabled = enabled && !loading
    val pressed by interactionSource.collectIsPressedAsState()
    val effectiveFaceColor = if (isEnabled) containerColor else MindScrollSurfaceElevated
    val effectiveContentColor = if (isEnabled) contentColor else MindScrollTextSecondary
    val effectiveLipColor = if (isEnabled) {
        lipColor ?: defaultLipColor(containerColor)
    } else {
        MindScrollSurfaceLip
    }
    val effectiveLip = if (isEnabled) lipHeight else 2.dp

    val pressOffset by animateDpAsState(
        targetValue = if (isEnabled && pressed && !reducedMotion) (effectiveLip - 1.dp).coerceAtLeast(0.dp) else 0.dp,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MindScrollDurations.TAP_FEEDBACK_MS,
            easing = MindScrollEasings.TapFeedback
        ),
        label = "primaryButtonPress"
    )
    val pillShape = RoundedCornerShape(MindScrollRadii.pill)

    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .mindScrollPressScale(
                interactionSource = interactionSource,
                enabled = isEnabled,
                reducedMotion = reducedMotion
            )
            .clip(pillShape)
            .background(effectiveLipColor, pillShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = isEnabled,
                role = Role.Button,
                onClick = {
                    if (soundCue != null) SoundEffects.play(soundCue)
                    onClick()
                }
            )
            .padding(
                top = pressOffset,
                bottom = (effectiveLip - pressOffset).coerceAtLeast(0.dp)
            ),
        propagateMinConstraints = true
    ) {
        Surface(
            modifier = Modifier.heightIn(min = 48.dp),
            shape = pillShape,
            color = effectiveFaceColor
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = MindScrollSpacing.xl,
                    vertical = MindScrollSpacing.sm
                ),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = effectiveContentColor
                    )
                    Spacer(Modifier.width(MindScrollSpacing.xs))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = effectiveContentColor,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Tactile 3D outlined secondary pill button.
 */
@Composable
fun MindScrollSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    borderColor: Color = MindScrollBorder,
    contentColor: Color = MindScrollTextPrimary,
    lipHeight: Dp = 3.dp,
    lipColor: Color = MindScrollSurfaceLip,
    soundCue: SoundCue? = SoundCue.TAP_SOFT
) {
    val interactionSource = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotion()
    val pressed by interactionSource.collectIsPressedAsState()
    val effectiveLip = if (enabled) lipHeight else 1.dp
    val pressOffset by animateDpAsState(
        targetValue = if (enabled && pressed && !reducedMotion) (effectiveLip - 1.dp).coerceAtLeast(0.dp) else 0.dp,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MindScrollDurations.TAP_FEEDBACK_MS,
            easing = MindScrollEasings.TapFeedback
        ),
        label = "secondaryButtonPress"
    )
    val pillShape = RoundedCornerShape(MindScrollRadii.pill)
    val activeBorder = if (enabled) borderColor else MindScrollBorderSubtle

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .mindScrollPressScale(
                interactionSource = interactionSource,
                enabled = enabled,
                reducedMotion = reducedMotion
            )
            .clip(pillShape)
            .background(lipColor, pillShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    if (soundCue != null) SoundEffects.play(soundCue)
                    onClick()
                }
            )
            .padding(
                top = pressOffset,
                bottom = (effectiveLip - pressOffset).coerceAtLeast(0.dp)
            ),
        propagateMinConstraints = true
    ) {
        Surface(
            modifier = Modifier.heightIn(min = 45.dp),
            shape = pillShape,
            color = MindScrollSurfaceElevated,
            border = BorderStroke(1.5.dp, activeBorder)
        ) {
            Box(
                modifier = Modifier.padding(
                    horizontal = MindScrollSpacing.xl,
                    vertical = MindScrollSpacing.sm
                ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (enabled) contentColor else MindScrollTextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun MindScrollChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MindScrollAmber,
    popOnSelect: Boolean = true,
    soundCue: SoundCue? = SoundCue.CHIP_SELECT
) {
    val shape = RoundedCornerShape(MindScrollRadii.pill)
    val bgColor = if (selected) accentColor.copy(alpha = 0.2f) else MindScrollSurfaceElevated
    val borderColor = if (selected) accentColor else MindScrollBorder
    val textColor = if (selected) accentColor else MindScrollTextPrimary
    val interactionSource = remember { MutableInteractionSource() }
    val reducedMotion = rememberReducedMotion()
    val popScale = remember { Animatable(1f) }

    LaunchedEffect(selected) {
        if (selected && popOnSelect && !reducedMotion) {
            popScale.snapTo(1f)
            popScale.animateTo(1.07f, tween(90, easing = MindScrollEasings.TapFeedback))
            popScale.animateTo(1f, MindScrollSprings.Pop)
        }
    }

    Surface(
        modifier = modifier
            .heightIn(min = 40.dp)
            .graphicsLayer {
                scaleX = popScale.value
                scaleY = popScale.value
            }
            .mindScrollPressScale(interactionSource, reducedMotion = reducedMotion)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Checkbox,
                onClick = {
                    if (soundCue != null) SoundEffects.play(soundCue)
                    onClick()
                }
            ),
        shape = shape,
        color = bgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor)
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
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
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
    height: Dp = 10.dp,
    showHighlight: Boolean = true,
    useSpring: Boolean = false,
    sparkAtHead: Boolean = false,
    warnEdgeAbove80: Boolean = false
) {
    val clamped = progress.coerceIn(0f, 1f)
    val reducedMotion = rememberReducedMotion()
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = when {
            reducedMotion -> tween(0)
            useSpring -> spring(dampingRatio = 0.72f, stiffness = 240f)
            else -> tween(
                durationMillis = MindScrollDurations.CHART_DRAW_MS,
                easing = MindScrollEasings.ChartDraw
            )
        },
        label = "mindScrollProgress"
    )
    val shape = RoundedCornerShape(MindScrollRadii.pill)
    val showWarnEdge = warnEdgeAbove80 && clamped >= 0.80f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(trackColor),
        contentAlignment = Alignment.CenterStart
    ) {
        if (showWarnEdge) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = MindScrollCoral.copy(alpha = 0.45f),
                    radius = size.height * 1.1f,
                    center = Offset(size.width - size.height * 0.4f, size.height / 2f)
                )
            }
        }
        if (animatedProgress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .height(height)
                    .clip(shape)
                    .background(accentColor)
            ) {
                if (showHighlight && height >= 8.dp) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .height((height * 0.28f).coerceAtLeast(2.dp))
                            .clip(shape)
                            .background(Color.White.copy(alpha = 0.24f))
                    )
                }
                if (sparkAtHead && animatedProgress >= 0.04f) {
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 2.dp)
                            .size(height)
                    ) {
                        drawSparkFourPoint(center, size.minDimension * 0.44f, Color.White.copy(alpha = 0.92f))
                    }
                }
            }
        }
    }
}

/**
 * Self-drawing circular ring indicator for scores or daily goal progress.
 * Pass [progress] = null for an uncomputed/prototype state.
 */
@Composable
fun MindScrollScoreRing(
    progress: Float?,
    modifier: Modifier = Modifier,
    size: Dp = 120.dp,
    strokeWidth: Dp = 12.dp,
    accentColor: Color = MindScrollAmber,
    trackColor: Color = MindScrollSurfaceElevated,
    pulseNearTarget: Boolean = false,
    centerContent: @Composable BoxScope.() -> Unit
) {
    val target = (progress ?: 0f).coerceIn(0f, 1f)
    val reducedMotion = rememberReducedMotion()
    var revealed by remember { mutableStateOf(reducedMotion) }
    LaunchedEffect(Unit) { revealed = true }

    val animatedProgress by animateFloatAsState(
        targetValue = if (revealed) target else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MindScrollDurations.SCORE_RING_SWEEP_MS,
            easing = MindScrollEasings.Standard
        ),
        label = "mindScrollScoreRing"
    )

    val pulseScale = if (pulseNearTarget && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "ringPulse")
        val p by transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.022f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ringPulseScale"
        )
        p
    } else {
        1f
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = pulseScale
                scaleY = pulseScale
            },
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
                    color = accentColor.copy(alpha = 0.16f),
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx * 1.45f, cap = StrokeCap.Round)
                )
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

/**
 * Shared sliding segmented pill selector used for Trends time windows and compact toggles.
 */
@Composable
fun MindScrollSegmentedPill(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MindScrollAmber,
    activeContentColor: Color = MindScrollOnAmber,
    soundCue: SoundCue? = SoundCue.TAB_SELECT
) {
    if (options.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, options.lastIndex)
    val reducedMotion = rememberReducedMotion()
    val pillShape = RoundedCornerShape(MindScrollRadii.pill)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = pillShape,
        color = MindScrollSurfaceElevated,
        border = BorderStroke(1.dp, MindScrollBorder)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(MindScrollSpacing.xxs)
                .height(44.dp)
        ) {
            val slotWidth = maxWidth / options.size
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * safeIndex,
                animationSpec = if (reducedMotion) {
                    tween(0)
                } else {
                    tween(240, easing = MindScrollEasings.SurfaceEnter)
                },
                label = "segmentedPillSlide"
            )

            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(pillShape)
                    .background(accentColor)
            )

            Row(modifier = Modifier.fillMaxSize()) {
                options.forEachIndexed { index, label ->
                    val selected = index == safeIndex
                    val interactionSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(pillShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    if (!selected && soundCue != null) {
                                        SoundEffects.play(soundCue)
                                    }
                                    onSelect(index)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (selected) activeContentColor else MindScrollTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Collapsible visual-first section with animated chevron and smooth vertical reveal.
 */
@Composable
fun MindScrollExpandableSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
    accentColor: Color = MindScrollAmber,
    summaryContent: (@Composable () -> Unit)? = null,
    expandedContent: @Composable ColumnScope.() -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else MindScrollDurations.STANDARD_MS),
        label = "expandChevron"
    )

    MindScrollCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(MindScrollRadii.default))
                .clickable(role = Role.Button) {
                    SoundEffects.play(if (expanded) SoundCue.TOGGLE_OFF else SoundCue.TOGGLE_ON)
                    onToggle()
                }
                .padding(vertical = MindScrollSpacing.xxs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MindScrollTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!badge.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(MindScrollRadii.pill),
                        color = accentColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            maxLines = 1
                        )
                    }
                }
            }
            Canvas(
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = chevronRotation }
            ) {
                val path = Path().apply {
                    moveTo(size.width * 0.22f, size.height * 0.36f)
                    lineTo(size.width * 0.50f, size.height * 0.66f)
                    lineTo(size.width * 0.78f, size.height * 0.36f)
                }
                drawPath(
                    path = path,
                    color = MindScrollTextSecondary,
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        if (summaryContent != null) {
            Spacer(Modifier.height(MindScrollSpacing.sm))
            summaryContent()
        }

        AnimatedVisibility(
            visible = expanded,
            enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically(spring(dampingRatio = 0.76f, stiffness = 320f)) + fadeIn(tween(200)),
            exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically(spring(dampingRatio = 0.85f, stiffness = 360f)) + fadeOut(tween(150))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = MindScrollSpacing.sm),
                content = expandedContent
            )
        }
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
                MindScrollRiveStage(
                    artboardName = MindScrollRiveArtboards.LOADING,
                    modifier = Modifier.size(120.dp),
                    fallbackContent = {
                        CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            color = MindScrollAmber,
                            strokeWidth = 3.dp
                        )
                    }
                )
            } else {
                MindyMascot(expression = resolvedExpression, size = 72.dp, ambientFloat = true)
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
    LaunchedEffect(Unit) {
        SoundEffects.play(if (destructive) SoundCue.ALERT_SOFT else SoundCue.SHEET_OPEN)
    }
    AlertDialog(
        onDismissRequest = {
            SoundEffects.play(SoundCue.BACK)
            onDismiss()
        },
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
            TextButton(
                onClick = {
                    SoundEffects.play(if (destructive) SoundCue.ALERT_SOFT else SoundCue.CONFIRM)
                    onConfirm()
                }
            ) {
                Text(
                    text = confirmLabel,
                    color = if (destructive) MindScrollCoral else MindScrollAmber,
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
                    text = dismissLabel,
                    color = MindScrollTextSecondary,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    )
}
