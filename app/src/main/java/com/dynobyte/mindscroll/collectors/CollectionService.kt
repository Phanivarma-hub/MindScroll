package com.dynobyte.mindscroll.collectors

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.dynobyte.mindscroll.MainActivity
import com.dynobyte.mindscroll.R
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.debug.Counters
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.debug.HealthState
import com.dynobyte.mindscroll.interventions.InterventionCoordinator
import com.dynobyte.mindscroll.learn.MaintenanceRuntime
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.NotificationChannels
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.TimeFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CollectionService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var repository: Repository
    private lateinit var interventionCoordinator: InterventionCoordinator
    private var usageCollector: UsageCollector? = null
    private var usageJob: Job? = null
    private var tickerJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        repository = Repository.get(this)
        interventionCoordinator = InterventionCoordinator(this, repository)
        HealthState.setCollectionServiceRunning(true)
        DebugLog.i("MS_C", "Collection foreground service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat()
        if (!AppPrefs.collectionEnabled.value) {
            DebugLog.i("MS_C", "Collection is OFF; stopping restarted service")
            stopSelf()
            return START_NOT_STICKY
        }

        if (usageJob == null) {
            usageCollector = UsageCollector(applicationContext, repository)
            usageJob = scope.launch(Dispatchers.IO) {
                usageCollector?.runLoop()
            }
        }

        if (tickerJob == null) {
            tickerJob = scope.launch { tickerLoop() }
        }

        DebugLog.i("MS_C", "Collection foreground service started")
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        DebugLog.i("MS_C", "Collection foreground service stopping")
        usageCollector?.stop()
        usageCollector = null
        usageJob = null
        tickerJob = null
        scope.cancel()
        HealthState.setCollectionServiceRunning(false)
        super.onDestroy()
    }

    private fun startForegroundCompat() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(),
            type
        )
    }

    private suspend fun tickerLoop() {
        var lastNotifyErrorLog = 0L
        while (currentCoroutineContext().isActive) {
            Counters.refresh()
            MaintenanceRuntime.onCollectionTick(this)
            try {
                NotificationManagerCompat.from(this)
                    .notify(NOTIFICATION_ID, buildNotification())
            } catch (t: Throwable) {
                val now = System.currentTimeMillis()
                if (now - lastNotifyErrorLog > 60_000L) {
                    lastNotifyErrorLog = now
                    DebugLog.e("MS_C", "Failed to update collection notification", t)
                }
            }
            interventionCoordinator.evaluateIfNeeded(usageCollector?.activeSessionSnapshot())
            delay(2_000)
        }
    }

    private fun buildNotification(): Notification {
        val counters = Counters.state.value
        val lastPackage = counters.lastEventPackage?.let { PackageLabels.label(it) } ?: "none"
        val lastSeen = TimeFormat.relative(counters.lastEventAt)
        val text = "A: ${counters.scrollTotal} scrolls | ${counters.textTotal} text | " +
            "C: ${counters.sessionTotal} sessions | B: ${counters.ocrTotal} OCR | " +
            "last: $lastPackage $lastSeen"

        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, NotificationChannels.COLLECTION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mindscroll)
            .setContentTitle(getString(R.string.notification_collection_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openIntent)
            .build()
    }

    companion object {
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context): Boolean {
            return try {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, CollectionService::class.java)
                )
                true
            } catch (t: Throwable) {
                Counters.recordError()
                DebugLog.e("MS_C", "Failed to start collection service", t)
                false
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CollectionService::class.java))
        }
    }
}
