package com.dynobyte.mindscroll.debug

import java.util.ArrayDeque
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CounterSnapshot(
    val scrollTotal: Long = 0,
    val clickTotal: Long = 0,
    val textTotal: Long = 0,
    val sessionTotal: Long = 0,
    val ocrTotal: Long = 0,
    val scrollPerMin: Int = 0,
    val clickPerMin: Int = 0,
    val textPerMin: Int = 0,
    val sessionPerMin: Int = 0,
    val ocrPerMin: Int = 0,
    val lastEventAt: Long? = null,
    val lastEventPackage: String? = null,
    val dropped: Long = 0,
    val throttled: Long = 0,
    val deduped: Long = 0,
    val errors: Long = 0,
    val ocrSkipped: Long = 0,
    val ocrDeduped: Long = 0,
    val ocrEmpty: Long = 0,
    val ocrCheckpoints: Long = 0
)

object Counters {
    private val lock = Any()
    private val _state = MutableStateFlow(CounterSnapshot())
    val state: StateFlow<CounterSnapshot> = _state.asStateFlow()

    private var scrollTotal = 0L
    private var clickTotal = 0L
    private var textTotal = 0L
    private var sessionTotal = 0L
    private var ocrTotal = 0L

    private val scrollTimes = ArrayDeque<Long>()
    private val clickTimes = ArrayDeque<Long>()
    private val textTimes = ArrayDeque<Long>()
    private val sessionTimes = ArrayDeque<Long>()
    private val ocrTimes = ArrayDeque<Long>()

    private var lastEventAt: Long? = null
    private var lastEventPackage: String? = null

    private var dropped = 0L
    private var throttled = 0L
    private var deduped = 0L
    private var errors = 0L
    private var ocrSkipped = 0L
    private var ocrDeduped = 0L
    private var ocrEmpty = 0L
    private var ocrCheckpoints = 0L

    fun recordScroll(packageName: String, timestamp: Long) {
        synchronized(lock) {
            scrollTotal++
            scrollTimes.addLast(timestamp)
            touchLast(packageName, timestamp)
            emitLocked()
        }
    }

    fun recordClick(packageName: String, timestamp: Long) {
        synchronized(lock) {
            clickTotal++
            clickTimes.addLast(timestamp)
            touchLast(packageName, timestamp)
            emitLocked()
        }
    }

    fun recordText(packageName: String, timestamp: Long) {
        synchronized(lock) {
            textTotal++
            textTimes.addLast(timestamp)
            touchLast(packageName, timestamp)
            emitLocked()
        }
    }

    fun recordSession(packageName: String, timestamp: Long) {
        synchronized(lock) {
            sessionTotal++
            sessionTimes.addLast(timestamp)
            touchLast(packageName, timestamp)
            emitLocked()
        }
    }

    fun recordOcr(packageName: String, timestamp: Long) {
        synchronized(lock) {
            ocrTotal++
            ocrTimes.addLast(timestamp)
            touchLast(packageName, timestamp)
            emitLocked()
        }
    }

    fun recordOcrCheckpoint() {
        synchronized(lock) {
            ocrCheckpoints++
            emitLocked()
        }
    }

    fun recordDropped(count: Int = 1) {
        synchronized(lock) {
            dropped += count
            emitLocked()
        }
    }

    fun recordThrottled() {
        synchronized(lock) {
            throttled++
            emitLocked()
        }
    }

    fun recordDeduped() {
        synchronized(lock) {
            deduped++
            emitLocked()
        }
    }

    fun recordError() {
        synchronized(lock) {
            errors++
            emitLocked()
        }
    }

    fun recordOcrSkipped() {
        synchronized(lock) {
            ocrSkipped++
            emitLocked()
        }
    }

    fun recordOcrDeduped() {
        synchronized(lock) {
            ocrDeduped++
            emitLocked()
        }
    }

    fun recordOcrEmpty() {
        synchronized(lock) {
            ocrEmpty++
            emitLocked()
        }
    }

    fun refresh() {
        synchronized(lock) {
            emitLocked()
        }
    }

    fun reset() {
        synchronized(lock) {
            scrollTotal = 0
            clickTotal = 0
            textTotal = 0
            sessionTotal = 0
            ocrTotal = 0
            scrollTimes.clear()
            clickTimes.clear()
            textTimes.clear()
            sessionTimes.clear()
            ocrTimes.clear()
            lastEventAt = null
            lastEventPackage = null
            dropped = 0
            throttled = 0
            deduped = 0
            errors = 0
            ocrSkipped = 0
            ocrDeduped = 0
            ocrEmpty = 0
            ocrCheckpoints = 0
            _state.value = CounterSnapshot()
        }
    }

    private fun touchLast(packageName: String, timestamp: Long) {
        val current = lastEventAt
        if (current == null || timestamp >= current) {
            lastEventAt = timestamp
            lastEventPackage = packageName
        }
    }

    private fun emitLocked(now: Long = System.currentTimeMillis()) {
        val cutoff = now - 60_000
        prune(scrollTimes, cutoff)
        prune(clickTimes, cutoff)
        prune(textTimes, cutoff)
        prune(sessionTimes, cutoff)
        prune(ocrTimes, cutoff)

        _state.value = CounterSnapshot(
            scrollTotal = scrollTotal,
            clickTotal = clickTotal,
            textTotal = textTotal,
            sessionTotal = sessionTotal,
            ocrTotal = ocrTotal,
            scrollPerMin = scrollTimes.size,
            clickPerMin = clickTimes.size,
            textPerMin = textTimes.size,
            sessionPerMin = sessionTimes.size,
            ocrPerMin = ocrTimes.size,
            lastEventAt = lastEventAt,
            lastEventPackage = lastEventPackage,
            dropped = dropped,
            throttled = throttled,
            deduped = deduped,
            errors = errors,
            ocrSkipped = ocrSkipped,
            ocrDeduped = ocrDeduped,
            ocrEmpty = ocrEmpty,
            ocrCheckpoints = ocrCheckpoints
        )
    }

    private fun prune(queue: ArrayDeque<Long>, cutoff: Long) {
        while (queue.isNotEmpty() && queue.peekFirst() < cutoff) {
            queue.removeFirst()
        }
    }
}
