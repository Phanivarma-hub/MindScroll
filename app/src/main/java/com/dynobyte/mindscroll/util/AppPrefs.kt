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

    private lateinit var prefs: SharedPreferences

    private val _consentGiven = MutableStateFlow(false)
    val consentGiven: StateFlow<Boolean> = _consentGiven.asStateFlow()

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
}
