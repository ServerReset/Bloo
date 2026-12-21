package com.bloo.bluelink.wear

import com.bloo.uicommon.SectionGap
import com.bloo.uicommon.fitRound
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnScope
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.TimeText
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height

/*
 * THE WATCH'S SCREEN SCAFFOLDS. Every screen on the watch is a WearListScreen (or a full-screen state),
 * and its content is Wear Compose Material3's own components -- Button, SwitchButton, RadioButton,
 * ListHeader, Text, Card -- so the watch has no private component vocabulary to drift.
 *
 *   Screens   WearListScreen (scrolling, clock on top)   WearMessageScreen / WearConfirmScreen (full-screen states)
 *             WearBackable (a layer that peels off with back or a swipe)
 */

/*
 * The watch's reusable screens. Every scrolling screen is a [WearListScreen], so the clock, scroll indicator,
 * round padding and "each element fits on its own" rule are written once.
 */

/**
 * A scrolling screen for the round display: the clock on top (always showing, even while the list scrolls), a vertical list whose rows each fit the curve on
 * their own ([fitRound]), padded so the first and last row clear the bezel. [content] adds the rows.
 */
@Composable
fun WearListScreen(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(vertical = com.bloo.uicommon.BlooSize.WearListVerticalPad),
    content: TransformingLazyColumnScope.() -> Unit,
) {
    val listState = rememberTransformingLazyColumnState()
    // No scroll state handed to the scaffold: it would hide the clock while the list moves. The clock stays on top, always.
    ScreenScaffold(timeText = { TimeText() }, modifier = modifier) {
        // From the top, under the clock: a scaling list centres its items, which pushed a tall section's heading up under the time.
        // This one still turns with the crown or bezel.
        // The transforming list auto-centres content shorter than the viewport and ignores the
        // top/bottom content padding while doing so, which tucked the status page's first line
        // under the clock. Spacers as first/last items carry the same air through the list itself.
        val topPad = contentPadding.calculateTopPadding()
        val bottomPad = contentPadding.calculateBottomPadding()
        TransformingLazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            // Air between the sections, so one group does not run into the next.
            verticalArrangement = Arrangement.spacedBy(SectionGap),
            contentPadding = PaddingValues(top = 0.dp, bottom = 0.dp),
            content = {
                item(key = "wear-list-top-pad") { Spacer(Modifier.height(topPad)) }
                content()
                item(key = "wear-list-bottom-pad") { Spacer(Modifier.height(bottomPad)) }
            },
        )
    }
}

/**
 * Side margin and row/section gaps of the lists, in the phone's own spacing tokens.
 */

/**
 * A screen backed out of with back or a swipe right, both calling [onBack]; each swipe peels one layer. The
 * swipe is read here because the system's would close the whole app.
 */
@Composable
internal fun WearBackable(onBack: () -> Unit, content: @Composable () -> Unit) {
    BackHandler(onBack = onBack)
    val current = androidx.compose.runtime.rememberUpdatedState(onBack)
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            var travelled = 0f
            detectHorizontalDragGestures(
                onDragStart = { travelled = 0f },
                onDragEnd = { if (travelled > size.width * 0.3f) current.value() },
                onDragCancel = { travelled = 0f },
                onHorizontalDrag = { _, delta -> travelled += delta },
            )
        },
    ) { content() }
}
