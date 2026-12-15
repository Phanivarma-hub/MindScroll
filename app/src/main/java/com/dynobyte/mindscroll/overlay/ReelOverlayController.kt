package com.dynobyte.mindscroll.overlay

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.dynobyte.mindscroll.R
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.debug.HealthState
import com.dynobyte.mindscroll.reels.ReelStats
import com.dynobyte.mindscroll.reels.ReelTracker
import com.dynobyte.mindscroll.util.AppPrefs
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

private const val TAG = "MS_R"

// Warm cream pill palette with progressive border tints as reel count climbs.
private const val COLOR_CREAM = 0xFFFFE9C7.toInt()
private const val COLOR_BORDER = 0xFFF5CFA0.toInt()
private const val COLOR_BORDER_AMBER = 0xFFE8B26A.toInt()
private const val COLOR_BORDER_CORAL = 0xFFE0917A.toInt()
private const val COLOR_BORDER_RED = 0xFFD97C7C.toInt()
private const val COLOR_TEXT = 0xFF5A3A1E.toInt()

private const val LONG_PRESS_MS = 650L
private const val DRAG_SLOP_PX = 12f
private const val TOP_MARGIN_DP = 8
private const val PILL_STROKE_DP = 1.5f
private const val PILL_MIN_WIDTH_DP = 104
private const val MASCOT_SIZE_DP = 42
private const val COUNT_TEXT_SP = 25f

/**
 * Floating top-center reel count pill hosted by the accessibility service.
 * Displays only the Mindy mascot (stepping through progressively worse expressions as
 * sessionCount increases) and the numeric session reel count. Uses TYPE_ACCESSIBILITY_OVERLAY
 * by default and falls back to TYPE_APPLICATION_OVERLAY only when enabled and permitted.
 * All window mutations happen on the main thread.
 */
class ReelOverlayController(private val serviceContext: AccessibilityService) {

    private val context: Context = serviceContext
    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var rootView: View? = null
    private var panel: LinearLayout? = null
    private var brainView: ImageView? = null
    private var countView: TextView? = null

    private var attached = false
    private var lastCount = -1
    private var lastDrawableRes = 0
    private var lastBorderColor = 0

    private var syncJob: Job? = null
    private var longPress: Runnable? = null

    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var dragging = false

    fun attach() {
        if (syncJob != null) return
        val prefsFlow = combine(
            AppPrefs.collectionEnabled,
            AppPrefs.overlayEnabled,
            AppPrefs.overlayShowAlways
        ) { collectionEnabled, overlayEnabled, showAlways ->
            PrefsInputs(collectionEnabled, overlayEnabled, showAlways)
        }
        syncJob = scope.launch {
            combine(
                prefsFlow,
                ReelTracker.stats,
                ReelTracker.foregroundPackage,
                ReelTracker.screenOn
            ) { prefs, stats, foreground, screenOn ->
                OverlayInputs(
                    collectionEnabled = prefs.collectionEnabled,
                    overlayEnabled = prefs.overlayEnabled,
                    showAlways = prefs.showAlways,
                    stats = stats,
                    foreground = foreground,
                    screenOn = screenOn
                )
            }.collect { inputs ->
                reconcile(inputs)
            }
        }
    }

    fun detach() {
        syncJob?.cancel()
        syncJob = null
        handler.removeCallbacksAndMessages(null)
        longPress = null
        removeOverlay("detach")
        scope.cancel()
    }

    private data class PrefsInputs(
        val collectionEnabled: Boolean,
        val overlayEnabled: Boolean,
        val showAlways: Boolean
    )

    private data class OverlayInputs(
        val collectionEnabled: Boolean,
        val overlayEnabled: Boolean,
        val showAlways: Boolean,
        val stats: ReelStats,
        val foreground: String?,
        val screenOn: Boolean
    )

    private data class PillVisualState(
        val drawableRes: Int,
        val borderColor: Int,
        val tierLabel: String
    )

    private fun reconcile(inputs: OverlayInputs) {
        val watchedForeground = inputs.foreground
            ?.takeIf { WatchedApps.isWatched(it) && it != context.packageName }
        val shouldShow = inputs.collectionEnabled &&
            inputs.overlayEnabled &&
            inputs.screenOn &&
            watchedForeground != null &&
            (inputs.stats.inReelsMode || inputs.showAlways)

        if (!shouldShow) {
            removeOverlay(checkIntent(inputs))
            return
        }
        val justAttached = !attached
        if (!attached) {
            addOverlay()
        }
        updateContent(inputs.stats, force = justAttached)
    }

    private fun checkIntent(inputs: OverlayInputs): String = when {
        !inputs.overlayEnabled -> "disabled"
        !inputs.collectionEnabled -> "collection-off"
        !inputs.screenOn -> "screen-off"
        inputs.foreground == null -> "no-foreground"
        !WatchedApps.isWatched(inputs.foreground) -> "not-watched-foreground"
        !inputs.stats.inReelsMode && !inputs.showAlways -> "not-in-reels"
        else -> "hidden"
    }

    private fun addOverlay() {
        if (attached) return
        val density = context.resources.displayMetrics.density
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = (TOP_MARGIN_DP * density).roundToInt()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                fitInsetsTypes = WindowInsets.Type.statusBars() or
                    WindowInsets.Type.navigationBars() or
                    WindowInsets.Type.displayCutout()
            }
        }
        val view = buildView()
        attachTouch(view, params)
        try {
            windowManager.addView(view, params)
            rootView = view
            attached = true
            HealthState.setOverlayAttached(true)
            // Fresh view hierarchy: clear cached paint state so the first render always draws.
            lastCount = -1
            lastDrawableRes = 0
            lastBorderColor = 0
            DebugLog.i(TAG, "OVERLAY_SHOWN type=${windowType()}")
        } catch (t: Throwable) {
            rootView = null
            panel = null
            brainView = null
            countView = null
            attached = false
            HealthState.setOverlayAttached(false)
            DebugLog.e(TAG, "OVERLAY_HIDDEN reason=add-failed", t)
        }
    }

    private fun removeOverlay(reason: String) {
        val view = rootView ?: return
        countView?.animate()?.cancel()
        rootView = null
        panel = null
        brainView = null
        countView = null
        attached = false
        HealthState.setOverlayAttached(false)
        try {
            windowManager.removeView(view)
            DebugLog.i(TAG, "OVERLAY_HIDDEN reason=$reason")
        } catch (_: Throwable) {
            // Already detached by the system.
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

    private fun buildView(): View {
        val density = context.resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).roundToInt()

        val pill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            minimumWidth = dp(PILL_MIN_WIDTH_DP)
            setPadding(dp(14), dp(7), dp(18), dp(7))
            contentDescription = "MindScroll reel counter: 0"
            elevation = dp(6).toFloat()
        }

        val mascot = ImageView(context).apply {
            setImageResource(R.drawable.mascot_overexcited)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(MASCOT_SIZE_DP), dp(MASCOT_SIZE_DP))
            contentDescription = null
        }

        val count = TextView(context).apply {
            text = "0"
            setTextColor(COLOR_TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, COUNT_TEXT_SP)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            includeFontPadding = false
            setPadding(dp(8), 0, 0, 0)
            fontFeatureSettings = "tnum"
        }

        pill.addView(mascot)
        pill.addView(count)

        brainView = mascot
        countView = count
        panel = pill
        applyPillBackground(COLOR_BORDER)
        return pill
    }

    private fun attachTouch(view: View, params: WindowManager.LayoutParams) {
        view.setOnTouchListener { touched, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragging = false
                    longPress = Runnable {
                        onLongPress()
                    }.also { handler.postDelayed(it, LONG_PRESS_MS) }
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragging && (abs(dx) > DRAG_SLOP_PX || abs(dy) > DRAG_SLOP_PX)) {
                        dragging = true
                        cancelLongPress()
                    }
                    if (dragging) {
                        params.x = startX + dx.toInt()
                        params.y = startY + dy.toInt()
                        try {
                            windowManager.updateViewLayout(touched, params)
                        } catch (_: Throwable) {
                            // Window detached mid-drag.
                        }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    cancelLongPress()
                    if (dragging) {
                        clampToScreen(touched, params)
                    }
                    true
                }

                MotionEvent.ACTION_CANCEL -> {
                    cancelLongPress()
                    true
                }

                else -> false
            }
        }
    }

    private fun cancelLongPress() {
        longPress?.let { handler.removeCallbacks(it) }
        longPress = null
    }

    private fun clampToScreen(view: View, params: WindowManager.LayoutParams) {
        val metrics = context.resources.displayMetrics
        // Horizontal gravity is CENTER_HORIZONTAL, so x=0 is centered on the display.
        val maxOffsetX = ((metrics.widthPixels - view.width) / 2).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - view.height).coerceAtLeast(0)
        params.x = params.x.coerceIn(-maxOffsetX, maxOffsetX)
        params.y = params.y.coerceIn(0, maxY)
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Throwable) {
            // Window detached mid-drag.
        }
    }

    private fun onLongPress() {
        ReelTracker.resetSession()
        Toast.makeText(context, "Reel counter reset", Toast.LENGTH_SHORT).show()
        updateContent(ReelTracker.stats.value, force = true)
    }

    private fun updateContent(stats: ReelStats, force: Boolean) {
        if (!attached) return

        val count = stats.sessionCount.coerceAtLeast(0)
        if (!force && count == lastCount) return

        val changed = count != lastCount
        val increased = lastCount >= 0 && count > lastCount
        lastCount = count

        countView?.text = count.toString()
        panel?.contentDescription = "MindScroll reel counter: $count"
        if (increased) {
            popCount()
        }

        val visual = visualStateForCount(count)
        if (visual.drawableRes != lastDrawableRes) {
            val shouldAnimate = lastDrawableRes != 0 && ValueAnimator.areAnimatorsEnabled()
            lastDrawableRes = visual.drawableRes
            if (shouldAnimate) {
                popMascotSwap(visual.drawableRes)
            } else {
                brainView?.setImageResource(visual.drawableRes)
            }
        }
        if (visual.borderColor != lastBorderColor) {
            lastBorderColor = visual.borderColor
            applyPillBackground(visual.borderColor)
        }

        if (changed) {
            DebugLog.d(TAG, "OVERLAY_UPDATE count=$count mascot=${visual.tierLabel}")
        }
    }

    private fun applyPillBackground(borderColor: Int) {
        val target = panel ?: return
        val density = context.resources.displayMetrics.density
        val strokePx = (PILL_STROKE_DP * density).roundToInt().coerceAtLeast(1)
        val drawable = (target.background as? GradientDrawable) ?: GradientDrawable().also {
            it.shape = GradientDrawable.RECTANGLE
            target.background = it
        }
        drawable.cornerRadius = 999f * density
        drawable.setColor(withAlpha(COLOR_CREAM, 0.94f))
        drawable.setStroke(strokePx, borderColor)
    }

    private fun visualStateForCount(count: Int): PillVisualState = when {
        count >= 30 -> PillVisualState(
            drawableRes = R.drawable.mascot_depressed,
            borderColor = COLOR_BORDER_RED,
            tierLabel = "depressed"
        )
        count >= 20 -> PillVisualState(
            drawableRes = R.drawable.mascot_sad,
            borderColor = COLOR_BORDER_CORAL,
            tierLabel = "sad"
        )
        count >= 10 -> PillVisualState(
            drawableRes = R.drawable.mascot_normal,
            borderColor = COLOR_BORDER_AMBER,
            tierLabel = "normal"
        )
        count >= 5 -> PillVisualState(
            drawableRes = R.drawable.mascot_excited,
            borderColor = COLOR_BORDER,
            tierLabel = "excited"
        )
        else -> PillVisualState(
            drawableRes = R.drawable.mascot_overexcited,
            borderColor = COLOR_BORDER,
            tierLabel = "overexcited"
        )
    }

    private fun popMascotSwap(drawableRes: Int) {
        val target = brainView ?: return
        target.animate().cancel()
        target.animate()
            .scaleX(0.75f)
            .scaleY(0.75f)
            .setDuration(90L)
            .withEndAction {
                target.setImageResource(drawableRes)
                target.animate()
                    .scaleX(1.12f)
                    .scaleY(1.12f)
                    .setDuration(110L)
                    .withEndAction {
                        target.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(90L)
                            .start()
                    }
                    .start()
            }
            .start()
    }

    private fun popCount() {
        if (!ValueAnimator.areAnimatorsEnabled()) return
        val target = countView ?: return
        target.animate().cancel()
        target.scaleX = 1f
        target.scaleY = 1f
        target.animate()
            .scaleX(1.15f)
            .scaleY(1.15f)
            .setDuration(75)
            .withEndAction {
                target.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(75)
                    .start()
            }
            .start()
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255).roundToInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }
}
