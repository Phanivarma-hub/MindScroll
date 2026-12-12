package com.dynobyte.mindscroll.debug

import com.dynobyte.mindscroll.decide.NudgeDetector
import com.dynobyte.mindscroll.decide.NudgeFacts
import com.dynobyte.mindscroll.decide.NudgeState
import com.dynobyte.mindscroll.understand.FillerScorer
import com.dynobyte.mindscroll.understand.Lexicon
import com.dynobyte.mindscroll.understand.TextCleaner
import com.dynobyte.mindscroll.understand.WordStatsStore
import com.dynobyte.mindscroll.understand.buildDigestFromLines
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName

data class ReplaySession(
    val file: String,
    val user: String,
    val label: String,
    val reels: Int,
    val reachedWatching: Boolean,
    val maxP: Float,
    val finalState: String,
    val nudgesDue: Int
)

data class ReplaySummary(
    val rows: Int,
    val skippedLines: Int,
    val users: List<String>,
    val topPhrasesByUser: Map<String, List<String>>,
    val sessions: List<ReplaySession>,
    val doomedWatching: Int,
    val engagedWatching: Int
)

/**
 * In-memory replay of `analysis/reels.jsonl`.
 *
 * The file is read through the user-picked SAF URI, never through a file path. No
 * row is persisted and no network or new permission is involved. The same cleaner,
 * digest builder and detector classes used on device run here, with one global
 * corpus so the result is comparable to `tools/02_mine.py`.
 */
object DatasetReplay {

    private const val TOP_PHRASES = 8
    private const val MIN_PHRASE_COUNT = 2

    private data class Row(
        @SerializedName("file") val file: String = "",
        @SerializedName("user") val user: String = "",
        @SerializedName("label") val label: String = "",
        @SerializedName("reel_id") val reelId: Long = 0L,
        @SerializedName("author") val author: String = "",
        @SerializedName("dwell_ms") val dwellMs: Long = 0L,
        @SerializedName("comments_open") val commentsOpen: Boolean = false,
        @SerializedName("clicks") val clicks: Int = 0,
        @SerializedName("start") val start: Long = 0L,
        @SerializedName("end") val end: Long = 0L,
        @SerializedName("raw_text") val rawText: String = ""
    )

    fun run(jsonl: String): ReplaySummary {
        val gson = Gson()
        val rows = ArrayList<Row>()
        var skipped = 0
        for (line in jsonl.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val row = try {
                gson.fromJson(trimmed, Row::class.java)
            } catch (_: Throwable) {
                null
            }
            if (row == null || row.user.isBlank() || row.file.isBlank()) {
                skipped++
            } else {
                rows.add(row)
            }
        }
        require(rows.isNotEmpty()) { "No usable rows in the selected file." }

        val filler = FillerScorer()
        val stats = WordStatsStore(repository = null, scorer = filler)
        val cleaner = TextCleaner(stats)
        rows.sortWith(compareBy(Row::user, Row::start))

        // Pass 1: build the global corpus exactly as stage 2/3 do before cleaning.
        for (row in rows) {
            stats.recordReel(
                tokens = Lexicon.tokens(row.rawText),
                author = row.author,
                dwellMs = row.dwellMs,
                clickCount = row.clicks,
                user = row.user,
                atEpoch = row.start
            )
        }

        // Pass 2: digest every reel and collect per-user adjacent bigrams.
        val phraseCounts = LinkedHashMap<String, HashMap<String, Int>>()
        for (row in rows) {
            buildDigestFromLines(
                stats = stats,
                cleaner = cleaner,
                lines = listOf(row.rawText),
                author = row.author,
                reelId = row.reelId,
                dwellMs = row.dwellMs,
                clickCount = row.clicks,
                commentsOpened = row.commentsOpen
            )

            val words = cleaner.clean(listOf(row.rawText), row.author).words
            val byUser = phraseCounts.getOrPut(row.user) { HashMap() }
            for (i in 0 until words.size - 1) {
                val phrase = "${words[i]} ${words[i + 1]}"
                byUser[phrase] = (byUser[phrase] ?: 0) + 1
            }
        }

        val topPhrases = phraseCounts.mapValues { (_, counts) ->
            counts.entries
                .filter { it.value >= MIN_PHRASE_COUNT }
                .sortedWith(
                    compareByDescending<Map.Entry<String, Int>> {
                        it.value * (1.0 + 0.5 * it.key.substringBefore(' ').length)
                    }.thenByDescending { it.value }
                )
                .take(TOP_PHRASES)
                .map { it.key }
        }

        val sessions = rows.groupBy { it.file }
            .toSortedMap()
            .map { (file, sessionRows) ->
                replaySession(file, sessionRows)
            }

        return ReplaySummary(
            rows = rows.size,
            skippedLines = skipped,
            users = rows.map { it.user }.distinct().sorted(),
            topPhrasesByUser = topPhrases.toSortedMap(),
            sessions = sessions,
            doomedWatching = sessions.count { it.label == "DOOMED" && it.reachedWatching },
            engagedWatching = sessions.count { it.label == "ENGAGED" && it.reachedWatching }
        )
    }

    private fun replaySession(file: String, rows: List<Row>): ReplaySession {
        val detector = NudgeDetector()
        val sessionId = file.hashCode().toLong()
        val ordered = rows.sortedBy { it.start }
        val firstStart = ordered.firstOrNull()?.start ?: 0L
        var maxP = 0f
        var reached = false
        var nudgesDue = 0

        ordered.forEachIndexed { index, row ->
            val facts = NudgeFacts(
                sessionId = sessionId,
                sessionReelCount = index + 1,
                sessionAgeMs = (row.end - firstStart).coerceAtLeast(0L),
                commentsOpen = row.commentsOpen,
                watchedApp = true
            )
            val update = detector.ingest(row.dwellMs, row.end, facts)
            maxP = maxOf(maxP, update.p)
            if (update.state != NudgeState.CALM) reached = true
            if (update.nudgeDue) nudgesDue++
        }

        return ReplaySession(
            file = file,
            user = ordered.firstOrNull()?.user.orEmpty(),
            label = ordered.firstOrNull()?.label.orEmpty(),
            reels = ordered.size,
            reachedWatching = reached,
            maxP = maxP,
            finalState = detector.state.name,
            nudgesDue = nudgesDue
        )
    }
}
