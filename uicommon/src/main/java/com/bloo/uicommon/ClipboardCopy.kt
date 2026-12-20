package com.bloo.uicommon

import android.content.ClipData
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.ClipEntry

/**
 * The most characters one copy puts on the clipboard. Android hands the whole clip to the system in one Binder call, which fails
 * (TransactionTooLargeException, a crash) past about a megabyte; a report with the whole activity log was 12.7 MB. This keeps well under
 * that, and the full text is always available through "Save to Downloads".
 */
public const val ClipboardMaxChars = 200_000

/** A smaller try for when even [ClipboardMaxChars] is refused (a busy or low-memory phone). */
private const val ClipboardFallbackChars = 20_000

/**
 * Copies [text] without ever crashing the app: text over [ClipboardMaxChars] keeps its start (the build and device lines) and its end (the
 * newest activity) with a marker between, and a refused copy retries smaller. Returns whether the WHOLE text was copied; false means it was
 * shortened or could not be copied, so the caller can say so.
 */
public suspend fun Clipboard.copyText(label: String, text: String, leftOutTemplate: String = "… %1\$s characters left out (the report is too big to copy: use Save to Downloads for all of it) …"): Boolean {
    val whole = text.length <= ClipboardMaxChars
    val clipped = if (whole) text else shorten(text, ClipboardMaxChars, leftOutTemplate)
    return try {
        setClipEntry(ClipEntry(ClipData.newPlainText(label, clipped)))
        whole
    } catch (e: RuntimeException) {
        try {
            setClipEntry(ClipEntry(ClipData.newPlainText(label, shorten(text, ClipboardFallbackChars, leftOutTemplate))))
        } catch (_: RuntimeException) {
            // Nothing more to try: a failed copy must never take the app down.
        }
        false
    }
}

/** [text] cut to about [max] characters: its first tenth and its last nine tenths, with a marker where the middle was. */
public fun shorten(text: String, max: Int, leftOutTemplate: String = "… %1\$s characters left out (the report is too big to copy: use Save to Downloads for all of it) …"): String {
    if (text.length <= max) return text
    val head = max / 10
    val tail = max - head
    val cut = text.length - head - tail
    return text.take(head) + "\n\n" + leftOutTemplate.replace("%1\$s", cut.toString()) + "\n\n" + text.takeLast(tail)
}
