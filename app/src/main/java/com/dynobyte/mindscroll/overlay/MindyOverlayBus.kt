package com.dynobyte.mindscroll.overlay

import com.dynobyte.mindscroll.logo.DynamicIconManager
import com.dynobyte.mindscroll.util.AppPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight UI event bus exposing existing service detection/break transitions to overlays
 * without altering detection or scoring logic.
 */
object MindyOverlayBus {
    private val _fastSkipBurstCount = MutableStateFlow(0)
    val fastSkipBurstCount: StateFlow<Int> = _fastSkipBurstCount.asStateFlow()

    private val _breakMoodResetCount = MutableStateFlow(0)
    val breakMoodResetCount: StateFlow<Int> = _breakMoodResetCount.asStateFlow()

    fun emitFastSkipBurst() {
        _fastSkipBurstCount.value = _fastSkipBurstCount.value + 1
    }

    /** Called when user completes an offline break so pill Mindy and launcher icon return to chill. */
    fun emitBreakCompletedAt(dailyCount: Int) {
        val clamped = dailyCount.coerceAtLeast(0)
        _breakMoodResetCount.value = clamped
        AppPrefs.setDailyBreakBaseline(clamped)
        DynamicIconManager.onBreakCompleted()
    }

    fun resetSessionBaseline() {
        _breakMoodResetCount.value = 0
    }
}
