package com.bloo.bluelink.car

import android.content.Context
import com.bloo.bluelink.ui.strings.BlooStrings
import com.bloo.bluelink.ui.strings.resolveLanguage
import com.bloo.bluelink.ui.strings.stringsFor

/** The app strings for the car surfaces (no Compose theme there), following the system locale. */
internal fun carStrings(context: Context): BlooStrings = stringsFor(
    resolveLanguage("system", context.resources.configuration.locales[0]?.language ?: ""),
)
