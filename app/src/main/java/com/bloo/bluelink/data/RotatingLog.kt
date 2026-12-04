package com.bloo.bluelink.data

import android.content.Context
import java.io.File
import java.io.FileWriter
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * An append-only text log in the app's private files: it survives a restart and can be read back whole, for saving. It rotates once it
 * passes [maxBytes], keeping one previous generation beside it, so the newest [maxBytes] to twice that are always there. Appends are
 * quiet on failure: a log must never be the thing that breaks the app.
 *
 * Lines are written on one background thread, in order, a batch at a time: an append only queues the line. Written by the caller, each
 * line opened, extended and closed the file on whichever thread logged it, the main thread included (the owner's Pixel showed the main
 * thread blocked ~200 ms inside a log call during start-up). [readAll] writes out what is queued first, so a saved log is complete.
 */
internal class RotatingLog(
    private val fileName: String,
    private val folder: String,
    private val maxBytes: Long = 4L * 1024 * 1024,
) {
    @Volatile private var file: File? = null
    private val pending = ConcurrentLinkedQueue<String>()
    private val drainQueued = AtomicBoolean(false)

    fun init(context: Context) {
        file = File(File(context.filesDir, folder).apply { mkdirs() }, fileName)
    }

    /** Where the current generation lives, for a message that says where to find it; null before [init]. */
    fun path(): String? = file?.absolutePath

    fun append(line: String) {
        if (file == null) return
        pending.add(line)
        if (drainQueued.compareAndSet(false, true)) writer.execute { drainQueued.set(false); drain() }
    }

    /** Writes every queued line in one go (on [writer], or under [readAll]'s wait). */
    @Synchronized private fun drain() {
        val f = file ?: return
        if (pending.isEmpty()) return
        runCatching {
            if (f.exists() && f.length() > maxBytes) {
                val old = File(f.parentFile, f.name + ".1")
                old.delete()
                f.renameTo(old)
            }
            FileWriter(f, true).buffered().use { out ->
                while (true) {
                    val line = pending.poll() ?: break
                    out.append(line).append('\n')
                }
            }
        }
    }

    /** Writes out what is queued on the calling thread, at once: for a crash, where the writer thread may not get to it. */
    fun flushNow() = drain()

    /** Every line still kept, oldest first: the previous generation, then the current one. */
    fun readAll(): String {
        // What is still queued goes to the file first, so the read has every line logged so far.
        runCatching { writer.submit { drain() }.get(2, TimeUnit.SECONDS) }
        return synchronized(this) {
            val f = file ?: return ""
            val old = File(f.parentFile, f.name + ".1")
            buildString {
                if (old.exists()) append(runCatching { old.readText() }.getOrDefault(""))
                if (f.exists()) append(runCatching { f.readText() }.getOrDefault(""))
            }
        }
    }

    private companion object {
        /** One quiet background thread for every log's writes. */
        val writer = Executors.newSingleThreadExecutor { r ->
            Thread(r, "bloo-log-writer").apply { isDaemon = true; priority = Thread.MIN_PRIORITY + 1 }
        }
    }
}
