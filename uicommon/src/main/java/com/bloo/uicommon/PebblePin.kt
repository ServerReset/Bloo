package com.bloo.uicommon

import androidx.compose.runtime.compositionLocalOf

/**
 * The pin control of the pebble being drawn, where the screen has a pinned slot: a button in its header that moves it there, or
 * back. [label] is what it does, for a screen reader. Null (the default) draws no button.
 */
class PebblePin(val pinned: Boolean, val label: String, val onToggle: () -> Unit)

val LocalPebblePin = compositionLocalOf<PebblePin?> { null }
