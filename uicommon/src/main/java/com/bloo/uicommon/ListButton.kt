package com.bloo.uicommon

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import com.bloo.uicommon.ButtonIcon
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.ButtonTargetHeight
import com.bloo.uicommon.ButtonLabelStyle
import com.bloo.uicommon.ButtonIconGap
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.ChipPaddingH
import com.bloo.uicommon.GroupWeightProportional
import com.bloo.uicommon.MorphButton
import com.bloo.uicommon.TitleSubtitle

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
