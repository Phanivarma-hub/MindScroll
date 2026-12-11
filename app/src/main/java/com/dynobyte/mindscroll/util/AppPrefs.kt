package com.dynobyte.mindscroll.util

import android.content.Context
import android.content.SharedPreferences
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
    private const val KEY_OVERLAY_Y = "overlay_y"
    private const val KEY_DISCOVERY = "discovery_mode"
    private const val KEY_VERBOSE = "verbose_logging"
    private const val KEY_AUTO_OCR = "auto_ocr_enabled"
    private const val KEY_ONBOARDING_STEP = "onboarding_step"
    private const val KEY_USER_NAME = "user_display_name"
    private const val KEY_DAILY_HABIT = "self_reported_daily_habit"
    private const val KEY_INTERESTS = "content_interests"
    private const val KEY_SCROLL_TIMES = "typical_scroll_times"
    private const val KEY_BEDTIME_HOUR = "bedtime_hour"
    private const val KEY_ALTERNATIVES = "alternative_activities"
    private const val KEY_REMINDER_TONE = "reminder_personality"
    private const val KEY_REMINDER_FREQ = "reminder_frequency"
    private const val KEY_LANGUAGE = "preferred_language"
    private const val KEY_DAILY_TARGET_MINUTES = "daily_usage_target_minutes"
    private const val KEY_HUMOR_ENABLED = "humor_enabled"
    private const val KEY_EXIT_MOMENTS_ENABLED = "exit_moments_enabled"
    private const val KEY_EXIT_MOMENT_FREQ = "exit_moment_frequency"
    private const val KEY_EXIT_MUTED_UNTIL = "exit_moments_muted_until_ms"
    private const val KEY_EXIT_DISMISSED_COUNT = "exit_moments_dismissed_count"
    private const val KEY_INTERVENTIONS_ENABLED = "interventions_enabled"
    private const val KEY_NUDGE_THRESHOLD_MIN = "nudge_threshold_minutes"
    private const val KEY_NUDGE_COOLDOWN_MIN = "nudge_cooldown_minutes"
    private const val KEY_QUIET_HOURS_ENABLED = "quiet_hours_enabled"
    private const val KEY_QUIET_START_HOUR = "quiet_hours_start_hour"
    private const val KEY_QUIET_END_HOUR = "quiet_hours_end_hour"
    private const val KEY_NUDGE_SNOOZED_UNTIL = "nudge_snoozed_until_ms"
    private const val KEY_LAST_NUDGE_AT = "last_nudge_triggered_at_ms"
    private const val KEY_BASELINE_RESET_AT = "baseline_reset_at_ms"
    private const val KEY_BASELINE_SNAPSHOT_JSON = "baseline_snapshot_json"

    private const val MAX_NAME_LENGTH = 32
    private const val MAX_ACTIVITY_LENGTH = 40
    private const val MAX_ALTERNATIVE_ACTIVITIES = 20
    private const val MIN_TARGET_MINUTES = 15
    private const val MAX_TARGET_MINUTES = 480
    private const val MAX_STEP = 10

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

    private val _exitMomentsEnabled = MutableStateFlow(true)
    val exitMomentsEnabled: StateFlow<Boolean> = _exitMomentsEnabled.asStateFlow()

    private val _exitMomentFrequency = MutableStateFlow("Balanced")
    val exitMomentFrequency: StateFlow<String> = _exitMomentFrequency.asStateFlow()

    private val _exitMomentsMutedUntilMs = MutableStateFlow(0L)
    val exitMomentsMutedUntilMs: StateFlow<Long> = _exitMomentsMutedUntilMs.asStateFlow()

    private val _exitMomentsDismissedCount = MutableStateFlow(0)
    val exitMomentsDismissedCount: StateFlow<Int> = _exitMomentsDismissedCount.asStateFlow()

    private val _interventionsEnabled = MutableStateFlow(true)
    val interventionsEnabled: StateFlow<Boolean> = _interventionsEnabled.asStateFlow()

    private val _nudgeThresholdMinutes = MutableStateFlow(15)
    val nudgeThresholdMinutes: StateFlow<Int> = _nudgeThresholdMinutes.asStateFlow()

    private val _nudgeCooldownMinutes = MutableStateFlow(15)
    val nudgeCooldownMinutes: StateFlow<Int> = _nudgeCooldownMinutes.asStateFlow()

    private val _quietHoursEnabled = MutableStateFlow(true)
    val quietHoursEnabled: StateFlow<Boolean> = _quietHoursEnabled.asStateFlow()

    private val _quietHoursStartHour = MutableStateFlow(23)
    val quietHoursStartHour: StateFlow<Int> = _quietHoursStartHour.asStateFlow()

    private val _quietHoursEndHour = MutableStateFlow(7)
    val quietHoursEndHour: StateFlow<Int> = _quietHoursEndHour.asStateFlow()

    private val _nudgeSnoozedUntilMs = MutableStateFlow(0L)
    val nudgeSnoozedUntilMs: StateFlow<Long> = _nudgeSnoozedUntilMs.asStateFlow()

    private val _lastNudgeTriggeredAtMs = MutableStateFlow(0L)
    val lastNudgeTriggeredAtMs: StateFlow<Long> = _lastNudgeTriggeredAtMs.asStateFlow()

    private val _baselineResetAtMs = MutableStateFlow(0L)
    val baselineResetAtMs: StateFlow<Long> = _baselineResetAtMs.asStateFlow()

    private val _baselineSnapshotJson = MutableStateFlow("")
    val baselineSnapshotJson: StateFlow<String> = _baselineSnapshotJson.asStateFlow()

    private val _collectionEnabled = MutableStateFlow(false)
    val collectionEnabled: StateFlow<Boolean> = _collectionEnabled.asStateFlow()

    private val _overlayEnabled = MutableStateFlow(false)
    val overlayEnabled: StateFlow<Boolean> = _overlayEnabled.asStateFlow()

    private val _overlayDetailed = MutableStateFlow(false)
    val overlayDetailed: StateFlow<Boolean> = _overlayDetailed.asStateFlow()

    private val _overlayUseSystemWindow = MutableStateFlow(false)
    val overlayUseSystemWindow: StateFlow<Boolean> = _overlayUseSystemWindow.asStateFlow()

    private val _overlayShowAlways = MutableStateFlow(false)
    val overlayShowAlways: StateFlow<Boolean> = _overlayShowAlways.asStateFlow()

    private val _discoveryMode = MutableStateFlow(false)
    val discoveryMode: StateFlow<Boolean> = _discoveryMode.asStateFlow()

    private val _verboseLogging = MutableStateFlow(false)
    val verboseLogging: StateFlow<Boolean> = _verboseLogging.asStateFlow()

    private val _autoOcrEnabled = MutableStateFlow(true)
    val autoOcrEnabled: StateFlow<Boolean> = _autoOcrEnabled.asStateFlow()

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val consent = prefs.getBoolean(KEY_CONSENT, false)
        _consentGiven.value = consent
        // Set-it-and-forget-it: once consent is given the app is armed by default. A user
        // pause is stored explicitly and survives restarts.
        _collectionEnabled.value = prefs.getBoolean(KEY_COLLECTION, consent)
        _overlayEnabled.value = prefs.getBoolean(KEY_OVERLAY, false)
        _overlayDetailed.value = prefs.getBoolean(KEY_OVERLAY_DETAILED, false)
        _overlayUseSystemWindow.value = prefs.getBoolean(KEY_OVERLAY_USE_SYSTEM, false)
        _overlayShowAlways.value = prefs.getBoolean(KEY_OVERLAY_SHOW_ALWAYS, false)
        _discoveryMode.value = prefs.getBoolean(KEY_DISCOVERY, false)
        _verboseLogging.value = prefs.getBoolean(KEY_VERBOSE, false)
        _autoOcrEnabled.value = prefs.getBoolean(KEY_AUTO_OCR, true)
        _onboardingStep.value = prefs.getInt(KEY_ONBOARDING_STEP, 0).coerceIn(0, MAX_STEP)
        _userDisplayName.value = prefs.getString(KEY_USER_NAME, "")?.take(MAX_NAME_LENGTH) ?: ""
        _selfReportedDailyHabit.value = prefs.getString(KEY_DAILY_HABIT, "") ?: ""
        _contentInterests.value = prefs.getStringSet(KEY_INTERESTS, emptySet())?.toSet() ?: emptySet()
        _typicalScrollTimes.value = prefs.getStringSet(KEY_SCROLL_TIMES, emptySet())?.toSet() ?: emptySet()
        _bedtimeHour.value = prefs.getInt(KEY_BEDTIME_HOUR, 23).coerceIn(0, 23)
        _alternativeActivities.value = prefs.getStringSet(KEY_ALTERNATIVES, emptySet())?.toSet() ?: emptySet()
        _reminderPersonality.value = prefs.getString(KEY_REMINDER_TONE, "Supportive") ?: "Supportive"
        _reminderFrequency.value = prefs.getString(KEY_REMINDER_FREQ, "Balanced") ?: "Balanced"
        _preferredLanguage.value = prefs.getString(KEY_LANGUAGE, "English") ?: "English"
        _dailyUsageTargetMinutes.value =
            prefs.getInt(KEY_DAILY_TARGET_MINUTES, 90).coerceIn(MIN_TARGET_MINUTES, MAX_TARGET_MINUTES)
        _humorEnabled.value = prefs.getBoolean(KEY_HUMOR_ENABLED, true)
        _exitMomentsEnabled.value = prefs.getBoolean(KEY_EXIT_MOMENTS_ENABLED, true)
        _exitMomentFrequency.value = prefs.getString(KEY_EXIT_MOMENT_FREQ, "Balanced") ?: "Balanced"
        _exitMomentsMutedUntilMs.value = prefs.getLong(KEY_EXIT_MUTED_UNTIL, 0L).coerceAtLeast(0L)
        _exitMomentsDismissedCount.value = prefs.getInt(KEY_EXIT_DISMISSED_COUNT, 0).coerceAtLeast(0)
        _interventionsEnabled.value = prefs.getBoolean(KEY_INTERVENTIONS_ENABLED, true)
        _nudgeThresholdMinutes.value = prefs.getInt(KEY_NUDGE_THRESHOLD_MIN, 15).coerceIn(5, 60)
        _nudgeCooldownMinutes.value = prefs.getInt(KEY_NUDGE_COOLDOWN_MIN, 15).coerceIn(5, 120)
        _quietHoursEnabled.value = prefs.getBoolean(KEY_QUIET_HOURS_ENABLED, true)
        _quietHoursStartHour.value = prefs.getInt(KEY_QUIET_START_HOUR, 23).coerceIn(0, 23)
        _quietHoursEndHour.value = prefs.getInt(KEY_QUIET_END_HOUR, 7).coerceIn(0, 23)
        _nudgeSnoozedUntilMs.value = prefs.getLong(KEY_NUDGE_SNOOZED_UNTIL, 0L).coerceAtLeast(0L)
        _lastNudgeTriggeredAtMs.value = prefs.getLong(KEY_LAST_NUDGE_AT, 0L).coerceAtLeast(0L)
        _baselineResetAtMs.value = prefs.getLong(KEY_BASELINE_RESET_AT, 0L).coerceAtLeast(0L)
        _baselineSnapshotJson.value = prefs.getString(KEY_BASELINE_SNAPSHOT_JSON, "") ?: ""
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

    fun setOverlayPosition(x: Int, y: Int) {
        prefs.edit()
            .putInt(KEY_OVERLAY_X, x)
            .putInt(KEY_OVERLAY_Y, y)
            .apply()
    }

    fun setVerboseLogging(value: Boolean) {
        _verboseLogging.value = value
        prefs.edit().putBoolean(KEY_VERBOSE, value).apply()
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
        val clamped = hour24.coerceIn(0, 23)
        _bedtimeHour.value = clamped
        prefs.edit().putInt(KEY_BEDTIME_HOUR, clamped).apply()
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

    fun setExitMomentsEnabled(enabled: Boolean) {
        _exitMomentsEnabled.value = enabled
        prefs.edit().putBoolean(KEY_EXIT_MOMENTS_ENABLED, enabled).apply()
    }

    fun setExitMomentFrequency(frequency: String) {
        _exitMomentFrequency.value = frequency
        prefs.edit().putString(KEY_EXIT_MOMENT_FREQ, frequency).apply()
    }

    fun setExitMomentsMutedUntilMs(epochMs: Long) {
        val safe = epochMs.coerceAtLeast(0L)
        _exitMomentsMutedUntilMs.value = safe
        prefs.edit().putLong(KEY_EXIT_MUTED_UNTIL, safe).apply()
    }

    fun incrementExitMomentsDismissed() {
        val next = _exitMomentsDismissedCount.value + 1
        _exitMomentsDismissedCount.value = next
        prefs.edit().putInt(KEY_EXIT_DISMISSED_COUNT, next).apply()
    }

    fun setInterventionsEnabled(enabled: Boolean) {
        _interventionsEnabled.value = enabled
        prefs.edit().putBoolean(KEY_INTERVENTIONS_ENABLED, enabled).apply()
    }

    fun setNudgeThresholdMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(5, 60)
        _nudgeThresholdMinutes.value = clamped
        prefs.edit().putInt(KEY_NUDGE_THRESHOLD_MIN, clamped).apply()
    }

    fun setNudgeCooldownMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(5, 120)
        _nudgeCooldownMinutes.value = clamped
        prefs.edit().putInt(KEY_NUDGE_COOLDOWN_MIN, clamped).apply()
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        _quietHoursEnabled.value = enabled
        prefs.edit().putBoolean(KEY_QUIET_HOURS_ENABLED, enabled).apply()
    }

    fun setQuietHoursStartHour(hour24: Int) {
        val clamped = hour24.coerceIn(0, 23)
        _quietHoursStartHour.value = clamped
        prefs.edit().putInt(KEY_QUIET_START_HOUR, clamped).apply()
    }

    fun setQuietHoursEndHour(hour24: Int) {
        val clamped = hour24.coerceIn(0, 23)
        _quietHoursEndHour.value = clamped
        prefs.edit().putInt(KEY_QUIET_END_HOUR, clamped).apply()
    }

    fun setNudgeSnoozedUntilMs(epochMs: Long) {
        val safe = epochMs.coerceAtLeast(0L)
        _nudgeSnoozedUntilMs.value = safe
        prefs.edit().putLong(KEY_NUDGE_SNOOZED_UNTIL, safe).apply()
    }

    fun setLastNudgeTriggeredAtMs(epochMs: Long) {
        val safe = epochMs.coerceAtLeast(0L)
        _lastNudgeTriggeredAtMs.value = safe
        prefs.edit().putLong(KEY_LAST_NUDGE_AT, safe).apply()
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
        _overlayEnabled.value = false
        _overlayDetailed.value = false
        _overlayUseSystemWindow.value = false
        _overlayShowAlways.value = false
        _discoveryMode.value = false
        _verboseLogging.value = false
        _autoOcrEnabled.value = true
        _onboardingStep.value = 0
        _userDisplayName.value = ""
        _selfReportedDailyHabit.value = ""
        _contentInterests.value = emptySet()
        _typicalScrollTimes.value = emptySet()
        _bedtimeHour.value = 23
        _alternativeActivities.value = emptySet()
        _reminderPersonality.value = "Supportive"
        _reminderFrequency.value = "Balanced"
        _preferredLanguage.value = "English"
        _dailyUsageTargetMinutes.value = 90
        _humorEnabled.value = true
        _exitMomentsEnabled.value = true
        _exitMomentFrequency.value = "Balanced"
        _exitMomentsMutedUntilMs.value = 0L
        _exitMomentsDismissedCount.value = 0
        _interventionsEnabled.value = true
        _nudgeThresholdMinutes.value = 15
        _nudgeCooldownMinutes.value = 15
        _quietHoursEnabled.value = true
        _quietHoursStartHour.value = 23
        _quietHoursEndHour.value = 7
        _nudgeSnoozedUntilMs.value = 0L
        _lastNudgeTriggeredAtMs.value = 0L
        _baselineResetAtMs.value = 0L
        _baselineSnapshotJson.value = ""
        _consentGiven.value = false
    }
}
