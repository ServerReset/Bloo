package com.bloo.uicommon

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The spinner's size inside the disc. */
private val SpinnerDp = BlooSize.SpinnerDp

/**
 * The pull-to-refresh disc, shared by phone and watch: drops in as the pull grows, settles at [restPx],
 * stretches resisted past the arm point, and holds with the spinner while [active]. Each app supplies
 * the disc's material via [surface].
 *
 * @param pull 0 at rest, 1 at the point a release arms a refresh, past 1 while the pull is resisted (see [pullFingerPosition]).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PullRefreshDisc(
    pull: Float,
    active: Boolean,
    restPx: Float,
    size: Dp,
    modifier: Modifier = Modifier,
    showBrandLockup: Boolean = true,
    surface: @Composable (Modifier, @Composable () -> Unit) -> Unit,
) {
    // Driven 1:1 by the finger while pulling (a spring lag reads as disconnected); only refreshing and the retract spring.
    val finger = pullFingerPosition(pull)
    val refreshSpring = remember { Animatable(0f) }
    // True only while the disc springs away after a refresh lands, so the retract is this spring rather than the pull's own zero-ing.
    var retracting by remember { mutableStateOf(false) }
    LaunchedEffect(active) {
        if (active) {
            retracting = false
            // Continue from where the finger left the disc, including an over-pull, so it springs onto the rest point.
            if (refreshSpring.value < MotionVisibleEpsilon) refreshSpring.snapTo(finger)
            refreshSpring.animateTo(1f, bounceSpring(stiffness = Spring.StiffnessLow))
        } else if (refreshSpring.value > MotionVisibleEpsilon) {
            retracting = true
            refreshSpring.animateTo(0f, spring(dampingRatio = SoftDamping, stiffness = Spring.StiffnessMediumLow))
            retracting = false
        }
    }
    // While a refresh is in flight, or the disc is springing away, the spring owns the disc; otherwise it follows the finger.
    val t = if (active || retracting) refreshSpring.value else finger
    val over = (pull - 1f).coerceAtLeast(0f)
    val liveStretch = over / (1f + over)
    val releaseStretch by animateFloatAsState(
        if (active || retracting) 0f else liveStretch,
        spring(dampingRatio = WobbleDamping, stiffness = Spring.StiffnessMedium),
        label = "refreshStretch",
    )
    val stretch = if (active || retracting) releaseStretch else liveStretch
    if (t <= MotionVisibleEpsilon) return

    val sizePx = with(LocalDensity.current) { size.toPx() }
    val discY = -sizePx + t * (sizePx + restPx)
    Box(modifier.fillMaxSize()) {
        surface(
            Modifier.align(Alignment.TopCenter).size(size).graphicsLayer {
                // Drops from off the top edge as the pull grows, and lands at the rest point.
                translationY = discY
                // Past the arm point the disc stretches downward, then springs back on release.
                transformOrigin = TransformOrigin(0.5f, 0f)
                scaleY = 1f + 0.45f * stretch
            },
        ) {
            if (active || retracting) {
                LoadingIndicator(Modifier.size(SpinnerDp))
            } else {
                // While pulling, the expressive spinner's own progress follows the pull exactly.
                LoadingIndicator(progress = { pull.coerceIn(0f, 1f) }, modifier = Modifier.size(SpinnerDp))
            }
        }
        // The brand lockup sits on the background under the disc, in the space the pull opens: mark left, wordmark
        // right, fading in only near the arm point so it never ghosts ahead of the disc.
        val wordAlpha = if (active || retracting) t.coerceIn(0f, 1f) else ((pull - 0.55f) / 0.45f).coerceIn(0f, 1f)
        if (showBrandLockup && wordAlpha > MotionVisibleEpsilon) {
            val gapPx = with(LocalDensity.current) { GapHairline.toPx() }
            androidx.compose.foundation.layout.Row(
                Modifier.align(Alignment.TopCenter).graphicsLayer {
                    translationY = discY + sizePx + gapPx
                    alpha = wordAlpha
                },
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(GapRow),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BlooLogo(size = BlooSize.PullLogoSize, alive = false)
                DsText("Bloo", role = DsTextRole.Secondary, weight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1)
            }
        }
    }
}
