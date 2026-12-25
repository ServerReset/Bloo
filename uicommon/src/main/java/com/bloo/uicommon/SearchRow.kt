package com.bloo.uicommon

import androidx.compose.ui.unit.Dp

/**
 * Settings' floating bottom row: the closed search pill on the start side, the Simple/Advanced tab on the end
 * side. [sideInset] is how far the row's two ends sit from the window's edges, the same on both, so the row is
 * centred in either reading direction.
 */
public data class SearchRowGeometry(val pillWidth: Dp, val tabWidth: Dp, val sideInset: Dp)

/**
 * The row for a window [containerWidth] wide whose tab would like to be [tabNaturalWidth]. On a phone the two
 * fill the row corner to corner; once that would stretch the pill past a comfortable width, they stay one
 * compact group in the middle instead.
 */
public fun searchRowGeometry(containerWidth: Dp, tabNaturalWidth: Dp, gap: Dp): SearchRowGeometry {
    val available = containerWidth - BlooSize.SearchEdge * 2 - gap
    // The tab keeps its natural width while the pill has its minimum; in a window too narrow for both
    // minimums the pill gives way, so the two never overlap.
    val tab = minOf(tabNaturalWidth, maxOf(available - BlooSize.SearchBarMinWidth, BlooSize.SearchTabMinWidth))
    val pill = (available - tab).coerceIn(BlooSize.Zero, BlooSize.SearchRestMaxWidth)
    val inset = maxOf((containerWidth - pill - gap - tab) / 2, BlooSize.SearchEdge)
    return SearchRowGeometry(pill, tab, inset)
}
