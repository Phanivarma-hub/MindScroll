package com.dynobyte.mindscroll.logo

import com.dynobyte.mindscroll.ui.designsystem.MindyMoodBand
import java.time.Duration
import java.time.ZonedDateTime

/**
 * Pure Kotlin domain contract and policy engine for Mindy's mood-reactive launcher icon.
 * Keeps mapping, daily peak tracking, debounce, break/midnight resets, and foreground deferral
 * isolated from Android PackageManager, DataStore, and WorkManager APIs for deterministic tests.
 */
object DynamicIconAliases {
    private const val ALIAS_PREFIX = "com.dynobyte.mindscroll.icon."

    fun classNameFor(band: MindyMoodBand): String = when (band) {
        MindyMoodBand.CHILL -> "${ALIAS_PREFIX}Chill"
        MindyMoodBand.AWARE -> "${ALIAS_PREFIX}Aware"
        MindyMoodBand.WOBBLY -> "${ALIAS_PREFIX}Wobbly"
        MindyMoodBand.TIRED -> "${ALIAS_PREFIX}Tired"
        MindyMoodBand.OVERWHELMED -> "${ALIAS_PREFIX}Overwhelmed"
    }

    fun bandFromName(raw: String?): MindyMoodBand? =
        raw?.let { name -> MindyMoodBand.entries.firstOrNull { it.name == name } }
}

data class DynamicIconState(
    val enabled: Boolean = true,
    val appliedBand: MindyMoodBand = MindyMoodBand.CHILL,
    val peakBandToday: MindyMoodBand = MindyMoodBand.CHILL,
    val peakDate: String = "",
    val lastSwitchEpochMs: Long = 0L,
    val pendingBand: MindyMoodBand? = null
) {
    /** Effective mood displayed in the in-app Profile preview row. */
    val displayBand: MindyMoodBand
        get() = if (!enabled) MindyMoodBand.CHILL else (pendingBand ?: appliedBand)
}

interface DynamicIconStore {
    suspend fun read(): DynamicIconState
    suspend fun write(state: DynamicIconState)
}

sealed interface AliasSnapshot {
    data class Single(val band: MindyMoodBand) : AliasSnapshot
    data object Invalid : AliasSnapshot
}

interface IconComponentSwitcher {
    fun currentAlias(): AliasSnapshot
    fun applyAlias(target: MindyMoodBand): Boolean
}

class DynamicIconCoordinator(
    private val store: DynamicIconStore,
    private val switcher: IconComponentSwitcher,
    private val debounceMs: Long = DEFAULT_DEBOUNCE_MS
) {

    suspend fun loadState(todayIso: String): DynamicIconState {
        val normalized = rollDateIfNeeded(store.read(), todayIso)
        return normalized
    }

    /**
     * Applies [band] to the launcher icon according to the no-op, 10-minute debounce, and
     * foreground-deferral rules.
     */
    suspend fun apply(
        band: MindyMoodBand,
        bypassDebounce: Boolean = false,
        bypassForegroundDeferral: Boolean = false,
        inForeground: Boolean = false,
        nowEpochMs: Long,
        todayIso: String
    ): DynamicIconState {
        var state = rollDateIfNeeded(store.read(), todayIso)
        if (!state.enabled && band != MindyMoodBand.CHILL) {
            return state
        }
        return transitionToBand(
            state = state,
            target = band,
            bypassDebounce = bypassDebounce,
            bypassForegroundDeferral = bypassForegroundDeferral,
            inForeground = inForeground,
            nowEpochMs = nowEpochMs
        )
    }

    /** Records end-of-session mood and raises today's peak band if higher. */
    suspend fun onReelsSessionEnded(
        sessionBand: MindyMoodBand,
        nowEpochMs: Long,
        todayIso: String,
        inForeground: Boolean
    ): DynamicIconState {
        var state = rollDateIfNeeded(store.read(), todayIso)
        if (!state.enabled) {
            store.write(state)
            return state
        }
        val newPeak = maxOf(state.peakBandToday, sessionBand)
        state = state.copy(peakBandToday = newPeak)
        return transitionToBand(
            state = state,
            target = newPeak,
            bypassDebounce = false,
            bypassForegroundDeferral = false,
            inForeground = inForeground,
            nowEpochMs = nowEpochMs
        )
    }

    /** Completed break resets today's peak to CHILL and bypasses the 10-minute debounce. */
    suspend fun onBreakCompleted(
        nowEpochMs: Long,
        todayIso: String,
        inForeground: Boolean
    ): DynamicIconState {
        var state = rollDateIfNeeded(store.read(), todayIso)
            .copy(peakBandToday = MindyMoodBand.CHILL)
        if (!state.enabled) {
            state = state.copy(pendingBand = null)
            store.write(state)
            return state
        }
        return transitionToBand(
            state = state,
            target = MindyMoodBand.CHILL,
            bypassDebounce = true,
            bypassForegroundDeferral = false,
            inForeground = inForeground,
            nowEpochMs = nowEpochMs
        )
    }

    /** Midnight reset clears today's peak to CHILL and bypasses the 10-minute debounce. */
    suspend fun onMidnightReset(
        nowEpochMs: Long,
        todayIso: String,
        inForeground: Boolean
    ): DynamicIconState {
        val state = store.read().copy(
            peakBandToday = MindyMoodBand.CHILL,
            peakDate = todayIso
        )
        val target = MindyMoodBand.CHILL
        return transitionToBand(
            state = state,
            target = target,
            bypassDebounce = true,
            bypassForegroundDeferral = false,
            inForeground = inForeground,
            nowEpochMs = nowEpochMs
        )
    }

    /**
     * Profile toggle handler. Turning OFF immediately forces CHILL (bypassing debounce and
     * foreground deferral) and prevents further automatic switches while OFF.
     */
    suspend fun setEnabled(
        enabled: Boolean,
        nowEpochMs: Long,
        todayIso: String,
        inForeground: Boolean
    ): DynamicIconState {
        var state = rollDateIfNeeded(store.read(), todayIso)
        if (!enabled) {
            state = state.copy(
                enabled = false,
                peakBandToday = MindyMoodBand.CHILL,
                pendingBand = null
            )
            return transitionToBand(
                state = state,
                target = MindyMoodBand.CHILL,
                bypassDebounce = true,
                bypassForegroundDeferral = true,
                inForeground = inForeground,
                nowEpochMs = nowEpochMs
            )
        }
        state = state.copy(enabled = true)
        return transitionToBand(
            state = state,
            target = state.peakBandToday,
            bypassDebounce = true,
            bypassForegroundDeferral = false,
            inForeground = inForeground,
            nowEpochMs = nowEpochMs
        )
    }

    /**
     * Called on app open / foreground resume: verifies the manifest alias state matches the
     * stored band, immediately repairing invalid (0 or >1 enabled) launcher states and deferring
     * valid single-alias mismatches until MindScroll leaves the foreground.
     */
    suspend fun onAppOpened(
        nowEpochMs: Long,
        todayIso: String,
        inForeground: Boolean
    ): DynamicIconState {
        var state = rollDateIfNeeded(store.read(), todayIso)
        val expected = if (state.enabled) state.peakBandToday else MindyMoodBand.CHILL
        val snapshot = switcher.currentAlias()
        val forceImmediate = snapshot == AliasSnapshot.Invalid
        if (snapshot is AliasSnapshot.Single && snapshot.band == expected) {
            if (state.appliedBand != expected || state.pendingBand != null) {
                state = state.copy(appliedBand = expected, pendingBand = null)
                store.write(state)
            }
            return state
        }
        return transitionToBand(
            state = state,
            target = expected,
            bypassDebounce = forceImmediate || !state.enabled,
            bypassForegroundDeferral = forceImmediate,
            inForeground = inForeground,
            nowEpochMs = nowEpochMs
        )
    }

    /** Flushes any switch that was deferred while MindScroll was in the foreground. */
    suspend fun onAppBackgrounded(
        nowEpochMs: Long,
        todayIso: String
    ): DynamicIconState {
        var state = rollDateIfNeeded(store.read(), todayIso)
        val target = if (!state.enabled) {
            MindyMoodBand.CHILL
        } else {
            state.pendingBand ?: return state
        }
        val bypassDebounce = !state.enabled || target == MindyMoodBand.CHILL && state.peakBandToday == MindyMoodBand.CHILL
        return transitionToBand(
            state = state,
            target = target,
            bypassDebounce = bypassDebounce,
            bypassForegroundDeferral = true,
            inForeground = false,
            nowEpochMs = nowEpochMs
        )
    }

    /** Clears persisted peak/band and resets launcher icon to CHILL (used on full local reset). */
    suspend fun resetAll(nowEpochMs: Long, todayIso: String): DynamicIconState {
        val state = DynamicIconState(
            enabled = true,
            appliedBand = MindyMoodBand.CHILL,
            peakBandToday = MindyMoodBand.CHILL,
            peakDate = todayIso,
            lastSwitchEpochMs = 0L,
            pendingBand = null
        )
        val snapshot = switcher.currentAlias()
        if (snapshot !is AliasSnapshot.Single || snapshot.band != MindyMoodBand.CHILL) {
            switcher.applyAlias(MindyMoodBand.CHILL)
        }
        store.write(state)
        return state
    }

    private suspend fun transitionToBand(
        state: DynamicIconState,
        target: MindyMoodBand,
        bypassDebounce: Boolean,
        bypassForegroundDeferral: Boolean,
        inForeground: Boolean,
        nowEpochMs: Long
    ): DynamicIconState {
        val snapshot = switcher.currentAlias()
        val osMatchesTarget = snapshot is AliasSnapshot.Single && snapshot.band == target
        if (target == state.appliedBand && osMatchesTarget && state.pendingBand == null) {
            store.write(state)
            return state
        }

        val withinDebounce = !bypassDebounce &&
            state.lastSwitchEpochMs > 0L &&
            (nowEpochMs - state.lastSwitchEpochMs) < debounceMs
        if (withinDebounce) {
            val deferred = state.copy(pendingBand = target)
            store.write(deferred)
            return deferred
        }

        if (inForeground && !bypassForegroundDeferral) {
            val deferred = state.copy(pendingBand = target)
            store.write(deferred)
            return deferred
        }

        if (osMatchesTarget) {
            val synced = state.copy(appliedBand = target, pendingBand = null)
            store.write(synced)
            return synced
        }

        val switched = switcher.applyAlias(target)
        val updated = if (switched) {
            state.copy(
                appliedBand = target,
                lastSwitchEpochMs = nowEpochMs,
                pendingBand = null
            )
        } else {
            state
        }
        store.write(updated)
        return updated
    }

    private fun rollDateIfNeeded(state: DynamicIconState, todayIso: String): DynamicIconState {
        if (state.peakDate == todayIso) return state
        val pendingAfterRoll = if (state.peakDate.isNotEmpty() && state.peakBandToday != MindyMoodBand.CHILL) {
            MindyMoodBand.CHILL
        } else {
            state.pendingBand
        }
        return state.copy(
            peakBandToday = MindyMoodBand.CHILL,
            peakDate = todayIso,
            lastSwitchEpochMs = if (state.peakDate.isNotEmpty()) 0L else state.lastSwitchEpochMs,
            pendingBand = pendingAfterRoll
        )
    }

    companion object {
        const val DEFAULT_DEBOUNCE_MS = 10L * 60_000L
    }
}

/** Computes milliseconds from [now] until the next local 00:00:00 (DST-safe). */
fun computeDelayUntilNextMidnightMs(now: ZonedDateTime): Long {
    val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
    return Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1_000L)
}
