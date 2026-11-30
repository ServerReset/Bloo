package com.bloo.bluelink.data

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import com.bloo.bluelink.BuildConfig
import com.bloo.bluelink.ui.tryStart

/**
 * The system-settings side of live charging -- the Live Update settings, developer options and the
 * background-activity exemption -- as extensions of [LiveCharge], kept out of the object so it
 * stays readable.
 */

/** Deep-links to this app's Live Updates permission page; takes the package via `EXTRA_APP_PACKAGE`, not a URI. */
fun LiveCharge.openLiveUpdateSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= 36) {
        val intent = Intent("android.settings.APP_NOTIFICATION_PROMOTION_SETTINGS").apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (context.tryStart(intent)) return
    }
    // Fallback: the app's general notification settings page (works on any OS version).
    val fallback = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.tryStart(fallback)
}

/** Deep-links to the OS Developer options screen. */
fun LiveCharge.openDeveloperOptions(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.tryStart(intent)
}

/** Whether Bloo is exempt from battery optimization, so its background polls run on schedule. */
fun LiveCharge.isBackgroundUnrestricted(context: Context): Boolean {
    val pm = context.getSystemService(android.os.PowerManager::class.java) ?: return true
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

/**
 * Requests the battery-optimization exemption: the sideload build shows the system "Allow" dialog; the
 * Play build (which can't declare that permission) and a refused request open the settings page.
 */
// @SuppressLint("BatteryLife"): lint flags ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS as a Play policy risk. Only the sideload build
// sends it, and AutoLock cannot work from a Doze-suspended process: its whole job is reacting to leaving the car.
@android.annotation.SuppressLint("BatteryLife")
fun LiveCharge.requestBackgroundUnrestricted(context: Context) {
    if (!BuildConfig.PLAY_DISTRIBUTION) {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
            .setData("package:${context.packageName}".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (context.tryStart(intent)) return
    }
    val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.tryStart(fallback)
}
