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
                    .width(800.dp)
                    .height(600.dp)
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

/** The XR dialog host (see LocalSpatialDialogHost): a dialog floats in space like the panel does. */
@Composable
internal fun SpatialDialogHost(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    androidx.xr.compose.spatial.SpatialDialog(onDismissRequest = onDismiss) { content() }
}

/** The host to provide, or null where dialogs stay in the app's own window. */
@Composable
internal fun rememberSpatialDialogHost(): (@Composable (onDismiss: () -> Unit, content: @Composable () -> Unit) -> Unit)? =
    if (LocalXrSpatial.current) ::SpatialDialogHost else null
