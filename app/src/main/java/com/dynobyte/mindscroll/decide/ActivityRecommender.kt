package com.dynobyte.mindscroll.decide

import com.dynobyte.mindscroll.data.ModelStateEntity
import com.google.gson.Gson

/** One activity-recommender decision. */
data class ActivityUpdate(
    val activityDue: Boolean,
    val reelsSinceLast: Int,
    val activitiesShown: Int
)

/**
 * Picks when to offer a non-scrolling activity.
 *
 * This is deliberately unrelated to doomscrolling. Its job is "you have been here a
 * while, here is something else worth doing", so the trigger is a plain reel counter:
 * one card every [REELS_PER_ACTIVITY] reels in a session. Doomscroll detection decides
 * whether to interrupt; this decides whether to redirect.
 *
 * The *what* stays with [ActionRanker]; this class only owns the *when*.
 */
class ActivityRecommender {

    private val gson = Gson()
    private val lock = Any()

    private var reelsSinceLast = 0
    private var showsThisSession = 0
    private var lastSessionId = 0L
    private var lastDismissEpoch: Long? = null

    val modelVersion: Int get() = MODEL_VERSION
    val shownThisSession: Int get() = synchronized(lock) { showsThisSession }
    val reelsSinceLastActivity: Int get() = synchronized(lock) { reelsSinceLast }

    /**
     * Consumes one closed reel. `activityDue` means a card may be offered; the actual
     * arm still has to survive the ranker and the row cap in [ActionRanker.canShow].
     */
    fun ingest(facts: NudgeFacts, endEpoch: Long): ActivityUpdate = synchronized(lock) {
        if (facts.sessionId != lastSessionId) {
            lastSessionId = facts.sessionId
            reelsSinceLast = 0
            showsThisSession = 0
            lastDismissEpoch = null
        }

        reelsSinceLast++

        val activityDue = reelsSinceLast >= REELS_PER_ACTIVITY && guardsPass(facts, endEpoch)

        ActivityUpdate(
            activityDue = activityDue,
            reelsSinceLast = reelsSinceLast,
            activitiesShown = showsThisSession
        )
    }

    private fun guardsPass(facts: NudgeFacts, endEpoch: Long): Boolean {
        if (!facts.watchedApp) return false
        if (facts.commentsOpen) return false
        if (showsThisSession >= MAX_ACTIVITIES_PER_SESSION) return false
        val dismissed = lastDismissEpoch
        if (dismissed != null && endEpoch - dismissed < DISMISS_COOLDOWN_MS) return false
        return true
    }

    /** Called by the coordinator only after the card was actually attached. */
    fun markCardShown(endEpoch: Long) {
        synchronized(lock) {
            showsThisSession++
            reelsSinceLast = 0
            lastDismissEpoch = endEpoch
        }
    }

    /** Called when the user dismisses the card or it auto-dismisses. */
    fun resolveCard(endEpoch: Long) {
        synchronized(lock) {
            lastDismissEpoch = endEpoch
            reelsSinceLast = 0
        }
    }

    fun snapshot(): Snapshot = synchronized(lock) {
        Snapshot(
            reelsSinceLast = reelsSinceLast,
            showsThisSession = showsThisSession,
            lastSessionId = lastSessionId,
            lastDismissEpoch = lastDismissEpoch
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
            samples = snap.showsThisSession,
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
            reelsSinceLast = snapshot.reelsSinceLast.coerceAtLeast(0)
            showsThisSession = snapshot.showsThisSession.coerceAtLeast(0)
            lastSessionId = snapshot.lastSessionId
            lastDismissEpoch = snapshot.lastDismissEpoch
        }
    }

    data class Snapshot(
        val version: Int = MODEL_VERSION,
        val reelsSinceLast: Int = 0,
        val showsThisSession: Int = 0,
        val lastSessionId: Long = 0L,
        val lastDismissEpoch: Long? = null
    )

    companion object {
        const val STATE_KEY = "activity"
        const val MODEL_VERSION = 1

        /** A glance is not a watch. Matches `NudgeDetector.WATCH_MS`. */
        const val WATCH_MS = 5_000L
        const val REELS_PER_ACTIVITY = 20
        const val MAX_ACTIVITIES_PER_SESSION = 5
        const val DISMISS_COOLDOWN_MS = 10L * 60L * 1000L
    }
}
