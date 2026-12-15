package com.dynobyte.mindscroll.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import java.util.concurrent.atomic.AtomicLong

/**
 * Coordinates explicit widget update broadcasts only when one or more widgets are pinned.
 */
object WidgetUpdateDispatcher {
    private const val BACKGROUND_THROTTLE_MS = 45_000L
    private val lastBackgroundRefreshAt = AtomicLong(0L)

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext) ?: return
        dispatchForProvider(appContext, manager, ScreenTimeWidgetProvider::class.java)
        dispatchForProvider(appContext, manager, MssScoreWidgetProvider::class.java)
        dispatchForProvider(appContext, manager, ReelCounterWidgetProvider::class.java)
        dispatchForProvider(appContext, manager, DailyOverviewWidgetProvider::class.java)
    }

    fun notifyDataChangedThrottled(context: Context) {
        val now = SystemClock.elapsedRealtime()
        val prev = lastBackgroundRefreshAt.get()
        if (prev != 0L && now - prev < BACKGROUND_THROTTLE_MS) return
        if (lastBackgroundRefreshAt.compareAndSet(prev, now)) {
            refreshAll(context)
        }
    }

    private fun <T : AppWidgetProvider> dispatchForProvider(
        appContext: Context,
        manager: AppWidgetManager,
        providerClass: Class<T>
    ) {
        val component = ComponentName(appContext, providerClass)
        val ids = manager.getAppWidgetIds(component)
        if (ids.isEmpty()) return

        val intent = Intent(appContext, providerClass).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        }
        appContext.sendBroadcast(intent)
    }
}
