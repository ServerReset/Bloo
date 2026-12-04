package com.bloo.uicommon

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Every size a badge comes in: its disc and its glyph, so the same kind of badge is the same size everywhere. */
enum class BadgeSize(val disc: Dp, val glyph: Dp) {
    /** Inside a pill or a small preview card. */
    Small(28.dp, 16.dp),

    /** Beside a toast's or a compact row's text. */
    Medium(36.dp, 18.dp),

    /** A row's or a card's badge (the default). */
    Standard(40.dp, 20.dp),

    /** The head of a page or a watch screen. */
    Large(44.dp, 24.dp),

    /** The one badge of an empty or a welcome state. */
    Hero(48.dp, 24.dp),
}

/** An [IconBadge] at one of the [BadgeSize] steps. */
@Composable
fun IconBadge(
    icon: ImageVector,
    tint: Color,
    badge: BadgeSize,
    modifier: Modifier = Modifier,
    containerColor: Color = tint.copy(alpha = BlooAlpha.BadgeFill),
) = IconBadge(icon, tint, modifier, containerColor, size = badge.disc, iconSize = badge.glyph)

/** The circular tinted container an [IconBadge] draws into. */
@Composable
fun IconBadgeContainer(
    modifier: Modifier = Modifier,
    containerColor: Color,
    size: Dp = 40.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier.size(size).clip(CircleShape).background(containerColor),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * A single glyph in a tinted circle: the one badge for the phone's rows and cards and the watch's full-screen states.
 * [containerColor] defaults to a 14%-alpha tint of [tint]; pass a *Container role for the solid tonal look.
 */
@Composable
fun IconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    containerColor: Color = tint.copy(alpha = BlooAlpha.BadgeFill),
    size: Dp = 40.dp,
    iconSize: Dp = size * 0.5f,
) {
    IconBadgeContainer(modifier = modifier, containerColor = containerColor, size = size) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}
