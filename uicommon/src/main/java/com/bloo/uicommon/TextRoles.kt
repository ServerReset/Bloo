package com.bloo.uicommon

import androidx.compose.material3.MaterialTheme
import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier

// THE two text roles, shared by the phone and the watch: every line of text is one of these, so a reader always knows what it is.

/**
 * The one style for "small text that is just there" (captions, labels): Medium weight, full-strength
 * onSurface for contrast on glass, and a soft surface-colour halo so it holds over the aurora.
 */
@Composable
fun secondaryTextStyle(): TextStyle {
    val base = MaterialTheme.typography.bodyMedium
    val shadow = secondaryTextShadow()
    // Remembered: this has over a hundred call sites.
    return remember(base, shadow) { base.copy(fontWeight = FontWeight.SemiBold, shadow = shadow) }
}

/**
 * THE two text roles: PRIMARY is what the line says (body large, medium, full contrast); SECONDARY is
 * what it is about (body medium, semi-bold, muted, with the halo). Figures are drawn by their own components.
 */
// The uppercase names read as the text roles they are; the lowercase forms are already
// taken (secondaryTextStyle in BlooValues).
@android.annotation.SuppressLint("ComposableNaming")
@Composable
fun PrimaryTextStyle(): TextStyle {
    val base = MaterialTheme.typography.bodyLarge
    return remember(base) { base.copy(fontWeight = FontWeight.Medium) }
}

@SuppressLint("ComposableNaming")
@Composable
fun SecondaryTextStyle(): TextStyle = secondaryTextStyle()

/** Secondary text's colour: onSurface, barely eased -- contrast, not a grey wash. */
@Composable
fun secondaryTextColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = BlooAlpha.SecondaryText)

/**
 * The halo behind secondary text: a blurred copy of the surface colour the text sits on, not a hard
 * shadow, so glyph edges lift off a busy background without a visible drop shadow.
 */
@Composable
fun secondaryTextShadow(): Shadow {
    val color = MaterialTheme.colorScheme.surface.copy(alpha = BlooAlpha.TextHalo)
    if (PerfOverrides.textHaloOff) return Shadow.None
    return remember(color) { Shadow(color = color, blurRadius = SecondaryHaloBlurPx) }
}

/** A decently strong halo, in device px (text shadows are not density-scaled). */
internal const val SecondaryHaloBlurPx = BlooGlass.TextHaloBlurPx

/** The PRIMARY role as text: what a line says, in the full text colour. */
@Composable
fun PrimaryText(
    text: String,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
) = RevealText(
    text,
    style = PrimaryTextStyle(),
    modifier = modifier,
    color = MaterialTheme.colorScheme.onSurface,
    maxLines = maxLines,
    overflow = overflow,
)

/** The SECONDARY role as text: what a line is about. Same as [BodySmallText]. */
@Composable
fun SecondaryText(text: String, modifier: Modifier = Modifier) = RevealText(text, style = SecondaryTextStyle(), modifier = modifier, color = secondaryTextColor())

/** A TITLE: what a card, a row or an entry is called, in the primary size, bold. The one way to set one. */
@Composable
fun TitleText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
    overflow: TextOverflow = TextOverflow.Clip,
) = RevealText(text, modifier, color = color, fontWeight = FontWeight.Bold, overflow = overflow, softWrap = softWrap, maxLines = maxLines, style = PrimaryTextStyle())

/** A LABEL: the name of a control or a figure beside its value, in the primary size, semi-bold, a step quieter than a title. */
@Composable
fun LabelText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
    overflow: TextOverflow = TextOverflow.Clip,
) = RevealText(text, modifier, color = color, fontWeight = FontWeight.SemiBold, overflow = overflow, softWrap = softWrap, maxLines = maxLines, style = PrimaryTextStyle())
