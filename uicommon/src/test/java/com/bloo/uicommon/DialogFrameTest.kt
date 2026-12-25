package com.bloo.uicommon

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DialogFrameTest {
    @Test
    fun smallWindowsGiveADialogAllOfThem() {
        listOf(240 to 320, 344 to 320, 640 to 320, 300 to 300, 280 to 800).forEach { (w, h) ->
            assertTrue("${w}x$h", isTinyWindow(w.dp, h.dp))
        }
    }

    @Test
    fun ordinaryWindowsKeepABoundedCard() {
        listOf(320 to 640, 411 to 891, 1280 to 800).forEach { (w, h) -> assertFalse("${w}x$h", isTinyWindow(w.dp, h.dp)) }
    }
}
