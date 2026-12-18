package com.dynobyte.mindscroll.overlay

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.dynobyte.mindscroll.R
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.decide.MindyCopyCatalog
import com.dynobyte.mindscroll.decide.NudgeMoment
import com.dynobyte.mindscroll.decide.Recommendation
import com.dynobyte.mindscroll.decide.UrlSafety
import com.dynobyte.mindscroll.reels.ReelTracker
import com.dynobyte.mindscroll.ui.designsystem.MindScrollDurations
import com.dynobyte.mindscroll.ui.designsystem.MindScrollEasings
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveArtboards
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveAsset
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSprings
import com.dynobyte.mindscroll.ui.designsystem.MindyStrings
import com.dynobyte.mindscroll.ui.designsystem.MindyVectorFallback
import com.dynobyte.mindscroll.ui.designsystem.isMinimalTone
import com.dynobyte.mindscroll.ui.designsystem.isSystemReducedMotion
import com.dynobyte.mindscroll.ui.designsystem.mindScrollChunkyPress
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.SoundCue
import com.dynobyte.mindscroll.util.SoundEffects
import com.dynobyte.mindscroll.util.TimeFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val TAG = "MS_DECIDE"

private const val COLOR_CREAM = 0xFFFFE9C7.toInt()
private const val COLOR_BORDER = 0xFFF5CFA0.toInt()
private const val COLOR_TEXT = 0xFF5A3A1E.toInt()
private const val COLOR_MUTED = 0xFF8A6A4A.toInt()
private const val COLOR_ACTION = 0xFF8A4B1E.toInt()

// Full-screen Nudge palette aligned with MindScroll dark-charcoal Stitch tokens
private const val COLOR_NUDGE_SCREEN_BG = 0xFF10110F.toInt()
private const val COLOR_NUDGE_SURFACE = 0xFF191A17.toInt()
private const val COLOR_NUDGE_TRACK = 0xFF24251F.toInt()
private const val COLOR_NUDGE_STROKE = 0xFF36372F.toInt()
private const val COLOR_NUDGE_TEXT_PRIMARY = 0xFFF3F0E7.toInt()
private const val COLOR_NUDGE_TEXT_SECONDARY = 0xFFA4A398.toInt()
private const val COLOR_NUDGE_AMBER = 0xFFF2B56B.toInt()
private const val COLOR_NUDGE_ON_AMBER = 0xFF2B1700.toInt()
private const val COLOR_NUDGE_LIME = 0xFFC6E477.toInt()

/** Type of card to show. */
enum class CardType {
    NUDGE,      // Full-screen 10s circular countdown + message; Dismiss appears after 10s
    ACTIVITY    // LLM-recommended link card - action label + dismiss
}

/**
 * Overlay card controller supporting two card types:
 * - NUDGE: full-screen scroll-blocking breathing pause with a 10s circular countdown before
 *   the Dismiss button appears
 * - ACTIVITY: compact action recommendation card with primary button + dismiss
 */
class GuidanceCardController(private val serviceContext: AccessibilityService) {

    private val context: Context = serviceContext
    private val handler = Handler(Looper.getMainLooper())
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    @Volatile
    private var rootView: View? = null
    private var activityLifecycleOwner: OverlayLifecycleOwner? = null
    private var autoDismiss: Runnable? = null
    private var nudgeTicker: Runnable? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var pendingDismiss: (() -> Unit)? = null
    private var pendingCantDoNow: (() -> Unit)? = null
    private var pendingNotNow: (() -> Unit)? = null
    private var pendingTimeout: (() -> Unit)? = null
    @Volatile
    private var currentType: CardType = CardType.ACTIVITY

    @Volatile
    private var toastView: View? = null
    private var toastLifecycleOwner: OverlayLifecycleOwner? = null
    private var toastAutoDismiss: Runnable? = null

    val isShowing: Boolean get() = rootView != null
    val isNudgeShowing: Boolean get() = rootView != null && currentType == CardType.NUDGE
    val isToastShowing: Boolean get() = toastView != null
    val showingType: CardType? get() = if (rootView != null) currentType else null

    /**
     * Shows a compact non-blocking Mindy toast pill over Reels for contextual check-ins
     * (moments 1, 4–10) without stealing touch focus or pausing scroll tracking.
     */
    fun showToastNudge(
        message: String,
        durationMs: Long = TOAST_AUTO_DISMISS_MS
    ): Boolean {
        if (message.isBlank()) return false
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return showToastNudgeNow(message, durationMs)
        }
        return runBlocking {
            withContext(Dispatchers.Main.immediate) {
                showToastNudgeNow(message, durationMs)
            }
        }
    }

    fun hideToast(reason: String = "hide") {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            hideToastNow(reason)
        } else {
            handler.post { hideToastNow(reason) }
        }
    }

    /**
     * Shows a full-screen nudge screen (10-second circular countdown before Dismiss appears).
     * Returns true only after it was added to the window manager.
     */
    fun showNudge(
        message: String,
        onDismiss: () -> Unit
    ): Boolean {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return showNudgeNow(message, onDismiss)
        }
        return runBlocking {
            withContext(Dispatchers.Main.immediate) {
                showNudgeNow(message, onDismiss)
            }
        }
    }

    /**
     * Shows an activity card (LLM or fallback break suggestion).
     * Returns true only after it was added to the window manager.
     */
    fun showActivity(
        recommendation: Recommendation,
        sessionReels: Int = ReelTracker.stats.value.sessionCount,
        sessionElapsedMs: Long = ReelTracker.stats.value.sessionElapsedMs,
        onAction: () -> Unit,
        onCantDoNow: () -> Unit,
        onNotNow: () -> Unit,
        onTimeout: () -> Unit,
        onBreakCompleted: (durationMin: Int) -> Unit = {}
    ): Boolean {
        val url = recommendation.url
        if (url != null && !UrlSafety.isAllowedLaunchUri(url)) {
            DebugLog.w(TAG, "ACTIVITY_CARD_SKIP reason=unsafe-url")
            return false
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return showActivityNow(
                recommendation = recommendation,
                sessionReels = sessionReels,
                sessionElapsedMs = sessionElapsedMs,
                onAction = onAction,
                onCantDoNow = onCantDoNow,
                onNotNow = onNotNow,
                onTimeout = onTimeout,
                onBreakCompleted = onBreakCompleted
            )
        }
        return runBlocking {
            withContext(Dispatchers.Main.immediate) {
                showActivityNow(
                    recommendation = recommendation,
                    sessionReels = sessionReels,
                    sessionElapsedMs = sessionElapsedMs,
                    onAction = onAction,
                    onCantDoNow = onCantDoNow,
                    onNotNow = onNotNow,
                    onTimeout = onTimeout,
                    onBreakCompleted = onBreakCompleted
                )
            }
        }
    }

    fun hide(reason: String) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            hideNow(reason)
        } else {
            handler.post { hideNow(reason) }
        }
    }

    fun detach() {
        handler.removeCallbacksAndMessages(null)
        autoDismiss = null
        nudgeTicker = null
        toastAutoDismiss = null
        pendingDismiss = null
        pendingCantDoNow = null
        pendingNotNow = null
        pendingTimeout = null
        abandonNudgeAudioFocus()
        removeToastView()
        removeView()
    }

    private fun showToastNudgeNow(
        message: String,
        durationMs: Long
    ): Boolean {
        if (isShowing) return false
        hideToastNow("replace")

        val owner = OverlayLifecycleOwner()
        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                ToastNudgeOverlayContent(
                    message = message,
                    onDismiss = {
                        SoundEffects.play(SoundCue.TAP_SOFT)
                        hideToastNow("tap")
                    }
                )
            }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(84)
        }

        return try {
            owner.onAttach()
            windowManager.addView(composeView, params)
            toastView = composeView
            toastLifecycleOwner = owner
            SoundEffects.play(SoundCue.NUDGE_APPEAR, volumeScale = 0.65f)
            val runnable = Runnable {
                toastAutoDismiss = null
                hideToastNow("timeout")
            }
            toastAutoDismiss = runnable
            handler.postDelayed(runnable, durationMs.coerceIn(2_500L, 10_000L))
            DebugLog.i(TAG, "TOAST_NUDGE_SHOWN")
            true
        } catch (t: Throwable) {
            owner.onDetach()
            toastView = null
            toastLifecycleOwner = null
            DebugLog.e(TAG, "TOAST_NUDGE_FAILED", t)
            false
        }
    }

    @Composable
    private fun ToastNudgeOverlayContent(
        message: String,
        onDismiss: () -> Unit
    ) {
        val bg = androidx.compose.ui.graphics.Color(0xFF191A17)
        val border = androidx.compose.ui.graphics.Color(0xFFF2B56B)
        val ink = androidx.compose.ui.graphics.Color(0xFFF3F0E7)
        val chipBg = androidx.compose.ui.graphics.Color(0xFF24251F)
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .widthIn(max = 360.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = bg.copy(alpha = 0.96f),
                border = BorderStroke(1.5.dp, border.copy(alpha = 0.72f)),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(role = Role.Button, onClick = onDismiss)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(chipBg),
                        contentAlignment = Alignment.Center
                    ) {
                        MindyVectorFallback(
                            mood = 14f,
                            size = 28.dp,
                            reducedMotion = isSystemReducedMotion(context)
                        )
                    }
                    Text(
                        text = message,
                        color = ink,
                        fontSize = 13.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    private fun showNudgeNow(
        message: String,
        onDismiss: () -> Unit
    ): Boolean {
        hideNow("replace")
        pendingDismiss = onDismiss
        currentType = CardType.NUDGE

        val ui = buildNudgeView(message) {
            SoundEffects.play(SoundCue.BACK)
            val dismiss = pendingDismiss
            hideNow("dismiss")
            dismiss?.invoke()
        }
        val params = createOverlayLayoutParams()

        return try {
            windowManager.addView(ui.root, params)
            rootView = ui.root
            ui.root.requestFocus()
            requestNudgeAudioFocus()
            SoundEffects.play(SoundCue.NUDGE_APPEAR)
            startNudgeCountdown(ui)
            DebugLog.i(TAG, "NUDGE_CARD_SHOWN")
            true
        } catch (t: Throwable) {
            rootView = null
            pendingDismiss = null
            abandonNudgeAudioFocus()
            DebugLog.e(TAG, "NUDGE_CARD_HIDDEN reason=add-failed", t)
            false
        }
    }

    private fun startNudgeCountdown(ui: NudgeUiRefs) {
        // Drive the countdown from elapsedRealtime() so Animator Duration Scale = 0 cannot bypass it.
        val startElapsed = SystemClock.elapsedRealtime()
        var lastSecond = NUDGE_WAIT_SECONDS
        ui.countdownView.updateCountdown(1f, NUDGE_WAIT_SECONDS)
        ui.countdownView.contentDescription = "$NUDGE_WAIT_SECONDS seconds remaining"

        val ticker = object : Runnable {
            override fun run() {
                if (rootView !== ui.root) return
                val elapsed = SystemClock.elapsedRealtime() - startElapsed
                val remaining = (NUDGE_WAIT_DURATION_MS - elapsed).coerceAtLeast(0L)
                val progress = remaining.toFloat() / NUDGE_WAIT_DURATION_MS.toFloat()
                val secondsLeft = if (remaining > 0L) {
                    ((remaining + 999L) / 1000L).toInt().coerceIn(1, NUDGE_WAIT_SECONDS)
                } else {
                    0
                }
                if (secondsLeft != lastSecond) {
                    lastSecond = secondsLeft
                    ui.countdownView.contentDescription = if (secondsLeft > 0) {
                        "$secondsLeft seconds remaining"
                    } else {
                        "Timer complete. Dismiss available."
                    }
                }
                ui.countdownView.updateCountdown(progress, secondsLeft)

                if (remaining > 0L) {
                    handler.postDelayed(this, COUNTDOWN_FRAME_MS)
                } else {
                    nudgeTicker = null
                    unlockNudgeDismiss(ui)
                }
            }
        }
        nudgeTicker = ticker
        handler.postDelayed(ticker, COUNTDOWN_FRAME_MS)
    }

    private fun unlockNudgeDismiss(ui: NudgeUiRefs) {
        ui.root.dismissUnlocked = true
        SoundEffects.play(SoundCue.NUDGE_READY)
        ui.hintView.text = "Ready when you are"
        ui.mascotView.setImageResource(R.drawable.mascot_excited)
        ui.dismissButton.visibility = View.VISIBLE
        ui.dismissButton.isEnabled = true
        ui.dismissButton.isClickable = true
        if (ValueAnimator.areAnimatorsEnabled()) {
            ui.mascotView.animate().cancel()
            ui.mascotView.scaleX = 0.85f
            ui.mascotView.scaleY = 0.85f
            ui.mascotView.animate()
                .scaleX(1.08f)
                .scaleY(1.08f)
                .setDuration(140L)
                .withEndAction {
                    ui.mascotView.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(100L)
                        .start()
                }
                .start()
            ui.dismissButton.alpha = 0f
            ui.dismissButton.animate()
                .alpha(1f)
                .setDuration(220L)
                .start()
        } else {
            ui.dismissButton.alpha = 1f
        }
    }

    private fun showActivityNow(
        recommendation: Recommendation,
        sessionReels: Int,
        sessionElapsedMs: Long,
        onAction: () -> Unit,
        onCantDoNow: () -> Unit,
        onNotNow: () -> Unit,
        onTimeout: () -> Unit,
        onBreakCompleted: (durationMin: Int) -> Unit
    ): Boolean {
        hideNow("replace")
        pendingCantDoNow = onCantDoNow
        pendingNotNow = onNotNow
        pendingTimeout = onTimeout
        currentType = CardType.ACTIVITY

        val owner = OverlayLifecycleOwner()
        val reducedMotion = isSystemReducedMotion(context) ||
            isMinimalTone(AppPrefs.reminderPersonality.value)
        // WindowRecomposer resolves ViewTreeLifecycleOwner from the window's root content child
        // (sheetHost), not its nested ComposeView child.
        val sheetHost = SheetOverlayRootView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
        }
        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val activeLanguage by AppPrefs.preferredLanguage.collectAsStateWithLifecycle()
                val activeTone by AppPrefs.reminderPersonality.collectAsStateWithLifecycle()
                val activePace by AppPrefs.reminderFrequency.collectAsStateWithLifecycle()
                val activeHumor by AppPrefs.humorEnabled.collectAsStateWithLifecycle()
                val activeName by AppPrefs.userDisplayName.collectAsStateWithLifecycle()
                BreakSuggestionSheetOverlay(
                    recommendation = recommendation,
                    sessionReels = sessionReels,
                    sessionElapsedMs = sessionElapsedMs,
                    language = activeLanguage,
                    tone = activeTone,
                    pace = activePace,
                    humorEnabled = activeHumor,
                    displayName = activeName,
                    reducedMotion = reducedMotion || isMinimalTone(activeTone),
                    registerBackHandler = { handlerFn -> sheetHost.onBackRequested = handlerFn },
                    onUserInteracted = { cancelActivityAutoDismiss() },
                    onAcceptStarted = {
                        // Keep card mounted for countdown timer; cancel auto-dismiss
                        cancelActivityAutoDismiss()
                        pendingTimeout = null
                        pendingCantDoNow = null
                        pendingNotNow = null
                        onAction()
                        if (AppPrefs.takeHomeOnBreakStart.value) {
                            try {
                                serviceContext.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                            } catch (_: Throwable) {
                            }
                        }
                    },
                    onCantDoNowFinished = {
                        val cb = pendingCantDoNow
                        hideNow("cant-do-now")
                        cb?.invoke()
                    },
                    onDeclineFinished = {
                        val cb = pendingNotNow
                        hideNow("not-now")
                        cb?.invoke()
                    },
                    onBreakFinished = { minutes ->
                        MindyOverlayBus.emitBreakCompletedAt(AppPrefs.syncDailyReelDate())
                        onBreakCompleted(minutes)
                        hideNow("break-completed")
                    }
                )
            }
        }
        sheetHost.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val params = createOverlayLayoutParams()

        return try {
            owner.onAttach()
            windowManager.addView(sheetHost, params)
            rootView = sheetHost
            activityLifecycleOwner = owner
            SoundEffects.play(SoundCue.RECOMMENDATION_APPEAR)
            val runnable = Runnable {
                autoDismiss = null
                val timeout = pendingTimeout
                pendingCantDoNow = null
                pendingNotNow = null
                pendingTimeout = null
                hideNow("auto-dismiss")
                timeout?.invoke()
            }
            autoDismiss = runnable
            handler.postDelayed(runnable, ACTIVITY_AUTO_DISMISS_MS)
            DebugLog.i(TAG, "ACTIVITY_CARD_SHOWN draggable-compose-sheet")
            true
        } catch (t: Throwable) {
            owner.onDetach()
            rootView = null
            activityLifecycleOwner = null
            pendingCantDoNow = null
            pendingNotNow = null
            pendingTimeout = null
            DebugLog.e(TAG, "ACTIVITY_CARD_HIDDEN reason=add-failed", t)
            false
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

    private fun createOverlayLayoutParams(): WindowManager.LayoutParams =
        WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType(),
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.FILL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

    private fun cancelActivityAutoDismiss() {
        autoDismiss?.let { handler.removeCallbacks(it) }
        autoDismiss = null
        pendingTimeout = null
    }

    private fun hideNow(reason: String) {
        autoDismiss?.let { handler.removeCallbacks(it) }
        autoDismiss = null
        nudgeTicker?.let { handler.removeCallbacks(it) }
        nudgeTicker = null
        pendingDismiss = null
        pendingCantDoNow = null
        pendingNotNow = null
        pendingTimeout = null
        abandonNudgeAudioFocus()
        hideToastNow(reason)
        if (removeView()) {
            DebugLog.i(TAG, "CARD_HIDDEN type=${currentType.name} reason=$reason")
        }
    }

    private fun hideToastNow(reason: String) {
        toastAutoDismiss?.let { handler.removeCallbacks(it) }
        toastAutoDismiss = null
        if (removeToastView()) {
            DebugLog.d(TAG, "TOAST_HIDDEN reason=$reason")
        }
    }

    private fun removeToastView(): Boolean {
        val view = toastView ?: return false
        val owner = toastLifecycleOwner
        toastView = null
        toastLifecycleOwner = null
        try {
            windowManager.removeView(view)
        } catch (_: Throwable) {
            // Already detached by the system.
        } finally {
            owner?.onDetach()
        }
        return true
    }

    private fun removeView(): Boolean {
        val view = rootView ?: return false
        val owner = activityLifecycleOwner
        rootView = null
        activityLifecycleOwner = null
        try {
            windowManager.removeView(view)
        } catch (_: Throwable) {
            // Already detached by the system.
        } finally {
            owner?.onDetach()
        }
        return true
    }

    private fun requestNudgeAudioFocus() {
        abandonNudgeAudioFocus()
        val manager = audioManager ?: return
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener { /* Transient pause only */ }
                .build()
            if (manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                audioFocusRequest = request
            }
        } catch (t: Throwable) {
            DebugLog.w(TAG, "Nudge audio focus skipped: ${t.message ?: t.javaClass.simpleName}")
        }
    }

    private fun abandonNudgeAudioFocus() {
        val request = audioFocusRequest ?: return
        audioFocusRequest = null
        try {
            audioManager?.abandonAudioFocusRequest(request)
        } catch (_: Throwable) {
            // Ignore cleanup failure.
        }
    }

    private data class NudgeUiRefs(
        val root: NudgeOverlayRootView,
        val mascotView: ImageView,
        val countdownView: CircularCountdownView,
        val hintView: TextView,
        val dismissButton: TextView
    )

    /** Full-screen nudge pause view: blocks scrolling, shows 10s circular timer + message, reveals Dismiss at 0s. */
    private fun buildNudgeView(
        message: String,
        onDismissAction: () -> Unit
    ): NudgeUiRefs {
        val root = NudgeOverlayRootView(context, onBackDismiss = onDismissAction).apply {
            setBackgroundColor(COLOR_NUDGE_SCREEN_BG)
            contentDescription = "MindScroll pause screen"
        }

        val scrollView = ScrollView(context).apply {
            isFillViewport = true
            isFocusable = false
            isFocusableInTouchMode = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val contentContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(32), dp(28), dp(32))
        }

        root.setOnApplyWindowInsetsListener { _, windowInsets ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val insets = windowInsets.getInsets(
                    android.view.WindowInsets.Type.systemBars() or
                        android.view.WindowInsets.Type.displayCutout()
                )
                contentContainer.setPadding(
                    dp(28) + insets.left,
                    dp(32) + insets.top,
                    dp(28) + insets.right,
                    dp(32) + insets.bottom
                )
            } else {
                @Suppress("DEPRECATION")
                contentContainer.setPadding(
                    dp(28) + windowInsets.systemWindowInsetLeft,
                    dp(32) + windowInsets.systemWindowInsetTop,
                    dp(28) + windowInsets.systemWindowInsetRight,
                    dp(32) + windowInsets.systemWindowInsetBottom
                )
            }
            windowInsets
        }

        val pillBadge = TextView(context).apply {
            text = "MINDSCROLL · PAUSE"
            setTextColor(COLOR_NUDGE_TEXT_SECONDARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
            setPadding(dp(14), dp(6), dp(14), dp(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(COLOR_NUDGE_SURFACE)
                setStroke(dp(1f).coerceAtLeast(1), COLOR_NUDGE_STROKE)
            }
        }
        contentContainer.addView(
            pillBadge,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(20) }
        )

        val mascotView = ImageView(context).apply {
            setImageResource(R.drawable.mascot_sad)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Mindy"
        }
        contentContainer.addView(
            mascotView,
            LinearLayout.LayoutParams(dp(108), dp(108)).apply {
                bottomMargin = dp(16)
            }
        )

        val countdownView = CircularCountdownView(context, ::dp)
        contentContainer.addView(
            countdownView,
            LinearLayout.LayoutParams(dp(172), dp(172)).apply {
                bottomMargin = dp(28)
            }
        )

        val messageView = TextView(context).apply {
            text = message
            setTextColor(COLOR_NUDGE_TEXT_PRIMARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setLineSpacing(dp(6).toFloat(), 1.0f)
        }
        contentContainer.addView(
            messageView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        )

        val hintView = TextView(context).apply {
            text = "Scrolling is paused for $NUDGE_WAIT_SECONDS seconds"
            setTextColor(COLOR_NUDGE_TEXT_SECONDARY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
        }
        contentContainer.addView(
            hintView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(32) }
        )

        val dismissButton = TextView(context).apply {
            text = "Dismiss"
            setTextColor(COLOR_NUDGE_ON_AMBER)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            minWidth = dp(200)
            minHeight = dp(52)
            setPadding(dp(36), dp(14), dp(36), dp(14))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(COLOR_NUDGE_AMBER)
            }
            contentDescription = "Dismiss nudge"
            // Register click listener before disabling clickability because View.setOnClickListener
            // sets isClickable = true internally.
            setOnClickListener {
                if (root.dismissUnlocked) {
                    onDismissAction()
                }
            }
            visibility = View.INVISIBLE
            isEnabled = false
            isClickable = false
        }
        contentContainer.addView(
            dismissButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        scrollView.addView(
            contentContainer,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(
            scrollView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        return NudgeUiRefs(
            root = root,
            mascotView = mascotView,
            countdownView = countdownView,
            hintView = hintView,
            dismissButton = dismissButton
        )
    }

    /**
     * Two-detent draggable break suggestion bottom sheet (Half ~62% <-> Full Screen 100%,
     * plus downward swipe to dismiss) with live Mindy animation and countdown morph.
     */
    @Composable
    private fun BreakSuggestionSheetOverlay(
        recommendation: Recommendation,
        sessionReels: Int,
        sessionElapsedMs: Long,
        language: String,
        tone: String,
        pace: String,
        humorEnabled: Boolean,
        displayName: String,
        reducedMotion: Boolean,
        registerBackHandler: ((() -> Boolean) -> Unit),
        onUserInteracted: () -> Unit,
        onAcceptStarted: () -> Unit,
        onCantDoNowFinished: () -> Unit,
        onDeclineFinished: () -> Unit,
        onBreakFinished: (durationMin: Int) -> Unit
    ) {
        val haptic = LocalHapticFeedback.current
        val scope = rememberCoroutineScope()

        val sheetBg = androidx.compose.ui.graphics.Color(0xFFFFE9C7)
        val sheetBorder = androidx.compose.ui.graphics.Color(0xFFE8B26A)
        val sheetInk = androidx.compose.ui.graphics.Color(0xFF5A3A1E)
        val sheetMuted = androidx.compose.ui.graphics.Color(0xFF755233)
        val actionFill = androidx.compose.ui.graphics.Color(0xFF8A4B1E)
        val chipBg = androidx.compose.ui.graphics.Color(0xFFF6D9AD)

        val propIndex = remember(recommendation.activity) {
            BreakCardHelper.mapActivityToBreakProp(recommendation.activity)
        }
        val openerText = remember(language, tone, pace, humorEnabled, sessionReels, displayName) {
            MindyCopyCatalog.nudgeLine(
                moment = NudgeMoment.BREAK_OFFER,
                language = language,
                personality = tone,
                pace = pace,
                humorEnabled = humorEnabled,
                reelCount = sessionReels,
                displayName = displayName
            )
        }
        val titleText = remember(recommendation) {
            BreakCardHelper.titleForRecommendation(recommendation)
        }
        val reasonText = remember(sessionReels, sessionElapsedMs, language) {
            BreakCardHelper.formatReason(sessionReels, sessionElapsedMs, language)
        }
        val extraMessage = remember(recommendation.message, titleText) {
            val trimmedMsg = recommendation.message.trim()
            if (trimmedMsg.isNotEmpty() && !trimmedMsg.equals(titleText, ignoreCase = true)) {
                trimmedMsg
            } else {
                null
            }
        }
        val durationMin = recommendation.durationMin.coerceIn(1, 30)

        val halfFraction = 0.62f
        val fullFraction = 1.0f
        val dismissThreshold = 0.36f

        var dismissed by remember { mutableStateOf(false) }
        var timerActive by remember { mutableStateOf(false) }
        var enterPulse by remember { mutableIntStateOf(0) }
        var tapPulse by remember { mutableIntStateOf(0) }
        var acceptPulse by remember { mutableIntStateOf(0) }
        var declinePulse by remember { mutableIntStateOf(0) }
        var dragStartExpanded by remember { mutableStateOf(false) }

        val sheetFraction = remember { Animatable(0f) }
        val mindyScale = remember { Animatable(if (reducedMotion) 1f else 0.65f) }

        fun animateSheetTo(target: Float, durationOverrideMs: Int? = null) {
            val wasExpanded = sheetFraction.value > halfFraction + 0.08f
            val willExpand = target > halfFraction + 0.08f
            if (willExpand && !wasExpanded) {
                SoundEffects.play(SoundCue.SHEET_OPEN)
            } else if (!willExpand && wasExpanded) {
                SoundEffects.play(SoundCue.SHEET_CLOSE)
            }
            scope.launch {
                val spec = when {
                    reducedMotion -> tween<Float>(120, easing = MindScrollEasings.Standard)
                    durationOverrideMs != null -> tween<Float>(durationOverrideMs, easing = MindScrollEasings.Standard)
                    else -> androidx.compose.animation.core.spring(
                        dampingRatio = 0.80f,
                        stiffness = 300f
                    )
                }
                sheetFraction.animateTo(target, spec)
            }
        }

        fun declineAndClose(permanent: Boolean = false) {
            if (dismissed) return
            dismissed = true
            SoundEffects.play(SoundCue.BACK)
            onUserInteracted()
            declinePulse++
            scope.launch {
                if (!reducedMotion) delay(110L)
                sheetFraction.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(if (reducedMotion) 120 else 220, easing = MindScrollEasings.Standard)
                )
                if (permanent) onDeclineFinished() else onCantDoNowFinished()
            }
        }

        fun completeAndClose() {
            if (dismissed) return
            dismissed = true
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            SoundEffects.play(SoundCue.CELEBRATE)
            scope.launch {
                sheetFraction.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(if (reducedMotion) 120 else 220, easing = MindScrollEasings.Standard)
                )
                onBreakFinished(durationMin)
            }
        }

        LaunchedEffect(Unit) {
            if (reducedMotion) {
                sheetFraction.snapTo(halfFraction)
                mindyScale.snapTo(1f)
            } else {
                sheetFraction.animateTo(
                    targetValue = halfFraction,
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = 0.78f,
                        stiffness = 285f
                    )
                )
            }
            enterPulse++
        }

        LaunchedEffect(enterPulse) {
            if (enterPulse > 0 && !reducedMotion) {
                mindyScale.snapTo(1.14f)
                mindyScale.animateTo(1f, MindScrollSprings.Pop)
            }
        }

        LaunchedEffect(timerActive, dismissed) {
            registerBackHandler {
                when {
                    dismissed -> true
                    sheetFraction.value > halfFraction + 0.08f -> {
                        onUserInteracted()
                        animateSheetTo(halfFraction)
                        true
                    }
                    !timerActive -> {
                        declineAndClose()
                        true
                    }
                    else -> false
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.BottomCenter
        ) {
            val screenHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
            val fraction = sheetFraction.value.coerceIn(0f, fullFraction)
            val appearProgress = (fraction / halfFraction).coerceIn(0f, 1f)
            val expandProgress = ((fraction - halfFraction) / (fullFraction - halfFraction)).coerceIn(0f, 1f)
            val isExpanded = expandProgress >= 0.5f

            val scrimAlpha = (0.44f * appearProgress + 0.24f * expandProgress).coerceIn(0f, 0.68f)
            val displayedHeight = maxHeight * fraction.coerceAtLeast(halfFraction)
            val slideY = ((halfFraction - fraction).coerceAtLeast(0f) / halfFraction) * (screenHeightPx * halfFraction)
            val topCornerRadius = (28f * (1f - ((expandProgress - 0.55f) / 0.45f).coerceIn(0f, 1f))).dp
            val mascotSize = (122f + 44f * expandProgress).dp

            suspend fun settleSheet(velocityY: Float) {
                val cur = sheetFraction.value
                if (timerActive) {
                    val target = if (velocityY < -650f || cur >= 0.80f) fullFraction else halfFraction
                    sheetFraction.animateTo(
                        target,
                        if (reducedMotion) tween(0)
                        else androidx.compose.animation.core.spring(dampingRatio = 0.82f, stiffness = 320f)
                    )
                    return
                }
                when {
                    velocityY < -650f -> {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        SoundEffects.play(SoundCue.SHEET_OPEN)
                        sheetFraction.animateTo(
                            fullFraction,
                            if (reducedMotion) tween(0)
                            else androidx.compose.animation.core.spring(dampingRatio = 0.82f, stiffness = 310f)
                        )
                    }
                    velocityY > 650f -> {
                        if (dragStartExpanded && cur > 0.50f) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            SoundEffects.play(SoundCue.SHEET_CLOSE)
                            sheetFraction.animateTo(
                                halfFraction,
                                if (reducedMotion) tween(0)
                                else androidx.compose.animation.core.spring(dampingRatio = 0.82f, stiffness = 310f)
                            )
                        } else {
                            declineAndClose()
                        }
                    }
                    cur >= 0.80f -> {
                        if (!dragStartExpanded) SoundEffects.play(SoundCue.SHEET_OPEN)
                        sheetFraction.animateTo(
                            fullFraction,
                            if (reducedMotion) tween(0)
                            else androidx.compose.animation.core.spring(dampingRatio = 0.82f, stiffness = 310f)
                        )
                    }
                    cur >= dismissThreshold -> {
                        if (dragStartExpanded) SoundEffects.play(SoundCue.SHEET_CLOSE)
                        sheetFraction.animateTo(
                            halfFraction,
                            if (reducedMotion) tween(0)
                            else androidx.compose.animation.core.spring(dampingRatio = 0.82f, stiffness = 310f)
                        )
                    }
                    else -> declineAndClose()
                }
            }

            val dragState = rememberDraggableState { deltaY ->
                if (dismissed) return@rememberDraggableState
                onUserInteracted()
                val deltaFrac = -deltaY / screenHeightPx
                val minFrac = if (timerActive) halfFraction else 0f
                val target = (sheetFraction.value + deltaFrac).coerceIn(minFrac, fullFraction)
                scope.launch { sheetFraction.snapTo(target) }
            }

            val bodyScroll = rememberScrollState()
            val nestedDragConnection = remember(screenHeightPx, timerActive) {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        if (source != NestedScrollSource.UserInput || dismissed) return Offset.Zero
                        val dy = available.y
                        val cur = sheetFraction.value
                        val expandingSheet = dy < 0f && cur < fullFraction - 0.005f
                        val collapsingAtTop = dy > 0f && bodyScroll.value == 0 && (!timerActive || cur > halfFraction + 0.005f)
                        if (expandingSheet || collapsingAtTop) {
                            if (cur >= fullFraction - 0.04f && dy > 0f) {
                                dragStartExpanded = true
                            }
                            onUserInteracted()
                            val deltaFrac = -dy / screenHeightPx
                            val minFrac = if (timerActive) halfFraction else 0f
                            val next = (cur + deltaFrac).coerceIn(minFrac, fullFraction)
                            scope.launch { sheetFraction.snapTo(next) }
                            return Offset(0f, dy)
                        }
                        return Offset.Zero
                    }

                    override suspend fun onPreFling(available: Velocity): Velocity {
                        val cur = sheetFraction.value
                        val betweenDetents = cur in (0.01f)..(fullFraction - 0.01f)
                        val pullDownFromTop = available.y > 400f && bodyScroll.value == 0
                        if (!dismissed && (betweenDetents || pullDownFromTop)) {
                            settleSheet(available.y)
                            return available
                        }
                        return Velocity.Zero
                    }
                }
            }

            // Dimmed backdrop scrim (tap collapses from Full -> Half, or dismisses Half)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = scrimAlpha))
                    .clickable(
                        enabled = !dismissed,
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) {
                        if (isExpanded) {
                            onUserInteracted()
                            animateSheetTo(halfFraction)
                        } else if (!timerActive) {
                            declineAndClose()
                        }
                    }
            )

            val expandedStatusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() * expandProgress

            fun Modifier.sheetVerticalDrag(enabled: Boolean = true): Modifier = this.draggable(
                state = dragState,
                orientation = Orientation.Vertical,
                enabled = enabled,
                onDragStarted = {
                    dragStartExpanded = sheetFraction.value >= 0.85f
                    onUserInteracted()
                },
                onDragStopped = { velocityY ->
                    scope.launch { settleSheet(velocityY) }
                }
            )

            // Opaque cream Draggable Bottom Sheet surface
            Surface(
                shape = RoundedCornerShape(topStart = topCornerRadius, topEnd = topCornerRadius),
                color = sheetBg,
                border = if (topCornerRadius > 1.dp) BorderStroke(1.5.dp, sheetBorder) else null,
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(displayedHeight)
                    .graphicsLayer { translationY = slideY }
                    .nestedScroll(nestedDragConnection)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                ) {
                    // Always-draggable top grip handle + header row
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = expandedStatusTop)
                            .sheetVerticalDrag(enabled = true)
                            .padding(top = 10.dp, bottom = 6.dp, start = 20.dp, end = 20.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(46.dp)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(sheetMuted.copy(alpha = 0.36f))
                                .clickable(role = Role.Button) {
                                    onUserInteracted()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    animateSheetTo(if (isExpanded) halfFraction else fullFraction)
                                }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = chipBg,
                                border = BorderStroke(1.dp, sheetBorder)
                            ) {
                                Text(
                                    text = MindyStrings.breakEyebrow(language, tone).uppercase(),
                                    color = sheetMuted,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = chipBg.copy(alpha = 0.8f),
                                border = BorderStroke(1.dp, sheetBorder.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) {
                                        onUserInteracted()
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        animateSheetTo(if (isExpanded) halfFraction else fullFraction)
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = MindyStrings.breakExpandAction(isExpanded, language),
                                        color = sheetInk,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Canvas(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .graphicsLayer { rotationZ = expandProgress * 180f }
                                    ) {
                                        val p = Path().apply {
                                            moveTo(size.width * 0.2f, size.height * 0.65f)
                                            lineTo(size.width * 0.5f, size.height * 0.30f)
                                            lineTo(size.width * 0.8f, size.height * 0.65f)
                                        }
                                        drawPath(
                                            path = p,
                                            color = sheetInk,
                                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Scrollable main content stage (drags sheet directly unless expanded content overflows)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .sheetVerticalDrag(enabled = !isExpanded || bodyScroll.maxValue == 0)
                            .verticalScroll(bodyScroll, enabled = isExpanded && bodyScroll.maxValue > 0)
                            .padding(horizontal = 24.dp, vertical = 6.dp)
                    ) {
                        // Animated Mascot Halo Stage
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(mascotSize + 24.dp)
                                .clip(CircleShape)
                                .background(chipBg.copy(alpha = 0.72f))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Button
                                ) {
                                    onUserInteracted()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    SoundEffects.play(SoundCue.MINDY_POKE)
                                    tapPulse++
                                }
                                .padding(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(mascotSize)
                                    .graphicsLayer {
                                        scaleX = mindyScale.value
                                        scaleY = mindyScale.value
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                MindScrollRiveAsset(
                                    rawResName = "mindy_break",
                                    artboardName = MindScrollRiveArtboards.BREAK_MINDY,
                                    viewModelName = "BreakMindyVM",
                                    playing = !reducedMotion || acceptPulse > 0 || declinePulse > 0 || tapPulse > 0,
                                    modifier = Modifier.fillMaxSize(),
                                    bindContent = { vmi ->
                                        LaunchedEffect(vmi, propIndex, reducedMotion) {
                                            vmi.setNumber("prop", propIndex.toFloat())
                                            vmi.setBoolean("reducedMotion", reducedMotion)
                                        }
                                        LaunchedEffect(vmi, enterPulse, tapPulse) {
                                            if (enterPulse + tapPulse > 0) vmi.fireTrigger("enter")
                                        }
                                        LaunchedEffect(vmi, acceptPulse) {
                                            if (acceptPulse > 0) vmi.fireTrigger("accept")
                                        }
                                        LaunchedEffect(vmi, declinePulse) {
                                            if (declinePulse > 0) vmi.fireTrigger("decline")
                                        }
                                    },
                                    fallbackContent = {
                                        MindyVectorFallback(
                                            mood = if (declinePulse > 0) 35f else 4f,
                                            size = mascotSize * 0.94f,
                                            proudOverride = acceptPulse > 0 || timerActive,
                                            bobPulse = enterPulse + acceptPulse + tapPulse,
                                            gigglePulse = tapPulse,
                                            sparklePulse = acceptPulse + tapPulse,
                                            shrugPulse = declinePulse,
                                            reducedMotion = reducedMotion,
                                            showPropIndex = propIndex
                                        )
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        AnimatedContent(
                            targetState = timerActive,
                            transitionSpec = {
                                if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                else fadeIn(tween(MindScrollDurations.STANDARD_MS)) togetherWith fadeOut(tween(150))
                            },
                            label = "breakSheetCountdownMorph"
                        ) { inCountdown ->
                            if (!inCountdown) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = openerText,
                                        color = sheetMuted,
                                        fontSize = 14.sp,
                                        lineHeight = 20.sp,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        maxLines = if (isExpanded) 4 else 2,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Text(
                                        text = titleText,
                                        color = sheetInk,
                                        fontSize = (22f + 4f * expandProgress).sp,
                                        lineHeight = (28f + 5f * expandProgress).sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        maxLines = if (isExpanded) 6 else 3,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = reasonText,
                                            color = sheetMuted,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Surface(
                                            shape = CircleShape,
                                            color = chipBg,
                                            border = BorderStroke(1.dp, sheetBorder)
                                        ) {
                                            Text(
                                                text = "$durationMin min",
                                                color = sheetInk,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    // Expanded full-screen context section
                                    if (expandProgress > 0.12f) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 10.dp)
                                                .graphicsLayer { alpha = ((expandProgress - 0.12f) / 0.45f).coerceIn(0f, 1f) }
                                        ) {
                                            if (extraMessage != null) {
                                                Surface(
                                                    shape = RoundedCornerShape(18.dp),
                                                    color = chipBg.copy(alpha = 0.72f),
                                                    border = BorderStroke(1.dp, sheetBorder),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Text(
                                                        text = extraMessage,
                                                        color = sheetInk,
                                                        fontSize = 15.sp,
                                                        lineHeight = 22.sp,
                                                        textAlign = TextAlign.Center,
                                                        modifier = Modifier.padding(16.dp)
                                                    )
                                                }
                                            }

                                            Surface(
                                                shape = RoundedCornerShape(18.dp),
                                                color = chipBg.copy(alpha = 0.55f),
                                                border = BorderStroke(1.dp, sheetBorder.copy(alpha = 0.8f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                                    horizontalArrangement = Arrangement.SpaceEvenly
                                                ) {
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Text(
                                                            text = MindyStrings.breakSessionLabel(language),
                                                            color = sheetMuted,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            letterSpacing = 0.7.sp
                                                        )
                                                        Text(
                                                            text = "${sessionReels.coerceAtLeast(1)} reels",
                                                            color = sheetInk,
                                                            fontSize = 18.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .width(1.dp)
                                                            .height(34.dp)
                                                            .background(sheetBorder)
                                                    )
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Text(
                                                            text = "ELAPSED",
                                                            color = sheetMuted,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            letterSpacing = 0.7.sp
                                                        )
                                                        Text(
                                                            text = TimeFormat.formatDuration(sessionElapsedMs.coerceAtLeast(60_000L)),
                                                            color = sheetInk,
                                                            fontSize = 18.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = MindyStrings.breakDragCue(isExpanded, language),
                                        color = sheetMuted.copy(alpha = 0.78f),
                                        fontSize = 11.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                // Countdown ring state inside draggable sheet after "Do it"
                                val totalSeconds = durationMin * 60
                                var remainingSeconds by remember { mutableIntStateOf(totalSeconds) }
                                LaunchedEffect(Unit) {
                                    while (remainingSeconds > 0) {
                                        delay(1_000L)
                                        remainingSeconds--
                                    }
                                    completeAndClose()
                                }
                                val ringFraction by animateFloatAsState(
                                    targetValue = remainingSeconds.toFloat() / totalSeconds.coerceAtLeast(1).toFloat(),
                                    animationSpec = tween(if (reducedMotion) 0 else 250),
                                    label = "breakCountdownRing"
                                )
                                val minsLeft = remainingSeconds / 60
                                val secsLeft = remainingSeconds % 60
                                val formattedClock = String.format(Locale.US, "%d:%02d", minsLeft, secsLeft)

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = MindyStrings.breakTimerTitle(language, tone),
                                        color = sheetInk,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size((124f + 24f * expandProgress).dp)
                                            .semantics { contentDescription = "Break countdown $formattedClock" }
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            drawArc(
                                                color = sheetBorder.copy(alpha = 0.35f),
                                                startAngle = 0f,
                                                sweepAngle = 360f,
                                                useCenter = false,
                                                style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                                            )
                                            drawArc(
                                                color = actionFill,
                                                startAngle = -90f,
                                                sweepAngle = 360f * ringFraction.coerceIn(0f, 1f),
                                                useCenter = false,
                                                style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
                                            )
                                        }
                                        Text(
                                            text = formattedClock,
                                            color = sheetInk,
                                            fontSize = 26.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Sticky bottom actions bar
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 18.dp)
                    ) {
                        if (!timerActive) {
                            val doItInteraction = remember { MutableInteractionSource() }
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    SoundEffects.play(SoundCue.CONFIRM)
                                    acceptPulse++
                                    timerActive = true
                                    onAcceptStarted()
                                },
                                interactionSource = doItInteraction,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = actionFill,
                                    contentColor = androidx.compose.ui.graphics.Color.White
                                ),
                                contentPadding = PaddingValues(vertical = 14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .mindScrollChunkyPress(doItInteraction, reducedMotion = reducedMotion)
                            ) {
                                Text(
                                    text = MindyStrings.breakDoIt(language),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(
                                    onClick = { declineAndClose(permanent = false) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text(
                                        text = MindyStrings.breakCantDoNow(language),
                                        color = sheetInk,
                                        fontSize = 13.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2
                                    )
                                }
                                TextButton(
                                    onClick = { declineAndClose(permanent = true) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text(
                                        text = MindyStrings.breakNotInterested(language),
                                        color = sheetMuted,
                                        fontSize = 13.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2
                                    )
                                }
                            }
                        } else {
                            Button(
                                onClick = { completeAndClose() },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = actionFill,
                                    contentColor = androidx.compose.ui.graphics.Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                            ) {
                                Text(
                                    text = MindyStrings.breakIDidIt(language),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private class SheetOverlayRootView(context: Context) : FrameLayout(context) {
        var onBackRequested: (() -> Boolean)? = null

        private val backCallback: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            OnBackInvokedCallback {
                onBackRequested?.invoke()
            }
        } else {
            null
        }

        init {
            isFocusable = true
            isFocusableInTouchMode = true
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            requestFocus()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val cb = backCallback as? OnBackInvokedCallback ?: return
                runCatching {
                    findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(
                        OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                        cb
                    )
                }
            }
        }

        override fun onDetachedFromWindow() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val cb = backCallback as? OnBackInvokedCallback
                if (cb != null) {
                    runCatching {
                        findOnBackInvokedDispatcher()?.unregisterOnBackInvokedCallback(cb)
                    }
                }
            }
            super.onDetachedFromWindow()
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
                if (onBackRequested?.invoke() == true) return true
            }
            return super.dispatchKeyEvent(event)
        }
    }

    private fun dp(value: Int): Int {
        val density = context.resources.displayMetrics.density
        return (value * density).roundToInt()
    }

    private fun dp(value: Float): Int {
        val density = context.resources.displayMetrics.density
        return (value * density).roundToInt()
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255).roundToInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    private class NudgeOverlayRootView(
        context: Context,
        private val onBackDismiss: () -> Unit
    ) : FrameLayout(context) {

        var dismissUnlocked: Boolean = false

        private val backCallback: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            OnBackInvokedCallback {
                if (dismissUnlocked) {
                    onBackDismiss()
                }
            }
        } else {
            null
        }

        init {
            isClickable = true
            isFocusable = true
            isFocusableInTouchMode = true
        }

        override fun onTouchEvent(event: MotionEvent): Boolean = true

        override fun performClick(): Boolean {
            super.performClick()
            return true
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val cb = backCallback as? OnBackInvokedCallback ?: return
                runCatching {
                    findOnBackInvokedDispatcher()?.registerOnBackInvokedCallback(
                        OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                        cb
                    )
                }
            }
        }

        override fun onDetachedFromWindow() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val cb = backCallback as? OnBackInvokedCallback
                if (cb != null) {
                    runCatching {
                        findOnBackInvokedDispatcher()?.unregisterOnBackInvokedCallback(cb)
                    }
                }
            }
            super.onDetachedFromWindow()
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled && dismissUnlocked) {
                    onBackDismiss()
                }
                return true
            }
            return super.dispatchKeyEvent(event)
        }
    }

    private class CircularCountdownView(
        context: Context,
        private val dpPx: (Float) -> Int
    ) : View(context) {

        private val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = COLOR_NUDGE_SURFACE
        }
        private val outerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpPx(1.5f).coerceAtLeast(1).toFloat()
            color = COLOR_NUDGE_STROKE
        }
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpPx(10f).coerceAtLeast(2).toFloat()
            color = COLOR_NUDGE_TRACK
        }
        private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = dpPx(10f).coerceAtLeast(2).toFloat()
            strokeCap = Paint.Cap.ROUND
            color = COLOR_NUDGE_AMBER
        }
        private val numberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NUDGE_TEXT_PRIMARY
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
            textSize = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                48f,
                resources.displayMetrics
            )
        }
        private val unitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_NUDGE_TEXT_SECONDARY
            textAlign = Paint.Align.CENTER
            typeface = Typeface.MONOSPACE
            textSize = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,
                12f,
                resources.displayMetrics
            )
        }
        private val arcRect = RectF()
        private var progress = 1f
        private var secondsLeft = NUDGE_WAIT_SECONDS

        fun updateCountdown(newProgress: Float, newSecondsLeft: Int) {
            val clamped = newProgress.coerceIn(0f, 1f)
            if (progress == clamped && secondsLeft == newSecondsLeft) return
            progress = clamped
            secondsLeft = newSecondsLeft
            invalidate()
        }

        override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
            super.onSizeChanged(w, h, oldw, oldh)
            val minDim = minOf(w, h).toFloat()
            val ringInset = dpPx(14f).toFloat()
            val half = (minDim / 2f - ringInset).coerceAtLeast(0f)
            val cx = w / 2f
            val cy = h / 2f
            arcRect.set(cx - half, cy - half, cx + half, cy + half)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val outerRadius = (minOf(width, height) / 2f) - outerBorderPaint.strokeWidth
            if (outerRadius <= 0f) return

            canvas.drawCircle(cx, cy, outerRadius, discPaint)
            canvas.drawCircle(cx, cy, outerRadius, outerBorderPaint)

            val ringRadius = arcRect.width() / 2f
            if (ringRadius > 0f) {
                canvas.drawCircle(cx, cy, ringRadius, trackPaint)
                if (secondsLeft > 0 && progress > 0f) {
                    progressPaint.color = COLOR_NUDGE_AMBER
                    val sweep = 360f * progress
                    val start = -90f + (360f - sweep)
                    canvas.drawArc(arcRect, start, sweep, false, progressPaint)
                } else if (secondsLeft <= 0) {
                    progressPaint.color = COLOR_NUDGE_LIME
                    canvas.drawCircle(cx, cy, ringRadius, progressPaint)
                }
            }

            if (secondsLeft > 0) {
                numberPaint.color = COLOR_NUDGE_TEXT_PRIMARY
                val numFm = numberPaint.fontMetrics
                val numBaseline = cy - (numFm.ascent + numFm.descent) / 2f - dpPx(6f)
                canvas.drawText(secondsLeft.toString(), cx, numBaseline, numberPaint)

                val unitFm = unitPaint.fontMetrics
                val unitBaseline = cy + dpPx(26f) - (unitFm.ascent + unitFm.descent) / 2f
                canvas.drawText("SEC", cx, unitBaseline, unitPaint)
            } else {
                numberPaint.color = COLOR_NUDGE_LIME
                val doneFm = numberPaint.fontMetrics
                val doneBaseline = cy - (doneFm.ascent + doneFm.descent) / 2f - dpPx(6f)
                canvas.drawText("0", cx, doneBaseline, numberPaint)

                val readyFm = unitPaint.fontMetrics
                val readyBaseline = cy + dpPx(26f) - (readyFm.ascent + readyFm.descent) / 2f
                canvas.drawText("READY", cx, readyBaseline, unitPaint)
            }
        }
    }

    companion object {
        const val NUDGE_WAIT_SECONDS = 10
        const val NUDGE_WAIT_DURATION_MS = 10_000L
        private const val COUNTDOWN_FRAME_MS = 16L
        const val ACTIVITY_AUTO_DISMISS_MS = 15_000L  // 15 seconds for activity
        const val TOAST_AUTO_DISMISS_MS = 5_000L
    }
}
