package com.dynobyte.mindscroll.debug

import android.util.Log
import com.dynobyte.mindscroll.util.TimeFormat
import java.util.ArrayDeque
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LogLevel { V, D, I, W, E }

data class LogLine(
    val timestamp: Long,
    val level: LogLevel,
    val tag: String,
    val message: String
)

object DebugLog {
    private const val MAX_LINES = 1000

    private val buffer = ArrayDeque<LogLine>()
    private val lock = Any()
    private val _lines = MutableStateFlow<List<LogLine>>(emptyList())
    val lines: StateFlow<List<LogLine>> = _lines.asStateFlow()

    @Volatile
    var verbose: Boolean = false

    fun v(tag: String, message: String) {
        Log.v(tag, message)
        append(LogLevel.V, tag, message)
    }

    fun d(tag: String, message: String) {
        Log.d(tag, message)
        append(LogLevel.D, tag, message)
    }

    fun i(tag: String, message: String) {
        Log.i(tag, message)
        append(LogLevel.I, tag, message)
    }

    fun w(tag: String, message: String) {
        Log.w(tag, message)
        append(LogLevel.W, tag, message)
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.e(tag, message, throwable)
            append(LogLevel.E, tag, "$message\n${throwable.stackTraceToString()}")
        } else {
            Log.e(tag, message)
            append(LogLevel.E, tag, message)
        }
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            _lines.value = emptyList()
        }
    }

    fun asText(): String {
        synchronized(lock) {
            return buffer.joinToString("\n") { line ->
                "${TimeFormat.formatClock(line.timestamp)} ${line.level.name}/" +
                    "${line.tag}: ${line.message}"
            }
        }
    }

    private fun append(level: LogLevel, tag: String, message: String) {
        synchronized(lock) {
            if (buffer.size >= MAX_LINES) {
                buffer.removeFirst()
            }
            buffer.addLast(
                LogLine(
                    timestamp = System.currentTimeMillis(),
                    level = level,
                    tag = tag,
                    message = message
                )
            )
            _lines.value = buffer.toList()
        }
    }
}
