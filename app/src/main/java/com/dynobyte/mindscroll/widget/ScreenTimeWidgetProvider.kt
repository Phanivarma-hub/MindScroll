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
import com.dynobyte.mindscroll.data.buildTodayDashboardSnapshot
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.Permissions
import com.dynobyte.mindscroll.util.TimeFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 4x2 Screen Time Tracker home screen widget styled after the Stitch warm-cream reference.
 */
class ScreenTimeWidgetProvider : AppWidgetProvider() {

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
                DebugLog.e("MS_WIDGET", "Failed to update Screen Time widget", t)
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

    private suspend fun loadWidgetState(context: Context): ScreenTimeWidgetState {
        AppPrefs.init(context)
        WatchedApps.init(context)
        PackageLabels.init(context)

        val repository = Repository.get(context)
        UsageCollector.syncRecentEvents(context, repository)

        val dayStart = TimeFormat.todayStart()
        val sessions = repository.getSessionsSince(dayStart)
        val reels = repository.getReelsSince(dayStart)
        val osTotals = UsageCollector.todayForegroundTotals(context)
        val unlockCount = UsageCollector.todayUnlockCount(context)

        val snapshot = buildTodayDashboardSnapshot(
            dayStartEpochMs = dayStart,
            sessions = sessions,
            reels = reels,
            scrolls = emptyList(),
            osTotals = osTotals
        )

        return ScreenTimeWidgetLogic.buildState(
            effectiveTotalDurationMs = snapshot.effectiveTotalDurationMs,
            targetMinutes = AppPrefs.dailyUsageTargetMinutes.value,
            sessions = sessions,
            reelCount = snapshot.reelCount,
            unlockCount = unlockCount,
            consentGiven = AppPrefs.consentGiven.value,
            collectionEnabled = AppPrefs.collectionEnabled.value,
            usageAccessGranted = Permissions.usageAccessGranted(context),
            personality = AppPrefs.reminderPersonality.value,
            humorEnabled = AppPrefs.humorEnabled.value
        )
    }

    private fun buildRemoteViews(
        context: Context,
        state: ScreenTimeWidgetState
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_screen_time)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val tapPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_APP,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_screen_time_root, tapPendingIntent)

        views.setTextViewText(R.id.widget_target_label, state.targetLabel)
        views.setTextViewText(R.id.widget_status_pill, state.statusText)
        val (statusBgRes, statusTextColor) = when (state.statusTone) {
            WidgetStatusTone.CORAL ->
                R.drawable.widget_status_coral_pill_bg to Color.parseColor("#3F0211")
            WidgetStatusTone.LIME ->
                R.drawable.widget_status_lime_pill_bg to Color.parseColor("#191A17")
            WidgetStatusTone.AMBER ->
                R.drawable.widget_status_amber_pill_bg to Color.parseColor("#191A17")
            WidgetStatusTone.NEUTRAL ->
                R.drawable.widget_cream_pill_bg to Color.parseColor("#5A5C52")
        }
        views.setInt(R.id.widget_status_pill, "setBackgroundResource", statusBgRes)
        views.setTextColor(R.id.widget_status_pill, statusTextColor)

        views.setTextViewText(R.id.widget_primary_stat, state.primaryStatText)
        views.setTextViewText(R.id.widget_subtitle, state.subtitleText)
        views.setImageViewResource(R.id.widget_mindy_avatar, state.mindyExpression.drawableRes())
        views.setContentDescription(R.id.widget_mindy_avatar, state.mindyExpression.accessibleLabel())
        views.setTextViewText(R.id.widget_mindy_quote, state.mindyQuote)

        views.setContentDescription(R.id.widget_capsule_meter, state.meterDescription)
        CAPSULE_VIEW_IDS.forEachIndexed { index, viewId ->
            val tone = state.capsules.getOrElse(index) { CapsuleTone.EMPTY }
            val drawableRes = when (tone) {
                CapsuleTone.SAGE -> R.drawable.widget_capsule_sage
                CapsuleTone.LIME -> R.drawable.widget_capsule_lime
                CapsuleTone.CORAL -> R.drawable.widget_capsule_coral
                CapsuleTone.EMPTY -> R.drawable.widget_capsule_empty
            }
            views.setImageViewResource(viewId, drawableRes)
        }

        return views
    }

    companion object {
        private const val REQUEST_CODE_OPEN_APP = 4101
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val CAPSULE_VIEW_IDS = intArrayOf(
            R.id.widget_capsule_0,
            R.id.widget_capsule_1,
            R.id.widget_capsule_2,
            R.id.widget_capsule_3,
            R.id.widget_capsule_4,
            R.id.widget_capsule_5,
            R.id.widget_capsule_6,
            R.id.widget_capsule_7,
            R.id.widget_capsule_8,
            R.id.widget_capsule_9
        )
    }
}
