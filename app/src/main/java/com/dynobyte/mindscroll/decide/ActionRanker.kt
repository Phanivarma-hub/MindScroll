package com.dynobyte.mindscroll.decide

import com.dynobyte.mindscroll.data.ModelStateEntity
import com.dynobyte.mindscroll.understand.ReelDigest
import com.google.gson.Gson
import kotlin.math.sqrt

/** The six arms from `docs/BUILD_PROMPT.md` step 3. */
enum class ActionArm {
    OPEN_AUTHOR,
    SEARCH_TOPIC_YOUTUBE,
    MAPS_PLACE,
    OPEN_HASHTAG,
    SAVE_LOCAL,
    DO_NOTHING;

    val isActionable: Boolean get() = this != DO_NOTHING
}

/** Everything the ranker needs from the current reel and session. */
data class ActionContext(
    val topicConfidence: Float,
    val wantedWeight: Float,
    val sessionDepth: Int,
    val nudgeP: Float,
    val doomFlag: Boolean,
    val daypart: Int
)

data class RankResult(
    val chosen: ActionArm?,
    val explore: Boolean,
    val scores: Map<ActionArm, Float>,
    val eligible: Set<ActionArm>,
    val features: FloatArray
)

/**
 * LinUCB contextual bandit with six arms and eight context features.
 *
 * The ranker is pure Kotlin: no Android types, so the JVM replay and the on-device
 * coordinator run exactly the same code. Persistence is a JSON snapshot in
 * `model_state["bandit"]`.
 */
class ActionRanker {

    private data class ArmState(
        val aInv: Array<FloatArray> = identity(),
        val b: FloatArray = FloatArray(DIM)
    )

    data class ArmSnapshot(
        val aInv: List<List<Float>> = emptyList(),
        val b: List<Float> = emptyList()
    )

    data class Snapshot(
        val version: Int = MODEL_VERSION,
        val arms: Map<String, ArmSnapshot> = emptyMap(),
        val explored: List<String> = emptyList(),
        val lastShown: Map<String, Long> = emptyMap(),
        val lastSessionId: Long = 0L,
        val showsThisSession: Int = 0
    )

    private val gson = Gson()
    private val lock = Any()
    private val arms: MutableMap<ActionArm, ArmState> =
        ActionArm.entries.associateWith { ArmState() }.toMutableMap()
    private val explored = HashSet<ActionArm>()
    private val lastShown = HashMap<String, Long>()

    private var lastSessionId = 0L
    private var showsThisSession = 0

    val modelVersion: Int get() = MODEL_VERSION
    val showCountThisSession: Int get() = synchronized(lock) { showsThisSession }
    val exploredArms: Set<ActionArm> get() = synchronized(lock) { explored.toSet() }

    /**
     * Returns the arm to show. While an eligible actionable arm has never been shown,
     * it is chosen by UCB without the quiet margin (cold start). After all eligible
     * actionable arms have been explored, the best arm must beat DO_NOTHING by at
     * least 0.15 or no card is shown.
     *
     * `canShow` enforces the per-session and per-author caps before scoring.
     */
    fun rank(
        digest: ReelDigest?,
        context: ActionContext,
        canShow: (ActionArm) -> Boolean = { true }
    ): RankResult = synchronized(lock) {
        val eligible = eligibleArms(digest)
        val allowed = eligible.filter { arm ->
            if (arm == ActionArm.DO_NOTHING) true else canShow(arm)
        }
        val allowedSet = allowed.toSet()
        val x = contextVector(context, eligible)
        val scores = ActionArm.entries.associateWith { score(arms.getValue(it), x) }

        val unexplored = allowed.filter { it.isActionable && it !in explored }
        if (unexplored.isNotEmpty()) {
            val chosen = unexplored.maxByOrNull { scores.getValue(it) } ?: unexplored.first()
            return@synchronized RankResult(
                chosen = chosen,
                explore = true,
                scores = scores,
                eligible = allowedSet,
                features = x
            )
        }

        val best = allowed.maxByOrNull { scores.getValue(it) } ?: ActionArm.DO_NOTHING
        val doNothingScore = scores.getValue(ActionArm.DO_NOTHING)
        val chosen = if (
            best.isActionable &&
            scores.getValue(best) - doNothingScore >= QUIET_MARGIN
        ) {
            best
        } else {
            null
        }
        RankResult(
            chosen = chosen,
            explore = false,
            scores = scores,
            eligible = allowedSet,
            features = x
        )
    }

    /** Must be called only when the card was actually attached to the window. */
    fun markShown(arm: ActionArm, author: String, sessionId: Long, atEpoch: Long) {
        if (!arm.isActionable) return
        synchronized(lock) {
            onSessionLocked(sessionId)
            explored.add(arm)
            showsThisSession++
            lastShown[capKey(author, arm)] = atEpoch
        }
    }

    fun onSession(sessionId: Long) {
        synchronized(lock) { onSessionLocked(sessionId) }
    }

    fun canShow(arm: ActionArm, author: String, sessionId: Long, atEpoch: Long): Boolean =
        synchronized(lock) {
            if (arm == ActionArm.DO_NOTHING) return@synchronized true
            if (sessionId == lastSessionId && showsThisSession >= MAX_CARDS_PER_SESSION) {
                return@synchronized false
            }
            val shownAt = lastShown[capKey(author, arm)] ?: return@synchronized true
            atEpoch - shownAt >= AUTHOR_ARM_COOLDOWN_MS
        }

    /** Sherman-Morrison rank-1 update. `reward` is already discounted by the caller. */
    fun update(arm: ActionArm, x: FloatArray, reward: Float) {
        synchronized(lock) {
            val state = arms.getValue(arm)
            val v = multiply(state.aInv, x)
            val denominator = 1.0 + dot(x, v)
            if (denominator <= 0.0) return
            for (i in 0 until DIM) {
                for (j in 0 until DIM) {
                    state.aInv[i][j] -= (v[i] * v[j] / denominator).toFloat()
                }
            }
            for (i in 0 until DIM) {
                state.b[i] += reward * x[i]
            }
        }
    }

    fun snapshot(): Snapshot = synchronized(lock) {
        Snapshot(
            arms = arms.entries.associate { (arm, state) ->
                arm.name to ArmSnapshot(
                    aInv = state.aInv.map { it.toList() },
                    b = state.b.toList()
                )
            },
            explored = explored.map { it.name },
            lastShown = lastShown.toMap(),
            lastSessionId = lastSessionId,
            showsThisSession = showsThisSession
        )
    }

    fun toJson(): String = gson.toJson(snapshot())

    fun modelState(): ModelStateEntity {
        val snap = snapshot()
        return ModelStateEntity(
            key = STATE_KEY,
            version = MODEL_VERSION,
            weightsJson = "{}",
            muJson = "{}",
            sdJson = "{}",
            banditJson = gson.toJson(snap),
            samples = snap.explored.size,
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
            snapshot.arms.forEach { (name, saved) ->
                val arm = ActionArm.entries.firstOrNull { it.name == name } ?: return@forEach
                if (saved.aInv.size != DIM || saved.b.size != DIM) return@forEach
                val state = arms.getValue(arm)
                var valid = true
                for (i in 0 until DIM) {
                    val row = saved.aInv[i]
                    if (row.size != DIM) {
                        valid = false
                        break
                    }
                    for (j in 0 until DIM) state.aInv[i][j] = row[j]
                    state.b[i] = saved.b[i]
                }
                if (!valid) {
                    arms[arm] = ArmState()
                }
            }

            explored.clear()
            snapshot.explored.forEach { name ->
                ActionArm.entries.firstOrNull { it.name == name }?.let { explored.add(it) }
            }
            lastShown.clear()
            lastShown.putAll(snapshot.lastShown)
            lastSessionId = snapshot.lastSessionId
            showsThisSession = snapshot.showsThisSession
        }
    }

    private fun onSessionLocked(sessionId: Long) {
        if (sessionId == lastSessionId) return
        lastSessionId = sessionId
        showsThisSession = 0
    }

    private fun score(state: ArmState, x: FloatArray): Float {
        val theta = multiply(state.aInv, state.b)
        val mean = dot(theta, x)
        val v = multiply(state.aInv, x)
        val variance = dot(x, v).coerceAtLeast(0f)
        return mean + BANDIT_ALPHA * sqrt(variance)
    }

    private fun contextVector(context: ActionContext, eligible: Set<ActionArm>): FloatArray =
        floatArrayOf(
            1f,
            context.topicConfidence,
            context.wantedWeight / 3f,
            context.sessionDepth / 15f,
            context.nudgeP,
            if (context.doomFlag) 1f else 0f,
            eligible.count { it.isActionable } / 5f,
            context.daypart.coerceIn(0, 4) / 4f
        )

    private fun eligibleArms(digest: ReelDigest?): Set<ActionArm> = buildSet {
        add(ActionArm.SAVE_LOCAL)
        add(ActionArm.DO_NOTHING)
        if (!digest?.author.isNullOrBlank()) add(ActionArm.OPEN_AUTHOR)
        if (digest?.topic != null) add(ActionArm.SEARCH_TOPIC_YOUTUBE)
        if (digest?.place != null) add(ActionArm.MAPS_PLACE)
        if (!digest?.hashtags.isNullOrEmpty()) add(ActionArm.OPEN_HASHTAG)
    }

    private fun capKey(author: String, arm: ActionArm): String = "$author\u0000${arm.name}"

    private fun multiply(matrix: Array<FloatArray>, vector: FloatArray): FloatArray {
        val out = FloatArray(DIM)
        for (i in 0 until DIM) {
            var sum = 0f
            for (j in 0 until DIM) {
                sum += matrix[i][j] * vector[j]
            }
            out[i] = sum
        }
        return out
    }

    private fun dot(a: FloatArray, b: FloatArray): Float {
        var sum = 0.0
        for (i in a.indices) sum += a[i].toDouble() * b[i]
        return sum.toFloat()
    }

    companion object {
        const val STATE_KEY = "bandit"
        const val MODEL_VERSION = 1
        const val BANDIT_ALPHA = 0.6f
        const val RIDGE = 1.0f
        const val QUIET_MARGIN = 0.15f
        const val MAX_CARDS_PER_SESSION = 5
        const val AUTHOR_ARM_COOLDOWN_MS = 30L * 60L * 1000L
        private const val DIM = 8

        private fun identity(): Array<FloatArray> =
            Array(DIM) { i ->
                FloatArray(DIM) { j ->
                    if (i == j) 1f / RIDGE else 0f
                }
            }
    }
}
