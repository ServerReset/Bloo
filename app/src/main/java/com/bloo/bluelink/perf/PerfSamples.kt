package com.bloo.bluelink.perf

import android.os.Debug

// The small counters PerfMonitor keeps per window.

/** How long something took to answer, across a window: the count, the average and the worst. */
internal class LatencyStats {
    private var count = 0
    private var sum = 0f
    private var worst = 0f

    @Synchronized fun add(ms: Float) {
        count++
        sum += ms
        if (ms > worst) worst = ms
    }

    @Synchronized fun reset() {
        count = 0
        sum = 0f
        worst = 0f
    }

    @Synchronized fun line(): String = if (count == 0) "idle" else "avg ${fmt(sum / count)} max ${fmt(worst)} ms (${count} asks)"
}

internal class SpanStats {
    var count = 0
    var totalMs = 0f
    var worstMs = 0f
    @Synchronized fun add(ms: Float) { count++; totalMs += ms; if (ms > worstMs) worstMs = ms }
}

/** The runtime's garbage-collection counters at an instant; subtract two for what happened between them. */
internal class GcSample(val count: Long, val blocking: Long, val timeMs: Long, val allocatedMb: Long) {
    operator fun minus(o: GcSample) = GcSample(count - o.count, blocking - o.blocking, timeMs - o.timeMs, allocatedMb - o.allocatedMb)

    companion object {
        fun read(): GcSample {
            fun stat(key: String) = runCatching { Debug.getRuntimeStat(key)?.toLongOrNull() }.getOrNull() ?: 0L
            return GcSample(stat("art.gc.gc-count"), stat("art.gc.blocking-gc-count"), stat("art.gc.gc-time"), stat("art.gc.bytes-allocated") / (1024 * 1024))
        }
    }
}
