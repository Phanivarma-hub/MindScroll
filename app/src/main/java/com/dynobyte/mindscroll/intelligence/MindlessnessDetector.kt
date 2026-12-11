package com.dynobyte.mindscroll.intelligence

import com.dynobyte.mindscroll.data.AppSession
import com.dynobyte.mindscroll.data.LateNightSummary
import com.dynobyte.mindscroll.data.ScrollEvent
import com.dynobyte.mindscroll.data.SessionValidator
import com.dynobyte.mindscroll.data.TodayDashboardSnapshot
import kotlin.math.roundToInt

/**
 * Transparent weighted rule-based Mindless Scroll Score (MSS):
 * `MSS = w1*S + w2*E + w3*L + w4*R + w5*N`
 *
 * Only signals reliably measurable by MindScroll (`S`, `L`, `R`) carry active weights;
 * `E` (low-engagement proxy) and `N` (negative-content streak) stay explicitly disabled (`0.0`).
 */
object MindlessnessDetector {

    private const val WEIGHT_SCROLL_SPEED = 0.35
    private const val WEIGHT_ENGAGEMENT = 0.0
    private const val WEIGHT_LATE_NIGHT = 0.35
    private const val WEIGHT_REPEATED_VISITS = 0.30
    private const val WEIGHT_NEGATIVE_STREAK = 0.0

    private const val DEFAULT_SCROLL_GAP_MS = 2_200L
    private const val MIN_ACTIVE_SCROLL_GAP_MS = 50L
    private const val MAX_ACTIVE_SCROLL_GAP_MS = 30_000L
    private const val SHORT_SESSION_MS = 5L * 60L * 1000L
    private const val FULL_LATE_NIGHT_MS = 60L * 60L * 1000L

    fun evaluate(
        today: TodayDashboardSnapshot,
        todaySessions: List<AppSession>,
        todayScrolls: List<ScrollEvent>,
        lateNight: LateNightSummary,
        baseline: PersonalBaseline
    ): MssResult {
        val factorS = evaluateScrollFactor(today, todayScrolls, baseline)
        val factorE = MssFactor(
            code = "E",
            label = "Low-engagement proxy",
            weight = WEIGHT_ENGAGEMENT,
            normalizedValue = null,
            available = false,
            detail = "Disabled (weight 0): passive feed engagement is not uniformly measurable across apps."
        )
        val factorL = evaluateLateNightFactor(today, lateNight)
        val factorR = evaluateRepeatedVisitsFactor(today, todaySessions)
        val factorN = MssFactor(
            code = "N",
            label = "Negative-content streak",
            weight = WEIGHT_NEGATIVE_STREAK,
            normalizedValue = null,
            available = false,
            detail = "Disabled (weight 0): reliable content sentiment is unavailable until Phase 12."
        )

        val factors = listOf(factorS, factorE, factorL, factorR, factorN)
        val activeFactors = factors.filter { it.available && it.weight > 0.0 && it.normalizedValue != null }
        val activeWeightSum = activeFactors.sumOf { it.weight }

        val hasAnyTodayActivity = today.effectiveTotalDurationMs > 0L ||
            today.sessionCount > 0 ||
            today.reelCount > 0 ||
            today.scrollCount > 0 ||
            lateNight.hasData

        val limitations = buildList {
            add("Factors E (engagement proxy) and N (negative content) are weighted 0 until reliable signals exist.")
            if (baseline.status != BaselineStatus.READY) {
                add("Baseline is ${baseline.status.label.lowercase()} (${baseline.observationDays}/${baseline.requiredDays} days); using default reference thresholds.")
            }
            if (!factorS.available) {
                add("Scroll-speed deviation (S) requires Accessibility scroll events or logged reels today.")
            }
        }

        if (!hasAnyTodayActivity || activeWeightSum <= 0.0) {
            return MssResult(
                score = null,
                band = MssBand.UNAVAILABLE,
                isEstimate = baseline.status != BaselineStatus.READY,
                factors = factors,
                limitations = limitations
            )
        }

        val weightedSum = activeFactors.sumOf { it.weight * (it.normalizedValue ?: 0.0) }
        val score = ((weightedSum / activeWeightSum) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)

        val band = when {
            score <= 33 -> MssBand.CALM
            score <= 66 -> MssBand.MODERATE
            else -> MssBand.HIGH
        }

        return MssResult(
            score = score,
            band = band,
            isEstimate = baseline.status != BaselineStatus.READY,
            factors = factors,
            limitations = limitations
        )
    }

    private fun evaluateScrollFactor(
        today: TodayDashboardSnapshot,
        todayScrolls: List<ScrollEvent>,
        baseline: PersonalBaseline
    ): MssFactor {
        val activeGaps = todayScrolls.mapNotNull { scroll ->
            val gap = scroll.gapMs ?: return@mapNotNull null
            if (gap in MIN_ACTIVE_SCROLL_GAP_MS..MAX_ACTIVE_SCROLL_GAP_MS) gap else null
        }
        val todayGap = PersonalBaselineEngine.medianLong(activeGaps)
        val hasReels = today.reelCount >= 3

        if (todayGap == null && !hasReels) {
            return MssFactor(
                code = "S",
                label = "Scroll pace & quick-skips",
                weight = WEIGHT_SCROLL_SPEED,
                normalizedValue = null,
                available = false,
                detail = "No active scroll-gap or reel pace samples today."
            )
        }

        val speedScore = if (todayGap != null) {
            val referenceGap = (baseline.typicalScrollGapMs ?: DEFAULT_SCROLL_GAP_MS).coerceAtLeast(300L)
            val ratio = referenceGap.toDouble() / todayGap.coerceAtLeast(150L).toDouble()
            // Ratio 1.0 (at baseline) -> ~0.25; ratio >= 2.0 (2x faster) -> 1.0
            ((ratio - 0.7) / 1.3).coerceIn(0.0, 1.0)
        } else {
            null
        }

        val quickSkipScore = if (hasReels) {
            (today.quickSkipCount.toDouble() / today.reelCount.toDouble()).coerceIn(0.0, 1.0)
        } else {
            null
        }

        val combined = when {
            speedScore != null && quickSkipScore != null -> 0.55 * speedScore + 0.45 * quickSkipScore
            speedScore != null -> speedScore
            else -> quickSkipScore ?: 0.0
        }.coerceIn(0.0, 1.0)

        val detailParts = buildList {
            if (todayGap != null) {
                val base = baseline.typicalScrollGapMs ?: DEFAULT_SCROLL_GAP_MS
                add("median gap ${todayGap}ms vs ${base}ms ref")
            }
            if (hasReels) {
                add("${today.quickSkipCount}/${today.reelCount} quick skips")
            }
        }

        return MssFactor(
            code = "S",
            label = "Scroll pace & quick-skips",
            weight = WEIGHT_SCROLL_SPEED,
            normalizedValue = combined,
            available = true,
            detail = detailParts.joinToString("; ")
        )
    }

    private fun evaluateLateNightFactor(
        today: TodayDashboardSnapshot,
        lateNight: LateNightSummary
    ): MssFactor {
        val available = today.effectiveTotalDurationMs > 0L || lateNight.hasData || today.sessionCount > 0
        if (!available) {
            return MssFactor(
                code = "L",
                label = "Late-night usage",
                weight = WEIGHT_LATE_NIGHT,
                normalizedValue = null,
                available = false,
                detail = "No watched activity today."
            )
        }
        val durationComponent = (lateNight.durationMs.toDouble() / FULL_LATE_NIGHT_MS.toDouble())
            .coerceIn(0.0, 1.0)
        val reelBonus = if (lateNight.reelCount >= 10) 0.15 else 0.0
        val normalized = (durationComponent + reelBonus).coerceIn(0.0, 1.0)
        val detail = if (lateNight.hasData) {
            "${lateNight.durationMs / 60_000L}m (${lateNight.reelCount} reels) in bedtime window"
        } else {
            "0m overlap with bedtime window"
        }
        return MssFactor(
            code = "L",
            label = "Late-night usage",
            weight = WEIGHT_LATE_NIGHT,
            normalizedValue = normalized,
            available = true,
            detail = detail
        )
    }

    private fun evaluateRepeatedVisitsFactor(
        today: TodayDashboardSnapshot,
        todaySessions: List<AppSession>
    ): MssFactor {
        val validSessions = todaySessions.mapNotNull { session ->
            val duration = SessionValidator.validSessionDurationMs(session) ?: return@mapNotNull null
            session to duration
        }
        val sessionCount = maxOf(today.sessionCount, validSessions.size)
        if (sessionCount == 0 && today.effectiveTotalDurationMs <= 0L) {
            return MssFactor(
                code = "R",
                label = "Repeated visits",
                weight = WEIGHT_REPEATED_VISITS,
                normalizedValue = null,
                available = false,
                detail = "No closed sessions logged today."
            )
        }

        val countScore = ((sessionCount - 1).coerceAtLeast(0).toDouble() / 9.0).coerceIn(0.0, 1.0)
        val shortBurstCount = validSessions.count { it.second <= SHORT_SESSION_MS }
        val shortShare = if (validSessions.isNotEmpty()) {
            (shortBurstCount.toDouble() / validSessions.size.toDouble()).coerceIn(0.0, 1.0)
        } else {
            0.0
        }
        val normalized = (0.7 * countScore + 0.3 * shortShare).coerceIn(0.0, 1.0)

        return MssFactor(
            code = "R",
            label = "Repeated visits",
            weight = WEIGHT_REPEATED_VISITS,
            normalizedValue = normalized,
            available = true,
            detail = "$sessionCount session(s) today ($shortBurstCount short <=5m)"
        )
    }
}
