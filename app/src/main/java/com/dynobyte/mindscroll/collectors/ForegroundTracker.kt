package com.dynobyte.mindscroll.collectors

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ForegroundInfo(
    val packageName: String,
    val updatedAt: Long
)

object ForegroundTracker {
    private val _current = MutableStateFlow<ForegroundInfo?>(null)
    val current: StateFlow<ForegroundInfo?> = _current.asStateFlow()

    @Synchronized
    fun update(packageName: String, timestamp: Long = System.currentTimeMillis()) {
        if (packageName.isBlank()) return
        val existing = _current.value
        if (existing == null || timestamp >= existing.updatedAt) {
            _current.value = ForegroundInfo(packageName, timestamp)
        }
    }

    fun clear() {
        _current.value = null
    }
}
