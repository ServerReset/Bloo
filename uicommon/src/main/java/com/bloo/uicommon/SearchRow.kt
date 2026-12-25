package com.bloo.uicommon

import androidx.compose.ui.unit.Dp

/**
 * Settings' floating bottom row: the closed search pill on the start side, the Simple/Advanced tab on the end
 * side. [sideInset] is how far the row's two ends sit from the window's edges, the same on both, so the row is
 * centred in either reading direction.
 */
public data class SearchRowGeometry(val pillWidth: Dp, val tabWidth: Dp, val sideInset: Dp, val pillLabelled: Boolean)

/**
 * The row for a window [containerWidth] wide whose tab would like to be [tabNaturalWidth] and whose pill needs
 * [pillLabelWidth] to show its word. On a phone the two fill the row corner to corner; once that would stretch the
 * pill past a comfortable width, they stay one compact group in the middle instead. Where both do not fit, the pill
 * gives up its word (a round icon button) and the tab takes the room.
 */
public fun searchRowGeometry(containerWidth: Dp, tabNaturalWidth: Dp, gap: Dp, pillLabelWidth: Dp): SearchRowGeometry {
    val available = containerWidth - BlooSize.SearchEdge * 2 - gap
    val labelled = available - tabNaturalWidth >= pillLabelWidth
    val tab = if (labelled) tabNaturalWidth else minOf(tabNaturalWidth, available - BlooSize.ChromeBar)
    val pill = if (labelled) minOf(available - tab, maxOf(BlooSize.SearchRestMaxWidth, pillLabelWidth)) else BlooSize.ChromeBar
    val inset = maxOf((containerWidth - pill - gap - tab) / 2, BlooSize.SearchEdge)
    return SearchRowGeometry(pill, tab, inset, labelled)
}
