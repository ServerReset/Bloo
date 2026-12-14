package com.bloo.uicommon

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.layout.LayoutCoordinates

/**
 * Where the map's floating chrome sits, in window pixels: the top bar's bottom and the bottom
 * button row's top. The map reads it to keep pins out from under the chrome.
 */
class MapChromeInsets {
    var chromeOn by mutableStateOf(false)
    var mapBottom by mutableFloatStateOf(0f)
    var rowTop by mutableFloatStateOf(0f)
    var mapCoords: LayoutCoordinates? = null
    var barBottomInMap by mutableFloatStateOf(0f)

    fun topPx(): Float = if (chromeOn) barBottomInMap.coerceAtLeast(0f) else 0f

    fun bottomPx(): Float = if (chromeOn) (mapBottom - rowTop).coerceAtLeast(0f) else 0f
}

val LocalMapChrome = staticCompositionLocalOf<MapChromeInsets?> { null }
