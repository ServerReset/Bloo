package com.bloo.bluelink.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-memory ring-buffer log shown in Settings for copy/paste. */
object AppLog {
    private const val MAX_LINES = 500
    // Not thread-safe: only used inside synchronized(this).
    // Per thread: a shared SimpleDateFormat needed the global log lock for its own formatting, so every
    // log call from every thread serialised on it. Formatting now happens before the lock is taken.
    private val timestamp = ThreadLocal.withInitial { SimpleDateFormat("HH:mm:ss", Locale.US) }

    /** Observers watch [version] and call [snapshot] only when it ticks. */
    private val buffer = ArrayDeque<String>()

    // Bumped on every mutation; private backing flow, public read-only view.
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    /** Appends a timestamped line. */
    /** Debug builds only: every line, whether or not logging is on (the screenshot runs read it from logcat). */
    @Volatile var debugSink: ((String) -> Unit)? = null

    fun log(message: String) {
        debugSink?.invoke(message)
        // Normal logging switched off: nothing is kept or written (see DiagSettings).
        if (!DiagSettings.logging) return
        val stamp = timestamp.get()!!.format(Date())
        val line = synchronized(this) {
            val stamped = "$stamp  $message"
            buffer.addLast(stamped)
            while (buffer.size > MAX_LINES) buffer.removeFirst()
            _version.value += 1
            stamped
        }
        sink?.invoke(line)
    }

    /** Where each line also goes (outside the lock): the app's log file, which keeps more than [MAX_LINES]. */
    @Volatile var sink: ((String) -> Unit)? = null

    /** Resets the log to empty, e.g. when the user taps "clear" in Settings. */
    fun clear() {
        synchronized(this) {
            buffer.clear()
            _version.value += 1
        }
    }

    /** A point-in-time copy, for readers (Settings' logs card, the crash report). */
    fun snapshot(): List<String> = synchronized(this) { buffer.toList() }

    /** Line count without copying the log. */
    fun size(): Int = synchronized(this) { buffer.size }
}
