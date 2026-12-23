package com.bloo.bluelink.wear

import android.content.ComponentName
import android.content.Context
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.NoDataComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import androidx.wear.tiles.TileService
import com.bloo.bluelink.data.staleLabel
import com.bloo.bluelink.data.SnapshotStore
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.rangeLabel
import com.bloo.bluelink.data.chargeLeftLabel
import com.bloo.bluelink.suspendRunCatching

/**
 * The car's charge (or fuel) on any watch face, in every shape a face offers: a ring-with-value, short text, a long line
 * (name, charge, range and lock), or the glyph alone. Every shape carries the bolt glyph, and the ring shows it while the car
 * is charging. Tapping it opens the watch app.
 */
class BlooComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        val s = wearStringsResolved(applicationContext.resources.configuration.locales[0]?.language)
        return when (type) {
            ComplicationType.RANGED_VALUE -> rangedData(80f, "80%", s.factBattery, null, tap())
            ComplicationType.SHORT_TEXT -> shortTextData("80%", s.factBattery, bolt(), tap())
            ComplicationType.LONG_TEXT -> longTextData("Daisy", "80% · 248 mi · ${s.lockedWord}", "Daisy, 80%", bolt(), tap())
            ComplicationType.MONOCHROMATIC_IMAGE -> glyphData(bolt(), s.factBattery, tap())
            else -> null
        }
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val strings = wearStringsResolved(applicationContext.resources.configuration.locales[0]?.language)
        // The unit choice lives with the presets, which the process warms on another thread: read them here so a cold
        // request cannot show miles to a metric wearer before that thread finishes.
        WearPresets.ensureLoaded(applicationContext)
        val snapshot = suspendRunCatching { SnapshotStore(applicationContext).current() }.getOrNull() ?: return NoDataComplicationData()
        val car: VehicleSnapshot = snapshot.selected ?: return NoDataComplicationData()
        // An old reading says so (aloud, and in the long line's title) instead of passing as current.
        val age = car.staleLabel()
        val description = "${car.name}, ${car.localizedBigValue(strings)}" + car.spokenAge(strings)
        // The bolt says "charging": a car that is not (or has no battery) shows its figure without it.
        val icon = if (car.charging == true) bolt() else null
        return when (request.complicationType) {
            // A request is answered in the type it asked for: no level means no data for a ranged one (the system
            // rejects another type), not a text fallback.
            ComplicationType.RANGED_VALUE -> car.percent?.let {
                rangedData(it.coerceIn(0, 100).toFloat(), car.localizedBigValue(strings), description, icon, tap())
            } ?: NoDataComplicationData()
            ComplicationType.SHORT_TEXT -> shortTextData(car.localizedBigValue(strings), description, icon, tap())
            ComplicationType.LONG_TEXT ->
                longTextData(if (age != null) "${car.name} · $age" else car.name, complicationLongLine(car, strings = strings), description, icon, tap())
            ComplicationType.MONOCHROMATIC_IMAGE -> glyphData(bolt(), description, tap())
            else -> NoDataComplicationData()
        }
    }

    private fun tap() = applicationContext.complicationTap(0)

    private fun bolt() = applicationContext.complicationIcon(R.drawable.tile_bolt)
}

/**
 * One complication from the selected car: [text] what to show and say (null when nothing to report), [icon] its glyph,
 * and [tapKey] the face control a tap opens on (null just opens the app; an unlock still asks "are you sure").
 */
abstract class BlooTextComplication(
    private val previewIcon: Int,
    private val requestCode: Int,
    private val tapKey: String?,
) : SuspendingComplicationDataSourceService() {
    /** The preview pair in the watch's language. */
    protected abstract fun previewText(strings: WearStrings): Pair<String, String>

    /** The text and its spoken form for [car], or null for no data. */
    protected abstract fun text(car: VehicleSnapshot, strings: WearStrings): Pair<String, String>?

    /** The glyph for [car]'s state (a closed padlock, an open one). */
    protected abstract fun icon(car: VehicleSnapshot): Int

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        val preview = previewText(wearStringsResolved(applicationContext.resources.configuration.locales[0]?.language))
        return when (type) {
            ComplicationType.SHORT_TEXT -> shortTextData(preview.first, preview.second, glyph(previewIcon), tap())
            ComplicationType.MONOCHROMATIC_IMAGE -> glyphData(glyph(previewIcon), preview.second, tap())
            else -> null
        }
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val strings = wearStringsResolved(applicationContext.resources.configuration.locales[0]?.language)
        // See BlooComplicationService: the range reads the unit choice, which must be loaded before it is read.
        WearPresets.ensureLoaded(applicationContext)
        val glyphOnly = request.complicationType == ComplicationType.MONOCHROMATIC_IMAGE
        if (request.complicationType != ComplicationType.SHORT_TEXT && !glyphOnly) return NoDataComplicationData()
        val car = suspendRunCatching { SnapshotStore(applicationContext).current().selected }.getOrNull() ?: return NoDataComplicationData()
        val reading = text(car, strings)
        // The glyph alone needs only the car's state (a padlock shows with or without a word to go with it).
        if (glyphOnly) return glyphData(glyph(icon(car)), (reading?.second ?: car.name) + car.spokenAge(strings), tap())
        reading ?: return NoDataComplicationData()
        // An old reading says so aloud, so a glance at stale data is not heard as current.
        return shortTextData(reading.first, reading.second + car.spokenAge(strings), glyph(icon(car)), tap())
    }

    private fun tap() = applicationContext.complicationTap(requestCode, tapKey)

    private fun glyph(res: Int) = applicationContext.complicationIcon(res)
}

/** The lock state ("Locked" or "Open") with a closed or open padlock; a tap runs the lock control. */
class BlooLockComplicationService : BlooTextComplication(R.drawable.tile_lock, 1, "lock") {
    override fun previewText(strings: WearStrings): Pair<String, String> = strings.lockedWord to strings.gripPreviewLockDesc
    override fun text(car: VehicleSnapshot, strings: WearStrings) = car.locked?.let { locked ->
        (if (locked) strings.lockedWord else strings.openWord) to (if (locked) strings.carLockedTpl else strings.carUnlockedTpl).replace("%1\$s", car.name)
    }
    override fun icon(car: VehicleSnapshot) = if (car.locked == false) R.drawable.tile_unlock else R.drawable.tile_lock
}

/** The range ("248 mi") with the app's glyph; a tap opens the app. */
class BlooRangeComplicationService : BlooTextComplication(R.drawable.ic_stat_bloo, 2, null) {
    override fun previewText(strings: WearStrings): Pair<String, String> = "248 mi" to strings.rangePreviewDesc
    override fun text(car: VehicleSnapshot, strings: WearStrings) = car.rangeLabel(com.bloo.bluelink.wear.WearPresets.metricDistance)?.let { "$it" to strings.rangeSpokenTpl.replace("%1\$s", car.name).replace("%2\$s", it) }
    override fun icon(car: VehicleSnapshot) = R.drawable.ic_stat_bloo
}

/** The charge ("72%") with the bolt; a tap runs the charge control. */
class BlooChargeComplicationService : BlooTextComplication(R.drawable.tile_bolt, 4, "charge") {
    override fun previewText(strings: WearStrings): Pair<String, String> = "72%" to strings.chargePreviewDesc
    override fun text(car: VehicleSnapshot, strings: WearStrings): Pair<String, String>? = chargeComplication(car, strings)
    override fun icon(car: VehicleSnapshot) = R.drawable.tile_bolt
}

/** The charge complication's reading: the percent, spoken with the car's name. Null when the car has no charge figure. Pure, so it is unit-tested. */
internal fun chargeComplication(car: VehicleSnapshot, strings: WearStrings): Pair<String, String>? =
    car.percent?.let { p -> "$p%" to strings.chargeSpokenTpl.replace("%1\$s", car.name).replace("%2\$s", "$p%") }

/** The climate ("On" or "Off") with the snowflake; a tap runs the climate control. */
class BlooClimateComplicationService : BlooTextComplication(R.drawable.tile_climate, 3, "climate") {
    override fun previewText(strings: WearStrings): Pair<String, String> = strings.offWord to strings.gripPreviewClimateDesc
    override fun text(car: VehicleSnapshot, strings: WearStrings) = car.climateOn?.let { on ->
        (if (on) strings.onWord else strings.offWord) to strings.climateSpokenTpl.replace("%1\$s", car.name).replace("%2\$s", if (on) strings.onWord.lowercase() else strings.offWord.lowercase())
    }
    override fun icon(car: VehicleSnapshot) = R.drawable.tile_climate
}

/**
 * "80% · 248 mi · Locked": what a face with room for a line says about the car, leaving out what it does not know. While the
 * car charges it says how long is left in place of the range.
 */
internal fun complicationLongLine(car: VehicleSnapshot, metric: Boolean = com.bloo.bluelink.wear.WearPresets.metricDistance, strings: WearStrings = WearStringsEn): String =
    listOfNotNull(
        car.localizedBigValue(strings),
        car.chargeLeftLabel()?.let { strings.chargeLeftTpl.replace("%1\$s", it) } ?: car.rangeLabel(metric),
        // With no charge to lead with, the main value already IS the lock state; saying it twice reads as a stutter.
        (when (car.locked) { true -> strings.lockedWord; false -> strings.unlockedWord; null -> null }).takeIf { car.percent != null },
    ).joinToString(" · ")

/** Asks the watch's glanceable surfaces (the Tile and the complication) to redraw from the latest snapshot. */
internal object WearSurfaces {
    fun refresh(context: Context) {
        val app = context.applicationContext
        runCatching { TileService.getUpdater(app).requestUpdate(BlooTileService::class.java) }
        runCatching { TileService.getUpdater(app).requestUpdate(BlooClimateTileService::class.java) }
        listOf(
            BlooComplicationService::class.java, BlooLockComplicationService::class.java,
            BlooRangeComplicationService::class.java, BlooClimateComplicationService::class.java,
        ).forEach { service ->
            runCatching {
                ComplicationDataSourceUpdateRequester.create(app, ComponentName(app, service)).requestUpdateAll()
            }
        }
    }
}
