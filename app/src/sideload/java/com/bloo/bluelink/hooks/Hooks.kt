package com.bloo.bluelink.hooks

import android.content.Context
import android.os.Bundle
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import android.view.View
import android.view.ViewGroup
import com.bloo.bluelink.MainActivity
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.SettingsStore
import com.bloo.bluelink.data.setLanguage
import com.bloo.bluelink.data.UpdateApi
import com.bloo.bluelink.perf.PerfBench
import com.bloo.bluelink.perf.PerfMonitor
import com.bloo.bluelink.update.UpdateChecker
import com.bloo.bluelink.update.UpdateCheckResult
import com.bloo.bluelink.update.UpdateCleanup
import com.bloo.uicommon.PerfOverrides
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The commands behind [HooksReceiver]. Each broadcast carries `--es cmd <name>` and its arguments, and the answer is written to
 * `Android/data/com.bloo.bluelink/files/hook-out.txt` (replaced each time), one short block that starts with the command and "ok" or
 * "fail", so the sender knows what happened without a screen.
 *
 *  - `ui`                    the screen's elements: text, description, bounds, and what can be done to each (click, scroll)
 *  - `tap --es text X`       clicks the first element whose text or description contains X (`--ei n 1` for the second)
 *  - `scroll --es dir down`  scrolls the largest scrollable element (down, up, left, right; `--ei px 800`)
 *  - `page --es dir left`    swipes the garage's pager
 *  - `back`                  the back button
 *  - `update`                checks for a newer build, downloads it and puts it in `files/staged.apk`; the sender then runs
 *                            `pm install -r` on it (no installer sheet, no PIN)
 *  - `perf`                  the app's own performance report, to `files/hook-perf.txt`
 *  - `sweeps --ei n 3`       the centred car page scrolls down and up n times by itself
 *  - effect switches         `--ez noBlur true` and so on, `--ez reset true` clears them; `--ez lowTier true`, `--ez autoTier true`
 *
 * It never touches the app lock, a PIN, or a car command: nothing here can unlock, lock, start or stop anything on a car.
 */
internal object Hooks {
    private fun outFile(context: Context): File? =
        context.getExternalFilesDir(null)?.let { File(it, "hook-out.txt") }

    private fun reply(context: Context, text: String) {
        runCatching { outFile(context)?.writeText(text) }
        AppLog.log("hook: ${text.lineSequence().firstOrNull().orEmpty()}")
    }

    suspend fun handle(context: Context, extras: Bundle) {
        val cmd = extras.getString("cmd")
        // Effect switches (and "reset", "lowTier", "autoTier", "sweeps") need no cmd.
        applySwitches(context, extras)
        if (cmd == null) {
            // Bundle.get is the only generic accessor: the extras here have arbitrary types.
            @Suppress("DEPRECATION") val dump = extras.keySet().joinToString { "$it=${extras.get(it)}" }
            reply(context, "switches ok: $dump")
            return
        }
        val result = runCatching {
            when (cmd) {
                "ui" -> ui()
                "tap" -> tap(extras.getString("text").orEmpty(), extras.getInt("n", 0))
                "scroll" -> scroll(extras.getString("dir") ?: "down", extras.getInt("px", 800))
                "page" -> page(extras.getString("dir") ?: "left")
                "back" -> back()
                "update" -> update(context)
                "perf" -> perf(context)
                "glass" -> "glass draws " + com.bloo.uicommon.GlassDrawCount.stop() + " (counting stopped)"
                "glassReset" -> { com.bloo.uicommon.GlassDrawCount.reset(); "glass counting from zero" }
                else -> "fail: unknown cmd $cmd"
            }
        }.getOrElse { "fail: ${it.javaClass.simpleName}: ${it.message}" }
        reply(context, "$cmd $result")
    }

    // --- effect switches (measuring) -----------------------------------------------------------------------------------------

    private suspend fun applySwitches(context: Context, extras: Bundle) = withContext(Dispatchers.Main) {
        if (extras.getBoolean("reset", false)) {
            PerfOverrides.noBlur = false; PerfOverrides.noShadows = false
            PerfOverrides.noTextHalo = false; PerfOverrides.noEdgeBlur = false; PerfOverrides.noChromeBlur = false
            PerfOverrides.noRims = false; PerfOverrides.noSearchBlur = false; PerfOverrides.noStatusBlur = false
            PerfOverrides.cardLayers = false; PerfOverrides.staticCardClip = false
            com.bloo.bluelink.perf.AdaptiveFrameRate.headroom = 1.0f
            PerfOverrides.pagerBeyond = 0; PerfOverrides.eagerPebbles = 3; PerfOverrides.pageTurnFx = true
        }
        if (extras.containsKey("headroom")) com.bloo.bluelink.perf.AdaptiveFrameRate.headroom = extras.getFloat("headroom", 1f)
        if (extras.containsKey("pagerBeyond")) PerfOverrides.pagerBeyond = extras.getInt("pagerBeyond", 0)
        if (extras.containsKey("pageTurnFx")) PerfOverrides.pageTurnFx = extras.getBoolean("pageTurnFx", true)
        if (extras.containsKey("eager")) PerfOverrides.eagerPebbles = extras.getInt("eager", 3)
        // Language preference (system/en/es), for exercising the selector from the shell.
        if (extras.containsKey("lang")) SettingsStore(context).setLanguage(extras.getString("lang").orEmpty())
        if (extras.containsKey("sweeps")) PerfBench.autoSweeps = extras.getInt("sweeps", 0)
        for (key in extras.keySet()) {
            // Bundle.get: the value may be of any type, and non-booleans are skipped.
            @Suppress("DEPRECATION") val on = extras.get(key) as? Boolean ?: continue
            when (key) {
                "noBlur" -> PerfOverrides.noBlur = on
                "noShadows" -> PerfOverrides.noShadows = on
                "noTextHalo" -> PerfOverrides.noTextHalo = on
                "noEdgeBlur" -> PerfOverrides.noEdgeBlur = on
                "noChromeBlur" -> PerfOverrides.noChromeBlur = on
                "noRims" -> PerfOverrides.noRims = on
                "noSearchBlur" -> PerfOverrides.noSearchBlur = on
                "noStatusBlur" -> PerfOverrides.noStatusBlur = on
                "extraFullBlur" -> PerfOverrides.extraFullBlur = on
                "cardLayers" -> PerfOverrides.cardLayers = on
                "staticCardClip" -> PerfOverrides.staticCardClip = on
                "lowTier" -> { com.bloo.bluelink.data.DeviceStatus.lowTierOverride = on; com.bloo.bluelink.data.DeviceStatus.refresh(context) }
                "autoTier" -> if (on) { com.bloo.bluelink.data.DeviceStatus.lowTierOverride = null; com.bloo.bluelink.data.DeviceStatus.refresh(context) }
            }
        }
    }

    // --- looking at and driving the screen -----------------------------------------------------------------------------------

    @OptIn(InternalComposeUiApi::class)
    private fun roots(): List<RootForTest> {
        val decor = MainActivity.current?.window?.decorView ?: return emptyList()
        val found = ArrayList<RootForTest>()
        fun walk(v: View) {
            if (v is RootForTest) found += v
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(decor)
        return found
    }

    @OptIn(InternalComposeUiApi::class)
    private fun nodes(): List<SemanticsNode> {
        val out = ArrayList<SemanticsNode>()
        fun walk(n: SemanticsNode) {
            out += n
            n.children.forEach { walk(it) }
        }
        roots().forEach { walk(it.semanticsOwner.rootSemanticsNode) }
        return out
    }

    private fun labelOf(n: SemanticsNode): String {
        val text = n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }.orEmpty()
        val desc = n.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ").orEmpty()
        return listOf(text, desc).filter { it.isNotBlank() }.joinToString(" | ")
    }

    private suspend fun ui(): String = withContext(Dispatchers.Main) {
        val list = nodes()
        val sb = StringBuilder("ok ${list.size} nodes\n")
        for (n in list) {
            val label = labelOf(n)
            val click = n.config.getOrNull(SemanticsActions.OnClick) != null
            val scroll = n.config.getOrNull(SemanticsActions.ScrollBy) != null
            if (label.isBlank() && !click && !scroll) continue
            val b = n.boundsInRoot
            sb.append("[${b.left.toInt()},${b.top.toInt()},${b.right.toInt()},${b.bottom.toInt()}]")
            if (click) sb.append(" CLICK")
            if (scroll) sb.append(" SCROLL")
            if (label.isNotBlank()) sb.append(" ").append(label.take(160))
            sb.append('\n')
        }
        sb.toString()
    }

    /** Words on a button that act on the car or the account: a tap hook that clicks by name must never press these by accident. */
    private val refused = listOf("unlock", "lock", "start", "stop", "horn", "flash", "honk", "sign out", "delete", "remove", "summarize")

    private suspend fun tap(text: String, n: Int): String = withContext(Dispatchers.Main) {
        if (text.isBlank()) return@withContext "fail: no --es text"
        val q = text.lowercase()
        val hits = nodes().filter { node ->
            node.config.getOrNull(SemanticsActions.OnClick) != null && labelOf(node).lowercase().contains(q)
        }
        val node = hits.getOrNull(n) ?: return@withContext "fail: no clickable element contains \"$text\" (${hits.size} found)"
        val label = labelOf(node).lowercase()
        refused.firstOrNull { label.contains(it) }?.let { return@withContext "fail: refused, \"${labelOf(node).take(60)}\" looks like a car or account action ($it)" }
        val done = node.config.getOrNull(SemanticsActions.OnClick)?.action?.invoke() ?: false
        if (done) "ok clicked \"${labelOf(node).take(80)}\"" else "fail: the click was refused"
    }

    private suspend fun scroll(dir: String, px: Int): String = withContext(Dispatchers.Main) {
        val scrollables = nodes().filter { it.config.getOrNull(SemanticsActions.ScrollBy) != null }
        val vertical = dir == "down" || dir == "up"
        // The largest scrollable of the right axis: the page, not a small row.
        val node = scrollables.maxByOrNull {
            val b = it.boundsInRoot
            if (vertical) b.height else b.width
        } ?: return@withContext "fail: nothing scrollable on screen"
        val dx = when (dir) { "left" -> -px.toFloat(); "right" -> px.toFloat(); else -> 0f }
        val dy = when (dir) { "up" -> -px.toFloat(); "down" -> px.toFloat(); else -> 0f }
        val done = node.config.getOrNull(SemanticsActions.ScrollBy)?.action?.invoke(dx, dy) ?: false
        if (done) "ok scrolled $dir $px" else "fail: scroll refused"
    }

    private suspend fun page(dir: String): String = withContext(Dispatchers.Main) {
        val pager = nodes().firstOrNull { it.config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange) != null }
            ?: return@withContext "fail: no pager on screen"
        val action = when (dir) {
            "left", "next" -> pager.config.getOrNull(SemanticsActions.PageRight) ?: pager.config.getOrNull(SemanticsActions.PageDown)
            else -> pager.config.getOrNull(SemanticsActions.PageLeft) ?: pager.config.getOrNull(SemanticsActions.PageUp)
        }
        val done = action?.action?.invoke() ?: pager.config.getOrNull(SemanticsActions.ScrollBy)
            ?.action?.invoke(if (dir == "left" || dir == "next") pager.boundsInRoot.width else -pager.boundsInRoot.width, 0f) ?: false
        if (done) "ok paged $dir" else "fail: page refused"
    }

    private suspend fun back(): String = withContext(Dispatchers.Main) {
        val a = MainActivity.current ?: return@withContext "fail: no activity"
        a.onBackPressedDispatcher.onBackPressed()
        "ok"
    }

    // --- updates and performance -------------------------------------------------------------------------------------------

    /** Checks for a newer build and stages it for the sender's `pm install`; does not install anything itself. */
    private suspend fun update(context: Context): String {
        val check = UpdateChecker.checkPhone(context, force = true)
        val info = (check as? UpdateCheckResult.Available)?.info
            ?: return "ok up to date ($check)"
        val url = info.run.phoneApkUrl ?: return "fail: build ${info.run.runNumber} has no APK link"
        val dest = UpdateCleanup.stagedApkFile(context)
        val ok = UpdateApi.downloadApk(url, dest) { }
        if (!ok) return "fail: download of build ${info.run.runNumber} failed"
        val out = File(context.getExternalFilesDir(null) ?: return "fail: no external files dir", "staged.apk")
        withContext(Dispatchers.IO) { dest.copyTo(out, overwrite = true) }
        return "ok build ${info.run.runNumber} staged at ${out.absolutePath} (${out.length()} bytes)"
    }

    private suspend fun perf(context: Context): String = withContext(Dispatchers.IO) {
        val text = com.bloo.bluelink.data.LogRedactor.redact(PerfMonitor.saveableReport(), com.bloo.bluelink.data.LogRedactor.privateTerms(context))
        val out = File(context.getExternalFilesDir(null) ?: return@withContext "fail: no external files dir", "hook-perf.txt")
        out.writeText(text)
        "ok ${text.length} chars at ${out.absolutePath}"
    }
}
