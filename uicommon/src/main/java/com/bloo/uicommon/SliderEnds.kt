package com.bloo.uicommon

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/**
 * What each end of a slider means, under it: [start] at the left and [end] at the right, in the secondary text style. A null end
 * fades away (a one-way seat has only its own end), and the other keeps its place. Colours default to the muted text colour.
 */
@Composable
fun SliderEnds(
    start: String?,
    end: String?,
    modifier: Modifier = Modifier,
    startColor: Color = Color.Unspecified,
    endColor: Color = Color.Unspecified,
) {
    // Half each, so two long words never run into one another at large text; each wraps in its half.
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(GapRow)) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            androidx.compose.animation.AnimatedVisibility(start != null, enter = fadeIn(), exit = fadeOut()) {
                RevealText(start.orEmpty(), style = SecondaryTextStyle(), color = startColor.takeOrElse { secondaryTextColor() }, maxLines = 2)
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            androidx.compose.animation.AnimatedVisibility(end != null, enter = fadeIn(), exit = fadeOut()) {
                RevealText(end.orEmpty(), style = SecondaryTextStyle(), color = endColor.takeOrElse { secondaryTextColor() }, maxLines = 2)
            }
        }
    }
}

@Composable
private inline fun Color.takeOrElse(block: @Composable () -> Color): Color = if (this == Color.Unspecified) block() else this
