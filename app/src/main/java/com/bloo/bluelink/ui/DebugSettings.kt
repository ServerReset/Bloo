package com.bloo.bluelink.ui

import com.bloo.uicommon.blooScrollbar
import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole

import com.bloo.uicommon.RollingNumber

import com.bloo.uicommon.hapticClickable



import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.BuildConfig
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.TinyShape

/** A debug information item shown in DebugSettingsPanel; [copyable] lets a tap copy the value. */
data class DebugInfo(
    val label: String,
    val value: String,
    val icon: ImageVector? = null,
    val copyable: Boolean = false,
)

/** Single debug information row: label, value, optional icon and copy. */
@Composable
private fun DebugInfoItem(info: DebugInfo, onCopy: ((String) -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().then(
                if (info.copyable && onCopy != null) {
                    Modifier.clip(TinyShape).hapticClickable { onCopy(info.value) }
                } else {
                    Modifier
                }
            )
            .padding(horizontal = GapGroup, vertical = GapRow),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            // Theme typography so it scales with the user's font-size setting.
            DsText(
                text = info.label, role = DsTextRole.Secondary, color = MaterialTheme.colorScheme.onSurfaceVariant,
                weight = FontWeight.SemiBold,
            )
            RollingNumber(
                info.value,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        // A vector Icon, not an emoji: matches the app's ContentCopy affordance and is tintable.
        if (info.copyable && onCopy != null) {
            com.bloo.uicommon.BlooIcon(Icons.Filled.ContentCopy, modifier = Modifier.padding(start = GapRow), size = com.bloo.uicommon.IconSize.Inline, tint = MaterialTheme.colorScheme.onSurfaceVariant, description = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.copyActionReport)
        }
    }
}

/** Collects the debug information (app, device, runtime) shown in DebugSettingsPanel. */
@Composable
fun getDebugInfo(): List<DebugInfo> {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    return listOf(
        // App Info
        DebugInfo(
            label = strings.appBuildLabel,
            value = BuildConfig.VERSION_NAME,
            copyable = true,
        ),
        DebugInfo(
            label = strings.buildNumberLabel,
            value = BuildConfig.VERSION_CODE.toString(),
            copyable = true,
        ),
        DebugInfo(
            label = strings.buildTypeLabel,
            value = BuildConfig.BUILD_TYPE,
        ),

        // Device Info
        DebugInfo(
            label = strings.deviceModelLabel,
            value = Build.MODEL,
            copyable = true,
        ),
        DebugInfo(
            label = strings.manufacturerLabel,
            value = Build.MANUFACTURER,
        ),
        DebugInfo(
            label = strings.osVersionLabel,
            value = "Android ${Build.VERSION.RELEASE}",
        ),
        DebugInfo(
            label = strings.apiLevelLabel,
            value = Build.VERSION.SDK_INT.toString(),
        ),

        // Runtime Info
        DebugInfo(
            label = strings.javaRuntimeLabel,
            value = listOfNotNull(
                System.getProperty("java.vm.name"),
                System.getProperty("java.vm.version")
            ).joinToString(" ").ifBlank { strings.unknownState },
        ),
        DebugInfo(label = strings.kotlinRuntimeLabel, value = KotlinVersion.CURRENT.toString()))
}

/** Debug panel of app and device information; [onCopyToClipboard] is called when a value is copied. */
@Composable
fun DebugSettingsPanel(modifier: Modifier = Modifier, onCopyToClipboard: ((String) -> Unit)? = null) {
    val debugInfo = getDebugInfo()

    // No card of its own: it renders inside SettingsCard("Debug", ...).
    Column(modifier.fillMaxWidth()) {
        Spacer(Modifier.height(GapRow))

        // heightIn is required: the Settings LazyColumn measures with unbounded height, which a scrollable child cannot take.
        val rows = androidx.compose.foundation.lazy.rememberLazyListState()
        LazyColumn(state = rows, modifier = Modifier.blooScrollbar(rows).fillMaxWidth().heightIn(max = com.bloo.uicommon.BlooSize.DialogListMaxHeight)) {
            items(debugInfo) { info ->
                DebugInfoItem(
                    info = info,
                    onCopy = onCopyToClipboard
                )
            }

            item {
                Spacer(Modifier.height(GapRow))
                Row(horizontalArrangement = Arrangement.spacedBy(GapRow), verticalAlignment = Alignment.Top) {
                    com.bloo.uicommon.BlooIcon(Icons.Filled.Security, modifier = Modifier.padding(top = com.bloo.uicommon.BlooSize.MicroGap), size = com.bloo.uicommon.IconSize.Inline, tint = MaterialTheme.colorScheme.error)
                    DsText(
                        text = com.bloo.bluelink.ui.strings.LocalBlooStrings.current.shareOnlyWhenAsked,
                        role = DsTextRole.Secondary,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
    }
}
