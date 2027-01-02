package com.bloo.bluelink.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A clamshell and a cover screen give the car's photo less height; every other phone keeps the usual cap. */
class HeroPhotoCapTest {
    @Test fun anOrdinaryPhoneKeepsTheUsualCap() = assertEquals(300f, heroPhotoCap(false, 411f, 915f, 300f))

    @Test fun aClamshellOpenTakesLessHeightThanItsPhotoWouldAtFullWidth() {
        // 412 wide at 16:9 is about 220 tall; the clamshell keeps it nearer 170.
        assertTrue(heroPhotoCap(true, 412f, 1007f, 300f) < 180f)
    }

    @Test fun aCoverScreenKeepsItSmaller() = assertTrue(heroPhotoCap(false, 360f, 374f, 300f) < 120f)

    @Test fun anOpenBookFoldKeepsTheUsualCap() = assertEquals(300f, heroPhotoCap(true, 884f, 1104f, 300f))
}
