package com.dynobyte.mindscroll.ui.designsystem

import androidx.annotation.StringRes
import com.dynobyte.mindscroll.R

/**
 * Tone- and language-aware UI copy for break cards, reward screens, and persona previews
 * across English, English + Hinglish, Hindi, and Telugu (Tenglish). Never baked into `.riv` binaries.
 */
object MindyStrings {

    enum class Tone { SUPPORTIVE, SARCASTIC, MINIMAL }
    enum class Lang { EN, HINGLISH, HI, TE }

    fun toneOf(raw: String): Tone = when {
        raw.equals("Sarcastic", ignoreCase = true) -> Tone.SARCASTIC
        raw.equals("Minimal", ignoreCase = true) -> Tone.MINIMAL
        else -> Tone.SUPPORTIVE
    }

    fun langOf(raw: String): Lang = when {
        raw.contains("Hinglish", ignoreCase = true) -> Lang.HINGLISH
        raw.equals("Hindi", ignoreCase = true) -> Lang.HI
        raw.contains("Telugu", ignoreCase = true) || raw.contains("Tenglish", ignoreCase = true) -> Lang.TE
        else -> Lang.EN
    }

    fun breakEyebrow(lang: String, tone: String): String = when (langOf(lang)) {
        Lang.EN -> when (toneOf(tone)) {
            Tone.SUPPORTIVE -> "Mindy\u2019s idea"
            Tone.SARCASTIC -> "Just saying\u2026"
            Tone.MINIMAL -> "Break"
        }
        Lang.HINGLISH -> when (toneOf(tone)) {
            Tone.SUPPORTIVE -> "Mindy ka idea"
            Tone.SARCASTIC -> "Bas keh rahi hoon\u2026"
            Tone.MINIMAL -> "Break"
        }
        Lang.HI -> when (toneOf(tone)) {
            Tone.SUPPORTIVE -> "\u092e\u093f\u0902\u0921\u0940 \u0915\u093e \u0938\u0941\u091d\u093e\u0935"
            Tone.SARCASTIC -> "\u092c\u0938 \u0915\u0939 \u0930\u0939\u0940 \u0939\u0942\u0901\u2026"
            Tone.MINIMAL -> "\u092c\u094d\u0930\u0947\u0915"
        }
        Lang.TE -> when (toneOf(tone)) {
            Tone.SUPPORTIVE -> "Mindy idea"
            Tone.SARCASTIC -> "Oorike cheptunna\u2026"
            Tone.MINIMAL -> "Break"
        }
    }

    fun breakDoIt(lang: String): String = when (langOf(lang)) {
        Lang.EN -> "Do it"
        Lang.HINGLISH -> "Chalo karte hain"
        Lang.HI -> "\u091a\u0932\u094b \u0915\u0930\u0947\u0902"
        Lang.TE -> "Cheddaam"
    }

    fun breakNotNow(lang: String): String = when (langOf(lang)) {
        Lang.EN -> "Not now"
        Lang.HINGLISH -> "Abhi nahi"
        Lang.HI -> "\u0905\u092d\u0940 \u0928\u0939\u0940\u0902"
        Lang.TE -> "Ippudu kaadu"
    }

    fun breakIDidIt(lang: String): String = when (langOf(lang)) {
        Lang.EN -> "I did it"
        Lang.HINGLISH -> "Ho gaya!"
        Lang.HI -> "\u0939\u094b \u0917\u092f\u093e"
        Lang.TE -> "Chesesa!"
    }

    fun breakTimerTitle(lang: String, tone: String): String = when (langOf(lang)) {
        Lang.EN -> when (toneOf(tone)) {
            Tone.SUPPORTIVE -> "Taking a breather"
            Tone.SARCASTIC -> "Hands off the feed"
            Tone.MINIMAL -> "Break timer"
        }
        Lang.HINGLISH -> when (toneOf(tone)) {
            Tone.SUPPORTIVE -> "Chhota sa break"
            Tone.SARCASTIC -> "Phone rakho abhi"
            Tone.MINIMAL -> "Break timer"
        }
        Lang.HI -> when (toneOf(tone)) {
            Tone.SUPPORTIVE -> "\u0925\u094b\u0921\u093c\u093e \u0935\u093f\u0930\u093e\u092e \u0932\u0947\u0902"
            Tone.SARCASTIC -> "\u092b\u093c\u094b\u0928 \u0930\u0916\u094b \u0905\u092d\u0940"
            Tone.MINIMAL -> "\u092c\u094d\u0930\u0947\u0915 \u091f\u093e\u0907\u092e\u0930"
        }
        Lang.TE -> when (toneOf(tone)) {
            Tone.SUPPORTIVE -> "Chinna break teesukundaam"
            Tone.SARCASTIC -> "Phone pakkana pettu ippudu"
            Tone.MINIMAL -> "Break timer"
        }
    }

    fun breakReason(reels: Int, minutes: Int, lang: String): String = when (langOf(lang)) {
        Lang.EN -> "$reels reels in $minutes min"
        Lang.HINGLISH -> "$minutes min mein $reels reels"
        Lang.HI -> "$minutes \u092e\u093f\u0928\u091f \u092e\u0947\u0902 $reels \u0930\u0940\u0932\u094d\u0938"
        Lang.TE -> "$minutes min lo $reels reels"
    }

    fun rewardHeadline(kind: Int, lang: String, tone: String, minutes: Int = 5, tier: Int = 3): String {
        val l = langOf(lang)
        val t = toneOf(tone)
        return when (kind) {
            0 -> when (l) { // break
                Lang.EN -> when (t) {
                    Tone.SUPPORTIVE -> "+$minutes min reclaimed!"
                    Tone.SARCASTIC -> "You actually touched grass (+$minutes min)"
                    Tone.MINIMAL -> "+$minutes min break"
                }
                Lang.HINGLISH -> when (t) {
                    Tone.SUPPORTIVE -> "+$minutes min apne liye bacha liye!"
                    Tone.SARCASTIC -> "Wah, sach mein break le liya (+$minutes min)"
                    Tone.MINIMAL -> "+$minutes min break"
                }
                Lang.HI -> when (t) {
                    Tone.SUPPORTIVE -> "+$minutes \u092e\u093f\u0928\u091f \u092c\u091a\u093e\u090f!"
                    Tone.SARCASTIC -> "\u0935\u093e\u0939, \u0938\u091a \u092e\u0947\u0902 \u092c\u094d\u0930\u0947\u0915 \u0932\u093f\u092f\u093e (+$minutes \u092e\u093f\u0928\u091f)"
                    Tone.MINIMAL -> "+$minutes \u092e\u093f\u0928\u091f \u092c\u094d\u0930\u0947\u0915"
                }
                Lang.TE -> when (t) {
                    Tone.SUPPORTIVE -> "+$minutes min migilayi!"
                    Tone.SARCASTIC -> "Nijamga break teesukunnav (+$minutes min)"
                    Tone.MINIMAL -> "+$minutes min break"
                }
            }
            1 -> when (l) { // evening kept
                Lang.EN -> when (t) {
                    Tone.SUPPORTIVE -> "Quiet evening kept"
                    Tone.SARCASTIC -> "Zero midnight doomscrolls. Respect."
                    Tone.MINIMAL -> "Evening target kept"
                }
                Lang.HINGLISH -> when (t) {
                    Tone.SUPPORTIVE -> "Raat ko phone door rakha!"
                    Tone.SARCASTIC -> "Midnight reels zero! Kamaal kar diya."
                    Tone.MINIMAL -> "Evening complete"
                }
                Lang.HI -> when (t) {
                    Tone.SUPPORTIVE -> "\u0936\u093e\u0902\u0924 \u0936\u093e\u092e \u092a\u0942\u0930\u0940 \u0939\u0941\u0908"
                    Tone.SARCASTIC -> "\u0930\u093e\u0924 \u0915\u094b \u0930\u0940\u0932\u094d\u0938 \u091c\u093c\u0940\u0930\u094b! \u0936\u093e\u092c\u093e\u0936"
                    Tone.MINIMAL -> "\u0936\u093e\u092e \u0915\u093e \u0932\u0915\u094d\u0937\u094d\u092f \u092a\u0942\u0930\u093e"
                }
                Lang.TE -> when (t) {
                    Tone.SUPPORTIVE -> "Saayantram safe ga mugisindi!"
                    Tone.SARCASTIC -> "Midnight reels zero! Adirindi."
                    Tone.MINIMAL -> "Saayantram complete"
                }
            }
            2 -> when (l) { // daily goal
                Lang.EN -> when (t) {
                    Tone.SUPPORTIVE -> "Daily goal met!"
                    Tone.SARCASTIC -> "Under budget. Even Mindy is impressed."
                    Tone.MINIMAL -> "Daily target met"
                }
                Lang.HINGLISH -> when (t) {
                    Tone.SUPPORTIVE -> "Aaj ka goal poora hua!"
                    Tone.SARCASTIC -> "Target ke andar! Mindy bhi khush hai."
                    Tone.MINIMAL -> "Daily target met"
                }
                Lang.HI -> when (t) {
                    Tone.SUPPORTIVE -> "\u0906\u091c \u0915\u093e \u0932\u0915\u094d\u0937\u094d\u092f \u092a\u0942\u0930\u093e \u0939\u0941\u0906!"
                    Tone.SARCASTIC -> "\u0938\u092e\u092f \u0938\u0940\u092e\u093e \u0915\u0947 \u0905\u0902\u0926\u0930! \u092c\u0939\u0941\u0924 \u092c\u0922\u093c\u093f\u092f\u093e"
                    Tone.MINIMAL -> "\u0926\u0948\u0928\u093f\u0915 \u0932\u0915\u094d\u0937\u094d\u092f \u092a\u0942\u0930\u093e"
                }
                Lang.TE -> when (t) {
                    Tone.SUPPORTIVE -> "Ee roju target reach ayyav!"
                    Tone.SARCASTIC -> "Target kinda unnav! Mindy kuda impressed."
                    Tone.MINIMAL -> "Daily target met"
                }
            }
            3 -> when (l) { // streak milestone
                Lang.EN -> when (t) {
                    Tone.SUPPORTIVE -> "$tier-day Spark streak!"
                    Tone.SARCASTIC -> "$tier days straight. Who is this?"
                    Tone.MINIMAL -> "$tier-day streak"
                }
                Lang.HINGLISH -> when (t) {
                    Tone.SUPPORTIVE -> "$tier din ki Spark streak!"
                    Tone.SARCASTIC -> "$tier din lagatar! Wah bhai."
                    Tone.MINIMAL -> "$tier-day streak"
                }
                Lang.HI -> when (t) {
                    Tone.SUPPORTIVE -> "$tier \u0926\u093f\u0928 \u0915\u0940 \u0938\u094d\u092a\u093e\u0930\u094d\u0915 \u0938\u094d\u091f\u094d\u0930\u0940\u0915!"
                    Tone.SARCASTIC -> "$tier \u0926\u093f\u0928 \u0932\u0917\u093e\u0924\u093e\u0930! \u0915\u092e\u093e\u0932 \u0939\u0948"
                    Tone.MINIMAL -> "$tier \u0926\u093f\u0928 \u0938\u094d\u091f\u094d\u0930\u0940\u0915"
                }
                Lang.TE -> when (t) {
                    Tone.SUPPORTIVE -> "$tier rojula Spark streak!"
                    Tone.SARCASTIC -> "$tier rojulu varasaga! Adirindi."
                    Tone.MINIMAL -> "$tier rojula streak"
                }
            }
            4 -> when (l) { // baseline ready
                Lang.EN -> when (t) {
                    Tone.SUPPORTIVE -> "Personal baseline ready!"
                    Tone.SARCASTIC -> "3 days tuned. I know your scroll tricks."
                    Tone.MINIMAL -> "Baseline ready"
                }
                Lang.HINGLISH -> when (t) {
                    Tone.SUPPORTIVE -> "Aapka personal baseline ready hai!"
                    Tone.SARCASTIC -> "3 din ka hisaab set hai ab."
                    Tone.MINIMAL -> "Baseline ready"
                }
                Lang.HI -> when (t) {
                    Tone.SUPPORTIVE -> "\u0906\u092a\u0915\u093e \u092c\u0947\u0938\u0932\u093e\u0907\u0928 \u0924\u0948\u092f\u093e\u0930 \u0939\u0948!"
                    Tone.SARCASTIC -> "3 \u0926\u093f\u0928 \u0915\u093e \u092a\u0948\u091f\u0930\u094d\u0928 \u0938\u092e\u091d \u0906 \u0917\u092f\u093e\u0964"
                    Tone.MINIMAL -> "\u092c\u0947\u0938\u0932\u093e\u0907\u0928 \u0924\u0948\u092f\u093e\u0930"
                }
                Lang.TE -> when (t) {
                    Tone.SUPPORTIVE -> "Mee personal baseline ready!"
                    Tone.SARCASTIC -> "3 rojula pattern set ayyindi."
                    Tone.MINIMAL -> "Baseline ready"
                }
            }
            else -> when (l) { // setup complete (5)
                Lang.EN -> when (t) {
                    Tone.SUPPORTIVE -> "Mindy is all set!"
                    Tone.SARCASTIC -> "Setup done. No escaping Mindy now."
                    Tone.MINIMAL -> "Setup complete"
                }
                Lang.HINGLISH -> when (t) {
                    Tone.SUPPORTIVE -> "Sab setup ho gaya!"
                    Tone.SARCASTIC -> "Setup done! Ab Mindy nazar rakhegi."
                    Tone.MINIMAL -> "Setup complete"
                }
                Lang.HI -> when (t) {
                    Tone.SUPPORTIVE -> "\u0938\u0947\u091f\u0905\u092a \u092a\u0942\u0930\u093e \u0939\u094b \u0917\u092f\u093e!"
                    Tone.SARCASTIC -> "\u0938\u0947\u091f\u0905\u092a \u092a\u0942\u0930\u093e! \u0905\u092c \u092e\u093f\u0902\u0921\u0940 \u0924\u0948\u092f\u093e\u0930 \u0939\u0948"
                    Tone.MINIMAL -> "\u0938\u0947\u091f\u0905\u092a \u092a\u0942\u0930\u093e"
                }
                Lang.TE -> when (t) {
                    Tone.SUPPORTIVE -> "Setup antha ready!"
                    Tone.SARCASTIC -> "Setup complete! Ika Mindy watch chestundi."
                    Tone.MINIMAL -> "Setup complete"
                }
            }
        }
    }

    fun brokenStreakMessage(lang: String): String = when (langOf(lang)) {
        Lang.EN -> "New day, new Spark"
        Lang.HINGLISH -> "Naya din, nayi Spark"
        Lang.HI -> "\u0928\u092f\u093e \u0926\u093f\u0928, \u0928\u0908 \u0938\u094d\u092a\u093e\u0930\u094d\u0915"
        Lang.TE -> "Kotha roju, kotha Spark"
    }

    fun tonePreviewSample(lang: String, tone: String): String = when (langOf(lang)) {
        Lang.EN -> when (toneOf(tone)) {
            Tone.SUPPORTIVE -> "10 reels in. Just a gentle \"are you still watching?\" from me."
            Tone.SARCASTIC -> "10 reels. Cool cool cool. Totally not \"still watching\" territory."
            Tone.MINIMAL -> "Still watching?"
        }
        Lang.HINGLISH -> when (toneOf(tone)) {
            Tone.SUPPORTIVE -> "10 reels ho gaye. Netflix style sawaal: still watching?"
            Tone.SARCASTIC -> "10 reels? Bohot hard scroll chal raha hai, bhai."
            Tone.MINIMAL -> "Still watching?"
        }
        Lang.HI -> when (toneOf(tone)) {
            Tone.SUPPORTIVE -> "10 \u0930\u0940\u0932\u094d\u0938 \u0939\u094b \u0917\u0908\u0902\u0964 \u092c\u0921\u093c\u0947-\u092c\u0921\u093c\u0947 \u0926\u0947\u0936\u094b\u0902 \u092e\u0947\u0902 \u0910\u0938\u0940 \u092c\u093e\u0924\u0947\u0902 \u0939\u094b\u0924\u0940 \u0930\u0939\u0924\u0940 \u0939\u0948\u0902, \u092a\u0930 \u092a\u093e\u0928\u0940 \u092a\u0940 \u0932\u094b\u0964"
            Tone.SARCASTIC -> "10 \u0930\u0940\u0932\u094d\u0938! \"\u0915\u093f\u0924\u0928\u0947 \u0906\u0926\u092e\u0940 \u0925\u0947?\" \u0930\u0940\u0932\u094d\u0938 \u0925\u0940\u0902 10, \u092f\u093e\u0926 \u090f\u0915 \u092d\u0940 \u0928\u0939\u0940\u0902\u0964"
            Tone.MINIMAL -> "\u0905\u092d\u0940 \u092d\u0940 \u0926\u0947\u0916 \u0930\u0939\u0947 \u0939\u094b?"
        }
        Lang.TE -> when (toneOf(tone)) {
            Tone.SUPPORTIVE -> "10 reels chusesav. Netflix laaga nenu adugutunna: still watching?"
            Tone.SARCASTIC -> "10 reels? Abbo, \"still watching\" territory ki vachesav."
            Tone.MINIMAL -> "Still watching?"
        }
    }

    fun rewardContinue(lang: String): String = when (langOf(lang)) {
        Lang.EN -> "Continue"
        Lang.HINGLISH -> "Aage badho"
        Lang.HI -> "\u0906\u0917\u0947 \u092c\u0922\u093c\u0947\u0902"
        Lang.TE -> "Mundu ki vellu"
    }

    fun rewardTapToSkip(lang: String): String = when (langOf(lang)) {
        Lang.EN -> "Tap anywhere to continue"
        Lang.HINGLISH -> "Skip karne ke liye tap karein"
        Lang.HI -> "\u0906\u0917\u0947 \u092c\u0922\u093c\u0928\u0947 \u0915\u0947 \u0932\u093f\u090f \u091f\u0948\u092a \u0915\u0930\u0947\u0902"
        Lang.TE -> "Mundu ki vellataniki tap chey"
    }

    fun rewardSparkChip(lang: String): String = when (langOf(lang)) {
        Lang.EN -> "+1 Spark"
        Lang.HINGLISH -> "+1 Spark"
        Lang.HI -> "+1 \u0938\u094d\u092a\u093e\u0930\u094d\u0915"
        Lang.TE -> "+1 Spark"
    }

    fun rewardReclaimedChip(minutes: Int, lang: String): String = when (langOf(lang)) {
        Lang.EN -> "+$minutes min reclaimed"
        Lang.HINGLISH -> "+$minutes min bacha liye"
        Lang.HI -> "+$minutes \u092e\u093f\u0928\u091f \u092c\u091a\u093e\u090f"
        Lang.TE -> "+$minutes min migilayi"
    }

    fun rewardSecondaryStatChip(kind: Int, tier: Int, lang: String): String {
        val l = langOf(lang)
        return when (kind) {
            1 -> when (l) {
                Lang.EN -> "0 late-night reels"
                Lang.HINGLISH -> "0 late-night reels"
                Lang.HI -> "0 \u0926\u0947\u0930 \u0930\u093e\u0924 \u0930\u0940\u0932\u094d\u0938"
                Lang.TE -> "0 late-night reels"
            }
            2 -> when (l) {
                Lang.EN -> "Within daily target"
                Lang.HINGLISH -> "Daily target ke andar"
                Lang.HI -> "\u0926\u0948\u0928\u093f\u0915 \u0932\u0915\u094d\u0937\u094d\u092f \u092a\u0942\u0930\u093e"
                Lang.TE -> "Daily target lopale"
            }
            3 -> when (l) {
                Lang.EN -> "$tier consecutive days"
                Lang.HINGLISH -> "$tier din lagatar"
                Lang.HI -> "$tier \u0926\u093f\u0928 \u0932\u0917\u093e\u0924\u093e\u0930"
                Lang.TE -> "$tier rojulu varasaga"
            }
            4 -> when (l) {
                Lang.EN -> "3 baseline days tuned"
                Lang.HINGLISH -> "3 din baseline tuned"
                Lang.HI -> "3 \u0926\u093f\u0928 \u092c\u0947\u0938\u0932\u093e\u0907\u0928 \u0924\u0948\u092f\u093e\u0930"
                Lang.TE -> "3 rojula baseline ready"
            }
            else -> when (l) {
                Lang.EN -> "4/4 checks ready"
                Lang.HINGLISH -> "4/4 setup checks active"
                Lang.HI -> "4/4 \u0938\u0947\u091f\u0905\u092a \u091a\u0948\u0915 \u0924\u0948\u092f\u093e\u0930"
                Lang.TE -> "4/4 setup checks ready"
            }
        }
    }

    fun breakExpandAction(expanded: Boolean, lang: String): String = when (langOf(lang)) {
        Lang.EN -> if (expanded) "Collapse" else "Full screen"
        Lang.HINGLISH -> if (expanded) "Chhota karo" else "Poora kholo"
        Lang.HI -> if (expanded) "\u091b\u094b\u091f\u093e \u0915\u0930\u0947\u0902" else "\u092a\u0942\u0930\u093e \u0916\u094b\u0932\u0947\u0902"
        Lang.TE -> if (expanded) "Chinnaga chey" else "Full screen"
    }

    fun breakSessionLabel(lang: String): String = when (langOf(lang)) {
        Lang.EN -> "THIS SESSION"
        Lang.HINGLISH -> "IS SESSION MEIN"
        Lang.HI -> "\u0907\u0938 \u0938\u0947\u0936\u0928 \u092e\u0947\u0902"
        Lang.TE -> "EE SESSION LO"
    }

    fun breakDragCue(expanded: Boolean, lang: String): String = when (langOf(lang)) {
        Lang.EN -> if (expanded) "Drag down to collapse" else "Drag up for full view \u00b7 Down to dismiss"
        Lang.HINGLISH -> if (expanded) "Chhota karne ke liye neeche kheenchein" else "Poora dekhne ke liye upar drag karein"
        Lang.HI -> if (expanded) "\u091b\u094b\u091f\u093e \u0915\u0930\u0928\u0947 \u0915\u0947 \u0932\u093f\u090f \u0928\u0940\u091a\u0947 \u0916\u0940\u0902\u091a\u0947\u0902" else "\u092a\u0942\u0930\u093e \u0926\u0947\u0916\u0928\u0947 \u0915\u0947 \u0932\u093f\u090f \u090a\u092a\u0930 \u0921\u094d\u0930\u0948\u0917 \u0915\u0930\u0947\u0902"
        Lang.TE -> if (expanded) "Chinnaga cheyataniki kindaki drag chey" else "Full view kosam paiki drag chey \u00b7 Close cheyataniki kindaki"
    }

    @StringRes
    fun dynamicIconTitleRes(lang: String): Int = when (langOf(lang)) {
        Lang.EN -> R.string.dynamic_icon_title_en
        Lang.HINGLISH -> R.string.dynamic_icon_title_hinglish
        Lang.HI -> R.string.dynamic_icon_title_hi
        Lang.TE -> R.string.dynamic_icon_title_te
    }

    @StringRes
    fun dynamicIconHelperRes(lang: String): Int = when (langOf(lang)) {
        Lang.EN -> R.string.dynamic_icon_helper_en
        Lang.HINGLISH -> R.string.dynamic_icon_helper_hinglish
        Lang.HI -> R.string.dynamic_icon_helper_hi
        Lang.TE -> R.string.dynamic_icon_helper_te
    }

    @StringRes
    fun dynamicIconPreviewTitleRes(lang: String): Int = when (langOf(lang)) {
        Lang.EN -> R.string.dynamic_icon_preview_title_en
        Lang.HINGLISH -> R.string.dynamic_icon_preview_title_hinglish
        Lang.HI -> R.string.dynamic_icon_preview_title_hi
        Lang.TE -> R.string.dynamic_icon_preview_title_te
    }

    @StringRes
    fun dynamicIconMoodLabelRes(band: MindyMoodBand, lang: String): Int = when (langOf(lang)) {
        Lang.EN -> when (band) {
            MindyMoodBand.CHILL -> R.string.dynamic_icon_mood_chill_en
            MindyMoodBand.AWARE -> R.string.dynamic_icon_mood_aware_en
            MindyMoodBand.WOBBLY -> R.string.dynamic_icon_mood_wobbly_en
            MindyMoodBand.TIRED -> R.string.dynamic_icon_mood_tired_en
            MindyMoodBand.OVERWHELMED -> R.string.dynamic_icon_mood_overwhelmed_en
        }
        Lang.HINGLISH -> when (band) {
            MindyMoodBand.CHILL -> R.string.dynamic_icon_mood_chill_hinglish
            MindyMoodBand.AWARE -> R.string.dynamic_icon_mood_aware_hinglish
            MindyMoodBand.WOBBLY -> R.string.dynamic_icon_mood_wobbly_hinglish
            MindyMoodBand.TIRED -> R.string.dynamic_icon_mood_tired_hinglish
            MindyMoodBand.OVERWHELMED -> R.string.dynamic_icon_mood_overwhelmed_hinglish
        }
        Lang.HI -> when (band) {
            MindyMoodBand.CHILL -> R.string.dynamic_icon_mood_chill_hi
            MindyMoodBand.AWARE -> R.string.dynamic_icon_mood_aware_hi
            MindyMoodBand.WOBBLY -> R.string.dynamic_icon_mood_wobbly_hi
            MindyMoodBand.TIRED -> R.string.dynamic_icon_mood_tired_hi
            MindyMoodBand.OVERWHELMED -> R.string.dynamic_icon_mood_overwhelmed_hi
        }
        Lang.TE -> when (band) {
            MindyMoodBand.CHILL -> R.string.dynamic_icon_mood_chill_te
            MindyMoodBand.AWARE -> R.string.dynamic_icon_mood_aware_te
            MindyMoodBand.WOBBLY -> R.string.dynamic_icon_mood_wobbly_te
            MindyMoodBand.TIRED -> R.string.dynamic_icon_mood_tired_te
            MindyMoodBand.OVERWHELMED -> R.string.dynamic_icon_mood_overwhelmed_te
        }
    }
}
