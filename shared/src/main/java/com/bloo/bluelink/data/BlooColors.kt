package com.bloo.bluelink.data

/** Semantic colours as ARGB Ints, usable outside Compose (e.g. notifications). */
object BlooColors {
    // Long literals narrowed with .toInt(): Int literals can't exceed 0x7FFFFFFF.
    const val chargeGreen     = 0xFF2EBD59.toInt() // battery/charge indicator, "good" state
    const val chargeGreenDark = 0xFF1B8A41.toInt() // darker variant for dark backgrounds/contrast
    const val chargeBlue      = 0xFF0A84FF.toInt()
    const val chargeBlueDark  = 0xFF0A5FBF.toInt() // darker variant for dark backgrounds/contrast
    const val heat            = 0xFFE5484D.toInt() // heating indicator / hot temp warning
    const val cool            = 0xFF2E78FF.toInt() // cooling indicator / cold temp
    const val tempMid         = 0xFF66BB6A.toInt() // mid-range cabin/outside temperature
    const val tempHot         = 0xFFFF5722.toInt() // high temperature alert color
    const val warn            = 0xFFF5A623.toInt() // generic warning/caution color
    const val brandAccent     = 0xFF7B83EB.toInt() // Bloo brand accent: notification tint

    /** Levels below which a charge or fuel reading warns (amber) and then alarms (red). */
    const val LOW_LEVEL = 15
    const val WARN_LEVEL = 30

    /** A charge/fuel level's ARGB: red low, amber near, green otherwise, blue while charging, [fallback] with no level. */
    fun levelColor(percent: Int?, charging: Boolean, fallback: Int): Int = when {
        percent == null -> fallback
        charging -> chargeBlue
        percent < LOW_LEVEL -> heat
        percent < WARN_LEVEL -> warn
        else -> chargeGreen
    }
}
