package com.bloo.bluelink.perf

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bloo.bluelink.data.AppLog
import com.bloo.uicommon.PerfOverrides

/**
 * Turns one costly effect off or on live, for measuring its cost on a real phone without a new build:
 * `adb shell am broadcast -a com.bloo.bluelink.PERF_SWITCH -n com.bloo.bluelink/.perf.PerfSwitchReceiver --ez noBlur true`.
 * Only the shell or the system can send it (the manifest requires DUMP), and every switch resets when the app restarts.
 */
class PerfSwitchReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val extras = intent.extras ?: return
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            if (extras.getBoolean("reset", false)) {
                PerfOverrides.noBlur = false; PerfOverrides.noShadows = false; PerfOverrides.noAurora = false
                PerfOverrides.noTextHalo = false; PerfOverrides.noEdgeBlur = false; PerfOverrides.noChromeBlur = false
                PerfOverrides.noRims = false; PerfOverrides.noSearchBlur = false; PerfOverrides.noStatusBlur = false
            }
            // `--ei sweeps 3`: the centred car page scrolls down and up three times by itself.
            if (extras.containsKey("sweeps")) PerfBench.autoSweeps = extras.getInt("sweeps", 0)
            for (key in extras.keySet()) {
                if (key == "sweeps") continue
                val on = extras.getBoolean(key, false)
                when (key) {
                    "noBlur" -> PerfOverrides.noBlur = on
                    "noShadows" -> PerfOverrides.noShadows = on
                    "noAurora" -> PerfOverrides.noAurora = on
                    "noTextHalo" -> PerfOverrides.noTextHalo = on
                    "noEdgeBlur" -> PerfOverrides.noEdgeBlur = on
                    "noChromeBlur" -> PerfOverrides.noChromeBlur = on
                    "noRims" -> PerfOverrides.noRims = on
                    "noSearchBlur" -> PerfOverrides.noSearchBlur = on
                    "noStatusBlur" -> PerfOverrides.noStatusBlur = on
                    // The mid-range path (flat glass, no ambient motion) on any phone; "autoTier" gives the decision back.
                    "lowTier" -> { com.bloo.bluelink.data.DeviceStatus.lowTierOverride = on; com.bloo.bluelink.data.DeviceStatus.refresh(context) }
                    "autoTier" -> { com.bloo.bluelink.data.DeviceStatus.lowTierOverride = null; com.bloo.bluelink.data.DeviceStatus.refresh(context) }
                }
            }
            AppLog.log("Perf switch: ${extras.keySet().joinToString { "$it=${extras.get(it)}" }}")
        }
    }
}
