package com.dynobyte.mindscroll.understand

import com.dynobyte.mindscroll.data.ModelStateEntity
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.WordAuthorEntity
import com.dynobyte.mindscroll.data.WordPairEntity
import com.dynobyte.mindscroll.data.WordStatEntity
import com.google.gson.Gson
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min

/** The cleaner only needs these three facts from the corpus. */
interface WordStatsSource {
    val totalReels: Int
    fun documentFrequency(word: String): Int
    fun isFiller(word: String): Boolean
}

/**
 * Rolling on-device corpus statistics for the nine filler features.
 *
 * The store is loaded once into memory, updated on every closed reel, and flushed to
 * `word_stat`, `word_author`, `word_pair` and `model_state["corpus"]`. It is also used
 * with a null repository by the local dataset replay, so no test-only code path exists.
 *
 * Memory access is guarded by a lock because the nightly refit reads the corpus from
 * a different coroutine than the digest pipeline that writes it. The lock is never
 * held across a database call.
 */
class WordStatsStore(
    private val repository: Repository?,
    private val scorer: FillerScorer
) : WordStatsSource {

    private class Row(
        var df: Int = 0,
        var stayHits: Int = 0,
        var skipHits: Int = 0,
        val users: MutableSet<String> = HashSet(),
        var firstSeen: Long = 0L,
        var lastSeen: Long = 0L,
        var score: Float = 1.0f,
        var decision: String = "keep",
        var modelVersion: Int = 1
    )

    private data class CorpusState(
        val totalReels: Int = 0,
        val totalStay: Int = 0,
        val totalSkip: Int = 0,
        val totalUsers: Int = 1
    )

    private class PersistPayload(
        val stats: List<WordStatEntity>,
        val authors: List<WordAuthorEntity>,
        val pairs: List<WordPairEntity>,
        val corpus: CorpusState
    )

    private val gson = Gson()
    private val lock = Any()
    private val rows = HashMap<String, Row>()
    private val authors = HashMap<String, HashMap<String, Int>>()
    private val pairs = HashMap<String, HashMap<String, Int>>()
    private val dirtyWords = HashSet<String>()
    private val dirtyAuthors = HashSet<Pair<String, String>>()
    private val dirtyPairs = HashSet<Pair<String, String>>()
    private val usersSeen = HashSet<String>()

    @Volatile
    private var totalReelsValue = 0

    @Volatile
    private var totalStayValue = 0

    @Volatile
    private var totalSkipValue = 0

    private val totalUsersValue: Int
        get() = synchronized(lock) { usersSeen.size.coerceAtLeast(1) }

    @Volatile
    private var loaded = false

    @Volatile
    private var loadedRepository = false

    override val totalReels: Int get() = totalReelsValue
    val modelVersion: Int get() = scorer.version
    val modelSamples: Int get() = scorer.samples

    suspend fun ensureLoaded() {
        if (loaded) return
        val repo = repository
        if (repo == null) {
            loaded = true
            return
        }
        val wordRows = repo.loadWordStats()
        val authorRows = repo.loadWordAuthors()
        val pairRows = repo.loadWordPairs()
        val corpus = repo.getModelState(CORPUS_KEY)?.weightsJson?.let { json ->
            runCatching { gson.fromJson(json, CorpusState::class.java) }.getOrNull()
        }

        synchronized(lock) {
            if (loaded) return
            wordRows.forEach { entity ->
                val row = Row(
                    df = entity.df,
                    stayHits = entity.stayHits,
                    skipHits = entity.skipHits,
                    firstSeen = entity.firstSeen,
                    lastSeen = entity.lastSeen,
                    score = entity.score,
                    decision = entity.decision,
                    modelVersion = entity.modelVersion
                )
                if (entity.users > 0) {
                    row.users.add(LOCAL_USER)
                    usersSeen.add(LOCAL_USER)
                }
                rows[entity.word] = row
            }
            authorRows.forEach { entity ->
                authors.getOrPut(entity.word) { HashMap() }[entity.author] = entity.count
            }
            pairRows.forEach { entity ->
                pairs.getOrPut(entity.wordA) { HashMap() }[entity.wordB] = entity.count
                pairs.getOrPut(entity.wordB) { HashMap() }[entity.wordA] = entity.count
            }
            if (corpus != null) {
                totalReelsValue = corpus.totalReels
                totalStayValue = corpus.totalStay
                totalSkipValue = corpus.totalSkip
                if (corpus.totalUsers > 0) usersSeen.add(LOCAL_USER)
            }
            loaded = true
            loadedRepository = true
        }
    }

    override fun documentFrequency(word: String): Int = synchronized(lock) {
        rows[word]?.df ?: 0
    }

    /**
     * Adds one reel to the corpus. `tokens` may include author tokens; they are removed
     * here to match the filler trainer (`03_learn.py` removes the author before counting).
     */
    fun recordReel(
        tokens: List<String>,
        author: String,
        dwellMs: Long,
        clickCount: Int,
        user: String = LOCAL_USER,
        atEpoch: Long = System.currentTimeMillis()
    ) {
        val authorTokens = Lexicon.tokens(author).toSet()
        val toks = tokens.filter { it !in authorTokens }
        val stayed = dwellMs >= STAY_MS || clickCount > 0
        val skipped = dwellMs < SKIP_MS && clickCount == 0

        synchronized(lock) {
            usersSeen.add(user)
            totalReelsValue++
            if (stayed) totalStayValue++
            if (skipped) totalSkipValue++

            val unique = toks.distinct()
            for (token in unique) {
                val row = rows.getOrPut(token) { Row() }
                if (row.df == 0) row.firstSeen = atEpoch
                row.df++
                row.users.add(user)
                row.lastSeen = atEpoch
                if (stayed) row.stayHits++
                if (skipped) row.skipHits++
                dirtyWords.add(token)
            }

            if (author.isNotBlank()) {
                val normalizedAuthor = author.trim().lowercase()
                for (token in unique) {
                    val byAuthor = authors.getOrPut(token) { HashMap() }
                    byAuthor[normalizedAuthor] = (byAuthor[normalizedAuthor] ?: 0) + 1
                    dirtyAuthors.add(token to normalizedAuthor)
                }
            }

            // Cap deduplicated tokens per reel to avoid O(K^2) pair explosions on noisy OCR frames.
            val pairTokens = unique.take(MAX_PAIR_TOKENS)
            for (i in pairTokens.indices) {
                for (j in i + 1 until pairTokens.size) {
                    var a = pairTokens[i]
                    var b = pairTokens[j]
                    if (a == b) continue
                    if (a > b) {
                        val swap = a
                        a = b
                        b = swap
                    }
                    val byPartner = pairs.getOrPut(a) { HashMap() }
                    val updated = (byPartner[b] ?: 0) + 1
                    byPartner[b] = updated
                    pairs.getOrPut(b) { HashMap() }[a] = updated
                    dirtyPairs.add(a to b)
                }
            }
        }
    }

    /** Raw nine features, or null when the word was never seen. */
    fun featureValues(word: String): FloatArray? = synchronized(lock) {
        val row = rows[word] ?: return null
        val n = totalReelsValue.coerceAtLeast(1)
        val df = row.df.coerceAtLeast(1)
        val partners = pairs[word].orEmpty()

        var bestCount = 0
        var bestPmi = -1.0f
        var partnerCount = 0
        for ((partner, count) in partners) {
            if (count < 2) continue
            partnerCount++
            if (count > bestCount) bestCount = count
            val partnerDf = rows[partner]?.df ?: 1
            val pmi = log2((count.toDouble() * n) / (df.toDouble() * partnerDf + 1e-9)).toFloat()
            if (pmi > bestPmi) bestPmi = pmi
        }

        val authorCount = authors[word]?.size ?: 0
        floatArrayOf(
            df.toFloat() / n,
            row.users.size.toFloat() / totalUsersValue,
            min(1.0f, authorCount.toFloat() / df),
            (row.stayHits.toFloat() / df) - (totalStayValue.toFloat() / n),
            (row.skipHits.toFloat() / df) - (totalSkipValue.toFloat() / n),
            bestPmi,
            ln(1.0 + bestCount).toFloat(),
            partnerCount.toFloat() / df,
            ln(1.0 + word.length).toFloat()
        )
    }

    override fun isFiller(word: String): Boolean = synchronized(lock) {
        if (Lexicon.isLexiconWord(word)) return false
        val row = rows[word] ?: return false
        if (row.df < 5) return false
        val features = featureValuesLocked(word) ?: return false
        scorer.isFiller(features, row.df, false)
    }

    fun scoreOf(word: String): Float = synchronized(lock) {
        if (Lexicon.isLexiconWord(word)) return 1.0f
        val row = rows[word] ?: return 1.0f
        if (row.df < 5) return 1.0f
        val features = featureValuesLocked(word) ?: return 1.0f
        scorer.score(features)
    }

    fun trainingRows(): List<Pair<String, FloatArray>> = synchronized(lock) {
        rows.asSequence()
            .filter { it.value.df >= 3 }
            .mapNotNull { (word, _) -> featureValuesLocked(word)?.let { word to it } }
            .toList()
    }

    /** Writes changed word rows plus the corpus totals. No-op for replay stores. */
    suspend fun persist(modelVersion: Int) {
        val repo = repository ?: return
        val payload = synchronized(lock) { buildPayload(modelVersion) } ?: return
        repo.upsertWordStats(payload.stats)
        repo.upsertWordAuthors(payload.authors)
        repo.upsertWordPairs(payload.pairs)
        repo.upsertModelState(
            ModelStateEntity(
                key = CORPUS_KEY,
                version = 1,
                weightsJson = gson.toJson(payload.corpus),
                muJson = "{}",
                sdJson = "{}",
                samples = payload.corpus.totalReels,
                updatedAt = System.currentTimeMillis(),
                prevWeightsJson = null
            )
        )
    }

    /** Nightly prune: remove rows unused for 90 days and their author/pair edges. */
    suspend fun prune(cutoff: Long) {
        val repo = repository ?: return
        val deleted = repo.pruneWordStats(cutoff)
        if (deleted <= 0) return
        synchronized(lock) {
            rows.entries.removeAll { it.value.lastSeen < cutoff }
            val alive = rows.keys
            authors.keys.retainAll(alive)
            pairs.keys.retainAll(alive)
            pairs.values.forEach { partners -> partners.keys.retainAll(alive) }
            dirtyWords.clear()
            dirtyAuthors.clear()
            dirtyPairs.clear()
        }
    }

    /** Must be called while holding [lock]. */
    private fun featureValuesLocked(word: String): FloatArray? {
        val row = rows[word] ?: return null
        val n = totalReelsValue.coerceAtLeast(1)
        val df = row.df.coerceAtLeast(1)
        val partners = pairs[word].orEmpty()

        var bestCount = 0
        var bestPmi = -1.0f
        var partnerCount = 0
        for ((partner, count) in partners) {
            if (count < 2) continue
            partnerCount++
            if (count > bestCount) bestCount = count
            val partnerDf = rows[partner]?.df ?: 1
            val pmi = log2((count.toDouble() * n) / (df.toDouble() * partnerDf + 1e-9)).toFloat()
            if (pmi > bestPmi) bestPmi = pmi
        }

        val authorCount = authors[word]?.size ?: 0
        return floatArrayOf(
            df.toFloat() / n,
            row.users.size.toFloat() / totalUsersValue,
            min(1.0f, authorCount.toFloat() / df),
            (row.stayHits.toFloat() / df) - (totalStayValue.toFloat() / n),
            (row.skipHits.toFloat() / df) - (totalSkipValue.toFloat() / n),
            bestPmi,
            ln(1.0 + bestCount).toFloat(),
            partnerCount.toFloat() / df,
            ln(1.0 + word.length).toFloat()
        )
    }

    /** Must be called while holding [lock]. Returns null when there is nothing dirty. */
    private fun buildPayload(modelVersion: Int): PersistPayload? {
        if (dirtyWords.isEmpty() && dirtyAuthors.isEmpty() && dirtyPairs.isEmpty()) return null
        val stats = ArrayList<WordStatEntity>(dirtyWords.size)
        val authorRows = ArrayList<WordAuthorEntity>(dirtyAuthors.size)
        val pairRows = ArrayList<WordPairEntity>(dirtyPairs.size)

        for (word in dirtyWords) {
            val row = rows[word] ?: continue
            val features = featureValuesLocked(word)
            val score = if (features == null || row.df < 5 || Lexicon.isLexiconWord(word)) {
                1.0f
            } else {
                scorer.score(features)
            }
            val decision = if (
                !Lexicon.isLexiconWord(word) &&
                row.df >= 5 &&
                score < FillerScorer.THRESHOLD
            ) {
                "filler"
            } else {
                "keep"
            }
            row.score = score
            row.decision = decision
            row.modelVersion = modelVersion
            stats.add(
                WordStatEntity(
                    word = word,
                    df = row.df,
                    stayHits = row.stayHits,
                    skipHits = row.skipHits,
                    users = row.users.size,
                    firstSeen = row.firstSeen,
                    lastSeen = row.lastSeen,
                    score = score,
                    decision = decision,
                    modelVersion = modelVersion
                )
            )
        }

        for ((word, author) in dirtyAuthors) {
            val count = authors[word]?.get(author) ?: continue
            authorRows.add(WordAuthorEntity(word = word, author = author, count = count))
        }

        for ((a, b) in dirtyPairs) {
            val count = pairs[a]?.get(b) ?: continue
            pairRows.add(WordPairEntity(wordA = a, wordB = b, count = count))
        }

        dirtyWords.clear()
        dirtyAuthors.clear()
        dirtyPairs.clear()
        return PersistPayload(
            stats = stats,
            authors = authorRows,
            pairs = pairRows,
            corpus = CorpusState(
                totalReels = totalReelsValue,
                totalStay = totalStayValue,
                totalSkip = totalSkipValue,
                totalUsers = usersSeen.size.coerceAtLeast(1)
            )
        )
    }

    companion object {
        const val STAY_MS = 5_000L
        const val SKIP_MS = 2_000L
        const val CORPUS_KEY = "corpus"
        const val LOCAL_USER = "local"
        private const val MAX_PAIR_TOKENS = 40
    }
}
