package com.bloo.uicommon

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * The page under a row of tabs or tiles. Choosing another, the one shown steps out toward the side it came from and the next steps in
 * from the other, in the order of the tabs, while the space eases from the one's height to the other's. With less motion asked for they
 * only fade.
 */
@Composable
fun StepSwap(page: Int, modifier: Modifier = Modifier, content: @Composable ColumnScope.(page: Int) -> Unit) {
    val motion = BlooMotion.current
    AnimatedContent(
        targetState = page,
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopStart,
        transitionSpec = {
            val toward = if (targetState > initialState) SlideDirection.Start else SlideDirection.End
            val arrive = fadeIn(motion.appear(afterVanish = true))
            val leave = fadeOut(motion.vanish())
            val step = if (motion.still) {
                arrive togetherWith leave
            } else {
                (arrive + slideIntoContainer(toward, motion.arrive()) { it / StepFraction }) togetherWith
                    (leave + slideOutOfContainer(toward, motion.leave()) { it / StepFraction })
            }
            step using SizeTransform(clip = false) { _, _ -> motion.makeRoom() }
        },
        label = "stepSwap",
    ) { shown ->
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapGroup)) { content(shown) }
    }
}

/** How far a page travels as it steps: this fraction of its width. */
private const val StepFraction = 5
