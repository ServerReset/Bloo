package com.bloo.bluelink.wear

import com.bloo.bluelink.data.VehicleSnapshot

/**
 * The watch Tile's action protocol. A Tile click can only be an Action, so a button launches the app with one of
 * these keys (the control's own key from [WearFaceControls], so tile and face cannot disagree) and the app runs it
 * as a face tap. [forCar] is pure and outside [BlooTileService] so it can be unit-tested.
 */
object WearTileActions {
    /**
     * The tile's buttons: the wearer's face controls ([slots], in order), each only if this car can do it, so the
     * tile never carries a button that would fail.
     */
    fun forCar(car: VehicleSnapshot, slots: List<String> = WearFaceControls.defaults): List<WearTileAction> =
        slots.mapNotNull { key -> actionFor(key, car) }

    /**
     * The four quarters in the face's positions: the chosen control, or null where none or unsupported. Positions are
     * kept, unlike [forCar], so the tile matches the face.
     */
    fun forSlots(car: VehicleSnapshot, slots: List<String>): List<WearTileAction?> =
        (0 until 4).map { i -> slots.getOrNull(i)?.let { actionFor(it, car) } }

    /** The button for control [key] on [car], or null when there is no such control or this car cannot do it. */
    private fun actionFor(key: String, car: VehicleSnapshot): WearTileAction? {
        val control = WearFaceControls.byKey(key)?.takeIf { it.available(car) } ?: return null
        return WearTileAction(
            label = tileLabel(control.label(car)),
            key = control.key,
            // The fill tracks the CAR's state, the label the tap's verb; otherwise a lit "Unlock" would read as "already unlocked".
            active = control.active(car) || (control.key == "lock" && car.locked == true),
            glyph = tileGlyph(control.key, car),
        )
    }

    /**
     * The tile drawable a control wears (the face's glyph). A name, not a resource id, so this stays testable.
     */
    internal fun tileGlyph(key: String, car: VehicleSnapshot): String = when (key) {
        "lock" -> if (car.locked == true) "unlock" else "lock"
        "lock_only" -> "lock"
        "unlock_only" -> "unlock"
        "climate", "climate_on", "climate_smart" -> "climate"
        "charge", "charge_on" -> "bolt"
        "flash" -> "flash"
        "horn" -> "horn"
        "refresh" -> "refresh"
        else -> if (key.startsWith(WearFaceControls.PRESET_PREFIX)) "climate" else "close"
    }

    /** A tile button is narrow: a long label ("Climate off", "Stop charge") keeps its first word. */
    internal fun tileLabel(label: String) = if (label.length > 8) label.substringBefore(' ') else label
}

/** One action on the watch's Tile: what it says, which command the app runs, and whether it is on. */
data class WearTileAction(val label: String, val key: String, val active: Boolean, val glyph: String = "")
