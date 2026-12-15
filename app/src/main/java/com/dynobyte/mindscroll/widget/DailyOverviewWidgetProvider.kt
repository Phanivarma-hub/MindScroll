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
import com.dynobyte.mindscroll.data.buildMultiDayTrendsSnapshot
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
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 4x4 Daily Overview home screen widget styled after the Stitch bento reference.
 */
class DailyOverviewWidgetProvider : AppWidgetProvider() {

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
                DebugLog.e("MS_WIDGET", "Failed to update Daily Overview widget", t)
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

    private suspend fun loadWidgetState(context: Context): DailyOverviewWidgetState {
        AppPrefs.init(context)
        WatchedApps.init(context)
        PackageLabels.init(context)

        val repository = Repository.get(context)
        UsageCollector.syncRecentEvents(context, repository)

        val zone = ZoneId.systemDefault()
        val dayStart = TimeFormat.todayStart()
        val since7Days = Instant.ofEpochMilli(dayStart)
            .atZone(zone)
            .toLocalDate()
            .minusDays(6)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()

        val bedtimeMinutes = AppPrefs.bedtimeMinutes.value
        val wakeupMinutes = AppPrefs.wakeupMinutes.value
        val window = lateNightWindow(dayStart, bedtimeMinutes, wakeupMinutes)
        val rawQuerySince = minOf(since7Days, window.startMs)

        val summaries = repository.getDailySummariesSince(since7Days)
        val sessions = repository.getSessionsSince(rawQuerySince)
        val reels = repository.getReelsSince(rawQuerySince)
        val todaySessions = sessions.filter { it.startTime >= dayStart }
        val todayReels = reels.filter { it.startEpoch >= dayStart }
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
            sessions = sessions,
            reels = reels
        )
        val multiDayTrends = buildMultiDayTrendsSnapshot(
            todayStartMs = dayStart,
            summaries = summaries,
            rawSessions = sessions,
            rawReels = reels,
            todaySnapshot = todaySnapshot,
            zoneId = zone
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

        return DailyOverviewWidgetLogic.buildState(
            today = todaySnapshot,
            multiDayTrends = multiDayTrends,
            mss = mss,
            lateNightDurationMs = lateNight.durationMs,
            targetMinutes = AppPrefs.dailyUsageTargetMinutes.value,
            consentGiven = AppPrefs.consentGiven.value,
            collectionEnabled = AppPrefs.collectionEnabled.value,
            usageAccessGranted = Permissions.usageAccessGranted(context),
            personality = AppPrefs.reminderPersonality.value,
            humorEnabled = AppPrefs.humorEnabled.value,
            zoneId = zone
        )
    }

    private fun buildRemoteViews(
        context: Context,
        state: DailyOverviewWidgetState
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_daily_overview)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val tapPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_APP,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_overview_root, tapPendingIntent)

        // Hero banner
        views.setTextViewText(R.id.widget_overview_eyebrow, state.eyebrowText)
        views.setTextViewText(R.id.widget_overview_hero_headline, state.heroHeadline)
        views.setTextViewText(R.id.widget_overview_hero_subline, state.heroSubline)
        views.setImageViewResource(R.id.widget_overview_mindy_avatar, state.mindyExpression.drawableRes())
        views.setContentDescription(
            R.id.widget_overview_mindy_avatar,
            state.mindyExpression.accessibleLabel()
        )

        // Screen time card
        views.setTextViewText(R.id.widget_overview_screentime_status, state.screenTimeStatusText)
        val (stPillBg, stPillTextColor) = when (state.screenTimeStatusTone) {
            WidgetStatusTone.CORAL ->
                R.drawable.widget_status_coral_pill_bg to Color.parseColor("#3F0211")
            WidgetStatusTone.LIME ->
                R.drawable.widget_capsule_sage to Color.parseColor("#191A17")
            WidgetStatusTone.AMBER ->
                R.drawable.widget_status_amber_pill_bg to Color.parseColor("#191A17")
            WidgetStatusTone.NEUTRAL ->
                R.drawable.widget_mss_label_pill_bg to Color.parseColor("#5A5C52")
        }
        views.setInt(R.id.widget_overview_screentime_status, "setBackgroundResource", stPillBg)
        views.setTextColor(R.id.widget_overview_screentime_status, stPillTextColor)

        views.setTextViewText(R.id.widget_overview_screentime_value, state.screenTimeValueText)
        views.setTextViewText(R.id.widget_overview_screentime_goal, state.screenTimeGoalText)
        val progressBitmap = WidgetGraphicsRenderer.renderGoalProgressBitmap(
            progressPct = state.screenTimeProgressPct,
            overCap = state.screenTimeOverCap
        )
        views.setImageViewBitmap(R.id.widget_overview_screentime_bar, progressBitmap)

        // MSS card
        val mss = state.mssState
        views.setTextViewText(R.id.widget_overview_mss_band, mss.statusText)
        val (mssPillBg, mssPillTextColor) = when (mss.statusTone) {
            MssStatusTone.LIME ->
                R.drawable.widget_status_lime_pill_bg to Color.parseColor("#191A17")
            MssStatusTone.AMBER ->
                R.drawable.widget_status_amber_pill_bg to Color.parseColor("#191A17")
            MssStatusTone.CORAL ->
                R.drawable.widget_status_coral_pill_bg to Color.parseColor("#3F0211")
            MssStatusTone.NEUTRAL ->
                R.drawable.widget_mss_label_pill_bg to Color.parseColor("#5A5C52")
        }
        views.setInt(R.id.widget_overview_mss_band, "setBackgroundResource", mssPillBg)
        views.setTextColor(R.id.widget_overview_mss_band, mssPillTextColor)
        views.setTextViewText(R.id.widget_overview_mss_score, mss.scoreText)
        views.setTextViewText(R.id.widget_overview_mss_caption, mss.captionText)

        val ringBitmap = WidgetGraphicsRenderer.renderGaugeRingBitmap(
            sizePx = RING_BITMAP_PX,
            trackColorHex = "#FFFDF6",
            score = mss.scoreProgress,
            tone = mss.ringTone
        )
        views.setImageViewBitmap(R.id.widget_overview_mss_ring, ringBitmap)
        views.setContentDescription(R.id.widget_overview_mss_ring, mss.ringDescription)

        // Most-used app card
        views.setTextViewText(R.id.widget_overview_top_app_name, state.topAppName)
        views.setTextViewText(R.id.widget_overview_top_app_duration, state.topAppDurationText)
        views.setTextViewText(R.id.widget_overview_top_app_share, state.topAppShareText)

        // 7-day arch chart
        val chartBitmap = WidgetGraphicsRenderer.renderSevenDayArchChartBitmap(state.sevenDayBars)
        views.setImageViewBitmap(R.id.widget_overview_chart_bars, chartBitmap)
        views.setContentDescription(R.id.widget_overview_chart_bars, state.chartDescription)

        DAY_LABEL_IDS.forEachIndexed { idx, viewId ->
            val day = state.sevenDayBars.getOrNull(idx)
            if (day != null) {
                views.setTextViewText(viewId, day.dayLetter)
                val color = if (day.isToday || day.tone == OverviewBarTone.CORAL) {
                    Color.parseColor("#191A17")
                } else {
                    Color.parseColor("#5A5C52")
                }
                views.setTextColor(viewId, color)
            }
        }

        return views
    }

    companion object {
        private const val REQUEST_CODE_OPEN_APP = 4104
        private const val RING_BITMAP_PX = 160
        private val gson = Gson()
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val DAY_LABEL_IDS = intArrayOf(
            R.id.widget_overview_day_0,
            R.id.widget_overview_day_1,
            R.id.widget_overview_day_2,
            R.id.widget_overview_day_3,
            R.id.widget_overview_day_4,
            R.id.widget_overview_day_5,
            R.id.widget_overview_day_6
        )
    }
}
