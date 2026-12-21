package com.bloo.bluelink.data

/** Semantic colours as ARGB Ints, usable outside Compose (e.g. notifications). */
object BlooColors {
    // Long literals narrowed with .toInt(): Int literals can't exceed 0x7FFFFFFF.
    const val chargeGreen     = 0xFF2EBD59.toInt() // battery/charge indicator, "good" state
    const val chargeGreenDark = 0xFF1B8A41.toInt() // darker variant for dark backgrounds/contrast
    const val chargeBlue      = 0xFF0A84FF.toInt()
    const val chargeBlueDark  = 0xFF0A5FBF.toInt() // darker variant for dark backgrounds/contrast
    const val heat            = 0xFFE5484D.toInt() // heating indicator / hot temp warning
    const val cool            = chargeBlue // cooling indicator / cold temp: the charging blue, not a second blue
    const val tempMid         = chargeGreen // mid-range temperature reads as the "good" green
    const val tempHot         = heat // high temperature is the heat red, not a fourth red
    const val warn            = 0xFFF5A623.toInt() // generic warning/caution color
    const val brandAccent     = 0xFFADC6FF.toInt() // Bloo brand accent: the phone palette's dark primary (BlooPalette.Dark); notification tint

    // ---- Every other fixed colour the apps draw, named here so the look is set in one place --------------------------------

    /** Confirm and deny buttons (ButtonEmphasis): the fill and the label on it, in the dark and the light theme. */
    const val confirmDark     = 0xFF7BD389.toInt()
    const val onConfirmDark   = 0xFF06290E.toInt()
    const val confirmLight    = chargeGreenDark // the light-theme confirm fill is the dark charge green
    const val denyDark        = 0xFFFF8A80.toInt()
    const val onDenyDark      = 0xFF4A0507.toInt()
    const val denyLight       = 0xFFC62828.toInt()
    const val onActionLight   = 0xFFFFFFFF.toInt()

    /** Text on the hero card, which is always the opposite tone of the theme. */
    const val heroDarkText    = 0xFF1A1B20.toInt()
    const val heroLightText   = 0xFFF7F7FA.toInt()

    /** A map tile still loading. */
    const val mapPlaceholderLight = 0xFFF2EFE9.toInt()
    const val mapPlaceholderDark  = 0xFF26292E.toInt()

    /** Behind the 3D surround view. */
    const val surroundBackdrop = 0xFF0A0B0D.toInt()

    /** The AI card's text, in the dark and the light theme. */
    const val aiInkDark       = 0xFFF4EFFF.toInt()
    const val aiInkLight      = 0xFF1E1A2E.toInt()

    /** The veil over a car photo on the widget, by day and by night. */
    const val widgetVeilDay   = 0xB3FFFFFF.toInt()
    const val widgetVeilNight = 0x99000000.toInt()

    /**
     * The soft band baked into the widget's photo under its text: clear down to [widgetBandStart] of the height, then rising to
     * [widgetBandAlpha] of the veil's colour at the bottom. The widget picker's preview draws the same band.
     */
    const val widgetBandStart = 0.35f
    const val widgetBandAlpha = 0.35f

    /** Weather icons (a clear day uses [warn]). */
    const val weatherClearNight = 0xFFB0BEC5.toInt()
    const val weatherCloud      = weatherClearNight // one grey-blue for clear night and cloud
    const val weatherRain       = 0xFF4FC3F7.toInt()
    const val weatherSnow       = weatherRain // one light blue for rain and snow; the glyph differs
    const val weatherStorm      = 0xFF9575CD.toInt()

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
