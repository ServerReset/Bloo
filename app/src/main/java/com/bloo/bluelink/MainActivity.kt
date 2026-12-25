package com.bloo.bluelink

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Build
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.bloo.bluelink.data.StartupLabels
import com.bloo.bluelink.data.afterFirstFrame
import com.bloo.bluelink.data.StartupTrace
import com.bloo.bluelink.data.brand
import com.bloo.bluelink.ui.offerSharedFile
import com.bloo.bluelink.ui.recheckAiOnForeground
import com.bloo.bluelink.ui.summarizeMissingOnForeground
import com.bloo.bluelink.ui.AppViewModel
import com.bloo.bluelink.ui.BlooApp
import com.bloo.bluelink.ui.BlooTheme
import com.bloo.bluelink.ui.ensureAutoLockWatcher
import com.bloo.bluelink.ui.ensureLiveDeviceLocation
import com.bloo.bluelink.ui.handleShortcut
import com.bloo.bluelink.ui.BlooLink
import com.bloo.bluelink.ui.Shortcut
import com.bloo.bluelink.ui.APP_ACTION_FEATURE
import com.bloo.bluelink.ui.appActionLink
import com.bloo.bluelink.ui.sharedTextLink
import com.bloo.bluelink.ui.acceptsOpenWith
import com.bloo.bluelink.ui.continueUri
import com.bloo.bluelink.ui.HANDOFF_SDK
import com.bloo.bluelink.ui.handedOffLink
import com.bloo.bluelink.ui.handoffData
import com.bloo.bluelink.ui.offerHandoff
import com.bloo.bluelink.ui.parseBlooLink
import com.bloo.bluelink.ui.maybeRelock
import com.bloo.bluelink.ui.onShizukuPermissionResult
import com.bloo.bluelink.ui.refreshShizukuAvailable
import com.bloo.bluelink.work.AlertWorker
import com.bloo.bluelink.work.MainToMainSyncWorker
import com.bloo.bluelink.work.UpdateCheckWorker
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.bloo.bluelink.data.DiagSettings
import com.bloo.bluelink.perf.PerfMonitor
import com.bloo.bluelink.update.PlayUpdates
import com.bloo.bluelink.update.shizukuInstall
import androidx.compose.runtime.LaunchedEffect

/**
 * The app's single Activity: hosts the Compose UI tree ([BlooApp]) and owns the process-wide setup
 * that only needs to happen once per launch -- scheduling the background workers and routing
 * shortcut intents into the ViewModel.
 */
/** An intent extra asking for the widget pin dialog: adb ... --es bloo_pin widget. */
private const val EXTRA_PIN = "bloo_pin"
private const val PIN_WIDGET = "widget"

/** Whether an intent extra asks for the widget pin dialog. Pure, so it is unit-tested. */
internal fun wantsWidgetPin(extra: String?): Boolean = extra == PIN_WIDGET

class MainActivity : FragmentActivity() {
    companion object {
        /** The most recently created MainActivity, for [StartupFrameMonitor]'s `reportFullyDrawn()`. */
        @Volatile
        var current: MainActivity? = null
            private set

        /** The longest the first frame waits for the saved appearance: a slow read must not hold the app off screen. */
        private const val APPEARANCE_WAIT_MS = 400L
    }

    private val viewModel: AppViewModel by viewModels()

    // App-lock bookkeeping: when we last left the foreground, and whether this is the very first
    // foreground (cold start, where the ViewModel already decides the lock).
    private var backgroundedAt = 0L
    private var firstStart = true

    // When the screen last turned off, for LockTiming.SCREEN_OFF; only a screen-off after backgrounding re-locks.
    @Volatile
    private var screenOffAt = 0L

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) screenOffAt = android.os.SystemClock.elapsedRealtime()
        }
    }

    // Shizuku permission result → the ViewModel's update flow. Typed via the interface so this
    // Activity needn't import the library, which not every build has.

    /**
     * Holds the first frame (the launch window stays up) until the saved appearance is read, at most [APPEARANCE_WAIT_MS]: drawn
     * before it, the app showed the defaults' wallpaper colours and then switched to the person's palette, a flash of the wrong colours.
     */
    private fun holdFirstFrameForAppearance() {
        val content = findViewById<android.view.View>(android.R.id.content)
        val giveUpAt = android.os.SystemClock.uptimeMillis() + APPEARANCE_WAIT_MS
        content.viewTreeObserver.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                val go = viewModel.appearanceReady.value || android.os.SystemClock.uptimeMillis() >= giveUpAt
                if (go) content.viewTreeObserver.removeOnPreDrawListener(this) else content.postInvalidateOnAnimation()
                return go
            }
        })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        StartupTrace.mark(StartupLabels.MAIN_ACTIVITY_ON_CREATE_BEGIN)
        super.onCreate(savedInstanceState)
        current = this
        StartupTrace.mark(StartupLabels.MAIN_ACTIVITY_SUPER_ON_CREATE_DONE)
        // ACTION_SCREEN_OFF is a protected broadcast (a manifest receiver never sees it) but a
        // runtime-registered one does. Exported so the SYSTEM can deliver it. After the first frame: it only times a later re-lock.
        afterFirstFrame {
            ContextCompat.registerReceiver(
                this, screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_EXPORTED,
            )
        }
        // Fully transparent system bars so the app's gradient shows through and content can draw
        // edge-to-edge behind the status & navigation bars.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        StartupTrace.mark("MainActivity: receiver + edge-to-edge done")
        // Performance numbers for the log and Debug card. Logging switches first; the monitor starts only if advanced logging is on.
        DiagSettings.load(this)
        StartupTrace.mark("MainActivity: DiagSettings.load done")
        PerfMonitor.install(this)
        StartupTrace.mark("MainActivity: PerfMonitor.install done")
        // A high-refresh screen steps down to a steady 60 Hz while the glass cannot keep up with it (see AdaptiveFrameRate).
        com.bloo.bluelink.perf.AdaptiveFrameRate.install(this)
        StartupTrace.mark("MainActivity: AdaptiveFrameRate.install done")
        // Seed inMultiWindowMode: onMultiWindowModeChanged only fires on a transition, missing a cold start into split-screen.
        com.bloo.bluelink.ui.inMultiWindowMode = isInMultiWindowMode
        // Off main: each schedule() is a synchronous Room round-trip that would delay the first frame.
        lifecycleScope.launch(Dispatchers.Default) {
            AlertWorker.schedule(applicationContext)
            MainToMainSyncWorker.schedule(applicationContext)
            // A copy Play installed has no CI-build check to run -- Play updates it (see UpdateRuntime).
            if (com.bloo.bluelink.update.UpdateRuntime.usesGitHub(applicationContext)) {
                UpdateCheckWorker.schedule(applicationContext)
            }
        }
        // Android 17's Handoff: offered on the person's other devices while there is something to pick up there.
        if (Build.VERSION.SDK_INT >= HANDOFF_SDK) afterFirstFrame {
            lifecycleScope.launch {
                viewModel.state.map { currentLink() != null }.distinctUntilChanged().collect { offerHandoff(this@MainActivity, it) }
            }
        }
        // Registered unconditionally so a Shizuku started after launch still routes its result. Removed in onDestroy.
        // After the first frame: it only carries the answer to a permission asked for later, and loading Shizuku took ~100 ms of start-up.
        afterFirstFrame {
            runCatching { shizukuInstall().registerPermissionResultListener { code, result -> viewModel.onShizukuPermissionResult(code, result) } }
        }
        StartupTrace.mark("MainActivity: Shizuku listener done")
        // Notification permission is requested from the onboarding screen (on a button tap), not
        // silently on first launch.
        if (savedInstanceState == null) {
            handleShortcutIntent(intent)
            handleShareIntent(intent)
            handleOpenWithIntent(intent)
            handleDeepLinkIntent(intent)
            routeLink(handedOffLink(intent))
            handlePinIntent(intent)
            setIntent(Intent())
        }
        StartupTrace.mark(StartupLabels.MAIN_ACTIVITY_PRE_SET_CONTENT_DONE)
        // Touched before setContent, not for its value: constructs the ViewModel ahead of the first frame.
        @Suppress("UNUSED_EXPRESSION")
        viewModel
        StartupTrace.mark(StartupLabels.MAIN_ACTIVITY_VIEW_MODEL_CONSTRUCTED)
        StartupTrace.mark(StartupLabels.MAIN_ACTIVITY_SET_CONTENT_BEGIN)
        holdFirstFrameForAppearance()
        // The system's content-capture scan (for suggestions) walks the whole accessibility tree on the main thread about five times a
        // second, 2 to 5 ms a time, and lands on a frame: a system trace of a scroll showed it as a periodic frame spike. Nothing here
        // needs it; screen readers and autofill are separate and keep working.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.decorView.importantForContentCapture = android.view.View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS
        }
        setContent {
            val appearance by viewModel.appearance.collectAsStateWithLifecycle()
            // The next launch screen follows the theme chosen here, not the phone's (see syncSystemNightMode).
            LaunchedEffect(appearance.themeMode) { com.bloo.bluelink.ui.syncSystemNightMode(this@MainActivity, appearance.themeMode) }
            // Memoize palette lookup to avoid repeated linear search through custom palettes
            val activeCustom = remember(
                appearance.dynamicColor, appearance.customPalettes, appearance.activeCustomPaletteId
            ) {
                if (!appearance.dynamicColor)
                    appearance.customPalettes.find { it.id == appearance.activeCustomPaletteId }
                else null
            }
            BlooTheme(
                themeMode = appearance.themeMode,
                fontChoice = appearance.fontChoice,
                classicHeadings = appearance.classicHeadings,
                dynamicColor = appearance.dynamicColor,
                colorPalette = appearance.colorPalette,
                customPalette = activeCustom,
                uiScale = appearance.uiScale,
                vibrancy = appearance.vibrancy,
            ) {
                // Direction: explicit layout override wins, then hand mirroring, then the system
                // (per-app language) direction - auto at both levels follows Android's setting.
                val direction = if (
                    com.bloo.bluelink.data.effectiveRtl(
                        androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl,
                        appearance.handMode,
                        appearance.layoutDirection,
                    )
                ) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalLayoutDirection provides direction,
                ) {
                    // Mirrored layout, but English stays English: a right-to-left paragraph direction reorders "2 cars" into "cars 2".
                    androidx.compose.material3.ProvideTextStyle(
                        androidx.compose.ui.text.TextStyle(textDirection = androidx.compose.ui.text.style.TextDirection.Content),
                    ) { com.bloo.bluelink.ui.SpatialRoot { BlooApp(viewModel) } }
                }
            }
        }
    }

    /** Keeps [com.bloo.bluelink.ui.inMultiWindowMode] live across split-screen/freeform changes. */
    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        com.bloo.bluelink.ui.inMultiWindowMode = isInMultiWindowMode
    }

    /** Records when the Activity left the foreground, for the next [onStart]'s app-lock check. */
    override fun onStop() {
        super.onStop()
        PerfMonitor.foreground(false)
        backgroundedAt = android.os.SystemClock.elapsedRealtime()
        viewModel.appForeground.value = false
    }

    override fun onStart() {
        StartupTrace.mark(StartupLabels.MAIN_ACTIVITY_ON_START)
        super.onStart()
        PerfMonitor.foreground(true)
        viewModel.appForeground.value = true
        viewModel.recheckAiOnForeground()
        viewModel.summarizeMissingOnForeground()
        // Reattach AutoLock's Bluetooth watcher. Idempotent: it never starts an evaluation.
        viewModel.ensureAutoLockWatcher()
        // Recover the device-location collector after a permission granted from system settings
        // (the app's own dialog restarts it directly). Idempotent when the collector is healthy.
        viewModel.ensureLiveDeviceLocation()
        // Cold start is handled by the ViewModel; only re-evaluate on warm resumes.
        if (!firstStart) {
            viewModel.maybeRelock(backgroundedAt, screenOffAt > backgroundedAt)
            // Re-probe Shizuku, which may have been started while away. Off main.
            viewModel.refreshShizukuAvailable()
        }
        refreshUpdates()
        firstStart = false
    }

    /**
     * Updates for a copy Google Play installed: Play owns them. Decided from the installer, not the
     * flavor, since Play can adopt a sideloaded copy with matching signatures.
     */
    private fun refreshUpdates() {
        if (!com.bloo.bluelink.update.UpdateRuntime.usesGitHub(this)) PlayUpdates.onForeground(this)
    }

    override fun onResume() {
        StartupTrace.mark(StartupLabels.MAIN_ACTIVITY_ON_RESUME_BEGIN)
        super.onResume()
        StartupTrace.mark(StartupLabels.MAIN_ACTIVITY_ON_RESUME_END)
    }

    /** Remove the Shizuku listener so it doesn't leak past this Activity instance. */
    override fun onDestroy() {
        if (current === this) current = null
        PerfMonitor.uninstall()
        com.bloo.bluelink.perf.AdaptiveFrameRate.uninstall(this)
        runCatching { unregisterReceiver(screenOffReceiver) }
        runCatching { shizukuInstall().unregisterPermissionResultListener() }
        super.onDestroy()
    }

    /** A new launch Intent while running; [setIntent] so a later recreation doesn't re-process the old one. */
    /**
     * Cross-device continuation: what the system hands another device when the user picks this
     * session up elsewhere (Assistant, ChromeOS resume). The car being viewed, as its verified
     * HTTPS link, so the other device opens on the same car.
     */
    override fun onProvideAssistContent(outContent: android.app.assist.AssistContent) {
        super.onProvideAssistContent(outContent)
        currentLink()?.let { outContent.webUri = it.toUri() }
    }

    /** The link to what is on screen right now, or null when another device has nothing to pick up. */
    private fun currentLink(): String? {
        val state = viewModel.state.value
        return continueUri(state.screen, state.vehicles.getOrNull(viewModel.currentIndex.value)?.vin, viewModel.onSettingsPageSlot.value)
    }

    /** Android 17: another of the person's devices is picking this session up. */
    @androidx.annotation.RequiresApi(HANDOFF_SDK)
    override fun onHandoffActivityDataRequested(info: android.app.HandoffActivityDataRequestInfo): android.app.HandoffActivityData =
        handoffData(this, currentLink())

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
        handleShareIntent(intent)
        handleOpenWithIntent(intent)
        handleDeepLinkIntent(intent)
        routeLink(handedOffLink(intent))
        handlePinIntent(intent)
    }

    /** A picture or a settings file shared into the app from another app's share sheet; see ShareIntake.kt. */
    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
        if (uri == null) {
            // A text share: only a Bloo link in it is acted on; anything else is ignored.
            val link = sharedTextLink(intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString())
            if (link != null) {
                routeLink(link)
                intent.action = null
            }
            return
        }
        viewModel.offerSharedFile(uri, intent.type ?: contentResolver.getType(uri))
        // Taken, so a later re-delivery of this same intent does not offer the file again.
        intent.action = null
    }

    /**
     * Route a bloo:// deep link (see ui/DeepLinks.kt): navigation only. A car link reuses the
     * shortcut path with the "open" command, so it selects the car and waits out the app lock
     * exactly like a launcher shortcut tap; a settings link travels the pager the same way the
     * Ctrl+, keyboard shortcut does. Anything unparsable is ignored.
     */
    private fun handleDeepLinkIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        // A bloo:// or verified HTTPS link, or an Assistant App Action's feature extra (see
        // res/xml/shortcuts.xml): both end on the same navigation-only routes.
        val link = parseBlooLink(intent.data?.toString()) ?: appActionLink(intent.getStringExtra(APP_ACTION_FEATURE))
        routeLink(link)
    }

    /** Every inbound link (deep link, App Action, shared text) ends here: navigation only, never a car command. */
    private fun routeLink(link: BlooLink?) {
        when (link) {
            is BlooLink.Car -> viewModel.handleShortcut(link.id, "open", backgroundedAt, screenOffAt > backgroundedAt)
            BlooLink.Settings -> viewModel.shortcutEvents.tryEmit(Shortcut.Settings)
            null -> Unit
        }
    }

    /**
     * An intent asking for the home-screen widget pin dialog (the system places it with one tap;
     * a manual placement needs a launcher drag that automation cannot do).
     */
    private fun handlePinIntent(intent: Intent?) {
        if (!wantsWidgetPin(intent?.getStringExtra(EXTRA_PIN))) return
        intent?.removeExtra(EXTRA_PIN)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(android.appwidget.AppWidgetManager::class.java)
        if (!manager.isRequestPinAppWidgetSupported) return
        manager.requestPinAppWidget(
            android.content.ComponentName(this, com.bloo.bluelink.widget.BlooWidgetReceiver::class.java),
            null,
            null,
        )
    }

    /** "Open with Bloo" on a settings file: the same import as sharing it. */
    private fun handleOpenWithIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        val mime = intent.type ?: contentResolver.getType(uri)
        if (!acceptsOpenWith(uri.toString(), mime)) return
        viewModel.offerSharedFile(uri, mime)
        // Taken, so a re-delivery of the same intent does not offer it again.
        intent.action = null
    }

    /** Route an app-icon shortcut (lock/unlock/climate/open a car) to the VM. */
    private fun handleShortcutIntent(intent: Intent?) {
        if (intent?.action != Shortcuts.ACTION) return
        val vin = intent.getStringExtra(Shortcuts.EXTRA_VIN) ?: return
        val cmd = Shortcuts.commandIn(this, intent) ?: return
        reportShortcutUsage(vin, cmd)
        viewModel.handleShortcut(vin, cmd, backgroundedAt, screenOffAt > backgroundedAt)
    }

    /**
     * The id must be the EXACT one [Shortcuts.refresh] registered ("cmd_vin" or "bluelink_<brand>").
     * Best-effort: never a reason for a shortcut tap to fail.
     */
    private fun reportShortcutUsage(vin: String, cmd: String) {
        val id = if (cmd == "bluelink") {
            val brand = runCatching {
                viewModel.state.value.vehicles.firstOrNull { it.vin == vin }?.brand?.name
            }.getOrNull() ?: return
            "bluelink_$brand"
        } else {
            "${cmd}_$vin"
        }
        runCatching { ShortcutManagerCompat.reportShortcutUsed(this, id) }
    }
}
