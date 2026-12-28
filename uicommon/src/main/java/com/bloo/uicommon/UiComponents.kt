package com.bloo.uicommon


import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Small shared composables built on UiTokens: text styles, icon badges, dividers, and
 * padding/no-ripple Modifiers.
 */

// ---- Common Composable Helpers -----------------------------------------------

/**
 * A pebble body that needs live status: shows [content] with it once there is one, else the loading
 * or empty line.
 */
@Composable
fun <T : Any> PebbleStatusGate(status: T?, refreshing: Boolean, loadingText: String, emptyText: String, content: @Composable (T) -> Unit) {
    when {
        status != null -> content(status)
        refreshing -> SecondaryText(loadingText)
        else -> SecondaryText(emptyText)
    }
}

/**
 * An [IconBadge] leading a title + optional muted subtitle, text column filling the row. [trailing]
 * is an optional slot after the text (chevron, switch, status chip).
 */
@Composable
fun IconLeadRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    containerColor: Color = tint.copy(alpha = com.bloo.uicommon.BlooAlpha.BadgeFill),
    badgeSize: Dp = BadgeSize.Standard.disc,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    trailing: @Composable (() -> Unit)? = null,
) {
    // A window only a few words wide (large text on a small or zoomed screen): beside the badge the words broke mid-letter, so the
    // badge takes its own line and the words the whole width.
    if (roomForTextIsNarrow()) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapRow)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IconBadge(icon, tint, containerColor = containerColor, size = badgeSize)
                trailing?.invoke()
            }
            TitleSubtitle(
                title, subtitle, Modifier.fillMaxWidth(),
                titleColor = titleColor, titleWeight = FontWeight.Bold, subtitleColor = secondaryTextColor(),
            )
        }
    } else Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GapGroup),
    ) {
        IconBadge(icon, tint, containerColor = containerColor, size = badgeSize)
        TitleSubtitle(
            title, subtitle, Modifier.weight(1f),
            titleColor = titleColor, titleWeight = FontWeight.Bold, subtitleColor = secondaryTextColor(),
        )
        trailing?.invoke()
    }
}

/**
 * Whether text should give way to symbols (see [compactText]): very large text, a very large display size, or a flip phone's cover
 * screen. A phone or tablet at ordinary settings never is.
 */
@Composable
fun roomForTextIsNarrow(): Boolean {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val window = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val stable = android.util.DisplayMetrics.DENSITY_DEVICE_STABLE
    val configured = androidx.compose.ui.platform.LocalConfiguration.current.densityDpi
    // How far the user's "display size" has blown the screen up from the size the device is built for.
    val zoom = LocalDisplayZoom.current ?: if (stable > 0 && configured > 0) configured.toFloat() / stable else 1f
    return with(density) { compactText(window.width.toDp().value, window.height.toDp().value, density.fontScale, zoom) }
}

/** Whether height is what is scarce: a cover screen, a phone on its side, a zoomed display. Or text is [roomForTextIsNarrow]. */
@Composable
fun roomIsShort(): Boolean {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val height = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height
    return roomForTextIsNarrow() || (height > 0 && with(density) { height.toDp() } < 480.dp)
}

/** The rule behind [roomForTextIsNarrow], on plain numbers so it can be pinned by a test. */
fun compactText(widthDp: Float, heightDp: Float, fontScale: Float, zoom: Float): Boolean {
    if (widthDp <= 0f) return false
    // Under about 230 dp of default-sized text across: too few words to share a line with anything.
    if (widthDp < 230f * fontScale) return true
    // A display size turned well up, on a phone-sized window.
    if (zoom >= 1.25f && widthDp < 340f * fontScale) return true
    // A flip phone's cover screen: small both ways.
    return widthDp < 440f && heightDp < 440f
}

/** The display-size zoom to use instead of the device's own: set by renders, which have no real device. */
val LocalDisplayZoom = androidx.compose.runtime.compositionLocalOf<Float?> { null }

/**
 * `Modifier.clickable` with no ripple and a fresh interaction source, for full-bleed scrims and
 * tap-swallowing surfaces.
 */
@Composable
fun Modifier.noRippleClickable(onClickLabel: String? = null, onClick: () -> Unit): Modifier =
    clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClickLabel = onClickLabel,
        onClick = onClick,
    )

/**
 * Tappable modifier for non-[MorphButton] controls: [noRippleClickable] plus the shared click
 * haptic. Deliberately does NOT block the page swipe: a finger that lands here and then moves
 * sideways is swiping the page, not tapping the control, and the only way to tell those apart is to
 * let the drag reach the pager. A real tap never exceeds the touch slop, so the tap still wins.
 */
@Composable
fun Modifier.hapticClickable(onClickLabel: String? = null, onClick: () -> Unit): Modifier {
    val haptics = LocalHaptics.current
    val source = remember { MutableInteractionSource() }
    return clickable(interactionSource = source, indication = null, onClickLabel = onClickLabel) { haptics?.click(); onClick() }
}

