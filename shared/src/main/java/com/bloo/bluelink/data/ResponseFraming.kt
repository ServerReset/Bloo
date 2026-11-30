package com.bloo.bluelink.data

import okhttp3.Request

/** Detects and recovers from malformed body framing (okio reading a chunk size and finding `{`, 0x7b). */
object ResponseFraming {
    fun isFramingFailure(t: Throwable): Boolean {
        var current: Throwable? = t
        var depth = 0
        while (current != null && depth < 5) {
            val message = current.message.orEmpty()
            if (message.contains("Expected leading [0-9a-fA-F] character") ||
                message.contains("Expected chunk size") ||
                message.contains("Invalid chunk") ||
                message.contains("unexpected end of stream")
            ) {
                return true
            }
            current = current.cause
            depth++
        }
        return false
    }

    /**
     * Runs [call] on [request]; if it fails with a framing failure, retries ONCE on a fresh
     * connection and returns that result. Anything else propagates untouched.
     */
    fun <T> retryOnceOnFreshConnection(request: Request, call: (Request) -> T): T {
        return try {
            call(request)
        } catch (t: Throwable) {
            if (request.method != "GET" || !isFramingFailure(t)) throw t
            AppLog.log(
                "Malformed response framing from ${request.url.host} " +
                    "(${request.method} ${request.url.encodedPath}) - retrying on a new connection.",
            )
            call(
                request.newBuilder()
                    .header("Connection", "close")
                    .build(),
            )
        }
    }

    /** A message worth showing a person, or null when [t] is not a framing failure. */
    fun userMessage(t: Throwable): String? =
        if (isFramingFailure(t)) {
            "The server sent a malformed response. Check your connection and try again."
        } else {
            null
        }
}

/** Times the body read, which the interceptor's headers-only timing misses (seconds on slow connections). */
fun okhttp3.Response.bodyWithSlowReadLog(): String {
    val startedAt = System.currentTimeMillis()
    val text = body.string()
    val bodyReadMs = System.currentTimeMillis() - startedAt
    if (bodyReadMs > 500) {
        AppLog.log(
            "${request.method} ${request.url.encodedPath}: response body " +
                "(${text.length} chars) took ${bodyReadMs}ms to download/read",
        )
    }
    return text
}
