package com.bloo.uicommon

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/** While [enabled], takes every touch that reaches this node, so nothing under it gets one. */
fun Modifier.consumeAllTouches(enabled: Boolean): Modifier =
    if (!enabled) this else pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent().changes.forEach { it.consume() }
        }
    }
