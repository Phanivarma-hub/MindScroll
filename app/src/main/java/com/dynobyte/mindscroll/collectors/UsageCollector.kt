package com.dynobyte.mindscroll.collectors

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.dynobyte.mindscroll.data.AppSession
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.SessionValidator
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.Counters
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.util.Permissions
import com.dynobyte.mindscroll.util.TimeFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

class UsageCollector(
    private val context: Context,
    private val repository: Repository
) {
    private data class UsageEvt(
        val packageName: String,
        val type: Int,
        val timestamp: Long
    )

    private data class SessionBuilder(
        val packageName: String,
        val startTime: Long
    )

    @Volatile
    private var currentSession: SessionBuilder? = null

    fun activeSessionSnapshot(): Pair<String, Long>? =
        currentSession?.let { it.packageName to it.startTime }

    suspend fun runLoop() {
        var lastQueryEnd = System.currentTimeMillis() - 10_000L
        var lastGranted: Boolean? = null

        while (currentCoroutineContext().isActive) {
            val granted = Permissions.usageAccessGranted(context)
            if (granted != lastGranted) {
                DebugLog.i("MS_C", "Usage access granted=$granted")
                lastGranted = granted
            }

            if (!granted) {
                closeCurrent(System.currentTimeMillis())
                delay(5_000)
                continue
            }

            try {
                lastQueryEnd = poll(lastQueryEnd)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                Counters.recordError()
                DebugLog.e("MS_C", "UsageStats poll failed", t)
            }
            delay(5_000)
        }
    }

    fun stop() {
        closeCurrent(System.currentTimeMillis())
    }

    private fun poll(lastQueryEnd: Long): Long {
        val end = maxOf(System.currentTimeMillis(), lastQueryEnd)
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val usageEvents = manager.queryEvents(lastQueryEnd, end) ?: return end
        val events = ArrayList<UsageEvt>()
        val event = UsageEvents.Event()
        while (usageEvents.hasNextEvent()) {
            usageEvents.getNextEvent(event)
            val packageName = event.packageName ?: continue
            if (packageName.isBlank() || event.timeStamp <= 0L || event.timeStamp > end + 60_000L) {
                continue
            }
            events.add(UsageEvt(packageName, event.eventType, event.timeStamp))
        }
        events.sortBy { it.timestamp }
        events.forEach { handleEvent(it) }
        if (events.isNotEmpty()) {
            DebugLog.v("MS_C", "Polled ${events.size} usage events")
        }
        return end
    }

    private fun handleEvent(event: UsageEvt) {
        if (event.packageName == context.packageName) return
        if (Permissions.isImePackage(context, event.packageName)) return

        ForegroundTracker.update(event.packageName, event.timestamp)

        val resumed = event.type == UsageEvents.Event.ACTIVITY_RESUMED ||
            event.type == UsageEvents.Event.MOVE_TO_FOREGROUND
        val paused = event.type == UsageEvents.Event.ACTIVITY_PAUSED ||
            event.type == UsageEvents.Event.MOVE_TO_BACKGROUND

        if (resumed) {
            val active = currentSession
            if (active != null && active.packageName != event.packageName) {
                closeCurrent(event.timestamp)
            }
            if (WatchedApps.isWatched(event.packageName) && currentSession == null) {
                currentSession = SessionBuilder(event.packageName, event.timestamp)
                DebugLog.v("MS_C", "SESSION start pkg=${event.packageName}")
            }
        } else if (paused) {
            if (currentSession?.packageName == event.packageName) {
                closeCurrent(event.timestamp)
            }
        }
    }

    private fun closeCurrent(endTime: Long) {
        val session = currentSession ?: return
        currentSession = null
        val candidate = AppSession(
            packageName = session.packageName,
            startTime = session.startTime,
            endTime = endTime,
            durationMs = endTime - session.startTime,
            isWatched = true
        )
        val duration = SessionValidator.validSessionDurationMs(candidate) ?: return
        val normalizedEnd = session.startTime + duration
        repository.insertSession(
            candidate.copy(endTime = normalizedEnd, durationMs = duration)
        )
        Counters.recordSession(session.packageName, normalizedEnd)
        DebugLog.d(
            "MS_C",
            "SESSION pkg=${session.packageName} start=${session.startTime} " +
                "end=$normalizedEnd duration=${duration}ms"
        )
    }

    companion object {
        fun todayForegroundTotals(context: Context): Map<String, Long> {
            if (!Permissions.usageAccessGranted(context)) return emptyMap()
            return try {
                val manager =
                    context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
                val start = TimeFormat.todayStart()
                val end = System.currentTimeMillis()
                val stats = manager.queryUsageStats(
                    UsageStatsManager.INTERVAL_DAILY,
                    start,
                    end
                ) ?: return emptyMap()
                stats.asSequence()
                    .filter { WatchedApps.isWatched(it.packageName) }
                    .associate { it.packageName to it.totalTimeInForeground }
            } catch (t: Throwable) {
                DebugLog.e("MS_C", "queryUsageStats failed", t)
                emptyMap()
            }
        }
    }
}
