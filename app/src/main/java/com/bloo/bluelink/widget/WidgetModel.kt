package com.bloo.bluelink.widget

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.bloo.bluelink.data.BlooColors
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.chargeLeftLabel
import com.bloo.bluelink.data.formatDistance
import com.bloo.bluelink.data.isStale
import com.bloo.bluelink.data.rangeLabel
import com.bloo.bluelink.ui.strings.BlooStrings
import com.bloo.bluelink.ui.strings.StringsEn

/*
 * What a widget shows, worked out once: the stored cars and one widget's options go in, an immutable [WidgetModel] comes out.
 * The widget, the strip, the settings preview and the settings screen draw from it, so they cannot disagree about which car,
 * which words or which buttons. Only what depends on the real size (the plan) is left to the drawing.
 */

/**
 * The widget's per-instance options, chosen on the configuration screen and stored in the widget's own Glance state. Everything
 * defaults to on/shown, so a widget placed without configuring still does the useful thing.
 */
internal data class WidgetOptions(
    /** The car this widget was set to, or null to follow the app's selected one. */
    val vin: String? = null,
    val climate: Boolean = true,
    val charge: Boolean = true,
    val flash: Boolean = true,
    /** The full widget's readouts in the order they show; a module not listed is off. */
    val modules: List<WidgetModule> = WidgetModule.DEFAULT,
    val compact: Boolean = false,
    val photo: Boolean = true,
    val blur: Int = WidgetPhoto.BLUR_MEDIUM,
    val extras: Boolean = true,
    val corner: WidgetCorner = WidgetCorner.MEDIUM,
    val textSize: WidgetTextSize = WidgetTextSize.NORMAL,
    val levelTint: Boolean = false,
    val stripShape: StripShape = StripShape.PILL,
    /** The strip's buttons, most important first: a narrower strip keeps the front of this list. */
    val stripControls: List<StripControl> = StripControl.entries,
) {
    /** Stores every choice, the reverse of [of]. */
    fun writeTo(prefs: MutablePreferences) {
        prefs.remove(WidgetKeys.VIN)
        vin?.let { prefs[WidgetKeys.VIN] = it }
        prefs[WidgetKeys.SHOW_CLIMATE] = climate
        prefs[WidgetKeys.SHOW_CHARGE] = charge
        prefs[WidgetKeys.SHOW_FLASH] = flash
        prefs[WidgetKeys.MODULES] = WidgetModule.encode(modules)
        prefs[WidgetKeys.COMPACT] = compact
        prefs[WidgetKeys.SHOW_PHOTO] = photo
        prefs[WidgetKeys.PHOTO_BLUR] = blur
        prefs[WidgetKeys.SHOW_EXTRAS] = extras
        prefs[WidgetKeys.CORNER] = corner.ordinal
        prefs[WidgetKeys.TEXT_SIZE] = textSize.ordinal
        prefs[WidgetKeys.LEVEL_TINT] = levelTint
        prefs[WidgetKeys.STRIP_SHAPE] = stripShape.ordinal
        prefs[WidgetKeys.STRIP_CONTROLS] = StripControl.encode(stripControls)
    }

    companion object {
        fun of(prefs: Preferences): WidgetOptions {
            val climate = prefs[WidgetKeys.SHOW_CLIMATE] ?: true
            val charge = prefs[WidgetKeys.SHOW_CHARGE] ?: true
            val flash = prefs[WidgetKeys.SHOW_FLASH] ?: true
            return WidgetOptions(
                vin = prefs[WidgetKeys.VIN],
                climate = climate,
                charge = charge,
                flash = flash,
                modules = WidgetModule.parse(prefs[WidgetKeys.MODULES])
                    ?: WidgetModule.migrated(prefs[WidgetKeys.SHOW_REFRESH] ?: true),
                compact = prefs[WidgetKeys.COMPACT] ?: false,
                photo = prefs[WidgetKeys.SHOW_PHOTO] ?: true,
                blur = prefs[WidgetKeys.PHOTO_BLUR] ?: WidgetPhoto.BLUR_MEDIUM,
                extras = prefs[WidgetKeys.SHOW_EXTRAS] ?: true,
                corner = WidgetCorner.entries.getOrElse(prefs[WidgetKeys.CORNER] ?: WidgetCorner.MEDIUM.ordinal) { WidgetCorner.MEDIUM },
                textSize = WidgetTextSize.entries.getOrElse(prefs[WidgetKeys.TEXT_SIZE] ?: WidgetTextSize.NORMAL.ordinal) { WidgetTextSize.NORMAL },
                levelTint = prefs[WidgetKeys.LEVEL_TINT] ?: false,
                stripShape = StripShape.entries.getOrElse(prefs[WidgetKeys.STRIP_SHAPE] ?: 0) { StripShape.PILL },
                // The chosen controls, or (a strip made before this choice existed) the ones its old switches left on.
                stripControls = StripControl.parse(prefs[WidgetKeys.STRIP_CONTROLS]) ?: buildList {
                    add(StripControl.LOCK)
                    if (climate) add(StripControl.CLIMATE)
                    if (charge) add(StripControl.CHARGE)
                    if (flash) add(StripControl.FLASH)
                },
            )
        }
    }
}

/** The car a widget shows: its own, else the app's selected one (same car as the app and tile), else the first. */
internal fun widgetCar(cars: List<VehicleSnapshot>, vin: String?, selectedVin: String?): VehicleSnapshot? =
    cars.firstOrNull { it.vin == vin } ?: cars.firstOrNull { it.vin == selectedVin } ?: cars.firstOrNull()

/** One button: which command, what the car is doing now, and where a tap of it stands. */
internal data class WidgetControl(
    val action: String,
    /** Climate or charging is running, so the button is lit. */
    val active: Boolean = false,
    /** The lock button's state: whether a tap unlocks. */
    val locked: Boolean = false,
    /** Its command is in flight. */
    val busy: Boolean = false,
    /** An Unlock waiting for its confirming second tap. */
    val armed: Boolean = false,
    /** This tap unlocks or starts while the app lock is on. */
    val needsAuth: Boolean = false,
) {
    /** Drawn filled: it is running, or waiting for its confirming tap. */
    val lit: Boolean get() = active || armed
}

internal data class WidgetChip(val text: String, val on: Boolean)

internal sealed interface WidgetModel {
    /** Restarted and not signed in yet: no car data may be shown. */
    data object Sealed : WidgetModel

    data object NoCar : WidgetModel

    data class Car(
        val vin: String,
        val name: String,
        val hasBattery: Boolean,
        /** Null when the car has not said: no bar is drawn and nothing is made up. */
        val percent: Int?,
        /** The level's colour (ARGB) when the option tints by level and the level is known. */
        val levelArgb: Int?,
        /** The big value: the charge, else the lock word, else a dash. */
        val value: String,
        /** Lock, charging, time left and range; the parked word when none is reported. */
        val stateLine: String,
        /** The same without the lock, for layouts that already show it. */
        val stateLineNoLock: String,
        val detailLine: String?,
        val chips: List<WidgetChip>,
        /** "Updated 7:02", or null for a car never read. */
        val updated: String?,
        val stale: Boolean,
        /** A failed command's note while it is fresh. */
        val note: String?,
        val refreshBusy: Boolean,
        /** The full widget's buttons in order. */
        val controls: List<WidgetControl>,
        /** The strip's buttons in order; never empty. */
        val stripControls: List<WidgetControl>,
    ) : WidgetModel
}

/**
 * The model of one widget: [data] is what is stored, [options] what this widget was set to, [prefs] its short-lived marks
 * (a command in flight, an armed Unlock, a failure note). Pure: the clock and the time format are passed in.
 */
internal fun widgetModel(
    data: WidgetCars,
    options: WidgetOptions,
    prefs: Preferences = emptyPreferences(),
    strings: BlooStrings = StringsEn,
    now: Long = System.currentTimeMillis(),
    updatedLabel: (Long) -> String? = { null },
): WidgetModel {
    if (data.sealed) return WidgetModel.Sealed
    val car = widgetCar(data.cars, options.vin, data.selectedVin) ?: return WidgetModel.NoCar
    val pending = prefs.pendingFor(car.vin, now)
    val armed = prefs.unlockArmedFor(car.vin, now)
    fun busy(action: String) = pending == action
    fun control(action: String) = WidgetControl(
        action = action,
        active = when (action) {
            CarAction.TOGGLE_CLIMATE -> car.climateOn == true
            CarAction.TOGGLE_CHARGE -> car.charging == true
            else -> false
        },
        locked = action == CarAction.TOGGLE_LOCK && car.locked == true,
        busy = busy(action),
        // Armed is the pending UNLOCK: only the lock button is waiting on it.
        armed = armed && action == CarAction.TOGGLE_LOCK,
        needsAuth = data.appLock && isSensitive(widgetCommandFor(car, action)),
    )
    // The big value is the charge figure when it is shown and known, else the lock word.
    val chargeFigure = WidgetModule.CHARGE in options.modules && car.percent != null
    return WidgetModel.Car(
        vin = car.vin,
        name = car.name,
        hasBattery = car.hasBattery,
        percent = car.percent,
        levelArgb = if (options.levelTint && car.percent != null) BlooColors.levelColor(car.percent, car.charging == true, 0xFF888888.toInt()) else null,
        value = car.localizedBigValue(strings, chargeFigure),
        stateLine = car.localizedStateLine(data.metric, strings, options.modules, chargeFigure) ?: strings.parkedWord,
        stateLineNoLock = car.localizedStateLine(data.metric, strings, options.modules, chargeFigure, withLock = false) ?: strings.parkedWord,
        detailLine = car.detailLine(data.metric, strings, chargeLimit = WidgetModule.CHARGE_LIMIT in options.modules),
        chips = buildList {
            if (WidgetModule.CLIMATE in options.modules) car.climateOn?.let { add(WidgetChip(if (it) strings.climateOnWord else strings.climateOffWord, it)) }
            if (WidgetModule.CHARGE in options.modules && car.hasBattery) car.charging?.let { add(WidgetChip(if (it) strings.charging else strings.notChargingWord, it)) }
            if (WidgetModule.CHARGE_LIMIT in options.modules) car.chargeLimitPct?.let { add(WidgetChip(strings.widgetChargeLimitTpl.replace("%1\$s", "$it"), false)) }
        },
        updated = updatedLabel(car.fetchedAt),
        stale = car.isStale(now),
        note = prefs.freshNote(now),
        refreshBusy = busy(CarAction.REFRESH),
        controls = widgetActionKeys(options.climate, options.charge, options.flash, car.hasBattery).map(::control),
        stripControls = options.stripControls
            .filter { it != StripControl.CHARGE || car.hasBattery }
            // A strip whose only chosen button is one this car cannot do still has the lock.
            .ifEmpty { listOf(StripControl.LOCK) }
            .map { control(it.action) },
    )
}

/** The big value with the lock words in this language. */
private fun VehicleSnapshot.localizedBigValue(strings: BlooStrings, chargeFigure: Boolean): String =
    (if (chargeFigure) percent?.let { "$it%" } else null)
        ?: when (locked) {
            true -> strings.locked
            false -> strings.unlocked
            null -> "-"
        }

/** [com.bloo.bluelink.data.VehicleSnapshot.stateLine] in this language (shared text stays canonical). */
private fun VehicleSnapshot.localizedStateLine(
    metric: Boolean,
    strings: BlooStrings,
    modules: List<WidgetModule>,
    chargeFigure: Boolean,
    withLock: Boolean = true,
): String? = modules.flatMap { module ->
    when (module) {
        // The lock is in the line only while the charge figure is the big value; otherwise the lock word already is that value.
        WidgetModule.LOCK -> listOfNotNull(
            if (withLock && chargeFigure) when (locked) {
                true -> strings.locked
                false -> strings.unlocked
                null -> null
            } else null,
        )
        WidgetModule.CHARGE -> listOfNotNull(
            if (charging == true) strings.charging else null,
            chargeLeftLabel()?.let { strings.chargeLeftTpl.replace("%1\$s", it) },
        )
        WidgetModule.RANGE -> listOfNotNull(rangeLabel(metric))
        WidgetModule.CLIMATE, WidgetModule.CHARGE_LIMIT, WidgetModule.REFRESH -> emptyList()
    }
}.joinToString(" · ").ifBlank { null }

/** The detail line the roomiest layouts show: charge limit, odometer, service - whichever exist. */
internal fun VehicleSnapshot.detailLine(metric: Boolean = false, strings: BlooStrings = StringsEn, chargeLimit: Boolean = true): String? = listOfNotNull(
    chargeLimitPct?.takeIf { chargeLimit }?.let { strings.widgetDetailLimitTpl.replace("%1\$s", it.toString()) },
    odometer?.takeIf { it.isNotBlank() }?.let { strings.widgetDetailOdoTpl.replace("%1\$s", it) },
    this.lastServiceMiles?.let { strings.widgetDetailServiceTpl.replace("%1\$s", formatDistance(it, metric)) },
).joinToString("   ·   ").ifBlank { null }
