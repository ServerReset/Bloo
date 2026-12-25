package com.bloo.bluelink.wear

import com.bloo.bluelink.wear.BuildConfig

import android.annotation.SuppressLint

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.bloo.bluelink.data.DeviceStatus
import com.bloo.bluelink.data.afterFirstFrame
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * The watch's only Activity, hosting [WearApp]. It also receives the Tile's actions (extras on launch) and runs them
 * through the same command layer as a face tap, so the watch has exactly one place a command is authorised.
 */
class WearMainActivity : ComponentActivity() {
    /**
     * An action the Tile asked for. The sequence makes two identical requests distinct, so tapping "Charge" twice runs twice.
     */
    data class TileRequest(val seq: Int, val key: String, val slot: Int = -1)

    private var seq = 0
    private var tileRequest by mutableStateOf<TileRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WearLog.attach(this)
        // The watch's own power state (Battery Saver, thermal): see PowerPolicy.
        DeviceStatus.ensureInitialized(this)
        // The wearer's own reduce-effects switch joins Battery Saver in the policy before anything draws.
        DeviceStatus.setManualLean(WearLook.reduceEffects(this))
        WearPresets.ensureLoaded(this)
        val repo = WearSnapshotRepository(this)
        // The watch's own device lock holds it until the first unlock after a restart, so its work starts here.
        startWork()
        // Only on a fresh start: a recreated activity is handed the SAME intent and would run the action again.
        if (savedInstanceState == null) readTileRequest(intent)
        // Debug builds only: `adb shell am start ... --ei bloo_debug_page N` opens the car page on
        // section N (0 is the face), so each page can be photographed on an emulator.
        if (BuildConfig.DEBUG) WearPageMemory.page = intent?.getIntExtra("bloo_debug_page", 0) ?: 0
        setContent {
            // The watch follows its Configuration locale (a per-app pick applies) unless the wearer picked a language on the wrist.
            val languageTag by WearLanguage.language.collectAsStateWithLifecycle()
            androidx.compose.runtime.CompositionLocalProvider(
                LocalWearStrings provides wearStringsFor(languageTag.takeIf { it.isNotEmpty() } ?: androidx.compose.ui.platform.LocalConfiguration.current.locales[0]?.language),
            ) {
            WearTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    // The plain background behind every screen.
                    WearBackdrop(Modifier.fillMaxSize()) {
                        WearApp(
                            repo = repo,
                            tileRequest = tileRequest,
                            onTileRequestHandled = {
                                tileRequest = null
                                // Done with it: it must not come back with the intent.
                                intent?.removeExtra(EXTRA_ACTION)
                                intent?.removeExtra(EXTRA_SLOT)
                            },
                            // Debug builds only: `adb shell am start ... --ez bloo_demo_car true`.
                            demoCar = intent?.getBooleanExtra(EXTRA_DEMO_CAR, false) == true,
                        )
                    }
                }
            }
            }
        }
    }

    /** The app is single-task, so a second Tile tap arrives here rather than starting a second copy. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readTileRequest(intent)
    }

    private fun readTileRequest(intent: Intent?) {
        val key = intent?.getStringExtra(EXTRA_ACTION)?.takeIf { WearLaunchKey.isOn(this, intent) } ?: return
        tileRequest = TileRequest(++seq, key, intent.getIntExtra(EXTRA_SLOT, -1))
    }

    @SuppressLint("InlinedApi") // The API-33 constant is only used after canPost's own guard.
    private fun startWork() {
        // Notifications need a one-time grant on Android 13+.
        if (!WearNotifier.canPost(this)) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 0)
        // After the first frame: none of these changes what the first screen shows, and each is a Play services or system call
        // that a watch's slow CPU pays for before drawing anything.
        afterFirstFrame {
            // Listen for the phone's pushes; the watch never hits the network for car data (see WearDataLayerSync).
            WearDataLayerSync.start(this)
            WearNotifier.stopPhoneBridging(this)
            // The watch's own AutoLock (beta): re-arm its one-shot trigger sensor for this run.
            WearAutoLock.arm(this)
        }
        // The watch checks for its OWN updates over its own internet, independent of the phone.
        // Lean: not unasked; the watch has its own power budget.
        if (DeviceStatus.policy(this).pollIntervalMultiplier == 1) lifecycleScope.launch { WearUpdateChecker.check() }
        // A watch the phone has signed in fetches its own car status.
        lifecycleScope.launch { WearCredentialSync.refresh(this@WearMainActivity) }
    }

    companion object {
        /** The extra a Tile button sets; read by [readTileRequest]. */
        const val EXTRA_ACTION = "bloo_action"

        /** Which quarter of the face a tile button was (0 to 3), so two quarters holding the same control stay distinct. */
        const val EXTRA_SLOT = "bloo_slot"

        /** Debug builds only: show a dummy car on the car pages. */
        const val EXTRA_DEMO_CAR = "bloo_demo_car"
    }
}
