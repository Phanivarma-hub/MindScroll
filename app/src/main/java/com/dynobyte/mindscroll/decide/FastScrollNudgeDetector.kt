package com.dynobyte.mindscroll.decide

import com.dynobyte.mindscroll.data.ModelStateEntity
import com.google.gson.Gson

/** One fast-nudge decision. `nudgeDue` means "the card may be shown now", not "shown". */
data class FastNudgeUpdate(
    val nudgeDue: Boolean,
    val streak: Int,
    val state: NudgeState,
    val contextLine: String,
    val modelVersion: Int
)

/**
 * Deterministic doomscroll nudge.
 *
 * The card it produces is a plain interruption ("Stop. Breathe."). It is not a
 * recommendation and it carries no action button.
 *
 * It lives beside the probabilistic [NudgeDetector], not inside it. The logistic model
 * standardises every feature against the user's own rolling baseline, so a long fast
 * session drags that baseline along with it and `p` collapses back below the enter
 * threshold; counting consecutive short dwells cannot drift that way, so the
 * interruption stays reliable during the scroll that needs it.
 *
 * Pure Kotlin: no Android types, so the JVM replay and the device run the same code.
 */
class FastScrollNudgeDetector {

    private val gson = Gson()
    private val lock = Any()

    private var quickSkipStreak = 0
    private var reelsSinceLastNudge = 0
    private var nudgesShown = 0
    private var lastSessionId = 0L

    var state: NudgeState = NudgeState.CALM
        private set

    val modelVersion: Int get() = MODEL_VERSION
    val nudgesShownThisSession: Int get() = synchronized(lock) { nudgesShown }
    val currentStreak: Int get() = synchronized(lock) { quickSkipStreak }

    /**
     * Consumes one closed reel. The counter resets when a new Reels session starts, so
     * a burst carried over from the previous session cannot fire the first card.
     */
    fun ingest(dwellMs: Long, endEpoch: Long, facts: NudgeFacts): FastNudgeUpdate =
        synchronized(lock) {
            if (facts.sessionId != lastSessionId) {
                lastSessionId = facts.sessionId
                quickSkipStreak = 0
                reelsSinceLastNudge = 0
                nudgesShown = 0
                state = NudgeState.CALM
            }

            if (dwellMs < QUICK_SKIP_MS) {
                quickSkipStreak++
            } else {
                quickSkipStreak = 0
            }
            reelsSinceLastNudge++

            val fastNow = quickSkipStreak >= TRIGGER_STREAK
            // The streak is the whole signal, so it also drives the state the debug view
            // reads. One real watch drops the streak and returns to CALM.
            state = when {
                fastNow -> NudgeState.WATCHING
                state == NudgeState.WATCHING -> NudgeState.CALM
                else -> state
            }

            val nudgeDue = fastNow && guardsPass(facts)
            if (nudgeDue) state = NudgeState.NUDGE_SHOWN

            FastNudgeUpdate(
                nudgeDue = nudgeDue,
                streak = quickSkipStreak,
                state = state,
                contextLine = contextLine(facts, fastNow),
                modelVersion = MODEL_VERSION
            )
        }

    private fun guardsPass(facts: NudgeFacts): Boolean {
        if (!facts.watchedApp) return false
        if (facts.commentsOpen) return false
        if (nudgesShown >= MAX_NUDGES_PER_SESSION) return false
        // Cool down in reels, not minutes: a long doomscroll session must stay interruptible,
        // but not every single reel.
        if (nudgesShown > 0 && reelsSinceLastNudge <= REELS_BETWEEN_NUDGES) return false
        return true
    }

    private fun contextLine(facts: NudgeFacts, fastNow: Boolean): String {
        if (!fastNow) return "Watching at normal pace"
        val rpm = if (facts.sessionAgeMs <= 0L) {
            0f
        } else {
            facts.sessionReelCount * 60_000f / facts.sessionAgeMs
        }
        return if (rpm >= 1f) {
            "Fast scrolling — $quickSkipStreak reels in a row (~${rpm.toInt()}/min)"
        } else {
            "Fast scrolling — $quickSkipStreak reels in a row"
        }
    }

    /** Called by the coordinator only after the card was actually attached. */
    fun markCardShown() {
        synchronized(lock) {
            nudgesShown++
            reelsSinceLastNudge = 0
            // Restart the streak, otherwise the very next flick would be due again.
            quickSkipStreak = 0
            state = NudgeState.CALM
        }
    }

    /** Called when the user dismisses the card or it auto-dismisses. */
    fun resolveCard() {
        synchronized(lock) {
            quickSkipStreak = 0
            reelsSinceLastNudge = 0
            state = NudgeState.CALM
        }
    }

    fun snapshot(): Snapshot = synchronized(lock) {
        Snapshot(
            quickSkipStreak = quickSkipStreak,
            reelsSinceLastNudge = reelsSinceLastNudge,
            nudgesShown = nudgesShown,
            lastSessionId = lastSessionId,
            state = state.name
        )
    }

    fun toJson(): String = gson.toJson(snapshot())

    fun modelState(): ModelStateEntity {
        val snap = snapshot()
        return ModelStateEntity(
            key = STATE_KEY,
            version = MODEL_VERSION,
            weightsJson = gson.toJson(snap),
            muJson = "{}",
            sdJson = "{}",
            banditJson = "{}",
            samples = snap.nudgesShown,
            updatedAt = System.currentTimeMillis(),
            prevWeightsJson = null
        )
    }

    fun restore(json: String?) {
        if (json.isNullOrBlank()) return
        val snapshot = try {
            gson.fromJson(json, Snapshot::class.java)
        } catch (_: Throwable) {
            null
        } ?: return

        synchronized(lock) {
            quickSkipStreak = snapshot.quickSkipStreak.coerceAtLeast(0)
            reelsSinceLastNudge = snapshot.reelsSinceLastNudge.coerceAtLeast(0)
            nudgesShown = snapshot.nudgesShown.coerceAtLeast(0)
            lastSessionId = snapshot.lastSessionId
            // Never restore NUDGE_SHOWN: there is no window attached any more.
            state = NudgeState.entries
                .firstOrNull { it.name == snapshot.state && it != NudgeState.NUDGE_SHOWN }
                ?: NudgeState.CALM
        }
    }

    data class Snapshot(
        val version: Int = MODEL_VERSION,
        val quickSkipStreak: Int = 0,
        val reelsSinceLastNudge: Int = 0,
        val nudgesShown: Int = 0,
        val lastSessionId: Long = 0L,
        val state: String = NudgeState.CALM.name
    )

    companion object {
        const val STATE_KEY = "fast_nudge"
        const val MODEL_VERSION = 1

        /** The whole card. An interruption carries no recommendation and no action button. */
        const val CARD_MESSAGE = "Stop. Wait 5 seconds. Breathe."

        /** A reel shorter than this is a flick, not a watch. Matches `NudgeDetector.SKIP_MS`. */
        const val QUICK_SKIP_MS = 2_000L
        const val TRIGGER_STREAK = 3
        const val MAX_NUDGES_PER_SESSION = 3
        const val REELS_BETWEEN_NUDGES = 10
    }
}