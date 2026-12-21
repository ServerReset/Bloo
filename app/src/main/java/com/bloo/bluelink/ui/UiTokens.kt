package com.bloo.bluelink.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * The phone UI's shared design vocabulary: the sizes, colours and motion that more than one screen
 * must agree on. `internal` because Kotlin's top-level `private` is file-scoped.
 *
 * The tokens themselves live in uicommon (BlooSize/BlooShape/BlooValues) and shared (BlooColors) so
 * the phone and the watch read one palette; screens reference those directly. What remains here is
 * the phone-only hero-on-photo text choice, which depends on the app's theme state.
 */

/**
 * Text and icons drawn on the hero card, which is always the OPPOSITE tone of the theme (a dark card in
 * the light theme, a light card in the dark theme), so its text is the opposite of the surface's own.
 */
@Composable
internal fun heroOnPhoto(): Color = if (appIsDarkTheme()) Color(com.bloo.bluelink.data.BlooColors.heroDarkText) else Color(com.bloo.bluelink.data.BlooColors.heroLightText)
