package com.dynobyte.mindscroll.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.dynobyte.mindscroll.MainActivity
import com.dynobyte.mindscroll.R
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.WatchedApps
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
 * 4x2 Reel Counter home screen widget styled after the Stitch sage-green reference.
 */
class ReelCounterWidgetProvider : AppWidgetProvider() {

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
                DebugLog.e("MS_WIDGET", "Failed to update Reel Counter widget", t)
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

    private suspend fun loadWidgetState(context: Context): ReelCounterWidgetState {
        AppPrefs.init(context)
        WatchedApps.init(context)
        PackageLabels.init(context)

        val repository = Repository.get(context)
        val todayReels = repository.getReelsSince(TimeFormat.todayStart())

        return ReelCounterWidgetLogic.buildState(
            todayReels = todayReels,
            consentGiven = AppPrefs.consentGiven.value,
            collectionEnabled = AppPrefs.collectionEnabled.value,
            accessibilityEnabled = Permissions.accessibilityEnabled(context),
            personality = AppPrefs.reminderPersonality.value,
            humorEnabled = AppPrefs.humorEnabled.value
        )
    }

    private fun buildRemoteViews(
        context: Context,
        state: ReelCounterWidgetState
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_reel_counter)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val tapPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_APP,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_reel_root, tapPendingIntent)

        views.setTextViewText(R.id.widget_reel_loop_pill, state.loopLabel)
        views.setTextViewText(R.id.widget_reel_count, state.countText)
        views.setTextViewText(R.id.widget_reel_clips_label, state.clipsLabel)
        views.setTextViewText(R.id.widget_reel_subtitle, state.subtitleText)
        views.setTextViewText(R.id.widget_reel_cap_label, state.capLabel)
        views.setTextViewText(R.id.widget_reel_mindy_quote, state.mindyQuote)

        views.setImageViewResource(R.id.widget_reel_mindy_avatar, state.mindyExpression.drawableRes())
        views.setContentDescription(
            R.id.widget_reel_mindy_avatar,
            state.mindyExpression.accessibleLabel()
        )

        views.setContentDescription(R.id.widget_reel_dots_row, state.dotsDescription)
        DOT_VIEW_IDS.forEachIndexed { index, viewId ->
            val tone = state.dots.getOrElse(index) { ReelDotTone.LIME }
            val drawableRes = when (tone) {
                ReelDotTone.DARK -> R.drawable.widget_reel_dot_dark
                ReelDotTone.CREAM -> R.drawable.widget_reel_dot_cream
                ReelDotTone.LIME -> R.drawable.widget_reel_dot_lime
            }
            views.setImageViewResource(viewId, drawableRes)
        }

        return views
    }

    companion object {
        private const val REQUEST_CODE_OPEN_APP = 4103
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        private val DOT_VIEW_IDS = intArrayOf(
            R.id.widget_reel_dot_0,
            R.id.widget_reel_dot_1,
            R.id.widget_reel_dot_2,
            R.id.widget_reel_dot_3,
            R.id.widget_reel_dot_4
        )
    }
}
