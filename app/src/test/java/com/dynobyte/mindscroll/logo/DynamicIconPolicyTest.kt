package com.dynobyte.mindscroll.logo

import android.content.pm.PackageManager
import com.dynobyte.mindscroll.ui.designsystem.MindyMoodBand
import com.dynobyte.mindscroll.ui.designsystem.computeMoodBand
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicIconPolicyTest {

    private class FakeDynamicIconStore(
        var current: DynamicIconState = DynamicIconState(peakDate = TODAY)
    ) : DynamicIconStore {
        override suspend fun read(): DynamicIconState = current
        override suspend fun write(state: DynamicIconState) {
            current = state
        }
    }

    private class FakeIconComponentSwitcher(
        initialSnapshot: AliasSnapshot = AliasSnapshot.Single(MindyMoodBand.CHILL)
    ) : IconComponentSwitcher {
        var snapshot: AliasSnapshot = initialSnapshot
        val appliedBands = mutableListOf<MindyMoodBand>()

        override fun currentAlias(): AliasSnapshot = snapshot

        override fun applyAlias(target: MindyMoodBand): Boolean {
            appliedBands.add(target)
            snapshot = AliasSnapshot.Single(target)
            return true
        }
    }

    @Test
    fun moodToAliasMapping_coversAllFiveBandsUniquely() {
        val aliases = MindyMoodBand.entries.map { DynamicIconAliases.classNameFor(it) }
        assertEquals(5, aliases.toSet().size)
        assertEquals("com.dynobyte.mindscroll.icon.Chill", DynamicIconAliases.classNameFor(MindyMoodBand.CHILL))
        assertEquals("com.dynobyte.mindscroll.icon.Aware", DynamicIconAliases.classNameFor(MindyMoodBand.AWARE))
        assertEquals("com.dynobyte.mindscroll.icon.Wobbly", DynamicIconAliases.classNameFor(MindyMoodBand.WOBBLY))
        assertEquals("com.dynobyte.mindscroll.icon.Tired", DynamicIconAliases.classNameFor(MindyMoodBand.TIRED))
        assertEquals(
            "com.dynobyte.mindscroll.icon.Overwhelmed",
            DynamicIconAliases.classNameFor(MindyMoodBand.OVERWHELMED)
        )
        assertEquals(MindyMoodBand.CHILL, computeMoodBand(0, 0f))
        assertEquals(MindyMoodBand.AWARE, computeMoodBand(5, 0f))
        assertEquals(MindyMoodBand.WOBBLY, computeMoodBand(10, 0f))
        assertEquals(MindyMoodBand.TIRED, computeMoodBand(20, 0f))
        assertEquals(MindyMoodBand.OVERWHELMED, computeMoodBand(30, 0f))
    }

    @Test
    fun defaultComponentState_resolvesEnabledOnlyForChill() {
        assertTrue(
            AndroidIconComponentSwitcher.isAliasEnabled(
                MindyMoodBand.CHILL,
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            )
        )
        assertEquals(
            false,
            AndroidIconComponentSwitcher.isAliasEnabled(
                MindyMoodBand.AWARE,
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            )
        )
        assertTrue(
            AndroidIconComponentSwitcher.isAliasEnabled(
                MindyMoodBand.TIRED,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            )
        )
        assertEquals(
            false,
            AndroidIconComponentSwitcher.isAliasEnabled(
                MindyMoodBand.CHILL,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            )
        )
    }

    @Test
    fun debounce_blocksRepeatSwitchWithinTenMinutesAndAllowsAfter() = runBlocking {
        val store = FakeDynamicIconStore()
        val switcher = FakeIconComponentSwitcher()
        val coordinator = DynamicIconCoordinator(store, switcher)

        val t0 = 1_000_000_000L
        // First switch succeeds immediately (background Reels session ended)
        val afterFirst = coordinator.onReelsSessionEnded(
            sessionBand = MindyMoodBand.AWARE,
            nowEpochMs = t0,
            todayIso = TODAY,
            inForeground = false
        )
        assertEquals(MindyMoodBand.AWARE, afterFirst.appliedBand)
        assertEquals(listOf(MindyMoodBand.AWARE), switcher.appliedBands)

        // Second higher session 4 minutes later raises peakBandToday and defers switch
        val tPlus4m = t0 + 4L * 60_000L
        val debounced = coordinator.onReelsSessionEnded(
            sessionBand = MindyMoodBand.WOBBLY,
            nowEpochMs = tPlus4m,
            todayIso = TODAY,
            inForeground = false
        )
        assertEquals(MindyMoodBand.AWARE, debounced.appliedBand)
        assertEquals(MindyMoodBand.WOBBLY, debounced.peakBandToday)
        assertEquals(MindyMoodBand.WOBBLY, debounced.pendingBand)
        assertEquals(1, switcher.appliedBands.size)

        // Lower subsequent session never lowers peakBandToday
        val tPlus6m = t0 + 6L * 60_000L
        val lowerSession = coordinator.onReelsSessionEnded(
            sessionBand = MindyMoodBand.CHILL,
            nowEpochMs = tPlus6m,
            todayIso = TODAY,
            inForeground = false
        )
        assertEquals(MindyMoodBand.WOBBLY, lowerSession.peakBandToday)
        assertEquals(1, switcher.appliedBands.size)

        // After 10 minutes elapse, deferred peak applies cleanly
        val tPlus11m = t0 + 11L * 60_000L
        val applied = coordinator.onReelsSessionEnded(
            sessionBand = MindyMoodBand.CHILL,
            nowEpochMs = tPlus11m,
            todayIso = TODAY,
            inForeground = false
        )
        assertEquals(MindyMoodBand.WOBBLY, applied.appliedBand)
        assertNull(applied.pendingBand)
        assertEquals(listOf(MindyMoodBand.AWARE, MindyMoodBand.WOBBLY), switcher.appliedBands)
    }

    @Test
    fun midnightReset_bypassesDebounceAndResetsPeakToChill() = runBlocking {
        val t0 = 1_000_000_000L
        val store = FakeDynamicIconStore(
            DynamicIconState(
                enabled = true,
                appliedBand = MindyMoodBand.OVERWHELMED,
                peakBandToday = MindyMoodBand.OVERWHELMED,
                peakDate = TODAY,
                lastSwitchEpochMs = t0
            )
        )
        val switcher = FakeIconComponentSwitcher(AliasSnapshot.Single(MindyMoodBand.OVERWHELMED))
        val coordinator = DynamicIconCoordinator(store, switcher)

        // Midnight reset only 2 minutes after last switch still resets immediately
        val reset = coordinator.onMidnightReset(
            nowEpochMs = t0 + 2L * 60_000L,
            todayIso = TOMORROW,
            inForeground = false
        )
        assertEquals(MindyMoodBand.CHILL, reset.appliedBand)
        assertEquals(MindyMoodBand.CHILL, reset.peakBandToday)
        assertEquals(TOMORROW, reset.peakDate)
        assertEquals(listOf(MindyMoodBand.CHILL), switcher.appliedBands)

        // Verify DST-safe local midnight delay calculation
        val now = ZonedDateTime.of(2026, 12, 16, 23, 45, 0, 0, ZoneId.of("UTC"))
        assertEquals(15L * 60_000L, computeDelayUntilNextMidnightMs(now))
    }

    @Test
    fun completedBreak_bypassesDebounceResetsToChillAndTracksFreshPostBreakPeak() = runBlocking {
        val t0 = 1_000_000_000L
        val store = FakeDynamicIconStore(
            DynamicIconState(
                enabled = true,
                appliedBand = MindyMoodBand.TIRED,
                peakBandToday = MindyMoodBand.TIRED,
                peakDate = TODAY,
                lastSwitchEpochMs = t0
            )
        )
        val switcher = FakeIconComponentSwitcher(AliasSnapshot.Single(MindyMoodBand.TIRED))
        val coordinator = DynamicIconCoordinator(store, switcher)

        // Break completes 3 minutes after TIRED switch -> bypasses 10-min debounce
        val afterBreak = coordinator.onBreakCompleted(
            nowEpochMs = t0 + 3L * 60_000L,
            todayIso = TODAY,
            inForeground = false
        )
        assertEquals(MindyMoodBand.CHILL, afterBreak.appliedBand)
        assertEquals(MindyMoodBand.CHILL, afterBreak.peakBandToday)
        assertEquals(listOf(MindyMoodBand.CHILL), switcher.appliedBands)

        // Subsequent session later (>10 min later) starts from fresh post-break CHILL baseline
        val laterSession = coordinator.onReelsSessionEnded(
            sessionBand = MindyMoodBand.AWARE,
            nowEpochMs = t0 + 20L * 60_000L,
            todayIso = TODAY,
            inForeground = false
        )
        assertEquals(MindyMoodBand.AWARE, laterSession.peakBandToday)
        assertEquals(MindyMoodBand.AWARE, laterSession.appliedBand)
    }

    @Test
    fun toggleOff_immediatelyResetsToChillEvenInForegroundAndBlocksSwitches() = runBlocking {
        val t0 = 1_000_000_000L
        val store = FakeDynamicIconStore(
            DynamicIconState(
                enabled = true,
                appliedBand = MindyMoodBand.WOBBLY,
                peakBandToday = MindyMoodBand.WOBBLY,
                peakDate = TODAY,
                lastSwitchEpochMs = t0
            )
        )
        val switcher = FakeIconComponentSwitcher(AliasSnapshot.Single(MindyMoodBand.WOBBLY))
        val coordinator = DynamicIconCoordinator(store, switcher)

        // User toggles OFF while inside Profile (inForeground = true) and within 10-min debounce
        val disabled = coordinator.setEnabled(
            enabled = false,
            nowEpochMs = t0 + 60_000L,
            todayIso = TODAY,
            inForeground = true
        )
        assertEquals(false, disabled.enabled)
        assertEquals(MindyMoodBand.CHILL, disabled.appliedBand)
        assertEquals(MindyMoodBand.CHILL, disabled.peakBandToday)
        assertEquals(MindyMoodBand.CHILL, disabled.displayBand)
        assertEquals(listOf(MindyMoodBand.CHILL), switcher.appliedBands)

        // Subsequent sessions while OFF do not switch icon away from CHILL
        val afterSessionWhileOff = coordinator.onReelsSessionEnded(
            sessionBand = MindyMoodBand.OVERWHELMED,
            nowEpochMs = t0 + 30L * 60_000L,
            todayIso = TODAY,
            inForeground = false
        )
        assertEquals(MindyMoodBand.CHILL, afterSessionWhileOff.appliedBand)
        assertEquals(1, switcher.appliedBands.size)
    }

    @Test
    fun foregroundSwitch_defersUntilAppBackgrounded() = runBlocking {
        val t0 = 1_000_000_000L
        val store = FakeDynamicIconStore(
            DynamicIconState(
                enabled = true,
                appliedBand = MindyMoodBand.CHILL,
                peakBandToday = MindyMoodBand.AWARE,
                peakDate = TODAY
            )
        )
        val switcher = FakeIconComponentSwitcher(AliasSnapshot.Single(MindyMoodBand.CHILL))
        val coordinator = DynamicIconCoordinator(store, switcher)

        val opened = coordinator.onAppOpened(
            nowEpochMs = t0,
            todayIso = TODAY,
            inForeground = true
        )
        assertEquals(MindyMoodBand.CHILL, opened.appliedBand)
        assertEquals(MindyMoodBand.AWARE, opened.pendingBand)
        assertEquals(MindyMoodBand.AWARE, opened.displayBand)
        assertTrue(switcher.appliedBands.isEmpty())

        val backgrounded = coordinator.onAppBackgrounded(
            nowEpochMs = t0 + 5_000L,
            todayIso = TODAY
        )
        assertEquals(MindyMoodBand.AWARE, backgrounded.appliedBand)
        assertNull(backgrounded.pendingBand)
        assertEquals(listOf(MindyMoodBand.AWARE), switcher.appliedBands)
    }

    private companion object {
        const val TODAY = "2026-12-16"
        const val TOMORROW = "2026-12-17"
    }
}
