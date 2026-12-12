package com.dynobyte.mindscroll.debug

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object HealthState {
    private val _accessibilityConnected = MutableStateFlow(false)
    val accessibilityConnected: StateFlow<Boolean> = _accessibilityConnected.asStateFlow()

    private val _screenCaptureRunning = MutableStateFlow(false)
    val screenCaptureRunning: StateFlow<Boolean> = _screenCaptureRunning.asStateFlow()

    private val _lastOcrAt = MutableStateFlow<Long?>(null)
    val lastOcrAt: StateFlow<Long?> = _lastOcrAt.asStateFlow()

    private val _overlayAttached = MutableStateFlow(false)
    val overlayAttached: StateFlow<Boolean> = _overlayAttached.asStateFlow()

    fun setAccessibilityConnected(connected: Boolean) {
        _accessibilityConnected.value = connected
    }

    fun setScreenCaptureRunning(running: Boolean) {
        _screenCaptureRunning.value = running
    }

    fun setLastOcrAt(timestamp: Long) {
        _lastOcrAt.value = timestamp
    }

    fun setOverlayAttached(attached: Boolean) {
        _overlayAttached.value = attached
    }
}
