package com.bloo.uicommon

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier

/**
 * The hairline between sections. One caller passes 0.35 for a deliberately lighter rule inside a panel.
 */
@androidx.compose.runtime.Composable
fun SectionDivider(modifier: Modifier = Modifier, alpha: Float = 0.5f) {
    HorizontalDivider(modifier = modifier, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha))
}
