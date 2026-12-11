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
    private const val KEY_CUSTOM = "custom"

    private lateinit var prefs: SharedPreferences

    private val _enabled = MutableStateFlow(DEFAULT_PACKAGES)
    val enabled: StateFlow<Set<String>> = _enabled.asStateFlow()

    private val _custom = MutableStateFlow<Set<String>>(emptySet())
    val custom: StateFlow<Set<String>> = _custom.asStateFlow()

    private val packageNameRegex =
        Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        _custom.value = prefs.getStringSet(KEY_CUSTOM, emptySet())?.toSet() ?: emptySet()
        val storedEnabled = if (prefs.contains(KEY_ENABLED)) {
            prefs.getStringSet(KEY_ENABLED, emptySet())?.toSet() ?: emptySet()
        } else {
            DEFAULT_PACKAGES
        }
        // Older builds watched TikTok, X, and Chrome by default. Drop those stale
        // defaults while keeping any package the user added explicitly.
        _enabled.value = storedEnabled.intersect(DEFAULT_PACKAGES + _custom.value)
    }

    fun isWatched(packageName: String): Boolean = _enabled.value.contains(packageName)

    fun isDefaultPackage(packageName: String): Boolean = DEFAULT_PACKAGES.contains(packageName)

    fun allKnownPackages(): Set<String> = DEFAULT_PACKAGES + _custom.value

    fun toggle(packageName: String) {
        val current = _enabled.value
        _enabled.value = if (current.contains(packageName)) {
            current - packageName
        } else {
            current + packageName
        }
        persist()
    }

    fun addCustom(packageName: String): Boolean {
        val trimmed = packageName.trim()
        if (!isValidPackageName(trimmed)) return false
        if (DEFAULT_PACKAGES.contains(trimmed) || _custom.value.contains(trimmed)) return false
        _custom.value = _custom.value + trimmed
        _enabled.value = _enabled.value + trimmed
        persist()
        return true
    }

    fun removeCustom(packageName: String) {
        if (!_custom.value.contains(packageName)) return
        _custom.value = _custom.value - packageName
        _enabled.value = _enabled.value - packageName
        persist()
    }

    fun resetToDefaults() {
        _custom.value = emptySet()
        _enabled.value = DEFAULT_PACKAGES
        if (::prefs.isInitialized) {
            prefs.edit().clear().apply()
        }
    }

    fun isValidPackageName(packageName: String): Boolean =
        packageNameRegex.matches(packageName.trim())

    private fun persist() {
        prefs.edit()
            .putStringSet(KEY_ENABLED, _enabled.value)
            .putStringSet(KEY_CUSTOM, _custom.value)
            .apply()
    }
}
