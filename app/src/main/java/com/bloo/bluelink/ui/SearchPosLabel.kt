package com.bloo.bluelink.ui

import com.bloo.bluelink.ui.strings.BlooStrings

/**
 * The shared door/window position tokens ("front-left") are canonical data: mapped here, once, so
 * search facts and search pieces read them as words in the active language.
 */
internal fun posLabel(token: String, strings: BlooStrings): String = when (token) {
    "front-left" -> strings.posFrontLeft
    "front-right" -> strings.posFrontRight
    "rear-left" -> strings.posRearLeft
    "rear-right" -> strings.posRearRight
    else -> token
}
