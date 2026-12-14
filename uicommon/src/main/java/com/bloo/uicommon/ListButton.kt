package com.bloo.uicommon

import com.bloo.uicommon.SettingsCardShell
import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.PebbleShell
import com.bloo.uicommon.StaggeredRevealColumn
import com.bloo.uicommon.BodySmallText
import com.bloo.uicommon.RevealToggle
import com.bloo.uicommon.RowLabel
import com.bloo.uicommon.ToggleRow
import com.bloo.uicommon.SettingsCaption
import com.bloo.uicommon.entrance
import androidx.compose.ui.layout.onSizeChanged
import com.bloo.uicommon.GapHairline
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.uicommon.ButtonIcon
import com.bloo.uicommon.SecondaryTextStyle
import kotlin.math.max
import com.bloo.uicommon.RevealText
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.ButtonTargetHeight
import com.bloo.uicommon.buttonContainer
import com.bloo.uicommon.ButtonLabelStyle
import com.bloo.uicommon.ButtonIconGap
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.ChipPaddingH
import com.bloo.uicommon.LocalHaptics
import com.bloo.uicommon.GroupWeightProportional
import com.bloo.uicommon.MorphButton
import com.bloo.uicommon.TitleSubtitle
import com.bloo.uicommon.MorphSegmented
import com.bloo.uicommon.SegmentOption
import com.bloo.uicommon.content

@Composable
fun ListButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    active: Boolean = false,
    showCheck: Boolean = false,
) {
    val source = remember { MutableInteractionSource() }
    MorphButton(
        onClick = onClick,
        active = active,
        interactionSource = source,
        // Idle colours stay at MorphButton's defaults; only the active state gets an explicit colour.
        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        contentPadding = PaddingValues(horizontal = ChipPaddingH, vertical = GapGroup),
        minHeight = ButtonTargetHeight,
        modifier = modifier.fillMaxWidth(),
        expressive = true, fillOnPress = true, groupWeight = GroupWeightProportional,
    ) {
        if (icon != null) {
            ButtonIcon(icon)
            Spacer(Modifier.width(ButtonIconGap))
        }
        // The shared name-and-detail column (:uicommon), in the button's own label style.
        TitleSubtitle(title, subtitle, Modifier.weight(1f), titleStyle = ButtonLabelStyle, titleWeight = FontWeight.SemiBold)
        if (showCheck) {
            AnimatedVisibility(
                visible = active,
                enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                exit = scaleOut() + fadeOut(),
            ) {
                ButtonIcon(AppIcons.Check)
            }
        }
    }
}
