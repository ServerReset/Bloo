package com.bloo.bluelink.ui

import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.layout.Layout
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import com.bloo.uicommon.BlooSize
import com.bloo.uicommon.GapRow

/*
 * Pull to refresh, as part of the page. Only the disc floats. The page makes room for it from inside its own scroll: what is on the
 * page moves down by the pull, the lockup sits in the room that opens, and all of it scrolls away like anything else. Nothing moves
 * the scrolling window itself, which would cut the page off along its top edge.
 */

/** The pull as the page under it sees it. Both are read in layout or draw, so a pull recomposes nothing. */
internal class PagePull(
    /** How far the page has made way, in px. */
    val push: () -> Float,
    /** Where the lockup's top sits on screen, in px, and how visible it is. */
    val lockupTop: () -> Float,
    val lockupAlpha: () -> Float,
)

internal val LocalPagePull = compositionLocalOf<PagePull?> { null }

/** For the content of a scroll (after `verticalScroll` in the chain): moves it down by the pull. */
@Composable
internal fun Modifier.pullPage(): Modifier {
    val pull = LocalPagePull.current ?: return this
    return graphicsLayer { translationY = pull.push() }
}

/**
 * The lockup, lying on a page moved by [pullPage]: it takes no room, and is placed back from this node so that it sits beside the disc.
 * [nodeTop] is how far down the screen this node is when the page is at rest.
 */
@Composable
internal fun PullLockup(nodeTop: Dp, modifier: Modifier = Modifier) {
    val pull = LocalPagePull.current ?: return
    if (!rememberAfterFirstFrame()) return
    Box(
        modifier.fillMaxWidth().layout { measurable, constraints ->
            val lockup = measurable.measure(constraints.copy(minHeight = 0))
            // No room of its own; where a parent insists on a height it takes that and still draws from the top.
            layout(lockup.width, constraints.minHeight) {
                lockup.placeWithLayer(0, 0) {
                    translationY = pull.lockupTop() - pull.push() - nodeTop.toPx()
                    alpha = pull.lockupAlpha()
                }
            }
        },
    ) { BrandLockup() }
}

/**
 * For a lazy list's leading spacer: [rest] tall, growing by the pull, with the lockup in the room that opens. A lazy list keeps its
 * place by item, so nothing jumps when the room closes further up.
 */
@Composable
internal fun PullRoom(rest: Dp) {
    val pull = LocalPagePull.current
    val ready = rememberAfterFirstFrame()
    Layout(content = { if (ready && pull != null) BrandLockup() }, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
        val height = rest.roundToPx() + (pull?.push?.invoke() ?: 0f).toInt()
        val lockup = measurables.firstOrNull()?.measure(constraints.copy(minHeight = 0))
        layout(constraints.maxWidth, height) {
            lockup?.placeWithLayer(0, 0) {
                translationY = pull?.lockupTop?.invoke() ?: 0f
                alpha = pull?.lockupAlpha?.invoke() ?: 0f
            }
        }
    }
}

/**
 * False while the page is first built, true from the next frame: the lockup is then neither part of the page's own first frame nor
 * built in the middle of the first pull, where the work showed as a slow frame.
 */
@Composable
private fun rememberAfterFirstFrame(): Boolean {
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        ready = true
    }
    return ready
}

/** The logo and name to the disc's left and the build to its right. */
@Composable
private fun BrandLockup() {
    Row(Modifier.fillMaxWidth().height(BlooSize.IndicatorSize), verticalAlignment = Alignment.CenterVertically) {
        // Equal-weight sides keep the disc's gap exactly in the middle.
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(GapRow)) {
                com.bloo.uicommon.BlooLogo(size = BlooSize.BrandLockupLogoSize, alive = false)
                com.bloo.uicommon.DsText("Bloo", role = com.bloo.uicommon.DsTextRole.Title, maxLines = 1)
            }
        }
        Spacer(Modifier.width(BlooSize.IndicatorSize))
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            com.bloo.uicommon.DsText(com.bloo.bluelink.BuildConfig.VERSION_NAME, role = com.bloo.uicommon.DsTextRole.Secondary, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
