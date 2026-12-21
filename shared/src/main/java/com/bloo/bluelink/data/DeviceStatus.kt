package com.bloo.bluelink.data

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** What the device itself reports about its resources, read straight from the system. */
data class DeviceState(
    /** The system Battery Saver switch ([PowerManager.isPowerSaveMode]). */
    val batterySaver: Boolean = false,
    /** The phone is running hot enough that Android is throttling ([PowerManager.THERMAL_STATUS_SEVERE] or worse). */
    val thermalThrottled: Boolean = false,
    /** The device is locked (screen lock or lockdown): nobody has proven who they are right now. */
    val deviceLocked: Boolean = false,
    /** The wearer asked for reduced effects (the watch's own switch): everything runs lean, as under Battery Saver. */
    val manualLean: Boolean = false,
    /**
     * The app's own frames cannot keep a 60 Hz deadline on this device (see the phone's AdaptiveFrameRate): only the costliest drawing
     * (ambient motion) is cut, until frames recover -- the glass stays, since the governor steps the refresh rate down instead. Unlike [manualLean], nothing else changes.
     */
    val struggling: Boolean = false,
    /**
     * Mid-range or older hardware (see [DeviceStatus.isLowTier]): the costliest drawing (backdrop blur and refraction, ambient
     * motion) is off from the start, so these phones hold 120 Hz too. Fixed for the life of the process.
     */
    val lowTier: Boolean = false,
)

/** Everything that changes when short on power or heat; nothing else reads Battery Saver or thermal state directly. */
data class PowerPolicy(
    /** The system Battery Saver switch, as the device reports it. */
    val batterySaver: Boolean,
    /** Battery Saver on OR the phone throttling: the app runs lean. Every field below follows this. */
    val lean: Boolean,
    /** Frames are missing their deadline (see [DeviceState.struggling]): ambient motion steps aside, nothing else does. */
    val struggling: Boolean = false,
    /** Mid-range hardware (see [DeviceState.lowTier]): glass drawn flat and ambient motion off, nothing else changes. */
    val lowTier: Boolean = false,
) {
    /** Real backdrop blur on glass surfaces (solid tinted fills when lean or on mid-range hardware; never dropped for a missed frame). */
    val blurBackdrops: Boolean get() = !lean && !lowTier

    /** Pebble cards kept as their own textures while they move (a memory-for-speed trade: lean and mid-range
     *  devices keep the memory and pay the re-draw instead; never dropped for a missed frame, layers help frames). */
    val cardLayers: Boolean get() = !lean && !lowTier

    /** Springs and bounces (short plain fades when lean). */
    val bouncySprings: Boolean get() = !lean

    /** Anything that moves on its own: the aurora drift, the tilt sensor, charge shimmer. */
    val ambientMotion: Boolean get() = !lean && !struggling && !lowTier

    /** Warm the next map tiles before they are needed. */
    val prefetchMapTiles: Boolean get() = !lean

    /** Summarise a car with the on-device AI on its own (still available by tapping). */
    val autoSummarize: Boolean get() = !lean

    /** GPS-grade location fixes (balanced, network-assisted ones when lean). */
    val highAccuracyLocation: Boolean get() = !lean

    /** Multiplies the wait between background polls and refreshes: 1 normally, 3 when lean. */
    val pollIntervalMultiplier: Int get() = if (lean) 3 else 1

    companion object {
        fun of(state: DeviceState) = PowerPolicy(
            batterySaver = state.batterySaver,
            lean = state.batterySaver || state.thermalThrottled || state.manualLean,
            struggling = state.struggling,
            lowTier = state.lowTier,
        )
    }
}

/**
 * The live device state and the [PowerPolicy] derived from it, kept current by one set of system
 * listeners for the whole process. Works in the phone app, its workers and receivers, and the watch.
 */
object DeviceStatus {
    private val _state = MutableStateFlow(DeviceState())
    val state: StateFlow<DeviceState> = _state

    private val _policy = MutableStateFlow(PowerPolicy.of(DeviceState()))
    val policy: StateFlow<PowerPolicy> = _policy

    @Volatile private var started = false

    /** The wearer's manual "reduce effects" switch; it joins the device's own reasons to run lean (see [PowerPolicy.of]). */
    @Volatile private var manualLean = false

    /** Turns the manual reduced-effects mode on or off; the policy follows at once. */
    fun setManualLean(on: Boolean) {
        manualLean = on
        publish(_state.value.copy(manualLean = on))
    }

    /** The frame governor's verdict (see [DeviceState.struggling]); the policy follows at once. */
    @Volatile private var struggling = false

    fun setStruggling(on: Boolean) {
        if (struggling == on) return
        struggling = on
        publish(_state.value.copy(struggling = on))
    }

    /** Starts the listeners (once) and returns the current policy. Safe from any thread or entry point. */
    fun policy(context: Context): PowerPolicy {
        ensureInitialized(context)
        return _policy.value
    }

    fun ensureInitialized(context: Context) {
        if (started) return
        synchronized(this) {
            if (started) return
            val app = context.applicationContext
            publish(read(app))
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) { publish(read(app)) }
            }
            // ContextCompat: past the API 33 cutover a context receiver must declare its exportedness.
            ContextCompat.registerReceiver(
                app, receiver,
                IntentFilter().apply {
                    addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_USER_PRESENT)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                runCatching {
                    app.getSystemService(PowerManager::class.java)
                        ?.addThermalStatusListener(ContextCompat.getMainExecutor(app)) { publish(read(app)) }
                }
            }
            started = true
        }
    }

    private fun publish(s: DeviceState) {
        val changed = s != _state.value
        _state.value = s
        _policy.value = PowerPolicy.of(s)
        // Logged on change, so the log shows why the app went lean.
        if (changed) {
            AppLog.log("power: battery saver=${s.batterySaver} thermalThrottled=${s.thermalThrottled} manual=${s.manualLean} struggling=${s.struggling} lowTier=${s.lowTier} -> lean=${_policy.value.lean}")
        }
    }

    private fun read(context: Context): DeviceState {
        val pm = context.getSystemService(PowerManager::class.java)
        val km = context.getSystemService(KeyguardManager::class.java)
        return DeviceState(
            batterySaver = pm?.isPowerSaveMode == true,
            // CRITICAL or worse, not SEVERE: many devices report SEVERE for an ordinary warm phone.
            thermalThrottled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                (pm?.currentThermalStatus ?: 0) >= PowerManager.THERMAL_STATUS_CRITICAL,
            deviceLocked = km?.isDeviceLocked == true,
            manualLean = manualLean,
            struggling = struggling,
            lowTier = lowTierOverride ?: lowTier(context),
        )
    }

    /** Set from the shell to measure the mid-range path on any phone (null = the hardware decides). */
    @Volatile var lowTierOverride: Boolean? = null

    @Volatile private var lowTierCached: Boolean? = null

    private fun lowTier(context: Context): Boolean = lowTierCached ?: isLowTier(context).also { lowTierCached = it }

    /**
     * Whether this phone is mid-range or older, decided once from the hardware: below Android 12 there is no blur at all; a phone that
     * declares a media performance class of 12 or better (current flagships do) is high tier; otherwise it needs 8 GB of memory and
     * 8 cores. Under 6 GB is always mid-range.
     */
    fun isLowTier(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = context.getSystemService(android.app.ActivityManager::class.java) ?: return false
        val info = android.app.ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val gb = info.totalMem / (1024.0 * 1024 * 1024)
        if (am.isLowRamDevice || gb < 5.5) return true
        if (Build.VERSION.MEDIA_PERFORMANCE_CLASS >= Build.VERSION_CODES.S) return false
        return gb < 7.5 || Runtime.getRuntime().availableProcessors() < 8
    }

    /** Re-reads the device state, after [lowTierOverride] changes. */
    fun refresh(context: Context) { publish(read(context.applicationContext)) }
}
