package com.bloo.bluelink.perf

import android.content.Context
import com.bloo.bluelink.data.RotatingLog

/**
 * The performance log as a file on the device, so every line survives the activity log's ring buffer and can be pulled off the phone
 * with `adb pull`, saved from the Debug card, or shared. Every line is stamped with the wall clock.
 */
internal object PerfFile {
    private val log = RotatingLog("bloo-perf.log", folder = "perf")

    fun init(context: Context) = log.init(context)

    /** The current log's path, for a message that says where to find it; null before [init]. */
    fun path(): String? = log.path()

    /** Appends one stamped line. Quiet on failure: the log must never be the thing that breaks the app. */
    fun append(line: String) {
        log.append("${stamp()} $line")
        // Debug builds print it too, so the perf job reads the window reports from logcat.
        if (com.bloo.bluelink.BuildConfig.DEBUG) android.util.Log.i("BlooPerfWin", line)
    }

    /** Every line still kept, oldest first. */
    fun readAll(): String = log.readAll()

    // Per thread, not per line: a frame line is stamped 60 times a second in advanced mode.
    private val stampFormat = ThreadLocal.withInitial { java.text.SimpleDateFormat("HH:mm:ss.SSS", java.util.Locale.US) }

    private fun stamp(): String = stampFormat.get()!!.format(java.util.Date())
}
