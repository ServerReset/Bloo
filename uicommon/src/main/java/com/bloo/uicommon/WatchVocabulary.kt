package com.bloo.uicommon

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color

/*
 * What is left of the watch's own vocabulary after the watch UI moved to Wear Compose Material3's
 * standard components: the round glass key the face editor's slot buttons still use. Everything
 * else (pebbles, action/toggle/stat rows, captions) is now the library's Button, SwitchButton,
 * RadioButton, ListHeader and Text.
 */

/**
 * The watch's round key: the phone's own [MorphButton] held to a circle of [size], so a keypad's keys press and frost like every other
 * Bloo button. Its [description] is what a screen reader says, because its content is a glyph or a digit.
 */
@Composable
fun WearRoundButton(
    size: Dp,
    description: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = BlooGlass.Watch.ControlFill),
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    MorphButton(
        onClick = onClick,
        modifier = modifier.size(size).semantics { contentDescription = description },
        containerColor = color,
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentPadding = PaddingValues(BlooSize.Zero),
        minHeight = size,
        pillCornerPercent = 50f,
        morphedCornerPercent = 50f,
        expressive = false,
        onClickHaptic = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
    }
}

/** The watch list's side inset. */
val ListInset = BlooSize.WatchListInset

/** The gap between a watch section's rows, and between sections. */
val SectionGap: Dp @Composable get() = GapBlock
