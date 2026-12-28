package com.bloo.uicommon

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow

/**
 * A fact on one line: its label on the left (the muted tone, so the value reads first) and its value on the right, with long
 * values taking the room the label leaves. The one label-and-value row for the phone's cards and the watch's lists; the colours
 * are the caller's, since the phone's tone depends on the card it sits in.
 */
@Composable
fun LabelValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    labelColor: Color = Color.Unspecified,
    valueColor: Color = Color.Unspecified,
    valueMono: Boolean = false,
) {
    val gapDp = GapRow
    Layout(modifier = modifier.fillMaxWidth(), content = {
        RevealText(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = labelColor,
            maxLines = if (roomForTextIsNarrow()) 4 else 2,
            overflow = TextOverflow.Ellipsis,
        )
        Box(contentAlignment = Alignment.CenterEnd) {
            val baseStyle = LocalTextStyle.current
            val onSurface = MaterialTheme.colorScheme.onSurface
            val resolvedValueColor = if (valueColor == Color.Unspecified) onSurface else valueColor
            // Memoised: TextStyle.copy on every recomposition is wasted work for a value that rarely changes.
            val valueStyle = remember(baseStyle, resolvedValueColor, valueMono) {
                baseStyle.copy(
                    fontWeight = FontWeight.Medium,
                    color = resolvedValueColor,
                    textAlign = TextAlign.End,
                    fontFamily = if (valueMono) FontFamily.Monospace else baseStyle.fontFamily,
                )
            }
            AnimatedValue(value = value, style = valueStyle, maxLines = 2, reduceMotion = LocalReduceMotion.current)
        }
    }) { (labelText, valueBox), constraints ->
        val gap = gapDp.roundToPx()
        val width = constraints.maxWidth
        // The label keeps its natural width unless that would leave the value less than it needs (up to half the row):
        // then the label wraps, rather than the value being squeezed to an ellipsis.
        val reserved = minOf(valueBox.maxIntrinsicWidth(Constraints.Infinity), width / 2)
        val name = labelText.measure(Constraints(maxWidth = (width - gap - reserved).coerceAtLeast(0)))
        val valueWidth = (width - gap - name.width).coerceAtLeast(0)
        val figure = valueBox.measure(Constraints(minWidth = valueWidth, maxWidth = valueWidth))
        layout(width, maxOf(name.height, figure.height)) {
            name.placeRelative(0, 0)
            figure.placeRelative(width - valueWidth, 0)
        }
    }
}
