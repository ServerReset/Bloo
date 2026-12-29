package com.bloo.uicommon

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow

@Composable
fun MetaChip(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: (() -> Unit)? = null) {
    // It stands on the page, so it is a small card. As floating glass, the car page's four chips each blurred and bent a backdrop that is
    // already smooth, on every scrolled frame: most of the page's slow frames on the owner's Pixel.
    GlassCard(
        modifier.then(if (onClick != null) Modifier.clip(PillShape).clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick) else Modifier),
        shape = PillShape,
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.padding(horizontal = GapRow, vertical = GapHairline), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                com.bloo.uicommon.BlooIcon(icon, size = com.bloo.uicommon.IconSize.Chip)
                Spacer(Modifier.width(GapHairline))
            }
            DsText(text, role = DsTextRole.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * The tinted sibling of [MetaChip]: a pill for a LIVE status readout whose colour carries meaning
 * (AutoLock's detection state, [SettingsHeroCard]'s update-check result).
 */
@Composable
fun StatusChip(text: String, tint: Color, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    StatusChip(tint = tint, modifier = modifier, icon = icon) { DsText(text) }
}

/**
 * [StatusChip] with the label as a slot, for callers that animate the text itself. Style and tint
 * are applied through LocalContentColor / LocalTextStyle so they match a static chip.
 */
@Composable
fun StatusChip(tint: Color, modifier: Modifier = Modifier, icon: ImageVector? = null, label: @Composable () -> Unit) {
    Row(
        modifier
            .clip(PillShape)
            .background(tint.copy(alpha = com.bloo.uicommon.BlooAlpha.BadgeFill))
            .padding(horizontal = GapGroup, vertical = GapRow),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            com.bloo.uicommon.BlooIcon(icon, size = com.bloo.uicommon.IconSize.Inline, tint = tint)
            Spacer(Modifier.width(GapRow))
        }
        CompositionLocalProvider(
            LocalContentColor provides tint,
            LocalTextStyle provides
                MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        ) {
            label()
        }
    }
}

/**
 * The "there's something new" dot on the top-end corner of update cards ([SettingsHeroCard],
 * [UpdateAvailableTile]), applied via [Modifier.updateAvailableBadge]. A plain dot, not a count.
 */
