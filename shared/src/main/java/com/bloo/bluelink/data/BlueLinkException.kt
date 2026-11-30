package com.bloo.bluelink.data

/** The one exception the brand APIs throw; [code] is the HTTP status (null for network/parse failures). */
class BlueLinkException(
    message: String,
    cause: Throwable? = null,
    val code: Int? = null,
) : Exception(message, cause)
