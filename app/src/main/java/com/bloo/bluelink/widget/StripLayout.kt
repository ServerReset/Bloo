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

/** The strip's plan resolved against the car (null: none to show) and options, drawn by the strip and by its settings preview. */
internal data class StripLayout(
    val plan: StripPlan,
    /** The line over the value: the car's name, or a failed command's note ([titleIsNote]) in its place for a few seconds. */
    val title: String?,
    val titleIsNote: Boolean,
    val titleSp: Float,
    val valueSp: Float,
    val stateSp: Float,
    val state: String?,
    val barPercent: Int?,
    /** The controls the settings chose, as many as the width holds beside the readout. */
    val controls: List<WidgetControl>,
)

internal fun layoutStrip(car: WidgetModel.Car?, opts: WidgetOptions, widthDp: Float, heightDp: Float, systemFontScale: Float): StripLayout {
    val us = opts.textSize.scale
    val plan = planStrip(widthDp, heightDp, systemFontScale * us, hasBattery = car?.hasBattery == true)
    return StripLayout(
        plan = plan,
        title = car?.let { it.note ?: it.name },
        titleIsNote = car?.note != null,
        titleSp = 12 * us,
        valueSp = plan.valueSp * us,
        stateSp = com.bloo.uicommon.BlooWidgetText.Updated * us,
        state = car?.stateLine.takeIf { plan.showState },
        barPercent = car?.percent.takeIf { plan.showBar && opts.extras },
        controls = car?.stripControls.orEmpty().take(plan.controlCount),
    )
}
