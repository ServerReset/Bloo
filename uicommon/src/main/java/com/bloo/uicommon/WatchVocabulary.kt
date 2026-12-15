package com.bloo.uicommon

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle

@Composable
fun WearActionRow(
    label: String,
    modifier: Modifier = Modifier,
    /** Null asks the app's own vocabulary for the glyph this label uses (see [standardButtonIcon]). */
    icon: ImageVector? = null,
    enabled: Boolean = true,
    active: Boolean = false,
    switch: Boolean = false,
    /** The command is in flight: the glyph becomes the app's shared spinner. */
    pending: Boolean = false,
    /** A line under the label saying what the row does (a switch's description, as on the phone). */
    description: String? = null,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val tint = if (active) scheme.primary else scheme.onSurface
    // Boxed so the label takes the row's spare width and the trailing switch indicator stays on the end.
    val glyph = icon ?: standardButtonIcon(label)
    WearButton(
        active = active,
        enabled = enabled && !pending,
        modifier = modifier.cascadeItem()
            .fillMaxWidth()
            .fitRound()
            .then(
                if (switch) {
                    Modifier.switchSemantics(active)
                } else {
                    Modifier
                },
            ),
        contentPadding = RowPadding,
        onClick = onClick,
    ) {
        // The label wraps to a second line rather than being dropped, so long rows keep their words.
        // The phone's switch (:uicommon's SwitchTrack), in the phone's own colours: the accent when on, the muted pill when off.
        val switchTrack: @Composable () -> Unit = {
            SwitchTrack(
                checked = active, trackOn = scheme.primary, trackOff = scheme.surfaceVariant,
                thumbOn = scheme.onPrimary, thumbOff = scheme.onSurfaceVariant,
            )
        }
        // The shared setting layout (:uicommon's SettingRow): the label takes the row, and the switch, when there is one, sits on the end.
        SettingRow(
            modifier = Modifier.weight(1f),
            gap = 8.dp,
            label = { labelModifier ->
                Row(labelModifier, verticalAlignment = Alignment.CenterVertically) {
                    if (glyph != null) {
                        CompositionLocalProvider(LocalContentColor provides tint) {
                            MorphButtonLabel(icon = glyph, label = "", pending = pending, iconSize = 18.dp)
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                    // The phone's name-and-detail column (:uicommon): the label, and the description under it when there is one.
                    TitleSubtitle(
                        label, description, Modifier.weight(1f),
                        // A switch row's label shares its line with the switch, so it takes the smaller step: "Charging" must not break mid-word.
                        titleStyle = if (switch) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                        titleColor = tint, titleWeight = FontWeight.SemiBold,
                        subtitleStyle = MaterialTheme.typography.labelSmall,
                        subtitleColor = scheme.onSurfaceVariant,
                        // A switch row's caption is a sentence ("Off by itself in Battery Saver"): give it room to finish.
                    )
                }
            },
            trailing = if (switch) switchTrack else null,
        )
    }
}

/**
 * The watch's buttons delegate to [MorphButton], so morph, frost and press feedback match the phone. For a 227dp
 * round face: minimum height is ButtonTargetHeight and there is no press-grow (it would widen into the bezel). The
 * heavy haptic is passed explicitly because the watch does not set up LocalHaptics.
 */
@Composable
internal fun WearButton(
    active: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues,
    onClick: () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    // Plain, as the phone's setting rows are: no glass and no fill. The active state is carried by the text colour, and by the
    // switch on a switch row, rather than by a filled container.
    MorphButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        active = active,
        containerColor = Color.Transparent,
        contentColor = scheme.onSurface,
        activeContainerColor = Color.Transparent,
        activeContentColor = scheme.primary,
        contentPadding = contentPadding,
        minHeight = RowMinHeight,
        pillCornerPercent = PillCornerPercent,
        morphedCornerPercent = MorphedCornerPercent,
        expressive = false,
        onClickHaptic = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
        content = content,
    )
}

/**
 * The watch's round key: the phone's own [MorphButton] held to a circle of [size], so a keypad's keys press and frost like every other
 * Bloo button. Its [description] is what a screen reader says, because its content is a glyph or a digit.
 */
@Composable
fun WearRoundButton(
    size: Dp,
    description: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = com.bloo.uicommon.BlooGlass.Watch.ControlFill),
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    MorphButton(
        onClick = onClick,
        modifier = modifier.size(size).semantics { contentDescription = description },
        containerColor = color,
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentPadding = PaddingValues(0.dp),
        minHeight = size,
        pillCornerPercent = 50f,
        morphedCornerPercent = 50f,
        expressive = false,
        onClickHaptic = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
    }
}

/** A row's height and padding: taller than a line of text needs, so a row is a target and not a strip. */
internal val RowMinHeight = ButtonTargetHeight
internal val RowPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp)

/** An on/off row: a [WearActionRow] drawn as a switch. Stateless; the caller owns [checked] and what [onChange] does. */
@Composable
fun WearToggleRow(
    label: String,
    icon: ImageVector?,
    checked: Boolean,
    modifier: Modifier = Modifier,
    /** What the switch does, under its label. */
    description: String? = null,
    onChange: (Boolean) -> Unit,
) = WearActionRow(label, modifier = modifier, icon = icon, active = checked, switch = true, description = description) { onChange(!checked) }

/** The quiet words under a row or a group: what it does, why, what is wrong. [small] is the finer print under a caption. */
@Composable
fun WearCaption(text: String, modifier: Modifier = Modifier, small: Boolean = false, maxLines: Int = Int.MAX_VALUE) =
    WearCenteredText(
        text,
        modifier = modifier,
        // The phone's secondary text (:uicommon's SecondaryTextStyle: semi-bold, with its halo) at the watch's own sizes.
        style = SecondaryTextStyle().copy(
            fontSize = (if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall).fontSize,
        ),
        color = secondaryTextColor(),
        fontWeight = FontWeight.Normal,
    )

/**
 * A centred block of text for the round face, constrained so nothing runs under the bezel.
 */
@Composable
fun WearCenteredText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.colorScheme.onBackground,
    fontWeight: FontWeight? = FontWeight.SemiBold,
    maxLines: Int = Int.MAX_VALUE,
) {
    RevealText(
        text,
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp).fitRound().cascadeItem(),
        textAlign = TextAlign.Center,
        style = style,
        color = color,
        fontWeight = fontWeight,
    )
}

/** One label/value line in a pebble: the label muted on the start, the value on the end. */
@Composable
fun WearStatRow(label: String, value: String, valueColor: Color? = null) {
    val scheme = MaterialTheme.colorScheme
    // A glass pill, like the phone's status rows.
    Row(
        Modifier.fillMaxWidth().fitRound().cascadeItem().clip(CircleShape)
            .background(scheme.surfaceContainerHigh.copy(alpha = com.bloo.uicommon.BlooGlass.Watch.ControlFill))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LabelValueRow(
            label = label, value = value, labelColor = scheme.onSurfaceVariant,
            valueColor = valueColor ?: scheme.onSurface,
        )
    }
}

/**
 * A section of the watch: glyph and title, then its rows in a body slot. No card behind it: the rows carry
 * their own glass and the gap between sections separates groups.
 */
@Composable
fun WearPebble(title: String, icon: ImageVector, modifier: Modifier = Modifier, body: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    WearCascade {
    Column(modifier.fillMaxWidth().padding(horizontal = ListInset), verticalArrangement = Arrangement.spacedBy(RowGap)) {
        // The same heading as the phone's sections (:uicommon), centred for the round face and in the watch's own tint and size.
        SectionHeading(
            title, icon,
            modifier = Modifier.fitRound().cascadeItem(),
            centered = true,
            iconTint = scheme.primary,
            iconSize = 16.dp,
            titleStyle = MaterialTheme.typography.labelLarge,
            titleColor = scheme.onSurface,
            titleWeight = FontWeight.SemiBold,
        )
        body()
    }
    }
}

/**
 * Opens the cascade for one watch pebble (the same :uicommon cascade as the phone's), popping its components in order.
 */
@Composable
fun WearCascade(content: @Composable () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(durationMillis = com.bloo.uicommon.MotionWatchProgress, easing = LinearEasing)) }
    val cascade = remember { newCascade(progress = { progress.value }, closing = { false }) }
    CompositionLocalProvider(LocalCascade provides cascade) { content() }
}

/** A quiet heading inside a section, for a group of rows within it (the section has the one title; this names a part). */
@Composable
fun WearSubheading(text: String, modifier: Modifier = Modifier) {
    GroupHeading(
        text,
        modifier = modifier.fillMaxWidth().padding(top = 6.dp).fitRound(),
        style = MaterialTheme.typography.labelMedium,
        weight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
    )
}

/** The watch list's side inset. */
val ListInset = 18.dp

/** The gap between a watch section's rows, and between sections. */
val RowGap: Dp @Composable get() = GapRow
val SectionGap: Dp @Composable get() = GapBlock
