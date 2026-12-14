package com.bloo.bluelink.data

/** One remote command the app sent, as the history list shows it. */
data class RemoteAction(
    val id: String,
    val action: String,
    val timestamp: String,
    val status: String,
    val details: String? = null,
)
