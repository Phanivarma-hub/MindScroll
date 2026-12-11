package com.dynobyte.mindscroll.learn

import com.dynobyte.mindscroll.data.ActionEventEntity
import com.dynobyte.mindscroll.data.ModelStateEntity
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.decide.ActionRanker
import com.dynobyte.mindscroll.decide.NudgeDetector
import com.dynobyte.mindscroll.understand.FillerScorer
import com.dynobyte.mindscroll.understand.Lexicon
import com.dynobyte.mindscroll.understand.WordStatsStore
import com.google.gson.Gson
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "MS_LEARN"

enum class TrainTrigger { SESSION, REELS, NIGHTLY }

/**
 * Local-only learning loop.
 *
 * The filler model is refit with the weak labels that already exist in the seed lists
 * (`UI_BLACKLIST` = filler, `WORD_TO_CATEGORIES` = topic). The four detector
 * coefficients never change here; only its EWMA baseline is persisted. Every write is
 * versioned and keeps the previous filler model for a one-step rollback.
 */
class ModelTrainer(
    private val repository: Repository,
    private val stats: WordStatsStore,
    private val filler: FillerScorer,
    private val detector: NudgeDetector,
    private val ranker: ActionRanker,
    private val scope: CoroutineScope
) {

    private data class MaintenanceState(
        val sessionsSeen: Int = 0,
        val lastSessionId: Long = 0L,
        val lastTrainedReels: Int = 0,
        val lastTrainAt: Long = 0L,
        val lastNightlyAt: Long = 0L
    )

    private data class Sample(val x: FloatArray, val y: Int)

    private val gson = Gson()
    private val loadMutex = Mutex()
    private val trainMutex = Mutex()

    @Volatile
    private var loaded = false

    @Volatile
    private var maintenance = MaintenanceState()

    @Volatile
    private var lastNightlyCheckAt = 0L

    private var trainingJob: Job? = null

    val modelVersion: Int get() = filler.version
    val modelSamples: Int get() = filler.samples

    suspend fun ensureLoaded() {
        if (loaded) return
        loadMutex.withLock {
            if (loaded) return
            val state = repository.getModelState(FILLER_KEY)
            if (state != null) {
                val model = runCatching {
                    gson.fromJson(state.weightsJson, FillerScorer.Model::class.java)
                }.getOrNull()
                if (model != null && model.weights.size == FillerScorer.FEATURE_NAMES.size + 1) {
                    filler.applyModel(model)
                }
            }
            val savedMaintenance = repository.getModelState(MAINTENANCE_KEY)?.weightsJson
                ?.let { json ->
                    runCatching { gson.fromJson(json, MaintenanceState::class.java) }.getOrNull()
                }
            if (savedMaintenance != null) maintenance = savedMaintenance
            loaded = true
        }
    }

    /** Counts a distinct reel session and triggers the every-20-sessions refit. */
    suspend fun onSessionSeen(sessionId: Long) {
        ensureLoaded()
        val current = maintenance
        if (sessionId <= 0L || sessionId == current.lastSessionId) return
        val next = current.copy(
            sessionsSeen = current.sessionsSeen + 1,
            lastSessionId = sessionId
        )
        maintenance = next
        persistMaintenance()
        if (next.sessionsSeen % SESSION_TRIGGER == 0) {
            schedule(TrainTrigger.SESSION)
        }
    }

    /** Triggers the every-200-reels refit. Called once per closed digest. */
    suspend fun afterReelClosed() {
        ensureLoaded()
        val state = maintenance
        if (stats.totalReels - state.lastTrainedReels >= REEL_TRIGGER) {
            schedule(TrainTrigger.REELS)
        }
    }

    /**
     * Called from the CollectionService 2-second tick after the caller has confirmed
     * charging + device-idle. The 20-hour gate and the "new data" check live here so
     * the caller stays a simple platform check.
     */
    fun requestNightly() {
        val now = System.currentTimeMillis()
        if (now - lastNightlyCheckAt < NIGHTLY_CHECK_INTERVAL_MS) return
        lastNightlyCheckAt = now
        scope.launch {
            try {
                ensureLoaded()
                val state = maintenance
                if (now - state.lastNightlyAt < NIGHTLY_INTERVAL_MS) return@launch
                if (stats.totalReels <= state.lastTrainedReels) return@launch
                train(TrainTrigger.NIGHTLY, now)
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                DebugLog.e(TAG, "Nightly maintenance failed", t)
            }
        }
    }

    private fun schedule(trigger: TrainTrigger) {
        if (trainingJob?.isActive == true) return
        trainingJob = scope.launch {
            try {
                ensureLoaded()
                train(trigger, System.currentTimeMillis())
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                DebugLog.e(TAG, "Training failed trigger=$trigger", t)
            }
        }
    }

    private suspend fun train(trigger: TrainTrigger, now: Long) {
        trainMutex.withLock {
            val fillerState = repository.getModelState(FILLER_KEY)
            if (fillerState != null && maybeRollback(fillerState, now)) {
                updateMaintenance(now, trigger, trained = true)
                return
            }

            val model = fitFiller(now)
            if (model != null) {
                val previous = filler.currentModel()
                filler.applyModel(model)
                repository.upsertModelState(
                    ModelStateEntity(
                        key = FILLER_KEY,
                        version = model.version,
                        weightsJson = gson.toJson(model),
                        muJson = gson.toJson(model.mu),
                        sdJson = gson.toJson(model.sd),
                        banditJson = "{}",
                        samples = model.samples,
                        updatedAt = model.updatedAt,
                        prevWeightsJson = gson.toJson(previous)
                    )
                )
                DebugLog.i(
                    TAG,
                    "FILLER_REFIT version=${model.version} samples=${model.samples} " +
                        "trigger=$trigger"
                )
            } else {
                DebugLog.w(TAG, "FILLER_REFIT skipped: not enough weak labels")
            }

            // The detector's EWMA/variance and the bandit's explored arms are part of
            // the same versioned snapshot even though their coefficients are fixed.
            repository.upsertModelState(detector.modelState())
            repository.upsertModelState(ranker.modelState())
            updateMaintenance(now, trigger, trained = true)
        }
    }

    /**
     * One-step rollback: if the live model is at least 14 days old and the local tap
     * rate over the last 14 days is more than 20% below the preceding 14 days, restore
     * the model kept in `prevWeightsJson` and stop this training cycle.
     */
    private suspend fun maybeRollback(current: ModelStateEntity, now: Long): Boolean {
        val previousJson = current.prevWeightsJson ?: return false
        if (now - current.updatedAt < ROLLBACK_WINDOW_MS) return false

        val recent = repository.getActionEventsBetween(now - ROLLBACK_WINDOW_MS, now)
        val prior = repository.getActionEventsBetween(
            now - 2 * ROLLBACK_WINDOW_MS,
            now - ROLLBACK_WINDOW_MS
        )
        val recentRate = tapRate(recent)
        val priorRate = tapRate(prior)
        if (recentRate == null || priorRate == null || priorRate <= 0f) return false
        if (recentRate >= priorRate * ROLLBACK_RATIO) return false

        val previous = runCatching {
            gson.fromJson(previousJson, FillerScorer.Model::class.java)
        }.getOrNull() ?: return false
        if (previous.weights.size != FillerScorer.FEATURE_NAMES.size + 1) return false

        filler.applyModel(previous)
        repository.upsertModelState(
            ModelStateEntity(
                key = FILLER_KEY,
                version = previous.version,
                weightsJson = previousJson,
                muJson = gson.toJson(previous.mu),
                sdJson = gson.toJson(previous.sd),
                banditJson = "{}",
                samples = previous.samples,
                updatedAt = now,
                prevWeightsJson = null
            )
        )
        DebugLog.w(
            TAG,
            "FILLER_ROLLBACK recentTapRate=$recentRate priorTapRate=$priorRate"
        )
        return true
    }

    private fun tapRate(events: List<ActionEventEntity>): Float? {
        if (events.size < ROLLBACK_MIN_SAMPLES) return null
        val taps = events.count { it.tappedAt != null }
        return taps.toFloat() / events.size
    }

    private fun fitFiller(now: Long): FillerScorer.Model? {
        val rows = stats.trainingRows()
        if (rows.size < MIN_TRAINING_ROWS) return null

        val featureCount = FillerScorer.FEATURE_NAMES.size
        val mu = FloatArray(featureCount)
        val sd = FloatArray(featureCount)
        for (j in 0 until featureCount) {
            var sum = 0.0
            for ((_, features) in rows) sum += features[j]
            val mean = (sum / rows.size).toFloat()
            mu[j] = mean
            var variance = 0.0
            for ((_, features) in rows) {
                val delta = features[j] - mean
                variance += delta.toDouble() * delta
            }
            val std = sqrt(variance / rows.size).toFloat()
            sd[j] = if (abs(std) < 1e-9f) 1f else std
        }

        val samples = ArrayList<Sample>()
        for ((word, features) in rows) {
            val label = when {
                Lexicon.isUiBlacklisted(word) -> 0
                Lexicon.WORD_TO_CATEGORIES.containsKey(word) -> 1
                else -> continue
            }
            val x = FloatArray(featureCount + 1)
            x[0] = 1f
            for (j in 0 until featureCount) {
                x[j + 1] = (features[j] - mu[j]) / sd[j]
            }
            samples.add(Sample(x, label))
        }
        val positives = samples.count { it.y == 1 }
        val negatives = samples.size - positives
        if (positives == 0 || negatives == 0) return null

        val total = samples.size.toDouble()
        val weightPositive = (total / (2.0 * positives)).toFloat()
        val weightNegative = (total / (2.0 * negatives)).toFloat()
        val weights = FloatArray(featureCount + 1)
        val random = Random(SEED)

        repeat(STEPS) {
            val gradient = FloatArray(weights.size)
            repeat(BATCH_SIZE) {
                val sample = samples[random.nextInt(samples.size)]
                var z = 0.0
                for (j in weights.indices) z += weights[j] * sample.x[j]
                val p = sigmoid(z.toFloat())
                val classWeight = if (sample.y == 1) weightPositive else weightNegative
                val error = classWeight * (p - sample.y) / BATCH_SIZE
                for (j in weights.indices) gradient[j] += error * sample.x[j]
            }
            for (j in weights.indices) weights[j] -= LEARNING_RATE * gradient[j]
        }
        if (weights.any { it.isNaN() || it.isInfinite() }) return null

        val version = filler.currentModel().version + 1
        return FillerScorer.Model(
            version = version,
            weights = weights,
            mu = mu,
            sd = sd,
            samples = samples.size,
            updatedAt = now
        )
    }

    private suspend fun updateMaintenance(now: Long, trigger: TrainTrigger, trained: Boolean) {
        val current = maintenance
        maintenance = current.copy(
            lastTrainedReels = if (trained) stats.totalReels else current.lastTrainedReels,
            lastTrainAt = if (trained) now else current.lastTrainAt,
            lastNightlyAt = if (trigger == TrainTrigger.NIGHTLY) now else current.lastNightlyAt
        )
        persistMaintenance()
    }

    private suspend fun persistMaintenance() {
        try {
            repository.upsertModelState(
                ModelStateEntity(
                    key = MAINTENANCE_KEY,
                    version = 1,
                    weightsJson = gson.toJson(maintenance),
                    muJson = "{}",
                    sdJson = "{}",
                    banditJson = "{}",
                    samples = maintenance.sessionsSeen,
                    updatedAt = System.currentTimeMillis(),
                    prevWeightsJson = null
                )
            )
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            DebugLog.e(TAG, "Failed to persist maintenance state", t)
        }
    }

    private fun sigmoid(z: Float): Float {
        val clamped = z.coerceIn(-30f, 30f)
        return (1.0 / (1.0 + exp(-clamped.toDouble()))).toFloat()
    }

    companion object {
        const val FILLER_KEY = "filler"
        const val MAINTENANCE_KEY = "maintenance"

        // BUILD_PROMPT step 4: 300 mini-batch steps, learning rate 0.6.
        const val STEPS = 300
        const val BATCH_SIZE = 32
        const val LEARNING_RATE = 0.6f
        const val SESSION_TRIGGER = 20
        const val REEL_TRIGGER = 200
        const val MIN_TRAINING_ROWS = 16

        private const val SEED = 0x5EED
        private const val NIGHTLY_INTERVAL_MS = 20L * 60L * 60L * 1000L
        private const val NIGHTLY_CHECK_INTERVAL_MS = 10L * 60L * 1000L
        private const val ROLLBACK_WINDOW_MS = 14L * 24L * 60L * 60L * 1000L
        private const val ROLLBACK_RATIO = 0.8f
        private const val ROLLBACK_MIN_SAMPLES = 10
    }
}
