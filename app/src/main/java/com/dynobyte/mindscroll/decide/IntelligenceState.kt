package com.dynobyte.mindscroll.decide

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-process calibration values for the existing debug UI. The accessibility service
 * is the only writer; the Compose layer only reads.
 */
data class IntelligenceDebug(
    val p: Float = 0f,
    val state: NudgeState = NudgeState.CALM,
    val contextLine: String = "",
    val lastRecommendation: Recommendation? = null,
    val lastRecommendationStatus: String = "",
    val lastRecommendationAttemptAt: Long = 0L,
    val lastLlmRequest: String = "",
    val lastLlmResponse: String = "",
    val detectorVersion: Int = NudgeDetector.MODEL_VERSION,
    val fillerVersion: Int = 1,
    val fillerSamples: Int = 0,
    val sessionId: Long? = null,
    val sessionReels: Int = 0,
    /** Interruption cards shown this session. Set by the fast-scroll detector only. */
    val nudgesThisSession: Int = 0,
    val nudgeStreak: Int = 0,
    // Periodic activity recommendation — unrelated to doomscrolling.
    val reelsSinceActivity: Int = 0,
    val activitiesThisSession: Int = 0,
    val updatedAt: Long = 0L
)

object IntelligenceState {
    private val _debug = MutableStateFlow(IntelligenceDebug())
    val debug: StateFlow<IntelligenceDebug> = _debug.asStateFlow()

    fun update(transform: (IntelligenceDebug) -> IntelligenceDebug) {
        _debug.value = transform(_debug.value)
    }

    fun reset() {
        _debug.value = IntelligenceDebug()
    }
}
