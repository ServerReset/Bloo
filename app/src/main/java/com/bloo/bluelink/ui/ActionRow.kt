package com.bloo.bluelink.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.bloo.uicommon.ExpressiveButtonGroup
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.content

/**
 * Full-width row of round pill buttons under a card's content; they share a line by label width and wrap when they
 * do not fit. (Connected clusters for pebble headers: see [ButtonCluster].)
 */
@Composable
fun ActionRow(modifier: Modifier = Modifier, spacing: Dp = GapRow, content: @Composable () -> Unit) =
    ExpressiveButtonGroup(modifier = modifier.fillMaxWidth(), spacing = spacing) {
        content()
    }
