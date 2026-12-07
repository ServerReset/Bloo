package com.bloo.uicommon

import androidx.compose.runtime.Composable

/**
 * Names the composition of [content] in a system trace, so a trace of a swipe shows which part of a page costs what to build. It marks
 * composition only (children included), not measure, layout or draw. With no trace running, [android.os.Trace.beginSection] returns at
 * once, so it is free to leave in. No try/finally: Compose does not allow one around composable calls, and a composition that throws
 * crashes the app anyway.
 */
@Composable
inline fun Traced(name: String, content: @Composable () -> Unit) {
    android.os.Trace.beginSection(name)
    content()
    android.os.Trace.endSection()
}
