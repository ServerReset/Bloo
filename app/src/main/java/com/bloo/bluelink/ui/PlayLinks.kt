package com.bloo.bluelink.ui

import com.bloo.uicommon.DsActionList

import com.bloo.uicommon.ActionButtons
import com.bloo.uicommon.UiAction
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.bloo.bluelink.update.UpdateRuntime
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphTextButton

/**
 * The two Google Play links, wherever the app points at Play: signing up for the testing (the testers' group,
 * which is what puts an account on the list), and the app's own Play Store listing. Both, always -- someone who
 * has joined wants the listing, and someone who has not needs the sign-up first.
 */
@Composable
internal fun PlayStoreLinks(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    DsActionList(actions = 
        listOf(
            UiAction(com.bloo.bluelink.ui.strings.LocalBlooStrings.current.joinTesting, Icons.Filled.GroupAdd) { openUrl(context, UpdateRuntime.JOIN_TESTING_URL) },
            UiAction(com.bloo.bluelink.ui.strings.LocalBlooStrings.current.playStoreLink, Icons.AutoMirrored.Filled.OpenInNew, ButtonEmphasis.Confirm) { openUrl(context, UpdateRuntime.PLAY_LISTING_URL) },
        ),
        modifier = modifier,
    )
}
