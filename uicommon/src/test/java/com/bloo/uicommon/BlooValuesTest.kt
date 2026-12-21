package com.bloo.uicommon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.BlooColors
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

    @Test fun namedComponentSizes() {
        assertEquals(58.dp, BlooSize.SwatchSlot)
        assertEquals(48.dp, BlooSize.SwatchDisc)
        assertEquals(32.dp, BlooSize.SwatchEditButton)
        assertEquals(56.dp, BlooSize.WeatherHourCell)
        assertEquals(58.dp, BlooSize.WeatherDayLabel)
        assertEquals(340.dp, BlooSize.CarPicturePager)
        assertEquals(70.dp, BlooSize.CarPictureThumb)
        assertEquals(48.dp, BlooSize.MapThumbWidth)
        assertEquals(36.dp, BlooSize.MapThumbHeight)
        assertEquals(150.dp, BlooSize.WidgetPreviewWidth)
        assertEquals(38.dp, BlooSize.StripControlDisc)
        assertEquals(112.dp, BlooSize.FeatureBadge)
        assertEquals(48.dp, BlooSize.FeatureBadgeGlyph)
        assertEquals(22.dp, BlooSize.LoadingIndicator)
        assertEquals(40.dp, BlooSize.CrashIcon)
        assertEquals(32.dp, BlooSize.WidgetButtonDisc)
        assertEquals(18.dp, BlooSize.WidgetButtonGlyph)
        assertEquals(16.dp, BlooSize.WidgetGlyphSmall)
        assertEquals(28.dp, BlooSize.WidgetGlyphLarge)
        assertEquals(8.dp, BlooSize.WidgetPreviewBar)
        assertEquals(16.dp, BlooSize.WearContentPadH)
        assertEquals(2.dp, BlooSize.WearTightGap)
        assertEquals(28.dp, BlooSize.WearListVerticalPad)
        assertEquals(1.dp, BlooSize.HairlineStroke)
        assertEquals(2.dp, BlooSize.RingStroke)
        assertEquals(2.dp, BlooSize.MicroGap)
        assertEquals(6.dp, BlooSize.MicroGap6)
        assertEquals(3.dp, BlooSize.MicroGap3)
        assertEquals(132.dp, BlooSize.SearchClearanceFallback)
        assertEquals(16.dp, BlooSize.SearchEdge)
        assertEquals(640.dp, BlooSize.SearchBarMaxWidth)
        assertEquals(168.dp, BlooSize.SearchPillWidth)
        assertEquals(560.dp, BlooSize.SearchPanelMaxHeight)
        assertEquals(14.dp, BlooSize.SliderTrackThickness)
        assertEquals(6.dp, BlooSize.SliderThumbWidth)
        assertEquals(44.dp, BlooSize.SliderThumbHeight)
        assertEquals(2.5.dp, BlooSize.SliderDotRadius)
        assertEquals(14.dp, BlooSize.SliderEdgePad)
        assertEquals(600.dp, BlooSize.WideLayoutMinWidth)
        assertEquals(1040.dp, BlooSize.LoginWideRowMaxWidth)
        assertEquals(420.dp, BlooSize.FormColumnMaxWidth)
        assertEquals(480.dp, BlooSize.LoginWideFormMaxWidth)
        assertEquals(460.dp, BlooSize.LoginPrivacyMaxWidth)
        assertEquals(40.dp, BlooSize.LoginLogoMin)
        assertEquals(64.dp, BlooSize.LoginLogoMax)
        assertEquals(132.dp, BlooSize.HeroLogoLarge)
        assertEquals(88.dp, BlooSize.HeroLogoMedium)
        assertEquals(22.dp, BlooSize.MapHandleHeight)
        assertEquals(60.dp, BlooSize.MapDragLineHeight)
        assertEquals(24.dp, BlooSize.MapSlideDistance)
        assertEquals(36.dp, BlooSize.MapBadgeWidth)
        assertEquals(18.dp, BlooSize.MapBadgeHeight)
        assertEquals(24.dp, BlooSize.MapHandleBarWidth)
        assertEquals(4.dp, BlooSize.MapHandleBarHeight)
        assertEquals(16.dp, BlooSize.MapMarkerDot)
        assertEquals(6.dp, BlooSize.DayRangeBarHeight)
        assertEquals(520.dp, BlooSize.ShortScreenMaxHeight)
        assertEquals(28.dp, BlooSize.StatusCardPad)
        assertEquals(180.dp, BlooSize.PaletteSquareHeight)
        assertEquals(34.dp, BlooSize.PaletteHueBarHeight)
        assertEquals(36.dp, BlooSize.PalettePreviewHeight)
        assertEquals(0.12f, BlooAlpha.DeckAccentWash)
        assertEquals(0.72f, BlooAlpha.WearMutedText)
        assertEquals(0.35f, BlooAlpha.DividerFaint)
        assertEquals(0.35f, BlooAlpha.PulsePeak)
        assertEquals(1, MotionImmediate)
        assertEquals(300, MotionScrim)
        assertEquals(5.dp, BlooSize.ProgressSegment)
        assertEquals(20.dp, BlooSize.ProgressSegmentHit)
        assertEquals(6.dp, BlooSize.PageDotHeight)
        assertEquals(12.dp, BlooSize.UpdateBadge)
        assertEquals(20.dp, BlooSize.HeaderIconSlot)
        assertEquals(40.dp, BadgeSize.Standard.disc)
        assertEquals(20.dp, BadgeSize.Standard.glyph)
        assertEquals(320.dp, BlooSize.SigninDividerHeight)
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
        // The watch fallbacks and the shared brand accent are pulled from the phone palette itself.
        assertEquals(BlooPalette.Dark.secondary, BlooPalette.WatchSecondary)
        assertEquals(BlooPalette.Dark.tertiary, BlooPalette.WatchTertiary)
        assertEquals(BlooPalette.Dark.primary, Color(BlooColors.brandAccent))
        assertEquals(BlooPalette.Dark.onPrimary, Color(0xFF002E69))
    }
}
