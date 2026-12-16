package com.bloo.bluelink.data

import androidx.core.content.edit

import android.content.Context

/**
 * The app's two device-local logging switches: Logging (the cheap activity log) and Advanced (performance timing and
 * the watch's log; slows the app, so only for diagnosis).
 */
/** The logging choice: nothing (the default), the activity log, or the activity log plus the performance and watch detail. */
enum class LogLevel { OFF, SIMPLE, ADVANCED }

object DiagSettings {
    @Volatile var logging: Boolean = false
        private set

    @Volatile var advanced: Boolean = false
        private set

    /**
     * Diagnostic: asks Kia for the car's seat heat/cool configuration in the status request and logs every seat-named
     * field it answers with (see KiaUsaApi.fetchInfo). Off unless turned on: it changes what is asked of the server.
     */
    @Volatile var seatProbe: Boolean = false
        private set

    /** The current choice, read from the two switches. */
    val level: LogLevel get() = when {
        !logging -> LogLevel.OFF
        advanced -> LogLevel.ADVANCED
        else -> LogLevel.SIMPLE
    }

    private const val PREFS = "bloo_diag"

    /**
     * TEMPORARY, for the owner's test build: advanced logging on at every start, whatever was saved, so the performance report is
     * recorded from the first launch. Set false to revert.
     */
    private const val TEMP_LOGGING_ON_BY_DEFAULT = true

    /** Reads the saved switches. Call once, early, before anything logs. Off unless the person chose otherwise (or the temporary default is on). */
    fun load(context: Context) {
        val p = context.privatePrefs(PREFS)
        logging = TEMP_LOGGING_ON_BY_DEFAULT || p.getBoolean("logging", false)
        advanced = TEMP_LOGGING_ON_BY_DEFAULT || (logging && p.getBoolean("advanced", false))
        seatProbe = p.getBoolean("seatProbe", false)
    }

    /** Turns the seat-config probe on or off, saved for the next start. */
    fun setSeatProbe(context: Context, on: Boolean) {
        seatProbe = on
        context.privatePrefs(PREFS).edit { putBoolean("seatProbe", on) }
    }

    /** Sets the whole choice at once: Off, Simple, or Advanced. */
    fun setLevel(context: Context, level: LogLevel) {
        logging = level != LogLevel.OFF
        advanced = level == LogLevel.ADVANCED
        save(context)
    }

    private fun save(context: Context) {
        context.privatePrefs(PREFS).edit {
            putBoolean("logging", logging)
            putBoolean("advanced", advanced)
        }
    }
}
