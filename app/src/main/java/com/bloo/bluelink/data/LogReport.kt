package com.bloo.bluelink.data

import android.content.Context
import android.os.Build
import com.bloo.bluelink.BuildConfig
import com.bloo.bluelink.perf.PerfMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The one report a person sends when something is wrong or slow: the build and device, the whole activity log and, with Advanced
 * logging on, the performance log, in one text. Private details (VINs, car names, email addresses, places, sign-in tokens) are taken
 * out unless [build] is asked to keep them, which the Logs card only does after two confirmations, for one report.
 */
internal object LogReport {
    suspend fun build(context: Context, keepPrivate: Boolean = false): String = withContext(Dispatchers.IO) {
        val text = buildString {
            appendLine("Bloo report")
            appendLine("Build ${BuildConfig.BUILD_RUN_NUMBER} (${BuildConfig.VERSION_NAME}, ${if (BuildConfig.DEBUG) "debug" else "release"})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Logging: ${DiagSettings.level}")
            appendLine("Private details: ${if (keepPrivate) "INCLUDED (the sender chose to show them)" else "taken out"}")
            appendLine()
            // Host names and numbers only: tells a server outage from an app bug at a glance.
            appendLine("===== Network =====")
            appendLine(ApiHealth.lines().joinToString("\n").ifBlank { "(no calls this session)" })
            ApiHealth.timingLines().takeIf { it.isNotEmpty() }?.let { appendLine(it.joinToString("\n")) }
            appendLine()
            // What is on, what is blocked and what each car is -- the facts a report is usually sent to explain.
            appendLine("===== State =====")
            appendLine(formatReportState(collectReportState(context)))
            appendLine()
            appendLine("===== Activity log =====")
            appendLine(ActivityLogFile.readAll().ifBlank { "(empty: logging was off, or nothing has happened yet)" })
            if (DiagSettings.advanced) {
                appendLine()
                appendLine("===== Performance =====")
                appendLine(PerfMonitor.saveableReport())
            }
        }
        if (keepPrivate) text else LogRedactor.redact(text, LogRedactor.privateTerms(context))
    }
}

/** Takes private details out of a log: what this phone knows is private (its cars' VINs and names), and anything shaped like one. */
internal object LogRedactor {
    /** The exact strings to take out, from this phone's own cars: each VIN and each car's name, numbered. */
    suspend fun privateTerms(context: Context): Map<String, String> = runCatching {
        val cars = SnapshotStore(context).current().vehicles
        buildMap {
            cars.forEachIndexed { i, car ->
                if (car.vin.isNotBlank()) put(car.vin, "<VIN ${i + 1}>")
                if (car.name.trim().length >= 3) put(car.name.trim(), "<car ${i + 1}>")
                if (car.regId.length >= 6) put(car.regId, "<car id ${i + 1}>")
            }
        }
    }.getOrDefault(emptyMap())

    private val VIN = Regex("\\b[A-HJ-NPR-Z0-9]{17}\\b")
    private val EMAIL = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val COORD_PAIR = Regex("-?\\d{1,3}\\.\\d{3,}\\s*,\\s*-?\\d{1,3}\\.\\d{3,}")
    private val COORD_FIELD = Regex("(?i)\\b(lat|lon|lng|latitude|longitude)(\\s*[=:]\\s*)-?\\d{1,3}\\.\\d+")
    // By its label, not its value: Kia gives a car a new key at each sign-in, so the log holds ones this phone no longer knows (GitHub #20).
    private val CAR_KEY = Regex("(?i)\\b(regId|registrationId|vehicleKey|vinKey|vehicleIdentifier)(\"?\\s*[=:]\\s*\"?)(?!<)[^\\s,;)\"}]+")
    private val BEARER = Regex("(?i)(bearer\\s+)[A-Za-z0-9._~+/=-]+")
    private val JWT = Regex("\\beyJ[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+(\\.[A-Za-z0-9_-]+)?")
    // Not an R8 map id ("r8-map-id-…"): that is the build's own identifier, and hiding it hid which class a stall was in.
    private val LONG_SECRET = Regex("(?<!r8-map-id-)\\b[A-Za-z0-9_-]{40,}\\b")

    /** [text] with [terms] replaced by their labels and every VIN, email, place, token and long secret masked. */
    fun redact(text: String, terms: Map<String, String> = emptyMap()): String {
        var out = text
        // Longest first, so a car name inside another is not cut in half.
        terms.entries.sortedByDescending { it.key.length }.forEach { (term, label) -> out = out.replace(term, label, ignoreCase = true) }
        out = VIN.replace(out, "<VIN>")
        out = EMAIL.replace(out, "<email>")
        out = COORD_PAIR.replace(out, "<location>")
        out = COORD_FIELD.replace(out) { "${it.groupValues[1]}${it.groupValues[2]}<hidden>" }
        out = CAR_KEY.replace(out) { "${it.groupValues[1]}${it.groupValues[2]}<car id>" }
        out = BEARER.replace(out) { "${it.groupValues[1]}<token>" }
        out = JWT.replace(out, "<token>")
        out = LONG_SECRET.replace(out, "<secret>")
        return out
    }
}
