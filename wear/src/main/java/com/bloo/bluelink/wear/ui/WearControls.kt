package com.bloo.bluelink.wear

import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.requestFocusOnHierarchyActive
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.FilledIconButton
import androidx.wear.compose.material3.Icon
import androidx.wear.compose.material3.IconButton
import androidx.wear.compose.material3.IconButtonDefaults
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TimeText
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.IconBadge

/*
 * The watch's standard full screens, so every one-off screen is the same shape: a centred icon badge, a title,
 * a line of detail, and (for a question) the round ✕ and ✓ every Wear OS confirmation uses.
 */

/** A message that fills the screen: no cars, waiting for the phone, a code to confirm. [extra] sits under the text. */
@Composable
fun WearMessageScreen(
    icon: ImageVector,
    title: String,
    detail: String? = null,
    tint: Color = MaterialTheme.colorScheme.primary,
    extra: (@Composable () -> Unit)? = null,
) {
    ScreenScaffold(timeText = { TimeText() }) {
        Box(Modifier.fillMaxSize().padding(horizontal = com.bloo.uicommon.BlooSize.WearControlsPadH), contentAlignment = Alignment.Center) {
            // Scrolls: at a large font setting the badge, the words and the round buttons are taller than a small display.
            val scroll = rememberScrollState()
            val focus = remember { FocusRequester() }
            Column(
                // The air under it lets the last button scroll up clear of the curve.
                // The crown or bezel scrolls it too, with the platform's detents.
                Modifier.requestFocusOnHierarchyActive()
                    .rotaryScrollable(RotaryScrollableDefaults.behavior(scroll), focus)
                    .verticalScroll(scroll).padding(bottom = com.bloo.uicommon.BlooSize.WearContentPadH),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(com.bloo.uicommon.GapRow),
            ) {
                IconBadge(icon, tint, badge = com.bloo.uicommon.BadgeSize.Large, containerColor = tint.copy(alpha = com.bloo.uicommon.BlooGlass.Watch.BadgeFill))
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                detail?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                extra?.invoke()
            }
        }
    }
}

/**
 * A yes/no question on its own screen -- unlocking the car, say: the icon, the question, and the round ✕ and ✓.
 * [destructive] colours the ✓ as a warning for an action that opens or stops something.
 */
@Composable
fun WearConfirmScreen(
    icon: ImageVector,
    title: String,
    detail: String? = null,
    confirmLabel: String,
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val strings = com.bloo.bluelink.wear.LocalWearStrings.current
    val scheme = MaterialTheme.colorScheme
    WearMessageScreen(icon = icon, title = title, detail = detail, tint = if (destructive) scheme.error else scheme.primary) {
        Row(Modifier.padding(top = com.bloo.uicommon.BlooSize.MicroGap6), horizontalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.MicroGap14)) {
            IconButton(onClick = onCancel) {
                Icon(AppIcons.Close, contentDescription = strings.cancelWord)
            }
            FilledIconButton(
                onClick = onConfirm,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (destructive) scheme.error else scheme.primary,
                    contentColor = if (destructive) scheme.onError else scheme.onPrimary,
                ),
            ) {
                Icon(AppIcons.Check, contentDescription = confirmLabel)
            }
        }
    }
}
