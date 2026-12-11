package com.dynobyte.mindscroll.interventions

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.dynobyte.mindscroll.MainActivity
import com.dynobyte.mindscroll.R
import com.dynobyte.mindscroll.data.NudgeEvent
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.reels.ReelTracker
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.NotificationChannels
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.Permissions
import com.dynobyte.mindscroll.util.TimeFormat
import java.time.LocalTime
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException

/**
 * Evaluates live session/reel triggers under rate limits & quiet hours, persists nudge history
 * to Room, and posts dismissible local notifications.
 */
class InterventionCoordinator(
    context: Context,
    private val repository: Repository = Repository.get(context.applicationContext)
) {
    private val appContext = context.applicationContext
    private val evaluating = AtomicBoolean(false)

    suspend fun evaluateIfNeeded(activeUsageSession: Pair<String, Long>?) {
        if (!evaluating.compareAndSet(false, true)) return
        try {
            val nowMs = System.currentTimeMillis()
            val config = InterventionPolicyConfig(
                interventionsEnabled = AppPrefs.interventionsEnabled.value,
                collectionEnabled = AppPrefs.collectionEnabled.value,
                thresholdMinutes = AppPrefs.nudgeThresholdMinutes.value,
                cooldownMinutes = AppPrefs.nudgeCooldownMinutes.value,
                quietHoursEnabled = AppPrefs.quietHoursEnabled.value,
                quietStartHour = AppPrefs.quietHoursStartHour.value,
                quietEndHour = AppPrefs.quietHoursEndHour.value,
                snoozedUntilMs = AppPrefs.nudgeSnoozedUntilMs.value,
                lastNudgeAtMs = AppPrefs.lastNudgeTriggeredAtMs.value,
                reminderFrequency = AppPrefs.reminderFrequency.value
            )
            val todayCount = repository.countNudgesSince(TimeFormat.todayStart())
            val localHour = LocalTime.now().hour
            if (!InterventionPolicy.canTrigger(config, nowMs, localHour, todayCount)) {
                return
            }

            val candidate = InterventionPolicy.evaluateTrigger(
                activeUsageSession = activeUsageSession,
                reelStats = ReelTracker.stats.value,
                thresholdMinutes = config.thresholdMinutes,
                nowMs = nowMs
            ) ?: return

            emitNudge(candidate = candidate, nowMs = nowMs)
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            DebugLog.e("MS_INT", "Intervention evaluation failed", t)
        } finally {
            evaluating.set(false)
        }
    }

    suspend fun triggerManualPreview(packageName: String) {
        val nowMs = System.currentTimeMillis()
        val candidate = NudgeTriggerCandidate(
            packageName = packageName,
            reason = NudgeReasons.MANUAL_PREVIEW,
            elapsedMs = AppPrefs.nudgeThresholdMinutes.value.coerceAtLeast(1) * 60_000L
        )
        emitNudge(candidate = candidate, nowMs = nowMs)
    }

    private suspend fun emitNudge(candidate: NudgeTriggerCandidate, nowMs: Long) {
        val displayName = PackageLabels.label(candidate.packageName)
        val copy = InterventionPolicy.buildCopy(
            appDisplayName = displayName,
            candidate = candidate,
            personality = AppPrefs.reminderPersonality.value,
            humorEnabled = AppPrefs.humorEnabled.value,
            alternatives = AppPrefs.alternativeActivities.value
        )
        val rowId = repository.insertNudge(
            NudgeEvent(
                triggeredAtMs = nowMs,
                packageName = candidate.packageName,
                triggerReason = candidate.reason,
                headline = copy.headline,
                body = copy.body,
                suggestion = copy.suggestion,
                outcome = NudgeOutcomes.PENDING
            )
        )
        AppPrefs.setLastNudgeTriggeredAtMs(nowMs)
        postNotification(nudgeId = rowId, copy = copy)
        DebugLog.i(
            "MS_INT",
            "Nudge triggered id=$rowId reason=${candidate.reason} pkg=${candidate.packageName}"
        )
    }

    private fun postNotification(nudgeId: Long, copy: NudgeCopy) {
        if (!Permissions.notificationsGranted(appContext)) return

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ROUTE, ROUTE_INTERVENTIONS)
        }
        val openPending = PendingIntent.getActivity(
            appContext,
            10,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(appContext, InterventionActionReceiver::class.java).apply {
            action = InterventionActionReceiver.ACTION_SNOOZE
            putExtra(InterventionActionReceiver.EXTRA_NUDGE_ID, nudgeId)
        }
        val snoozePending = PendingIntent.getBroadcast(
            appContext,
            11,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(appContext, InterventionActionReceiver::class.java).apply {
            action = InterventionActionReceiver.ACTION_DISMISS
            putExtra(InterventionActionReceiver.EXTRA_NUDGE_ID, nudgeId)
        }
        val dismissPending = PendingIntent.getBroadcast(
            appContext,
            12,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(
            appContext,
            NotificationChannels.INTERVENTIONS_CHANNEL_ID
        )
            .setSmallIcon(R.drawable.ic_stat_mindscroll)
            .setContentTitle(copy.headline)
            .setContentText(copy.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(copy.body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(0, "Snooze 15m", snoozePending)
            .addAction(0, "Dismiss", dismissPending)
            .build()

        try {
            NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
        } catch (se: SecurityException) {
            DebugLog.w("MS_INT", "Notification permission missing: ${se.message}")
        }
    }

    companion object {
        const val NOTIFICATION_ID = 1003
        const val EXTRA_OPEN_ROUTE = "extra_open_route"
        const val ROUTE_INTERVENTIONS = "interventions"

        fun cancelNotification(context: Context) {
            NotificationManagerCompat.from(context.applicationContext).cancel(NOTIFICATION_ID)
        }
    }
}
