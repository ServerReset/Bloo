package com.bloo.bluelink.data

import java.util.UUID
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * The X-Fingerprint signature the Europe sign-in servers have required since mid-October 2026 (GitHub issue #11): every POST to
 * cci-api-eu.<brand>.com/auth/... carries an HMAC-SHA256 over the OneApp's identity headers, the timestamp and the body. An
 * unsigned call is refused, which is the "HTTP 400 [POST /domain/api/v1/auth/token]" Europe sign-in had been failing with.
 *
 * Ported from hyundai_kia_connect_api cci_fingerprint.py / cci_auth.py:
 *  - key     = client-id + client-name + client-version + client-os-code + the brand's three constants
 *  - message = the same identity + client-os-version + X-Timestamp + the body with ASCII whitespace removed
 * The gate checks the signature against the identity headers, so they are the Android OneApp build's, not the legacy ones.
 */
internal object EuCciFingerprint {
    const val CLIENT_VERSION = "1.4.0"
    const val CLIENT_OS_CODE = "android"
    const val CLIENT_OS_VERSION = "14"
    const val CLIENT_DEVICE_MODEL = "SM-S918B"
    const val CLIENT_NOTIFICATION_PROVIDER = "FCM"
    const val USER_AGENT = "okhttp/4.12.0"

    /** 9035 header missing, 9036 bad signature, 9037 timestamp out of window: the gate's own refusals. */
    private val GATE_REJECTIONS = setOf(9035, 9036, 9037)

    private val asciiWhitespace = Regex("[ \\t\\n\\u000B\\f\\r]+")

    fun sign(headers: Map<String, String>, key: List<String>, body: String = ""): String {
        val lower = headers.mapKeys { it.key.lowercase() }
        val identity = listOf("client-id", "client-name", "client-version", "client-os-code").joinToString("") { lower[it].orEmpty() }
        val message = identity + lower["client-os-version"].orEmpty() + lower["x-timestamp"].orEmpty() + body.replace(asciiWhitespace, "")
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec((identity + key.joinToString("")).toByteArray(), "HmacSHA256"))
        return mac.doFinal(message.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    /** Whether [status] + [body] is the gate refusing the signature, the one case worth retrying on the legacy route. */
    fun isGateRejection(status: Int, body: String): Boolean {
        if (status !in 400..499) return false
        val code = runCatching { (ApiHttp.json.parseToJsonElement(body) as? JsonObject)?.get("code")?.toString()?.trim('"')?.toInt() }
            .getOrNull()
        return code in GATE_REJECTIONS
    }

    /** The signed header set, with X-Timestamp and X-Fingerprint, for [config]'s brand. */
    fun headers(config: EuBrandConfig, deviceId: String, timezone: String, body: String = "", nowMillis: Long = System.currentTimeMillis()): Map<String, String> {
        val h = linkedMapOf(
            "client-id" to config.cciPackageId,
            "client-name" to config.oneAppBrand + "EU",
            "client-version" to CLIENT_VERSION,
            "client-os-code" to CLIENT_OS_CODE,
            "client-os-version" to CLIENT_OS_VERSION,
            "client-device-id" to deviceId,
            "client-device-model" to CLIENT_DEVICE_MODEL,
            "client-notification-provider-type" to CLIENT_NOTIFICATION_PROVIDER,
            "locale" to "EN",
            "timezone" to timezone,
            "App-Request-Id" to UUID.randomUUID().toString().replace("-", "").take(24).uppercase() + "_" + deviceId.replace("-", "") + "_AOS",
            "X-Brand" to config.oneAppBrand,
            "X-Region" to "eu",
            "User-Agent" to USER_AGENT,
            "Accept" to "*/*",
            "Accept-Language" to "en",
        )
        h["X-Timestamp"] = nowMillis.toString()
        h["X-Fingerprint"] = sign(h, config.fingerprintKey, body)
        return h
    }
}

/** What a signed call answered: its HTTP status and raw body. */
internal data class CciReply(val status: Int, val body: String)

/**
 * POSTs to the signed `cci-api-eu.<brand>.com[path]` route. [extra] adds the token headers the token-exchange needs; they are not
 * part of the signature.
 */
internal fun EuApi.cciSignedPost(
    path: String,
    query: String,
    deviceId: String,
    timezone: String,
    body: String? = null,
    extra: Map<String, String> = emptyMap(),
): CciReply {
    val headers = EuCciFingerprint.headers(config, deviceId, timezone, body.orEmpty())
    val builder = Request.Builder()
        .url("$cciApiUrl$path" + if (query.isNotBlank()) "?$query" else "")
        .post((body ?: "").toRequestBody(if (body != null) "application/json".toMediaType() else null))
    (headers + extra).forEach { (k, v) -> builder.header(k, v) }
    return client.newCall(builder.build()).execute().use { CciReply(it.code, it.body.string()) }
}

/**
 * The signed route first; if the gate refuses the signature (its constants rotate with app releases), the legacy unsigned route,
 * so a rotation or a rollback of the gate does not lock anyone out. Any other failure is reported as it is.
 */
internal suspend fun EuApi.cciAuthPost(
    signedPath: String,
    legacyService: String,
    query: String,
    deviceId: String,
    timezone: String,
    body: String? = null,
    cciAccessToken: String? = null,
    nonCcsToken: String? = null,
    exchangeableToken: String? = null,
): JsonObject {
    val extra = buildMap {
        if (cciAccessToken != null) put("authorization", "Bearer " + cciAccessToken.removePrefix("Bearer ").trim())
        if (nonCcsToken != null) put("Authentication", nonCcsToken)
        if (exchangeableToken != null) {
            put("exchangeable-token", exchangeableToken)
            put("non-ccs-token", nonCcsToken.orEmpty())
        }
    }
    val signed = cciSignedPost(signedPath, query, deviceId, timezone, body, extra)
    if (signed.status == 200) {
        return ApiHttp.json.parseToJsonElement(signed.body) as? JsonObject
            ?: throw BlueLinkException("Europe sign-in: $signedPath returned a non-object response")
    }
    if (EuCciFingerprint.isGateRejection(signed.status, signed.body)) {
        AppLog.log("Europe sign-in: the signature was refused on $signedPath (HTTP ${signed.status}); trying the legacy route")
        return cciPost(legacyService, body, query, deviceId, cciAccessToken, nonCcsToken, exchangeableToken, jsonBody = body != null)
    }
    AppLog.log("ERROR ${signed.status} POST $signedPath: ${signed.body.take(200)}")
    throw BlueLinkException("Europe sign-in failed (HTTP ${signed.status}) [POST $signedPath]", code = signed.status)
}
