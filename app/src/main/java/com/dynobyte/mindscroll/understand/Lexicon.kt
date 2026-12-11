package com.dynobyte.mindscroll.understand

import java.util.Locale
import kotlin.math.abs

/**
 * Port of the topic and UI lists from `tools/mslib.py` and the place list from
 * `tools/02_mine.py`. The lists are the one-time seed; they do not grow on device.
 */
object Lexicon {

    private val UI_BLACKLIST_BASE = setOf(
        "reels", "reel", "friends", "follow", "following", "followers", "translate",
        "translation", "reply", "likes", "like", "liked", "comment", "comments",
        "share", "send", "save", "saved", "views", "view", "story", "stories",
        "unseen", "seen", "more", "watch", "audio", "original", "suggested",
        "sponsored", "explore", "search", "home", "profile", "settings", "message",
        "messages", "threads", "notifications", "activity", "see", "all", "the",
        "and", "for", "you", "your", "with", "this", "that", "from", "was", "are",
        "has", "have", "his", "her", "its", "not", "but", "can", "will", "just",
        "now", "new", "one", "two", "get", "out", "how", "why", "who", "what",
        "when", "where", "him", "she", "they", "them", "our", "their",
        "also", "very", "much", "about", "into", "than", "then", "there", "these",
        "those", "been", "were", "did", "does", "doing", "done", "would", "could",
        "should", "may", "might", "must", "shall", "am", "is", "it", "of", "on",
        "in", "to", "as", "at", "be", "by", "or", "if", "no", "so", "up", "do",
        "an", "we", "he", "us", "my", "me", "go", "got", "off", "own", "too",
        "via", "per", "yet", "yes", "okay", "ok", "hi", "hey", "lol", "omg",
        "wtf", "bruh", "bro", "sir", "madam", "please", "pls", "thanks", "thank",
        "subscribe", "channel", "link", "bio", "dm", "click", "tap", "swipe",
        "video", "videos", "photo", "photos", "image", "clip", "clips", "full",
        "part", "ep", "episode", "series", "watching", "trending",
        "viral", "fyp", "foryou", "foryoupage", "explorepage", "instagood",
        "reelitfeelit", "reelsindia", "instadaily", "photooftheday", "love",
        "instagram", "facebook", "youtube", "whatsapp", "google"
    )

    private val GENERIC = """
        day days others none make made know best content open tag back first group only
        still right left time after before other even three never someone every sent
        explain answer theme single life pro interested followed follow unfollow
        need needs needed want wants many most less least really thing things
        part parts full see seen look looks looking good great bad better worse new old
        big small long short people person man woman boy girl guys dude bro sis
        others day still five four two one day today tomorrow yesterday
        watch watched video videos reel reels comment comments share shared save saved
        today week month year hour minute second minutes seconds
    """.trimIndent().split(Regex("\\s+")).filter { it.isNotBlank() }

    private val TELUGU_FILLER = """
        anthey ayipoindhi ayipoyindhi chese chesadu cheppachu cheppandi cheppadu lope
        thappu edho ani aee adhi emo kadha enti ela unte vachi vellu gurinchi kosam
        kuda matrame chala baga bagundi ledu undi unnaru chesam cheddam ra ro guru
        ga ki ku lu le lo ni nu na tho thone kani kabbati appudu ippudu
        hai naa nee mee vadu valla chudu chusara
    """.trimIndent().split(Regex("\\s+")).filter { it.isNotBlank() }

    val UI_BLACKLIST: Set<String> = UI_BLACKLIST_BASE + GENERIC + TELUGU_FILLER

    val LEXICON: Map<String, List<String>> = linkedMapOf(
        "tech" to listOf(
            "code", "coding", "programming", "programmer", "developer", "software",
            "linux", "cybersecurity", "cyber", "security", "hacker", "hacking",
            "python", "java", "kotlin", "javascript", "devops", "cloud", "docker",
            "git", "github", "react", "nodejs", "database", "server", "api",
            "smartphone", "smartphones", "iphone", "android", "laptop", "computer",
            "gadget", "gadgets", "processor", "chipset", "snapdragon", "motorola",
            "samsung", "oneplus", "xiaomi", "realme", "agentic", "artificial",
            "chatgpt", "robotics", "engineer", "engineering", "technology",
            "nvidia", "amd", "intel", "qualcomm", "macbook", "monitor", "gpu",
            "cpu", "keyboard", "router", "wifi", "display", "camera", "battery",
            "charging", "debugging", "backend", "frontend", "kubernetes",
            "terminal", "commandline", "algorithm", "dataset", "neural"
        ),
        "gaming" to listOf(
            "game", "games", "gaming", "gamer", "gamers", "gameplay", "gta",
            "minecraft", "pubg", "bgmi", "freefire", "valorant", "xbox",
            "playstation", "steam", "simulator", "esports", "fortnite", "clash",
            "callofduty", "godofwar", "spiderman"
        ),
        "food" to listOf(
            "food", "foodie", "recipe", "recipes", "cooking", "cook", "kitchen",
            "biryani", "burger", "pizza", "chicken", "paneer", "dosa", "idli",
            "bajji", "samosa", "sweets", "sweet", "restaurant", "coffee", "tea",
            "breakfast", "lunch", "dinner", "snacks", "streetfood", "eating",
            "tasty", "delicious", "chef", "baking", "cake", "chocolate"
        ),
        "comedy" to listOf(
            "comedy", "funny", "meme", "memes", "jokes", "joke", "laugh",
            "laughter", "prank", "pranks", "roast", "trolling", "standup",
            "sketch", "satire", "humour", "humor"
        ),
        "movies" to listOf(
            "movie", "movies", "film", "films", "trailer", "cinema", "actor",
            "actress", "netflix", "primevideo", "hotstar", "anime", "manga",
            "avengers", "thanos", "marvel", "dc", "doomsday", "review",
            "boxoffice", "teaser", "song", "songs", "music", "beats", "dj",
            "singer", "album", "concert", "melody", "lofi"
        ),
        "news" to listOf(
            "news", "vizag", "visakhapatnam", "beach", "government", "police",
            "accident", "politics", "election", "minister", "weather", "rain",
            "flood", "traffic", "city", "local", "village", "telangana",
            "andhra", "hyderabad", "vijayawada", "guntur", "tirupati"
        ),
        "sports" to listOf(
            "cricket", "kohli", "dhoni", "rohit", "match", "ipl", "football",
            "goals", "gym", "workout", "fitness", "bodybuilding", "cricketlover",
            "batting", "bowling", "worldcup", "olympics", "kabaddi", "badminton"
        ),
        "shopping" to listOf(
            "fashion", "dress", "dresses", "saree", "sarees", "kalamandir",
            "shopping", "offer", "offers", "sale", "discount", "deal", "deals",
            "amazon", "flipkart", "myntra", "meesho", "ajio", "store", "shop",
            "outfit", "style", "makeup", "skincare", "jewellery", "lehenga",
            "kurta", "shirt", "shoes", "watches", "handbag"
        ),
        "study" to listOf(
            "study", "studying", "exam", "exams", "college", "university",
            "semester", "tutorial", "course", "courses", "learn", "learning",
            "jobs", "job", "interview", "resume", "placement", "gate", "jee",
            "neet", "upsc", "ielts", "scholarship", "students", "student",
            "teacher", "school", "notes", "syllabus"
        )
    )

    val WORD_TO_CATEGORIES: Map<String, List<String>> = buildMap {
        LEXICON.forEach { (category, words) ->
            words.forEach { word ->
                put(word, (get(word) ?: emptyList()) + category)
            }
        }
    }

    val ALL_WORDS: Set<String> = WORD_TO_CATEGORIES.keys

    private val LONG_WORDS: List<String> =
        ALL_WORDS.filter { it.length >= 6 }.sorted()

    val PLACES: Set<String> = setOf(
        "vizag", "visakhapatnam", "hyderabad", "vijayawada", "guntur", "tirupati",
        "warangal", "nellore", "kakinada", "rajahmundry", "beach", "city",
        "telangana", "andhra", "bengaluru", "bangalore", "chennai", "mumbai",
        "delhi", "goa"
    )

    private val TOKEN_REGEX = Regex("\\p{L}{3,}")

    /** Lowercase letters only, length >= 3. Digits and symbols act as separators. */
    fun tokens(text: String): List<String> =
        TOKEN_REGEX.findAll(text.lowercase(Locale.ROOT)).map { it.value }.toList()

    fun categoriesOf(word: String): List<String> = WORD_TO_CATEGORIES[word] ?: emptyList()

    fun isLexiconWord(word: String): Boolean = word in ALL_WORDS

    fun isUiBlacklisted(word: String): Boolean = word in UI_BLACKLIST

    /** Edit distance at most one, ported from `mslib.within_one`. */
    fun withinOne(a: String, b: String): Boolean {
        if (a == b) return true
        var left = a
        var right = b
        if (abs(left.length - right.length) > 1) return false
        if (left.length == right.length) {
            var diff = 0
            for (i in left.indices) {
                if (left[i] != right[i]) {
                    diff++
                    if (diff > 1) return false
                }
            }
            return true
        }
        if (left.length > right.length) {
            val swap = left
            left = right
            right = swap
        }
        var i = 0
        var j = 0
        var skipped = false
        while (i < left.length && j < right.length) {
            if (left[i] == right[j]) {
                i++
                j++
                continue
            }
            if (skipped) return false
            skipped = true
            j++
        }
        return true
    }

    /**
     * Returns the lexicon word this token matches, tolerating one OCR edit for tokens
     * of length >= 6. Mirrors `mslib.lexicon_hit`.
     */
    fun lexiconHit(token: String): String? {
        if (token in ALL_WORDS) return token
        if (token.length < 6) return null
        for (word in LONG_WORDS) {
            if (withinOne(token, word)) return word
        }
        return null
    }
}
