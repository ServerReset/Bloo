package com.bloo.bluelink.wear.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.wear.compose.material3.LocalContentColor
import androidx.wear.compose.material3.LocalTextConfiguration
import androidx.wear.compose.material3.LocalTextStyle
import com.bloo.uicommon.rememberSlotRoll

/** The watch's text: Wear's own, with the phone's slot-machine roll when it changes (see SlotRoll). */
@Composable
internal fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = LocalTextConfiguration.current.textAlign,
    overflow: TextOverflow = LocalTextConfiguration.current.overflow,
    maxLines: Int = LocalTextConfiguration.current.maxLines,
    style: TextStyle = LocalTextStyle.current,
) {
    val slot = rememberSlotRoll(color.takeIf { it.isSpecified } ?: style.color.takeIf { it.isSpecified } ?: LocalContentColor.current)
    androidx.wear.compose.material3.Text(
        text, modifier.then(slot.modifier), color = color, fontWeight = fontWeight, textAlign = textAlign, overflow = overflow,
        maxLines = maxLines, onTextLayout = slot.onLayout, style = style,
    )
}
