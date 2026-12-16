package com.dynobyte.mindscroll.util

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import androidx.annotation.RawRes
import com.dynobyte.mindscroll.R
import com.dynobyte.mindscroll.debug.DebugLog
import java.util.Collections
import java.util.EnumMap
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLongArray

/**
 * Semantic sound cues backed by CC0 audio assets from Kenney
 * (`kenney-ui-audio` and `kenney-interface-sounds`, https://kenney.nl).
 */
enum class SoundCue(
    @RawRes val rawResId: Int,
    val baseVolume: Float,
    val minIntervalMs: Long,
    val priority: Int = 1
) {
    TAP_PRIMARY(R.raw.sfx_tap_primary, baseVolume = 0.50f, minIntervalMs = 45L),
    TAP_SOFT(R.raw.sfx_tap_soft, baseVolume = 0.34f, minIntervalMs = 45L),
    TAB_SELECT(R.raw.sfx_tab_select, baseVolume = 0.45f, minIntervalMs = 55L),
    CHIP_SELECT(R.raw.sfx_chip_select, baseVolume = 0.48f, minIntervalMs = 45L),
    TOGGLE_ON(R.raw.sfx_toggle_on, baseVolume = 0.50f, minIntervalMs = 60L),
    TOGGLE_OFF(R.raw.sfx_toggle_off, baseVolume = 0.46f, minIntervalMs = 60L),
    TICK(R.raw.sfx_tick, baseVolume = 0.32f, minIntervalMs = 42L),
    BACK(R.raw.sfx_back, baseVolume = 0.44f, minIntervalMs = 55L),
    SHEET_OPEN(R.raw.sfx_sheet_open, baseVolume = 0.50f, minIntervalMs = 120L),
    SHEET_CLOSE(R.raw.sfx_sheet_close, baseVolume = 0.46f, minIntervalMs = 120L),
    MINDY_POKE(R.raw.sfx_mindy_poke, baseVolume = 0.58f, minIntervalMs = 90L),
    NUDGE_APPEAR(R.raw.sfx_nudge_appear, baseVolume = 0.68f, minIntervalMs = 250L, priority = 2),
    NUDGE_READY(R.raw.sfx_nudge_ready, baseVolume = 0.62f, minIntervalMs = 250L, priority = 2),
    RECOMMENDATION_APPEAR(R.raw.sfx_recommendation_appear, baseVolume = 0.65f, minIntervalMs = 250L, priority = 2),
    CONFIRM(R.raw.sfx_confirm, baseVolume = 0.64f, minIntervalMs = 160L, priority = 2),
    CELEBRATE(R.raw.sfx_celebrate, baseVolume = 0.72f, minIntervalMs = 300L, priority = 3),
    ALERT_SOFT(R.raw.sfx_alert_soft, baseVolume = 0.58f, minIntervalMs = 250L, priority = 2)
}

/**
 * Low-latency `SoundPool` playback controller for MindScroll UI, Mindy interactions, nudges,
 * recommendations, and rewards. Respects the user's in-app preference as well as system
 * silent/vibrate/DND states, debounces rapid triggers, and degrades silently on load/play errors.
 */
object SoundEffects {
    private const val TAG = "MS_SFX"
    private const val MAX_STREAMS = 4

    private val initialized = AtomicBoolean(false)
    private val soundIds = Collections.synchronizedMap(EnumMap<SoundCue, Int>(SoundCue::class.java))
    private val loadedSampleIds = ConcurrentHashMap.newKeySet<Int>()
    private val lastPlayedAtMs = AtomicLongArray(SoundCue.entries.size)

    @Volatile
    private var soundPool: SoundPool? = null

    @Volatile
    private var audioManager: AudioManager? = null

    @Volatile
    private var notificationManager: NotificationManager? = null

    fun init(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val pool = SoundPool.Builder()
                .setMaxStreams(MAX_STREAMS)
                .setAudioAttributes(attrs)
                .build()
            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    loadedSampleIds.add(sampleId)
                }
            }
            SoundCue.entries.forEach { cue ->
                val sampleId = pool.load(appContext, cue.rawResId, 1)
                if (sampleId > 0) {
                    soundIds[cue] = sampleId
                }
            }
            soundPool = pool
        } catch (t: Throwable) {
            soundPool = null
            DebugLog.w(TAG, "SoundPool init skipped: ${t.message ?: t.javaClass.simpleName}")
        }
    }

    fun play(
        cue: SoundCue,
        volumeScale: Float = 1f,
        pitch: Float = 1f
    ) {
        if (!AppPrefs.soundEffectsEnabled.value) return
        playInternal(cue, volumeScale, pitch)
    }

    /**
     * Plays the toggle transition cue even when turning sound effects OFF so the user hears
     * immediate confirmation of the switch action.
     */
    fun playSoundSettingChanged(enabled: Boolean) {
        if (enabled) {
            playInternal(SoundCue.TOGGLE_ON, volumeScale = 1f, pitch = 1f)
        } else {
            playInternal(SoundCue.TOGGLE_OFF, volumeScale = 1f, pitch = 1f)
        }
    }

    private fun playInternal(
        cue: SoundCue,
        volumeScale: Float,
        pitch: Float
    ) {
        val pool = soundPool ?: return
        if (isSystemMutedOrRestricted()) return

        val sampleId = soundIds[cue] ?: return
        if (!loadedSampleIds.contains(sampleId)) return

        val now = SystemClock.elapsedRealtime()
        val prev = lastPlayedAtMs.get(cue.ordinal)
        if (prev > 0L && now - prev < cue.minIntervalMs) return
        if (!lastPlayedAtMs.compareAndSet(cue.ordinal, prev, now)) return

        val volume = (cue.baseVolume * volumeScale).coerceIn(0f, 1f)
        if (volume <= 0f) return
        val safePitch = pitch.coerceIn(0.5f, 2.0f)

        try {
            pool.play(sampleId, volume, volume, cue.priority, 0, safePitch)
        } catch (_: Throwable) {
            // Silently ignore transient AudioTrack / SoundPool errors.
        }
    }

    private fun isSystemMutedOrRestricted(): Boolean {
        val am = audioManager
        if (am != null) {
            try {
                if (am.ringerMode != AudioManager.RINGER_MODE_NORMAL) return true
                if (am.isStreamMute(AudioManager.STREAM_SYSTEM)) return true
                if (am.getStreamVolume(AudioManager.STREAM_SYSTEM) <= 0) return true
            } catch (_: Throwable) {
                return true
            }
        }

        val nm = notificationManager
        if (nm != null) {
            try {
                val filter = nm.currentInterruptionFilter
                if (filter == NotificationManager.INTERRUPTION_FILTER_NONE ||
                    filter == NotificationManager.INTERRUPTION_FILTER_ALARMS
                ) {
                    return true
                }
            } catch (_: Throwable) {
                // Ignore DND inspection errors on restricted profiles.
            }
        }
        return false
    }
}
