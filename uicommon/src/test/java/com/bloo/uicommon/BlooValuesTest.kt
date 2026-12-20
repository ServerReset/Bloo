package com.bloo.uicommon

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The standardized value set, pinned: one base corner radius with every step derived from it,
 * the shared component heights, the widget text sizes and the palette hues. Changing a value
 * here is a deliberate design decision - this test fails so the change is made on purpose.
 */
class BlooValuesTest {
    @Test fun cornerStepsDeriveFromTheSingleRadius() {
        assertEquals(16.dp, BlooShape.Radius)
        assertEquals(24.dp, BlooShape.CardCorner)
        assertEquals(16.dp, BlooShape.InnerCorner)
        assertEquals(16.dp, BlooShape.Field)
        assertEquals(12.dp, BlooShape.Segment)
        assertEquals(30.dp, BlooShape.SearchPill)
        assertEquals(24.dp, BlooShape.SearchResult)
        assertEquals(24.dp, BlooShape.WidgetPreview)
        assertEquals(8.dp, BlooShape.Photo)
        assertEquals(10.dp, BlooShape.Thumbnail)
        assertEquals(18.dp, BlooShape.WatchCaption)
        assertEquals(8.dp, BlooSize.CornerTiny)
        assertEquals(12.dp, BlooSize.CornerSmall)
        assertEquals(16.dp, BlooSize.CornerStandard)
        assertEquals(28.dp, BlooSize.CornerDialog)
        assertEquals(10.dp, SeamCornerIdle)
        assertEquals(16.dp, SeamCornerMorphed)
        assertEquals(50, PillCornerPercent.toInt())
    }

    @Test fun standardHeights() {
        assertEquals(48.dp, BlooSize.TrackWithIcon)
        assertEquals(44.dp, BlooSize.TrackPlain)
        assertEquals(64.dp, BlooSize.StripPreview)
    }

    @Test fun widgetTextSizesAndPaletteHues() {
        assertEquals(15f, BlooWidgetText.Title)
        assertEquals(12f, BlooWidgetText.Detail)
        assertEquals(11f, BlooWidgetText.Updated)
        assertEquals(12f, BlooWidgetText.Chip)
        assertEquals(16f, BlooWidgetText.ValueLarge)
        assertEquals(14f, BlooWidgetText.ValueSmall)
        assertEquals(217f, BlooPalette.HueBlue)
        assertEquals(255f, BlooPalette.HueViolet)
        assertEquals(184f, BlooPalette.HueTeal)
        assertEquals(107f, BlooPalette.HueForest)
        assertEquals(36f, BlooPalette.HueAmber)
        assertEquals(338f, BlooPalette.HueRose)
    }
}
