package com.dynobyte.mindscroll.overlay

import com.dynobyte.mindscroll.decide.Recommendation
import com.dynobyte.mindscroll.ui.designsystem.MindyStrings
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure-Kotlin helpers mapping offline break activities and session stats to the P2 break card UI.
 */
object BreakCardHelper {

    const val PROP_WALK = 0
    const val PROP_WATER = 1
    const val PROP_READ = 2
    const val PROP_MUSIC = 3
    const val PROP_JOURNAL = 4
    const val PROP_MESSAGE = 5
    const val PROP_CUSTOM = 6

    /**
     * Maps Goals offline swap ideas and recommendation text to Rive `BreakMindy.prop` (`0..6`).
     */
    fun mapActivityToBreakProp(activityText: String): Int {
        val text = activityText.trim().lowercase(Locale.ROOT)
        return when {
            containsAny(text, "walk", "stroll", "outside", "fresh air", "steps", "run") -> PROP_WALK
            containsAny(text, "water", "hydrate", "drink", "tea", "coffee", "stretch") -> PROP_WATER
            containsAny(text, "read", "book", "page", "article", "chapter") -> PROP_READ
            containsAny(text, "music", "song", "listen", "playlist", "podcast", "hum", "audio") -> PROP_MUSIC
            containsAny(text, "journal", "write", "sketch", "doodle", "note", "notes", "desk") -> PROP_JOURNAL
            containsAny(text, "message", "friend", "call", "text", "chat", "family") -> PROP_MESSAGE
            else -> PROP_CUSTOM
        }
    }

    /** Returns a single non-duplicated suggestion headline preserving the Groq recommendation text. */
    fun titleForRecommendation(recommendation: Recommendation): String {
        val act = recommendation.activity.trim()
        val msg = recommendation.message.trim()
        return act.ifEmpty { msg }.ifEmpty { "Step away for a quick breather" }
    }

    /** Formats real-data break trigger reason ("30 reels in 14 min"). */
    fun formatReason(reels: Int, elapsedMs: Long, language: String): String {
        val safeReels = reels.coerceAtLeast(1)
        val minutes = (elapsedMs.coerceAtLeast(60_000L) / 60_000f).roundToInt().coerceAtLeast(1)
        return MindyStrings.breakReason(safeReels, minutes, language)
    }

    private fun containsAny(haystack: String, vararg tokens: String): Boolean =
        tokens.any { token -> haystack.contains(token) }
}
