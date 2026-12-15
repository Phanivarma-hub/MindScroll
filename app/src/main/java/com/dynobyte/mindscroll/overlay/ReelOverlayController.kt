package com.dynobyte.mindscroll.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.debug.HealthState
import com.dynobyte.mindscroll.reels.ReelStats
import com.dynobyte.mindscroll.reels.ReelTracker
import com.dynobyte.mindscroll.ui.designsystem.MindScrollDurations
import com.dynobyte.mindscroll.ui.designsystem.MindScrollEasings
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveArtboards
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveAsset
import com.dynobyte.mindscroll.ui.designsystem.MindyVectorFallback
import com.dynobyte.mindscroll.ui.designsystem.computeContinuousMood
import com.dynobyte.mindscroll.ui.designsystem.formatPillDuration
import com.dynobyte.mindscroll.ui.designsystem.isMinimalTone
import com.dynobyte.mindscroll.ui.designsystem.isSystemReducedMotion
import com.dynobyte.mindscroll.ui.designsystem.moodBandFor
import com.dynobyte.mindscroll.ui.designsystem.pillProgressToNextTen
import com.dynobyte.mindscroll.util.AppPrefs
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

private const val TAG = "MS_R"

private val PillCream = Color(0xFFFFE9C7)
private val PillInk = Color(0xFF5A3A1E)
private val PillMuted = Color(0xFF8A6A4A)
private val PillTrack = Color(0x408A6A4A)
private val PillContrastRim = Color(0x555A3A1E)
private val PillAmber = Color(0xFFE8B26A)
private val PillCoral = Color(0xFFF28F9B)

private const val IDLE_DIM_DELAY_MS = 3_000L
private const val EXPANDED_DURATION_MS = 3_000L
private const val SNOOZE_15_MIN_MS = 15L * 60_000L

/**
 * Floating reel counter pill hosted inside `ScrollWatcherService` via a `ComposeView` with an
 * explicit [OverlayLifecycleOwner]. Displays Mindy's continuous mood, a progress border toward the
 * next 10-reel break card, 140ms odometer count rolls, every-5 sparkles, fast-skip dizzy bursts,
 * 3s idle dim, 3s tap expansion, long-press snooze options, and left/center/right-snapping drag
 * persistence (centered horizontally by default).
 */
class ReelOverlayController(private val serviceContext: AccessibilityService) {

    private val context: Context = serviceContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private val overlayUiState = MutableStateFlow(PillOverlayUiState())
    private var rootView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var windowParams: WindowManager.LayoutParams? = null

    private var attached = false
    private var syncJob: Job? = null
    private var unsnoozeJob: Job? = null

    data class PillOverlayUiState(
        val sessionCount: Int = 0,
        val effectiveMoodCount: Int = 0,
        val mood: Float = 0f,
        val progress: Float = 0f,
        val elapsedMs: Long = 0L,
        val skipCount: Int = 0,
        val burstTick: Int = 0,
        val minimalTone: Boolean = false,
        val systemReducedMotion: Boolean = false
    )

    fun attach() {
        if (syncJob != null) return
        val prefsFlow = combine(
            AppPrefs.collectionEnabled,
            AppPrefs.overlayEnabled,
            AppPrefs.overlayShowAlways,
            AppPrefs.pillSnoozeUntilMs,
            AppPrefs.pillHiddenDayKey
        ) { col, ov, always, snoozeUntil, hiddenDay ->
            PrefsInputs(col, ov, always, snoozeUntil, hiddenDay)
        }
        val busFlow = combine(
            MindyOverlayBus.fastSkipBurstCount,
            MindyOverlayBus.breakMoodResetCount,
            AppPrefs.reminderPersonality
        ) { burstCount, breakBaseline, personality ->
            BusInputs(burstCount, breakBaseline, personality)
        }
        syncJob = scope.launch {
            combine(
                prefsFlow,
                ReelTracker.stats,
                ReelTracker.foregroundPackage,
                ReelTracker.screenOn,
                busFlow
            ) { prefs, stats, foreground, screenOn, bus ->
                reconcile(prefs, stats, foreground, screenOn, bus)
            }.collect {}
        }
    }

    fun detach() {
        syncJob?.cancel()
        syncJob = null
        unsnoozeJob?.cancel()
        unsnoozeJob = null
        removeOverlay("detach")
        scope.cancel()
    }

    private data class PrefsInputs(
        val collectionEnabled: Boolean,
        val overlayEnabled: Boolean,
        val showAlways: Boolean,
        val snoozeUntilMs: Long,
        val hiddenDayKey: String
    )

    private data class BusInputs(
        val burstCount: Int,
        val breakBaseline: Int,
        val personality: String
    )

    private fun reconcile(
        prefs: PrefsInputs,
        stats: ReelStats,
        foreground: String?,
        screenOn: Boolean,
        bus: BusInputs
    ) {
        val now = System.currentTimeMillis()
        val today = LocalDate.now().toString()
        val suppressed = !prefs.showAlways &&
            ((prefs.hiddenDayKey == today && today.isNotBlank()) || prefs.snoozeUntilMs > now)

        if (suppressed && prefs.snoozeUntilMs > now) {
            scheduleUnsnoozeWake(prefs.snoozeUntilMs - now)
        }

        val watchedForeground = foreground
            ?.takeIf { WatchedApps.isWatched(it) && it != context.packageName }
        val shouldShow = prefs.collectionEnabled &&
            prefs.overlayEnabled &&
            screenOn &&
            watchedForeground != null &&
            (stats.inReelsMode || prefs.showAlways) &&
            !suppressed

        if (!shouldShow) {
            val reason = when {
                suppressed -> "snoozed-or-hidden"
                !prefs.overlayEnabled -> "disabled"
                !prefs.collectionEnabled -> "collection-off"
                !screenOn -> "screen-off"
                watchedForeground == null -> "not-watched-foreground"
                else -> "not-in-reels"
            }
            removeOverlay(reason)
            return
        }

        val rawCount = stats.sessionCount.coerceAtLeast(0)
        val effectiveCount = (rawCount - bus.breakBaseline).coerceAtLeast(0)
        val skipRate = if (rawCount > 0) {
            (stats.sessionSkipCount.toFloat() / rawCount).coerceIn(0f, 1f)
        } else {
            0f
        }
        val mood = computeContinuousMood(effectiveCount, skipRate)
        overlayUiState.value = PillOverlayUiState(
            sessionCount = rawCount,
            effectiveMoodCount = effectiveCount,
            mood = mood,
            progress = pillProgressToNextTen(effectiveCount),
            elapsedMs = stats.sessionElapsedMs,
            skipCount = stats.sessionSkipCount,
            burstTick = bus.burstCount,
            minimalTone = isMinimalTone(bus.personality),
            systemReducedMotion = isSystemReducedMotion(context)
        )

        if (!attached) {
            addOverlay()
        }
    }

    private fun scheduleUnsnoozeWake(delayMs: Long) {
        unsnoozeJob?.cancel()
        unsnoozeJob = scope.launch {
            delay(delayMs.coerceIn(500L, SNOOZE_15_MIN_MS + 1000L))
            // Re-trigger visibility check smoothly once 15 min snooze finishes
            ReelTracker.tick()
        }
    }

    private fun addOverlay() {
        if (attached) return
        val density = context.resources.displayMetrics.density
        val metrics = context.resources.displayMetrics
        val maxSafeOffsetX = (metrics.widthPixels / 2 - (72 * density).roundToInt()).coerceAtLeast(0)
        val initialX = AppPrefs.overlayCenterOffsetX().coerceIn(-maxSafeOffsetX, maxSafeOffsetX)
        val savedY = AppPrefs.overlayY().coerceAtLeast((8 * density).roundToInt())

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = initialX
            y = savedY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = WindowInsets.Type.statusBars() or
                    WindowInsets.Type.navigationBars() or
                    WindowInsets.Type.displayCutout()
            }
        }

        val owner = OverlayLifecycleOwner()
        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val state by overlayUiState.collectAsState()
                ReelPillOverlayContent(
                    state = state,
                    onDragDelta = { dx, dy -> updateWindowPosition(dx, dy) },
                    onDragEnd = { snapToNearestAnchor() },
                    onSnooze15Min = {
                        AppPrefs.snoozePillFor(SNOOZE_15_MIN_MS)
                        removeOverlay("snooze-15m")
                    },
                    onHideToday = {
                        AppPrefs.hidePillForToday(LocalDate.now().toString())
                        removeOverlay("hide-today")
                    }
                )
            }
        }

        try {
            owner.onAttach()
            windowManager.addView(composeView, params)
            rootView = composeView
            lifecycleOwner = owner
            windowParams = params
            attached = true
            HealthState.setOverlayAttached(true)
            DebugLog.i(TAG, "OVERLAY_SHOWN compose-pill type=${windowType()}")
        } catch (t: Throwable) {
            owner.onDetach()
            rootView = null
            lifecycleOwner = null
            windowParams = null
            attached = false
            HealthState.setOverlayAttached(false)
            DebugLog.e(TAG, "OVERLAY_HIDDEN reason=add-failed", t)
        }
    }

    private fun removeOverlay(reason: String) {
        val view = rootView ?: return
        val owner = lifecycleOwner
        rootView = null
        lifecycleOwner = null
        windowParams = null
        attached = false
        HealthState.setOverlayAttached(false)
        try {
            windowManager.removeView(view)
            DebugLog.i(TAG, "OVERLAY_HIDDEN reason=$reason")
        } catch (_: Throwable) {
            // Detached by system.
        } finally {
            owner?.onDetach()
        }
    }

    private fun updateWindowPosition(dx: Float, dy: Float) {
        val view = rootView ?: return
        val params = windowParams ?: return
        val metrics = context.resources.displayMetrics
        val maxOffsetX = ((metrics.widthPixels - view.width) / 2).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - view.height).coerceAtLeast(0)
        params.x = (params.x + dx.roundToInt()).coerceIn(-maxOffsetX, maxOffsetX)
        params.y = (params.y + dy.roundToInt()).coerceIn(0, maxY)
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Throwable) {
            // Window detached mid-drag.
        }
    }

    private fun snapToNearestAnchor() {
        val view = rootView ?: return
        val params = windowParams ?: return
        val metrics = context.resources.displayMetrics
        val density = metrics.density
        val margin = (12 * density).roundToInt()
        val topSafe = (8 * density).roundToInt()
        val maxOffsetX = ((metrics.widthPixels - view.width) / 2 - margin).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - view.height - (28 * density).roundToInt()).coerceAtLeast(topSafe)
        val centerSnapThreshold = (metrics.widthPixels / 6).coerceAtLeast((48 * density).roundToInt())
        val targetX = when {
            params.x < -centerSnapThreshold -> -maxOffsetX
            params.x > centerSnapThreshold -> maxOffsetX
            else -> 0
        }
        val targetY = params.y.coerceIn(topSafe, maxY)
        params.x = targetX
        params.y = targetY
        AppPrefs.setOverlayCenterPosition(targetX, targetY)
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Throwable) {
            // Ignored
        }
    }

    private fun windowType(): Int {
        val wantsSystem = AppPrefs.overlayUseSystemWindow.value &&
            Settings.canDrawOverlays(context)
        return if (wantsSystem) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ReelPillOverlayContent(
    state: ReelOverlayController.PillOverlayUiState,
    onDragDelta: (Float, Float) -> Unit,
    onDragEnd: () -> Unit,
    onSnooze15Min: () -> Unit,
    onHideToday: () -> Unit
) {
    val reducedMotion = state.systemReducedMotion || state.minimalTone
    val haptic = LocalHapticFeedback.current

    var expanded by remember { mutableStateOf(false) }
    var showSnoozeMenu by remember { mutableStateOf(false) }
    var lastActivityMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var idleDimmed by remember { mutableStateOf(false) }

    var prevCount by remember { mutableIntStateOf(state.sessionCount) }
    var tickPulse by remember { mutableIntStateOf(0) }
    var milestonePulse by remember { mutableIntStateOf(0) }
    var lastBurstSeen by remember { mutableIntStateOf(state.burstTick) }
    var burstActive by remember { mutableStateOf(false) }

    val shakeX = remember { Animatable(0f) }

    LaunchedEffect(state.sessionCount, state.effectiveMoodCount) {
        if (state.sessionCount != prevCount) {
            val increased = state.sessionCount > prevCount
            prevCount = state.sessionCount
            lastActivityMs = System.currentTimeMillis()
            idleDimmed = false
            if (increased) {
                tickPulse++
                if (state.effectiveMoodCount > 0 && state.effectiveMoodCount % 5 == 0) {
                    milestonePulse++
                }
            }
        }
    }

    LaunchedEffect(state.burstTick) {
        if (state.burstTick > lastBurstSeen) {
            lastBurstSeen = state.burstTick
            lastActivityMs = System.currentTimeMillis()
            idleDimmed = false
            burstActive = true
            if (!reducedMotion) {
                shakeX.snapTo(-6f)
                shakeX.animateTo(6f, tween(55))
                shakeX.animateTo(-4f, tween(55))
                shakeX.animateTo(3f, tween(55))
                shakeX.animateTo(0f, tween(70, easing = MindScrollEasings.Standard))
            }
            delay(1100L)
            burstActive = false
        }
    }

    LaunchedEffect(expanded) {
        if (expanded) {
            lastActivityMs = System.currentTimeMillis()
            idleDimmed = false
            delay(EXPANDED_DURATION_MS)
            expanded = false
        }
    }

    LaunchedEffect(lastActivityMs, expanded, showSnoozeMenu) {
        if (expanded || showSnoozeMenu) {
            idleDimmed = false
            return@LaunchedEffect
        }
        delay(IDLE_DIM_DELAY_MS)
        idleDimmed = true
    }

    val targetAlpha = if (idleDimmed) 0.70f else 1f
    val pillAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(if (reducedMotion) 0 else MindScrollDurations.STANDARD_MS),
        label = "pillDim"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = state.progress.coerceIn(0f, 1f),
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else MindScrollDurations.STANDARD_MS,
            easing = MindScrollEasings.Standard
        ),
        label = "pillProgress"
    )
    val ringColor by animateColorAsState(
        targetValue = lerp(PillAmber, PillCoral, (state.mood / 100f).coerceIn(0f, 1f)),
        animationSpec = tween(if (reducedMotion) 0 else MindScrollDurations.STANDARD_MS),
        label = "pillRingColor"
    )

    val atTenMilestone = state.effectiveMoodCount >= 10 && state.effectiveMoodCount % 10 == 0
    val pulseScale = if (atTenMilestone && !reducedMotion) {
        val inf = rememberInfiniteTransition(label = "tenPulse")
        val v by inf.animateFloat(
            initialValue = 1f,
            targetValue = 1.045f,
            animationSpec = infiniteRepeatable(
                animation = tween(420, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "tenScale"
        )
        v
    } else {
        1f
    }

    // TalkBack updates only every 5 reels to keep announcement noise calm.
    val accessibleBucket = (state.sessionCount / 5) * 5
    val moodWord = moodBandFor(state.mood).name.lowercase()
    val summaryA11y = "$accessibleBucket reels brushed, Mindy feels $moodWord"

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .graphicsLayer {
                alpha = pillAlpha
                translationX = shakeX.value * density
                scaleX = pulseScale
                scaleY = pulseScale
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount.x, dragAmount.y)
                    }
                )
            }
    ) {
        Surface(
            shape = CircleShape,
            color = PillCream.copy(alpha = 0.96f),
            shadowElevation = 6.dp,
            modifier = Modifier
                .defaultMinSize(minWidth = 120.dp, minHeight = 56.dp)
                .clip(CircleShape)
                .semantics { contentDescription = summaryA11y }
                .combinedClickable(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (showSnoozeMenu) {
                            showSnoozeMenu = false
                        } else {
                            expanded = !expanded
                        }
                    },
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        expanded = false
                        showSnoozeMenu = true
                    }
                )
                .drawProgressBorder(
                    progress = animatedProgress,
                    progressColor = ringColor
                )
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                modifier = Modifier.padding(start = 14.dp, end = 18.dp, top = 6.dp, bottom = 6.dp)
            ) {
                Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    MindScrollRiveAsset(
                        rawResName = "mindy_pill",
                        artboardName = MindScrollRiveArtboards.PILL,
                        viewModelName = "PillVM",
                        playing = !idleDimmed && (!reducedMotion || burstActive),
                        modifier = Modifier.size(44.dp),
                        bindContent = { vmi ->
                            LaunchedEffect(vmi, state.sessionCount, state.mood, state.progress, idleDimmed, reducedMotion) {
                                vmi.setNumber("count", state.sessionCount.toFloat())
                                vmi.setNumber("mood", state.mood)
                                vmi.setNumber("progress", state.progress)
                                vmi.setBoolean("dim", idleDimmed)
                                vmi.setBoolean("reducedMotion", reducedMotion)
                            }
                            LaunchedEffect(vmi, tickPulse) { if (tickPulse > 0) vmi.fireTrigger("tick") }
                            LaunchedEffect(vmi, milestonePulse) { if (milestonePulse > 0) vmi.fireTrigger("milestone") }
                            LaunchedEffect(vmi, lastBurstSeen) { if (lastBurstSeen > 0) vmi.fireTrigger("burst") }
                        },
                        fallbackContent = {
                            MindyVectorFallback(
                                mood = state.mood,
                                size = 42.dp,
                                dizzyOverride = burstActive,
                                bobPulse = tickPulse,
                                sparklePulse = milestonePulse,
                                reducedMotion = reducedMotion
                            )
                        }
                    )
                }

                // Odometer roll per reel (~140ms)
                AnimatedContent(
                    targetState = state.sessionCount,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            (slideInVertically(tween(MindScrollDurations.ODOMETER_ROLL_MS)) { it / 2 } +
                                fadeIn(tween(MindScrollDurations.ODOMETER_ROLL_MS)))
                                .togetherWith(
                                    slideOutVertically(tween(MindScrollDurations.ODOMETER_ROLL_MS)) { -it / 2 } +
                                        fadeOut(tween(MindScrollDurations.ODOMETER_ROLL_MS))
                                )
                        }
                    },
                    label = "pillCountOdometer"
                ) { count ->
                    Text(
                        text = count.toString(),
                        color = PillInk,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }

                AnimatedVisibility(visible = expanded) {
                    Text(
                        text = "${state.effectiveMoodCount} reels · ${formatPillDuration(state.elapsedMs)} · ${state.skipCount} skips",
                        color = PillMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        AnimatedVisibility(visible = showSnoozeMenu) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = PillCream,
                border = BorderStroke(1.dp, PillAmber),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showSnoozeMenu = false
                            onSnooze15Min()
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = "Snooze 15m",
                            color = PillInk,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showSnoozeMenu = false
                            onHideToday()
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = "Hide today",
                            color = PillMuted,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.drawProgressBorder(
    progress: Float,
    progressColor: Color
): Modifier = drawWithContent {
    drawContent()
    val strokePx = 3.dp.toPx()
    val half = strokePx / 2f
    val r = size.height / 2f
    // Outer contrast hairline so the cream pill stays crisp on white Reels
    drawRoundRect(
        color = PillContrastRim,
        topLeft = Offset(0.5f, 0.5f),
        size = Size(size.width - 1f, size.height - 1f),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(width = 1.dp.toPx())
    )
    // Inner track
    drawRoundRect(
        color = PillTrack,
        topLeft = Offset(half, half),
        size = Size(size.width - strokePx, size.height - strokePx),
        cornerRadius = CornerRadius(r, r),
        style = Stroke(width = strokePx)
    )
    // Progress sweep around perimeter clockwise starting top center
    val clamped = progress.coerceIn(0f, 1f)
    if (clamped > 0f) {
        val outline = Path().apply {
            addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = half,
                    top = half,
                    right = size.width - half,
                    bottom = size.height - half,
                    cornerRadius = CornerRadius(r, r)
                )
            )
        }
        val pm = PathMeasure().apply { setPath(outline, false) }
        val seg = Path()
        pm.getSegment(0f, pm.length * clamped, seg, true)
        drawPath(
            path = seg,
            color = progressColor,
            style = Stroke(width = strokePx, cap = StrokeCap.Round)
        )
    }
}
