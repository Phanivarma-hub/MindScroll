package com.dynobyte.mindscroll.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.dynobyte.mindscroll.R
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.debug.HealthState
import com.dynobyte.mindscroll.reels.DwellClasses
import com.dynobyte.mindscroll.reels.ReelMood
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "MS_R"

// Overlay palette (soft cream card with a warm border).
private const val COLOR_CREAM = 0xFFE9C7.toInt()
private const val COLOR_BORDER = 0xFFF5CFA0.toInt()
private const val COLOR_BORDER_AMBER = 0xFFE8B26A.toInt()
private const val COLOR_BORDER_RED = 0xFFD97C7C.toInt()
private const val COLOR_TEXT = 0xFF5A3A1E.toInt()
private const val COLOR_MUTED = 0xFF8A6A4A.toInt()

// Dwell-class chip colours (opaque here; the chip background applies its own alpha).
private const val COLOR_CLASS_SKIP = 0xFFB4463C.toInt()
private const val COLOR_CLASS_GLANCE = 0xFFB9770E.toInt()
private const val COLOR_CLASS_WATCH = 0xFF3D7EA6.toInt()
private const val COLOR_CLASS_ENGAGED = 0xFF2E7D32.toInt()

private const val MIN_UPDATE_INTERVAL_MS = 250L
private const val AUTO_COLLAPSE_MS = 4_000L
private const val LONG_PRESS_MS = 650L
private const val DRAG_SLOP_PX = 12f

/**
 * Floating reel counter hosted by the accessibility service. Uses
 * TYPE_ACCESSIBILITY_OVERLAY by default (no permission needed) and falls back to
 * TYPE_APPLICATION_OVERLAY only when the user enables that mode and holds the permission.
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
    private var expandedContainer: LinearLayout? = null
    private var expandedLast: TextView? = null
    private var expandedRate: TextView? = null
    private var expandedClass: TextView? = null

    private var layoutParams: WindowManager.LayoutParams? = null
    private var attached = false
    private var expanded = false
    private var lastCount = -1
    private var lastSignature = ""
    private var lastUpdateAt = 0L

    private var syncJob: Job? = null
    private var tickerJob: Job? = null
    private var autoCollapse: Runnable? = null
    private var longPress: Runnable? = null

    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var dragging = false
    private var longPressFired = false
    private var suppressTap = false

    fun attach() {
        if (syncJob != null) return
        val prefsFlow = combine(
            AppPrefs.collectionEnabled,
            AppPrefs.overlayEnabled,
            AppPrefs.overlayShowAlways,
            AppPrefs.overlayDetailed
        ) { collectionEnabled, overlayEnabled, showAlways, detailed ->
            PrefsInputs(collectionEnabled, overlayEnabled, showAlways, detailed)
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
                    detailed = prefs.detailed,
                    stats = stats,
                    foreground = foreground,
                    screenOn = screenOn
                )
            }.collect { inputs ->
                reconcile(inputs)
            }
        }
        tickerJob = scope.launch {
            while (isActive) {
                delay(1_000)
                if (attached) {
                    updateContent(ReelTracker.stats.value, force = false)
                }
            }
        }
    }

    fun detach() {
        tickerJob?.cancel()
        tickerJob = null
        syncJob?.cancel()
        syncJob = null
        handler.removeCallbacksAndMessages(null)
        autoCollapse = null
        longPress = null
        removeOverlay("detach")
        scope.cancel()
    }

    private data class PrefsInputs(
        val collectionEnabled: Boolean,
        val overlayEnabled: Boolean,
        val showAlways: Boolean,
        val detailed: Boolean
    )

    private data class OverlayInputs(
        val collectionEnabled: Boolean,
        val overlayEnabled: Boolean,
        val showAlways: Boolean,
        val detailed: Boolean,
        val stats: ReelStats,
        val foreground: String?,
        val screenOn: Boolean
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
        if (!attached) {
            addOverlay(inputs)
        }
        applyStyle(inputs.detailed)
        updateContent(inputs.stats, force = true)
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

    private fun addOverlay(inputs: OverlayInputs) {
        if (attached) return
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = AppPrefs.overlayX()
            y = AppPrefs.overlayY()
        }
        layoutParams = params

        val view = buildView()
        attachTouch(view, params)
        try {
            windowManager.addView(view, params)
            rootView = view
            attached = true
            HealthState.setOverlayAttached(true)
            expanded = AppPrefs.overlayDetailed.value
            // Re-attaching builds fresh views; forget the previous paint state so the
            // first update always renders and a stale count cannot suppress the pop.
            lastCount = -1
            lastSignature = ""
            lastUpdateAt = 0L
            applyStyle(AppPrefs.overlayDetailed.value)
            DebugLog.i(TAG, "OVERLAY_SHOWN type=${windowType()}")
        } catch (t: Throwable) {
            rootView = null
            attached = false
            HealthState.setOverlayAttached(false)
            DebugLog.e(TAG, "OVERLAY_HIDDEN reason=add-failed", t)
        }
    }

    private fun removeOverlay(reason: String) {
        val view = rootView ?: return
        rootView = null
        attached = false
        HealthState.setOverlayAttached(false)
        cancelAutoCollapse()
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

        val compact = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(7), dp(4), dp(11), dp(4))
            contentDescription = "MindScroll reel counter"
        }
        brainView = ImageView(context).apply {
            setImageResource(R.drawable.ic_brain_calm)
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
            contentDescription = null
        }
        countView = TextView(context).apply {
            text = "0"
            setTextColor(COLOR_TEXT)
            textSize = 18f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(dp(6), 0, 0, 0)
            fontFeatureSettings = "tnum"
        }
        compact.addView(brainView)
        compact.addView(countView)

        val expandedColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(0, dp(2), 0, 0)
        }
        expandedLast = TextView(context).apply {
            setTextColor(COLOR_TEXT)
            textSize = 12f
        }
        expandedRate = TextView(context).apply {
            setTextColor(COLOR_MUTED)
            textSize = 11f
        }
        expandedClass = TextView(context).apply {
            setTextColor(COLOR_TEXT)
            textSize = 10f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setPadding(dp(6), dp(1), dp(6), dp(1))
        }
        expandedColumn.addView(expandedLast)
        expandedColumn.addView(expandedRate)
        expandedColumn.addView(expandedClass)

        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        column.addView(compact)
        column.addView(expandedColumn)
        expandedContainer = expandedColumn

        val background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(19).toFloat()
            setColor(withAlpha(COLOR_CREAM, 0.92f))
            setStroke((1.5f * density).roundToInt(), COLOR_BORDER)
        }
        column.background = background
        column.elevation = dp(6).toFloat()

        panel = column
        return column
    }

    private fun applyStyle(detailed: Boolean) {
        val container = expandedContainer ?: return
        if (detailed) {
            container.visibility = View.VISIBLE
            expanded = true
        } else if (!expanded) {
            container.visibility = View.GONE
        }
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
                    longPressFired = false
                    suppressTap = false
                    longPress = Runnable {
                        longPressFired = true
                        suppressTap = true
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
                        AppPrefs.setOverlayPosition(params.x, params.y)
                        suppressTap = true
                    }
                    if (!suppressTap && !longPressFired) {
                        onTap()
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
        val maxX = (metrics.widthPixels - view.width).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - view.height).coerceAtLeast(0)
        params.x = params.x.coerceIn(0, maxX)
        params.y = params.y.coerceIn(0, maxY)
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Throwable) {
            // Window detached mid-drag.
        }
    }

    private fun onTap() {
        if (AppPrefs.overlayDetailed.value) return
        expanded = !expanded
        expandedContainer?.visibility = if (expanded) View.VISIBLE else View.GONE
        if (expanded) {
            updateContent(ReelTracker.stats.value, force = true)
            scheduleAutoCollapse()
        } else {
            cancelAutoCollapse()
        }
    }

    private fun scheduleAutoCollapse() {
        cancelAutoCollapse()
        val runnable = Runnable {
            autoCollapse = null
            if (!AppPrefs.overlayDetailed.value) {
                expanded = false
                expandedContainer?.visibility = View.GONE
            }
        }
        autoCollapse = runnable
        handler.postDelayed(runnable, AUTO_COLLAPSE_MS)
    }

    private fun cancelAutoCollapse() {
        autoCollapse?.let { handler.removeCallbacks(it) }
        autoCollapse = null
    }

    private fun onLongPress() {
        ReelTracker.resetSession()
        Toast.makeText(context, "Reel counter reset", Toast.LENGTH_SHORT).show()
        updateContent(ReelTracker.stats.value, force = true)
    }

    private fun updateContent(stats: ReelStats, force: Boolean) {
        if (!attached) return

        val signature = buildString {
            append(stats.sessionCount)
            append('|')
            append(stats.mood)
            append('|')
            append(stats.lastDwellMs)
            append('|')
            append(stats.averageDwellMs)
            append('|')
            append(stats.reelsPerMinute)
            append('|')
            append(stats.quickSkipStreak)
            append('|')
            append(stats.commentsOpen)
        }
        if (!force && signature == lastSignature) return

        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastUpdateAt < MIN_UPDATE_INTERVAL_MS) return
        lastUpdateAt = now
        val changed = signature != lastSignature
        lastSignature = signature

        countView?.text = stats.sessionCount.toString()
        if (lastCount >= 0 && stats.sessionCount > lastCount) {
            popCount()
        }
        lastCount = stats.sessionCount

        val brain = when (stats.mood) {
            ReelMood.CALM -> R.drawable.ic_brain_calm
            ReelMood.AMBER -> R.drawable.ic_brain_amber
            ReelMood.RED -> R.drawable.ic_brain_red
        }
        brainView?.setImageResource(brain)

        val borderColor = when (stats.mood) {
            ReelMood.CALM -> COLOR_BORDER
            ReelMood.AMBER -> COLOR_BORDER_AMBER
            ReelMood.RED -> COLOR_BORDER_RED
        }
        val density = context.resources.displayMetrics.density
        val radius = (19 * density)
        (panel?.background as? GradientDrawable)?.apply {
            setColor(withAlpha(COLOR_CREAM, 0.92f))
            cornerRadius = radius
            setStroke((1.5f * density).roundToInt(), borderColor)
        }

        if (expandedContainer?.visibility == View.VISIBLE) {
            val last = stats.lastDwellMs?.let { formatSeconds(it) } ?: "—"
            val avg = stats.averageDwellMs?.let { formatSeconds(it) } ?: "—"
            expandedLast?.text = "Last $last | Avg $avg"
            val rate = stats.reelsPerMinute
            val commentTag = if (stats.commentsOpen) " | comments" else ""
            expandedRate?.text = "$rate/min | quick-skips: ${stats.quickSkipStreak}$commentTag"
            val dwellClass = stats.lastDwellClass ?: DwellClasses.SKIP
            expandedClass?.text = dwellClass
            styleClassChip(dwellClass)
        }

        if (changed) {
            DebugLog.d(TAG, "OVERLAY_UPDATE count=${stats.sessionCount} mood=${stats.mood}")
        }
    }

    private fun styleClassChip(dwellClass: String) {
        val view = expandedClass ?: return
        val color = when (dwellClass) {
            DwellClasses.SKIP -> COLOR_CLASS_SKIP
            DwellClasses.GLANCE -> COLOR_CLASS_GLANCE
            DwellClasses.WATCH -> COLOR_CLASS_WATCH
            DwellClasses.ENGAGED, DwellClasses.LINGER -> COLOR_CLASS_ENGAGED
            else -> COLOR_MUTED
        }
        val density = context.resources.displayMetrics.density
        view.setTextColor(color)
        view.background = GradientDrawable().apply {
            cornerRadius = 7f * density
            setColor(withAlpha(color, 0.16f))
        }
    }

    private fun popCount() {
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

    private fun formatSeconds(ms: Long): String {
        val seconds = ms / 1000.0
        return String.format(java.util.Locale.US, "%.1fs", seconds)
    }

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255).roundToInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }
}
