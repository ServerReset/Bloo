package com.bloo.bluelink.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.awaitPointerEventScope
import androidx.compose.ui.input.pointer.awaitPointerEvent

/**
 * When the user last touched anything (uptime millis). The tilt stops reacting after [AmbientIdleMs] untouched, to stop idle redraws
 * and heat; a touch resumes it.
 */
internal class AmbientActivity {
    // Seeded to "now", so the tilt is live at first.
    var lastTouchMs by mutableLongStateOf(android.os.SystemClock.uptimeMillis())
}

internal val LocalAmbientActivity = staticCompositionLocalOf<AmbientActivity?> { null }

/**
 * Sees every pointer event in the Initial pass without consuming it, so [AmbientActivity] knows the app is in use.
 * Writes are rate-limited.
 */
internal fun Modifier.observeUserActivity(activity: AmbientActivity?): Modifier =
    if (activity == null) this else this.pointerInput(activity) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial)
                val now = android.os.SystemClock.uptimeMillis()
                if (now - activity.lastTouchMs > 250L) activity.lastTouchMs = now
            }
        }
    }
