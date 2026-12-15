package com.bloo.bluelink.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.bloo.uicommon.BandLuma
import com.bloo.uicommon.lerpBand
import com.bloo.uicommon.readableOn
import com.bloo.uicommon.surfaceBand

/*
 * The hero's text colour follows the photo: the shared readable-content protocol (LocalBackdropBand, readableOn, legible -- in
 * :uicommon) is fed the bands this hero measures, and these are the hero-specific colours on top of it.
 */

/**
 * The hero title's colour at morph step [t] (0 plain card, 1 photo): its on-photo tone, kept readable against the band the card
 * shows at that step -- the plain surface blending into the top of the photo under its scrim.
 */
@Composable
internal fun heroTitleColor(tone: HeroPhotoTone, t: Float): Color {
    val scheme = MaterialTheme.colorScheme
    val base = lerp(scheme.onSurface, heroTitleOnPhoto(tone), t)
    val top = tone.top ?: return base
    return base.readableOn(lerpBand(surfaceBand(scheme.surface), top.behind, t))
}

/** The backdrop the hero's readout sits on at morph step [t]: the plain surface blending into the bottom of the photo under its scrim; null before the photo is measured. */
@Composable
internal fun heroReadoutBand(tone: HeroPhotoTone, t: Float): BandLuma? =
    tone.bottom?.let { lerpBand(surfaceBand(MaterialTheme.colorScheme.surface), it.behind, t) }

/** The hero readout's colour at morph step [t], kept readable on its band. */
@Composable
internal fun heroReadoutColor(tone: HeroPhotoTone, t: Float): Color {
    val base = lerp(MaterialTheme.colorScheme.onSurface, heroReadoutOnPhoto(tone), t)
    return heroReadoutBand(tone, t)?.let { base.readableOn(it) } ?: base
}
