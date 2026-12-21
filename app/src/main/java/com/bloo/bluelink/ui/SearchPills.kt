package com.bloo.bluelink.ui


import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole

import com.bloo.uicommon.GlassSurface




import androidx.compose.animation.core.Spring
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.bloo.uicommon.bounceSpring
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.IconBadge
import com.bloo.uicommon.canBlurBackdrops
import com.bloo.uicommon.LocalReduceMotion
import dev.chrisbanes.haze.HazeState
import com.bloo.uicommon.ExpressiveShapes

/*
 * The search results' look: every result is its own floating glass pill, on a page that is frosted uniformly behind them. The pieces
 * are the app's standard ones (GlassSurface, IconBadge, the text roles); this file only fixes how they are used for search, so the
 * results, the suggestions and the AI cards all share one pill.
 */



/**
 * A piece of the app's own UI, lifted out and floating: a bigger, livelier glass than an ordinary result (the glass refracts), tagged
 * with where it was lifted from, . It springs up into place when it arrives
 * (peeling off the page), and a person who has asked for less motion gets it already in place.
 */
@Composable
internal fun LiftedPiece(
    origin: String,
    icon: ImageVector,
    key: Any,
    hazeState: HazeState?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reduce = LocalReduceMotion.current
    val lift = remember(key) { androidx.compose.animation.core.Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(key) {
        if (!reduce) lift.animateTo(1f, bounceSpring(stiffness = Spring.StiffnessLow))
    }
    // No resting angle: pieces used to sit a hash-picked degree or two askew, which read as a rendering bug.
    val tilt = 0f
    val blurred = hazeState != null && canBlurBackdrops()
    GlassSurface(
        shape = ExpressiveShapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                val t = lift.value
                val rest = 1f - t
                translationY = rest * com.bloo.uicommon.BlooSize.MicroGap36.toPx()
                scaleX = com.bloo.uicommon.MotionPillRestScale + com.bloo.uicommon.MotionPillGrowDelta * t
                scaleY = com.bloo.uicommon.MotionPillRestScale + com.bloo.uicommon.MotionPillGrowDelta * t
                rotationZ = tilt + rest * -4f
                alpha = minOf(1f, t * 1.6f)
            },
        hazeState = hazeState,
        tint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (blurred) com.bloo.uicommon.BlooGlass.SearchPanelTint else com.bloo.uicommon.BlooGlass.SearchSolidTint),
        contentAlignment = Alignment.TopStart,
    ) {
        Column(Modifier.fillMaxWidth().padding(GapSection), verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon, tint = MaterialTheme.colorScheme.primary, badge = com.bloo.uicommon.BadgeSize.Small)
                Spacer(Modifier.width(GapRow))
                DsText(origin, role = DsTextRole.Subtle)
            }
            content()
        }
    }
}
