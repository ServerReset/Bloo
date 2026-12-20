package com.bloo.bluelink.widget

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.chargeLeftLabel
import com.bloo.bluelink.data.rangeLabel

/*
 * What the full widget and the strip share: the photo behind them, and the two short-lived marks the buttons leave in the widget's
 * state (an Unlock waiting for its second tap, and a failed command's note).
 */

/**
 * The car's photo as the widget's background, under a theme-matched veil so the text keeps its contrast in light and dark. The photo
 * loads inside the session (not in provideGlance), so changing the car or the option in the settings swaps it at once.
 */
@Composable
internal fun WidgetPhotoLayer(car: VehicleSnapshot?, opts: WidgetOptions) {
    val context = androidx.glance.LocalContext.current
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    val night = WidgetPhoto.isNight(context)
    val photoKey = if (opts.photo && car != null) "${car.vin}:${opts.blur}:$night" else null
    LaunchedEffect(photoKey) {
        photo = if (photoKey != null && car != null) WidgetPhoto.load(context, car.vin, opts.blur, night) else null
    }
    photo?.let { bmp ->
        Image(ImageProvider(bmp), null, modifier = GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(GlanceModifier.fillMaxSize().background(ColorProvider(day = PhotoVeilDay, night = PhotoVeilNight))) {}
    }
}

/** Whether Unlock was tapped once on [vin] and is still waiting for the confirming second tap. */
internal fun Preferences.unlockArmedFor(vin: String, now: Long = System.currentTimeMillis()): Boolean =
    this[WidgetKeys.ARMED]?.split("|")?.takeIf {
        it.size == 2 && it[0] == vin && now - (it[1].toLongOrNull() ?: 0L) < UNLOCK_CONFIRM_MS
    } != null

/** A failed command's note while it is fresh (it takes the car name's place for a few seconds), else null. */
internal fun Preferences.freshNote(now: Long = System.currentTimeMillis()): String? =
    this[WidgetKeys.NOTE]?.split("|")?.takeIf { it.size == 2 && now - (it[1].toLongOrNull() ?: 0L) < NOTE_MS }?.get(0)

/**
 * The controls a widget offers, in order: lock always, then climate, charge (only for a car with a battery) and the lights, as the
 * options choose. One rule for the widget, its size plan and the settings preview.
 */
internal fun widgetActionKeys(climate: Boolean, charge: Boolean, flash: Boolean, hasBattery: Boolean): List<String> = buildList {
    add(com.bloo.bluelink.data.CarAction.TOGGLE_LOCK)
    if (climate) add(com.bloo.bluelink.data.CarAction.TOGGLE_CLIMATE)
    if (charge && hasBattery) add(com.bloo.bluelink.data.CarAction.TOGGLE_CHARGE)
    if (flash) add(com.bloo.bluelink.data.CarAction.FLASH_LIGHTS)
}

/**
 * When the car was last read, as a clock time ("Updated 7:02", "Updated Mon 7:02", "Updated 3 Nov"). The widget redraws only on a
 * change or every half hour, so a relative "just now" would sit there for up to thirty minutes; a clock time is never wrong.
 */
internal fun widgetUpdatedLabel(context: android.content.Context, fetchedAt: Long, strings: com.bloo.bluelink.ui.strings.BlooStrings, now: Long = System.currentTimeMillis()): String? {
    if (fetchedAt <= 0L) return null
    val then = java.util.Calendar.getInstance().apply { timeInMillis = fetchedAt }
    val today = java.util.Calendar.getInstance().apply { timeInMillis = now }
    val time = android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(fetchedAt))
    val sameDay = then.get(java.util.Calendar.YEAR) == today.get(java.util.Calendar.YEAR) &&
        then.get(java.util.Calendar.DAY_OF_YEAR) == today.get(java.util.Calendar.DAY_OF_YEAR)
    val label = when {
        sameDay -> time
        now - fetchedAt < 6L * 86_400_000L -> java.text.SimpleDateFormat("EEE", java.util.Locale.getDefault()).format(java.util.Date(fetchedAt)) + " " + time
        else -> java.text.SimpleDateFormat("d MMM", java.util.Locale.getDefault()).format(java.util.Date(fetchedAt))
    }
    return strings.widgetUpdatedTpl.replace("%1\$s", label)
}


/** The strings for the widgets, provided at the widget root from the stored language preference. */
internal val LocalWidgetStrings = androidx.compose.runtime.staticCompositionLocalOf { com.bloo.bluelink.ui.strings.StringsEn }

/** [com.bloo.bluelink.data.VehicleSnapshot.bigValue] with the lock words in this language. */
internal fun VehicleSnapshot.localizedBigValue(strings: com.bloo.bluelink.ui.strings.BlooStrings): String =
    percent?.let { "$it%" }
        ?: when (locked) {
            true -> strings.locked
            false -> strings.unlocked
            null -> null
        }
        ?: "-"

/** [com.bloo.bluelink.data.VehicleSnapshot.stateLine] in this language (shared text stays canonical). */
internal fun VehicleSnapshot.localizedStateLine(metric: Boolean, strings: com.bloo.bluelink.ui.strings.BlooStrings, withLock: Boolean = true): String? = listOfNotNull(
    if (withLock && percent != null) when (locked) {
        true -> strings.locked
        false -> strings.unlocked
        null -> null
    } else null,
    if (charging == true) strings.charging else null,
    chargeLeftLabel()?.let { strings.chargeLeftTpl.replace("%1\$s", it) },
    rangeLabel(metric),
).joinToString(" · ").ifBlank { null }

/** [localizedStateLine], never blank: the parked word when the car reports nothing. */
internal fun VehicleSnapshot.localizedStateLineOrParked(metric: Boolean, strings: com.bloo.bluelink.ui.strings.BlooStrings, withLock: Boolean = true): String =
    localizedStateLine(metric, strings, withLock) ?: strings.parkedWord
