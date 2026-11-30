package com.bloo.uicommon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bloo.bluelink.data.relativeLabel
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

/**
 * "5 min ago" for [millis], kept current without a clock in the caller. Holds the label in state and ticks
 * only as often as it can change (10s under a minute, 1 min under an hour, else 15 min). Null for no time;
 * blank when none is recorded.
 */
@Composable
fun rememberRelativeTime(millis: Long?): String? {
    if (millis == null) return null
    var label by remember(millis) { mutableStateOf(relativeLabel(millis)) }
    // Only while the app is on screen: a stopped activity keeps its composition, and a ticker would wake the CPU for nothing.
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(millis, owner) {
        owner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            label = relativeLabel(millis)
            while (true) {
                val age = System.currentTimeMillis() - millis
                delay(
                    when {
                        age < 60_000L -> 10_000L
                        age < 3_600_000L -> 60_000L
                        else -> 900_000L
                    },
                )
                label = relativeLabel(millis)
            }
        }
    }
    return label
}
