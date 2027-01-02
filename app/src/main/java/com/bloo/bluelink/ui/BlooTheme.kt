package com.bloo.bluelink.ui

import com.bloo.bluelink.data.FontChoice
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.bloo.uicommon.LocalReduceMotion
import com.bloo.uicommon.ExpressiveShapes
import com.bloo.uicommon.reduceMotionCached
import com.bloo.uicommon.LocalSpaceScale
import com.bloo.uicommon.spaceScaleFor
import com.bloo.uicommon.MaxFontScale
import com.bloo.uicommon.LocalIsDarkTheme
import com.bloo.uicommon.blooTypography
import com.bloo.uicommon.content

@Composable
fun BlooTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    fontChoice: FontChoice = FontChoice.ATKINSON,
    classicHeadings: Boolean = false,
    dynamicColor: Boolean = true,
    colorPalette: ColorPalette = ColorPalette.BLUE,
    customPalette: CustomPaletteData? = null,
    uiScale: Float = 1f,
    vibrancy: Float = 1f,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    // System bars follow the app's theme, not the phone's: SystemBarStyle.auto only sees the system setting.
    val barsView = androidx.compose.ui.platform.LocalView.current
    if (!barsView.isInEditMode) {
        androidx.compose.runtime.SideEffect {
            var ctx = barsView.context
            while (ctx is android.content.ContextWrapper && ctx !is android.app.Activity) ctx = ctx.baseContext
            val window = (ctx as? android.app.Activity)?.window ?: return@SideEffect
            val controller = androidx.core.view.WindowCompat.getInsetsController(window, barsView)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    val context = LocalContext.current
    // The static scheme is cheap and paints the first frame; the dynamic scheme's wallpaper extraction is a slow binder
    // call that must stay off it.
    val staticScheme = remember(dark, colorPalette, customPalette, vibrancy) {
        blooColorScheme(
            context = context,
            dark = dark,
            dynamicColor = false,
            colorPalette = colorPalette,
            customPalette = customPalette,
            vibrancy = vibrancy,
        )
    }
    val scheme by produceState(
        initialValue = staticScheme,
        dark, dynamicColor, colorPalette, customPalette, vibrancy,
    ) {
        if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            value = withContext(Dispatchers.Default) {
                blooColorScheme(
                    context = context,
                    dark = dark,
                    dynamicColor = true,
                    colorPalette = colorPalette,
                    customPalette = customPalette,
                    vibrancy = vibrancy,
                )
            }
        }
    }

    // Device font scale clamped to MaxFontScale, times uiScale: big fonts grow, capped where the fixed overlays still fit.
    // Spacing follows the same scale (see spaceScaleFor).
    val density = LocalDensity.current
    val scaled = themeDensity(density.density, density.fontScale, uiScale, androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height)
    val scaledDensity = scaled.density
    val effectiveFontScale = scaled.spaceScale

    // Process-wide cache: a synchronous binder IPC on the first-frame path, and the theme is applied on every screen.
    val reduceMotion = remember(context.contentResolver) { reduceMotionCached(context) }
    // Memoize typography and motion to avoid recomputing on every recomposition.
    val typography = remember(fontChoice, classicHeadings) { blooTypography(fontChoice, classicHeadings) }
    val motionScheme = remember { MotionScheme.expressive() }
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = motionScheme,
        typography = typography,
        shapes = ExpressiveShapes,
    ) {
        // The root Scaffold passes Color.Transparent, so set onBackground explicitly or bare Text() is unthemed.
        CompositionLocalProvider(
            LocalDensity provides scaledDensity,
            LocalReduceMotion provides reduceMotion,
            // Shared tones read this, not the system, so components agree with the app's own Light/Dark override.
            // The `dark` computed above, not appIsDarkTheme(): LocalAppearance is provided BELOW this theme,
            // so reading it here always saw the default (SYSTEM) and ignored a forced Light/Dark choice.
            LocalIsDarkTheme provides dark,
            // The gap scale follows the damped display scale (see spaceScaleFor).
            LocalSpaceScale provides spaceScaleFor(effectiveFontScale),
            LocalContentColor provides scheme.onBackground,
            content = content,
        )
    }
}

/** The density the theme draws at, and the scale its gaps follow. */
internal data class ThemeDensity(val density: Density, val spaceScale: Float)

/**
 * The app's size setting applied to a window. On a phone it sizes text and gaps. On a flip phone's cover screen or another short window,
 * where whole controls are what take the room, it sizes everything: buttons and icons too.
 */
internal fun themeDensity(density: Float, fontScale: Float, uiScale: Float, windowHeightPx: Int): ThemeDensity {
    val font = fontScale.coerceIn(1f, MaxFontScale)
    val short = windowHeightPx > 0 && windowHeightPx / density < CoverHeightDp
    return if (short) ThemeDensity(Density(density * uiScale, font), font) else ThemeDensity(Density(density, font * uiScale), font * uiScale)
}

/** Honours the app's Light/Dark override (only SYSTEM follows the phone); never read `isSystemInDarkTheme()` directly. */
@Composable
internal fun appIsDarkTheme(): Boolean = when (LocalAppearance.current.themeMode) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}
