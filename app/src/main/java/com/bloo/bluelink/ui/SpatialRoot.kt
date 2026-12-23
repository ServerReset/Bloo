package com.bloo.bluelink.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.xr.compose.platform.LocalSpatialCapabilities
import androidx.xr.compose.spatial.Subspace
import androidx.xr.compose.subspace.SpatialPanel
import androidx.xr.compose.subspace.layout.SubspaceModifier
import androidx.xr.compose.subspace.layout.height
import androidx.xr.compose.subspace.layout.width
import androidx.xr.compose.subspace.layout.movable
import androidx.xr.compose.subspace.layout.resizable

/**
 * On Android XR in Full Space, the app is a movable, resizable spatial panel; everywhere else -
 * phones, tablets, ChromeOS, Android Auto, the watch and XR Home Space - it is the plain app.
 * The capability check (not a device check) is what the XR guidance asks for: spatial support
 * can come and go on the same device.
 */
/** True while the app runs inside the XR spatial panel (Full Space), false everywhere else. */
internal val LocalXrSpatial = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
internal fun SpatialRoot(content: @Composable () -> Unit) {
    if (LocalSpatialCapabilities.current.isSpatialUiEnabled) {
        Subspace {
            SpatialPanel(
                // A comfortable floating card rather than a panel stretched to the display.
                SubspaceModifier
                    .width(1024.dp)
                    .height(768.dp)
                    .movable()
                    .resizable(),
            ) {
                // The panel is space itself: no app backdrop, so only the glass surfaces draw.
                androidx.compose.runtime.CompositionLocalProvider(LocalXrSpatial provides true) { content() }
            }
        }
    } else {
        content()
    }
}
