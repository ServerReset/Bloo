package com.bloo.bluelink.perf

import android.os.Build
import android.os.PerformanceHintManager
import android.os.Process
import android.os.WorkDuration
import android.content.Context
import androidx.annotation.RequiresApi
import com.bloo.bluelink.data.AppLog
import java.io.File

/**
 * Tells Android how long each frame took, GPU time included, against the frame budget (the platform's performance hints).
 *
 * A system trace from the owner's Pixel 9 showed the GPU held at about 200 MHz of its 900 through the whole benchmark: the governor saw
 * the GPU only half busy and never sped it up, so frames waited up to 16 ms for a free buffer, and the moment the clock rose (a touch)
 * they fell to 9 ms. The platform's own renderer reports a GPU duration of zero to the hint session, so nothing told the governor the
 * frames were late on the GPU. Reporting the real GPU time (FrameMetrics) lets it raise the clock as frames near the budget, also when no
 * finger is down (a fling, a page settling, the map gliding), where the touch boost does not help.
 *
 * GPU time can be reported from Android 15 (API 35); earlier only the CPU time, which the platform already sends. A no-op where hints
 * are unsupported.
 */
// The whole class wraps API 31 types; create() already returns null below Android 15, where the
// GPU-duration reporting is only meaningful.
@androidx.annotation.RequiresApi(android.os.Build.VERSION_CODES.S)
internal class GpuWorkHints private constructor(private val session: PerformanceHintManager.Session) {

    private var targetNs = 0L

    /** The budget a frame should fit, in ns (one refresh period at the rate the screen runs now). */
    fun setTarget(budgetNs: Long) {
        if (budgetNs <= 0 || budgetNs == targetNs) return
        targetNs = budgetNs
        runCatching { session.updateTargetWorkDuration(budgetNs) }
    }

    /** One frame: when it was meant to start, how long it took in all, and how much of that the GPU took (0 if unknown). */
    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    fun report(startNs: Long, totalNs: Long, gpuNs: Long) {
        if (startNs <= 0 || totalNs <= 0) return
        runCatching {
            session.reportActualWorkDuration(
                WorkDuration().apply {
                    setWorkPeriodStartTimestampNanos(startNs)
                    setActualTotalDurationNanos(totalNs)
                    // The CPU part of the frame (main thread and render thread); the platform requires it to be positive.
                    setActualCpuDurationNanos((totalNs - gpuNs).coerceAtLeast(1L))
                    setActualGpuDurationNanos(gpuNs.coerceAtLeast(0L))
                },
            )
        }
    }

    private var lastLoadUpMs = 0L

    /**
     * Asks for more GPU at once (the session's GPU load-up hint) when a frame ran over its budget with the GPU the larger part: the
     * reported durations alone took the governor 20 seconds and more to raise the clock (the owner's first benchmark on this build was
     * slow until then). At most twice a second.
     */
    fun nudgeIfLate(totalNs: Long, gpuNs: Long) {
        if (targetNs <= 0 || totalNs <= targetNs || gpuNs * 2 < targetNs) return
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastLoadUpMs < LOAD_UP_EVERY_MS) return
        lastLoadUpMs = now
        val hint = GPU_LOAD_UP ?: return
        val send = SEND_HINT ?: return
        runCatching { send.invoke(session, hint) }
    }

    fun close() {
        runCatching { session.close() }
    }

    companion object {
        private const val LOAD_UP_EVERY_MS = 500L

        /**
         * The platform's own GPU load-up hint (PerformanceHintManager.Session.GPU_LOAD_UP), read from the platform rather than written
         * here as a number, so a release without it simply sends nothing.
         */
        /** The session's hint call, where the platform exposes it to apps; absent (null), only the durations are reported. */
        private val SEND_HINT: java.lang.reflect.Method? by lazy {
            runCatching { PerformanceHintManager.Session::class.java.getMethod("sendHint", Int::class.javaPrimitiveType) }.getOrNull()
        }

        private val GPU_LOAD_UP: Int? by lazy {
            runCatching { PerformanceHintManager.Session::class.java.getField("GPU_LOAD_UP").getInt(null) }.getOrNull()
        }

        /**
         * A hint session for this process's main thread and render thread, or null where GPU hints cannot be reported (before Android 15,
         * no hint service, or the render thread not found). Call on the main thread.
         */
        fun create(context: Context, budgetNs: Long): GpuWorkHints? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return null
            val manager = context.getSystemService(PerformanceHintManager::class.java) ?: return null
            val renderThread = renderThreadTid() ?: return null
            val tids = intArrayOf(Process.myTid(), renderThread)
            val session = runCatching { manager.createHintSession(tids, budgetNs) }.getOrNull() ?: return null
            AppLog.log("GPU hints: reporting frame GPU time to the performance hint service; load-up hint ${if (SEND_HINT != null && GPU_LOAD_UP != null) "available" else "not available"}")
            PerfMonitor.event("gpu-hints", if (SEND_HINT != null && GPU_LOAD_UP != null) "durations + load-up" else "durations only")
            return GpuWorkHints(session).also { it.targetNs = budgetNs }
        }

        /** The render thread's id, found by name among this process's threads. */
        private fun renderThreadTid(): Int? = runCatching {
            File("/proc/self/task").listFiles()?.firstOrNull { dir ->
                runCatching { File(dir, "comm").readText().trim() == "RenderThread" }.getOrDefault(false)
            }?.name?.toIntOrNull()
        }.getOrNull()
    }
}
