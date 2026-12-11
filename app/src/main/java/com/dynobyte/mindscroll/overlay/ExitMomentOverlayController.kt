package com.dynobyte.mindscroll.overlay

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.dynobyte.mindscroll.MainActivity
import com.dynobyte.mindscroll.R
import com.dynobyte.mindscroll.data.ExitMomentItem
import com.dynobyte.mindscroll.data.ExitMomentMood
import com.dynobyte.mindscroll.data.ExitMomentSelector
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.PackageLabels
import kotlin.math.min
import kotlin.math.roundToInt

private const val EXIT_OVERLAY_TAG = "MS_EXIT"
private const val LAUNCHER_DEBOUNCE_MS = 2_500L
private const val SELF_CLOSE_WINDOW_MS = 4_500L

private val OverlayLanguageLabels = mapOf(
    "English" to "English ⌄",
    "English + Hinglish" to "Hinglish ⌄",
    "Telugu" to "తెలుగు ⌄",
    "Hindi" to "हिंदी ⌄",
    "Tamil" to "தமிழ் ⌄"
)

/**
 * Shared floating Home-Screen Exit Moment roast popup manager.
 * Can be displayed via `TYPE_ACCESSIBILITY_OVERLAY` (when triggered by [ScrollWatcherService])
 * or `TYPE_APPLICATION_OVERLAY` (fallback when [Settings.canDrawOverlays] is granted).
 * Uses a centered WRAP_CONTENT dialog-style overlay so OEMs do not suppress fullscreen touches.
 */
object ExitMomentOverlayHost {

    private val handler = Handler(Looper.getMainLooper())
    private var attachedManager: WindowManager? = null
    private var rootView: View? = null

    @Volatile
    private var lastShownElapsedMs = 0L

    @Volatile
    private var lastWatchedCooldownElapsedMs = 0L

    @Volatile
    private var lastMindScrollClosedElapsedMs = 0L

    @Volatile
    private var currentItem: ExitMomentItem? = null

    fun noteMindScrollClosed() {
        lastMindScrollClosedElapsedMs = SystemClock.elapsedRealtime()
        DebugLog.d(EXIT_OVERLAY_TAG, "MainActivity closed/stopped signal recorded")
    }

    fun clearMindScrollClosed() {
        lastMindScrollClosedElapsedMs = 0L
    }

    fun wasMindScrollClosedRecently(): Boolean {
        val t = lastMindScrollClosedElapsedMs
        return t > 0L && (SystemClock.elapsedRealtime() - t) <= SELF_CLOSE_WINDOW_MS
    }

    fun maybeShowFromService(
        context: Context,
        exitedPackage: String,
        useAccessibilityWindow: Boolean
    ) {
        val windowType = if (
            !useAccessibilityWindow ||
            (AppPrefs.overlayUseSystemWindow.value && Settings.canDrawOverlays(context))
        ) {
            if (!Settings.canDrawOverlays(context) && !useAccessibilityWindow) {
                DebugLog.w(EXIT_OVERLAY_TAG, "Skipping popup: neither accessibility nor overlay active")
                return
            }
            if (Settings.canDrawOverlays(context)) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            }
        } else {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        }

        maybeShow(
            context = context,
            exitedPackage = exitedPackage,
            windowType = windowType
        )
    }

    fun maybeShowOverlayFallback(context: Context) {
        if (!Settings.canDrawOverlays(context)) return
        maybeShow(
            context = context.applicationContext,
            exitedPackage = context.packageName,
            windowType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        )
    }

    private fun maybeShow(
        context: Context,
        exitedPackage: String,
        windowType: Int
    ) {
        if (!AppPrefs.consentGiven.value || !AppPrefs.exitMomentsEnabled.value) {
            DebugLog.d(
                EXIT_OVERLAY_TAG,
                "Exit popup skipped: consent=${AppPrefs.consentGiven.value} enabled=${AppPrefs.exitMomentsEnabled.value}"
            )
            return
        }
        val isSelfExit = exitedPackage == context.packageName
        if (!isSelfExit && !AppPrefs.collectionEnabled.value) {
            return
        }
        if (AppPrefs.exitMomentsMutedUntilMs.value > System.currentTimeMillis()) {
            DebugLog.d(EXIT_OVERLAY_TAG, "Exit popup skipped: muted")
            return
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        if (nowElapsed - lastShownElapsedMs < LAUNCHER_DEBOUNCE_MS) {
            return
        }

        val frequency = AppPrefs.exitMomentFrequency.value
        if (!isSelfExit) {
            val minCooldownMs = when (frequency) {
                "Every break" -> 0L
                "Occasional" -> 10L * 60_000L
                else -> 3L * 60_000L
            }
            if (minCooldownMs > 0L && nowElapsed - lastWatchedCooldownElapsedMs < minCooldownMs) {
                return
            }
            lastWatchedCooldownElapsedMs = nowElapsed
        }

        lastShownElapsedMs = nowElapsed
        lastMindScrollClosedElapsedMs = 0L

        handler.post {
            showWindow(context, exitedPackage, windowType)
        }
    }

    fun detach() {
        handler.removeCallbacksAndMessages(null)
        dismissOverlay("host-detach")
    }

    private fun showWindow(
        context: Context,
        exitedPackage: String,
        windowType: Int
    ) {
        if (rootView != null) return

        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        val picked = ExitMomentSelector.pickNext(
            preferredLanguage = AppPrefs.preferredLanguage.value,
            personality = AppPrefs.reminderPersonality.value,
            humorEnabled = AppPrefs.humorEnabled.value,
            alternatives = AppPrefs.alternativeActivities.value,
            excludeId = currentItem?.id
        )
        currentItem = picked

        val overlayView = buildPopupView(context, picked, exitedPackage)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        try {
            wm.addView(overlayView, params)
            attachedManager = wm
            rootView = overlayView
            DebugLog.i(
                EXIT_OVERLAY_TAG,
                "EXIT_POPUP_SHOWN type=$windowType from=$exitedPackage lang=${picked.language}"
            )
        } catch (t: Throwable) {
            attachedManager = null
            rootView = null
            DebugLog.e(EXIT_OVERLAY_TAG, "EXIT_POPUP_FAILED type=$windowType", t)
        }
    }

    private fun dismissOverlay(reason: String) {
        val view = rootView ?: return
        val wm = attachedManager
        rootView = null
        attachedManager = null
        try {
            wm?.removeView(view)
            DebugLog.i(EXIT_OVERLAY_TAG, "EXIT_POPUP_DISMISSED reason=$reason")
        } catch (_: Throwable) {
            // View already detached.
        }
    }

    private fun buildPopupView(
        context: Context,
        initialItem: ExitMomentItem,
        exitedPackage: String
    ): View {
        val dm = context.resources.displayMetrics
        val density = dm.density
        fun dp(value: Int): Int = (value * density).roundToInt()

        val cardWidthPx = min(dm.widthPixels - dp(40), dp(348))

        val wrapper = FrameLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(cardWidthPx, FrameLayout.LayoutParams.WRAP_CONTENT)
            clipChildren = false
            clipToPadding = false
        }

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(28), dp(18), dp(18))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(28).toFloat()
                setColor(0xFF141513.toInt())
                setStroke(dp(1) + (density * 0.5f).roundToInt(), 0xFF36372F.toInt())
            }
            elevation = dp(18).toFloat()
        }
        val cardLp = FrameLayout.LayoutParams(
            cardWidthPx,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(18)
        }

        // Inner dark meme/mascot frame
        val stageFrame = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(172)
            ).apply {
                bottomMargin = dp(14)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor(0xFF1D1E1A.toInt())
                setStroke(dp(1), 0xFF282923.toInt())
            }
        }

        val mascotView = ImageView(context).apply {
            setImageResource(drawableForMood(initialItem.mood))
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = FrameLayout.LayoutParams(dp(132), dp(132)).apply {
                gravity = Gravity.CENTER
            }
        }
        stageFrame.addView(mascotView)

        val closeX = TextView(context).apply {
            text = "✕"
            setTextColor(0xFFA4A398.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF24251F.toInt())
                setStroke(dp(1), 0xFF36372F.toInt())
            }
            layoutParams = FrameLayout.LayoutParams(dp(30), dp(30)).apply {
                gravity = Gravity.TOP or Gravity.END
                setMargins(0, dp(10), dp(10), 0)
            }
            setOnClickListener { dismissOverlay("close-button") }
        }
        stageFrame.addView(closeX)

        val sourceLabel = if (exitedPackage == context.packageName) {
            "NO MERCY · MINDSCROLL"
        } else {
            "LEFT ${PackageLabels.label(exitedPackage).uppercase()}"
        }
        val cornerTag = TextView(context).apply {
            text = sourceLabel
            setTextColor(0xFFF3F0E7.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            typeface = Typeface.MONOSPACE
            setPadding(dp(8), dp(3), dp(8), dp(3))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(6).toFloat()
                setColor(0xBB10110F.toInt())
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                setMargins(0, 0, dp(10), dp(10))
            }
        }
        stageFrame.addView(cornerTag)
        card.addView(stageFrame)

        // Centered brutal roast headline
        val headlineView = TextView(context).apply {
            text = initialItem.headline
            setTextColor(0xFFF3F0E7.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        }
        card.addView(headlineView)

        val bodyView = TextView(context).apply {
            text = initialItem.body
            setTextColor(0xFFA4A398.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }
        }
        card.addView(bodyView)

        // Language selector pill inside the popup
        val langPill = TextView(context).apply {
            text = OverlayLanguageLabels[initialItem.language] ?: "${initialItem.language} ⌄"
            setTextColor(0xFFD6D3C9.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setPadding(dp(16), dp(7), dp(16), dp(7))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(18).toFloat()
                setColor(0xFF24251F.toInt())
                setStroke(dp(1), 0xFF36372F.toInt())
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(16)
            }
        }
        card.addView(langPill)

        fun applyItem(item: ExitMomentItem) {
            currentItem = item
            mascotView.setImageResource(drawableForMood(item.mood))
            headlineView.text = item.headline
            bodyView.text = item.body
            langPill.text = OverlayLanguageLabels[item.language] ?: "${item.language} ⌄"
        }

        langPill.setOnClickListener {
            val langs = ExitMomentSelector.supportedLanguages
            val cur = AppPrefs.preferredLanguage.value
            val next = langs[(langs.indexOf(cur) + 1) % langs.size]
            AppPrefs.setPreferredLanguage(next)
            val refreshed = ExitMomentSelector.pickNext(
                preferredLanguage = next,
                personality = AppPrefs.reminderPersonality.value,
                humorEnabled = AppPrefs.humorEnabled.value,
                alternatives = AppPrefs.alternativeActivities.value,
                excludeId = currentItem?.id
            )
            applyItem(refreshed)
        }

        val alt = AppPrefs.alternativeActivities.value.firstOrNull()
        val primaryCta = TextView(context).apply {
            text = alt?.let { "Touch grass · $it" } ?: "Okay, I'm logging off"
            setTextColor(0xFF2B1700.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xFFF6C687.toInt(), 0xFFF2B56B.toInt())
            ).apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(25).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(50)
            ).apply {
                bottomMargin = dp(10)
            }
            setOnClickListener {
                AppPrefs.incrementExitMomentsDismissed()
                dismissOverlay("accept-dismiss")
            }
        }
        card.addView(primaryCta)

        val secondaryRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val nextRoastBtn = TextView(context).apply {
            text = "Roast me again"
            setTextColor(0xFFA4A398.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setOnClickListener {
                val next = ExitMomentSelector.pickNext(
                    preferredLanguage = AppPrefs.preferredLanguage.value,
                    personality = AppPrefs.reminderPersonality.value,
                    humorEnabled = AppPrefs.humorEnabled.value,
                    alternatives = AppPrefs.alternativeActivities.value,
                    excludeId = currentItem?.id
                )
                applyItem(next)
            }
        }
        val openAppBtn = TextView(context).apply {
            text = "Back to MindScroll"
            setTextColor(0xFFF2B56B.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setOnClickListener {
                dismissOverlay("open-mindscroll")
                val intent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                try {
                    context.startActivity(intent)
                } catch (_: Throwable) {
                    // Ignore if blocked.
                }
            }
        }
        secondaryRow.addView(nextRoastBtn)
        secondaryRow.addView(openAppBtn)
        card.addView(secondaryRow)

        wrapper.addView(card, cardLp)

        // Overlapping top mascot + counter pill
        val topBadge = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(5), dp(14), dp(5))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(20).toFloat()
                setColor(0xFF471A21.toInt())
                setStroke(dp(1), 0xFFF28F9B.toInt())
            }
            elevation = dp(20).toFloat()
        }
        val badgeIcon = ImageView(context).apply {
            setImageResource(R.drawable.mascot_overexcited)
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply {
                rightMargin = dp(8)
            }
        }
        val badgeCount = TextView(context).apply {
            text = (AppPrefs.exitMomentsDismissedCount.value + 1).toString()
            setTextColor(0xFFFF897D.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        topBadge.addView(badgeIcon)
        topBadge.addView(badgeCount)

        val badgeLp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        }
        wrapper.addView(topBadge, badgeLp)

        wrapper.scaleX = 0.90f
        wrapper.scaleY = 0.90f
        wrapper.alpha = 0f
        wrapper.animate()
            .scaleX(1f)
            .scaleY(1f)
            .alpha(1f)
            .setDuration(260L)
            .setInterpolator(OvershootInterpolator(1.1f))
            .start()

        return wrapper
    }

    private fun drawableForMood(mood: ExitMomentMood): Int = when (mood) {
        ExitMomentMood.ROAST, ExitMomentMood.EXCITED -> R.drawable.mascot_overexcited
        ExitMomentMood.HAPPY, ExitMomentMood.PROUD -> R.drawable.mascot_excited
        ExitMomentMood.CURIOUS, ExitMomentMood.SLEEPY -> R.drawable.mascot_normal
        ExitMomentMood.UNIMPRESSED -> R.drawable.mascot_sad
        ExitMomentMood.DISAPPOINTED -> R.drawable.mascot_depressed
    }
}
