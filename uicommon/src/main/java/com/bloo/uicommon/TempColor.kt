package com.bloo.uicommon

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.bloo.bluelink.data.BlooColors

/**
 * Maps a climate setpoint (default 62-82°F) to a blue -> green -> warm-red accent for the temperature
 * slider, using [BlooColors]' cool/tempMid/tempHot as the canonical stops for phone and watch.
 */
@Composable
fun tempColor(tempF: Int, rangeStart: Float = 62f, rangeEnd: Float = 82f): Color {
    val animated by animateColorAsState(
        targetValue = tempColorAt(tempF, rangeStart, rangeEnd),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "tempColor",
    )
    return animated
}

/**
 * The setpoint's colour on the ramp before it is animated: [BlooColors]' cool at [rangeStart], its mid in
 * the middle and its hot at [rangeEnd], clamped outside. Pure, so the stops are testable.
 */
fun tempColorAt(tempF: Int, rangeStart: Float = 62f, rangeEnd: Float = 82f): Color {
    val t = ((tempF - rangeStart) / (rangeEnd - rangeStart)).coerceIn(0f, 1f)
    val cool = Color(BlooColors.cool)
    val mid = Color(BlooColors.tempMid)
    val warm = Color(BlooColors.tempHot)
    return if (t < MotionMidpoint) lerp(cool, mid, t * 2f) else lerp(mid, warm, (t - MotionMidpoint) * 2f)
}
