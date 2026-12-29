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
 * a plain serif takes the big things (the car's name, the large figures, page headings) to class them up; everything else keeps the
 * chosen font. Off, there is no second face anywhere.
 */
fun blooTypography(choice: FontChoice, classicHeadings: Boolean = false): Typography {
    val family = blooFontFamily(choice)
    val bigFamily = if (classicHeadings) FontFamily.Serif else family
    val base = Typography()
    fun TextStyle.big(weight: FontWeight? = null): TextStyle = copy(
        fontFamily = bigFamily,
        fontWeight = weight ?: fontWeight,
        // In sp, like the default: a TextStyle that mixes em and sp cannot be animated, and the hero blends its styles.
        letterSpacing = if (fontSize.isSpecified) (-0.02f * fontSize.value).sp else letterSpacing,
    )
    fun TextStyle.bigger(scale: Float, weight: FontWeight? = null): TextStyle = copy(
        fontFamily = family,
        fontWeight = weight ?: fontWeight,
        fontSize = fontSize * scale,
        lineHeight = lineHeight * scale,
    )
    return base.copy(
        displayLarge = base.displayLarge.big(FontWeight.Black),
        displayMedium = base.displayMedium.big(FontWeight.Black),
        displaySmall = base.displaySmall.big(FontWeight.ExtraBold),
        headlineLarge = base.headlineLarge.big(FontWeight.ExtraBold),
        headlineMedium = base.headlineMedium.big(FontWeight.Bold),
        headlineSmall = base.headlineSmall.big(FontWeight.Bold),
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
