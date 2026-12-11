package com.dynobyte.mindscroll.decide

import com.dynobyte.mindscroll.data.ModelStateEntity
import com.google.gson.Gson
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** The nudge state machine from `docs/NUDGE_PLAN.md` section 6.4. */
enum class NudgeState { CALM, WATCHING, NUDGE_SHOWN }

/** Four features measured over the last 15 closed reels. */
data class NudgeFeatures(
    val medianDwellS: Float,
    val skipShare: Float,
    val watchShare: Float,
    val reelsPerMinute: Float,
    val windowSpanMs: Long,
    val windowSize: Int
)

/** Session facts supplied by the runtime adapter or by the dataset replay. */
data class NudgeFacts(
    val sessionId: Long,
    val sessionReelCount: Int,
    val sessionAgeMs: Long,
    val commentsOpen: Boolean,
    val watchedApp: Boolean
)

/** One detector decision. `nudgeDue` means "a card may be shown now", not "shown". */
data class NudgeUpdate(
    val p: Float,
    val state: NudgeState,
    val nudgeDue: Boolean,
    val contextLine: String,
    val features: NudgeFeatures,
    val coldStart: Boolean,
    val modelVersion: Int
)

/**
 * Per-user doomscroll detector.
 *
 * Pure Kotlin except for the JSON snapshot: no Android types. The window is the last
 * 15 closed reels; the baseline is an EWMA that starts from the shipped global
 * constants and is used only after 40 reels. The four coefficients never change on
 * device.
 */
class NudgeDetector {

    data class WindowItem(
        val dwellMs: Long,
        val startEpoch: Long,
        val endEpoch: Long
    )

    data class Snapshot(
        val version: Int = MODEL_VERSION,
        val mu: List<Float> = GLOBAL_MU.toList(),
        val variance: List<Float> = GLOBAL_VARIANCE.toList(),
        val baselineCount: Int = 0,
        val enterStreak: Int = 0,
        val exitStreak: Int = 0,
        val state: String = NudgeState.CALM.name,
        val lastDismissEpoch: Long? = null,
        val nudgesShown: Int = 0,
        val lastSessionId: Long = 0L,
        val window: List<WindowItem> = emptyList(),
        val lastP: Float = 0f,
        val lastFeatures: List<Float> = emptyList()
    )

    private val gson = Gson()
    private val lock = Any()
    private val window = ArrayDeque<WindowItem>(WINDOW_SIZE + 1)
    private val mu = GLOBAL_MU.copyOf()
    private val variance = GLOBAL_VARIANCE.copyOf()

    private var baselineCount = 0
    private var enterStreak = 0
    private var exitStreak = 0
    private var lastDismissEpoch: Long? = null
    private var nudgesShown = 0
    private var lastSessionId = 0L

    var state: NudgeState = NudgeState.CALM
        private set
    var lastP: Float = 0f
        private set
    var lastFeatures: NudgeFeatures? = null
        private set

    val modelVersion: Int get() = MODEL_VERSION
    val nudgesShownThisSession: Int get() = nudgesShown
    val windowSize: Int get() = window.size
    val samples: Int get() = baselineCount

    /**
     * Consumes one closed reel and returns the decision. The baseline is updated
     * after the decision so the current reel is judged by the model that was live
     * while it was watched.
     */
    fun ingest(dwellMs: Long, endEpoch: Long, facts: NudgeFacts): NudgeUpdate = synchronized(lock) {
        if (facts.sessionId != lastSessionId) {
            lastSessionId = facts.sessionId
            nudgesShown = 0
            enterStreak = 0
            exitStreak = 0
            if (state == NudgeState.NUDGE_SHOWN) state = NudgeState.CALM
        }

        val startEpoch = (endEpoch - dwellMs).coerceAtLeast(0L)
        window.addLast(WindowItem(dwellMs, startEpoch, endEpoch))
        while (window.size > WINDOW_SIZE) window.removeFirst()

        val features = measureFeatures()
        val x = floatArrayOf(
            features.medianDwellS,
            features.skipShare,
            features.watchShare,
            features.reelsPerMinute
        )
        val coldStart = baselineCount < COLD_START_REELS
        val p = probability(x, coldStart)

        var nudgeDue = false
        when (state) {
            NudgeState.CALM -> {
                enterStreak = if (p >= ENTER_THRESHOLD) enterStreak + 1 else 0
                if (enterStreak >= ENTER_REELS) {
                    state = NudgeState.WATCHING
                    exitStreak = 0
                }
            }

            NudgeState.WATCHING -> {
                exitStreak = if (p <= EXIT_THRESHOLD) exitStreak + 1 else 0
                if (exitStreak >= EXIT_REELS) {
                    state = NudgeState.CALM
                    enterStreak = 0
                } else if (p >= ENTER_THRESHOLD && guardsPass(facts, endEpoch)) {
                    nudgeDue = true
                }
            }

            NudgeState.NUDGE_SHOWN -> Unit
        }

        updateBaseline(x)
        lastP = p
        lastFeatures = features

        NudgeUpdate(
            p = p,
            state = state,
            nudgeDue = nudgeDue,
            contextLine = contextLine(features),
            features = features,
            coldStart = coldStart,
            modelVersion = MODEL_VERSION
        )
    }

    /** Called by the coordinator only after the card was actually attached. */
    fun markCardShown() {
        synchronized(lock) {
            if (state != NudgeState.WATCHING) return
            state = NudgeState.NUDGE_SHOWN
            nudgesShown++
        }
    }

    /**
     * Returns to CALM after a tap, a dismiss or an auto-dismiss. Any resolution starts
     * the 20-minute cooldown, so a card cannot immediately reappear.
     */
    fun resolveCard(atEpoch: Long) {
        synchronized(lock) {
            state = NudgeState.CALM
            lastDismissEpoch = atEpoch
            enterStreak = 0
            exitStreak = 0
        }
    }

    private fun guardsPass(facts: NudgeFacts, nowEpoch: Long): Boolean {
        if (facts.sessionReelCount < MIN_SESSION_REELS) return false
        if (facts.sessionAgeMs < MIN_SESSION_AGE_MS) return false
        if (facts.commentsOpen) return false
        if (nudgesShown >= MAX_NUDGES_PER_SESSION) return false
        if (!facts.watchedApp) return false
        val dismissed = lastDismissEpoch
        if (dismissed != null && nowEpoch - dismissed < DISMISS_COOLDOWN_MS) return false
        return true
    }

    private fun measureFeatures(): NudgeFeatures {
        val dwells = LongArray(window.size) { window[it].dwellMs }.apply { sort() }
        val size = dwells.size
        val median = if (size == 0) {
            0f
        } else if (size % 2 == 1) {
            dwells[size / 2] / 1000f
        } else {
            (dwells[size / 2 - 1] + dwells[size / 2]) / 2000f
        }
        val skip = if (size == 0) 0f else dwells.count { it < SKIP_MS }.toFloat() / size
        val watch = if (size == 0) 0f else dwells.count { it >= WATCH_MS }.toFloat() / size

        val first = window.firstOrNull()
        val last = window.lastOrNull()
        val span = if (first == null || last == null) {
            0L
        } else {
            (last.endEpoch - first.startEpoch).coerceAtLeast(0L)
        }
        val fallback = window.sumOf { it.dwellMs }
        val covered = if (span > 0L) span else fallback
        val rpm = if (covered <= 0L) 0f else size * 60_000f / covered

        return NudgeFeatures(
            medianDwellS = median,
            skipShare = skip,
            watchShare = watch,
            reelsPerMinute = rpm,
            windowSpanMs = covered,
            windowSize = size
        )
    }

    private fun probability(x: FloatArray, coldStart: Boolean): Float {
        val med = standardise(x[0], 0, coldStart)
        val skip = standardise(x[1], 1, coldStart)
        val watch = standardise(x[2], 2, coldStart)
        val rpm = standardise(x[3], 3, coldStart)
        val z = COEFF_BIAS +
            COEFF_MED * med +
            COEFF_SKIP * skip +
            COEFF_WATCH * watch +
            COEFF_RPM * rpm
        val clamped = z.coerceIn(-30.0, 30.0)
        return (1.0 / (1.0 + exp(-clamped))).toFloat()
    }

    private fun standardise(value: Float, index: Int, coldStart: Boolean): Float {
        val mean = if (coldStart) GLOBAL_MU[index] else mu[index]
        val sd = if (coldStart) GLOBAL_SD[index] else sqrt(variance[index]).coerceAtLeast(SD_FLOOR)
        return (value - mean) / sd
    }

    private fun updateBaseline(x: FloatArray) {
        for (i in 0 until FEATURE_COUNT) {
            val previous = mu[i]
            val delta = x[i] - previous
            mu[i] = previous + EWMA_ALPHA * delta
            variance[i] = (1f - EWMA_ALPHA) * (variance[i] + EWMA_ALPHA * delta * delta)
        }
        baselineCount++
    }

    private fun contextLine(features: NudgeFeatures): String {
        val minutes = ((features.windowSpanMs / 60_000.0).roundToInt()).coerceAtLeast(1)
        return when {
            features.skipShare >= 0.6f -> "Short skips for $minutes min"
            features.reelsPerMinute >= 20f -> "Fast scrolling for $minutes min"
            features.watchShare <= 0.2f -> "Mostly quick glances for $minutes min"
            else -> "Auto-scrolling for $minutes min"
        }
    }

    fun snapshot(): Snapshot = synchronized(lock) {
        Snapshot(
            mu = mu.toList(),
            variance = variance.toList(),
            baselineCount = baselineCount,
            enterStreak = enterStreak,
            exitStreak = exitStreak,
            state = state.name,
            lastDismissEpoch = lastDismissEpoch,
            nudgesShown = nudgesShown,
            lastSessionId = lastSessionId,
            window = window.toList(),
            lastP = lastP,
            lastFeatures = lastFeatures?.let {
                listOf(
                    it.medianDwellS,
                    it.skipShare,
                    it.watchShare,
                    it.reelsPerMinute
                )
            }.orEmpty()
        )
    }

    fun toJson(): String = gson.toJson(snapshot())

    fun modelState(): ModelStateEntity {
        val snap = snapshot()
        return ModelStateEntity(
            key = STATE_KEY,
            version = MODEL_VERSION,
            weightsJson = gson.toJson(snap),
            muJson = gson.toJson(snap.mu),
            sdJson = gson.toJson(snap.variance.map { sqrt(it) }),
            banditJson = "{}",
            samples = snap.baselineCount,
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
        if (snapshot.mu.size != FEATURE_COUNT || snapshot.variance.size != FEATURE_COUNT) return

        synchronized(lock) {
            for (i in 0 until FEATURE_COUNT) {
                mu[i] = snapshot.mu[i]
                variance[i] = snapshot.variance[i].coerceAtLeast(0f)
            }
            baselineCount = snapshot.baselineCount.coerceAtLeast(0)
            enterStreak = snapshot.enterStreak.coerceAtLeast(0)
            exitStreak = snapshot.exitStreak.coerceAtLeast(0)
            state = NudgeState.entries.firstOrNull { it.name == snapshot.state } ?: NudgeState.CALM
            lastDismissEpoch = snapshot.lastDismissEpoch
            nudgesShown = snapshot.nudgesShown.coerceAtLeast(0)
            lastSessionId = snapshot.lastSessionId
            lastP = snapshot.lastP
            lastFeatures = snapshot.lastFeatures.takeIf { it.size == FEATURE_COUNT }?.let {
                NudgeFeatures(it[0], it[1], it[2], it[3], 0L, snapshot.window.size)
            }
            window.clear()
            snapshot.window.takeLast(WINDOW_SIZE).forEach { window.addLast(it) }
        }
    }

    companion object {
        const val STATE_KEY = "detector"
        const val MODEL_VERSION = 1

        const val SKIP_MS = 2_000L
        const val WATCH_MS = 5_000L
        const val WINDOW_SIZE = 15
        const val EWMA_ALPHA = 0.05f
        const val COLD_START_REELS = 40
        const val ENTER_THRESHOLD = 0.65f
        const val ENTER_REELS = 2
        const val EXIT_THRESHOLD = 0.45f
        const val EXIT_REELS = 3
        const val MAX_NUDGES_PER_SESSION = 3
        const val DISMISS_COOLDOWN_MS = 20L * 60L * 1000L
        const val MIN_SESSION_REELS = 8
        const val MIN_SESSION_AGE_MS = 60_000L

        private const val FEATURE_COUNT = 4
        private const val SD_FLOOR = 1e-3f

        // z = 6.569 - 0.431*zMed - 5.637*zSkip - 4.988*zWatch + 2.485*zRpm
        private const val COEFF_BIAS = 6.569
        private const val COEFF_MED = -0.431
        private const val COEFF_SKIP = -5.637
        private const val COEFF_WATCH = -4.988
        private const val COEFF_RPM = 2.485

        val GLOBAL_MU = floatArrayOf(1.325f, 0.413f, 0.267f, 20.65f)
        val GLOBAL_SD = floatArrayOf(0.496f, 0.242f, 0.208f, 21.19f)

        private val GLOBAL_VARIANCE = FloatArray(GLOBAL_SD.size) {
            GLOBAL_SD[it] * GLOBAL_SD[it]
        }
    }
}
