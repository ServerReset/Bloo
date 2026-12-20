package com.bloo.bluelink.perf

import android.app.Activity
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.DeviceStatus

/**
 * Keeps frames on time on whatever phone this is, in two steps, and never settles below 90 Hz:
 *  1. a 120 Hz screen steps down to a steady 90 Hz while the app's frames cannot keep up with 120, and back up once they can;
 *  2. if frames still miss 90 Hz, the costliest drawing (ambient motion) steps aside until they recover
 *     ([DeviceStatus.setStruggling]), and for the rest of the run if it has to step aside twice.
 *
 * A steady 90 Hz beats an uneven 120, so the app asks for the rate it can hold rather than the one the panel offers. Light content
 * keeps the full rate: the request drops a few seconds after the last heavy frame.
 *
 * It only votes for a rate ([android.view.WindowManager.LayoutParams.preferredRefreshRate]); the system decides, and on screens that
 * cannot switch it changes nothing.
 */
internal object AdaptiveFrameRate {
    /** Below this the screen is already 60 Hz class, and there is nothing to step down from. */
    private const val HIGH_REFRESH_HZ = 75f

    /** How many recent frames are judged, and how many of them must overrun before the rate steps down. */
    private const val WINDOW = 48
    private const val HEAVY_TO_CAP = 24

    /** How long without a heavy frame before the screen is given its full rate back. */
    private const val CALM_MS = 3_000L

    private const val CAPPED_HZ = 90f

    /**
     * The rate to step down to: the highest rate this panel really has in the same size that is at least [CAPPED_HZ] and below the
     * full rate, or null when there is none. A request for a rate the panel lacks is rounded down to what it has: on a panel with only
     * 60 and 120 Hz, asking for 90 gave 60. With none to step down to, the rate holds and the effects step aside instead.
     */
    @Suppress("DEPRECATION") // defaultDisplay is the only way to read modes below API 30.
    private fun stepDownHz(activity: Activity, full: Float): Float? {
        val display = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) activity.display else activity.windowManager.defaultDisplay) ?: return null
        val current = display.mode
        return display.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .map { it.refreshRate }
            .filter { it >= CAPPED_HZ - 0.5f && it < full - 1f }
            .maxOrNull()
    }

    /** Step 2: whether frames keep 60 Hz, and when to set blur and ambient motion aside (see [FrameBudgetJudge]). */
    private val judge = FrameBudgetJudge()

    /**
     * Whether step 2 actually sets the effects aside, or only logs when it would. Off: on a phone that is not in a restricted mode the blur
     * stays, always. (On, a busy swipe could trip it and take the blur away for the rest of the run.) The light tier (mid-range phones,
     * Battery Saver, a hot phone) is decided from the hardware and the power state, not from how a scroll went.
     */
    private const val STEP_ASIDE = false

    /** How often a step-aside checks whether it can end. */
    private const val RECOVER_CHECK_MS = 5_000L

    private var listener: Window.OnFrameMetricsAvailableListener? = null
    private var thread: HandlerThread? = null
    private val recent = BooleanArray(WINDOW)
    private var cursor = 0
    private var heavyCount = 0

    /**
     * The share of a frame's period the hint session is told to finish in (1.0 = the whole period). Below 1, the platform's governors
     * aim to finish early and raise the CPU and GPU clocks sooner, so frames run shorter and miss fewer deadlines, for more power.
     */
    @Volatile internal var headroom = 1.0f

    @Volatile private var capped = false

    /** The rate step 1 asks for when frames cannot keep the full rate (see [stepDownHz]); null where the panel has no such rate. */
    @Volatile private var stepHz: Float? = null

    @Volatile private var lastHeavyAt = 0L

    /** Starts watching [activity]'s frames. Safe to call again; on a 60 Hz class screen only step 2 runs. */
    fun install(activity: Activity) {
        if (listener != null) return
        // An emulator draws in software, where every frame is slow: judging it would only switch the effects off in CI's screenshots.
        if (Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish") return
        val refresh = refreshRate(activity)
        val highRefresh = refresh >= HIGH_REFRESH_HZ
        val budgetMs = 1000f / refresh
        stepHz = if (highRefresh) stepDownHz(activity, refresh) else null
        // The rate to hold: the step-down rate where the panel has one, else the screen's own rate.
        judge.budgetMs = 1000f / (stepHz ?: refresh)
        judge.restart(SystemClock.uptimeMillis())
        val t = HandlerThread("bloo-frame-rate").also { it.start() }
        thread = t
        val handler = Handler(t.looper)
        val main = Handler(Looper.getMainLooper())
        // A recreated activity (a rotation) while the effects are aside: their way back is checked from this thread now.
        if (judge.canRecover) scheduleRecoverCheck(handler)
        val appContext = activity.applicationContext
        val l = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            reportGpuHint(appContext, metrics, refresh)
            val totalNs = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            // Late means what the system itself calls late: the frame was not ready by its deadline. A frame's total time is not that
            // (a frame can take 9 ms start to finish and still be on time when frames overlap), and judging by it stepped the rate down
            // for a scroll that missed almost nothing.
            val deadlineNs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) metrics.getMetric(FrameMetrics.DEADLINE) else 0L
            val late = if (deadlineNs > 0L) totalNs > deadlineNs else totalNs / 1_000_000f > budgetMs * 1.05f
            // A window's first frame is all set-up, on every phone.
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 0L) judgeSixty(if (late) judge.budgetMs * 2f else 0f, handler)
            val step = stepHz
            if (!highRefresh || step == null) return@OnFrameMetricsAvailableListener
            val heavy = late
            if (recent[cursor]) heavyCount--
            recent[cursor] = heavy
            if (heavy) heavyCount++
            cursor = (cursor + 1) % WINDOW
            if (heavy) lastHeavyAt = SystemClock.uptimeMillis()
            if (!capped && heavyCount >= HEAVY_TO_CAP) {
                capped = true
                main.post { vote(activity, step) }
                AppLog.log("Frame rate: stepping down to ${step.toInt()} Hz ($heavyCount of $WINDOW frames late)")
                PerfMonitor.event("frame-rate", "asking for ${step.toInt()} Hz ($heavyCount of $WINDOW frames late)")
                scheduleCalmCheck(activity, handler, main)
            }
        }
        listener = l
        activity.window.addOnFrameMetricsAvailableListener(l, handler)
    }

    /** Step 2, on the frame-metrics thread: feeds the judge and acts on its verdict. */
    private fun judgeSixty(frameMs: Float, handler: Handler) {
        if (!judge.onFrame(frameMs, SystemClock.uptimeMillis())) return
        if (!STEP_ASIDE) {
            // Watching only: the log says when the effects would have stepped aside, and the look never changes.
            AppLog.log("Frame budget: would set blur and ambient motion aside (${judge.overInWindow} of 48 frames over ${"%.1f".format(judge.budgetMs)} ms); watching only")
            return
        }
        DeviceStatus.setStruggling(true)
        AppLog.log("Frame budget: blur and ambient motion off (${judge.overInWindow} of 48 frames over ${"%.1f".format(judge.budgetMs)} ms)")
        if (judge.canRecover) scheduleRecoverCheck(handler)
    }

    /** Brings the effects back once the judge says frames have kept their budget long enough; checks again until then. */
    private fun scheduleRecoverCheck(handler: Handler) {
        handler.postDelayed({
            if (!judge.struggling) return@postDelayed
            if (judge.checkRecover(SystemClock.uptimeMillis())) {
                DeviceStatus.setStruggling(false)
                AppLog.log("Frame budget: blur and ambient motion back on")
            } else if (judge.canRecover) {
                scheduleRecoverCheck(handler)
            }
        }, RECOVER_CHECK_MS)
    }

    /** The performance-hint session the frames are reported to (see [GpuWorkHints]); made on the first frame, once a render thread exists. */
    private var hints: GpuWorkHints? = null
    private var hintsTried = false

    /** Reports one frame's timings, GPU time included, against the budget the screen runs at now (frame-metrics thread). */
    private fun reportGpuHint(context: android.content.Context, metrics: FrameMetrics, refresh: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return
        val budgetNs = (1_000_000_000.0 / (if (capped) (stepHz ?: refresh) else refresh) * headroom).toLong()
        if (!hintsTried) {
            hintsTried = true
            hints = GpuWorkHints.create(context, budgetNs)
        }
        val h = hints ?: return
        h.setTarget(budgetNs)
        val totalNs = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
        val gpuNs = metrics.getMetric(FrameMetrics.GPU_DURATION)
        h.report(startNs = metrics.getMetric(FrameMetrics.INTENDED_VSYNC_TIMESTAMP), totalNs = totalNs, gpuNs = gpuNs)
        h.nudgeIfLate(totalNs, gpuNs)
    }

    /** Stops watching (the activity is going away) and drops any rate request with it. */
    fun uninstall(activity: Activity) {
        // GpuWorkHints wraps API 31 types and is only created on Android 15+; close() is annotated.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) hints?.close()
        hints = null
        hintsTried = false
        listener?.let { runCatching { activity.window.removeOnFrameMetricsAvailableListener(it) } }
        listener = null
        thread?.quitSafely()
        thread = null
        if (capped) {
            capped = false
            vote(activity, 0f)
        }
        recent.fill(false)
        heavyCount = 0
    }

    /** Gives the screen its full rate back once a stretch of [CALM_MS] has passed with no heavy frame; checks again until then. */
    private fun scheduleCalmCheck(activity: Activity, handler: Handler, main: Handler) {
        handler.postDelayed({
            if (!capped) return@postDelayed
            if (SystemClock.uptimeMillis() - lastHeavyAt >= CALM_MS) {
                capped = false
                recent.fill(false)
                heavyCount = 0
                main.post { vote(activity, 0f) }
                AppLog.log("Frame rate: back to the screen's full rate")
                PerfMonitor.event("frame-rate", "back to the screen's full rate")
            } else {
                scheduleCalmCheck(activity, handler, main)
            }
        }, CALM_MS)
    }

    /** Asks the window for [hz] (0 = no preference, the screen's own rate). */
    internal fun vote(activity: Activity, hz: Float) {
        if (activity.isFinishing || activity.isDestroyed) return
        val window = activity.window
        val attributes = window.attributes
        if (attributes.preferredRefreshRate == hz) return
        attributes.preferredRefreshRate = hz
        window.attributes = attributes
    }

    private fun refreshRate(activity: Activity): Float =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display?.refreshRate ?: 60f
        } else {
            // defaultDisplay is the only way to read the refresh rate below API 30.
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay.refreshRate
        }
}
