package com.bloo.bluelink.ui

import android.content.Context
import android.os.Build
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.FontChoice
import com.bloo.bluelink.MainActivity
import com.bloo.uicommon.BlooColors
import kotlinx.serialization.Serializable

/** User-selectable appearance. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }


/** The human label for each [FontChoice], shared by the Visuals card and the settings search. */
val FontChoice.label: String
    get() = when (this) {
        FontChoice.SYSTEM -> "System default"
        FontChoice.ATKINSON -> "Atkinson Hyperlegible"
        FontChoice.GOOGLE_SANS -> "Google Sans"
    }

/** Built-in colour palettes the user can pick from when dynamic colour (Material You) is off. */
enum class ColorPalette(val label: String, val swatch: Color, internal val hue: Float) {
    BLUE("Bloo", com.bloo.uicommon.BlooPalette.SwatchBlue, 217f),
    VIOLET("Violet", com.bloo.uicommon.BlooPalette.SwatchViolet, 255f),
    TEAL("Teal", com.bloo.uicommon.BlooPalette.SwatchTeal, 184f),
    GREEN("Forest", com.bloo.uicommon.BlooPalette.SwatchForest, 107f),
    AMBER("Amber", com.bloo.uicommon.BlooPalette.SwatchAmber, 36f),
    ROSE("Rose", com.bloo.uicommon.BlooPalette.SwatchRose, 338f),
}

/**
 * A user-authored colour palette. Each field stores a packed Android ARGB int (same encoding as
 * [android.graphics.Color]). Only [primaryArgb] is required; secondary and tertiary default to the
 * base scheme's relative offsets from primary.
 */
@Serializable
data class CustomPaletteData(
    val id: String,
    val name: String,
    val primaryArgb: Int,
    val secondaryArgb: Int? = null,
    val tertiaryArgb: Int? = null,
)

/** The Expressive scheme is authored around this primary hue (see [LightExpressive]). */
private const val BasePaletteHue = 217f

/** Rotate a colour's hue (HSV) by [degrees]; preserves saturation/value/alpha. */
private fun Color.rotateHue(degrees: Float): Color {
    if (degrees == 0f) return this
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(toArgb(), hsv)
    hsv[0] = ((hsv[0] + degrees) % 360f + 360f) % 360f
    return Color(android.graphics.Color.HSVToColor((alpha * 255).toInt(), hsv))
}

private fun Color.extractHue(): Float {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(toArgb(), hsv)
    return hsv[0]
}

/**
 * Recolour a scheme from a [CustomPaletteData]. Primary group rotates by however much the user's
 * primary hue differs from the base palette hue. Secondary and tertiary each rotate independently
 * if the user provided an override; otherwise they follow the same delta as primary (preserving the
 * expressive offset).
 */
internal fun ColorScheme.applyCustomPalette(p: CustomPaletteData): ColorScheme {
    val dark = surface.luminance() < 0.5f
    val (pri, onPri, priCont, onPriCont) = accentRoles(p.primaryArgb, dark)
    // Secondary and tertiary: their own colour when the palette has one, otherwise the base
    // scheme's own roles carried round to the primary's hue (so a one-colour palette still reads as
    // one family).
    val primaryDelta = Color(p.primaryArgb.toLong() and 0xFFFFFFFFL).extractHue() - BasePaletteHue
    val sec = p.secondaryArgb?.let { accentRoles(it, dark) }
    val ter = p.tertiaryArgb?.let { accentRoles(it, dark) }
    return copy(
        primary = pri, onPrimary = onPri, primaryContainer = priCont, onPrimaryContainer = onPriCont,
        secondary = sec?.get(0) ?: secondary.rotateHue(primaryDelta),
        onSecondary = sec?.get(1) ?: onSecondary.rotateHue(primaryDelta),
        secondaryContainer = sec?.get(2) ?: secondaryContainer.rotateHue(primaryDelta),
        onSecondaryContainer = sec?.get(3) ?: onSecondaryContainer.rotateHue(primaryDelta),
        tertiary = ter?.get(0) ?: tertiary.rotateHue(primaryDelta),
        onTertiary = ter?.get(1) ?: onTertiary.rotateHue(primaryDelta),
        tertiaryContainer = ter?.get(2) ?: tertiaryContainer.rotateHue(primaryDelta),
        onTertiaryContainer = ter?.get(3) ?: onTertiaryContainer.rotateHue(primaryDelta),
    )
}

private fun accentRoles(argb: Int, dark: Boolean): List<Color> {
    fun role(tone: Float, satScale: Float): Color {
        val hsl = FloatArray(3)
        androidx.core.graphics.ColorUtils.colorToHSL(argb, hsl)
        hsl[1] = (hsl[1].coerceIn(0.25f, 0.9f) * satScale).coerceIn(0f, 1f)
        hsl[2] = tone
        return Color(androidx.core.graphics.ColorUtils.HSLToColor(hsl))
    }
    return if (dark) {
        listOf(role(0.78f, 1f), role(0.14f, 0.7f), role(0.28f, 0.8f), role(0.88f, 0.9f))
    } else {
        listOf(role(0.38f, 1f), role(0.98f, 0.5f), role(0.88f, 0.9f), role(0.12f, 0.8f))
    }
}

/** Recolour the accent roles of a scheme to match [palette] by rotating their hue. */
internal fun ColorScheme.applyPalette(palette: ColorPalette): ColorScheme {
    val delta = palette.hue - BasePaletteHue
    if (delta == 0f) return this
    fun Color.r() = rotateHue(delta)
    return copy(
        primary = primary.r(), onPrimary = onPrimary.r(),
        primaryContainer = primaryContainer.r(), onPrimaryContainer = onPrimaryContainer.r(),
        secondary = secondary.r(), onSecondary = onSecondary.r(),
        secondaryContainer = secondaryContainer.r(), onSecondaryContainer = onSecondaryContainer.r(),
        tertiary = tertiary.r(), onTertiary = onTertiary.r(),
        tertiaryContainer = tertiaryContainer.r(), onTertiaryContainer = onTertiaryContainer.r(),
    )
}

// --- Expressive color palettes -------------------------------------------
// A vibrant, high-emphasis Material 3 palette used when dynamic color
// (Material You) is unavailable or disabled.

private val LightExpressive = com.bloo.uicommon.BlooPalette.Light

private val DarkExpressive = com.bloo.uicommon.BlooPalette.Dark

// Expressive shapes: generous rounded corners, with a cut-corner accent on the smallest slot to
// create the intentional "visual tension" of mixed geometry.
val ExpressiveShapes = Shapes(
    extraSmall = CutCornerShape(com.bloo.uicommon.BlooSize.MaterialExtraSmallCut), small = RoundedCornerShape(com.bloo.uicommon.BlooSize.MaterialSmall),
    medium = RoundedCornerShape(com.bloo.uicommon.BlooSize.MaterialMedium), large = RoundedCornerShape(com.bloo.uicommon.BlooSize.MaterialLarge),
    extraLarge = RoundedCornerShape(com.bloo.uicommon.BlooSize.MaterialExtraLarge),
)

/**
 * A flat, no-outline button fill, pushed away from the background -- lighter in dark themes, a
 * touch darker in light themes -- so it still reads clearly with no border of its own. Delegates to
 * the shared :uicommon helper.
 */
@Composable
fun buttonContainer(): Color = BlooColors.buttonContainer(
    MaterialTheme.colorScheme.surfaceContainerHighest,
    MaterialTheme.colorScheme.onSurface,
)

/** Scale a colour's saturation (HSV) by [factor]; 1 = unchanged. */
private fun Color.saturate(factor: Float): Color {
    if (factor == 1f) return this
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(toArgb(), hsv)
    hsv[1] = (hsv[1] * factor).coerceIn(0f, 1f)
    return Color(android.graphics.Color.HSVToColor((alpha * 255).toInt(), hsv))
}

/**
 * Resolve the final Material 3 [ColorScheme] for the given appearance, outside composition.
 * [BlooTheme] uses it.
 */
fun blooColorScheme(
    context: Context,
    dark: Boolean,
    dynamicColor: Boolean,
    colorPalette: ColorPalette,
    customPalette: CustomPaletteData?,
    vibrancy: Float,
): ColorScheme {
    val canDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    // Priority order for the base scheme: dynamic (Material You, extracted from the user's
    // wallpaper by the OS) wins if enabled and available; otherwise a user custom palette recolors
    // the hand-tuned Expressive base; otherwise one of the built-in enum palettes recolors it
    // instead.
    val base = when {
        canDynamic && dark -> dynamicDarkColorScheme(context)
        canDynamic && !dark -> dynamicLightColorScheme(context)
        customPalette != null && dark -> DarkExpressive.applyCustomPalette(customPalette)
        customPalette != null && !dark -> LightExpressive.applyCustomPalette(customPalette)
        dark -> DarkExpressive.applyPalette(colorPalette)
        else -> LightExpressive.applyPalette(colorPalette)
    }

    // Dark: only the background/surface tiers go to (near-)true black for OLED; every other role stays as resolved.
    val amoled = if (dark) {
        base.copy(
            background = com.bloo.uicommon.BlooPalette.OledBlack,
            surface = com.bloo.uicommon.BlooPalette.OledBlack,
            surfaceContainerLowest = com.bloo.uicommon.BlooPalette.OledBlack,
            surfaceContainerLow = com.bloo.uicommon.BlooPalette.OledLow,
            surfaceContainer = com.bloo.uicommon.BlooPalette.OledContainer,
            surfaceContainerHigh = com.bloo.uicommon.BlooPalette.OledHigh,
            surfaceContainerHighest = com.bloo.uicommon.BlooPalette.OledHighest,
        )
    } else {
        base
    }

    // Vibrancy: scale the saturation of every tinted colour role.
    return if (vibrancy == 1f) amoled else {
        fun Color.v() = saturate(vibrancy)
        amoled.copy(
            primary = amoled.primary.v(),
            onPrimary = amoled.onPrimary.v(),
            primaryContainer = amoled.primaryContainer.v(),
            onPrimaryContainer = amoled.onPrimaryContainer.v(),
            secondary = amoled.secondary.v(),
            onSecondary = amoled.onSecondary.v(),
            secondaryContainer = amoled.secondaryContainer.v(),
            onSecondaryContainer = amoled.onSecondaryContainer.v(),
            tertiary = amoled.tertiary.v(),
            onTertiary = amoled.onTertiary.v(),
            tertiaryContainer = amoled.tertiaryContainer.v(),
            onTertiaryContainer = amoled.onTertiaryContainer.v(),
            surfaceVariant = amoled.surfaceVariant.v(),
            onSurfaceVariant = amoled.onSurfaceVariant.v(),
            outline = amoled.outline.v(),
            outlineVariant = amoled.outlineVariant.v(),
            error = amoled.error.v(),
            onError = amoled.onError.v(),
            errorContainer = amoled.errorContainer.v(),
            onErrorContainer = amoled.onErrorContainer.v(),
        )
    }
}

/**
 * The app's root theme wrapper, applied once around the whole Compose tree (see
 * [MainActivity]).
 */

/**
 * Tells the system which theme the app is in (Android 12 and later), so the launch screen and the window behind the first frame match it.
 * The system draws those before any of the app's code runs, from the light or night resources, so without this a dark app opened on a
 * light phone flashed light first. [ThemeMode.SYSTEM] hands the choice back to the system. MainActivity handles uiMode changes itself, so
 * this does not recreate the screen.
 */
internal fun syncSystemNightMode(context: android.content.Context, mode: ThemeMode) {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) return
    val uiModes = context.getSystemService(android.app.UiModeManager::class.java) ?: return
    val night = when (mode) {
        ThemeMode.LIGHT -> android.app.UiModeManager.MODE_NIGHT_NO
        ThemeMode.DARK -> android.app.UiModeManager.MODE_NIGHT_YES
        ThemeMode.SYSTEM -> android.app.UiModeManager.MODE_NIGHT_AUTO
    }
    runCatching { uiModes.setApplicationNightMode(night) }
}
