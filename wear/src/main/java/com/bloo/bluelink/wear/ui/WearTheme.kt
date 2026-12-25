package com.bloo.bluelink.wear

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.uicommon.LocalPowerPolicy
import com.bloo.uicommon.LocalReduceMotion
import com.bloo.bluelink.data.BlooColors
import com.bloo.bluelink.data.DeviceStatus
import com.bloo.uicommon.LocalIsDarkTheme
import com.bloo.uicommon.LocalSurfaceProfile
import com.bloo.uicommon.SurfaceProfile
import com.bloo.uicommon.blooTypography
import com.bloo.uicommon.ExpressiveShapes
import com.bloo.uicommon.reduceMotionCached

/** The watch theme: a dark, high-contrast scheme for a small AMOLED watch face. */
@Composable
internal fun WearTheme(content: @Composable () -> Unit) {
    // The phone's palette when it has sent one (a chosen palette, or Material You's from its wallpaper), else the brand's.
    val appContext = LocalContext.current
    remember(appContext) { WearAccent.load(appContext); WearGlass.load(appContext); WearType.load(appContext); WearClimateChoices.load(appContext); WearLanguage.load(appContext); appContext }
    val type by WearType.type.collectAsStateWithLifecycle()
    // The phone's typeface, with its classical headings: the same typography the phone sets its text with.
    val typography = remember(type) { blooTypography(type.font, type.classicHeadings) }
    val accent by WearAccent.accent.collectAsStateWithLifecycle()
    val primary = accent?.let { Color(it.primary) } ?: Color(BlooColors.brandAccent)
    val onPrimary = accent?.let { Color(it.onPrimary) } ?: com.bloo.uicommon.BlooPalette.Dark.onPrimary
    val scheme = remember(accent) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = com.bloo.uicommon.BlooPalette.Dark.primaryContainer,
            onPrimaryContainer = com.bloo.uicommon.BlooPalette.Dark.onPrimaryContainer,
            secondary = accent?.let { Color(it.secondary) } ?: com.bloo.uicommon.BlooPalette.WatchSecondary,
            tertiary = accent?.let { Color(it.tertiary) } ?: com.bloo.uicommon.BlooPalette.WatchTertiary,
            tertiaryContainer = com.bloo.uicommon.BlooPalette.Dark.tertiaryContainer,
            onTertiaryContainer = com.bloo.uicommon.BlooPalette.Dark.onTertiaryContainer,
            secondaryContainer = com.bloo.uicommon.BlooPalette.WatchSecondaryContainer,
            onSecondaryContainer = Color.White,
            surfaceContainer = com.bloo.uicommon.BlooPalette.WatchSurfaceContainer,
            surfaceContainerHigh = com.bloo.uicommon.BlooPalette.WatchSurfaceContainer,
            surfaceContainerHighest = com.bloo.uicommon.BlooPalette.WatchSurfaceContainer,
            surfaceVariant = com.bloo.uicommon.BlooPalette.WatchSurfaceContainer,
            outlineVariant = com.bloo.uicommon.BlooPalette.WatchSurfaceContainer,
            error = com.bloo.uicommon.BlooPalette.Dark.error,
            surface = Color.Black,
            onSurface = Color.White,
            onSurfaceVariant = Color.White.copy(alpha = com.bloo.uicommon.BlooAlpha.WearMutedText),
            background = Color.Black,
            onBackground = Color.White,
        )
    }
    // The same device-condition locals the phone provides, so the shared text entrance is off under reduce-motion and
    // battery saver here too.
    val context = LocalContext.current
    val reduceMotion = remember(context.contentResolver) { reduceMotionCached(context) }
    val policy by DeviceStatus.policy.collectAsStateWithLifecycle()
    CompositionLocalProvider(
        // Reduced effects (the system setting, Battery Saver, a hot watch, or the wearer's own switch) turn the motion off.
        LocalReduceMotion provides (reduceMotion || policy.lean),
        // Wear's own components (list morphing, swipe to dismiss) read their own local, which knows only the system setting.
        androidx.wear.compose.foundation.LocalReduceMotion provides (reduceMotion || policy.lean),
        // The watch theme is dark, and the shared tones need to know that.
        LocalIsDarkTheme provides true,
        // The phone's Classic headings decide the classical serif, for the hero text as for the headings.
        LocalHeroSerif provides type.classicHeadings,
        // The shared components lay themselves out for a round face: smaller switches, tighter rows, two lines of detail.
        LocalSurfaceProfile provides SurfaceProfile.ROUND,
        LocalPowerPolicy provides policy,
        com.bloo.uicommon.LocalPowerLean provides policy.lean,
        // RevealText uses the phone Material3's Text, whose default LocalContentColor is black (invisible here), so set it.
        androidx.compose.material3.LocalContentColor provides scheme.onBackground,
    ) {
        // The Wear OS theme under it too, so the platform's clock, indicators and edge button are Bloo-coloured --
        // and with the expressive motion scheme, so its own animations move like the rest of M3 expressive.
        androidx.wear.compose.material3.MaterialTheme(
            colorScheme = androidx.wear.compose.material3.ColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = scheme.primaryContainer,
                onPrimaryContainer = scheme.onPrimaryContainer,
                secondary = scheme.secondary,
                tertiary = scheme.tertiary,
                tertiaryContainer = scheme.tertiaryContainer,
                onTertiaryContainer = scheme.onTertiaryContainer,
                secondaryContainer = com.bloo.uicommon.BlooPalette.WatchSecondaryContainer,
                onSecondaryContainer = Color.White,
                background = Color.Black,
                onBackground = Color.White,
                onSurface = Color.White,
                surfaceContainer = com.bloo.uicommon.BlooPalette.WatchSurfaceContainer,
                onSurfaceVariant = Color.White.copy(alpha = com.bloo.uicommon.BlooAlpha.WearMutedText),
            ),
            // Springy normally; without the overshoot when motion is reduced.
            motionScheme = if (reduceMotion || policy.lean) androidx.wear.compose.material3.MotionScheme.standard()
            else androidx.wear.compose.material3.MotionScheme.expressive(),
        ) {
            MaterialTheme(colorScheme = scheme, typography = typography, shapes = ExpressiveShapes, content = content)
        }
    }
}

// The watch's dark palette beyond the user's accent comes from BlooPalette (WatchSecondary,
// WatchTertiary, WatchSecondaryContainer, WatchSurfaceContainer); the accent itself (primary,
// onPrimary, and the watch's secondary and tertiary when the phone sends them) comes from WearAccent.

/** The background behind every watch screen: plain, so the face's own colours carry the screen. */
@Composable
internal fun WearBackdrop(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.background(MaterialTheme.colorScheme.background)) { content() }
}
