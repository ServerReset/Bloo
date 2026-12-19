package com.bloo.bluelink.ui

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton
import com.bloo.uicommon.DsButtonTone




import com.bloo.uicommon.BodyMediumText

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.wear.WatchSignIn
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.MorphActionButton

/**
 * Signs the watch in so it works on its own. Shows whatever step [WatchSignIn] is on; renders
 * nothing while idle. The confirm step is the security check: the code here must match the one the
 * watch is showing before the accounts are sent to it.
 */
@Composable
internal fun WatchSignInDialog() {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    val state by WatchSignIn.state.collectAsStateWithLifecycle()
    if (state == WatchSignIn.State.Idle) return
    val current = state
    GlassAlertDialog(
        onDismissRequest = { WatchSignIn.dismiss(context) },
        icon = Icons.Filled.Watch,
        title = strings.signWatchInButton,
        text = {
            when (current) {
                WatchSignIn.State.WaitingForWatch -> BodyMediumText(strings.watchWaitingText)
                is WatchSignIn.State.Confirm -> {
                    BodyMediumText(strings.watchCodeMatchQ)
                    DsText(current.code, role = DsTextRole.Display, weight = FontWeight.SemiBold)
                    BodyMediumText(strings.watchAccountsEncrypted)
                }
                WatchSignIn.State.Sending -> BodyMediumText(strings.sendingSecurely)
                WatchSignIn.State.Done -> BodyMediumText(strings.watchSignedInText)
                is WatchSignIn.State.Failed -> BodyMediumText(current.message, color = MaterialTheme.colorScheme.error)
                WatchSignIn.State.Idle -> Unit
            }
        },
        buttons = {
            if (current is WatchSignIn.State.Confirm) {
                MorphActionButton(strings.theyMatchButton, Icons.Filled.Watch, { WatchSignIn.confirm(context) }, Modifier.fillMaxWidth(), emphasis = ButtonEmphasis.Confirm)
            }
            DsButton(
                if (current == WatchSignIn.State.Done) strings.nextDone else strings.cancel,
                onClick = { WatchSignIn.dismiss(context) },
                modifier = Modifier.fillMaxWidth(),
                tone = if (current == WatchSignIn.State.Done) DsButtonTone.Confirm else DsButtonTone.Deny,
            )
        },
    )
}
