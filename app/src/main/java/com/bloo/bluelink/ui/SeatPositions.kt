package com.bloo.bluelink.ui

import com.bloo.bluelink.data.SeatConfig

/**
 * The four seat positions, each pairing its persisted heat/cool flag keys with the matching
 * [SeatConfig] fields, so the seat matrix lives in one place.
 */
internal data class SeatPosition(
    val label: String,
    val heatKey: String,
    val coolKey: String,
    val heat: (SeatConfig) -> Boolean,
    val cool: (SeatConfig) -> Boolean,
)

internal val SeatPositions = listOf(
    SeatPosition("Driver", "dh", "dc", { it.driverHeat }, { it.driverCool }),
    SeatPosition("Front passenger", "ph", "pc", { it.passHeat }, { it.passCool }),
    SeatPosition("Rear left", "rlh", "rlc", { it.rearLeftHeat }, { it.rearLeftCool }),
    SeatPosition("Rear right", "rrh", "rrc", { it.rearRightHeat }, { it.rearRightCool }),
)

/** A seat position's name in the active language, by its heat flag key (the data labels stay canonical English). */
internal fun seatPositionLabel(pos: SeatPosition, strings: com.bloo.bluelink.ui.strings.BlooStrings): String = when (pos.heatKey) {
    "dh" -> strings.seatDriver
    "ph" -> strings.frontPassenger
    "rlh" -> strings.rearLeft
    else -> strings.rearRight
}
