package com.dynobyte.mindscroll.ui.designsystem

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode

object MindScrollDurations {
    const val TAP_FEEDBACK_MS = 120
    const val FAST_MS = 120
    const val SURFACE_ENTER_MS = 280
    const val STANDARD_MS = 280
    const val MASCOT_POP_MS = 320
    const val CHART_DRAW_MS = 500
    const val EMPHASIZED_MS = 500
}

object MindScrollEasings {
    val TapFeedback = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val MascotPop = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
    val SurfaceEnter = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val ChartDraw = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
}

/**
 * Returns true when system animator duration scale is disabled (0f), so MindScroll can
 * replace decorative or multi-step transitions with instant state updates.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    if (LocalInspectionMode.current) return false
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Throwable) {
            false
        }
    }
}

/**
 * Applies Stitch's crisp active press-down scale (0.95f) while respecting reduced motion.
 */
fun Modifier.mindScrollPressScale(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
    reducedMotion: Boolean = false
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val targetScale = if (enabled && pressed && !reducedMotion) 0.95f else 1f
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
