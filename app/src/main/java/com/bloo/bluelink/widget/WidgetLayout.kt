package com.bloo.bluelink.widget

/** How the widget's body is arranged, picked from its real proportions. */
internal enum class WidgetArrangement {
    /** Readout on top, the control row along the bottom (most sizes). */
    STACK,
    /** Wide and short: the readout on the left, a grid of round controls on the right. */
    SIDE,
    /** Too small for a control row or grid: the value and the lock share one row. */
    MINIMAL,
}

/**
 * Everything the widget body decides from its real size, as one pure plan: how it is arranged, what it shows
 * and how big. The text is budgeted against the actual height (in the user's font scale) so nothing is ever
 * cut off, the big value then takes the height left, and a tall widget that still has room gains a charge bar
 * and status chips instead of an empty band. Lines drop by importance (details, then the "updated" line, then
 * the status line) before the value would get too small.
 */
internal data class WidgetPlan(
    val arrangement: WidgetArrangement,
    val valueSp: Float,
    val nameSp: Float,
    val statusSp: Float,
    val detailSp: Float,
    val showUpdated: Boolean,
    val showStatus: Boolean,
    val showDetails: Boolean,
    /** A charge bar under the readout (tall widgets with room to spare). */
    val showBar: Boolean,
    /** A row of status chips (climate, charging) under the bar (taller still). */
    val showChips: Boolean,
    /** Height of a control (STACK row) or the diameter of a round control (SIDE grid, MINIMAL lock). */
    val buttonHeightDp: Float,
    val maxActions: Int,
    /** SIDE only: how many columns the control grid has. */
    val gridColumns: Int = 0,
    /** Whether the header carries the 32dp refresh button (it is taller than its text). */
    val refresh: Boolean = true,
    /** STACK: height left over after everything the plan placed, split into fixed gaps (weights proved unreliable). */
    val spareDp: Float = 0f,
    /** STACK: how many status chips fit across the width without clipping. */
    val maxChips: Int = 3,
    /** A narrow widget's status leaves out the lock state, which the always-present Lock button shows. */
    val statusWithoutLock: Boolean = false,
) {
    val minimal: Boolean get() = arrangement == WidgetArrangement.MINIMAL

    /** Rows of controls in a STACK: one along the width, or the two-column grid's rows. */
    fun stackRows(): Int = if (gridColumns > 0) (maxActions + gridColumns - 1) / gridColumns else 1
}

internal const val WIDGET_UPDATED_SP = 11f
/** Height the STACK plan keeps clear above its controls, for text the launcher draws taller than it counts. */
internal const val WIDGET_SLACK_DP = 24f
internal const val WIDGET_BAR_DP = 8f
internal const val WIDGET_CHIP_DP = 30f
/** Line heights the plan counts with, as multiples of the text size; the preview draws its text with the same, so it fits alike. */
internal const val LINE = 1.3f
internal const val VALUE_LINE = 1.15f
/** Average glyph width of the bold value, as a share of its size. */
private const val VALUE_GLYPH = 0.9f
private const val MIN_VALUE_SP = 24f
/** The smallest the value gets beside the lock in a 2x2 widget: smaller still, it would no longer fit whole. */
private const val MIN_MINIMAL_VALUE_SP = 14f
private const val GAP = 8f
/** The tallest a grid control grows when a tall widget has room to spare. */
private const val MAX_BUTTON_DP = 220f
/** The narrowest inner width whose header has room for the refresh button beside the car's name. */
private const val HEADER_REFRESH_MIN_DP = 120f

/** The header's refresh button, which makes the header at least this tall. */
private const val REFRESH_DP = 40f
/** The least width the readout beside a SIDE control grid keeps. */
private const val MIN_INFO_W = 90f
/** The width the readout beside a SIDE control grid keeps when it can: room for the name and the refresh button. */
private const val COMFORT_INFO_W = 150f
/** The glyph width of the detail line, as a share of its size: what decides how many of its parts fit. */
private const val DETAIL_GLYPH = 0.55f
/** What a launcher takes off the span it reports (its own padding and corner rounding), per axis. */
private const val LAUNCHER_INSET = 8f

internal fun widgetPad(compact: Boolean) = if (compact) 10f else 16f

internal fun planWidget(
    widthDp: Float,
    heightDp: Float,
    fontScale: Float,
    compact: Boolean,
    /** Characters in the big value ("92%", "Unlocked"), so it never runs wider than the widget. */
    valueChars: Int,
    /** How many controls the options allow. */
    actionCount: Int,
    /** Whether the header has the refresh button (on by default). */
    refreshButton: Boolean = true,
): WidgetPlan {
    val pad = widgetPad(compact)
    // A launcher draws the widget inside its own inset and rounds the corners, so the span it reports is a
    // little bigger than what is visible: budget against less, so nothing is ever clipped at an edge.
    val innerW = (widthDp - 2 * pad - LAUNCHER_INSET).coerceAtLeast(1f)
    val innerH = (heightDp - 2 * pad - LAUNCHER_INSET).coerceAtLeast(1f)
    // A two-cell-wide widget has no room for both the name and the refresh button: the name wins.
    @Suppress("NAME_SHADOWING")
    val refreshButton = refreshButton && innerW >= HEADER_REFRESH_MIN_DP
    val fs = fontScale.coerceAtLeast(0.5f)
    val small = minOf(widthDp, heightDp)
    // Text shrinks with a narrow width (a 2-cell-wide widget is ~110dp), never below a readable floor -- and grows on a
    // tablet or foldable span, where the phone-tuned caps would leave the widget looking empty.
    val ws = (innerW / 160f).coerceIn(0.8f, 1f)
    val big = (small / 160f).coerceIn(1f, 2f)
    val nameSp = ((small * 0.095f).coerceIn(13f, 22f * big) * ws).coerceAtLeast(11.5f)
    val statusSp = ((small * 0.085f).coerceIn(12f, 19f * big) * ws).coerceAtLeast(10.5f)
    val detailSp = ((small * 0.070f).coerceIn(11f, 17f * big) * ws).coerceAtLeast(10f)
    fun line(sp: Float) = sp * fs * LINE
    val chars = valueChars.coerceAtLeast(3)
    fun valueByWidth(w: Float) = w / (chars * VALUE_GLYPH * fs)
    val actions = actionCount.coerceIn(1, 4)

    // The header is its text column or the refresh button, whichever is taller.
    fun header(updated: Boolean, withRefresh: Boolean = refreshButton) =
        maxOf(line(nameSp) + (if (updated) line(WIDGET_UPDATED_SP) else 0f), if (withRefresh) REFRESH_DP else 0f)

    // Every control is at least 48dp, the touch target the app's buttons keep to.
    val buttonH = when { innerH >= 300f -> 64f; innerH >= 230f -> 56f; else -> 48f }
    val stackNeed = header(false) + GAP + MIN_VALUE_SP * fs * VALUE_LINE + GAP + buttonH

    // SIDE: wide and too short for a control row under the readout -- the controls stand in a grid beside it. The grid
    // takes as many columns as the width can spare while the readout keeps at least MIN_INFO_W; when no layout leaves
    // it that, the widget is not SIDE at all (it would clip the name and value to a sliver).
    if (innerH < stackNeed + 24f && widthDp >= heightDp * 1.6f && actions >= 2) {
        // Two passes: first a grid that leaves the readout room for the name and the refresh button (a taller grid of
        // smaller round controls if it must); only when no grid does, one that leaves the readout its bare minimum.
        for (comfortable in listOf(true, false)) {
            for (cols in minOf(actions, 3) downTo 1) {
                val rows = (actions + cols - 1) / cols
                if (rows > (if (comfortable) 3 else 2)) continue
                val diameter = minOf(56f, (innerH - GAP * (rows - 1)) / rows)
                if (diameter < 36f) continue
                val gridW = cols * diameter + (cols - 1) * GAP
                val infoW = innerW - gridW - 12f
                if (infoW < (if (comfortable) COMFORT_INFO_W else MIN_INFO_W)) continue
                // The name is cut to "My ..." when the refresh button shares a narrow readout, and a taller button can
                // leave the value under its floor: the button yields first, in either case.
                val withRefresh = refreshButton && infoW >= HEADER_REFRESH_MIN_DP &&
                    (innerH - REFRESH_DP - GAP) / (fs * VALUE_LINE) >= MIN_VALUE_SP
                var showStatus = true
                var showUpdated = infoW >= 150f
                fun room() = (innerH - header(showUpdated, withRefresh) - GAP - (if (showStatus) line(statusSp) else 0f)) / (fs * VALUE_LINE)
                if (room() < 30f) showUpdated = false
                if (room() < MIN_VALUE_SP) showStatus = false
                val value = minOf(room(), valueByWidth(infoW), 72f)
                // A floor would overflow a short widget (the value was clipped at the bottom edge):
                // try fewer control columns, and let MINIMAL take it if none leaves the value readable.
                if (value < MIN_VALUE_SP) continue
                return WidgetPlan(
                    arrangement = WidgetArrangement.SIDE, valueSp = value, nameSp = nameSp, statusSp = statusSp, detailSp = detailSp,
                    showUpdated = showUpdated, showStatus = showStatus, showDetails = false, showBar = false, showChips = false,
                    buttonHeightDp = diameter, maxActions = minOf(actions, rows * cols), gridColumns = cols,
                    refresh = withRefresh,
                )
            }
        }
    }

    // MINIMAL: no room for a row or a grid of controls -- the value and the lock share one row.
    if (innerH < stackNeed) {
        // The refresh button yields to the value when the taller button would squeeze the value under its floor.
        val withRefresh = refreshButton && (innerH - REFRESH_DP - GAP) / (fs * VALUE_LINE) >= MIN_VALUE_SP
        val rowH = innerH - header(false, withRefresh) - GAP
        // The lock circle shrinks to the room left (never under 28dp) instead of overflowing it, and gives way to the value first: at
        // 2x2 a full-size lock left the value too little width, and its floor then pushed it past the edge ("80%" read "80").
        val minValueWidth = chars * VALUE_GLYPH * fs * MIN_MINIMAL_VALUE_SP
        val lockRoom = innerW - GAP - minValueWidth
        // No room for a lock beside a readable value: the value wins (a 2x2 showed "7" and a lock).
        val lock = if (lockRoom < 28f) 0f else rowH.coerceIn(28f, 46f).coerceAtMost(lockRoom)
        val valueWidth = innerW - lock - (if (lock > 0f) GAP else 0f)
        val v = minOf(rowH / (fs * VALUE_LINE), valueByWidth(valueWidth), 56f).coerceAtLeast(MIN_MINIMAL_VALUE_SP)
        return WidgetPlan(
            arrangement = WidgetArrangement.MINIMAL, valueSp = v, nameSp = nameSp, statusSp = statusSp, detailSp = detailSp,
            showUpdated = false, showStatus = false, showDetails = false, showBar = false, showChips = false,
            buttonHeightDp = lock, maxActions = 1, refresh = withRefresh,
        )
    }

    // STACK: the controls are one kind of button that flexes. They run along one row while each can be at least a
    // circle; otherwise they stack in a grid (two columns, or one on a skinny widget) of as many as the height holds,
    // never dropping to a lone control while there is room for more.
    val perButton = (innerW - GAP * (actions - 1)) / actions
    val singleRow = perButton >= 40f
    val rowButtonH = if (singleRow) minOf(buttonH, perButton) else buttonH
    val colsAvail = if (innerW >= 2 * 40f + GAP) 2 else 1
    fun gridRowsFor(n: Int) = (n + colsAvail - 1) / colsAvail
    fun gridNeedFor(n: Int) =
        header(false) + GAP + MIN_VALUE_SP * fs * VALUE_LINE + GAP + gridRowsFor(n) * buttonH + (gridRowsFor(n) - 1) * GAP
    val fitting = if (singleRow) actions else (actions downTo 1).firstOrNull { gridNeedFor(it) <= innerH } ?: 1
    val useGrid = !singleRow && fitting >= 2
    val cols = if (useGrid) colsAvail else 0
    val rows = if (useGrid) gridRowsFor(fitting) else 1
    val maxActions = if (singleRow) actions else fitting
    val controlsH = rows * rowButtonH + (rows - 1) * GAP

    var showStatus = true
    var showUpdated = widthDp >= 180f
    var showDetails = !compact
    // The slack is reserved here too, so what is shown (the detail line, the status line, the value) is decided with it kept clear.
    fun fixed(): Float =
        header(showUpdated) + GAP +
            (if (showStatus) line(statusSp) else 0f) +
            (if (showDetails) 4f + line(detailSp) else 0f) + GAP + controlsH + WIDGET_SLACK_DP
    fun valueRoom() = (innerH - fixed()) / (fs * VALUE_LINE)
    val wanted = 34f
    if (valueRoom() < wanted) showDetails = false
    if (valueRoom() < wanted) showUpdated = false
    if (valueRoom() < MIN_VALUE_SP) showStatus = false
    val value = minOf(valueRoom(), valueByWidth(innerW), 88f * big).coerceAtLeast(MIN_VALUE_SP)
    // Room the value could not use (it hit its width cap): a charge bar, then a chip row, rather than a gap.
    var left = innerH - fixed() - value * fs * VALUE_LINE
    val showBar = !compact && left >= WIDGET_BAR_DP + 2 * GAP
    if (showBar) left -= WIDGET_BAR_DP + 2 * GAP
    val showChips = !compact && left >= WIDGET_CHIP_DP * fs.coerceAtLeast(1f) + GAP
    val plan = WidgetPlan(
        arrangement = WidgetArrangement.STACK, valueSp = value, nameSp = nameSp, statusSp = statusSp, detailSp = detailSp,
        showUpdated = showUpdated, showStatus = showStatus, showDetails = showDetails, showBar = showBar, showChips = showChips,
        buttonHeightDp = rowButtonH, maxActions = maxActions, gridColumns = cols, refresh = refreshButton,
        // A chip is about 100dp wide with its text; only as many as fit, so none is cut to "N...".
        maxChips = (innerW / 104f).toInt().coerceIn(1, 3),
        statusWithoutLock = innerW < HEADER_REFRESH_MIN_DP,
    )
    // A tall widget spends most of what is left on the controls themselves: the grid's buttons grow to fill the height
    // (up to MAX_BUTTON_DP), so the room becomes bigger, easier targets instead of a gap. Circles in a single row stay
    // circles, so only the grid grows.
    // The launcher sets text a little taller than the plan counts, so the status line met the buttons: keep this slack clear.
    val spare0 = innerH - plan.heightDp(fs) - WIDGET_SLACK_DP
    val grown = if (spare0 > 0f) {
        // A single circle row grows too, but never past the width each circle has.
        val cap = if (useGrid) MAX_BUTTON_DP else minOf(MAX_BUTTON_DP, perButton)
        val grow = minOf(spare0 * 0.95f / plan.stackRows(), cap - rowButtonH).coerceAtLeast(0f)
        plan.copy(buttonHeightDp = rowButtonH + grow)
    } else plan
    // What is still left is the gap above the value; the controls are anchored to the bottom by the widget itself, so
    // they are on screen however the launcher's real height differs from the one it reports.
    return grown.copy(spareDp = (innerH - grown.heightDp(fs)).coerceAtLeast(0f))
}

/**
 * The plan resolved against one car and the wearer's options: the exact lines, sizes (in sp, text size applied) and buttons to draw.
 * The widget and the settings preview only render this, so they cannot disagree about what a size shows.
 */
internal data class CardLayout(
    val plan: WidgetPlan,
    val valueSp: Float,
    val nameSp: Float,
    val updatedSp: Float,
    val statusSp: Float,
    val detailSp: Float,
    /** The line under the value, or null when there is no room; [statusIsNote] marks a failed command's note taking its place. */
    val status: String?,
    val statusIsNote: Boolean,
    val detail: String?,
    /** The charge bar's level, or null for no bar. */
    val barPercent: Int?,
    val chips: List<WidgetChip>,
    /** The buttons to draw, row by row. */
    val controls: List<List<WidgetControl>>,
)

internal fun layoutCard(car: WidgetModel.Car, opts: WidgetOptions, widthDp: Float, heightDp: Float, systemFontScale: Float): CardLayout {
    // The wearer's text size multiplies every size the plan chose; the plan is budgeted with it, so it still fits.
    val us = opts.textSize.scale
    val plan = planWidget(
        widthDp, heightDp, systemFontScale * us, opts.compact,
        valueChars = car.value.length, actionCount = car.controls.size, refreshButton = WidgetModule.REFRESH in opts.modules,
    )
    val shown = car.controls.take(if (plan.minimal && plan.buttonHeightDp <= 0f) 0 else plan.maxActions)
    return CardLayout(
        plan = plan,
        valueSp = plan.valueSp * us,
        nameSp = plan.nameSp * us,
        updatedSp = WIDGET_UPDATED_SP * us,
        statusSp = plan.statusSp * us,
        detailSp = plan.detailSp * us,
        status = if (plan.showStatus) car.note ?: if (plan.statusWithoutLock) car.stateLineNoLock else car.stateLine else null,
        statusIsNote = car.note != null,
        detail = if (plan.showDetails) {
            // The detail line's parts are whole or gone: the widget's own width decides how many of them fit.
            val innerW = widthDp - 2 * widgetPad(opts.compact) - LAUNCHER_INSET
            car.detailLine?.let { fitDetail(it, innerW / (DETAIL_GLYPH * plan.detailSp * us * systemFontScale)) }
        } else null,
        barPercent = car.percent.takeIf { plan.showBar && opts.extras },
        chips = if (plan.showChips && opts.extras) car.chips.take(plan.maxChips) else emptyList(),
        controls = if (shown.isEmpty()) emptyList() else shown.chunked(if (plan.gridColumns > 0) plan.gridColumns else shown.size),
    )
}

/**
 * The detail line with its trailing "·" parts dropped until it fits [maxChars] (the first part is always kept), so a part is
 * never cut to "Odo 12,480 …". A line that fits comes back unchanged.
 */
internal fun fitDetail(line: String, maxChars: Float): String {
    val parts = line.split("·").map { it.trim() }
    var keep = parts.size
    while (keep > 1 && parts.take(keep).joinToString(DETAIL_SEPARATOR).length > maxChars) keep--
    return if (keep == parts.size) line else parts.take(keep).joinToString(DETAIL_SEPARATOR)
}

/** The separator the detail line joins its parts with (as WidgetModel's detailLine does). */
private const val DETAIL_SEPARATOR = "   ·   "

/** The title and detail shown in place of a car, or null when there is a car. */
internal fun widgetMessage(model: WidgetModel, strings: com.bloo.bluelink.ui.strings.BlooStrings): Pair<String, String>? = when (model) {
    WidgetModel.Sealed -> strings.widgetOpenToSignIn to strings.widgetRestartedDetail
    WidgetModel.NoCar -> strings.widgetNoCarYet to strings.widgetOpenToAddOne
    is WidgetModel.Car -> null
}

/** The plan's total height, in dp, for tests: it must never exceed the widget's inner height. */
internal fun WidgetPlan.heightDp(fontScale: Float): Float {
    fun line(sp: Float) = sp * fontScale * LINE
    val value = valueSp * fontScale * VALUE_LINE
    val header = maxOf(line(nameSp) + (if (showUpdated) line(WIDGET_UPDATED_SP) else 0f), if (refresh) REFRESH_DP else 0f)
    return when (arrangement) {
        WidgetArrangement.MINIMAL -> maxOf(line(nameSp), if (refresh) REFRESH_DP else 0f) + GAP + maxOf(value, buttonHeightDp)
        WidgetArrangement.SIDE -> maxOf(
            header + GAP + value + (if (showStatus) line(statusSp) else 0f),
            buttonHeightDp * (if (maxActions > gridColumns) 2 else 1) + (if (maxActions > gridColumns) GAP else 0f),
        )
        WidgetArrangement.STACK -> header + GAP + value +
            (if (showStatus) line(statusSp) else 0f) + (if (showDetails) 4f + line(detailSp) else 0f) +
            (if (showBar) WIDGET_BAR_DP + 2 * GAP else 0f) + (if (showChips) WIDGET_CHIP_DP * fontScale.coerceAtLeast(1f) + GAP else 0f) +
            GAP + stackRows() * buttonHeightDp + (stackRows() - 1) * GAP
    }
}
