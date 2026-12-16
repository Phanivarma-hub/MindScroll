package com.dynobyte.mindscroll.decide

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class MindyLanguage {
    EN,
    HINGLISH,
    HI,
    TE;

    companion object {
        fun fromPref(raw: String): MindyLanguage = when {
            raw.contains("Hinglish", ignoreCase = true) -> HINGLISH
            raw.equals("Hindi", ignoreCase = true) -> HI
            raw.contains("Telugu", ignoreCase = true) || raw.contains("Tenglish", ignoreCase = true) -> TE
            else -> EN
        }
    }
}

enum class MindyTone {
    SUPPORTIVE,
    SARCASTIC,
    MINIMAL;

    companion object {
        fun fromPref(raw: String, humorEnabled: Boolean = true): MindyTone {
            if (!humorEnabled) return MINIMAL
            return when {
                raw.equals("Sarcastic", ignoreCase = true) -> SARCASTIC
                raw.equals("Minimal", ignoreCase = true) -> MINIMAL
                else -> SUPPORTIVE
            }
        }
    }
}

enum class NudgePace(
    val breakOfferEveryReels: Int,
    val notNowBackoffReels: Int,
    val allowedMoments: Set<Int>
) {
    GENTLE(
        breakOfferEveryReels = 15,
        notNowBackoffReels = 20,
        allowedMoments = setOf(2, 5, 6, 9, 10)
    ),
    BALANCED(
        breakOfferEveryReels = 10,
        notNowBackoffReels = 10,
        allowedMoments = setOf(1, 2, 3, 4, 5, 6, 7, 9, 10)
    ),
    PROACTIVE(
        breakOfferEveryReels = 7,
        notNowBackoffReels = 5,
        allowedMoments = (1..10).toSet()
    );

    fun allows(moment: NudgeMoment): Boolean = moment.number in allowedMoments

    companion object {
        fun fromPref(raw: String): NudgePace = when {
            raw.equals("Gentle", ignoreCase = true) -> GENTLE
            raw.equals("Proactive", ignoreCase = true) -> PROACTIVE
            else -> BALANCED
        }
    }
}

enum class NudgeMoment(val number: Int) {
    FIRST_CHECK_IN(1),
    BREAK_OFFER(2),
    RAPID_SKIPS(3),
    TWENTY_REELS(4),
    THIRTY_PLUS_REELS(5),
    LATE_NIGHT(6),
    NEARING_TARGET(7),
    OVER_TARGET(8),
    BACK_FROM_BREAK(9),
    NOT_NOW_TAPPED(10)
}

enum class HomeCopyState(val number: Int) {
    SETUP_INCOMPLETE(1),
    FRESH_MORNING(2),
    LOW_USAGE_ON_TRACK(3),
    MIDDAY_HALFWAY(4),
    NEARLY_THERE(5),
    OVER_TARGET(6),
    EVENING_INTACT(7),
    LATE_NIGHT_BREACH(8),
    STREAK_3_PLUS(9),
    COMEBACK_HEAVY_DAY(10)
}

/**
 * Pure-Kotlin catalog of all custom Nudge (10 moments) and Home screen (10 states) lines across
 * English, Hinglish, Hindi, and Telugu (Tenglish), plus Gentle/Balanced/Proactive pace rules.
 */
object MindyCopyCatalog {

    private val TIME_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

    private val AFFIX_MOMENTS = setOf(
        NudgeMoment.BREAK_OFFER,
        NudgeMoment.TWENTY_REELS,
        NudgeMoment.THIRTY_PLUS_REELS
    )

    fun formatClockTime(epochMs: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zoneId).toLocalTime().format(TIME_FORMATTER)

    fun resolveHomeState(
        setupComplete: Boolean,
        hasAnyTodayData: Boolean,
        usedMs: Long,
        targetMs: Long,
        lateNightHasData: Boolean,
        streakDays: Int,
        yesterdayMs: Long,
        currentHour: Int
    ): HomeCopyState {
        if (!setupComplete) return HomeCopyState.SETUP_INCOMPLETE
        if (lateNightHasData) return HomeCopyState.LATE_NIGHT_BREACH
        if (targetMs > 0L && usedMs > targetMs) return HomeCopyState.OVER_TARGET
        if (targetMs > 0L && usedMs >= (targetMs * 80L) / 100L) return HomeCopyState.NEARLY_THERE
        if (targetMs > 0L && usedMs >= (targetMs * 50L) / 100L) return HomeCopyState.MIDDAY_HALFWAY

        if (!hasAnyTodayData) {
            return when {
                targetMs > 0L && yesterdayMs > targetMs -> HomeCopyState.COMEBACK_HEAVY_DAY
                streakDays >= 3 && currentHour >= 12 -> HomeCopyState.STREAK_3_PLUS
                else -> HomeCopyState.FRESH_MORNING
            }
        }

        return when {
            streakDays >= 3 -> HomeCopyState.STREAK_3_PLUS
            currentHour >= 18 && !lateNightHasData -> HomeCopyState.EVENING_INTACT
            targetMs > 0L && yesterdayMs > targetMs && usedMs < (targetMs * 25L) / 100L ->
                HomeCopyState.COMEBACK_HEAVY_DAY
            else -> HomeCopyState.LOW_USAGE_ON_TRACK
        }
    }

    fun nudgeLine(
        moment: NudgeMoment,
        language: String,
        personality: String,
        pace: String,
        humorEnabled: Boolean = true,
        reelCount: Int = 0,
        displayName: String = "",
        timeLabel: String = "",
        reclaimedMinutes: Int = 5
    ): String {
        val lang = MindyLanguage.fromPref(language)
        val tone = MindyTone.fromPref(personality, humorEnabled)
        val resolvedPace = NudgePace.fromPref(pace)
        val template = nudgeLinesFor(lang, tone)[moment.number - 1]
        val formatted = formatPlaceholders(
            template = template,
            n = reelCount.coerceAtLeast(0),
            name = displayName,
            time = timeLabel,
            m = reclaimedMinutes.coerceAtLeast(1),
            b = resolvedPace.notNowBackoffReels
        )
        return applyAffix(formatted, moment, lang, resolvedPace)
    }

    fun homeLine(
        state: HomeCopyState,
        language: String,
        personality: String,
        humorEnabled: Boolean = true,
        countValue: Int = 0,
        displayName: String = "",
        timeLabel: String = ""
    ): String {
        val lang = MindyLanguage.fromPref(language)
        val tone = MindyTone.fromPref(personality, humorEnabled)
        val template = homeLinesFor(lang, tone)[state.number - 1]
        return formatPlaceholders(
            template = template,
            n = countValue.coerceAtLeast(0),
            name = displayName,
            time = timeLabel,
            m = 0,
            b = 0
        )
    }

    fun applyAffix(
        text: String,
        moment: NudgeMoment,
        language: MindyLanguage,
        pace: NudgePace
    ): String {
        if (moment !in AFFIX_MOMENTS) return text
        return when (pace) {
            NudgePace.GENTLE -> {
                val prefix = when (language) {
                    MindyLanguage.EN -> "No rush \u2014 "
                    MindyLanguage.HINGLISH -> "Aaram se \u2014 "
                    MindyLanguage.HI -> "\u0906\u0930\u093e\u092e \u0938\u0947 \u2014 "
                    MindyLanguage.TE -> "Aaramga \u2014 "
                }
                prefix + text
            }
            NudgePace.BALANCED -> text
            NudgePace.PROACTIVE -> {
                val suffix = when (language) {
                    MindyLanguage.EN -> " Phone down, 5 min. Go."
                    MindyLanguage.HINGLISH -> " Abhi 5 min, phone neeche."
                    MindyLanguage.HI -> " \u0905\u092d\u0940 5 \u092e\u093f\u0928\u091f, \u092b\u093c\u094b\u0928 \u0928\u0940\u091a\u0947\u0964"
                    MindyLanguage.TE -> " Ippude 5 min, phone kindha pettu."
                }
                text + suffix
            }
        }
    }

    private fun formatPlaceholders(
        template: String,
        n: Int,
        name: String,
        time: String,
        m: Int,
        b: Int
    ): String {
        var result = template
            .replace("{n}", n.toString())
            .replace("{m}", m.toString())
            .replace("{b}", b.toString())
            .replace("{time}", time.ifBlank { "late" })

        val cleanName = name.trim()
        result = if (cleanName.isNotEmpty()) {
            result.replace("{name}", cleanName)
        } else {
            result
                .replace(", {name}", "")
                .replace(" {name}!", "!")
                .replace(" {name}.", ".")
                .replace(" {name}\u0964", "\u0964")
                .replace(" {name} ", " ")
                .replace("{name}", "")
        }
        return result.trim()
    }

    private fun nudgeLinesFor(lang: MindyLanguage, tone: MindyTone): List<String> = when (lang) {
        MindyLanguage.EN -> when (tone) {
            MindyTone.SUPPORTIVE -> EN_NUDGE_SUPPORTIVE
            MindyTone.SARCASTIC -> EN_NUDGE_SARCASTIC
            MindyTone.MINIMAL -> EN_NUDGE_MINIMAL
        }
        MindyLanguage.HINGLISH -> when (tone) {
            MindyTone.SUPPORTIVE -> HINGLISH_NUDGE_SUPPORTIVE
            MindyTone.SARCASTIC -> HINGLISH_NUDGE_SARCASTIC
            MindyTone.MINIMAL -> HINGLISH_NUDGE_MINIMAL
        }
        MindyLanguage.HI -> when (tone) {
            MindyTone.SUPPORTIVE -> HI_NUDGE_SUPPORTIVE
            MindyTone.SARCASTIC -> HI_NUDGE_SARCASTIC
            MindyTone.MINIMAL -> HI_NUDGE_MINIMAL
        }
        MindyLanguage.TE -> when (tone) {
            MindyTone.SUPPORTIVE -> TE_NUDGE_SUPPORTIVE
            MindyTone.SARCASTIC -> TE_NUDGE_SARCASTIC
            MindyTone.MINIMAL -> TE_NUDGE_MINIMAL
        }
    }

    private fun homeLinesFor(lang: MindyLanguage, tone: MindyTone): List<String> = when (lang) {
        MindyLanguage.EN -> when (tone) {
            MindyTone.SUPPORTIVE -> EN_HOME_SUPPORTIVE
            MindyTone.SARCASTIC -> EN_HOME_SARCASTIC
            MindyTone.MINIMAL -> EN_HOME_MINIMAL
        }
        MindyLanguage.HINGLISH -> when (tone) {
            MindyTone.SUPPORTIVE -> HINGLISH_HOME_SUPPORTIVE
            MindyTone.SARCASTIC -> HINGLISH_HOME_SARCASTIC
            MindyTone.MINIMAL -> HINGLISH_HOME_MINIMAL
        }
        MindyLanguage.HI -> when (tone) {
            MindyTone.SUPPORTIVE -> HI_HOME_SUPPORTIVE
            MindyTone.SARCASTIC -> HI_HOME_SARCASTIC
            MindyTone.MINIMAL -> HI_HOME_MINIMAL
        }
        MindyLanguage.TE -> when (tone) {
            MindyTone.SUPPORTIVE -> TE_HOME_SUPPORTIVE
            MindyTone.SARCASTIC -> TE_HOME_SARCASTIC
            MindyTone.MINIMAL -> TE_HOME_MINIMAL
        }
    }

    // ── ENGLISH NUDGES ────────────────────────────────────────────────────────────────────────

    private val EN_NUDGE_SUPPORTIVE = listOf(
        "{n} reels in, {name}. Just a gentle \"are you still watching?\" from me.",
        "Even \"I can do this all day\" Cap takes breaks. Try 5 minutes?",
        "Red light! Take a breath, then we go again.",
        "{n} reels deep. Inception-level. Time for the kick back to reality?",
        "{n} reels. Yoda says \"do or do not\" \u2014 so let's do a break.",
        "It's late. Winter is coming... and so is your morning. Rest up?",
        "80% of today's target. Finish like Rocky: on your feet, phone down.",
        "Over target today. Plot twist, not the finale. Season 2 starts tomorrow.",
        "You're back! \"Go, Simran, go\" \u2014 you lived a little. +{m} min reclaimed.",
        "Hakuna matata, no worries. I'll check in a bit later."
    )

    private val EN_NUDGE_SARCASTIC = listOf(
        "{n} reels. Cool cool cool. Totally not \"still watching\" territory.",
        "Take a break. Sharma ji's son isn't scrolling right now.",
        "Your thumb is playing Squid Game. Red light, champ.",
        "{n} reels. Inception had fewer layers, and it had a plot.",
        "{n} reels. \"This is fine,\" said the dog, in the burning room.",
        "Nothing good happens at {time}, Cinderella. The carriage is a pumpkin.",
        "Almost at target. Don't pull an Anakin. You were the chosen one!",
        "Over target. Surprised Pikachu face, but we both saw this coming.",
        "Welcome back from the Upside Down. +{m} min saved.",
        "Not now? Fine. I'll be back. In {b} reels."
    )

    private val EN_NUDGE_MINIMAL = listOf(
        "Still watching?",
        "Break. 5 min.",
        "Red light.",
        "Level {n}. Wake up.",
        "This is fine. (It's not.)",
        "Even Batman sleeps.",
        "Almost there.",
        "Over. Reset tomorrow.",
        "Back. +{m} min.",
        "I'll be back."
    )

    // ── HINGLISH NUDGES ───────────────────────────────────────────────────────────────────────

    private val HINGLISH_NUDGE_SUPPORTIVE = listOf(
        "{n} reels ho gaye, {name}. Netflix style sawaal: still watching?",
        "\"Sattar minute\" nahi chahiye, bas 5 min ka break lo. Chak De!",
        "Control Uday, control! Thoda slow karo, thumb ko rest do.",
        "{n} reels! Inception ho gaya. Ab \"kick\" lo aur wapas aao.",
        "Rajini style: ek baar bola, sau baar bola. Break lo, break lo, break lo!",
        "Raat ho gayi. Reels ko bolo: \"O Stree, kal aana.\" Ab so jao.",
        "Target ke kareeb ho. Gully Boy bolta hai: \"Apna time aayega.\" Bas thoda control.",
        "Target cross hua. Koi baat nahi, 12th Fail wala restart kal.",
        "Wapas aa gaye! \"Jaa Simran jaa\", tumne jee li. +{m} min bache.",
        "Koi baat nahi. \"Picture abhi baaki hai mere dost\", {b} reels baad milte hain."
    )

    private val HINGLISH_NUDGE_SARCASTIC = listOf(
        "{n} reels? Bohot hard scroll chal raha hai, bhai.",
        "Break lo na. Sharma ji ka beta abhi reels nahi dekh raha.",
        "Kitne reels the? {n}. Kitne yaad hain? Zero. Slow down.",
        "{n} reels. \"Dekh raha hai Binod?\" Haan, Binod dekh raha hai.",
        "{n} reels. Katappa ne Baahubali ko kyun maara? Reels dekh raha tha.",
        "{time} baje reels? Mogambo khush hua, tumhari neend ke bina.",
        "Risk hai toh ishq hai, par target cross karna risk hai.",
        "Target cross. Don ko pakadna mushkil, target todna aasaan, hai na?",
        "Break se wapas! Sachiv ji bhi impress. +{m} min bache.",
        "\"Not now\"? Theek hai Babu Bhaiya, {b} reels baad phir poochenge."
    )

    private val HINGLISH_NUDGE_MINIMAL = listOf(
        "Still watching?",
        "5 min break. Chak De.",
        "Control Uday control.",
        "{n}. Inception ho gaya.",
        "All is well? Nahi. Break.",
        "So jao. Kal aana.",
        "Target close.",
        "Over. Kal restart.",
        "Wapas. +{m} min.",
        "Picture abhi baaki hai."
    )

    // ── HINDI NUDGES ──────────────────────────────────────────────────────────────────────────

    private val HI_NUDGE_SUPPORTIVE = listOf(
        "{n} रील्स हो गईं, {name}। बड़े-बड़े देशों में ऐसी बातें होती रहती हैं, पर पानी पी लो।",
        "सत्तर मिनट नहीं, बस पाँच मिनट का ब्रेक लो। चक दे वाले जज़्बे से!",
        "ज़रा धीरे! \"कंट्रोल उदय कंट्रोल\", अंगूठे को आराम दो।",
        "{n} रील्स! \"ऑल इज़ वेल\" तब है जब थोड़ा ब्रेक भी हो।",
        "{n} रील्स हो गईं। उठो, पानी पियो, टहल आओ। \"जा सिमरन जा, जी ले अपनी ज़िंदगी।\"",
        "रात हो गई। रील्स से कहो: \"ओ स्त्री, कल आना।\" अब सो जाओ।",
        "टारगेट के करीब हो। \"अपना टाइम आएगा\", बस थोड़ा सब्र।",
        "टारगेट पार हो गया, कोई बात नहीं। \"कल हो ना हो\", आज से नई शुरुआत!",
        "वाह! मोगैंबो खुश हुआ, और हम भी! +{m} मिनट बचे।",
        "कोई बात नहीं। \"पिक्चर अभी बाकी है मेरे दोस्त\", {b} रील्स बाद मिलते हैं।"
    )

    private val HI_NUDGE_SARCASTIC = listOf(
        "{n} रील्स! \"कितने आदमी थे?\" रील्स थीं {n}, याद एक भी नहीं।",
        "ब्रेक ले लो। शर्मा जी का बेटा अभी रील नहीं देख रहा।",
        "इतनी तेज़ स्क्रॉल! शक्तिमान भी गोल-गोल घूमकर चक्कर खा जाए।",
        "{n} रील्स। \"25 दिन में पैसा डबल\", यहाँ 25 मिनट में टाइम गायब।",
        "{n} रील्स। कटप्पा ने बाहुबली को क्यों मारा? शायद रील्स देख रहा था।",
        "रात के {time} बजे रील्स? मोगैंबो खुश हुआ, तुम्हारी नींद के बिना।",
        "टारगेट के पास। \"रिस्क है तो इश्क़ है\", पर टारगेट तोड़ना रिस्क है।",
        "टारगेट पार। डॉन को पकड़ना मुश्किल था, टारगेट तोड़ना आसान, है ना?",
        "ब्रेक से वापसी! सचिव जी भी इम्प्रेस्ड। +{m} मिनट बचे।",
        "\"अभी नहीं\"? ठीक है बाबू भैया, {b} रील्स बाद फिर पूछेंगे।"
    )

    private val HI_NUDGE_MINIMAL = listOf(
        "अभी भी देख रहे हो?",
        "पाँच मिनट का ब्रेक।",
        "कंट्रोल उदय, कंट्रोल।",
        "{n} रील्स। ऑल इज़ वेल?",
        "बस। ब्रेक।",
        "सो जाओ। कल आना।",
        "टारगेट पास है।",
        "पार हो गया। कल रीस्टार्ट।",
        "वापस। +{m} मिनट।",
        "पिक्चर अभी बाकी है।"
    )

    // ── TELUGU (TENGLISH) NUDGES ──────────────────────────────────────────────────────────────

    private val TE_NUDGE_SUPPORTIVE = listOf(
        "{n} reels chusesav, {name}. Netflix laaga nenu adugutunna: still watching?",
        "Naatu Naatu step vesi 5 min break teesuko. Brain ki recharge!",
        "Bujji ki kuda recharge kavali. Nee thumb ki kuda konchem rest ivvu.",
        "{n} reels dhaatesav. Baahubali kuda yuddham madhyalo vishranti teesukunnadu.",
        "{n} reels chusesav. \"All is well\" anukuntunnava? Kaadu, break teesuko.",
        "Raatri {time} ayindi. Reels ki cheppu: \"Repu ra\". Ippudu nidra po.",
        "Target daggara unnav. Eega laaga pattudala tho unte target neede!",
        "Ee roju target dhaatindi, parledu. Repu fresh start. Pushpa laaga \"thaggede le\"!",
        "Baahubali entry laaga thirigi vachesav! +{m} min migilayi.",
        "Parledu. Katappa laaga nee venake untaanu. {b} reels tarvata malli adugutaanu."
    )

    private val TE_NUDGE_SARCASTIC = listOf(
        "{n} reels? Abbo, \"still watching\" territory ki vachesav, {name}.",
        "Break teesuko. Pakkinti abbayi ippudu reels chudatam ledu.",
        "Ee speed ki Thaman BGM kuda saripodu. Aagu ra!",
        "{n} reels. Konchem thikka undi, kaani daaniki lekka undi. Ee scroll ki ledu.",
        "{n} reels. Katappa Baahubali ni enduku champadu? Reels chustunnadu ani!",
        "Raatri {time} ki scroll? Gabbar Singh kuda ee time ki nidra potadu.",
        "Target daggara. Ippudu aagakapothe repu \"naa target ekkada?\" ani adugutav.",
        "Target dhaatesav. Surprised Pikachu face, kaani nenu already expect chesanu.",
        "Break nundi vachesav! Baahubali entry laaga, kaani BGM ledu. +{m} min migilayi.",
        "\"Not now\" anaava? Sare. Terminator laaga: \"I'll be back\", {b} reels lo."
    )

    private val TE_NUDGE_MINIMAL = listOf(
        "Still watching?",
        "5 min break. Naatu Naatu.",
        "Aagu. Aagu.",
        "{n}. Chaalu.",
        "All is well? Kaadu.",
        "Repu ra. Nidra po.",
        "Target daggara.",
        "Dhaatesav. Repu restart.",
        "Thirigi vachesav. +{m} min.",
        "Parledu. Malli kalustaam."
    )

    // ── ENGLISH HOME SCREEN ───────────────────────────────────────────────────────────────────

    private val EN_HOME_SUPPORTIVE = listOf(
        "Finish setup, {name}. Even the Professor's heist needed every piece in place.",
        "Good morning, {name}! Fresh day, zero reels. Main-character energy.",
        "Right on track. This is the good timeline.",
        "Halfway to target. Just keep swimming.",
        "Final boss level: a few reels left to resist. You've got this.",
        "Over target today. Plot twist, not the finale. New season tomorrow.",
        "Evening intact. May the Force (and a full night's sleep) be with you.",
        "It's late. Sleep is the real red pill, {name}.",
        "{n}-day streak! Plus Ultra, {name}. Going beyond.",
        "Heavy day yesterday? New day, new save file. Press start."
    )

    private val EN_HOME_SARCASTIC = listOf(
        "Finish setup. I can't roast what I can't see.",
        "Zero reels this morning? Suspiciously saintly. Check back at noon.",
        "Under target? \"Nah, I'd win.\" Apparently that's you now.",
        "Halfway. One does not simply watch \"just one reel.\"",
        "Close to target. Say my name... \"Break.\"",
        "Over target. Houston, we have a problem.",
        "Evening intact. Look at you, being a functional adult.",
        "Still scrolling at {time}? Even the Joker's in bed.",
        "{n} days in a row. Okay, show-off.",
        "Yesterday: chaos. Today: redemption arc loading..."
    )

    private val EN_HOME_MINIMAL = listOf(
        "Finish setup. Assemble.",
        "Morning, {name}. Press start.",
        "On track. This is the way.",
        "Halfway. Keep swimming.",
        "Almost there.",
        "Houston. Over target.",
        "Evening intact.",
        "Still up? Bed.",
        "{n}-day streak. Jedi.",
        "Restart."
    )

    // ── HINGLISH HOME SCREEN ──────────────────────────────────────────────────────────────────

    private val HINGLISH_HOME_SUPPORTIVE = listOf(
        "Setup poora karo, phir Mission Impossible bhi possible lagega.",
        "Good morning {name}! Naya din, fresh start. Rancho bolta hai: all is well.",
        "Track pe ho! Jab We Met wali Geet ki tarah bolo: \"Main apni favourite hoon.\"",
        "Aadha safar poora. Zindagi Na Milegi Dobara, beech mein ek chhota break banta hai.",
        "Target ke bilkul paas. Pushpa ki tarah \"Thaggede le\", bas thoda aur!",
        "Aaj target cross hua, koi baat nahi. 12th Fail wala restart kal.",
        "Shaam intact! Dil Chahta Hai, aaj aise hi chalta rahe.",
        "{time} ho gaye. Baahubali bhi ladai ke baad soya tha, tum bhi so jao.",
        "{n} din ka streak! Baahubali jaisi shakti, reels ke aage jhukna nahi.",
        "Kal thoda zyada tha. Kal ho na ho, aaj hi fresh start lete hain."
    )

    private val HINGLISH_HOME_SARCASTIC = listOf(
        "Setup finish karo, bina data ke roast bhi adhura lagta hai.",
        "Subah subah 0 reels? Aaj {name} Sharma ji ka beta ban gaya.",
        "Target ke neeche? Bhaukaal! Kitni der chalega?",
        "Aadha target. Time kaun kha gaya? Rasode mein kaun tha? Reels the.",
        "Target ke kareeb. Control Uday control ka time aa gaya.",
        "Target cross! Kitne aadmi the? {n} reels the, sardar.",
        "Shaam safe. Gully Boy: \"Apna time aa gaya.\"",
        "Raat ke {time} baje scroll? Raat ko sirf Stree jaagti hai... aur tum.",
        "{n} din ka streak. Kabhi kabhi lagta hai apun hi bhagwan hai, na?",
        "Kal chaos tha. Aaj Rancho bano. Kaabil bano, kamyabi peeche aayegi."
    )

    private val HINGLISH_HOME_MINIMAL = listOf(
        "Setup poora karo.",
        "Subah. Fresh start.",
        "Track pe. Mast.",
        "Aadha. Chalo.",
        "Bas thoda. Control Uday.",
        "Over. Kal restart.",
        "Shaam safe.",
        "Abhi tak jaag rahe? Kal aana.",
        "{n} din. Jhukega nahi.",
        "Naya din. Restart."
    )

    // ── HINDI HOME SCREEN ─────────────────────────────────────────────────────────────────────

    private val HI_HOME_SUPPORTIVE = listOf(
        "सेटअप पूरा करो, फिर \"मिशन इम्पॉसिबल\" भी पॉसिबल लगेगा।",
        "सुप्रभात {name}! नया दिन है। रैंचो कहता है, \"ऑल इज़ वेल\"।",
        "बिल्कुल सही चल रहे हो! \"मैं अपनी फेवरेट हूँ\" वाली फ़ीलिंग।",
        "आधा सफ़र पूरा। \"ज़िंदगी न मिलेगी दोबारा\", बीच में एक छोटा ब्रेक बनता है।",
        "टारगेट बस पास है। पुष्पा की तरह \"झुकेगा नहीं\"! थोड़ा और।",
        "आज टारगेट पार हुआ, कोई बात नहीं। 12th फेल वाला \"रीस्टार्ट\" कल।",
        "शाम सुरक्षित! \"दिल चाहता है\", आज ऐसे ही चलता रहे।",
        "{time} बज गए। बाहुबली भी जंग के बाद सोया था, तुम भी सो जाओ।",
        "{n} दिन की स्ट्रीक! बाहुबली जैसी ताक़त, रील्स के आगे झुकना नहीं।",
        "कल थोड़ा ज़्यादा था। \"कल हो ना हो\", आज ही नई शुरुआत करते हैं।"
    )

    private val HI_HOME_SARCASTIC = listOf(
        "सेटअप पूरा करो, बिना डेटा के रोस्ट भी अधूरा लगता है।",
        "सुबह-सुबह ज़ीरो रील्स? आज {name} शर्मा जी का बेटा बन गया।",
        "टारगेट के नीचे! भौकाल मचा रहे हो, कितनी देर चलेगा?",
        "आधा टारगेट। टाइम कहाँ गया? \"रसोड़े में कौन था?\" रील्स थीं।",
        "टारगेट पास है। \"कंट्रोल उदय कंट्रोल\" का टाइम आ गया।",
        "टारगेट पार! \"कितने आदमी थे?\" {n} रील्स थीं, सरदार।",
        "शाम सेफ़। \"अपना टाइम आ गया\", गली बॉय गर्व करेगा।",
        "आधी रात को सिर्फ़ \"स्त्री\" जागती है, और तुम।",
        "{n} दिन की स्ट्रीक। \"कभी-कभी लगता है अपुन ही भगवान है\", है ना?",
        "कल अराजकता थी। आज रैंचो बनो: क़ाबिल बनो, कामयाबी पीछे आएगी।"
    )

    private val HI_HOME_MINIMAL = listOf(
        "सेटअप पूरा करो।",
        "सुबह। नई शुरुआत।",
        "ट्रैक पर।",
        "आधा।",
        "बस थोड़ा।",
        "पार। कल रीस्टार्ट।",
        "शाम सेफ़।",
        "अभी जाग रहे हो? सो जाओ।",
        "{n} दिन। झुकेगा नहीं।",
        "नया दिन।"
    )

    // ── TELUGU (TENGLISH) HOME SCREEN ─────────────────────────────────────────────────────────

    private val TE_HOME_SUPPORTIVE = listOf(
        "Setup complete chey, {name}. \"Avengers, assemble\" laaga anni permissions ready avvali.",
        "Good morning {name}! Kotha roju. Ee roju Pokiri laaga alert ga undaam.",
        "Adirindi! Target kinda unnav. \"Kalki\" level focus.",
        "Sagam target ayipoyindi. Neellu thaagi, stretch chey. Hanu-Man laaga fit ga undu!",
        "Target daggara unnav. Pushpa laaga \"thaggede le\", last stretch kuda strong ga.",
        "Ee roju target dhaatindi, parledu. 12th Fail laaga restart, repu malli start.",
        "Saayantram intact! Dookudu laaga nee evening superhit.",
        "{time} ayindi. Magadheera lo 400 ella wait chesaru. Reels ki oka raatri wait cheyyi, nidra po.",
        "{n} rojula streak! Baahubali laaga reels mundu thala vanchaledu.",
        "Ninna konchem ekkuva ayindi, parledu. Kotha roju, kotha save file. Press start!"
    )

    private val TE_HOME_SARCASTIC = listOf(
        "Setup complete chey. Data lekunda roast cheyyadam kuda kashtam.",
        "Udayame zero reels? Pakkinti abbayi laaga maaripoyav, {name}!",
        "Target kinda unnav? \"Nah, I'd win\", Gojo kuda nee fan ayipoyadu.",
        "Sagam target ayipoyindi. Time ni evaru tinnaru? Reels.",
        "Target daggara. Ippudu aagakapothe repu \"naa target ekkada?\" ani adugutav.",
        "Target dhaatesav. Houston, we have a problem. Kaani repu try cheddam.",
        "Saayantram safe. Chusava, functional adult laaga unnav!",
        "Raatri {time}. Ee time lo thirigedi Stree okate. Nuvvu enduku?",
        "{n} rojula streak. \"Adirindi!\" Kaani ego penchukoku, mama.",
        "Ninna chaos. Ee roju redemption arc. Thaman BGM tho start cheddam."
    )

    private val TE_HOME_MINIMAL = listOf(
        "Setup complete chey.",
        "Good morning. Kotha start.",
        "Track lo. Adirindi.",
        "Sagam daaka vachesav.",
        "Konchem inka.",
        "Dhaatesav. Repu restart.",
        "Saayantram safe.",
        "Inka jaagunnava? Nidra po.",
        "{n} rojulu. Thaggede le.",
        "Kotha roju. Restart."
    )
}
