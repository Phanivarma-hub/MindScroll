package com.dynobyte.mindscroll.logo

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dynobyte.mindscroll.debug.DebugLog
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

private const val TAG = "MS_ICON"

class MidnightResetWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        DynamicIconManager.init(applicationContext)
        DynamicIconManager.performMidnightReset()
        scheduleNextMidnight(applicationContext)
        DebugLog.i(TAG, "MIDNIGHT_RESET_EXECUTED")
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "mindscroll_dynamic_icon_midnight_reset"

        fun scheduleNextMidnight(
            context: Context,
            now: ZonedDateTime = ZonedDateTime.now()
        ) {
            val delayMs = computeDelayUntilNextMidnightMs(now)
            val request = OneTimeWorkRequestBuilder<MidnightResetWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .build()
            try {
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
            } catch (t: Throwable) {
                DebugLog.e(TAG, "Failed scheduling midnight icon reset worker", t)
            }
        }
    }
}
