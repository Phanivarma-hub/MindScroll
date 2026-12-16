package com.dynobyte.mindscroll.util

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AppPrefs {
    private const val PREFS_NAME = "mindscroll_prefs"
    private const val KEY_CONSENT = "consent_given"
    private const val KEY_COLLECTION = "collection_enabled"
    private const val KEY_OVERLAY = "overlay_enabled"
    private const val KEY_OVERLAY_DETAILED = "overlay_style_detailed"
    private const val KEY_OVERLAY_USE_SYSTEM = "overlay_use_system_window"
    private const val KEY_OVERLAY_SHOW_ALWAYS = "overlay_show_always"
    private const val KEY_OVERLAY_X = "overlay_x"
    private const val KEY_OVERLAY_CENTER_OFFSET_X = "overlay_center_offset_x"
    private const val KEY_OVERLAY_Y = "overlay_y"
    private const val KEY_DISCOVERY = "discovery_mode"
    private const val KEY_AUTO_OCR = "auto_ocr_enabled"
    private const val KEY_ONBOARDING_STEP = "onboarding_step"
    private const val KEY_USER_NAME = "user_display_name"
    private const val KEY_DAILY_HABIT = "self_reported_daily_habit"
    private const val KEY_INTERESTS = "content_interests"
    private const val KEY_SCROLL_TIMES = "typical_scroll_times"
    private const val KEY_BEDTIME_HOUR = "bedtime_hour"
    private const val KEY_BEDTIME_MINUTES = "bedtime_minutes"
    private const val KEY_WAKEUP_MINUTES = "wakeup_minutes"
    private const val KEY_ALTERNATIVES = "alternative_activities"
    private const val KEY_REMINDER_TONE = "reminder_personality"
    private const val KEY_REMINDER_FREQ = "reminder_frequency"
    private const val KEY_LANGUAGE = "preferred_language"
    private const val KEY_DAILY_TARGET_MINUTES = "daily_usage_target_minutes"
    private const val KEY_HUMOR_ENABLED = "humor_enabled"
    private const val KEY_BASELINE_RESET_AT = "baseline_reset_at_ms"
    private const val KEY_BASELINE_SNAPSHOT_JSON = "baseline_snapshot_json"
    private const val KEY_HABIT_BASELINE_JSON = "habit_baseline_state_json"
    private const val KEY_LAST_USAGE_SYNC_MS = "last_usage_sync_ms"
    private const val KEY_PILL_SNOOZE_UNTIL = "pill_snooze_until_ms"
    private const val KEY_PILL_HIDDEN_DAY = "pill_hidden_day_key"
    private const val KEY_DAILY_REEL_DATE = "daily_reel_date"
    private const val KEY_DAILY_REEL_COUNT = "daily_reel_count"
    private const val KEY_DAILY_BREAK_BASELINE = "daily_break_baseline"
    private const val KEY_TAKE_HOME_ON_BREAK = "take_home_on_break_start"
    private const val KEY_SOUND_EFFECTS = "sound_effects_enabled"
    private const val KEY_PENDING_REWARDS = "pending_rewards_queue"
    private const val KEY_LAST_RECAP_WEEK = "last_recap_week_key"
    private const val KEY_RECLAIMED_MINUTES = "total_reclaimed_minutes"

    private const val MAX_NAME_LENGTH = 32
    private const val MAX_ACTIVITY_LENGTH = 40
    private const val MAX_ALTERNATIVE_ACTIVITIES = 20
    private const val MIN_TARGET_MINUTES = 15
    private const val MAX_TARGET_MINUTES = 480
    private const val MAX_STEP = 10
    const val DEFAULT_BEDTIME_MINUTES = 23 * 60
    const val DEFAULT_WAKEUP_MINUTES = 6 * 60
    private const val MAX_MINUTE_OF_DAY = 24 * 60 - 1

    private lateinit var prefs: SharedPreferences

    private val _consentGiven = MutableStateFlow(false)
    val consentGiven: StateFlow<Boolean> = _consentGiven.asStateFlow()

    private val _onboardingStep = MutableStateFlow(0)
    val onboardingStep: StateFlow<Int> = _onboardingStep.asStateFlow()

    private val _userDisplayName = MutableStateFlow("")
    val userDisplayName: StateFlow<String> = _userDisplayName.asStateFlow()

    private val _selfReportedDailyHabit = MutableStateFlow("")
    val selfReportedDailyHabit: StateFlow<String> = _selfReportedDailyHabit.asStateFlow()

    private val _contentInterests = MutableStateFlow<Set<String>>(emptySet())
    val contentInterests: StateFlow<Set<String>> = _contentInterests.asStateFlow()

    private val _typicalScrollTimes = MutableStateFlow<Set<String>>(emptySet())
    val typicalScrollTimes: StateFlow<Set<String>> = _typicalScrollTimes.asStateFlow()

    private val _bedtimeHour = MutableStateFlow(23)
    val bedtimeHour: StateFlow<Int> = _bedtimeHour.asStateFlow()

    private val _bedtimeMinutes = MutableStateFlow(DEFAULT_BEDTIME_MINUTES)
    val bedtimeMinutes: StateFlow<Int> = _bedtimeMinutes.asStateFlow()

    private val _wakeupMinutes = MutableStateFlow(DEFAULT_WAKEUP_MINUTES)
    val wakeupMinutes: StateFlow<Int> = _wakeupMinutes.asStateFlow()

    private val _alternativeActivities = MutableStateFlow<Set<String>>(emptySet())
    val alternativeActivities: StateFlow<Set<String>> = _alternativeActivities.asStateFlow()

    private val _reminderPersonality = MutableStateFlow("Supportive")
    val reminderPersonality: StateFlow<String> = _reminderPersonality.asStateFlow()

    private val _reminderFrequency = MutableStateFlow("Balanced")
    val reminderFrequency: StateFlow<String> = _reminderFrequency.asStateFlow()

    private val _preferredLanguage = MutableStateFlow("English")
    val preferredLanguage: StateFlow<String> = _preferredLanguage.asStateFlow()

    private val _dailyUsageTargetMinutes = MutableStateFlow(90)
    val dailyUsageTargetMinutes: StateFlow<Int> = _dailyUsageTargetMinutes.asStateFlow()

    private val _humorEnabled = MutableStateFlow(true)
    val humorEnabled: StateFlow<Boolean> = _humorEnabled.asStateFlow()

    private val _baselineResetAtMs = MutableStateFlow(0L)
    val baselineResetAtMs: StateFlow<Long> = _baselineResetAtMs.asStateFlow()

    private val _baselineSnapshotJson = MutableStateFlow("")
    val baselineSnapshotJson: StateFlow<String> = _baselineSnapshotJson.asStateFlow()

    private val _habitBaselineStateJson = MutableStateFlow("")
    val habitBaselineStateJson: StateFlow<String> = _habitBaselineStateJson.asStateFlow()

    private val _collectionEnabled = MutableStateFlow(false)
    val collectionEnabled: StateFlow<Boolean> = _collectionEnabled.asStateFlow()

    private val _overlayEnabled = MutableStateFlow(true)
    val overlayEnabled: StateFlow<Boolean> = _overlayEnabled.asStateFlow()

    private val _overlayDetailed = MutableStateFlow(false)
    val overlayDetailed: StateFlow<Boolean> = _overlayDetailed.asStateFlow()

    private val _overlayUseSystemWindow = MutableStateFlow(false)
    val overlayUseSystemWindow: StateFlow<Boolean> = _overlayUseSystemWindow.asStateFlow()

    private val _overlayShowAlways = MutableStateFlow(false)
    val overlayShowAlways: StateFlow<Boolean> = _overlayShowAlways.asStateFlow()

    private val _discoveryMode = MutableStateFlow(false)
    val discoveryMode: StateFlow<Boolean> = _discoveryMode.asStateFlow()

    private val _autoOcrEnabled = MutableStateFlow(true)
    val autoOcrEnabled: StateFlow<Boolean> = _autoOcrEnabled.asStateFlow()

    private val _pillSnoozeUntilMs = MutableStateFlow(0L)
    val pillSnoozeUntilMs: StateFlow<Long> = _pillSnoozeUntilMs.asStateFlow()

    private val _pillHiddenDayKey = MutableStateFlow("")
    val pillHiddenDayKey: StateFlow<String> = _pillHiddenDayKey.asStateFlow()

    private val _takeHomeOnBreakStart = MutableStateFlow(false)
    val takeHomeOnBreakStart: StateFlow<Boolean> = _takeHomeOnBreakStart.asStateFlow()

    private val _soundEffectsEnabled = MutableStateFlow(true)
    val soundEffectsEnabled: StateFlow<Boolean> = _soundEffectsEnabled.asStateFlow()

    private val _dailyReelCount = MutableStateFlow(0)
    val dailyReelCount: StateFlow<Int> = _dailyReelCount.asStateFlow()

    private val _dailyBreakBaseline = MutableStateFlow(0)
    val dailyBreakBaseline: StateFlow<Int> = _dailyBreakBaseline.asStateFlow()

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val consent = prefs.getBoolean(KEY_CONSENT, false)
        _consentGiven.value = consent
        // Set-it-and-forget-it: once consent is given the app is armed by default. A user
        // pause is stored explicitly and survives restarts.
        _collectionEnabled.value = prefs.getBoolean(KEY_COLLECTION, consent)
        _overlayEnabled.value = prefs.getBoolean(KEY_OVERLAY, true)
        _overlayDetailed.value = prefs.getBoolean(KEY_OVERLAY_DETAILED, false)
        _overlayUseSystemWindow.value = prefs.getBoolean(KEY_OVERLAY_USE_SYSTEM, false)
        _overlayShowAlways.value = prefs.getBoolean(KEY_OVERLAY_SHOW_ALWAYS, false)
        _discoveryMode.value = prefs.getBoolean(KEY_DISCOVERY, false)
        _autoOcrEnabled.value = prefs.getBoolean(KEY_AUTO_OCR, true)
        _onboardingStep.value = prefs.getInt(KEY_ONBOARDING_STEP, 0).coerceIn(0, MAX_STEP)
        _userDisplayName.value = prefs.getString(KEY_USER_NAME, "")?.take(MAX_NAME_LENGTH) ?: ""
        _selfReportedDailyHabit.value = prefs.getString(KEY_DAILY_HABIT, "") ?: ""
        _contentInterests.value = prefs.getStringSet(KEY_INTERESTS, emptySet())?.toSet() ?: emptySet()
        _typicalScrollTimes.value = prefs.getStringSet(KEY_SCROLL_TIMES, emptySet())?.toSet() ?: emptySet()
        val legacyBedtimeHour = prefs.getInt(KEY_BEDTIME_HOUR, 23).coerceIn(0, 23)
        val storedBedtimeMinutes = if (prefs.contains(KEY_BEDTIME_MINUTES)) {
            prefs.getInt(KEY_BEDTIME_MINUTES, legacyBedtimeHour * 60).coerceIn(0, MAX_MINUTE_OF_DAY)
        } else {
            legacyBedtimeHour * 60
        }
        _bedtimeMinutes.value = storedBedtimeMinutes
        _bedtimeHour.value = storedBedtimeMinutes / 60
        _wakeupMinutes.value = prefs.getInt(KEY_WAKEUP_MINUTES, DEFAULT_WAKEUP_MINUTES)
            .coerceIn(0, MAX_MINUTE_OF_DAY)
        _alternativeActivities.value = prefs.getStringSet(KEY_ALTERNATIVES, emptySet())?.toSet() ?: emptySet()
        _reminderPersonality.value = prefs.getString(KEY_REMINDER_TONE, "Supportive") ?: "Supportive"
        _reminderFrequency.value = prefs.getString(KEY_REMINDER_FREQ, "Balanced") ?: "Balanced"
        val storedLanguage = prefs.getString(KEY_LANGUAGE, "English") ?: "English"
        _preferredLanguage.value = if (storedLanguage.equals("Tamil", ignoreCase = true)) {
            prefs.edit().putString(KEY_LANGUAGE, "English").apply()
            "English"
        } else {
            storedLanguage
        }
        _dailyUsageTargetMinutes.value =
            prefs.getInt(KEY_DAILY_TARGET_MINUTES, 90).coerceIn(MIN_TARGET_MINUTES, MAX_TARGET_MINUTES)
        _humorEnabled.value = prefs.getBoolean(KEY_HUMOR_ENABLED, true)
        _baselineResetAtMs.value = prefs.getLong(KEY_BASELINE_RESET_AT, 0L).coerceAtLeast(0L)
        _baselineSnapshotJson.value = prefs.getString(KEY_BASELINE_SNAPSHOT_JSON, "") ?: ""
        _habitBaselineStateJson.value = prefs.getString(KEY_HABIT_BASELINE_JSON, "") ?: ""
        _pillSnoozeUntilMs.value = prefs.getLong(KEY_PILL_SNOOZE_UNTIL, 0L).coerceAtLeast(0L)
        _pillHiddenDayKey.value = prefs.getString(KEY_PILL_HIDDEN_DAY, "") ?: ""
        _takeHomeOnBreakStart.value = prefs.getBoolean(KEY_TAKE_HOME_ON_BREAK, false)
        _soundEffectsEnabled.value = prefs.getBoolean(KEY_SOUND_EFFECTS, true)
        syncDailyReelDate()
    }

    fun setConsentGiven(value: Boolean) {
        _consentGiven.value = value
        prefs.edit().putBoolean(KEY_CONSENT, value).apply()
        // First consent arms collection unless the user already made a choice.
        if (value && !prefs.contains(KEY_COLLECTION)) {
            setCollectionEnabled(true)
        }
    }

    fun setCollectionEnabled(value: Boolean) {
        _collectionEnabled.value = value
        prefs.edit().putBoolean(KEY_COLLECTION, value).apply()
    }

    fun setOverlayEnabled(value: Boolean) {
        _overlayEnabled.value = value
        prefs.edit().putBoolean(KEY_OVERLAY, value).apply()
    }

    fun setOverlayDetailed(value: Boolean) {
        _overlayDetailed.value = value
        prefs.edit().putBoolean(KEY_OVERLAY_DETAILED, value).apply()
    }

    fun setOverlayUseSystemWindow(value: Boolean) {
        _overlayUseSystemWindow.value = value
        prefs.edit().putBoolean(KEY_OVERLAY_USE_SYSTEM, value).apply()
    }

    fun setOverlayShowAlways(value: Boolean) {
        _overlayShowAlways.value = value
        prefs.edit().putBoolean(KEY_OVERLAY_SHOW_ALWAYS, value).apply()
    }

    fun setDiscoveryMode(value: Boolean) {
        _discoveryMode.value = value
        prefs.edit().putBoolean(KEY_DISCOVERY, value).apply()
    }

    fun overlayX(): Int = if (::prefs.isInitialized) prefs.getInt(KEY_OVERLAY_X, 24) else 24

    fun overlayY(): Int = if (::prefs.isInitialized) prefs.getInt(KEY_OVERLAY_Y, 240) else 240

    fun overlayCenterOffsetX(): Int =
        if (::prefs.isInitialized) prefs.getInt(KEY_OVERLAY_CENTER_OFFSET_X, 0) else 0

    fun setOverlayPosition(x: Int, y: Int) {
        prefs.edit()
            .putInt(KEY_OVERLAY_X, x)
            .putInt(KEY_OVERLAY_Y, y)
            .apply()
    }

    fun setOverlayCenterPosition(offsetX: Int, y: Int) {
        if (!::prefs.isInitialized) return
        prefs.edit()
            .putInt(KEY_OVERLAY_CENTER_OFFSET_X, offsetX)
            .putInt(KEY_OVERLAY_Y, y)
            .apply()
    }

    fun snoozePillFor(durationMs: Long, nowMs: Long = System.currentTimeMillis()) {
        val until = (nowMs + durationMs.coerceAtLeast(0L)).coerceAtLeast(0L)
        _pillSnoozeUntilMs.value = until
        if (::prefs.isInitialized) prefs.edit().putLong(KEY_PILL_SNOOZE_UNTIL, until).apply()
    }

    fun hidePillForToday(todayKey: String) {
        _pillHiddenDayKey.value = todayKey
        if (::prefs.isInitialized) prefs.edit().putString(KEY_PILL_HIDDEN_DAY, todayKey).apply()
    }

    fun clearPillSuppression() {
        _pillSnoozeUntilMs.value = 0L
        _pillHiddenDayKey.value = ""
        if (::prefs.isInitialized) {
            prefs.edit().remove(KEY_PILL_SNOOZE_UNTIL).remove(KEY_PILL_HIDDEN_DAY).apply()
        }
    }

    fun isPillSuppressed(nowMs: Long = System.currentTimeMillis(), todayKey: String): Boolean {
        if (_pillHiddenDayKey.value == todayKey && todayKey.isNotBlank()) return true
        return _pillSnoozeUntilMs.value > nowMs
    }

    @Synchronized
    fun syncDailyReelDate(todayKey: String = LocalDate.now().toString()): Int {
        if (!::prefs.isInitialized) return _dailyReelCount.value
        val storedDate = prefs.getString(KEY_DAILY_REEL_DATE, "").orEmpty()
        if (storedDate == todayKey) {
            val saved = prefs.getInt(KEY_DAILY_REEL_COUNT, 0).coerceAtLeast(0)
            if (_dailyReelCount.value != saved) {
                _dailyReelCount.value = saved
            }
            val savedBaseline = prefs.getInt(KEY_DAILY_BREAK_BASELINE, 0).coerceAtLeast(0)
            if (_dailyBreakBaseline.value != savedBaseline) {
                _dailyBreakBaseline.value = savedBaseline
            }
            return saved
        }
        _dailyReelCount.value = 0
        _dailyBreakBaseline.value = 0
        prefs.edit()
            .putString(KEY_DAILY_REEL_DATE, todayKey)
            .putInt(KEY_DAILY_REEL_COUNT, 0)
            .putInt(KEY_DAILY_BREAK_BASELINE, 0)
            .apply()
        return 0
    }

    @Synchronized
    fun incrementDailyReelCount(todayKey: String = LocalDate.now().toString()): Int {
        val current = syncDailyReelDate(todayKey)
        val next = current + 1
        _dailyReelCount.value = next
        if (::prefs.isInitialized) {
            prefs.edit()
                .putString(KEY_DAILY_REEL_DATE, todayKey)
                .putInt(KEY_DAILY_REEL_COUNT, next)
                .apply()
        }
        return next
    }

    @Synchronized
    fun setDailyBreakBaseline(baselineCount: Int, todayKey: String = LocalDate.now().toString()) {
        syncDailyReelDate(todayKey)
        val clamped = baselineCount.coerceAtLeast(0)
        _dailyBreakBaseline.value = clamped
        if (::prefs.isInitialized) {
            prefs.edit()
                .putString(KEY_DAILY_REEL_DATE, todayKey)
                .putInt(KEY_DAILY_BREAK_BASELINE, clamped)
                .apply()
        }
    }

    fun setTakeHomeOnBreakStart(enabled: Boolean) {
        _takeHomeOnBreakStart.value = enabled
        if (::prefs.isInitialized) prefs.edit().putBoolean(KEY_TAKE_HOME_ON_BREAK, enabled).apply()
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        _soundEffectsEnabled.value = enabled
        if (::prefs.isInitialized) prefs.edit().putBoolean(KEY_SOUND_EFFECTS, enabled).apply()
    }

    data class PendingRewardEntry(val kind: Int, val value: Int, val tier: Int, val epochMs: Long)

    fun enqueuePendingReward(kind: Int, value: Int, tier: Int = 3, epochMs: Long = System.currentTimeMillis()) {
        if (!::prefs.isInitialized) return
        val existing = peekPendingRewards()
        val updated = (existing + PendingRewardEntry(kind, value, tier, epochMs)).takeLast(12)
        val raw = updated.joinToString(";") { "${it.kind},${it.value},${it.tier},${it.epochMs}" }
        prefs.edit().putString(KEY_PENDING_REWARDS, raw).apply()
    }

    fun peekPendingRewards(): List<PendingRewardEntry> {
        if (!::prefs.isInitialized) return emptyList()
        val raw = prefs.getString(KEY_PENDING_REWARDS, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { token ->
            val parts = token.split(",")
            if (parts.size != 4) return@mapNotNull null
            val k = parts[0].toIntOrNull() ?: return@mapNotNull null
            val v = parts[1].toIntOrNull() ?: return@mapNotNull null
            val t = parts[2].toIntOrNull() ?: return@mapNotNull null
            val ts = parts[3].toLongOrNull() ?: return@mapNotNull null
            PendingRewardEntry(k, v, t, ts)
        }
    }

    fun consumePendingRewards(): List<PendingRewardEntry> {
        val list = peekPendingRewards()
        if (::prefs.isInitialized && list.isNotEmpty()) {
            prefs.edit().remove(KEY_PENDING_REWARDS).apply()
        }
        return list
    }

    fun lastRecapWeekKey(): String =
        if (::prefs.isInitialized) prefs.getString(KEY_LAST_RECAP_WEEK, "").orEmpty() else ""

    fun setLastRecapWeekKey(weekKey: String) {
        if (::prefs.isInitialized) prefs.edit().putString(KEY_LAST_RECAP_WEEK, weekKey).apply()
    }

    fun totalReclaimedMinutes(): Int =
        if (::prefs.isInitialized) prefs.getInt(KEY_RECLAIMED_MINUTES, 0).coerceAtLeast(0) else 0

    fun addReclaimedMinutes(minutes: Int) {
        if (!::prefs.isInitialized || minutes <= 0) return
        val next = totalReclaimedMinutes() + minutes
        prefs.edit().putInt(KEY_RECLAIMED_MINUTES, next).apply()
    }

    fun setAutoOcrEnabled(value: Boolean) {
        _autoOcrEnabled.value = value
        prefs.edit().putBoolean(KEY_AUTO_OCR, value).apply()
    }

    fun setOnboardingStep(step: Int) {
        val clamped = step.coerceIn(0, MAX_STEP)
        _onboardingStep.value = clamped
        prefs.edit().putInt(KEY_ONBOARDING_STEP, clamped).apply()
    }

    fun setUserDisplayName(name: String) {
        val sanitized = name.trim().take(MAX_NAME_LENGTH)
        _userDisplayName.value = sanitized
        prefs.edit().putString(KEY_USER_NAME, sanitized).apply()
    }

    fun setSelfReportedDailyHabit(habit: String) {
        _selfReportedDailyHabit.value = habit
        prefs.edit().putString(KEY_DAILY_HABIT, habit).apply()
    }

    fun toggleContentInterest(interest: String) {
        val updated = _contentInterests.value.let {
            if (it.contains(interest)) it - interest else it + interest
        }
        _contentInterests.value = updated
        prefs.edit().putStringSet(KEY_INTERESTS, updated.toSet()).apply()
    }

    fun toggleScrollTime(slot: String) {
        val updated = _typicalScrollTimes.value.let {
            if (it.contains(slot)) it - slot else it + slot
        }
        _typicalScrollTimes.value = updated
        prefs.edit().putStringSet(KEY_SCROLL_TIMES, updated.toSet()).apply()
    }

    fun setBedtimeHour(hour24: Int) {
        setBedtimeMinutes(hour24.coerceIn(0, 23) * 60)
    }

    fun setBedtimeTime(hour24: Int, minute: Int) {
        val h = hour24.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        setBedtimeMinutes(h * 60 + m)
    }

    fun setBedtimeMinutes(minuteOfDay: Int) {
        val clamped = minuteOfDay.coerceIn(0, MAX_MINUTE_OF_DAY)
        val hour = clamped / 60
        _bedtimeMinutes.value = clamped
        _bedtimeHour.value = hour
        if (::prefs.isInitialized) {
            prefs.edit()
                .putInt(KEY_BEDTIME_MINUTES, clamped)
                .putInt(KEY_BEDTIME_HOUR, hour)
                .apply()
        }
    }

    fun setWakeupTime(hour24: Int, minute: Int) {
        val h = hour24.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        setWakeupMinutes(h * 60 + m)
    }

    fun setWakeupMinutes(minuteOfDay: Int) {
        val clamped = minuteOfDay.coerceIn(0, MAX_MINUTE_OF_DAY)
        _wakeupMinutes.value = clamped
        if (::prefs.isInitialized) {
            prefs.edit().putInt(KEY_WAKEUP_MINUTES, clamped).apply()
        }
    }

    fun toggleAlternativeActivity(activity: String) {
        val updated = _alternativeActivities.value.let {
            if (it.contains(activity)) it - activity else it + activity
        }
        _alternativeActivities.value = updated
        prefs.edit().putStringSet(KEY_ALTERNATIVES, updated.toSet()).apply()
    }

    fun setReminderPersonality(personality: String) {
        _reminderPersonality.value = personality
        prefs.edit().putString(KEY_REMINDER_TONE, personality).apply()
    }

    fun setReminderFrequency(frequency: String) {
        _reminderFrequency.value = frequency
        prefs.edit().putString(KEY_REMINDER_FREQ, frequency).apply()
    }

    fun setPreferredLanguage(language: String) {
        _preferredLanguage.value = language
        prefs.edit().putString(KEY_LANGUAGE, language).apply()
    }

    fun setDailyUsageTargetMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(MIN_TARGET_MINUTES, MAX_TARGET_MINUTES)
        _dailyUsageTargetMinutes.value = clamped
        prefs.edit().putInt(KEY_DAILY_TARGET_MINUTES, clamped).apply()
    }

    fun setHumorEnabled(enabled: Boolean) {
        _humorEnabled.value = enabled
        prefs.edit().putBoolean(KEY_HUMOR_ENABLED, enabled).apply()
    }

    fun addAlternativeActivity(activity: String): String? {
        val sanitized = activity.trim().take(MAX_ACTIVITY_LENGTH)
        if (sanitized.length < 2) {
            return "Enter at least 2 characters"
        }
        val current = _alternativeActivities.value
        if (current.any { it.equals(sanitized, ignoreCase = true) }) {
            return "Activity is already in your list"
        }
        if (current.size >= MAX_ALTERNATIVE_ACTIVITIES) {
            return "Maximum $MAX_ALTERNATIVE_ACTIVITIES saved activities reached"
        }
        val updated = current + sanitized
        _alternativeActivities.value = updated
        prefs.edit().putStringSet(KEY_ALTERNATIVES, updated.toSet()).apply()
        return null
    }

    fun setBaselineResetAtMs(epochMs: Long) {
        val safe = epochMs.coerceAtLeast(0L)
        _baselineResetAtMs.value = safe
        prefs.edit().putLong(KEY_BASELINE_RESET_AT, safe).apply()
    }

    fun setBaselineSnapshotJson(json: String) {
        _baselineSnapshotJson.value = json
        prefs.edit().putString(KEY_BASELINE_SNAPSHOT_JSON, json).apply()
    }

    fun setHabitBaselineStateJson(json: String) {
        _habitBaselineStateJson.value = json
        if (::prefs.isInitialized) {
            prefs.edit().putString(KEY_HABIT_BASELINE_JSON, json).apply()
        }
    }

    fun clearHabitBaseline() {
        setHabitBaselineStateJson("")
    }

    fun lastUsageSyncMs(): Long =
        if (::prefs.isInitialized) prefs.getLong(KEY_LAST_USAGE_SYNC_MS, 0L).coerceAtLeast(0L) else 0L

    fun setLastUsageSyncMs(epochMs: Long) {
        if (::prefs.isInitialized) {
            prefs.edit().putLong(KEY_LAST_USAGE_SYNC_MS, epochMs.coerceAtLeast(0L)).apply()
        }
    }

    fun resetBaseline() {
        setBaselineSnapshotJson("")
        setBaselineResetAtMs(System.currentTimeMillis())
    }

    /**
     * Clears all persisted preferences and restores defaults for a clean local logout/reset.
     */
    fun resetAll() {
        if (::prefs.isInitialized) {
            prefs.edit().clear().apply()
        }
        _collectionEnabled.value = false
        _overlayEnabled.value = true
        _overlayDetailed.value = false
        _overlayUseSystemWindow.value = false
        _overlayShowAlways.value = false
        _discoveryMode.value = false
        _autoOcrEnabled.value = true
        _onboardingStep.value = 0
        _userDisplayName.value = ""
        _selfReportedDailyHabit.value = ""
        _contentInterests.value = emptySet()
        _typicalScrollTimes.value = emptySet()
        _bedtimeHour.value = 23
        _bedtimeMinutes.value = DEFAULT_BEDTIME_MINUTES
        _wakeupMinutes.value = DEFAULT_WAKEUP_MINUTES
        _alternativeActivities.value = emptySet()
        _reminderPersonality.value = "Supportive"
        _reminderFrequency.value = "Balanced"
        _preferredLanguage.value = "English"
        _dailyUsageTargetMinutes.value = 90
        _humorEnabled.value = true
        _baselineResetAtMs.value = 0L
        _baselineSnapshotJson.value = ""
        _habitBaselineStateJson.value = ""
        _pillSnoozeUntilMs.value = 0L
        _pillHiddenDayKey.value = ""
        _dailyReelCount.value = 0
        _dailyBreakBaseline.value = 0
        _takeHomeOnBreakStart.value = false
        _soundEffectsEnabled.value = true
        _consentGiven.value = false
    }
}
