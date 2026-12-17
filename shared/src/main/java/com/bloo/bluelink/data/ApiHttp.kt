package com.bloo.bluelink.data

import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor

/** The one HTTP stack and JSON parser every brand API client shares. */
object ApiHttp {
    /** A new device id in the upper-case form Canada and Kia US send; persist it, since the login grant is bound to it. */
    fun newDeviceId(): String = UUID.randomUUID().toString().uppercase(Locale.US)

    val json: Json = Json {
        // OEM payloads evolve faster than the models.
        ignoreUnknownKeys = true
        // Coerce mistyped fields rather than fail the decode; lenient for loose OEM JSON.
        isLenient = true
        coerceInputValues = true
    }

    /**
     * The whole call's cap, not just one socket read: connect and read timeouts reset with every
     * operation, so a stalled DNS lookup or a server trickling bytes can hold a call -- and the
     * account-wide command gate it runs under -- for many minutes (a field log showed one hung
     * `ownr/gvl` at 544 s, with every other command queued behind it). Generous next to a normal
     * reply, short next to the command path's own 3-minute cap.
     */
    const val CALL_TIMEOUT_SECONDS = 90L

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        // Counts what every call got, for the report (host + code, never a path or a value).
        .addInterceptor(ApiHealth.interceptor)
        .addInterceptor(
            // BASIC: no bodies, so credentials never reach the log; query strings are cut too ([withoutQuery]).
            HttpLoggingInterceptor { line -> AppLog.log(withoutQuery(line)) }.apply { level = HttpLoggingInterceptor.Level.BASIC },
        )
        .build()

    /** Short-timeout client for side calls (weather, updates), derived from [client] so it shares its pool and threads. */
    fun shortTimeoutClient(): OkHttpClient = client.newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        // The whole call stays short too, not just each read: the inherited 90 s cap is for car commands.
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    /** A logged request or response line with any URL query string cut, so a location or token in a query never reaches the log. */
    internal fun withoutQuery(line: String): String = query.replace(line, "?…")

    private val query = Regex("\\?\\S+")
}

/** Parse a body as JSON; a non-JSON body (WAF page, gateway 5xx, truncation) becomes a [BlueLinkException], not a crash. */
fun parseJsonOrThrow(json: Json, text: String, code: Int, message: String): JsonElement =
    runCatching { json.parseToJsonElement(text) }
        .getOrElse { throw BlueLinkException(message, code = code) }

/** A failed response's message: [pick] reads the brand's JSON error field, else a brand fallback. */
internal fun friendlyFailure(json: Json, body: String, brand: String, code: Int, pick: (JsonObject) -> String?): String {
    val msg = runCatching { json.parseToJsonElement(body).obj()?.let(pick) }.getOrNull()
    return msg?.takeIf { it.isNotBlank() } ?: "$brand request failed (HTTP $code)"
}

/**
 * Request skeleton for clients with in-band errors (Canada, Kia US): GET framing retry ([ResponseFraming]), non-2xx
 * throws, then the parsed root goes to [checkInBand] for the brand's own error codes.
 */
internal fun executeJson(
    client: OkHttpClient,
    json: Json,
    request: okhttp3.Request,
    friendly: (code: Int, body: String) -> String,
    checkInBand: (root: JsonElement, request: okhttp3.Request, httpCode: Int) -> Unit,
): JsonElement =
    ResponseFraming.retryOnceOnFreshConnection(request) { req ->
        client.newCall(req).execute().use { resp ->
            val text = resp.bodyWithSlowReadLog()
            if (!resp.isSuccessful) {
                val msg = friendly(resp.code, text)
                AppLog.log("ERROR ${resp.code} ${req.method} ${req.url.encodedPath}: $msg")
                throw BlueLinkException(msg, code = resp.code)
            }
            val root = if (text.isBlank()) JsonObject(emptyMap())
            else parseJsonOrThrow(json, text, resp.code, friendly(resp.code, text))
            checkInBand(root, req, resp.code)
            root
        }
    }
