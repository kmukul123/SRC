package com.cobf.reader.logging

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class LogLevel {
    DEBUG,
    INFO,
    WARN,
    ERROR,
}

data class LogEntry(
    val timestampEpochMs: Long,
    val level: LogLevel,
    val tag: String,
    val message: String,
)

/**
 * Lightweight KMP ring-buffer logger, **enabled by default** and toggleable ON/OFF in Settings.
 * Automatically redacts sensitive tokens (`cookie`, `csrfKey`, `key`, `password`) before storing.
 */
class AppLogger(
    initialEnabled: Boolean = true,
    private val maxEntries: Int = 500,
    private val clock: () -> Long = { 0L },
    private val sink: ((LogEntry) -> Unit)? = null,
) {
    private val _enabled = MutableStateFlow(initialEnabled)
    val enabledFlow: StateFlow<Boolean> = _enabled.asStateFlow()

    var enabled: Boolean
        get() = _enabled.value
        set(value) {
            _enabled.value = value
        }

    private val buffer = ArrayDeque<LogEntry>()
    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entriesFlow: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    val entries: List<LogEntry>
        get() = _entries.value

    fun d(tag: String, message: String) = log(LogLevel.DEBUG, tag, message)
    fun i(tag: String, message: String) = log(LogLevel.INFO, tag, message)
    fun w(tag: String, message: String) = log(LogLevel.WARN, tag, message)
    fun e(tag: String, message: String, throwable: Throwable? = null) {
        val full = if (throwable != null) "$message: ${throwable.message ?: throwable::class.simpleName}" else message
        log(LogLevel.ERROR, tag, full)
    }

    fun log(level: LogLevel, tag: String, message: String) {
        if (!_enabled.value) return
        val entry = LogEntry(
            timestampEpochMs = clock(),
            level = level,
            tag = tag,
            message = redactSecrets(message),
        )
        if (buffer.size >= maxEntries) {
            buffer.removeFirst()
        }
        buffer.addLast(entry)
        _entries.value = buffer.toList()
        sink?.invoke(entry)
    }

    fun clear() {
        buffer.clear()
        _entries.value = emptyList()
    }

    companion object {
        private val secretPatterns = listOf(
            Regex("""(?i)(csrfKey\s*[=:]\s*)[^\s&;,]+"""),
            Regex("""(?i)(key\s*[=:]\s*)[^\s&;,]+"""),
            Regex("""(?i)(password\s*[=:]\s*)[^\s&;,]+"""),
            Regex("""(?i)(cookie\s*[=:]\s*)(.+)$"""),
            Regex("""(?i)(ips4_[a-z0-9_]+\s*=\s*)[^\s&;,]+"""),
        )

        fun redactSecrets(input: String): String {
            var out = input
            for (pattern in secretPatterns) {
                out = pattern.replace(out) { "${it.groupValues[1]}<redacted>" }
            }
            return out
        }
    }
}
