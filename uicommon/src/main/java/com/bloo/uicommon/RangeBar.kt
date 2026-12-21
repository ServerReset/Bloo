package com.bloo.uicommon

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/** A low-to-high range on a shared track scaled to the span's extremes, so rows compare at a glance. */
@Composable
fun RangeBar(low: Int?, high: Int?, weekLow: Int?, weekHigh: Int?, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = com.bloo.uicommon.BlooAlpha.Track)
    val accent = MaterialTheme.colorScheme.primary
    Canvas(modifier.height(com.bloo.uicommon.BlooSize.DayRangeBarHeight)) {
        val r = size.height / 2f
        drawRoundRect(color = track, size = size, cornerRadius = CornerRadius(r))
        if (low == null || high == null || weekLow == null || weekHigh == null) return@Canvas
        val span = (weekHigh - weekLow).coerceAtLeast(1)
        val start = ((low - weekLow).toFloat() / span).coerceIn(0f, 1f) * size.width
        val end = ((high - weekLow).toFloat() / span).coerceIn(0f, 1f) * size.width
        // A minimum, so a single-degree day still shows a mark rather than a hairline.
        val w = (end - start).coerceAtLeast(r * 2f).coerceAtMost(size.width - start)
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(accent.copy(alpha = com.bloo.uicommon.BlooAlpha.FadeFrom), accent)),
            topLeft = Offset(start, 0f),
            size = Size(w, size.height),
            cornerRadius = CornerRadius(r),
        )
    }
}
