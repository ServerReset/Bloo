package com.bloo.bluelink.wear

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.RevealText
import androidx.compose.animation.core.Spring
import androidx.compose.ui.platform.LocalDensity
import com.bloo.bluelink.data.BlooColors
import com.bloo.uicommon.AnimatedValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.Arrangement

/**
 * The centre of the face: the value (charge, fuel or lock state), the car's [state] under it, and its name, or briefly
 * what just happened ([status]). Gives under a finger ([pressed]); holding is handled by the grid.
 */
@Composable
fun WearFaceHub(
    value: String,
    caption: String,
    tint: Color,
    size: Dp,
    state: String = "",
    /** The car's range: a large face has the room to say it under the value. */
    range: String? = null,
    status: FaceStatus? = null,
    pressed: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    // The hub gives a little under a finger and springs back: less than it did, so the centre reads as steady.
    val press by animateFloatAsState(if (pressed) com.bloo.uicommon.MotionPressScale else 1f, spring(dampingRatio = com.bloo.uicommon.SettleDamping, stiffness = Spring.StiffnessMedium), label = "hubPress")
    Box(
        Modifier.size(size)
            .graphicsLayer { scaleX = press; scaleY = press }
            .clip(CircleShape)
            .background(scheme.background)
            // The text keeps clear of the circle's curve: the value and its lines sit inside the middle of the hub.
            .padding(horizontal = size * 0.12f, vertical = com.bloo.uicommon.GapHairline),
        contentAlignment = Alignment.Center,
    ) {
        // The value and its lines are one centred stack, so two state lines can't grow up into the value.
        // A really small hub keeps one state line: a second one was clipped by the circle there.
        // The range takes the room a second state line would: the lock state is under its own quarter, so the hub keeps the one line.
        val rangeLine = range?.takeIf { status == null && size >= LargeHub }
        val maxStateLines = if (size < 58.dp || rangeLine != null) 1 else 2
        val stateLines = if (status == null) listOfNotNull(rangeLine) + state.split(" · ").filter { it.isNotBlank() }.take(maxStateLines) else emptyList()
        val lineCount = stateLines.size + if ((status?.text ?: caption).isNotBlank()) 1 else 0
        // With two or more lines under it the value takes a little less of the hub, so the whole stack fits inside the circle.
        val valueShare = when {
            lineCount >= 3 -> if (size >= LargeHub) 0.27f else 0.24f
            lineCount == 2 -> 0.30f
            else -> 0.36f
        }
        // The stack's lines keep a gap that scales with the hub: at 213 dp and up the state line and the caption touched.
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(size * HubLineGapShare)) {
            AnimatedValue(
                value = value,
                style = TextStyle(
                    fontWeight = FontWeight.Bold,
                    // The hero figure is set in the classical serif when the phone's Classic headings are on.
                    fontFamily = if (LocalHeroSerif.current) FontFamily.Serif else null,
                    color = tint,
                    textAlign = TextAlign.Center,
                    // A reading with digits ("72%", "214 mi") keeps left-to-right order inside an RTL
                    // layout: as RTL text the trailing percent sign jumped to the front ("%72").
                    textDirection = if (value.any { it.isDigit() }) androidx.compose.ui.text.style.TextDirection.Ltr
                        else androidx.compose.ui.text.style.TextDirection.Content,
                    // Dp-sized text: the hub is a fixed circle, so the value must not grow with the font setting.
                    // A long value ("Unlocked") shrinks to fit rather than breaking mid-word.
                    fontSize = with(LocalDensity.current) {
                        val base = (size.value * valueShare).coerceIn(18f, 40f)
                        (if (value.length > 4) (base * 4.5f / value.length).coerceAtLeast(12f) else base).dp.toSp()
                    },
                ),
                reduceMotion = false,
            )
            // One short line per part of the state ("Parked", then "Locked"), so no line is wider than the hub.
            stateLines.forEach { HubLine(it, scheme.onSurface, size) }
            val line = status?.text ?: caption
            if (line.isNotBlank()) {
                HubLine(
                    line,
                    when {
                        status == null -> scheme.onSurfaceVariant
                        status.error -> scheme.error
                        else -> scheme.primary
                    },
                    size,
                )
            }
        }
    }
}

/** The hub of a face about 225dp across or more: tall enough for the range and both state lines. */
private val LargeHub = 74.dp

/** The gap between the hub's lines, as a share of the hub's width. */
private const val HubLineGapShare = 0.03f

/**
 * One line under the hub's value, sized as a share of the hub and shrunk for a long line so it never wraps.
 */
@Composable
private fun HubLine(text: String, color: Color, hubSize: Dp) {
    val base = (hubSize.value * 0.15f).coerceIn(10f, 14f)
    // Shrink a longer line so it stays whole: "Unlocked" was cut at the hub's edge at full size.
    val fit = if (text.length > 8) base * 8f / text.length else base
    RevealText(
        text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = with(LocalDensity.current) { fit.coerceAtLeast(8f).dp.toSp() },
            // Dp-sized like the text: the style's own sp line height grew with the font setting and pushed the last line
            // out of the circle.
            lineHeight = with(LocalDensity.current) { (fit.coerceAtLeast(8f) * 1.25f).dp.toSp() },
            fontWeight = FontWeight.Medium,
            // A line with digits ("181 mi") keeps its order in an RTL layout, as the value does above.
            textDirection = if (text.any { it.isDigit() }) androidx.compose.ui.text.style.TextDirection.Ltr
                else androidx.compose.ui.text.style.TextDirection.Content,
        ),
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        overflow = androidx.compose.ui.text.style.TextOverflow.Clip,
        // The hub's width inside its side padding (12% each side): the lines sit in the middle of the hub now, where the circle is widest.
        // Each line takes the same slot in every script: Arabic's taller font metrics pushed the third one out of the circle.
        modifier = Modifier.width(hubSize * 0.76f).height((fit.coerceAtLeast(8f) * 1.25f).dp).wrapContentHeight(unbounded = true),
    )
}

/** A moment's line in the hub, in place of the car's name: what just happened, or why to doubt the reading. */
data class FaceStatus(val text: String, val error: Boolean = false)

/** The ring's colour from the level: the shared [BlooColors.levelColor] rule, as a Compose colour. */
fun faceTint(percent: Int?, charging: Boolean, fallback: Color): Color =
    Color(BlooColors.levelColor(percent, charging, fallback.toArgb()))
