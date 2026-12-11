package com.dynobyte.mindscroll.understand

/**
 * Seven-stage cleaner, ported from `tools/02_mine.py`.
 *
 * On device the corpus is causal, so stage 4 is skipped until there are at least 20
 * reels of history. Without that guard the very first reel would be "at least 25% of
 * this user's reels" for every one of its own words and the digest would always be empty.
 * The percentage rule itself is exactly the shipped 25%.
 */
class TextCleaner(
    private val stats: WordStatsSource
) {

    fun clean(raw: List<String>, author: String): CleanResult {
        val tokens = raw.flatMap { Lexicon.tokens(it) }
        val authorTokens = Lexicon.tokens(author).toSet()
        val dropped = LinkedHashMap<String, Int>()
        val kept = ArrayList<String>(tokens.size)

        fun drop(reason: String) {
            dropped[reason] = (dropped[reason] ?: 0) + 1
        }

        val corpusReady = stats.totalReels >= MIN_CORPUS_REELS
        val stopThreshold = stats.totalReels * CORPUS_STOP_SHARE

        for (token in tokens) {
            // 1. lowercase, letters only, length >= 3 is already guaranteed by the tokenizer.
            // 2. the author is not content.
            if (token in authorTokens) {
                drop("author_name")
                continue
            }
            // 3. Instagram UI text and the Telugu/Hindi grammar seed.
            if (Lexicon.isUiBlacklisted(token)) {
                drop("ui_word")
                continue
            }
            // 4. a word on >= 25% of this user's reels says nothing about a topic.
            if (
                corpusReady &&
                token.length < LONG_CORPUS_STOP_GUARD &&
                !Lexicon.isLexiconWord(token) &&
                stats.documentFrequency(token).toFloat() >= stopThreshold
            ) {
                drop("corpus_stop")
                continue
            }
            // 5. repair one-edit OCR typos against a long lexicon word.
            var word = token
            val hit = Lexicon.lexiconHit(token)
            if (hit != null && hit != token) {
                drop("ocr_typo_fixed")
                word = hit
            }
            // 6. a word seen on only one reel is usually OCR noise.
            if (!Lexicon.isLexiconWord(word) && stats.documentFrequency(word) < MIN_DF) {
                drop("one_reel_only")
                continue
            }
            // 7. learned filler. The scorer itself enforces the df >= 5 floor.
            if (!Lexicon.isLexiconWord(word) && stats.isFiller(word)) {
                drop("learned_filler")
                continue
            }
            kept.add(word)
        }

        return CleanResult(words = kept, dropped = dropped)
    }

    companion object {
        const val CORPUS_STOP_SHARE = 0.25f
        const val MIN_DF = 2
        const val MIN_CORPUS_REELS = 20

        /** `02_mine.py` never stops a word of 12+ letters; long words name things. */
        const val LONG_CORPUS_STOP_GUARD = 12
    }
}
