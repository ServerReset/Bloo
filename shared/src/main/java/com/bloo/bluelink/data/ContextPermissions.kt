package com.bloo.bluelink.data

import android.content.Context

/** The one permission check, for phone, widget and watch. */
@Suppress("ObsoleteSdkInt") // minSdk is a caller-supplied OS level, not a literal
fun Context.hasPermission(permission: String, minSdk: Int = 1): Boolean =
    android.os.Build.VERSION.SDK_INT < minSdk ||
        androidx.core.content.ContextCompat.checkSelfPermission(this, permission) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED

/** The location-permission check, accepting either accuracy: Android 12+ can grant COARSE without FINE, which is enough here. */
fun Context.hasLocationPermission(): Boolean =
    hasPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ||
        hasPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)
