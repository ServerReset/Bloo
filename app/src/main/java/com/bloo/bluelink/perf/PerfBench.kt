package com.bloo.bluelink.perf

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.bloo.bluelink.data.AppLog
import com.bloo.uicommon.PerfOverrides
import kotlinx.coroutines.delay

/**
 * The Debug card's effects benchmark: the current car's page scrolls down and up the same way once with everything on and once
 * with each costly kind of drawing off in turn, each pass filed in the performance report under its own name ("bench-noblur" and
 * so on). On the owner's phone, the difference between a pass and "bench-allon" is what that effect costs there.
 */
internal object PerfBench {
    /** Each pass: its name, and the switches it sets. "warmup" is run first and not counted: the first pass ran slow on every phone. */
    private val passes = listOf(
        "warmup" to Switches(),
        "allon" to Switches(),
        "noblur" to Switches(blur = false),
        "nosearchblur" to Switches(searchBlur = false),
        "nostatusblur" to Switches(statusBlur = false),
        "noedgeblur" to Switches(edgeBlur = false),
        "nochromeblur" to Switches(chromeBlur = false),
        "swipepause" to Switches(pauseOnSwipe = true),
        "noshadow" to Switches(shadows = false),
        "nofx" to Switches(blur = false, shadows = false, halos = false, aurora = false, rims = false),
        "allon2" to Switches(),
    )

    private data class Switches(
        val blur: Boolean = true,
        val edgeBlur: Boolean = true,
        val chromeBlur: Boolean = true,
        val shadows: Boolean = true,
        val halos: Boolean = true,
        val aurora: Boolean = true,
        val rims: Boolean = true,
        val pauseOnSwipe: Boolean = false,
        val searchBlur: Boolean = true,
        val statusBlur: Boolean = true,
    )

    /** Asked for by the Debug card; the next car page centred on screen runs it (see [run]). */
    var pending by androidx.compose.runtime.mutableStateOf(false)

    /**
     * Sweeps asked for by the shell (see the sideload hooks receiver): the centred car page scrolls down and up this many times by itself,
     * so a measurement needs no touch (the screen can be blacked out, and gfxinfo is read around it). Counts down to 0 as it runs.
     */
    var autoSweeps by androidx.compose.runtime.mutableIntStateOf(0)

    /** One automatic sweep (down, then up), on [scroll]. Returns when it ends. */
    suspend fun sweep(scroll: ScrollState) {
        scroll.animateScrollTo(scroll.maxValue, tween(SWEEP_MS, easing = LinearEasing))
        scroll.animateScrollTo(0, tween(SWEEP_MS, easing = LinearEasing))
    }

    @Volatile var running = false
        private set

    /** How long one pass scrolls each way. */
    private const val SWEEP_MS = 2_500

    /** How long one swipe part runs: to the next car and back, twice (see the page's swipe in ExpandedCar). */
    const val SWIPE_STEP_MS = 1_300L
    private const val SWIPE_PASS_MS = 4 * SWIPE_STEP_MS + 200

    /**
     * Runs every pass on [scroll] (the current car's page): each pass scrolls the page down and up, then [swipe] goes to the next car
     * and back twice, each part filed under its own name. Puts every switch back and saves the report. Takes about two minutes.
     */
    suspend fun run(scroll: ScrollState, context: android.content.Context, swipe: suspend () -> Unit): String? {
        if (running) return null
        running = true
        pending = false
        AppLog.log("Effects benchmark: starting (${passes.size} passes, scroll and swipe)")
        try {
            for ((name, s) in passes) {
                apply(s)
                scroll.scrollTo(0)
                // Let the switch's first, heavier frames (layers rebuilt) pass before measuring.
                delay(1_500)
                PerfMonitor.scope("bench-$name-scroll", (2 * SWEEP_MS + 400).toLong())
                scroll.animateScrollTo(scroll.maxValue, tween(SWEEP_MS, easing = LinearEasing))
                scroll.animateScrollTo(0, tween(SWEEP_MS, easing = LinearEasing))
                delay(600)
                PerfMonitor.scope("bench-$name-swipe", SWIPE_PASS_MS)
                swipe()
                delay(600)
            }
        } finally {
            apply(Switches())
            // Each pass measured its own setting; the trial switch goes back to what the Debug card says.
            PerfOverrides.pauseBlurOnSwipe = userPause
            running = false
        }
        val name = "bloo-benchmark-" + java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date()) + ".txt"
        val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            // Private details taken out, as every report the app saves (see LogRedactor): this file gets posted on GitHub.
            val text = com.bloo.bluelink.data.LogRedactor.redact(PerfMonitor.saveableReport(), com.bloo.bluelink.data.LogRedactor.privateTerms(context))
            com.bloo.bluelink.data.saveToDownloads(context, name, text)
        }
        val done = if (saved != null) "Benchmark done: saved to Downloads/$name" else "Benchmark done, but saving the report failed"
        AppLog.log("Effects benchmark: $done")
        return done
    }

    private fun apply(s: Switches) {
        PerfOverrides.noBlur = !s.blur
        PerfOverrides.noShadows = !s.shadows
        PerfOverrides.noTextHalo = !s.halos
        PerfOverrides.noAurora = !s.aurora
        PerfOverrides.noEdgeBlur = !s.edgeBlur
        PerfOverrides.noChromeBlur = !s.chromeBlur
        PerfOverrides.noRims = !s.rims
        PerfOverrides.pauseBlurOnSwipe = s.pauseOnSwipe
        PerfOverrides.noSearchBlur = !s.searchBlur
        PerfOverrides.noStatusBlur = !s.statusBlur
    }

    /** The Debug card's trial switch, kept across the benchmark (which sets and resets the overrides). */
    @Volatile var userPause = false
}
