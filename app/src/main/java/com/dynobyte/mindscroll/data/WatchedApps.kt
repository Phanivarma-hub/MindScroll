package com.dynobyte.mindscroll.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object WatchedApps {
    const val INSTAGRAM = "com.instagram.android"
    const val YOUTUBE = "com.google.android.youtube"

    val DEFAULT_PACKAGES: Set<String> = setOf(YOUTUBE, INSTAGRAM)

    private const val PREFS_NAME = "mindscroll_watched_apps"
    private const val KEY_ENABLED = "enabled"
    private const val LEGACY_KEY_CUSTOM = "custom"

    private lateinit var prefs: SharedPreferences

    private val _enabled = MutableStateFlow(DEFAULT_PACKAGES)
    val enabled: StateFlow<Set<String>> = _enabled.asStateFlow()

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val storedEnabled = if (prefs.contains(KEY_ENABLED)) {
            prefs.getStringSet(KEY_ENABLED, emptySet())?.toSet() ?: emptySet()
        } else {
            DEFAULT_PACKAGES
        }
        // Only built-in default packages (YouTube and Instagram) are supported;
        // drop any legacy defaults or previously stored custom packages.
        val sanitized = storedEnabled.intersect(DEFAULT_PACKAGES)
        _enabled.value = sanitized
        if (prefs.contains(LEGACY_KEY_CUSTOM) || sanitized != storedEnabled) {
            prefs.edit()
                .remove(LEGACY_KEY_CUSTOM)
                .putStringSet(KEY_ENABLED, sanitized)
                .apply()
        }
    }

    fun isWatched(packageName: String): Boolean = _enabled.value.contains(packageName)

    fun toggle(packageName: String) {
        if (!DEFAULT_PACKAGES.contains(packageName)) return
        val current = _enabled.value
        _enabled.value = if (current.contains(packageName)) {
            current - packageName
        } else {
            current + packageName
        }
        persist()
    }

    fun resetToDefaults() {
        _enabled.value = DEFAULT_PACKAGES
        if (::prefs.isInitialized) {
            prefs.edit().clear().apply()
        }
    }

    private fun persist() {
        prefs.edit()
            .putStringSet(KEY_ENABLED, _enabled.value)
            .apply()
    }
}
