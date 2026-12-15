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
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.dynobyte.mindscroll.R
import com.dynobyte.mindscroll.debug.DebugLog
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
    private var pendingNotNow: (() -> Unit)? = null
    private var pendingTimeout: (() -> Unit)? = null
    @Volatile
    private var currentType: CardType = CardType.ACTIVITY

    val isShowing: Boolean get() = rootView != null
    val isNudgeShowing: Boolean get() = rootView != null && currentType == CardType.NUDGE
    val showingType: CardType? get() = if (rootView != null) currentType else null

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
        pendingDismiss = null
        pendingNotNow = null
        pendingTimeout = null
        abandonNudgeAudioFocus()
        removeView()
    }

    private fun showNudgeNow(
        message: String,
        onDismiss: () -> Unit
    ): Boolean {
        hideNow("replace")
        pendingDismiss = onDismiss
        currentType = CardType.NUDGE

        val ui = buildNudgeView(message) {
            val dismiss = pendingDismiss
            hideNow("dismiss")
            dismiss?.invoke()
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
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

        return try {
            windowManager.addView(ui.root, params)
            rootView = ui.root
            ui.root.requestFocus()
            requestNudgeAudioFocus()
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
        onNotNow: () -> Unit,
        onTimeout: () -> Unit,
        onBreakCompleted: (durationMin: Int) -> Unit
    ): Boolean {
        hideNow("replace")
        pendingNotNow = onNotNow
        pendingTimeout = onTimeout
        currentType = CardType.ACTIVITY

        val owner = OverlayLifecycleOwner()
        val reducedMotion = isSystemReducedMotion(context) ||
            isMinimalTone(AppPrefs.reminderPersonality.value)
        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val activeLanguage by AppPrefs.preferredLanguage.collectAsStateWithLifecycle()
                val activeTone by AppPrefs.reminderPersonality.collectAsStateWithLifecycle()
                BreakSuggestionSheetOverlay(
                    recommendation = recommendation,
                    sessionReels = sessionReels,
                    sessionElapsedMs = sessionElapsedMs,
                    language = activeLanguage,
                    tone = activeTone,
                    reducedMotion = reducedMotion || isMinimalTone(activeTone),
                    onAcceptStarted = {
                        // Keep card mounted for countdown timer; cancel auto-dismiss
                        autoDismiss?.let { handler.removeCallbacks(it) }
                        autoDismiss = null
                        pendingTimeout = null
                        pendingNotNow = null
                        onAction()
                        if (AppPrefs.takeHomeOnBreakStart.value) {
                            try {
                                serviceContext.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                            } catch (_: Throwable) {
                            }
                        }
                    },
                    onDeclineFinished = {
                        val cb = pendingNotNow
                        hideNow("not-now")
                        cb?.invoke()
                    },
                    onBreakFinished = { minutes ->
                        MindyOverlayBus.emitBreakCompletedAt(ReelTracker.stats.value.sessionCount)
                        onBreakCompleted(minutes)
                        hideNow("break-completed")
                    }
                )
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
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

        return try {
            owner.onAttach()
            windowManager.addView(composeView, params)
            rootView = composeView
            activityLifecycleOwner = owner
            val runnable = Runnable {
                autoDismiss = null
                val timeout = pendingTimeout
                pendingNotNow = null
                pendingTimeout = null
                hideNow("auto-dismiss")
                timeout?.invoke()
            }
            autoDismiss = runnable
            handler.postDelayed(runnable, ACTIVITY_AUTO_DISMISS_MS)
            DebugLog.i(TAG, "ACTIVITY_CARD_SHOWN compose-sheet")
            true
        } catch (t: Throwable) {
            owner.onDetach()
            rootView = null
            activityLifecycleOwner = null
            pendingNotNow = null
            pendingTimeout = null
            DebugLog.e(TAG, "ACTIVITY_CARD_HIDDEN reason=add-failed", t)
            false
        }
    }

    private fun hideNow(reason: String) {
        autoDismiss?.let { handler.removeCallbacks(it) }
        autoDismiss = null
        nudgeTicker?.let { handler.removeCallbacks(it) }
        nudgeTicker = null
        pendingDismiss = null
        pendingNotNow = null
        pendingTimeout = null
        abandonNudgeAudioFocus()
        if (removeView()) {
            DebugLog.i(TAG, "CARD_HIDDEN type=${currentType.name} reason=$reason")
        }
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
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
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

    /** Activity card: title, message body, "<activity> · <durationMin> min", "Do it" and "Not now". */
    @Composable
    private fun BreakSuggestionSheetOverlay(
        recommendation: Recommendation,
        sessionReels: Int,
        sessionElapsedMs: Long,
        language: String,
        tone: String,
        reducedMotion: Boolean,
        onAcceptStarted: () -> Unit,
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
        val titleText = remember(recommendation) {
            BreakCardHelper.titleForRecommendation(recommendation)
        }
        val reasonText = remember(sessionReels, sessionElapsedMs, language) {
            BreakCardHelper.formatReason(sessionReels, sessionElapsedMs, language)
        }
        val durationMin = recommendation.durationMin.coerceIn(1, 30)

        var entered by remember { mutableStateOf(false) }
        var dismissed by remember { mutableStateOf(false) }
        var timerActive by remember { mutableStateOf(false) }
        var enterPulse by remember { mutableIntStateOf(0) }
        var acceptPulse by remember { mutableIntStateOf(0) }
        var declinePulse by remember { mutableIntStateOf(0) }

        LaunchedEffect(Unit) {
            entered = true
            if (!reducedMotion) delay(120L)
            enterPulse++
        }

        val scrimAlpha by animateFloatAsState(
            targetValue = if (entered && !dismissed) 0.45f else 0f,
            animationSpec = tween(
                durationMillis = if (reducedMotion) 0 else if (dismissed) 200 else 200
            ),
            label = "breakScrimAlpha"
        )
        val sheetProgress by animateFloatAsState(
            targetValue = if (entered && !dismissed) 1f else 0f,
            animationSpec = if (reducedMotion) {
                tween(0)
            } else if (dismissed) {
                tween(220, easing = MindScrollEasings.Standard)
            } else {
                MindScrollSprings.Pop
            },
            label = "breakSheetSlide"
        )

        val mindyScale = remember { Animatable(if (reducedMotion) 1f else 0.7f) }
        LaunchedEffect(enterPulse) {
            if (enterPulse > 0 && !reducedMotion) {
                mindyScale.snapTo(1.12f)
                mindyScale.animateTo(1f, MindScrollSprings.Pop)
            } else if (enterPulse > 0) {
                mindyScale.snapTo(1f)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = scrimAlpha))
                .clickable(enabled = !dismissed, indication = null, interactionSource = remember { MutableInteractionSource() }) {
                    // Prevent accidental background clicks bleeding through to Reels
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val heightPx = 360f * density
                        translationY = (1f - sheetProgress) * heightPx
                    }
            ) {
                // Opaque bottom-anchored sheet
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = sheetBg,
                    border = BorderStroke(1.5.dp, sheetBorder),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(start = 24.dp, end = 24.dp, top = 56.dp, bottom = 20.dp)
                    ) {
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
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = MindyStrings.breakEyebrow(language, tone).uppercase(),
                                        color = sheetMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp
                                    )
                                    Text(
                                        text = titleText,
                                        color = sheetInk,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = reasonText,
                                            color = sheetMuted,
                                            fontSize = 13.sp,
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

                                    Spacer(modifier = Modifier.height(6.dp))

                                    val doItInteraction = remember { MutableInteractionSource() }
                                    Button(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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

                                    TextButton(
                                        onClick = {
                                            if (!dismissed) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                declinePulse++
                                                scope.launch {
                                                    if (!reducedMotion) delay(120L)
                                                    dismissed = true
                                                    if (!reducedMotion) delay(220L)
                                                    onDeclineFinished()
                                                }
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                    ) {
                                        Text(
                                            text = MindyStrings.breakNotNow(language),
                                            color = sheetInk,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            } else {
                                // Countdown ring state after "Do it"
                                val totalSeconds = durationMin * 60
                                var remainingSeconds by remember { mutableIntStateOf(totalSeconds) }
                                LaunchedEffect(Unit) {
                                    while (remainingSeconds > 0) {
                                        delay(1_000L)
                                        remainingSeconds--
                                    }
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    dismissed = true
                                    if (!reducedMotion) delay(220L)
                                    onBreakFinished(durationMin)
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
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = MindyStrings.breakTimerTitle(language, tone),
                                        color = sheetInk,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(116.dp)
                                            .semantics { contentDescription = "Break countdown $formattedClock" }
                                    ) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            drawArc(
                                                color = sheetBorder.copy(alpha = 0.35f),
                                                startAngle = 0f,
                                                sweepAngle = 360f,
                                                useCenter = false,
                                                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                                            )
                                            drawArc(
                                                color = actionFill,
                                                startAngle = -90f,
                                                sweepAngle = 360f * ringFraction.coerceIn(0f, 1f),
                                                useCenter = false,
                                                style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                                            )
                                        }
                                        Text(
                                            text = formattedClock,
                                            color = sheetInk,
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            scope.launch {
                                                dismissed = true
                                                if (!reducedMotion) delay(220L)
                                                onBreakFinished(durationMin)
                                            }
                                        },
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

                // BreakMindy (~96dp) peeking over top sheet edge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .size(width = 164.dp, height = 96.dp)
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
                        playing = !reducedMotion || acceptPulse > 0 || declinePulse > 0,
                        modifier = Modifier.fillMaxSize(),
                        bindContent = { vmi ->
                            LaunchedEffect(vmi, propIndex, reducedMotion) {
                                vmi.setNumber("prop", propIndex.toFloat())
                                vmi.setBoolean("reducedMotion", reducedMotion)
                            }
                            LaunchedEffect(vmi, enterPulse) { if (enterPulse > 0) vmi.fireTrigger("enter") }
                            LaunchedEffect(vmi, acceptPulse) { if (acceptPulse > 0) vmi.fireTrigger("accept") }
                            LaunchedEffect(vmi, declinePulse) { if (declinePulse > 0) vmi.fireTrigger("decline") }
                        },
                        fallbackContent = {
                            MindyVectorFallback(
                                mood = 0f,
                                size = 92.dp,
                                proudOverride = acceptPulse > 0,
                                bobPulse = enterPulse + acceptPulse,
                                sparklePulse = acceptPulse,
                                reducedMotion = reducedMotion,
                                showPropIndex = propIndex
                            )
                        }
                    )
                }
            }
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
    }
}
