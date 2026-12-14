package com.bloo.uicommon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import dev.chrisbanes.haze.HazeState

/** The pill every search result is drawn in: rounded enough to read as a pill, with room for a control inside. */
val SearchPillShape = RoundedCornerShape(com.bloo.uicommon.BlooShape.SearchPill)

/** One glass pill. The page behind search is already frosted, so a pill is a near-solid glass with an edge and a shadow, not a second refraction. */
@Composable
fun SearchGlassPill(
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null,
    content: @Composable () -> Unit,
) {
    val blurred = hazeState != null && canBlurBackdrops()
    GlassSurface(
        shape = SearchPillShape,
        modifier = modifier.fillMaxWidth(),
        hazeState = hazeState,
        tint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (blurred) com.bloo.uicommon.BlooGlass.SearchPillTint else com.bloo.uicommon.BlooGlass.SearchSolidTint),
        onClick = onClick,
        contentDescription = contentDescription,
        contentAlignment = Alignment.CenterStart,
        content = content,
    )
}

/** The inside of a pill: an optional round icon, then the text [content] taking the width, then an optional [trailing] mark. */
@Composable
fun DsPillBody(
    icon: ImageVector?,
    tint: Color,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = GapSection, vertical = GapGroup), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            IconBadge(icon, tint = tint, badge = com.bloo.uicommon.BadgeSize.Standard)
            Spacer(Modifier.width(GapGroup))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(GapHairline), content = content)
        trailing?.invoke()
    }
}

