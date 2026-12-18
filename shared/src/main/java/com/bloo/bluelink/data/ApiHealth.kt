package com.bloo.bluelink.data

import java.io.IOException
import java.util.concurrent.ConcurrentSkipListMap
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Every HTTP answer since the process started, counted by host and outcome (a status code, or
 * the exception's class when the call failed), with how long each host's calls took. A field
 * report then says whether a problem was the car's server (many 5xx or timeouts on one host) or
 * the app -- and it names no car, no account and no URL path, only public host names and numbers.
 */
object ApiHealth {
    private val counts = ConcurrentSkipListMap<String, Long>()
    private class Timing { var calls = 0L; var totalMs = 0L; var maxMs = 0L }
    private val timings = java.util.concurrent.ConcurrentHashMap<String, Timing>()

    private fun key(host: String, outcome: String) = "$host $outcome"

    /** One answer: [outcome] is the HTTP code, or the exception's simple class name; [ms] how long it took. */
    fun record(host: String, outcome: String, ms: Long = 0L) {
        counts.merge(key(host, outcome), 1L, Long::plus)
        val t = timings.computeIfAbsent(host) { Timing() }
        synchronized(t) {
            t.calls++
            t.totalMs += ms
            if (ms > t.maxMs) t.maxMs = ms
        }
    }

    /** The counts so far, one "host outcome" line each, most frequent first (then by name). */
    fun lines(): List<String> = counts.entries
        .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
        .map { "${it.key} x${it.value}" }

    /** How long each host took: calls, average and worst, by host name. A slow endpoint stands out beside its failures. */
    fun timingLines(): List<String> = timings.entries.sortedBy { it.key }.mapNotNull { (host, t) ->
        synchronized(t) {
            if (t.calls == 0L) null else "$host: ${t.calls} call(s), avg ${t.totalMs / t.calls}ms, max ${t.maxMs}ms"
        }
    }

    fun clear() {
        counts.clear()
        timings.clear()
    }

    /** The interceptor that records every call this client makes: the code it got (or why it failed) and how long it took. */
    val interceptor: Interceptor = Interceptor { chain ->
        val host = chain.request().url.host
        val startedAt = System.nanoTime()
        try {
            chain.proceed(chain.request()).also { response: Response ->
                record(host, response.code.toString(), (System.nanoTime() - startedAt) / 1_000_000)
            }
        } catch (e: IOException) {
            record(host, e.javaClass.simpleName, (System.nanoTime() - startedAt) / 1_000_000)
            throw e
        }
    }
}
