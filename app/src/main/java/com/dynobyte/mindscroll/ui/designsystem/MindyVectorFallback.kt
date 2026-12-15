package com.dynobyte.mindscroll.ui.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val MindyBodyPink = Color(0xFFF88983)
private val MindyBodyHi = Color(0xFFFA9992)
private val MindyBodyShade = Color(0xFFC35652)
private val MindyInk = Color(0xFF161514)
private val MindySclera = Color(0xFFF9E4CF)
private val MindyCheek = Color(0xFFF0736C)
private val MindyTear = Color(0xFFC7D4D9)
private val MindyCapPurple = Color(0xFF6E5C9C)

/**
 * Crisp Compose vector Mindy renderer matching the sampled 512x512 Mindy palette and poses.
 * Used cleanly whenever raw `.riv` binaries are absent (e.g. before local `--publish=local` or in Previews).
 */
@Composable
fun MindyVectorFallback(
    mood: Float,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    persona: Int = 0,
    waiting: Boolean = false,
    dizzyOverride: Boolean = false,
    sleepyOverride: Boolean = false,
    proudOverride: Boolean = false,
    determinedOverride: Boolean = false,
    relaxedOverride: Boolean = false,
    nightcap: Boolean = false,
    sparklePulse: Int = 0,
    bobPulse: Int = 0,
    gigglePulse: Int = 0,
    shrugPulse: Int = 0,
    reducedMotion: Boolean = false,
    showPropIndex: Int? = null
) {
    val bobOffset = remember { Animatable(0f) }
    val popScale = remember { Animatable(1f) }
    val giggleRot = remember { Animatable(0f) }
    val shrugLift = remember { Animatable(0f) }
    val waveArm = remember { Animatable(0f) }
    val blinkClose = remember { Animatable(0f) }

    LaunchedEffect(bobPulse) {
        if (bobPulse > 0 && !reducedMotion) {
            launch {
                bobOffset.animateTo(-5f, tween(70, easing = MindScrollEasings.Standard))
                bobOffset.animateTo(0f, MindScrollSprings.Pop)
            }
            launch {
                waveArm.animateTo(1f, tween(90, easing = MindScrollEasings.Standard))
                waveArm.animateTo(0f, MindScrollSprings.Pop)
            }
        }
    }
    LaunchedEffect(sparklePulse) {
        if (sparklePulse > 0 && !reducedMotion) {
            launch {
                popScale.snapTo(1.16f)
                popScale.animateTo(1f, MindScrollSprings.Pop)
            }
            launch {
                giggleRot.snapTo(-8f)
                giggleRot.animateTo(8f, tween(90))
                giggleRot.animateTo(0f, MindScrollSprings.Pop)
            }
        }
    }
    LaunchedEffect(gigglePulse) {
        if (gigglePulse > 0 && !reducedMotion) {
            launch {
                popScale.snapTo(1.16f)
                popScale.animateTo(1f, MindScrollSprings.Pop)
            }
            launch {
                giggleRot.snapTo(-10f)
                giggleRot.animateTo(10f, tween(80))
                giggleRot.animateTo(-6f, tween(70))
                giggleRot.animateTo(0f, MindScrollSprings.Pop)
            }
        }
    }
    LaunchedEffect(shrugPulse) {
        if (shrugPulse > 0 && !reducedMotion) {
            launch {
                shrugLift.animateTo(1f, tween(110, easing = MindScrollEasings.Standard))
                shrugLift.animateTo(0f, MindScrollSprings.Pop)
            }
            launch {
                giggleRot.snapTo(-7f)
                giggleRot.animateTo(7f, tween(90))
                giggleRot.animateTo(0f, MindScrollSprings.Pop)
            }
        }
    }

    val canBlink = !reducedMotion && !dizzyOverride && !sleepyOverride && !relaxedOverride && mood < 85f
    LaunchedEffect(canBlink) {
        if (!canBlink) {
            blinkClose.snapTo(0f)
            return@LaunchedEffect
        }
        while (true) {
            delay(3_600L)
            blinkClose.animateTo(1f, tween(65, easing = MindScrollEasings.Standard))
            blinkClose.animateTo(0f, tween(95, easing = MindScrollEasings.Standard))
        }
    }

    val breathe: Float
    val idleFloatY: Float
    val propBob: Float
    val propTilt: Float
    if (reducedMotion) {
        breathe = 1f
        idleFloatY = 0f
        propBob = 0f
        propTilt = 0f
    } else {
        val inf = rememberInfiniteTransition(label = "mindyIdle")
        val t by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(2800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breathe"
        )
        breathe = 1f + 0.028f * t
        idleFloatY = -2.2f * t
        propBob = -2.8f * t
        propTilt = -5f + 10f * t
    }

    val spinDeg = if (dizzyOverride && !reducedMotion) {
        val inf = rememberInfiniteTransition(label = "dizzySpin")
        val deg by inf.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(900)),
            label = "deg"
        )
        deg
    } else {
        0f
    }

    val tiltDeg by animateFloatAsState(
        targetValue = when {
            waiting -> -8f
            mood >= 60f -> -4f
            else -> 0f
        },
        animationSpec = tween(if (reducedMotion) 0 else MindScrollDurations.STANDARD_MS),
        label = "headTilt"
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    translationY = (bobOffset.value + idleFloatY) * density
                    scaleX = popScale.value
                    scaleY = popScale.value * breathe
                    rotationZ = tiltDeg + giggleRot.value
                }
        ) {
            val s = this.size.minDimension / 100f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f

            // Feet
            drawRoundRect(
                color = MindyBodyPink,
                topLeft = Offset(cx - 18f * s, cy + 25f * s),
                size = Size(12f * s, 14f * s),
                cornerRadius = CornerRadius(5f * s)
            )
            drawRoundRect(
                color = MindyBodyPink,
                topLeft = Offset(cx + 6f * s, cy + 25f * s),
                size = Size(12f * s, 14f * s),
                cornerRadius = CornerRadius(5f * s)
            )

            // Main brain lobes
            val lobes = listOf(
                Offset(cx - 16f * s, cy - 16f * s) to 18f * s,
                Offset(cx + 15f * s, cy - 16f * s) to 18f * s,
                Offset(cx - 24f * s, cy + 2f * s) to 16f * s,
                Offset(cx + 24f * s, cy + 2f * s) to 16f * s,
                Offset(cx, cy - 22f * s) to 17f * s
            )
            for ((pos, rad) in lobes) {
                drawCircle(color = MindyBodyShade, radius = rad + 1.2f * s, center = pos + Offset(0f, 1.8f * s))
            }
            drawRoundRect(
                color = MindyBodyShade,
                topLeft = Offset(cx - 33f * s, cy - 16f * s),
                size = Size(66f * s, 45f * s),
                cornerRadius = CornerRadius(22f * s)
            )
            for ((pos, rad) in lobes) {
                drawCircle(color = MindyBodyPink, radius = rad, center = pos)
            }
            drawRoundRect(
                color = MindyBodyPink,
                topLeft = Offset(cx - 32f * s, cy - 15f * s),
                size = Size(64f * s, 42f * s),
                cornerRadius = CornerRadius(21f * s)
            )
            // Soft highlight arc
            drawArc(
                color = MindyBodyHi,
                startAngle = 200f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(cx - 24f * s, cy - 34f * s),
                size = Size(48f * s, 26f * s),
                style = Stroke(width = 3.2f * s, cap = StrokeCap.Round)
            )

            // Arms (idle wave, cheer, and shrug gestures)
            val cheerLift = waveArm.value.coerceAtLeast(if (proudOverride || gigglePulse > 0) 1f else 0f)
            val shrug = shrugLift.value
            val leftEndY = cy + (20f - 28f * cheerLift - 22f * shrug) * s
            val leftEndX = cx - (34f + 7f * cheerLift + 10f * shrug) * s
            val rightEndY = cy + (20f - 28f * cheerLift - 22f * shrug) * s
            val rightEndX = cx + (34f + 7f * cheerLift + 10f * shrug) * s
            val shoulderY = cy + (6f - 5f * shrug) * s
            drawLine(MindyBodyPink, Offset(cx - 31f * s, shoulderY), Offset(leftEndX, leftEndY), 6.8f * s, StrokeCap.Round)
            drawLine(MindyBodyPink, Offset(cx + 31f * s, shoulderY), Offset(rightEndX, rightEndY), 6.8f * s, StrokeCap.Round)

            // Cheeks
            drawOval(MindyCheek, Offset(cx - 27f * s, cy + 7f * s), Size(9f * s, 5.5f * s))
            drawOval(MindyCheek, Offset(cx + 18f * s, cy + 7f * s), Size(9f * s, 5.5f * s))

            // Eyes (including smooth periodic blink)
            val eyeY = cy - 4f * s
            val eyeLX = cx - 12f * s
            val eyeRX = cx + 12f * s
            val blinkAmt = blinkClose.value.coerceIn(0f, 1f)
            when {
                dizzyOverride -> {
                    for (ex in listOf(eyeLX, eyeRX)) {
                        drawCircle(MindyInk, 10.5f * s, Offset(ex, eyeY))
                        drawCircle(MindySclera, 9f * s, Offset(ex, eyeY))
                        rotate(spinDeg, pivot = Offset(ex, eyeY)) {
                            drawArc(MindyInk, 0f, 250f, false, Offset(ex - 6f * s, eyeY - 6f * s), Size(12f * s, 12f * s), style = Stroke(2.2f * s, cap = StrokeCap.Round))
                            drawArc(MindyInk, 90f, 220f, false, Offset(ex - 3f * s, eyeY - 3f * s), Size(6f * s, 6f * s), style = Stroke(1.8f * s, cap = StrokeCap.Round))
                        }
                    }
                }
                sleepyOverride || relaxedOverride -> {
                    val sweep = if (relaxedOverride) -180f else 180f
                    val topY = if (relaxedOverride) eyeY - 3f * s else eyeY - 6f * s
                    for (ex in listOf(eyeLX, eyeRX)) {
                        drawArc(MindyInk, 0f, sweep, false, Offset(ex - 8f * s, topY), Size(16f * s, 10f * s), style = Stroke(2.6f * s, cap = StrokeCap.Round))
                    }
                }
                blinkAmt > 0.6f -> {
                    for (ex in listOf(eyeLX, eyeRX)) {
                        drawArc(MindyInk, 15f, 150f, false, Offset(ex - 8f * s, eyeY - 2f * s), Size(16f * s, 7f * s), style = Stroke(2.6f * s, cap = StrokeCap.Round))
                    }
                }
                mood >= 85f -> {
                    // Overwhelmed squeezed eyes + tears
                    for ((ex, sign) in listOf(eyeLX to 1f, eyeRX to -1f)) {
                        val p = Path().apply {
                            moveTo(ex - 7f * s * sign, eyeY - 5f * s)
                            lineTo(ex + 6f * s * sign, eyeY)
                            lineTo(ex - 7f * s * sign, eyeY + 5f * s)
                        }
                        drawPath(p, MindyInk, style = Stroke(2.8f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        drawOval(MindyTear, Offset(ex - 4f * s, eyeY + 5f * s), Size(8f * s, 13f * s))
                    }
                }
                persona == 2 -> {
                    // Minimal dot eyes
                    val dotH = (9.5f * (1f - 0.7f * blinkAmt)).coerceAtLeast(2.5f) * s
                    drawOval(MindyInk, Offset(eyeLX - 3.2f * s, eyeY - dotH / 2f), Size(6.4f * s, dotH))
                    drawOval(MindyInk, Offset(eyeRX - 3.2f * s, eyeY - dotH / 2f), Size(6.4f * s, dotH))
                }
                else -> {
                    val scaleY = (1f - 0.85f * blinkAmt).coerceIn(0.15f, 1f)
                    for (ex in listOf(eyeLX, eyeRX)) {
                        val h = 24f * scaleY * s
                        val ih = 21f * scaleY * s
                        val ph = 13.5f * scaleY * s
                        drawOval(MindyInk, Offset(ex - 9.5f * s, eyeY - h / 2f), Size(19f * s, h))
                        drawOval(MindySclera, Offset(ex - 8f * s, eyeY - ih / 2f), Size(16f * s, ih))
                        drawOval(MindyInk, Offset(ex - 5f * s, eyeY - ph / 2f), Size(10f * s, ph))
                        if (scaleY > 0.45f) {
                            drawCircle(Color.White, 2.2f * s, Offset(ex - 2f * s, eyeY - 3f * scaleY * s))
                        }
                        if (mood >= 65f) {
                            drawArc(MindyBodyShade, 180f, 180f, true, Offset(ex - 8.5f * s, eyeY - 11f * s), Size(17f * s, 14f * s))
                            drawLine(MindyInk, Offset(ex - 8f * s, eyeY - 4f * s), Offset(ex + 8f * s, eyeY - 4f * s), 2.2f * s, StrokeCap.Round)
                        }
                    }
                }
            }

            // Brows
            if (persona != 2) {
                val browY = eyeY - 15f * s
                when {
                    determinedOverride -> {
                        drawLine(MindyInk, Offset(eyeLX - 6f * s, browY - 1f * s), Offset(eyeLX + 6f * s, browY + 3f * s), 2.5f * s, StrokeCap.Round)
                        drawLine(MindyInk, Offset(eyeRX + 6f * s, browY - 1f * s), Offset(eyeRX - 6f * s, browY + 3f * s), 2.5f * s, StrokeCap.Round)
                    }
                    persona == 1 || mood in 40f..59f || waiting -> {
                        drawArc(MindyInk, 195f, 150f, false, Offset(eyeLX - 7f * s, browY - 5f * s), Size(14f * s, 8f * s), style = Stroke(2.4f * s, cap = StrokeCap.Round))
                        drawLine(MindyInk, Offset(eyeRX - 6f * s, browY + 1f * s), Offset(eyeRX + 6f * s, browY + 1f * s), 2.4f * s, StrokeCap.Round)
                    }
                    mood >= 65f -> {
                        drawLine(MindyInk, Offset(eyeLX - 6f * s, browY + 3f * s), Offset(eyeLX + 6f * s, browY - 1f * s), 2.4f * s, StrokeCap.Round)
                        drawLine(MindyInk, Offset(eyeRX - 6f * s, browY - 1f * s), Offset(eyeRX + 6f * s, browY + 3f * s), 2.4f * s, StrokeCap.Round)
                    }
                    else -> {
                        drawArc(MindyInk, 200f, 140f, false, Offset(eyeLX - 6f * s, browY - 2f * s), Size(12f * s, 6f * s), style = Stroke(2.3f * s, cap = StrokeCap.Round))
                        drawArc(MindyInk, 200f, 140f, false, Offset(eyeRX - 6f * s, browY - 2f * s), Size(12f * s, 6f * s), style = Stroke(2.3f * s, cap = StrokeCap.Round))
                    }
                }
            }

            // Mouth
            val mouthY = cy + 10f * s
            when {
                dizzyOverride || waiting || mood in 20f..39f -> {
                    drawOval(MindyInk, Offset(cx - 3.8f * s, mouthY - 4f * s), Size(7.6f * s, 9f * s))
                }
                proudOverride || gigglePulse > 0 -> {
                    drawArc(MindyInk, 0f, 180f, true, Offset(cx - 8f * s, mouthY - 4f * s), Size(16f * s, 12f * s))
                }
                mood >= 65f -> {
                    drawArc(MindyInk, 195f, 150f, false, Offset(cx - 7f * s, mouthY + 1f * s), Size(14f * s, 9f * s), style = Stroke(2.5f * s, cap = StrokeCap.Round))
                }
                persona == 1 || mood in 40f..59f -> {
                    drawArc(MindyInk, 15f, 120f, false, Offset(cx - 6f * s, mouthY - 4f * s), Size(14f * s, 9f * s), style = Stroke(2.5f * s, cap = StrokeCap.Round))
                }
                else -> {
                    drawArc(MindyInk, 20f, 140f, false, Offset(cx - 6.5f * s, mouthY - 5f * s), Size(13f * s, 10f * s), style = Stroke(2.6f * s, cap = StrokeCap.Round))
                }
            }

            // Sweat drop for wobbly mood
            if (mood in 40f..64f && !waiting && !dizzyOverride) {
                val sd = Path().apply {
                    moveTo(cx + 27f * s, cy - 30f * s)
                    quadraticTo(cx + 33f * s, cy - 19f * s, cx + 27f * s, cy - 16f * s)
                    quadraticTo(cx + 21f * s, cy - 19f * s, cx + 27f * s, cy - 30f * s)
                }
                drawPath(sd, MindyInk, style = Stroke(2.2f * s))
                drawPath(sd, MindyTear)
            }

            // Sparkle flash / curious ? / nightcap
            if (waiting) {
                drawCircle(MindScrollAmber, 4f * s, Offset(cx - 32f * s, cy - 32f * s))
                drawArc(MindScrollAmber, 180f, 240f, false, Offset(cx - 38f * s, cy - 45f * s), Size(12f * s, 12f * s), style = Stroke(2.6f * s, cap = StrokeCap.Round))
            }
            if (nightcap) {
                val cap = Path().apply {
                    moveTo(cx - 22f * s, cy - 30f * s)
                    quadraticTo(cx - 4f * s, cy - 52f * s, cx + 24f * s, cy - 42f * s)
                    lineTo(cx + 22f * s, cy - 28f * s)
                    close()
                }
                drawPath(cap, MindyCapPurple)
                drawRoundRect(MindySclera, Offset(cx - 24f * s, cy - 33f * s), Size(46f * s, 8f * s), CornerRadius(4f * s))
                drawCircle(MindySclera, 5f * s, Offset(cx + 26f * s, cy - 38f * s))
            }
            if (sparklePulse > 0 || proudOverride) {
                drawSparkFourPoint(Offset(cx - 33f * s, cy - 32f * s), 6f * s, MindScrollAmber)
            }
            if (sleepyOverride) {
                drawLine(MindScrollAmber, Offset(cx + 22f * s, cy - 38f * s), Offset(cx + 32f * s, cy - 38f * s), 2.2f * s, StrokeCap.Round)
                drawLine(MindScrollAmber, Offset(cx + 32f * s, cy - 38f * s), Offset(cx + 22f * s, cy - 29f * s), 2.2f * s, StrokeCap.Round)
                drawLine(MindScrollAmber, Offset(cx + 22f * s, cy - 29f * s), Offset(cx + 32f * s, cy - 29f * s), 2.2f * s, StrokeCap.Round)
            }
            if (showPropIndex != null) {
                val propCenter = Offset(cx + 35f * s, cy + (4f + propBob) * s)
                rotate(propTilt, pivot = propCenter) {
                    drawBreakPropIcon(showPropIndex, propCenter, 13.5f * s)
                }
            }
        }
    }
}

internal fun DrawScope.drawSparkFourPoint(center: Offset, radius: Float, color: Color) {
    val inner = radius * 0.32f
    val p = Path()
    for (i in 0 until 8) {
        val a = -PI / 2.0 + i * PI / 4.0
        val r = if (i % 2 == 0) radius else inner
        val x = center.x + (r * cos(a)).toFloat()
        val y = center.y + (r * sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, color)
}

internal fun DrawScope.drawBreakPropIcon(propIndex: Int, center: Offset, radius: Float) {
    val color = when (propIndex) {
        1 -> Color(0xFF9FD3E6)
        2 -> Color(0xFF8A4B1E)
        3 -> MindScrollCoral
        6 -> MindScrollLime
        else -> MindScrollAmber
    }
    drawCircle(MindyInk, radius + 1.5f, center)
    when (propIndex) {
        0 -> drawRoundRect(color, Offset(center.x - radius * 0.8f, center.y - radius * 0.4f), Size(radius * 1.6f, radius * 0.85f), CornerRadius(radius * 0.35f))
        1 -> drawRect(color, Offset(center.x - radius * 0.5f, center.y - radius * 0.7f), Size(radius, radius * 1.4f))
        2 -> drawRoundRect(MindySclera, Offset(center.x - radius * 0.75f, center.y - radius * 0.6f), Size(radius * 1.5f, radius * 1.2f), CornerRadius(3f))
        3 -> drawArc(color, 180f, 180f, false, Offset(center.x - radius * 0.65f, center.y - radius * 0.6f), Size(radius * 1.3f, radius * 1.2f), style = Stroke(radius * 0.28f))
        4 -> drawLine(color, Offset(center.x - radius * 0.6f, center.y + radius * 0.6f), Offset(center.x + radius * 0.6f, center.y - radius * 0.6f), radius * 0.35f, StrokeCap.Round)
        5 -> drawCircle(color, radius * 0.78f, center)
        else -> drawSparkFourPoint(center, radius * 0.85f, color)
    }
}

@Composable
fun UiLockUnlockFallback(unlocked: Boolean, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        val bodyColor = if (unlocked) MindScrollLime else MindScrollAmber
        val shackleX = if (unlocked) 6f * s else 7f * s
        val shackleTop = if (unlocked) 2.5f * s else 4.5f * s
        drawArc(
            color = MindyTear,
            startAngle = 180f,
            sweepAngle = if (unlocked) 135f else 180f,
            useCenter = false,
            topLeft = Offset(shackleX, shackleTop),
            size = Size(10f * s, 9f * s),
            style = Stroke(2.2f * s, cap = StrokeCap.Round)
        )
        drawRoundRect(
            color = bodyColor,
            topLeft = Offset(5f * s, 10.5f * s),
            size = Size(14f * s, 10.5f * s),
            cornerRadius = CornerRadius(3f * s)
        )
        drawCircle(MindyInk, 1.5f * s, Offset(12f * s, 15.5f * s))
    }
}

@Composable
fun UiMoonStarsFallback(breached: Boolean, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 28f
        val color = if (breached) MindScrollCoral else MindScrollAmber
        drawCircle(color, 8.5f * s, Offset(12.5f * s, 15f * s))
        drawCircle(Color(0xFF191A17), 7f * s, Offset(16f * s, 12.5f * s))
        if (!breached) {
            drawSparkFourPoint(Offset(21f * s, 7.5f * s), 3.2f * s, MindySclera)
            drawSparkFourPoint(Offset(17.5f * s, 13f * s), 2f * s, MindySclera)
        }
    }
}

@Composable
fun UiCheckPopFallback(checked: Boolean, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val reducedMotion = rememberReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.85f,
        animationSpec = if (reducedMotion) tween(0) else MindScrollSprings.Pop,
        label = "checkPop"
    )
    Canvas(modifier = modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }) {
        val s = this.size.minDimension / 24f
        if (checked) {
            drawCircle(MindScrollLime, 10f * s, Offset(12f * s, 12f * s))
            val p = Path().apply {
                moveTo(7.5f * s, 12.2f * s)
                lineTo(10.8f * s, 15.5f * s)
                lineTo(16.8f * s, 8.8f * s)
            }
            drawPath(p, MindyInk, style = Stroke(2.4f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        } else {
            drawCircle(MindScrollBorder, 9f * s, Offset(12f * s, 12f * s), style = Stroke(2f * s))
        }
    }
}

@Composable
fun UiSleepingMiniFallback(modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 24f
        drawCircle(MindyBodyPink, 8.5f * s, Offset(11f * s, 14f * s))
        drawArc(MindyInk, 15f, 150f, false, Offset(6f * s, 11.5f * s), Size(4.2f * s, 3f * s), style = Stroke(1.6f * s, cap = StrokeCap.Round))
        drawArc(MindyInk, 15f, 150f, false, Offset(12f * s, 11.5f * s), Size(4.2f * s, 3f * s), style = Stroke(1.6f * s, cap = StrokeCap.Round))
        // Small floating 'z'
        val z = Path().apply {
            moveTo(16f * s, 4f * s)
            lineTo(20.5f * s, 4f * s)
            lineTo(16f * s, 8.5f * s)
            lineTo(20.5f * s, 8.5f * s)
        }
        drawPath(z, MindScrollAmber, style = Stroke(1.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun UiRefreshMindyFallback(
    pullProgress: Float,
    refreshing: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    val reducedMotion = rememberReducedMotion()
    val rot = if (refreshing && !reducedMotion) {
        val t = rememberInfiniteTransition(label = "refreshSpin")
        val a by t.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Restart),
            label = "refreshSpinDeg"
        )
        a
    } else {
        pullProgress.coerceIn(0f, 1f) * 180f
    }
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 32f
        val p = if (refreshing) 1f else pullProgress.coerceIn(0f, 1f)
        drawCircle(MindScrollAmber.copy(alpha = 0.25f + 0.55f * p), 14f * s, center, style = Stroke(2.2f * s))
        rotate(rot, pivot = center) {
            drawCircle(MindyBodyPink, 9.5f * s, center)
            drawCircle(MindySclera, 2.3f * s, Offset(12.5f * s, 14f * s))
            drawCircle(MindySclera, 2.3f * s, Offset(19.5f * s, 14f * s))
            drawCircle(MindyInk, 1.3f * s, Offset(12.5f * s, 13.5f * s))
            drawCircle(MindyInk, 1.3f * s, Offset(19.5f * s, 13.5f * s))
        }
    }
}

@Composable
fun UiSparkBurstFallback(burstKey: Int, modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val reducedMotion = rememberReducedMotion()
    val scale = remember { Animatable(if (reducedMotion) 1f else 0.7f) }
    LaunchedEffect(burstKey) {
        if (!reducedMotion) {
            scale.snapTo(0.55f)
            scale.animateTo(1.18f, tween(130, easing = MindScrollEasings.Standard))
            scale.animateTo(1f, MindScrollSprings.Pop)
        }
    }
    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
    ) {
        drawSparkFourPoint(center, this.size.minDimension * 0.45f, MindScrollAmber)
    }
}
