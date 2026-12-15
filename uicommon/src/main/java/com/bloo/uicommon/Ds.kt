package com.bloo.uicommon

import com.bloo.uicommon.RollingNumber
import com.bloo.uicommon.PebbleHeaderAction
import com.bloo.uicommon.SettingsGroup
import com.bloo.uicommon.BodySmallText
import com.bloo.uicommon.MutedText
import com.bloo.uicommon.RevealMutedText
import com.bloo.uicommon.BodyMediumText
import com.bloo.uicommon.TitleSmallText
import com.bloo.uicommon.mutedContentColor
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.BoxScope
import com.bloo.uicommon.secondaryTextColor
import com.bloo.uicommon.ActionButtons
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.ButtonLabelStyle
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.SegmentOption
import com.bloo.uicommon.TitleRow
import com.bloo.uicommon.ToggleRow
import com.bloo.uicommon.cascadeItem
import com.bloo.uicommon.SecondaryTextStyle
import com.bloo.uicommon.PrimaryTextStyle
import com.bloo.uicommon.UiAction
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.SheetNote


/** The text roles a screen may use. A new role is a decision made here, once. */
enum class DsTextRole {
    Title, Heading, Body, Caption, Muted, Secondary, Subtle, Plain, Button, Display, Intro, Section, Headline, CardTitle, Detail, ChipLabel, PageTitle,
    // The launcher-widget preview mirrors the widget's own Glance typography, so these are
    // the Material styles on purpose -- named here so widget code does not pick them itself.
    WidgetTitle, WidgetValue, WidgetLabel, WidgetCaption,
}

@Composable
/**
 * The standard text line. Calls that lerp a style per frame (the hero layers), pass a runtime
 * `textStyle`, or carry a bespoke animation modifier deliberately stay on `RevealText`.
 */
fun DsText(
    text: String,
    modifier: Modifier = Modifier,
    role: DsTextRole = DsTextRole.Body,
    color: Color = Color.Unspecified,
    weight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE,
    textAlign: TextAlign? = null,
    textDecoration: TextDecoration? = null,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    fontSize: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified,
) {
    // Deliberately the app's own style objects, not Material styles: the vocabulary must
    // reproduce today's look, including its muted ink, text halo and row cascade.
    if (role == DsTextRole.Subtle) { MutedText(text, modifier); return }
    if (role == DsTextRole.Plain) {
        // A bare RevealText: no style of its own, so it inherits the local one.
        RevealText(
            text, modifier, color = color, fontSize = fontSize, fontWeight = weight,
            maxLines = maxLines, textAlign = textAlign, textDecoration = textDecoration,
            overflow = overflow, softWrap = softWrap, onTextLayout = onTextLayout, lineHeight = lineHeight,
        )
        return
    }
    val style = when (role) {
        DsTextRole.Title, DsTextRole.Heading, DsTextRole.Body -> PrimaryTextStyle()
        DsTextRole.Caption, DsTextRole.Muted, DsTextRole.Secondary -> SecondaryTextStyle()
        DsTextRole.Button -> ButtonLabelStyle
        DsTextRole.Display -> MaterialTheme.typography.displaySmall
        DsTextRole.Intro -> MaterialTheme.typography.bodyLarge
        DsTextRole.Section -> MaterialTheme.typography.titleSmall
        DsTextRole.Headline -> MaterialTheme.typography.titleLarge
        DsTextRole.CardTitle -> MaterialTheme.typography.titleMedium
        DsTextRole.Detail -> MaterialTheme.typography.bodyMedium
        DsTextRole.ChipLabel -> MaterialTheme.typography.labelSmall
        DsTextRole.PageTitle -> MaterialTheme.typography.headlineSmall
        DsTextRole.WidgetTitle -> MaterialTheme.typography.titleSmall
        DsTextRole.WidgetValue -> MaterialTheme.typography.titleLarge
        DsTextRole.WidgetLabel -> MaterialTheme.typography.labelMedium
        DsTextRole.WidgetCaption -> MaterialTheme.typography.bodySmall
    }
    val resolved = when {
        color != Color.Unspecified -> color
        role == DsTextRole.Muted -> mutedContentColor()
        else -> Color.Unspecified
    }
    val fontWeight = weight ?: when (role) {
        DsTextRole.Title -> FontWeight.Bold
        DsTextRole.Heading -> FontWeight.SemiBold
        else -> null
    }
    // Only the caption role carries the reveal cascade, exactly as BodySmallText did.
    val withCascade = if (role == DsTextRole.Caption) modifier.cascadeItem() else modifier
    RevealText(text, withCascade, color = resolved, fontWeight = fontWeight, maxLines = maxLines, textAlign = textAlign, textDecoration = textDecoration, overflow = overflow, style = style)
}

/** What a button is for; the tone (colour) follows from it. */
enum class DsButtonTone { Tonal, Confirm, Deny }

@Composable
fun DsButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: DsButtonTone = DsButtonTone.Tonal,
    enabled: Boolean = true,
    pending: Boolean = false,
    icon: ImageVector? = null,
    fillOnPress: Boolean = true,
) {
    MorphTextButton(
        text = label,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        pending = pending,
        emphasis = when (tone) {
            DsButtonTone.Tonal -> ButtonEmphasis.Tonal
            DsButtonTone.Confirm -> ButtonEmphasis.Confirm
            DsButtonTone.Deny -> ButtonEmphasis.Deny
        },
        icon = icon,
        fillOnPress = fillOnPress,
    )
}

/** The standard caption line (exactly BodySmallText, so it is a drop-in). */
@Composable
fun DsCaption(text: String, modifier: Modifier = Modifier, color: Color = secondaryTextColor()) =
    BodySmallText(text, modifier, color)

/** The standard title row. */
@Composable
fun DsTitleRow(
    title: String,
    modifier: Modifier = Modifier,
    style: TextStyle = PrimaryTextStyle(),
    color: Color = Color.Unspecified,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) = TitleRow(title, modifier, style, color, leading, trailing)

/** The standard sheet note. */
@Composable
fun DsNote(text: String, modifier: Modifier = Modifier, isError: Boolean = false) =
    SheetNote(text, modifier, isError)

/** A titled list of standard actions. */
@Composable
fun DsActionList(actions: List<UiAction>, modifier: Modifier = Modifier, title: String? = null) =
    ActionButtons(actions, modifier, title)

@Composable
fun DsToggle(
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    description: String? = null,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) = ToggleRow(label, checked, modifier, enabled = enabled, description = description, onChange = onChange)

/** A titled group inside a card. */
@Composable
fun DsGroup(
    title: String? = null,
    description: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) = SettingsGroup(title, description = description, content = content)

/** The vertical rhythm between peer components in a column. */
val DsGap: Dp @Composable get() = GapGroup

/** The standard rolling number. */
@Composable
fun DsNumber(
    text: String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium,
    weight: FontWeight = FontWeight.Normal,
    color: Color = Color.Unspecified,
    maxLines: Int = 1,
) = RollingNumber(text, style, weight, modifier, color, maxLines)

/** The serif Bloo wordmark, phone or watch. */
@Composable
// text is the primary content and callers omit it, so modifier cannot come first without reading oddly.
@android.annotation.SuppressLint("ModifierParameter")
fun DsWordmark(text: String = "Bloo", modifier: Modifier = Modifier, large: Boolean = false, color: Color = Color.Unspecified) =
    RevealText(
        text, modifier,
        color = color,
        style = (if (large) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displaySmall)
            .copy(fontFamily = FontFamily.Serif),
    )

/** A settings card the caller owns the open state of. */
@Composable
fun DsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    collapsed: Boolean,
    onToggle: () -> Unit,
    status: String? = null,
    inlineSetting: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) = SettingsCardShell(title, icon, collapsed, onToggle, inlineSetting, status, content)

/** The standard segmented control. */
@Composable
fun DsSegmented(
    options: List<SegmentOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) = ChoicePicker(options, selectedKey, onSelect, modifier)

/** The standard muted line (exactly MutedText). */
@Composable
fun DsSubtle(text: String, modifier: Modifier = Modifier) = MutedText(text, modifier)

/** The standard label (exactly LabelText). */
@Composable
fun DsLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
    overflow: TextOverflow = TextOverflow.Clip,
) = LabelText(text, modifier, color, maxLines, softWrap, overflow)
