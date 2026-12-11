package com.dynobyte.mindscroll.understand

import kotlin.math.abs
import kotlin.math.exp

/**
 * Nine-feature logistic filler model.
 *
 * The default weights and standardisation are copied from `analysis/learn_report.json`
 * (trained on 620 reels). They are never guessed or retuned on device; the nightly /
 * 200-reel refit writes a new version that keeps the previous one for rollback.
 */
class FillerScorer {

    data class Model(
        val version: Int,
        val weights: FloatArray,
        val mu: FloatArray,
        val sd: FloatArray,
        val samples: Int,
        val updatedAt: Long
    )

    companion object {
        const val THRESHOLD = 0.5f

        /** Feature order used by `tools/03_learn.py`. */
        val FEATURE_NAMES = listOf(
            "spread_reels",
            "spread_users",
            "author_spread",
            "stay_lift",
            "skip_lift",
            "pair_pmi",
            "pair_repeat",
            "partner_breadth",
            "log_len"
        )

        // bias + weights, in FEATURE_NAMES order.
        val DEFAULT_WEIGHTS = floatArrayOf(
            -0.353f,
            -4.702f,
            -0.421f,
            -0.81f,
            -0.949f,
            0.13f,
            0.43f,
            -0.107f,
            -0.259f,
            0.962f
        )

        val DEFAULT_MU = floatArrayOf(
            0.022f,
            0.6487f,
            0.7372f,
            0.1254f,
            -0.1257f,
            8.4207f,
            2.3809f,
            9.2207f,
            1.7947f
        )

        val DEFAULT_SD = floatArrayOf(
            0.1018f,
            0.255f,
            0.2443f,
            0.2883f,
            0.2444f,
            1.3978f,
            0.8157f,
            12.7654f,
            0.2964f
        )

        fun defaultModel(): Model = Model(
            version = 1,
            weights = DEFAULT_WEIGHTS.copyOf(),
            mu = DEFAULT_MU.copyOf(),
            sd = DEFAULT_SD.copyOf(),
            samples = 0,
            updatedAt = 0L
        )
    }

    @Volatile
    private var model: Model = defaultModel()

    val version: Int get() = model.version
    val samples: Int get() = model.samples

    fun currentModel(): Model = model

    fun applyModel(newModel: Model) {
        model = newModel
    }

    /** Raw nine features, standardised with the shipped (or refit) norm. */
    fun score(features: FloatArray): Float {
        require(features.size == FEATURE_NAMES.size) {
            "expected ${FEATURE_NAMES.size} filler features, got ${features.size}"
        }
        val snapshot = model
        var z = snapshot.weights[0].toDouble()
        for (i in 0 until FEATURE_NAMES.size) {
            val sd = snapshot.sd[i].toDouble().let { if (abs(it) < 1e-9) 1.0 else it }
            z += snapshot.weights[i + 1] * ((features[i] - snapshot.mu[i]) / sd)
        }
        val clamped = z.coerceIn(-30.0, 30.0)
        return (1.0 / (1.0 + exp(-clamped))).toFloat()
    }

    /**
     * Filler decision. The floor rule is absolute: a word seen on fewer than five reels
     * is never given the filler decision, no matter what the model says.
     */
    fun isFiller(features: FloatArray, df: Int, isLexiconWord: Boolean): Boolean {
        if (isLexiconWord) return false
        if (df < 5) return false
        return score(features) < THRESHOLD
    }
}
