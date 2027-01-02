package com.bloo.uicommon

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable

/*
 * Where controls may go. Backgrounds and scrolling content still draw edge to edge; only controls take these, so a camera set into the
 * screen (a flip phone's cover screen has one in a bottom corner) never covers a button. On a phone whose camera sits inside the status
 * bar they equal the bars.
 */

/** The top edge for controls: the status bar, a pop-up window's caption (its drag handle), or a camera cutout reaching further down. */
val safeTopInsets: WindowInsets
    @Composable get() = WindowInsets.statusBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout)

/** The bottom edge for controls: the navigation bar, or a camera cutout reaching further up. */
val safeBottomInsets: WindowInsets
    @Composable get() = WindowInsets.navigationBars.union(WindowInsets.displayCutout)
