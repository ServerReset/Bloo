package com.bloo.uicommon

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

/*
 * The app's standard text lines, shared so components in this module can use
 * the same ones the screens do. Each is the exact expression the app used
 * before it moved here.
 */

/** The app's ONE muted secondary text: [secondaryTextStyle] (bodyMedium, semi-bold, with a soft halo) in the muted colour. */
@Composable
fun BodySmallText(text: String, modifier: Modifier = Modifier, color: Color = secondaryTextColor()) {
    RevealText(text, style = SecondaryTextStyle(), modifier = modifier.cascadeItem(), color = color)
}

/** Secondary text in the muted on-surface-variant tone: the caption under a heading, a hint, a "nothing here" line. */
@Composable
fun MutedText(text: String, modifier: Modifier = Modifier) {
    BodySmallText(text, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** [MutedText] that reveals as it appears (the pebbles' captions and hints). */
@Composable
fun RevealMutedText(text: String, modifier: Modifier = Modifier, color: Color = mutedContentColor()) {
    RevealText(text, modifier, style = SecondaryTextStyle(), color = color)
}

/** The PRIMARY role as a line, in the full text colour. */
@Composable
fun BodyMediumText(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface) {
    RevealText(text, style = PrimaryTextStyle(), modifier = modifier, color = color)
}

/** The PRIMARY role as a heading line: bold, for a section or card title. */
@Composable
fun TitleSmallText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    fontWeight: FontWeight = FontWeight.Bold,
) {
    RevealText(text, style = PrimaryTextStyle(), modifier = modifier, color = color, fontWeight = fontWeight)
}

/** The ink for a muted line: the inherited content colour at [MutedContentAlpha]. */
@Composable
fun mutedContentColor(): Color = LocalContentColor.current.copy(alpha = MutedContentAlpha)
