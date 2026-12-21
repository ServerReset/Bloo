package com.bloo.bluelink.wear

import android.content.Context
import com.bloo.bluelink.data.PrefsMirror
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.serializer

/**
 * The watch's own language choice, made on the wrist: empty follows the system language (per-app picks apply).
 * Held in memory and on disk like [WearType], so a cold start (and background work) uses it once loaded;
 * until then, or when empty, the system language's record is used, English when that is unknown too.
 */
internal object WearLanguage {
    private val mirror = PrefsMirror("bloo_wear_language", serializer<String>(), "")
    val language: StateFlow<String> = mirror.value

    fun load(context: Context) = mirror.load(context)

    /** Sets the override tag ("" follows the system), kept at once. */
    fun set(context: Context, tag: String) {
        mirror.apply(context, tag)
    }

    /** The override tag, or null when following the system. For callers outside composition. */
    val activeTag: String? get() = language.value.takeIf { it.isNotEmpty() }
}

/** The watch's strings for [systemLanguage], with the wrist override honoured when one is set. */
fun wearStringsResolved(systemLanguage: String?): WearStrings =
    wearStringsFor(WearLanguage.activeTag ?: systemLanguage)
