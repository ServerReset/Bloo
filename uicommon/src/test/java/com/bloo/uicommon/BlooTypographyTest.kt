package com.bloo.uicommon

import androidx.compose.ui.text.font.FontFamily
import com.bloo.bluelink.data.FontChoice
import kotlin.test.Test
import kotlin.test.assertEquals

/** One face everywhere, unless the person turns on the serif for the big things. Never a cursive. */
class BlooTypographyTest {
    @Test fun `without classic headings there is no second face`() {
        val t = blooTypography(FontChoice.SYSTEM)
        listOf(t.displayLarge, t.displayMedium, t.displaySmall, t.headlineMedium, t.bodyMedium).forEach {
            assertEquals(FontFamily.Default, it.fontFamily)
        }
    }

    @Test fun `classic headings put a serif on the big titles and figures, and nowhere else`() {
        val t = blooTypography(FontChoice.SYSTEM, classicHeadings = true)
        listOf(t.displayLarge, t.displayMedium, t.displaySmall, t.headlineLarge, t.headlineSmall).forEach {
            assertEquals(FontFamily.Serif, it.fontFamily)
        }
        listOf(t.titleMedium, t.bodyMedium, t.labelSmall).forEach { assertEquals(FontFamily.Default, it.fontFamily) }
    }
}
