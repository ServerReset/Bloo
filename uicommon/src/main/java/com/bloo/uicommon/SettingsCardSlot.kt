package com.bloo.uicommon

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics

/**
 * The outer wrapper every top-level Settings pebble sits in: full width, inter-card gap and
 * TalkBack heading semantics. Shared with the single-car case in SettingsScreen.
 */
fun Modifier.settingsCardSlot(): Modifier =
    fillMaxWidth()
        .semantics { heading() }
