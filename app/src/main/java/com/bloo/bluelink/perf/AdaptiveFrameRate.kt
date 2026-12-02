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
 * Keeps frames on time on whatever phone this is, in two steps:
 *  1. a high-refresh screen steps down to a steady 60 Hz while the app's frames cannot keep up with it, and back up once they can;
 *  2. if frames still miss 60 Hz, the costliest drawing (backdrop blur, ambient motion) steps aside until they recover
 *     ([DeviceStatus.setStruggling]), and for the rest of the run if it has to step aside twice.
 *
 * Moving glass costs the GPU ~8-12 ms a frame: fine at 60 Hz, a stutter at 120 Hz. Light content keeps
 * the full rate: the request drops a few seconds after the last heavy frame.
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

    private const val CAPPED_HZ = 60f

    /** Step 2's deadline: one 60 Hz frame. */
    private const val SIXTY_BUDGET_MS = 1000f / 60f

    /** Frames in the first moments after start are slow on every phone (first compositions, shader warm-up): not judged. */
    private const val SETTLE_MS = 5_000L

    /** How long without a frame over [SIXTY_BUDGET_MS] before blur comes back. Long, so the effects don't flicker on and off. */
    private const val RECOVER_MS = 20_000L

    private val recent60 = BooleanArray(WINDOW)
    private var cursor60 = 0
    private var heavy60 = 0
    @Volatile private var struggling = false
    @Volatile private var lastOver60At = 0L
    private var stepAsides = 0
    private var installedAt = 0L

    private var listener: Window.OnFrameMetricsAvailableListener? = null
    private var thread: HandlerThread? = null
    private val recent = BooleanArray(WINDOW)
    private var cursor = 0
    private var heavyCount = 0

    @Volatile private var capped = false

    @Volatile private var lastHeavyAt = 0L

    /** Starts watching [activity]'s frames. Safe to call again; on a 60 Hz class screen only step 2 runs. */
    fun install(activity: Activity) {
        if (listener != null) return
        // An emulator draws in software, where every frame is slow: judging it would only switch the effects off in CI's screenshots.
        if (Build.HARDWARE == "ranchu" || Build.HARDWARE == "goldfish") return
        val refresh = refreshRate(activity)
        val highRefresh = refresh >= HIGH_REFRESH_HZ
        val budgetMs = 1000f / refresh
        installedAt = SystemClock.uptimeMillis()
        val t = HandlerThread("bloo-frame-rate").also { it.start() }
        thread = t
        val handler = Handler(t.looper)
        val main = Handler(Looper.getMainLooper())
        // A recreated activity (a rotation) while the effects are aside: their way back is checked from this thread now.
        if (struggling && stepAsides < 2) scheduleRecoverCheck(handler)
        val l = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            val totalMs = metrics.getMetric(FrameMetrics.TOTAL_DURATION) / 1_000_000f
            val gpuMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) metrics.getMetric(FrameMetrics.GPU_DURATION) / 1_000_000f else 0f
            val frameMs = maxOf(totalMs, gpuMs)
            // A window's first frame is all set-up, on every phone.
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 0L) judgeSixty(frameMs, handler)
            if (!highRefresh) return@OnFrameMetricsAvailableListener
            // Heavy: the frame would miss the high-refresh deadline.
            val heavy = frameMs > budgetMs * 1.05f
            if (recent[cursor]) heavyCount--
            recent[cursor] = heavy
            if (heavy) heavyCount++
            cursor = (cursor + 1) % WINDOW
            if (heavy) lastHeavyAt = SystemClock.uptimeMillis()
            if (!capped && heavyCount >= HEAVY_TO_CAP) {
                capped = true
                main.post { vote(activity, CAPPED_HZ) }
                AppLog.log("Frame rate: stepping down to ${CAPPED_HZ.toInt()} Hz ($heavyCount of $WINDOW frames over ${"%.1f".format(budgetMs)} ms)")
                scheduleCalmCheck(activity, handler, main)
            }
        }
        listener = l
        activity.window.addOnFrameMetricsAvailableListener(l, handler)
    }

    /** Step 2: counts frames over one 60 Hz frame and steps the costliest drawing aside while most of them are (frame-metrics thread). */
    private fun judgeSixty(frameMs: Float, handler: Handler) {
        val now = SystemClock.uptimeMillis()
        if (now - installedAt < SETTLE_MS) return
        // A frame first drawn after a pause reports the whole pause as its duration: not a real overrun.
        if (frameMs > 700f) return
        val over = frameMs > SIXTY_BUDGET_MS * 1.05f
        if (recent60[cursor60]) heavy60--
        recent60[cursor60] = over
        if (over) heavy60++
        cursor60 = (cursor60 + 1) % WINDOW
        if (over) lastOver60At = now
        if (!struggling && heavy60 >= HEAVY_TO_CAP) {
            struggling = true
            stepAsides++
            DeviceStatus.setStruggling(true)
            AppLog.log("Frame budget: blur and ambient motion off ($heavy60 of $WINDOW frames over 16.7 ms)")
            if (stepAsides < 2) scheduleRecoverCheck(handler)
        }
    }

    /** Brings the effects back after [RECOVER_MS] with no frame over budget; checks again until then. */
    private fun scheduleRecoverCheck(handler: Handler) {
        handler.postDelayed({
            if (!struggling) return@postDelayed
            if (SystemClock.uptimeMillis() - lastOver60At >= RECOVER_MS) {
                struggling = false
                recent60.fill(false)
                heavy60 = 0
                DeviceStatus.setStruggling(false)
                AppLog.log("Frame budget: blur and ambient motion back on")
            } else {
                scheduleRecoverCheck(handler)
            }
        }, RECOVER_MS / 4)
    }

    /** Stops watching (the activity is going away) and drops any rate request with it. */
    fun uninstall(activity: Activity) {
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
            } else {
                scheduleCalmCheck(activity, handler, main)
            }
        }, CALM_MS)
    }

    /** Asks the window for [hz] (0 = no preference, the screen's own rate). */
    private fun vote(activity: Activity, hz: Float) {
        if (activity.isFinishing || activity.isDestroyed) return
        val window = activity.window
        val attributes = window.attributes
        if (attributes.preferredRefreshRate == hz) return
        attributes.preferredRefreshRate = hz
        window.attributes = attributes
    }

    @Suppress("DEPRECATION")
    private fun refreshRate(activity: Activity): Float =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) activity.display?.refreshRate ?: 60f else activity.windowManager.defaultDisplay.refreshRate
}
