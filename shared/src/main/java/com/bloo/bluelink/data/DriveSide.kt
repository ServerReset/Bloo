package com.bloo.bluelink.data

import java.util.Locale

/** Which side of the car the driver sits on. */
enum class DriveSide {
    LEFT,
    RIGHT,
    ;

    /** The letter Hyundai's CCS2 climate payload uses for `drvSeatLoc`. */
    val ccs2Code: String get() = if (this == RIGHT) "R" else "L"
}

/** The right-hand-drive countries in and around Hyundai's Europe region, by ISO 3166-1 alpha-2 code. */
private val RIGHT_HAND_DRIVE_COUNTRIES = setOf("GB", "IE", "MT", "CY")

/** The drive side for an ISO country code, defaulting to [DriveSide.LEFT] (the region's majority). */
fun driveSideFor(countryCode: String?): DriveSide =
    if (countryCode?.uppercase(Locale.US) in RIGHT_HAND_DRIVE_COUNTRIES) {
        DriveSide.RIGHT
    } else {
        DriveSide.LEFT
    }

/** The drive side inferred from the phone's region: a heuristic (a UK owner on US English gets LEFT). */
fun deviceDriveSide(): DriveSide = driveSideFor(Locale.getDefault().country)

