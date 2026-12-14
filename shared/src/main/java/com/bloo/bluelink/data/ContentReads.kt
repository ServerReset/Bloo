package com.bloo.bluelink.data

import androidx.core.net.toUri

import android.content.Context
import android.net.Uri

/** Reads a user-picked document via the content resolver, always closing the stream; null when it can't be read. */
fun Context.readUriText(uri: Uri): String? =
    runCatching { contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() } }.getOrNull()

/** [readUriText] for a document that is named by a string, as the sync file is. */
fun Context.readUriText(uri: String): String? = readUriText(uri.toUri())
