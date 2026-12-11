package com.dynobyte.mindscroll.data

import kotlin.random.Random

enum class ExitMomentKind(val label: String) {
    MEME("Roast"),
    QUOTE("Reality check"),
    REDIRECT("Snap out")
}

enum class ExitMomentMood {
    HAPPY,
    PROUD,
    CURIOUS,
    UNIMPRESSED,
    SLEEPY,
    EXCITED,
    ROAST,
    DISAPPOINTED
}

data class ExitMomentItem(
    val id: String,
    val kind: ExitMomentKind,
    val language: String,
    val headline: String,
    val body: String,
    val translationOrNote: String? = null,
    val tone: String = "Sarcastic",
    val isHumorous: Boolean = false,
    val mood: ExitMomentMood = ExitMomentMood.ROAST
)

/**
 * Curated offline-first Exit Moment library and preference-aware selector.
 * Runs completely locally without network calls or external asset dependencies.
 */
object ExitMomentSelector {

    val supportedLanguages: List<String> = listOf(
        "English",
        "English + Hinglish",
        "Hindi",
        "Telugu",
        "Tamil"
    )

    private val curatedItems: List<ExitMomentItem> = listOf(
        // English — No-mercy Roasts
        ExitMomentItem(
            id = "en_roast_1",
            kind = ExitMomentKind.MEME,
            language = "English",
            headline = "So… that was your 5-year plan?",
            body = "You scrolled past 40 strangers making iced coffee while your actual goals sat on read.",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.DISAPPOINTED
        ),
        ExitMomentItem(
            id = "en_roast_2",
            kind = ExitMomentKind.MEME,
            language = "English",
            headline = "Wait — you’re actually leaving?",
            body = "Closed the app like you achieved enlightenment, when we both know you'll reopen it in 11 seconds.",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.ROAST
        ),
        ExitMomentItem(
            id = "en_roast_3",
            kind = ExitMomentKind.MEME,
            language = "English",
            headline = "Thumb marathon champion of nothing",
            body = "Even your phone battery is judging the life choices that led to that 45-minute scroll spiral.",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.UNIMPRESSED
        ),
        ExitMomentItem(
            id = "en_roast_4",
            kind = ExitMomentKind.MEME,
            language = "English",
            headline = "Did that last reel fix your life yet?",
            body = "Checking in before you open another app just to avoid staring at your own thoughts for 10 seconds.",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.DISAPPOINTED
        ),

        // English — Calm (used when humor is toggled off)
        ExitMomentItem(
            id = "en_quote_1",
            kind = ExitMomentKind.QUOTE,
            language = "English",
            headline = "Attention is your real currency",
            body = "Step back from the feed intentionally. Give the next ten minutes to something real.",
            tone = "Supportive",
            isHumorous = false,
            mood = ExitMomentMood.PROUD
        ),
        ExitMomentItem(
            id = "en_quote_2",
            kind = ExitMomentKind.QUOTE,
            language = "English",
            headline = "Quiet check-in",
            body = "Pause. Unclench your jaw. Drop your shoulders. Decide if you even want to pick the phone back up.",
            tone = "Minimal",
            isHumorous = false,
            mood = ExitMomentMood.SLEEPY
        ),

        // English + Hinglish — No-mercy Roasts
        ExitMomentItem(
            id = "hg_roast_1",
            kind = ExitMomentKind.MEME,
            language = "English + Hinglish",
            headline = "Tujhe dekh ke genuinely disappoint hua",
            body = "Itni der reels ghoomne ke baad kya ukhad liya? Sapne bade aur willpower 2%?",
            translationOrNote = "Gen-Z Hindi-English reality check: huge dreams, 2% willpower?",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.DISAPPOINTED
        ),
        ExitMomentItem(
            id = "hg_roast_2",
            kind = ExitMomentKind.MEME,
            language = "English + Hinglish",
            headline = "Bas ek aur reel bolke din kha gaya",
            body = "Ab phone band karne ka drama mat kar — 15 second baad wapas kholega na?",
            translationOrNote = "Stopped mid-day saying 'one last reel'—don't pretend you won't reopen it in 15s.",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.ROAST
        ),
        ExitMomentItem(
            id = "hg_roast_3",
            kind = ExitMomentKind.MEME,
            language = "English + Hinglish",
            headline = "Career wait kar raha hai bhai",
            body = "Aur tu yahan logon ke 'Day in my life' dekh ke apni life skip kar raha hai.",
            translationOrNote = "Your career is waiting while you watch strangers' Day-in-my-life videos.",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.UNIMPRESSED
        ),
        ExitMomentItem(
            id = "hg_quote_1",
            kind = ExitMomentKind.QUOTE,
            language = "English + Hinglish",
            headline = "Thoda real-world reset",
            body = "Reel kal bhi wahin milegi. Ab paani pee lo aur kaam ki cheez pe focus wapas lao.",
            translationOrNote = "Reels can wait till tomorrow; grab water and bring your focus back.",
            tone = "Supportive",
            isHumorous = false,
            mood = ExitMomentMood.HAPPY
        ),

        // Hindi — No-mercy Roasts
        ExitMomentItem(
            id = "hi_roast_1",
            kind = ExitMomentKind.MEME,
            language = "Hindi",
            headline = "तुम्हें देखकर सच में शर्म आ रही है",
            body = "इतनी देर रील्स स्क्रॉल करके कौन-सा बड़ा तीर मार लिया? खुद की ज़िंदगी भी देख लो कभी।",
            translationOrNote = "Truly disappointed watching you scroll endlessly — go live your own life.",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.DISAPPOINTED
        ),
        ExitMomentItem(
            id = "hi_roast_2",
            kind = ExitMomentKind.MEME,
            language = "Hindi",
            headline = "सपने UPSC वाले, हरकतें 3-सेकंड रील वाली",
            body = "अंगूठे को थोड़ी छुट्टी दे दो भाई, दिमाग़ पहले ही इस्तीफ़ा दे चुका है।",
            translationOrNote = "Big ambitions, 3-second attention span — your brain already resigned.",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.ROAST
        ),
        ExitMomentItem(
            id = "hi_roast_3",
            kind = ExitMomentKind.MEME,
            language = "Hindi",
            headline = "10 सेकंड में वापस मत खोलना",
            body = "ऐप बंद करके हीरो मत बनो, पता है तुम्हारा हाथ फिर वहीं जाने वाला है।",
            translationOrNote = "Don't act disciplined just for closing the app if you'll reopen it in 10 seconds.",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.UNIMPRESSED
        ),
        ExitMomentItem(
            id = "hi_quote_1",
            kind = ExitMomentKind.QUOTE,
            language = "Hindi",
            headline = "एक छोटा विराम लें",
            body = "आपका ध्यान कीमती है। गहरी सांस लें और तय करें कि अगला पल आप किसे देना चाहते हैं।",
            translationOrNote = "Your attention is valuable. Pause and choose what deserves your time.",
            tone = "Supportive",
            isHumorous = false,
            mood = ExitMomentMood.PROUD
        ),

        // Telugu — No-mercy Roasts
        ExitMomentItem(
            id = "te_roast_1",
            kind = ExitMomentKind.MEME,
            language = "Telugu",
            headline = "నిన్ను చూసి disappoint అయ్యా",
            body = "జీవితంలో ఏం సాధించాలని ఇన్ని గంటలు రీల్స్ చూస్తున్నావు? ఫోన్ పక్కన పెట్టు బాస్!",
            translationOrNote = "I'm genuinely disappointed in you — what did you think hours of Reels would achieve?",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.DISAPPOINTED
        ),
        ExitMomentItem(
            id = "te_roast_2",
            kind = ExitMomentKind.MEME,
            language = "Telugu",
            headline = "ఇంకొక్క రీల్ అని సగం రోజు తినేశావ్",
            body = "నీ టైమ్‌కి నువ్వే విలువ ఇవ్వకపోతే ఇంకెవరు ఇస్తారు? ఇప్పుడైనా కళ్ళు తెరువు!",
            translationOrNote = "You ate half the day saying 'one more reel' — if you don't value your time, who will?",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.ROAST
        ),
        ExitMomentItem(
            id = "te_roast_3",
            kind = ExitMomentKind.MEME,
            language = "Telugu",
            headline = "ఫోన్ క్లోజ్ చేశావ్ సరే… 10 సెకన్లలో మళ్ళీ ఓపెన్ చేస్తావా?",
            body = "మెదడు మొత్తుకుంటుంది కొంచెం నిజమైన పనిలోకి దిగమని. కనీసం నీళ్ళైనా తాగి ఆలోచించు.",
            translationOrNote = "Closed the phone — don't crawl back in 10 seconds. Do something real.",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.UNIMPRESSED
        ),
        ExitMomentItem(
            id = "te_quote_1",
            kind = ExitMomentKind.QUOTE,
            language = "Telugu",
            headline = "చిన్న విరామం, పెద్ద మార్పు",
            body = "ప్రతి విరామం ఒక విజయమే. కొద్దిసేపు కళ్ళకు విశ్రాంతి ఇచ్చి ప్రశాంతంగా కొనసాగించు.",
            translationOrNote = "Rest your eyes briefly and step away calmly.",
            tone = "Supportive",
            isHumorous = false,
            mood = ExitMomentMood.HAPPY
        ),

        // Tamil — No-mercy Roasts
        ExitMomentItem(
            id = "ta_roast_1",
            kind = ExitMomentKind.MEME,
            language = "Tamil",
            headline = "உன்னைப் பார்த்து நிஜமாவே ஏமாந்துட்டேன்",
            body = "இவ்வளவு நேரம் ரீல்ஸ் பார்த்து என்ன சாதிச்ச பாஸ்? வாழ்க்கை எங்கேயோ போகுது, கொஞ்சம் யோசி!",
            translationOrNote = "Truly disappointed looking at that screen time — life isn't waiting while you scroll.",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.DISAPPOINTED
        ),
        ExitMomentItem(
            id = "ta_roast_2",
            kind = ExitMomentKind.MEME,
            language = "Tamil",
            headline = "கடைசி ரீல்னு சொல்லி அரை நாளை காலி பண்ணிட்ட",
            body = "இப்போ போனை வச்சிட்டு நிஜமான வேலைய பாரு, 15 செகண்ட்ல திரும்பத் திறக்காத!",
            translationOrNote = "Said 'last reel' half a day ago — put it down and don't reopen it in 15 seconds.",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.ROAST
        ),
        ExitMomentItem(
            id = "ta_roast_3",
            kind = ExitMomentKind.MEME,
            language = "Tamil",
            headline = "விரலுக்கு ஓய்வு, மூளைக்கு வேலை கொடு",
            body = "ஃபீட் எப்பவும் முடியாது. ஆனா உன் நேரம் போயிட்டே இருக்கு பாரு!",
            translationOrNote = "The feed never ends, only your day does.",
            tone = "Sarcastic",
            isHumorous = true,
            mood = ExitMomentMood.UNIMPRESSED
        ),
        ExitMomentItem(
            id = "ta_quote_1",
            kind = ExitMomentKind.QUOTE,
            language = "Tamil",
            headline = "உன் கவனமே உன் பலம்",
            body = "சிறிய இடைவேளை பெரிய தெளிவைத் தரும். மூச்சை ஆழமாக இழுத்து நிதானமாகத் தொடங்கு.",
            translationOrNote = "A short pause brings clarity.",
            tone = "Supportive",
            isHumorous = false,
            mood = ExitMomentMood.PROUD
        )
    )

    fun pickNext(
        preferredLanguage: String,
        personality: String,
        humorEnabled: Boolean,
        alternatives: Set<String>,
        excludeId: String? = null,
        random: Random = Random.Default
    ): ExitMomentItem {
        val candidates = buildCandidates(
            preferredLanguage = preferredLanguage,
            personality = personality,
            humorEnabled = humorEnabled,
            alternatives = alternatives
        )
        val filtered = if (excludeId != null && candidates.size > 1) {
            candidates.filterNot { it.id == excludeId }
        } else {
            candidates
        }
        return filtered[random.nextInt(filtered.size)]
    }

    internal fun buildCandidates(
        preferredLanguage: String,
        personality: String,
        humorEnabled: Boolean,
        alternatives: Set<String>
    ): List<ExitMomentItem> {
        val langPool = curatedItems.filter { it.language == preferredLanguage }
            .ifEmpty { curatedItems.filter { it.language == "English" } }

        val humorFiltered = if (humorEnabled) {
            // Prioritize savage roast cards whenever humor is ON so Exit Moments always pack a punch.
            langPool.filter { it.isHumorous }.ifEmpty { langPool }
        } else {
            langPool.filterNot { it.isHumorous }.ifEmpty { langPool }
        }

        val redirectCards = if (!humorEnabled) {
            alternatives.mapIndexed { idx, activity ->
                ExitMomentItem(
                    id = "redirect_${idx}_${activity.lowercase().hashCode()}",
                    kind = ExitMomentKind.REDIRECT,
                    language = preferredLanguage,
                    headline = "Try your saved reset: $activity",
                    body = "You picked \"$activity\" as an easy break idea. Two minutes away from the feed is enough to reset momentum.",
                    tone = personality,
                    isHumorous = false,
                    mood = ExitMomentMood.EXCITED
                )
            }
        } else {
            emptyList()
        }

        return humorFiltered + redirectCards
    }
}
