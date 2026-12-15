package com.dynobyte.mindscroll.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.RemoteViews
import com.dynobyte.mindscroll.MainActivity
import com.dynobyte.mindscroll.R
import com.dynobyte.mindscroll.collectors.UsageCollector
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.data.buildLateNightSummary
import com.dynobyte.mindscroll.data.buildTodayDashboardSnapshot
import com.dynobyte.mindscroll.data.lateNightWindow
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.intelligence.MindlessnessDetector
import com.dynobyte.mindscroll.intelligence.PersonalBaseline
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.Permissions
import com.dynobyte.mindscroll.util.TimeFormat
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 2x2 MindScroll Score (MSS) home screen widget styled after the Stitch reference.
 */
class MssScoreWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        scope.launch {
            try {
                val state = loadWidgetState(appContext)
                val views = buildRemoteViews(appContext, state)
                appWidgetIds.forEach { appWidgetId ->
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                DebugLog.e("MS_WIDGET", "Failed to update MSS Score widget", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        onUpdate(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    private suspend fun loadWidgetState(context: Context): MssWidgetState {
        AppPrefs.init(context)
        WatchedApps.init(context)
        PackageLabels.init(context)

        val repository = Repository.get(context)
        UsageCollector.syncRecentEvents(context, repository)

        val dayStart = TimeFormat.todayStart()
        val bedtimeMinutes = AppPrefs.bedtimeMinutes.value
        val wakeupMinutes = AppPrefs.wakeupMinutes.value
        val window = lateNightWindow(dayStart, bedtimeMinutes, wakeupMinutes)
        val querySince = minOf(dayStart, window.startMs)

        val sessionsSince = repository.getSessionsSince(querySince)
        val reelsSince = repository.getReelsSince(querySince)
        val todaySessions = sessionsSince.filter { it.startTime >= dayStart }
        val todayReels = reelsSince.filter { it.startEpoch >= dayStart }
        val todayScrolls = repository.getScrollsSince(dayStart)
        val osTotals = UsageCollector.todayForegroundTotals(context)

        val todaySnapshot = buildTodayDashboardSnapshot(
            dayStartEpochMs = dayStart,
            sessions = todaySessions,
            reels = todayReels,
            scrolls = todayScrolls,
            osTotals = osTotals
        )
        val lateNight = buildLateNightSummary(
            bedtimeMinutes = bedtimeMinutes,
            wakeupMinutes = wakeupMinutes,
            window = window,
            sessions = sessionsSince,
            reels = reelsSince
        )
        val baseline = AppPrefs.baselineSnapshotJson.value
            .takeIf { it.isNotBlank() }
            ?.let { raw -> runCatching { gson.fromJson(raw, PersonalBaseline::class.java) }.getOrNull() }
            ?: PersonalBaseline()

        val mss = MindlessnessDetector.evaluate(
            today = todaySnapshot,
            todaySessions = todaySessions,
            todayScrolls = todayScrolls,
            lateNight = lateNight,
            baseline = baseline
        )

        return MssWidgetLogic.buildState(
            mss = mss,
            lateNightDurationMs = lateNight.durationMs,
            consentGiven = AppPrefs.consentGiven.value,
            collectionEnabled = AppPrefs.collectionEnabled.value,
            usageAccessGranted = Permissions.usageAccessGranted(context)
        )
    }

    private fun buildRemoteViews(
        context: Context,
        state: MssWidgetState
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_mss_score)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val tapPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_APP,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_mss_root, tapPendingIntent)

        views.setTextViewText(R.id.widget_mss_band_pill, state.statusText)
        val (pillBgRes, pillTextColor) = when (state.statusTone) {
            MssStatusTone.LIME ->
                R.drawable.widget_status_lime_pill_bg to Color.parseColor("#191A17")
            MssStatusTone.AMBER ->
                R.drawable.widget_status_amber_pill_bg to Color.parseColor("#191A17")
            MssStatusTone.CORAL ->
                R.drawable.widget_status_coral_pill_bg to Color.parseColor("#3F0211")
            MssStatusTone.NEUTRAL ->
                R.drawable.widget_mss_label_pill_bg to Color.parseColor("#5A5C52")
        }
        views.setInt(R.id.widget_mss_band_pill, "setBackgroundResource", pillBgRes)
        views.setTextColor(R.id.widget_mss_band_pill, pillTextColor)

        views.setTextViewText(R.id.widget_mss_score, state.scoreText)
        views.setTextViewText(R.id.widget_mss_out_of, state.subLabelText)

        val ringBitmap = WidgetGraphicsRenderer.renderGaugeRingBitmap(
            sizePx = RING_BITMAP_PX,
            trackColorHex = "#FAF6E9",
            score = state.scoreProgress,
            tone = state.ringTone
        )
        views.setImageViewBitmap(R.id.widget_mss_ring, ringBitmap)
        views.setContentDescription(R.id.widget_mss_ring, state.ringDescription)

        views.setImageViewResource(R.id.widget_mss_mindy_avatar, state.mindyExpression.drawableRes())
        views.setContentDescription(
            R.id.widget_mss_mindy_avatar,
            state.mindyExpression.accessibleLabel()
        )
        views.setTextViewText(R.id.widget_mss_caption, state.captionText)

        return views
    }

    companion object {
        private const val REQUEST_CODE_OPEN_APP = 4102
        private const val RING_BITMAP_PX = 240
        private val gson = Gson()
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
