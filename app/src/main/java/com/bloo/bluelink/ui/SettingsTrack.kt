package com.bloo.bluelink.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Where Settings' column is on screen, in a window of [columns] columns, read live from the pager so the bottom row (the mode tab and
 * search) rides with it through a swipe instead of moving once the page has settled. Only filled with more than one column.
 */
@Stable
internal class SettingsTrack {
    var columns by mutableIntStateOf(1)

    /** The column Settings is in now, counted from the window's start and fractional mid-swipe; null when it is off screen. */
    var column by mutableStateOf<(() -> Float?)?>(null)
}

internal val LocalSettingsTrack = staticCompositionLocalOf<SettingsTrack?> { null }

/**
 * The column (from the window's start) showing Settings with the pager at [position] (page plus offset), where the window's first
 * column is page [position] + [firstPage]; null when no Settings page is in the window at all.
 */
internal fun settingsColumnAt(position: Float, firstPage: Int, perPage: Int, isSettings: (Int) -> Boolean): Float? {
    val from = (floor(position).toInt() + firstPage - 1).coerceAtLeast(0)
    val to = ceil(position).toInt() + firstPage + perPage + 1
    for (page in from..to) {
        if (!isSettings(page)) continue
        val column = page - position - firstPage
        if (column > -1f && column < perPage) return column
    }
    return null
}

/** How much of the column at [column] is inside the window: 0 to 1. */
internal fun columnShown(column: Float, columns: Int): Float = (minOf(column + 1f, columns.toFloat()) - maxOf(column, 0f)).coerceIn(0f, 1f)
