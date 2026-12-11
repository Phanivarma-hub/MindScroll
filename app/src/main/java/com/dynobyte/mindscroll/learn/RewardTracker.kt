package com.dynobyte.mindscroll.learn

import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.decide.ActionArm
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "MS_LEARN"

/** A settled card reward. The raw value is stored; the bandit applies the 0.9 discount. */
data class RewardSettlement(
    val actionEventId: Long,
    val arm: ActionArm,
    val features: FloatArray,
    val reward: Float,
    val returnDwellMs: Long?,
    val tapped: Boolean
)

/**
 * Turns one card interaction into a single reward.
 *
 * Tap = +0.3 only when the user never returns to the feed within 90 s.
 * Return dwell >= 8 s = +1.0; return dwell < 2 s = -0.5; otherwise 0.
 * No tap within 15 s = 0. A dismissal or auto-dismiss settles 0 immediately.
 * The 0.9 discount is applied by the bandit update, not here.
 */
class RewardTracker(
    private val repository: Repository,
    private val scope: CoroutineScope,
    private val onSettled: (RewardSettlement) -> Unit
) {

    private class Pending(
        val actionEventId: Long,
        val arm: ActionArm,
        val features: FloatArray,
        val shownAt: Long,
        var tappedAt: Long? = null
    )

    private val lock = Any()
    private var pending: Pending? = null
    private var noTapJob: Job? = null
    private var tapFallbackJob: Job? = null

    fun onCardShown(
        actionEventId: Long,
        arm: ActionArm,
        features: FloatArray,
        atEpoch: Long
    ) {
        val previous = synchronized(lock) {
            val old = pending
            pending = Pending(actionEventId, arm, features.copyOf(), atEpoch)
            noTapJob?.cancel()
            noTapJob = scope.launch {
                delay(NO_TAP_SETTLE_MS)
                settleNoTap(actionEventId)
            }
            tapFallbackJob?.cancel()
            tapFallbackJob = null
            old
        }
        // A card can only replace an already-resolved card in normal flow. Settle a
        // leftover as silence so an event can never stay open forever.
        previous?.let { settle(it, reward = 0f, returnDwellMs = null) }
    }

    /**
     * Records the tap. With `expectsReturn` the reward waits for the first reel after
     * the user comes back; otherwise (SAVE_LOCAL) the +0.3 is settled immediately.
     */
    fun onCardTapped(atEpoch: Long, expectsReturn: Boolean): Long? {
        val tapped = synchronized(lock) {
            val active = pending ?: return null
            if (active.tappedAt != null) return active.actionEventId
            active.tappedAt = atEpoch
            noTapJob?.cancel()
            noTapJob = null
            tapFallbackJob?.cancel()
            if (expectsReturn) {
                tapFallbackJob = scope.launch {
                    delay(TAP_RETURN_TIMEOUT_MS)
                    settleIfTapped(active.actionEventId, TAP_REWARD)
                }
            }
            active
        }

        scope.launch {
            try {
                repository.updateActionEventTap(tapped.actionEventId, atEpoch)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                DebugLog.e(TAG, "Failed to record tap for action=${tapped.actionEventId}", t)
            }
        }

        if (!expectsReturn) {
            settle(tapped, reward = TAP_REWARD, returnDwellMs = null)
        }
        return tapped.actionEventId
    }

    /** Explicit dismiss or the 8 s auto-dismiss: silence is not rejection. */
    fun onCardResolvedWithoutTap() {
        val active = synchronized(lock) {
            val current = pending ?: return
            pending = null
            noTapJob?.cancel()
            noTapJob = null
            tapFallbackJob?.cancel()
            tapFallbackJob = null
            current
        }
        settle(active, reward = 0f, returnDwellMs = null)
    }

    /**
     * The first closed reel whose start is after the tap is the "return".
     * Its dwell decides +1.0 / -0.5 / 0.
     */
    fun onReelClosed(startEpoch: Long, dwellMs: Long) {
        val active = synchronized(lock) {
            val current = pending ?: return
            val tappedAt = current.tappedAt ?: return
            if (startEpoch < tappedAt) return
            pending = null
            noTapJob?.cancel()
            noTapJob = null
            tapFallbackJob?.cancel()
            tapFallbackJob = null
            current
        }
        val reward = when {
            dwellMs >= STAY_MS -> 1.0f
            dwellMs < BOUNCE_MS -> -0.5f
            else -> 0f
        }
        settle(active, reward = reward, returnDwellMs = dwellMs)
    }

    fun shutdown() {
        synchronized(lock) {
            pending = null
            noTapJob?.cancel()
            noTapJob = null
            tapFallbackJob?.cancel()
            tapFallbackJob = null
        }
    }

    private fun settleNoTap(actionEventId: Long) {
        val active = synchronized(lock) {
            val current = pending ?: return
            if (current.actionEventId != actionEventId) return
            if (current.tappedAt != null) return
            pending = null
            noTapJob = null
            current
        }
        settle(active, reward = 0f, returnDwellMs = null)
    }

    private fun settleIfTapped(actionEventId: Long, reward: Float) {
        val active = synchronized(lock) {
            val current = pending ?: return
            if (current.actionEventId != actionEventId) return
            if (current.tappedAt == null) return
            pending = null
            tapFallbackJob = null
            current
        }
        settle(active, reward = reward, returnDwellMs = null)
    }

    private fun settle(active: Pending, reward: Float, returnDwellMs: Long?) {
        val value = RewardSettlement(
            actionEventId = active.actionEventId,
            arm = active.arm,
            features = active.features,
            reward = reward,
            returnDwellMs = returnDwellMs,
            tapped = active.tappedAt != null
        )
        // In-memory learning is synchronous so the bandit is up to date before the
        // next digest decision. Persistence and the event update stay asynchronous.
        onSettled(value)
        scope.launch {
            try {
                repository.updateActionEventSettlement(
                    id = active.actionEventId,
                    dwellMs = returnDwellMs,
                    reward = reward
                )
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                DebugLog.e(TAG, "Failed to settle action=${active.actionEventId}", t)
            }
        }
    }

    companion object {
        const val STAY_MS = 8_000L
        const val BOUNCE_MS = 2_000L
        const val TAP_REWARD = 0.3f
        const val NO_TAP_SETTLE_MS = 15_000L
        const val TAP_RETURN_TIMEOUT_MS = 90_000L
    }
}
