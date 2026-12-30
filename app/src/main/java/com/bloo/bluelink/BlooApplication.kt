package com.bloo.bluelink

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.work.Configuration
import coil.imageLoader
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.StartupLabels
import com.bloo.bluelink.data.StartupTrace
import com.bloo.bluelink.data.snapshot
import com.bloo.bluelink.data.warmUp
import com.bloo.bluelink.data.DeviceStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.bloo.uicommon.content
import com.bloo.bluelink.data.ActivityLogFile
import com.bloo.bluelink.data.ApiHttp
import com.bloo.bluelink.data.SessionStore
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.StatusCache
import com.bloo.bluelink.wear.WatchPresence
import com.bloo.bluelink.widget.BlooWidgetUpdater
import com.bloo.bluelink.work.WorkManagerInit
import kotlinx.coroutines.launch

/**
 * Installs a process-wide uncaught exception handler first thing, handing a crash off to
 * [CrashActivity] with the stack trace, device/build info and [AppLog] history.
 *
 * Also implements [Configuration.Provider] for WorkManager on-demand initialization: the manifest
 * removes the default initializer, and WorkManager's own services call `WorkManager.getInstance`
 * directly (bypassing [WorkManagerInit]), so a delegate is required.
 *
 * Also starts [DeviceStatus]'s single process-wide listeners (battery saver, thermal, lock state).
 */
class BlooApplication : Application(), Configuration.Provider, coil.ImageLoaderFactory {
    /** Earliest hook the process gets, before [onCreate] and any ContentProvider; instrumented for that reason. */
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        // Set before the first mark, so the earliest marks honour it too.
        StartupTrace.logcatEnabled = BuildConfig.DEBUG
        StartupTrace.mark(StartupLabels.APPLICATION_ATTACH_BASE_CONTEXT)
        // Start frame timings as early as possible so the first Compose frames are in the window.
        StartupFrameMonitor.start()
        // Schedule the gap report for after startup settles.
        StartupTrace.scheduleSummary()
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build().also {
            // Timed: WorkManager's lazy self-init runs on whichever thread first asks, possibly main.
            StartupTrace.mark(StartupLabels.WORK_MANAGER_CONFIGURATION_REQUESTED)
        }

    /** Caps Coil's memory cache (80MB) and disk cache (256MB) with fixed byte caps, since the map streams unbounded tiles.
     *  The disk cache keeps tiles past expiry so a recent map draws offline. */
    override fun newImageLoader(): coil.ImageLoader = coil.ImageLoader.Builder(this)
        .memoryCache {
            coil.memory.MemoryCache.Builder(this)
                .maxSizeBytes(80 * 1024 * 1024)
                .build()
        }
        .diskCache {
            coil.disk.DiskCache.Builder()
                .directory(cacheDir.resolve("coil_disk_cache"))
                .maxSizeBytes(256 * 1024 * 1024)
                .build()
        }
        .respectCacheHeaders(false)
        .build()

    /** A theme, font size or locale change: the widgets bake the theme into their photo and budget lines by font size. */
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        BlooWidgetUpdater.requestUpdate(this)
    }

    override fun onCreate() {
        StartupTrace.mark(StartupLabels.APPLICATION_ON_CREATE_BEGIN)
        super.onCreate()
        // Before any glass attaches (the flag is read on attach): lets glass marked `backdrop` read the pixels behind it on Android 37
        // rather than redraw its sources each frame. Experimental in Haze 2.0; any failure falls back to the sources by itself.
        enablePlatformBackdrop()
        installCrashHandler()
        // Brings the background pools' threads up now, while nothing is moving. The first settle of a swipe otherwise asks for them
        // (the app saves the selected car there), and creating a thread on the main thread is a visible hitch.
        warmBackgroundThreads()
        // The activity log is kept in a file as well as in the panel's buffer, so a long session can be saved in full.
        ActivityLogFile.init(this)
        AppLog.sink = { ActivityLogFile.append(it) }
        // Debug builds also print every line to logcat, so the screenshot runs can show what the app did.
        if (BuildConfig.DEBUG) AppLog.debugSink = { android.util.Log.i("BlooApp", it) }
        installStartupStrictMode()
        StartupTrace.mark(StartupLabels.APPLICATION_SUPER_ON_CREATE_DONE)
        DeviceStatus.ensureInitialized(this)
        // Keeps any homescreen widget in step with the car data.
        BlooWidgetUpdater.start(this)
        StartupTrace.mark(StartupLabels.DEVICE_STATUS_INITIALIZED)
        // Warm the biggest data classes off the main thread, before AppViewModel needs them.
        // Normal priority, not MIN: main can wait on this work (class init locks, the same DataStore).
        ioScope().launch {
            runCatching {
                // First: MainActivity reads these on the main thread before its first frame, and a preferences file is read from
                // disk once, by whoever opens it first. Opened here, that read was ~70 ms of start-up on the main thread.
                com.bloo.bluelink.data.DiagSettings.load(applicationContext)
                StartupTrace.trace(StartupLabels.CLASS_WARM_UP_STORES) {
                    val app = applicationContext
                    com.bloo.bluelink.data.SettingsStore(app)
                    SnapshotStore(app)
                    StatusCache(app)
                    SessionStore(app)
                }
                // Encrypted-prefs warm-up (see CredentialStore.warmUp), off the auto-login critical path.
                StartupTrace.trace(StartupLabels.CREDENTIAL_CRYPTO_WARM_UP) {
                    com.bloo.bluelink.data.CredentialStore(applicationContext).warmUp()
                }
                // OkHttp is the heaviest class-load chain; build the shared client here so the first request finds it ready.
                StartupTrace.trace(StartupLabels.OKHTTP_CLASS_WARM_UP) {
                    ApiHttp.client
                }
                // Coil's singleton loader otherwise builds on main at the first map tile.
                StartupTrace.trace(StartupLabels.COIL_IMAGE_LOADER_WARM_UP) {
                    applicationContext.imageLoader
                }
                // Compose's animation classes, so the first tap's animation doesn't pay their load.
                StartupTrace.trace(StartupLabels.COMPOSE_ANIMATION_CLASS_WARM_UP) {
                    androidx.compose.animation.core.Animatable(0f)
                    androidx.compose.animation.core.spring<Float>()
                    androidx.compose.animation.core.tween<Float>(140)
                }
                // Settings DataStore first read, otherwise paid on the path to the garage.
                val dataStoreStarted = StartupTrace.begin()
                com.bloo.bluelink.data.SettingsStore(applicationContext).warmUp()
                StatusCache(applicationContext).warmUp()
                // Snapshot and session stores feed the first garage reads.
                SnapshotStore(applicationContext).warmUp()
                SessionStore(applicationContext).warmUp()
                StartupTrace.end(StartupLabels.SETTINGS_DATASTORE_WARM_UP, dataStoreStarted)
            }.onFailure { rethrowIfCancellation(it) }
        }
        AppLog.log("▶ App starting: ${deviceSummary()}")
        // Watch presence + snapshot push, off main; with no watch or Play Services it's a no-op.
        Thread {
            runCatching { WatchPresence.start(applicationContext) }
            // Drop staged update APKs from a previous session (see UpdateCleanup).
            runCatching { com.bloo.bluelink.update.UpdateCleanup.clearStagedDownloads(applicationContext) }
        }.apply { priority = Thread.MIN_PRIORITY }.start()
        StartupTrace.mark(StartupLabels.APPLICATION_ON_CREATE_END)
    }

    /**
     * Sends any uncaught exception to [CrashActivity] with a report. Installed first thing in [onCreate], before any background work
     * starts, so a crash in that work (or in onCreate itself) still reaches the crash screen.
     */
    // Deliberately not chaining to the default handler: it owns the whole crash path (report, CrashActivity,
    // kill), and delegating would show the system "app has stopped" dialog over CrashActivity.
    @android.annotation.SuppressLint("DefaultUncaughtExceptionDelegation")
    private fun installCrashHandler() {
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val trace = Log.getStackTraceString(throwable)
            Log.e("BlooCrash", "Uncaught exception on ${thread.name}:\n$trace")
            try {
                // Gather the whole report now: CrashActivity starts in a new process with none of this in memory.
                val report = buildString {
                    appendLine("Bloo crashed on ${thread.name}")
                    appendLine("Device: ${deviceSummary()}")
                    appendLine()
                    appendLine("--- Stack trace ---")
                    appendLine(trace)
                    // What the network had been doing: a crash right after a timeout or a 5xx is a different story
                    // from one on a quiet connection. Synchronous and disk-free, so it is safe here.
                    appendLine()
                    appendLine("--- Network (this session) ---")
                    runCatching {
                        appendLine(com.bloo.bluelink.data.ApiHealth.lines().joinToString("\n").ifBlank { "(no calls)" })
                        val timings = com.bloo.bluelink.data.ApiHealth.timingLines()
                        if (timings.isNotEmpty()) appendLine(timings.joinToString("\n"))
                    }
                    // The log file's queued lines, written before the process goes.
                    runCatching { com.bloo.bluelink.data.ActivityLogFile.flushNow() }
                    // Newest first, as the app's own log view is.
                    val logLines = AppLog.snapshot().asReversed()
                    appendLine("--- App log (most recent ${logLines.size} lines, newest first) ---")
                    if (logLines.isEmpty()) {
                        append("(empty: crashed before anything logged, or log() was never reached)")
                    } else {
                        append(logLines.joinToString("\n"))
                    }
                }
                val intent = Intent(this, CrashActivity::class.java).apply {
                    action = Intent.ACTION_MAIN
                    putExtra(CrashActivity.EXTRA_STACK_TRACE, report)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                startActivity(intent)
            } catch (e: Throwable) {
            // The crash screen couldn't come up; fall through to the kill.
            }
            // Always kill: this handler runs inline on the crashing (usually main) thread, and returning would
            // leave a dead Looper and a frozen process. startActivity() already reached system_server, so
            // CrashActivity starts in a fresh process.
            android.os.Process.killProcess(android.os.Process.myPid())
            Runtime.getRuntime().exit(10)
        }
    }

    /** Releases Coil's caches under memory pressure, since its retained bitmaps otherwise never shrink. */
    // TRIM_MEMORY_RUNNING_* are the levels onTrimMemory actually reports; the typed Coil
    // imageLoader access is still behind the experimental marker.
    @Suppress("DEPRECATION")
    @kotlin.OptIn(coil.annotation.ExperimentalCoilApi::class)
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Called on main: the memory cache clears inline, but the disk cache clear is file I/O, so off-thread.
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            AppLog.log("onTrimMemory($level): clearing Coil's memory cache")
            runCatching { imageLoader.memoryCache?.clear() }
        }
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL) {
            kotlin.concurrent.thread(name = "coil-trim-disk-cache") {
                runCatching { imageLoader.diskCache?.clear() }
            }
        }
    }

    /**
     * Debug-only StrictMode: reports every main-thread disk read/write and network call to logcat
     * (tag "StrictMode"), which is the fastest way to attribute a startup stall to the thread it
     * happened on.
     */
    private fun installStartupStrictMode() {
        if (!BuildConfig.DEBUG) return
        runCatching {
            android.os.StrictMode.setThreadPolicy(
                android.os.StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .detectCustomSlowCalls()
                    .penaltyLog()
                    .build(),
            )
            android.os.StrictMode.setVmPolicy(
                android.os.StrictMode.VmPolicy.Builder()
                    .detectLeakedClosableObjects()
                    .detectLeakedSqlLiteObjects()
                    .penaltyLog()
                    .build(),
            )
            StartupTrace.mark(StartupLabels.STRICT_MODE_INSTALLED)
        }
    }

    /**
     * One line of device, Android and build info for a bug report. The build is identified by
     * BUILD_RUN_NUMBER/BUILD_BRANCH, since versionCode/versionName stay fixed.
     */
    private fun deviceSummary(): String {
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val branch = BuildConfig.BUILD_BRANCH.ifBlank { "(local build)" }
        return "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} " +
            "(API ${Build.VERSION.SDK_INT}) · Bloo build ${BuildConfig.BUILD_RUN_NUMBER} " +
            "on $branch · $time"
    }
}

/** Haze's native-backdrop switch (experimental API), set once at process start; see the call in [BlooApplication.onCreate]. */
@OptIn(dev.chrisbanes.haze.ExperimentalHazeApi::class)
private fun enablePlatformBackdrop() {
    dev.chrisbanes.haze.HazeFeatureFlags.isPlatformBackdropEnabled = true
}

/** Starts a few jobs on each shared pool so their threads exist before the first swipe needs one. Costs a few ms at launch. */
private fun warmBackgroundThreads() {
    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
        kotlinx.coroutines.coroutineScope { repeat(4) { launch { } } }
    }
    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Default).launch {
        kotlinx.coroutines.coroutineScope { repeat(4) { launch { } } }
    }
}

