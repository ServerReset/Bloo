package com.bloo.bluelink.data

/** The one exception the brand APIs throw; [code] is the HTTP status (null for network/parse failures). */
class BlueLinkException(
    message: String,
    cause: Throwable? = null,
    val code: Int? = null,
    /** The server said, after taking it, that the car did not carry the command out (not a network or session problem). */
    val carRefused: Boolean = false,
) : Exception(message, cause)
