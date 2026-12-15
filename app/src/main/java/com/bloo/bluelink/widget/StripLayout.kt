package com.bloo.bluelink.widget

/**
 * Everything the slim strip decides from its real size, as one pure plan: how tall the readout may
 * be, how big a round control is, and how many fit beside the readout. No size is special-cased in
 * the widget itself -- the same plan serves the smallest 2x1 strip and a tall one.
 */
internal data class StripPlan(
    /** Room under the value for the state line and the charge bar. */
    val tall: Boolean,
    /** The round control's diameter. */
    val buttonDp: Float,
    /** How many round controls fit beside the readout (1..4). */
    val controlCount: Int,
    /** The big value's text size, before the wearer's text-size multiplier. */
    val valueSp: Float,
    /** Whether the state line fits (tall only). */
    val showState: Boolean,
    /** Whether the charge bar fits (tall, with a battery and the extras on). */
    val showBar: Boolean,
)

/** The least width the name and value keep beside the controls. */
private const val STRIP_READOUT_MIN = 90f
private const val STRIP_PAD = 14f
private const val STRIP_GAP = 8f

/**
 * The strip's plan for a real [widthDp] x [heightDp], in the user's [fontScale]: the control is a
 * circle as tall as the row allows (32..56dp), as many fit as the width spares after the readout,
 * and a strip tall enough gains the state line and the bar under the value.
 */
internal fun planStrip(widthDp: Float, heightDp: Float, fontScale: Float, hasBattery: Boolean = true): StripPlan {
    val fs = fontScale.coerceAtLeast(0.5f)
    // The control follows the height, so a stretched strip gets an easier target, never a sliver.
    val button = (heightDp * 0.42f + 8f).coerceIn(32f, 54f)
    val controlCount = ((widthDp - 2 * STRIP_PAD - STRIP_READOUT_MIN + STRIP_GAP) / (button + STRIP_GAP))
        .toInt().coerceIn(1, 4)
    // The lines under the value (the name above it, the state line and the bar), at this font scale: a strip
    // shorter than this reads as one row and keeps only the value.
    val tall = heightDp >= 80f * fs
    return StripPlan(
        tall = tall,
        buttonDp = button,
        controlCount = controlCount,
        valueSp = when {
            heightDp >= 120f -> 30f
            tall -> 26f
            else -> 22f
        },
        showState = tall,
        showBar = tall && hasBattery,
    )
}
