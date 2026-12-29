package com.bloo.bluelink

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.bloo.bluelink.data.UpdateApi
import com.bloo.bluelink.data.UpdateInfo
import com.bloo.bluelink.data.installDownloadedApk
import com.bloo.bluelink.ui.strings.resolveLanguage
import com.bloo.bluelink.ui.strings.stringsFor
import com.bloo.bluelink.update.UpdateCheckResult
import com.bloo.bluelink.update.UpdateChecker
import com.bloo.bluelink.update.UpdateCleanup
import com.bloo.bluelink.update.UpdateRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * What is left when the app has crashed (see [BlooApplication]): restart it, get a newer build, copy the report. Runs in a fresh process.
 *
 * Plain Android views on purpose, with no Compose and nothing of the design system: any of that may be what crashed, and this screen has to
 * open regardless.
 */
class CrashActivity : Activity() {
    companion object {
        /** The full report (device and build, stack trace, log), despite the name. */
        const val EXTRA_STACK_TRACE = "stack_trace"

        /** The most of a report the clipboard is given: more than this and the copy itself can fail. */
        private const val CopyMaxChars = 200_000
        private const val PadDp = 20f
    }

    private val strings by lazy { stringsFor(resolveLanguage("system", resources.configuration.locales[0]?.language.orEmpty())) }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var status: TextView
    private lateinit var update: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val report = intent.getStringExtra(EXTRA_STACK_TRACE) ?: "(no crash report captured)"
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val ink = if (night) Color.WHITE else Color.BLACK
        val pad = (PadDp * resources.displayMetrics.density).roundToInt()

        fun text(value: String, sp: Float) = TextView(this).apply { text = value; textSize = sp; setTextColor(ink) }
        fun button(label: String, onTap: () -> Unit) = Button(this).apply { text = label; isAllCaps = false; setOnClickListener { onTap() } }

        status = text("", 14f)
        update = button(strings.checkForUpdates, ::check)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            listOf(
                text(strings.crashTitle, 22f),
                button(strings.restartBloo, ::restartApp),
                update,
                button(strings.copyWord) { copy(report) },
                status,
                text(report, 11f).apply { typeface = Typeface.MONOSPACE; setTextIsSelectable(true) },
            ).forEach { addView(it, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)) }
        }
        val page = ScrollView(this).apply {
            setBackgroundColor(if (night) Color.BLACK else Color.WHITE)
            clipToPadding = false
            addView(column)
        }
        ViewCompat.setOnApplyWindowInsetsListener(page) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(page)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun restartApp() {
        startActivity(
            Intent(this, MainActivity::class.java).setAction(Intent.ACTION_MAIN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
        )
        finish()
    }

    private fun copy(report: String) {
        // Too long to copy whole, it keeps its start (what crashed) and its end (what led there).
        val fits = if (report.length <= CopyMaxChars) report else report.take(CopyMaxChars / 2) + "\n…\n" + report.takeLast(CopyMaxChars / 2)
        val clip = ClipData.newPlainText(strings.clipboardCrashLabel, fits)
        runCatching { getSystemService(ClipboardManager::class.java).setPrimaryClip(clip) }
    }

    /** One button, one step at a time: look for a newer build, then get and install it. A Play copy is sent to Play, which updates it. */
    private fun check() {
        if (!UpdateRuntime.usesGitHub(this)) return open(UpdateRuntime.PLAY_LISTING_URL)
        step(strings.checkingEllipsis)
        scope.launch {
            when (val result = withContext(Dispatchers.IO) { UpdateChecker.checkPhone(this@CrashActivity, force = true) }) {
                is UpdateCheckResult.Available ->
                    next(strings.downloadBuildTpl.replace("%1\$s", result.info.run.runNumber.toString()), "") { install(result.info) }
                is UpdateCheckResult.UpToDate -> next(strings.checkForUpdates, strings.crashAlreadyLatest, ::check)
                is UpdateCheckResult.Skipped -> next(strings.checkForUpdates, strings.couldNotCheckJustNow, ::check)
                is UpdateCheckResult.Failed -> next(strings.openGitHubInstead, result.error ?: strings.couldNotReachGitHubShort) { open(UpdateApi.RELEASES_URL) }
            }
        }
    }

    private fun install(info: UpdateInfo) {
        val url = info.run.phoneApkUrl ?: return open(UpdateApi.RELEASES_URL)
        step(strings.downloadingWord)
        scope.launch {
            val apk = UpdateCleanup.stagedApkFile(this@CrashActivity)
            val got = UpdateApi.downloadApk(url, apk) { done -> runOnUiThread { status.text = "${(done * 100).roundToInt()}%" } }
            when {
                !got -> next(strings.openGitHubInstead, strings.downloadFailedMsg) { open(UpdateApi.RELEASES_URL) }
                installDownloadedApk(this@CrashActivity, apk) -> next(strings.checkForUpdates, strings.openingInstallerEllipsis, ::check)
                else -> next(strings.openGitHubInstead, strings.installerOpenFailedLong) { open(UpdateApi.RELEASES_URL) }
            }
        }
    }

    /** Working: the button says so and takes no taps. */
    private fun step(label: String) {
        status.text = ""
        update.text = label
        update.isEnabled = false
    }

    /** The button's next offer, with what just happened under it. */
    private fun next(label: String, said: String, onTap: () -> Unit) {
        status.text = said
        update.text = label
        update.isEnabled = true
        update.setOnClickListener { onTap() }
    }

    private fun open(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
}
