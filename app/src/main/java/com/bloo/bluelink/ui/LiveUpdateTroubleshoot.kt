package com.bloo.bluelink.ui

import com.bloo.uicommon.DialogButton
import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole



import android.os.Build
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.LiveCharge
import com.bloo.bluelink.data.openDeveloperOptions
import com.bloo.bluelink.data.requestBackgroundUnrestricted
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.SecondaryTextStyle

/**
 * Troubleshooting steps for the two failure modes: not starting/updating reliably (steps 1-2, background execution), and
 * never promoting to a status-bar chip (3-5), whose causes lie outside the documented APIs (see [LiveCharge]).
 */
@Composable
internal fun LiveUpdateTroubleshootDialog(onDismiss: () -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    val isSamsung = remember { Build.MANUFACTURER.lowercase() == "samsung" }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        icon = AppIcons.Info,
        title = strings.liveUpdateNotShowing,
        text = {
            DsText(strings.troubleshootIntro, role = DsTextRole.Secondary)
            Spacer(Modifier.height(GapGroup))
            TroubleshootStep(
                1,
                strings.troubleshootStep1 +
                    if (isSamsung) strings.troubleshootStep1Samsung else "",
            )
            TroubleshootStep(2, strings.troubleshootStep2)
            TroubleshootStep(3, strings.troubleshootStep3)
            TroubleshootStep(4, strings.troubleshootStep4)
            if (isSamsung) {
                TroubleshootStep(
                    5,
                    strings.troubleshootStep5,
                )
            }
        },
        buttons = {
            DialogButton(strings.allowBackgroundActivity, { LiveCharge.requestBackgroundUnrestricted(context) }, ButtonEmphasis.Confirm)
            if (isSamsung) DialogButton(strings.openDeveloperOptions, { LiveCharge.openDeveloperOptions(context) })
            DialogButton(strings.close, onDismiss)
        },
    )
}

@Composable
internal fun TroubleshootStep(number: Int, text: String) {
    Row(modifier = Modifier.padding(bottom = GapGroup)) {
        DsText(
            "$number.",
            role = DsTextRole.Secondary,
            weight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(20.dp),
        )
        DsText(text, role = DsTextRole.Secondary)
    }
}
