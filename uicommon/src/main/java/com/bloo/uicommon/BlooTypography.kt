package com.bloo.uicommon

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.bloo.bluelink.data.FontChoice

/** Map each weight of a variable font via fontVariationSettings (wght axis). */
internal fun variableFont(resId: Int, weight: FontWeight, axis: Int) = Font(
    resId,
    weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(axis)),
)

/** The typeface a choice names: the system's, or one of the two bundled variable fonts at the weights the app uses. */
fun blooFontFamily(choice: FontChoice): FontFamily = when (choice) {
    FontChoice.SYSTEM -> FontFamily.Default
    FontChoice.ATKINSON -> FontFamily(
        variableFont(R.font.atkinson_next, FontWeight.Normal, 400),
        variableFont(R.font.atkinson_next, FontWeight.Medium, 500),
        variableFont(R.font.atkinson_next, FontWeight.SemiBold, 600),
        variableFont(R.font.atkinson_next, FontWeight.Bold, 700),
        variableFont(R.font.atkinson_next, FontWeight.ExtraBold, 800),
    )
    FontChoice.GOOGLE_SANS -> FontFamily(
        variableFont(R.font.google_sans_flex, FontWeight.Normal, 400),
        variableFont(R.font.google_sans_flex, FontWeight.Medium, 500),
        variableFont(R.font.google_sans_flex, FontWeight.SemiBold, 600),
        variableFont(R.font.google_sans_flex, FontWeight.Bold, 700),
        variableFont(R.font.google_sans_flex, FontWeight.ExtraBold, 800),
    )
}

/**
 * Every body, label and title step is a notch bigger than Material's and at least Medium weight, decided in one place.
 */
/**
 * The app's typography for a choice of font, shared by the phone and the watch so both set text the same way. With [classicHeadings],
 * the classical serif is a centerpiece, not a texture: only the two largest display steps take it (the hero's charge figure, the
 * wordmark), bold and big. Everything else, numbers in panels, headlines and titles included, keeps the chosen font.
 */
fun blooTypography(choice: FontChoice, classicHeadings: Boolean = false): Typography {
    val family = blooFontFamily(choice)
    // Headings and titles take a classical serif when asked; body text keeps the chosen font.
    val heading = if (classicHeadings) FontFamily.Serif else family
    val base = Typography()
    // Headings in the classic serif sit a little tighter: the serif reads as a deliberate, modern-classic setting rather than a default.
    fun TextStyle.heading(weight: FontWeight? = null): TextStyle = copy(
        fontFamily = heading,
        fontWeight = weight ?: fontWeight,
        // In sp, like the default: a TextStyle that mixes em and sp cannot be animated, and the hero blends its styles.
        letterSpacing = if (classicHeadings && fontSize.isSpecified) (-0.02f * fontSize.value).sp else letterSpacing,
    )
    // The biggest wordmark wears a fancy face: the platform cursive, or the classical serif when
    // the person chose classic headings. Body, panel and title text keep the chosen font, and so
    // does the charge figure (displayMedium): it is a number, and a device's cursive fallback
    // draws digits as a serif italic that reads as a different app (issue #23).
    val displayFamily = if (classicHeadings) FontFamily.Serif else FontFamily.Cursive
    fun TextStyle.display(weight: FontWeight? = null, fancy: Boolean = true): TextStyle = copy(
        fontFamily = if (fancy) displayFamily else family,
        fontWeight = weight ?: fontWeight,
        letterSpacing = if (fontSize.isSpecified) (-0.02f * fontSize.value).sp else letterSpacing,
    )
    fun TextStyle.bigger(scale: Float, weight: FontWeight? = null): TextStyle = copy(
        fontFamily = family,
        fontWeight = weight ?: fontWeight,
        fontSize = fontSize * scale,
        lineHeight = lineHeight * scale,
    )
    return base.copy(
        displayLarge = base.displayLarge.display(FontWeight.Black),
        displayMedium = base.displayMedium.display(FontWeight.Black, fancy = false),
        // The serif was everywhere a heading was (climate temperatures, card titles, readouts) and lost its weight as a showcase.
        displaySmall = base.displaySmall.bigger(1.0f, FontWeight.ExtraBold),
        headlineLarge = base.headlineLarge.bigger(1.0f, FontWeight.ExtraBold),
        headlineMedium = base.headlineMedium.bigger(1.0f, FontWeight.Bold),
        headlineSmall = base.headlineSmall.bigger(1.0f, FontWeight.Bold),
        titleLarge = base.titleLarge.bigger(1.0f, FontWeight.SemiBold),
        titleMedium = base.titleMedium.bigger(1.06f, FontWeight.SemiBold),
        titleSmall = base.titleSmall.bigger(1.08f, FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.bigger(1.06f, FontWeight.Medium),
        bodyMedium = base.bodyMedium.bigger(1.08f, FontWeight.Medium),
        bodySmall = base.bodySmall.bigger(1.12f, FontWeight.Medium),
        labelLarge = base.labelLarge.bigger(1.08f, FontWeight.SemiBold),
        labelMedium = base.labelMedium.bigger(1.1f, FontWeight.Medium),
        labelSmall = base.labelSmall.bigger(1.1f, FontWeight.Medium),
    ).withContentDirection()
}

/**
 * Every style takes its paragraph direction from its own text, not from the layout. In a mirrored (left-handed) layout a
 * right-to-left paragraph would reorder English ("2 cars" shown as "cars 2", "%72" for "72%").
 */
private fun Typography.withContentDirection(): Typography {
    fun TextStyle.c() = copy(textDirection = androidx.compose.ui.text.style.TextDirection.Content)
    return copy(
        displayLarge = displayLarge.c(), displayMedium = displayMedium.c(), displaySmall = displaySmall.c(),
        headlineLarge = headlineLarge.c(), headlineMedium = headlineMedium.c(), headlineSmall = headlineSmall.c(),
        titleLarge = titleLarge.c(), titleMedium = titleMedium.c(), titleSmall = titleSmall.c(),
        bodyLarge = bodyLarge.c(), bodyMedium = bodyMedium.c(), bodySmall = bodySmall.c(),
        labelLarge = labelLarge.c(), labelMedium = labelMedium.c(), labelSmall = labelSmall.c(),
    )
}
