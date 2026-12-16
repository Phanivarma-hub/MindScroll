package com.dynobyte.mindscroll.collectors

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import com.dynobyte.mindscroll.data.AppSession
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.SessionValidator
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.Counters
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.Permissions
import com.dynobyte.mindscroll.util.TimeFormat

/**
 * On-demand UsageStats session collector.
 * Queries system-buffered UsageEvents on watched-app transitions and UI resume
 * instead of polling continuously in a background loop.
 */
object UsageCollector {
    private const val MAX_LOOKBACK_MS = 24L * 60L * 60L * 1000L
    private const val INITIAL_LOOKBACK_MS = 10_000L

    private data class UsageEvt(
        val packageName: String,
        val type: Int,
        val timestamp: Long
    )

    private data class SessionBuilder(
        val packageName: String,
        val startTime: Long
    )

    private val syncLock = Any()

    @Volatile
    private var currentSession: SessionBuilder? = null

    @Volatile
    private var inMemoryCursor: Long = 0L

    fun syncRecentEvents(context: Context, repository: Repository) {
        val appContext = context.applicationContext
        synchronized(syncLock) {
            if (!AppPrefs.consentGiven.value || !AppPrefs.collectionEnabled.value) {
                closeActiveLocked(System.currentTimeMillis(), repository)
                return
            }
            if (!Permissions.usageAccessGranted(appContext)) {
                closeActiveLocked(System.currentTimeMillis(), repository)
                return
            }

            val now = System.currentTimeMillis()
            val persisted = AppPrefs.lastUsageSyncMs()
            val baseCursor = if (inMemoryCursor > 0L) inMemoryCursor else persisted
            val start = if (baseCursor > 0L) {
                baseCursor.coerceIn(now - MAX_LOOKBACK_MS, now)
            } else {
                now - INITIAL_LOOKBACK_MS
            }
            if (now <= start) return

            try {
                val manager =
                    appContext.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
                val usageEvents = manager.queryEvents(start, now) ?: return
                val events = ArrayList<UsageEvt>()
                val event = UsageEvents.Event()
                while (usageEvents.hasNextEvent()) {
                    usageEvents.getNextEvent(event)
                    val packageName = event.packageName ?: continue
                    if (packageName.isBlank() || event.timeStamp <= 0L || event.timeStamp > now + 60_000L) {
                        continue
                    }
                    events.add(UsageEvt(packageName, event.eventType, event.timeStamp))
                }
                events.sortBy { it.timestamp }
                events.forEach { handleEventLocked(appContext, it, repository) }

                inMemoryCursor = now
                // Keep persisted cursor at any open session's start so a process kill does not lose its close event.
                AppPrefs.setLastUsageSyncMs(currentSession?.startTime ?: now)
            } catch (t: Throwable) {
                Counters.recordError()
                DebugLog.e("MS_C", "UsageStats sync failed", t)
            }
        }
    }

    fun stop(repository: Repository) {
        synchronized(syncLock) {
            closeActiveLocked(System.currentTimeMillis(), repository)
            inMemoryCursor = 0L
            AppPrefs.setLastUsageSyncMs(0L)
        }
    }

    private fun handleEventLocked(
        context: Context,
        event: UsageEvt,
        repository: Repository
    ) {
        if (event.packageName == context.packageName) return
        if (Permissions.isImePackage(context, event.packageName)) return

        val resumed = event.type == UsageEvents.Event.ACTIVITY_RESUMED ||
            event.type == UsageEvents.Event.MOVE_TO_FOREGROUND
        val paused = event.type == UsageEvents.Event.ACTIVITY_PAUSED ||
            event.type == UsageEvents.Event.MOVE_TO_BACKGROUND

        if (resumed) {
            val active = currentSession
            if (active != null && active.packageName != event.packageName) {
                closeActiveLocked(event.timestamp, repository)
            }
            if (WatchedApps.isWatched(event.packageName) && currentSession == null) {
                currentSession = SessionBuilder(event.packageName, event.timestamp)
                DebugLog.v("MS_C", "SESSION start pkg=${event.packageName}")
            }
        } else if (paused) {
            if (currentSession?.packageName == event.packageName) {
                closeActiveLocked(event.timestamp, repository)
            }
        }
    }

    private fun closeActiveLocked(endTime: Long, repository: Repository) {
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

    /** Returns elapsed milliseconds for any currently open watched-app session within today. */
    fun activeSessionTotals(
        dayStartMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Map<String, Long> {
        synchronized(syncLock) {
            val active = currentSession ?: return emptyMap()
            if (!AppPrefs.consentGiven.value || !AppPrefs.collectionEnabled.value) {
                return emptyMap()
            }
            val effectiveStart = active.startTime.coerceAtLeast(dayStartMs)
            val elapsed = (nowMs - effectiveStart).coerceAtLeast(0L)
            if (elapsed <= 0L) return emptyMap()
            return mapOf(active.packageName to elapsed)
        }
    }

    /**
     * Counts today's device unlocks via UsageEvents.Event.KEYGUARD_HIDDEN on API 28+.
     * Returns null when usage access is unavailable or running below Android 9.
     */
    fun todayUnlockCount(context: Context): Int? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        if (!Permissions.usageAccessGranted(context)) return null
        return try {
            val manager =
                context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val start = TimeFormat.todayStart()
            val end = System.currentTimeMillis()
            if (end <= start) return 0
            val usageEvents = manager.queryEvents(start, end) ?: return null
            val event = UsageEvents.Event()
            var count = 0
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.KEYGUARD_HIDDEN &&
                    event.timeStamp in start..end
                ) {
                    count++
                }
            }
            count
        } catch (t: Throwable) {
            DebugLog.e("MS_C", "todayUnlockCount failed", t)
            null
        }
    }
}
