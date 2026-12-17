package com.bloo.bluelink.data

import java.io.IOException
import java.util.concurrent.ConcurrentSkipListMap
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Every HTTP answer since the process started, counted by host and outcome (a status code, or
 * the exception's class when the call failed). A field report then says whether a problem was
 * the car's server (many 5xx or timeouts on one host) or the app -- and it names no car, no
 * account and no URL path, only public host names and numbers.
 */
object ApiHealth {
    private val counts = ConcurrentSkipListMap<String, Long>()

    private fun key(host: String, outcome: String) = "$host $outcome"

    /** One answer: [outcome] is the HTTP code, or the exception's simple class name. */
    fun record(host: String, outcome: String) {
        counts.merge(key(host, outcome), 1L, Long::plus)
    }

    /** The counts so far, one "host outcome" line each, most frequent first (then by name). */
    fun lines(): List<String> = counts.entries
        .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
        .map { "${it.key} x${it.value}" }

    fun clear() = counts.clear()

    /** The interceptor that records every call this client makes: the code it got, or why it failed. */
    val interceptor: Interceptor = Interceptor { chain ->
        val host = chain.request().url.host
        try {
            chain.proceed(chain.request()).also { response: Response -> record(host, response.code.toString()) }
        } catch (e: IOException) {
            record(host, e.javaClass.simpleName)
            throw e
        }
    }
}
