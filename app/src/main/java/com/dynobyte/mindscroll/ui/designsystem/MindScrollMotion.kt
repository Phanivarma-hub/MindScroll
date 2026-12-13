package com.dynobyte.mindscroll.ui.designsystem

import android.content.Context
import android.provider.Settings
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object MindScrollDurations {
    const val CHUNKY_PRESS_MS = 80
    const val TAP_FEEDBACK_MS = 120
    const val MICRO_MS = 120
    const val FAST_MS = 120
    const val ODOMETER_ROLL_MS = 140
    const val STANDARD_MS = 250
    const val SURFACE_ENTER_MS = 280
    const val MASCOT_POP_MS = 320
    const val EMPHASIS_MS = 400
    const val EMPHASIZED_MS = 500
    const val CHART_DRAW_MS = 560
    const val REWARD_SKIPPABLE_AFTER_MS = 600
    const val SCORE_RING_SWEEP_MS = 800
    const val TREND_CURVE_DRAW_MS = 900
    const val CONFETTI_MS = 900
    const val CELEBRATION_MIN_MS = 1600
    const val CELEBRATION_MAX_MS = 2500
    const val CELEBRATION_MS = 2500
    const val BAR_STAGGER_MS = 50
    const val TOPIC_STAGGER_MS = 40
}

object MindScrollEasings {
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val TapFeedback = Standard
    val MascotPop = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
    val SurfaceEnter = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val ChartDraw = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
}

object MindScrollSprings {
    val MascotBounce = spring<Float>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
    val Pop = spring<Float>(
        dampingRatio = 0.6f,
        stiffness = 300f
    )
    val PillSlide = spring<Float>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMediumLow
    )
}

fun isSystemReducedMotion(context: Context): Boolean = try {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    ) == 0f
} catch (_: Throwable) {
    false
}

/**
 * Returns true when system animator duration scale is disabled (0f), so MindScroll can
 * replace decorative or multi-step transitions with instant state updates.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    if (LocalInspectionMode.current) return false
    val context = LocalContext.current
    return remember(context) { isSystemReducedMotion(context) }
}

/**
 * Translates a tactile button downward into its 3D bottom edge over [MindScrollDurations.CHUNKY_PRESS_MS].
 */
fun Modifier.mindScrollChunkyPress(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    pressDepth: Dp = 3.5.dp,
    reducedMotion: Boolean = false
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val targetDp = if (enabled && pressed) pressDepth.value else 0f
    val offsetY by animateFloatAsState(
        targetValue = targetDp,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MindScrollDurations.CHUNKY_PRESS_MS,
            easing = MindScrollEasings.Standard
        ),
        label = "mindScrollChunkyPress"
    )
    graphicsLayer {
        translationY = offsetY * density
    }
}

/**
 * Applies crisp active press-down scale (0.96f) while respecting reduced motion.
 */
fun Modifier.mindScrollPressScale(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    reducedMotion: Boolean = false
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val targetScale = if (enabled && pressed && !reducedMotion) 0.96f else 1f
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MindScrollDurations.TAP_FEEDBACK_MS,
            easing = MindScrollEasings.TapFeedback
        ),
        label = "mindScrollPressScale"
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Staggers section entrance with a short upward slide and fade; instant when [reducedMotion] is true.
 */
fun Modifier.mindScrollStaggerEnter(
    index: Int,
    reducedMotion: Boolean = false
): Modifier = composed {
    if (reducedMotion) return@composed this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        val delayMs = (index.coerceIn(0, 6) * 45L)
        if (delayMs > 0L) delay(delayMs)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = MindScrollDurations.SURFACE_ENTER_MS,
                easing = MindScrollEasings.SurfaceEnter
            )
        )
    }
    val value = progress.value
    graphicsLayer {
        alpha = value
        translationY = (1f - value) * 24f
    }
}

/**
 * Animates an integer counter smoothly from 0 on initial composition and between updates.
 */
@Composable
fun rememberCountUpInt(
    target: Int,
    durationMillis: Int = MindScrollDurations.CHART_DRAW_MS
): Int {
    val reducedMotion = rememberReducedMotion()
    if (reducedMotion) return target
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val animated by animateIntAsState(
        targetValue = if (started) target else 0,
        animationSpec = tween(
            durationMillis = durationMillis,
            easing = MindScrollEasings.ChartDraw
        ),
        label = "countUpInt"
    )
    return animated
}

/**
 * Animates a floating-point metric smoothly from 0f on initial composition and between updates.
 */
@Composable
fun rememberCountUpFloat(
    target: Float,
    durationMillis: Int = MindScrollDurations.CHART_DRAW_MS
): Float {
    val reducedMotion = rememberReducedMotion()
    if (reducedMotion) return target
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val animated by animateFloatAsState(
        targetValue = if (started) target else 0f,
        animationSpec = tween(
            durationMillis = durationMillis,
            easing = MindScrollEasings.ChartDraw
        ),
        label = "countUpFloat"
    )
    return animated
}

private data class ConfettiParticle(
    val angleRad: Float,
    val speedFactor: Float,
    val spinDeg: Float,
    val widthDp: Float,
    val heightDp: Float,
    val color: Color,
    val isCircle: Boolean
)

/**
 * One-shot 900 ms confetti burst rendered on Canvas whenever [trigger] increments above 0.
 * Automatically skipped when [rememberReducedMotion] is true.
 */
@Composable
fun ConfettiBurstOverlay(
    trigger: Int,
    modifier: Modifier = Modifier,
    colors: List<Color> = listOf(MindScrollAmber, MindScrollLime, MindScrollCoral, MindScrollTextPrimary)
) {
    val reducedMotion = rememberReducedMotion()
    if (reducedMotion || trigger <= 0) return

    val progress = remember { Animatable(0f) }
    val particles = remember(trigger, colors) {
        List(26) { i ->
            val spread = -PI.toFloat() * 0.92f + (PI.toFloat() * 0.84f) * (i / 25f)
            val jitter = ((i * 37) % 13 - 6) * 0.04f
            ConfettiParticle(
                angleRad = spread + jitter,
                speedFactor = 0.55f + ((i * 19) % 10) * 0.065f,
                spinDeg = ((i % 2) * 2 - 1) * (160f + (i * 23) % 180),
                widthDp = 5f + (i % 3) * 2f,
                heightDp = 9f + (i % 4) * 2f,
                color = colors[i % colors.size],
                isCircle = i % 4 == 0
            )
        }
    }

    LaunchedEffect(trigger) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = MindScrollDurations.CONFETTI_MS,
                easing = LinearEasing
            )
        )
    }

    val t = progress.value
    if (t <= 0f || t >= 1f) return

    Canvas(modifier = modifier) {
        val origin = Offset(size.width * 0.5f, size.height * 0.45f)
        val maxRadius = size.minDimension * 0.55f
        val gravity = maxRadius * 0.68f * t * t
        val alpha = (1f - t).coerceIn(0f, 1f)

        particles.forEach { p ->
            val distance = maxRadius * p.speedFactor * (1f - (1f - t) * (1f - t))
            val x = origin.x + cos(p.angleRad) * distance
            val y = origin.y + sin(p.angleRad) * distance + gravity
            val particleColor = p.color.copy(alpha = alpha)

            if (p.isCircle) {
                drawCircle(
                    color = particleColor,
                    radius = (p.widthDp * 0.55f).dp.toPx(),
                    center = Offset(x, y)
                )
            } else {
                rotate(degrees = p.spinDeg * t, pivot = Offset(x, y)) {
                    val w = p.widthDp.dp.toPx()
                    val h = p.heightDp.dp.toPx()
                    drawRect(
                        color = particleColor,
                        topLeft = Offset(x - w / 2f, y - h / 2f),
                        size = Size(w, h)
                    )
                }
            }
        }
    }
}
