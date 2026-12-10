package com.bloo.bluelink.ui

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.data.HERO_PHOTO_SECTION

/**
 * The built-in pebble registrations. Each entry is the branch that used to live in SinglePebble's
 * `when`, moved here so a section is a declaration ("the AI pebble goes here") rather than a case
 * buried in a growing switch.
 */
internal fun registerCorePebbles() {
    registerDashboardPebbles()
    registerClimatePebbles()
    registerInfoPebbles()
}
