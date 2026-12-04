package com.bloo.uicommon

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Whether the UI is currently dark. The app provides it from its own Light/Dark override; the default
 * falls back to the system, which is what the watch wants.
 */
val LocalIsDarkTheme = androidx.compose.runtime.staticCompositionLocalOf { false }

/**
 * The app's two action colours: green confirms (go ahead, save, sign in, start), red denies (remove, sign out,
 * stop, discard). One pair each, tuned per theme, used by every button that commits or reverses something.
 */
@androidx.compose.runtime.Immutable
class ActionTone(val container: Color, val content: Color)

@Composable
fun confirmTone(): ActionTone =
    if (LocalIsDarkTheme.current) ActionTone(Color(com.bloo.bluelink.data.BlooColors.confirmDark), Color(com.bloo.bluelink.data.BlooColors.onConfirmDark)) else ActionTone(Color(com.bloo.bluelink.data.BlooColors.confirmLight), Color(com.bloo.bluelink.data.BlooColors.onActionLight))

@Composable
fun denyTone(): ActionTone =
    if (LocalIsDarkTheme.current) ActionTone(Color(com.bloo.bluelink.data.BlooColors.denyDark), Color(com.bloo.bluelink.data.BlooColors.onDenyDark)) else ActionTone(Color(com.bloo.bluelink.data.BlooColors.denyLight), Color(com.bloo.bluelink.data.BlooColors.onActionLight))

/**
 * How a button speaks, resolved to colours in one place. [Tonal]: the standard button. [Confirm]: go ahead
 * (green). [Deny]: remove, sign out, stop (red).
 */
enum class ButtonEmphasis { Tonal, Confirm, Deny }

@Composable
fun ButtonEmphasis.container(): Color = when (this) {
    ButtonEmphasis.Tonal -> MaterialTheme.colorScheme.secondaryContainer
    ButtonEmphasis.Confirm -> confirmTone().container
    ButtonEmphasis.Deny -> denyTone().container
}

@Composable
fun ButtonEmphasis.content(): Color = when (this) {
    ButtonEmphasis.Tonal -> MaterialTheme.colorScheme.onSecondaryContainer
    ButtonEmphasis.Confirm -> confirmTone().content
    ButtonEmphasis.Deny -> denyTone().content
}