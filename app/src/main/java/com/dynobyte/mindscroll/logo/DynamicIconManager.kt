package com.dynobyte.mindscroll.logo

import android.content.Context
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.reels.ReelStats
import com.dynobyte.mindscroll.ui.designsystem.MindyMoodBand
import com.dynobyte.mindscroll.ui.designsystem.computeMoodBand
import com.dynobyte.mindscroll.util.AppPrefs
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "MS_ICON"

/**
 * Process-wide manager coordinating Mindy's dynamic launcher icon with DataStore persistence,
 * PackageManager alias switching (`DONT_KILL_APP`), 10-minute debouncing, foreground deferral,
 * break-to-CHILL resets, and WorkManager midnight resets.
 */
object DynamicIconManager {

    private val initialized = AtomicBoolean(false)
    private val appForeground = AtomicBoolean(false)
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var coordinator: DynamicIconCoordinator? = null

    private val _enabled = MutableStateFlow(true)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _currentBand = MutableStateFlow(MindyMoodBand.CHILL)
    val currentBand: StateFlow<MindyMoodBand> = _currentBand.asStateFlow()

    private val _displayBand = MutableStateFlow(MindyMoodBand.CHILL)
    val displayBand: StateFlow<MindyMoodBand> = _displayBand.asStateFlow()

    fun init(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val coord = DynamicIconCoordinator(
            store = DataStoreDynamicIconStore(appContext),
            switcher = AndroidIconComponentSwitcher(appContext)
        )
        coordinator = coord
        scope.launch {
            runSerialized {
                val state = coord.loadState(todayIso = LocalDate.now().toString())
                publishState(state)
            }
        }
    }

    fun apply(band: MindyMoodBand) {
        val coord = coordinator ?: return
        scope.launch {
            runSerialized {
                val state = coord.apply(
                    band = band,
                    inForeground = appForeground.get(),
                    nowEpochMs = System.currentTimeMillis(),
                    todayIso = LocalDate.now().toString()
                )
                publishState(state)
            }
        }
    }

    fun onReelsSessionEnded(band: MindyMoodBand) {
        val coord = coordinator ?: return
        scope.launch {
            runSerialized {
                val state = coord.onReelsSessionEnded(
                    sessionBand = band,
                    nowEpochMs = System.currentTimeMillis(),
                    todayIso = LocalDate.now().toString(),
                    inForeground = appForeground.get()
                )
                publishState(state)
            }
        }
    }

    fun onReelsSessionEndedFromStats(stats: ReelStats) {
        val dailyCount = AppPrefs.syncDailyReelDate().coerceAtLeast(0)
        val effectiveCount = (dailyCount - AppPrefs.dailyBreakBaseline.value).coerceAtLeast(0)
        val sessionCount = stats.sessionCount.coerceAtLeast(0)
        val skipRate = if (effectiveCount > 0 && sessionCount > 0) {
            (stats.sessionSkipCount.toFloat() / sessionCount.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        onReelsSessionEnded(computeMoodBand(effectiveCount, skipRate))
    }

    fun onBreakCompleted() {
        val coord = coordinator ?: return
        scope.launch {
            runSerialized {
                val state = coord.onBreakCompleted(
                    nowEpochMs = System.currentTimeMillis(),
                    todayIso = LocalDate.now().toString(),
                    inForeground = appForeground.get()
                )
                publishState(state)
            }
        }
    }

    suspend fun performMidnightReset() {
        val coord = coordinator ?: return
        runSerialized {
            val state = coord.onMidnightReset(
                nowEpochMs = System.currentTimeMillis(),
                todayIso = LocalDate.now().toString(),
                inForeground = appForeground.get()
            )
            publishState(state)
        }
    }

    fun setEnabled(enabled: Boolean) {
        val coord = coordinator ?: return
        scope.launch {
            runSerialized {
                val state = coord.setEnabled(
                    enabled = enabled,
                    nowEpochMs = System.currentTimeMillis(),
                    todayIso = LocalDate.now().toString(),
                    inForeground = appForeground.get()
                )
                publishState(state)
            }
        }
    }

    fun onAppForegrounded() {
        appForeground.set(true)
        val coord = coordinator ?: return
        scope.launch {
            runSerialized {
                val state = coord.onAppOpened(
                    nowEpochMs = System.currentTimeMillis(),
                    todayIso = LocalDate.now().toString(),
                    inForeground = true
                )
                publishState(state)
            }
        }
    }

    fun onAppBackgrounded() {
        appForeground.set(false)
        val coord = coordinator ?: return
        scope.launch {
            runSerialized {
                val state = coord.onAppBackgrounded(
                    nowEpochMs = System.currentTimeMillis(),
                    todayIso = LocalDate.now().toString()
                )
                publishState(state)
            }
        }
    }

    fun resetAll() {
        val coord = coordinator ?: return
        scope.launch {
            runSerialized {
                val state = coord.resetAll(
                    nowEpochMs = System.currentTimeMillis(),
                    todayIso = LocalDate.now().toString()
                )
                publishState(state)
            }
        }
    }

    private suspend inline fun runSerialized(crossinline block: suspend () -> Unit) {
        mutex.withLock {
            try {
                block()
            } catch (t: Throwable) {
                DebugLog.e(TAG, "DynamicIconManager operation failed", t)
            }
        }
    }

    private fun publishState(state: DynamicIconState) {
        _enabled.value = state.enabled
        _currentBand.value = state.appliedBand
        _displayBand.value = state.displayBand
    }
}
