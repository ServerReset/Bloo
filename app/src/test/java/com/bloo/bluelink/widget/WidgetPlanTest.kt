package com.bloo.bluelink.widget

import kotlin.test.Test
import kotlin.test.assertTrue

class WidgetPlanTest {
    private val sizes = listOf(110f, 150f, 180f, 220f, 260f, 320f, 400f, 480f)

    @Test fun nothingIsEverCutOff_atAnySizeOrFontScale() {
        for (w in sizes) for (h in sizes) for (fs in listOf(0.85f, 1f, 1.3f)) for (compact in listOf(false, true)) {
            val plan = planWidget(w, h, fs, compact, valueChars = 4, actionCount = 4)
            val pad = if (compact) 10f else 16f
            val used = plan.heightDp(fs)
            // A value at its floor on a tiny widget is the one allowed overflow; everything else must fit.
            if (plan.valueSp > 24.5f) assertTrue(used <= h - 2 * pad + 0.5f, "w=$w h=$h fs=$fs compact=$compact used=$used plan=$plan")
        }
    }

    @Test fun theValueFillsTheRoomLeft() {
        val small = planWidget(250f, 180f, 1f, false, valueChars = 4, actionCount = 3)
        val big = planWidget(250f, 400f, 1f, false, valueChars = 4, actionCount = 3)
        assertTrue(big.valueSp > small.valueSp, "a taller widget gets a bigger value ($small vs $big)")
    }

    @Test fun aSmallSquareUsesTheMinimalForm() {
        assertTrue(planWidget(150f, 110f, 1f, false, valueChars = 4, actionCount = 3).minimal)
    }

    @Test fun aWideShortWidgetPutsTheControlsBesideTheReadout() {
        val plan = planWidget(340f, 150f, 1f, false, valueChars = 4, actionCount = 4)
        assertTrue(plan.arrangement == WidgetArrangement.SIDE, "$plan")
        assertTrue(plan.maxActions >= 2, "$plan")
    }

    @Test fun aTallWidgetWithRoomGainsABarAndChips() {
        val plan = planWidget(250f, 420f, 1f, false, valueChars = 3, actionCount = 4)
        assertTrue(plan.showBar && plan.showChips, "$plan")
    }

    @Test fun neverMoreControlsThanTheWidthHolds() {
        val plan = planWidget(150f, 250f, 1f, false, valueChars = 4, actionCount = 4)
        val perRow = if (plan.gridColumns > 0) plan.gridColumns else plan.maxActions
        assertTrue(perRow * 46f + (perRow - 1) * 8f <= 150f - 32f + 0.5f, "$plan")
    }

    @Test fun aNarrowTallWidgetStacksItsControlsInOneColumnInsteadOfDroppingThem() {
        // 110dp is too narrow for two pills side by side (70dp inside), so they stack, each the full width.
        val plan = planWidget(110f, 420f, 1f, false, valueChars = 3, actionCount = 4)
        assertTrue(plan.arrangement == WidgetArrangement.STACK && plan.gridColumns == 1 && plan.maxActions == 4, "$plan")
    }

    @Test fun aMediumTallWidgetWrapsItsControlsInTwoColumns() {
        val plan = planWidget(150f, 300f, 1f, false, valueChars = 3, actionCount = 4)
        assertTrue(plan.arrangement == WidgetArrangement.STACK && plan.gridColumns == 2 && plan.maxActions == 4, "$plan")
    }

    @Test fun aTallWidgetGrowsItsControlsToSpendTheHeight() {
        val short = planWidget(150f, 300f, 1f, false, valueChars = 3, actionCount = 4)
        val tall = planWidget(150f, 560f, 1f, false, valueChars = 3, actionCount = 4)
        assertTrue(tall.buttonHeightDp >= short.buttonHeightDp, "$short vs $tall")
        // No big gap left: the height becomes bigger controls, not empty space.
        assertTrue(tall.spareDp <= WIDGET_SLACK_DP + 16f, "$tall")
        assertTrue(tall.buttonHeightDp >= 96f, "$tall")
    }

    @Test fun aSideGridNeverTakesTheReadoutsWidth() {
        for (w in sizes) for (h in sizes) for (compact in listOf(false, true)) for (actions in 2..4) {
            val plan = planWidget(w, h, 1f, compact, valueChars = 4, actionCount = actions)
            if (plan.arrangement != WidgetArrangement.SIDE) continue
            val pad = if (compact) 10f else 16f
            val innerW = w - 2 * pad - 8f
            val gridW = plan.gridColumns * plan.buttonHeightDp + (plan.gridColumns - 1) * 8f
            assertTrue(innerW - gridW - 12f >= 90f - 0.01f, "w=$w h=$h actions=$actions plan=$plan")
        }
    }

    @Test fun theHeaderCountsTheRefreshButton() {
        // A 2x2 with the refresh button budgets the 32dp button, not just a line of name.
        val withButton = planWidget(110f, 110f, 1f, false, valueChars = 3, actionCount = 3, refreshButton = true)
        val without = planWidget(110f, 110f, 1f, false, valueChars = 3, actionCount = 3, refreshButton = false)
        assertTrue(withButton.valueSp <= without.valueSp, "$withButton vs $without")
    }

    @Test fun aStackPlanAndItsSpareFitTheHeight() {
        for (w in sizes) for (h in sizes) for (compact in listOf(false, true)) {
            val plan = planWidget(w, h, 1f, compact, valueChars = 3, actionCount = 4)
            if (plan.arrangement != WidgetArrangement.STACK || plan.valueSp <= 24.5f) continue
            val pad = if (compact) 10f else 16f
            assertTrue(plan.spareDp >= 0f, "$plan")
            assertTrue(plan.heightDp(1f) + plan.spareDp <= h - 2 * pad - 8f + 0.5f, "w=$w h=$h plan=$plan")
        }
    }

    @Test fun aNarrowWidgetShowsOnlyTheChipsThatFit() {
        val narrow = planWidget(110f, 400f, 1f, false, valueChars = 3, actionCount = 4)
        val wide = planWidget(400f, 400f, 1f, false, valueChars = 3, actionCount = 4)
        assertTrue(narrow.maxChips == 1, "$narrow")
        assertTrue(wide.maxChips == 3, "$wide")
    }

    @Test fun theValueIsNeverWiderThanTheWidget() {
        // "84%" at the plan's size must fit the inner width (it was being clipped to "84...").
        val plan = planWidget(150f, 300f, 1f, false, valueChars = 3, actionCount = 4)
        val innerW = 150f - 32f - 8f
        assertTrue(plan.valueSp * 3 * 0.76f <= innerW + 0.5f, "$plan")
    }

    @Test
    fun aNarrowWidgetGivesTheNameTheRoomTheRefreshButtonTook() {
        // Two cells across: the name was cut to two letters beside the button.
        kotlin.test.assertFalse(planWidget(130f, 300f, 1f, false, valueChars = 4, actionCount = 2).refresh)
        kotlin.test.assertTrue(planWidget(250f, 180f, 1f, false, valueChars = 4, actionCount = 3).refresh)
        // Switched off in the options, it stays off at any width.
        kotlin.test.assertFalse(planWidget(250f, 180f, 1f, false, valueChars = 4, actionCount = 3, refreshButton = false).refresh)
    }

    @Test
    fun aNarrowWidgetsStatusLeavesTheLockStateToTheLockButton() {
        kotlin.test.assertTrue(planWidget(130f, 300f, 1f, false, valueChars = 4, actionCount = 2).statusWithoutLock)
        kotlin.test.assertFalse(planWidget(250f, 400f, 1f, false, valueChars = 4, actionCount = 3).statusWithoutLock)
    }

    @Test
    fun aTwoByTwoWidgetsValueFitsBesideItsLock() {
        // "80%" beside the lock in a small square: the value's estimated width must fit in what the lock leaves.
        for (side in listOf(110f, 120f, 140f)) {
            val p = planWidget(side, side, 1f, false, valueChars = 3, actionCount = 4)
            if (!p.minimal) continue
            val inner = side - 2 * 16f - 8f
            kotlin.test.assertTrue(p.valueSp * 3 * 0.76f <= inner - p.buttonHeightDp - 8f + 1f, "side=$side value=${p.valueSp} lock=${p.buttonHeightDp}")
        }
    }

    @Test
    fun aTabletSpanScalesUpInsteadOfLookingEmpty() {
        // The widget resizes to 480dp now; the type that was capped for a phone span grows with it.
        val phone = planWidget(320f, 320f, 1f, false, valueChars = 3, actionCount = 4)
        val tablet = planWidget(480f, 480f, 1f, false, valueChars = 3, actionCount = 4)
        assertTrue(tablet.nameSp > phone.nameSp, "$phone vs $tablet")
        assertTrue(tablet.valueSp >= phone.valueSp, "$phone vs $tablet")
        assertTrue(tablet.statusSp > phone.statusSp, "$phone vs $tablet")
    }

    @Test fun aTinyWidgetDropsTheLockBeforeSqueezingTheValue() {
        val plan = planWidget(110f, 110f, 1f, false, valueChars = 4, actionCount = 3)
        // The value keeps a readable width: four glyphs at its size fit the inner width.
        assertTrue(plan.buttonHeightDp == 0f || plan.valueSp * 4 * 0.62f <= 110f - 32f, "$plan")
    }

    @Test fun aWideShortWidgetNeverReturnsAClippedValue() {
        for (w in listOf(250f, 320f, 400f)) for (h in listOf(110f, 130f, 150f)) {
            val plan = planWidget(w, h, 1f, false, valueChars = 4, actionCount = 4)
            assertTrue(plan.valueSp >= 24f, "w=$w h=$h $plan")
        }
    }

    @Test fun aTwoByTwoKeepsNoLockThatWouldClipTheValue() {
        for (chars in 3..5) {
            val plan = planWidget(110f, 110f, 1f, false, valueChars = chars, actionCount = 3)
            val width = 110f - 32f - 8f
            assertTrue(plan.valueSp * chars * 0.76f <= width - plan.buttonHeightDp, "chars=$chars $plan")
        }
    }
}
