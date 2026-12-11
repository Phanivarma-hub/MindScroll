package com.dynobyte.mindscroll.interventions

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.util.AppPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Internal receiver handling Snooze and Dismiss actions from intervention notifications.
 */
class InterventionActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val nudgeId = intent.getLongExtra(EXTRA_NUDGE_ID, -1L)
        if (nudgeId <= 0L) return

        val appContext = context.applicationContext
        AppPrefs.init(appContext)
        NotificationManagerCompat.from(appContext)
            .cancel(InterventionCoordinator.NOTIFICATION_ID)

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val repo = Repository.get(appContext)
                val now = System.currentTimeMillis()
                when (action) {
                    ACTION_SNOOZE -> {
                        AppPrefs.setNudgeSnoozedUntilMs(now + SNOOZE_DURATION_MS)
                        repo.updateNudgeOutcome(nudgeId, NudgeOutcomes.SNOOZED, now)
                        DebugLog.i("MS_INT", "Notification action SNOOZED id=$nudgeId")
                    }
                    ACTION_DISMISS -> {
                        repo.updateNudgeOutcome(nudgeId, NudgeOutcomes.DISMISSED, now)
                        DebugLog.i("MS_INT", "Notification action DISMISSED id=$nudgeId")
                    }
                }
            } catch (t: Throwable) {
                DebugLog.e("MS_INT", "Failed notification action $action", t)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SNOOZE = "com.dynobyte.mindscroll.action.NUDGE_SNOOZE"
        const val ACTION_DISMISS = "com.dynobyte.mindscroll.action.NUDGE_DISMISS"
        const val EXTRA_NUDGE_ID = "extra_nudge_id"
        private const val SNOOZE_DURATION_MS = 15L * 60L * 1000L
    }
}
