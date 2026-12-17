package com.bloo.uicommon

import androidx.compose.ui.text.font.FontFamily
import com.bloo.bluelink.data.FontChoice
import kotlin.test.Test
import kotlin.test.assertEquals

/** Which text wears the decorative display face: the wordmark, never a number. */
class BlooTypographyTest {
    @Test fun `the charge figure keeps the chosen font, the wordmark takes the display face`() {
        val typography = blooTypography(FontChoice.SYSTEM)
        // displayMedium is the hero's charge percentage: a number must not fall back to a device's
        // cursive, which some draw as a serif italic (issue #23).
        assertEquals(FontFamily.Default, typography.displayMedium.fontFamily)
        // displayLarge is the loading wordmark, where the fancy face is the point.
        assertEquals(FontFamily.Cursive, typography.displayLarge.fontFamily)
    }

    @Test fun `classic headings take the serif for the wordmark, and still not for the charge figure`() {
        val typography = blooTypography(FontChoice.SYSTEM, classicHeadings = true)
        assertEquals(FontFamily.Serif, typography.displayLarge.fontFamily)
        assertEquals(FontFamily.Default, typography.displayMedium.fontFamily)
    }
}
