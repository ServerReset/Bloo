package com.bloo.uicommon

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * When the user last touched anything (uptime millis). The tilt stops reacting after [AmbientIdleMs] untouched, to stop idle redraws
 * and heat; a touch resumes it.
 */
class AmbientActivity {
    // Seeded to "now", so the tilt is live at first.
    var lastTouchMs by mutableLongStateOf(android.os.SystemClock.uptimeMillis())
}

val LocalAmbientActivity = staticCompositionLocalOf<AmbientActivity?> { null }

/**
 * Sees every pointer event in the Initial pass without consuming it, so [AmbientActivity] knows the app is in use.
 * Writes are rate-limited.
 */
fun Modifier.observeUserActivity(activity: AmbientActivity?): Modifier =
    if (activity == null) this else this.pointerInput(activity) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial)
                val now = android.os.SystemClock.uptimeMillis()
                if (now - activity.lastTouchMs > 250L) activity.lastTouchMs = now
            }
        }
    }
