package com.dynobyte.mindscroll.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.dynobyte.mindscroll.debug.DebugLog
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

private const val TAG = "MS_DECIDE"

private const val COLOR_CREAM = 0xFFE9C7.toInt()
private const val COLOR_BORDER = 0xFFF5CFA0.toInt()
private const val COLOR_TEXT = 0xFF5A3A1E.toInt()
private const val COLOR_MUTED = 0xFF8A6A4A.toInt()
private const val COLOR_ACTION = 0xFF8A4B1E.toInt()
private const val COLOR_NUDGE_BG = 0xFFF5E6D0.toInt()   // Warmer cream for nudge
private const val COLOR_NUDGE_BORDER = 0xFFE8D4B8.toInt()
private const val COLOR_NUDGE_TEXT = 0xFF6B4E2C.toInt()

/** Type of card to show. */
enum class CardType {
    NUDGE,      // "Stop. Wait 5 seconds. Breathe." - simple, dismiss only
    ACTIVITY    // Action button card - "See more from X", "Watch Y on YouTube", etc.
}

/**
 * Overlay card controller supporting two card types:
 * - NUDGE: simple breathing reminder, auto-dismisses in 8s, only dismiss button
 * - ACTIVITY: action recommendation with primary button + dismiss
 */
class GuidanceCardController(private val serviceContext: AccessibilityService) {

    private val context: Context = serviceContext
    private val handler = Handler(Looper.getMainLooper())
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var rootView: View? = null
    private var autoDismiss: Runnable? = null
    private var pendingDismiss: (() -> Unit)? = null
    private var currentType: CardType = CardType.ACTIVITY

    val isShowing: Boolean get() = rootView != null
    val showingType: CardType? get() = if (rootView != null) currentType else null

    /**
     * Shows a nudge card (breathing reminder).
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
     * Shows an activity card (action recommendation). Pass `contextLine` as null to render
     * the button on its own; a blank line still reserves its padded row in the card.
     * Returns true only after it was added to the window manager.
     */
    fun showActivity(
        contextLine: String?,
        actionLabel: String,
        onAction: () -> Unit,
        onDismiss: () -> Unit
    ): Boolean {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return showActivityNow(contextLine, actionLabel, onAction, onDismiss)
        }
        return runBlocking {
            withContext(Dispatchers.Main.immediate) {
                showActivityNow(contextLine, actionLabel, onAction, onDismiss)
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
        pendingDismiss = null
        removeView()
    }

    private fun showNudgeNow(
        message: String,
        onDismiss: () -> Unit
    ): Boolean {
        hideNow("replace")
        pendingDismiss = onDismiss
        currentType = CardType.NUDGE

        val view = buildNudgeView(message, onDismiss)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM
            y = dp(96)
        }

        return try {
            windowManager.addView(view, params)
            rootView = view
            val runnable = Runnable {
                autoDismiss = null
                val dismiss = pendingDismiss
                pendingDismiss = null
                hideNow("auto-dismiss")
                dismiss?.invoke()
            }
            autoDismiss = runnable
            handler.postDelayed(runnable, NUDGE_AUTO_DISMISS_MS)
            DebugLog.i(TAG, "NUDGE_CARD_SHOWN")
            true
        } catch (t: Throwable) {
            rootView = null
            pendingDismiss = null
            DebugLog.e(TAG, "NUDGE_CARD_HIDDEN reason=add-failed", t)
            false
        }
    }

    private fun showActivityNow(
        contextLine: String?,
        actionLabel: String,
        onAction: () -> Unit,
        onDismiss: () -> Unit
    ): Boolean {
        hideNow("replace")
        pendingDismiss = onDismiss
        currentType = CardType.ACTIVITY

        val view = buildActivityView(contextLine, actionLabel, onAction, onDismiss)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM
            y = dp(96)
        }

        return try {
            windowManager.addView(view, params)
            rootView = view
            val runnable = Runnable {
                autoDismiss = null
                val dismiss = pendingDismiss
                pendingDismiss = null
                hideNow("auto-dismiss")
                dismiss?.invoke()
            }
            autoDismiss = runnable
            handler.postDelayed(runnable, ACTIVITY_AUTO_DISMISS_MS)
            DebugLog.i(TAG, "ACTIVITY_CARD_SHOWN")
            true
        } catch (t: Throwable) {
            rootView = null
            pendingDismiss = null
            DebugLog.e(TAG, "ACTIVITY_CARD_HIDDEN reason=add-failed", t)
            false
        }
    }

    private fun hideNow(reason: String) {
        autoDismiss?.let { handler.removeCallbacks(it) }
        autoDismiss = null
        pendingDismiss = null
        if (removeView()) {
            DebugLog.i(TAG, "CARD_HIDDEN type=${currentType.name} reason=$reason")
        }
    }

    private fun removeView(): Boolean {
        val view = rootView ?: return false
        rootView = null
        try {
            windowManager.removeView(view)
        } catch (_: Throwable) {
            // Already detached by the system.
        }
        return true
    }

    /** Nudge card: "Stop. Wait 5 seconds. Breathe." with only dismiss button. */
    private fun buildNudgeView(
        message: String,
        onDismiss: () -> Unit
    ): View {
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(16), dp(20), dp(12))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor(withAlpha(COLOR_NUDGE_BG, 0.98f))
                setStroke(dp(2f).coerceAtLeast(1), COLOR_NUDGE_BORDER)
            }
            elevation = dp(10).toFloat()
            contentDescription = "MindScroll nudge"
        }

        // Main message
        val messageView = TextView(context).apply {
            text = message
            setTextColor(COLOR_NUDGE_TEXT)
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setLineSpacing(dp(4).toFloat(), 1.0f)
        }
        column.addView(messageView)

        // Subtle hint
        val hintView = TextView(context).apply {
            text = "Tap to dismiss"
            setTextColor(withAlpha(COLOR_NUDGE_TEXT, 0.6f))
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(4))
        }
        column.addView(hintView)

        // Dismiss button (tapping anywhere dismisses, but keep button for accessibility)
        val dismissView = TextView(context).apply {
            text = "Dismiss"
            setTextColor(COLOR_NUDGE_TEXT)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(10), dp(20), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1.5f).coerceAtLeast(1), COLOR_NUDGE_BORDER)
            }
            isClickable = true
            contentDescription = "Dismiss nudge"
            setOnClickListener {
                hideNow("dismiss")
                onDismiss()
            }
        }
        val dismissParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(12) }
        column.addView(dismissView, dismissParams)

        // Also make the whole card dismissible
        column.setOnClickListener {
            hideNow("tap-dismiss")
            onDismiss()
        }
        column.isClickable = true

        return column
    }

    /** Activity card: context line + action button + dismiss. */
    private fun buildActivityView(
        contextLine: String?,
        actionLabel: String,
        onAction: () -> Unit,
        onDismiss: () -> Unit
    ): View {
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(14), dp(18), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(withAlpha(COLOR_CREAM, 0.97f))
                setStroke(dp(1.5f).coerceAtLeast(1), COLOR_BORDER)
            }
            elevation = dp(8).toFloat()
            contentDescription = "MindScroll suggestion"
        }

        val contextView = TextView(context).apply {
            text = contextLine
            setTextColor(COLOR_MUTED)
            textSize = 12f
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        if (!contextLine.isNullOrBlank()) column.addView(contextView)

        val actionView = TextView(context).apply {
            text = actionLabel
            setTextColor(Color.WHITE)
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(11), dp(14), dp(11))
            background = GradientDrawable().apply {
                cornerRadius = dp(13).toFloat()
                setColor(COLOR_ACTION)
            }
            isClickable = true
            contentDescription = actionLabel
            setOnClickListener {
                hideNow("action-tap")
                onAction()
            }
        }
        val actionParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(10) }
        column.addView(actionView, actionParams)

        val dismissView = TextView(context).apply {
            text = "Not now"
            setTextColor(COLOR_MUTED)
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(8), dp(10), dp(4))
            isClickable = true
            contentDescription = "Dismiss suggestion"
            setOnClickListener {
                hideNow("dismiss")
                onDismiss()
            }
        }
        column.addView(dismissView)

        return column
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

    companion object {
        const val NUDGE_AUTO_DISMISS_MS = 8_000L      // 8 seconds for nudge
        const val ACTIVITY_AUTO_DISMISS_MS = 15_000L  // 15 seconds for activity
    }
}
