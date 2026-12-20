package com.bloo.bluelink.data

import com.bloo.bluelink.data.EuApi.Companion.sharedClient
import java.time.OffsetDateTime
import java.time.ZoneId
import kotlinx.serialization.json.JsonObject
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Whether the authorize landing means the firewall stopped the sign-in before it began: the WAF's
 * "abusing" page, or the server's /error?status=400 landing (the two signals the reference library reads). */
internal fun authorizeBlocked(finalUrl: String, body: String): Boolean =
    body.contains("abusing", ignoreCase = true) || finalUrl.contains("/error?status=400")

/** Hyundai EU's OneApp/CCI sign-in, the flow that replaces the legacy IDPConnect one. */
// The reference library's mobile UA: the login server answers a 2012-era UA differently, and only
// the current one is proven against every Europe brand's authorize endpoint.
private const val MOZILLA_UA =
    "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/120.0.0.0 Mobile Safari/537.36"

/** The `country` the Europe authorize URL carries, for every account in the region (as hyundai_kia_connect_api sends). */
private const val EU_LOGIN_COUNTRY = "de"

/** CCI/OneApp sign-in (Hyundai EU): the flow that bypasses the IDPConnect WAF. */
internal suspend fun EuApi.loginCci(username: String, password: String, deviceId: String, pin: String?): EuSession {
    // One cookie jar; signin's client must not follow redirects, so the 302 Location's code is readable.
    val store = mutableListOf<Cookie>()
    val jar = object : CookieJar {
        // A cookie is the same cookie only with the same name, domain and path (as a browser and the reference's session keep them),
        // and goes only to the URLs it matches: one name set at two paths during the redirects must not overwrite the other.
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            store.removeAll { e -> cookies.any { it.name == e.name && it.domain == e.domain && it.path == e.path } }
            store.addAll(cookies)
        }
        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            store.removeAll { it.expiresAt < now }
            return store.filter { it.matches(url) }
        }
    }
    val follow = sharedClient.newBuilder().cookieJar(jar).followRedirects(true).build()
    val noFollow = sharedClient.newBuilder().cookieJar(jar).followRedirects(false).build()

    // The OneApp authorize expects the mobile UA with the _CCS_APP_AOS suffix.
    val mobileUa = MOZILLA_UA + "_CCS_APP_AOS"
    fun idp(url: String) = Request.Builder().url(url).header("User-Agent", mobileUa)

    // 1. authorize with the OneApp client_id (passes the WAF). country=de for every European account, as the reference library sends:
    // the phone's own country here was a guess, and a Kia account that signs in through the reference was sent back to the login
    // page by Bloo (#11).
    val authorizeUrl = "$loginFormHost/auth/api/v2/user/oauth2/authorize" +
        "?response_type=code&client_id=$oneAppClientId&redirect_uri=$oneAppRedirectUri" +
        "&lang=en&state=ccsp&country=$EU_LOGIN_COUNTRY"
    follow.newCall(idp(authorizeUrl).get().build()).execute().use { resp ->
        val body = runCatching { resp.body.string() }.getOrDefault("")
        if (authorizeBlocked(resp.request.url.toString(), body)) {
            AppLog.log("Europe authorize blocked, landed on ${resp.request.url.encodedPath}")
            throw BlueLinkException(
                "Europe sign-in was blocked by the ${Brand.shortLabel(brand)} server's firewall. This is a server-side block, " +
                    "not your credentials - try again later.",
            )
        }
    }

    // 2. RSA public key (JWK), same as the legacy flow.
    val certRoot = call(idp("$loginFormHost/auth/api/v1/accounts/certs").get().build(), follow)
    val jwk = certRoot.path("retValue") as? JsonObject
        ?: throw BlueLinkException("Europe sign-in: could not fetch the login key")
    val kid = jwk.path("kid").str().orEmpty()
    val encryptedPw = rsaEncryptHex(
        password,
        jwk.path("n").str() ?: throw BlueLinkException("Europe sign-in: bad login key"),
        jwk.path("e").str() ?: throw BlueLinkException("Europe sign-in: bad login key"),
    )

    // 3. signin (form POST, do NOT follow) - pull `code` from the 302 Location.
    val signinForm = FormBody.Builder()
        .add("client_id", oneAppClientId)
        .add("encryptedPassword", "true")
        .add("password", encryptedPw)
        .add("redirect_uri", oneAppRedirectUri)
        .add("scope", "")
        .add("nonce", "")
        .add("state", "ccsp")
        .add("username", username)
        .add("connector_session_key", "")
        .add("kid", kid)
        .add("_csrf", "")
        .build()
    val location = noFollow.newCall(
        idp("$loginFormHost/auth/account/signin").post(signinForm).build(),
    ).execute().use { resp ->
        if (resp.code != 302) {
            throw BlueLinkException(
                "Europe sign-in failed (HTTP ${resp.code}) - check your ${Brand.shortLabel(brand)} account email and password",
                code = resp.code,
            )
        }
        resp.header("location").orEmpty()
    }
    val code = Regex("[?&]code=([^&]+)").find(location)?.groupValues?.get(1)
        ?: throw BlueLinkException(signinRejection(location, password.length).also {
            // Where the sign-in sent us, without any values: enough to tell a wrong password from a consent page or a changed flow.
            AppLog.log("Europe sign-in: no code, redirected to ${location.substringBefore('?')} with ${queryNames(location)}: $it")
        })

    // 4. exchange the code at the CCI API for the CCI token set.
    val cci = cciAuthPost(
        signedPath = "/auth/v1/token",
        legacyService = "v1/auth/token",
        query = "code=$code",
        deviceId = deviceId,
        timezone = cciTimezoneOffset(),
    )
    val cciAccess = cci.path("accessToken").str().orEmpty()
    val nonCcs = cci.path("nonCcsToken").str().orEmpty()
    val exchangeable = cci.path("exchangeableAccessToken").str().orEmpty()
    if (cciAccess.isBlank()) throw BlueLinkException("Europe sign-in: CCI token exchange returned no access token")

    // 5. exchange the CCI token for a CCS token (usable on the legacy ccapi:8080 endpoints).
    val ccs = ccsExchange(deviceId, cciAccess, nonCcs, exchangeable)

    return EuSession(
        // Bare token: the headers prepend "Bearer " ("Bearer Bearer" 403s).
        token = ccs.removePrefix("Bearer ").trim(),
        refresh = cci.path("refreshToken").str(),
        deviceId = deviceId,
        pin = pin,
        cci = CciTokens(
            cciAccessToken = cciAccess,
            exchangeableToken = exchangeable,
            exchangeableRefreshToken = cci.path("exchangeableRefreshToken").str(),
            nonCcsToken = nonCcs,
            nonCcsRefreshToken = cci.path("nonCcsRefreshToken").str(),
            idToken = cci.path("idToken").str(),
        ),
    )
}

/**
 * CCS exchange: CCI access token -> CCS token the legacy endpoints accept
 * (`token-exchange?serviceType=CCS`). Returns the bare CCS token string.
 */
internal suspend fun EuApi.ccsExchange(
    deviceId: String,
    cciAccessToken: String,
    nonCcsToken: String,
    exchangeableToken: String,
): String {
    val resp = cciAuthPost(
        signedPath = "/auth/v1/token-exchange",
        legacyService = "v1/auth/token-exchange",
        query = "serviceType=CCS",
        deviceId = deviceId,
        timezone = cciTimezoneOffset(),
        cciAccessToken = cciAccessToken,
        nonCcsToken = nonCcsToken,
        exchangeableToken = exchangeableToken,
    )
    val token = resp.path("accessToken").str() ?: resp.path("ccsAccessToken").str()
    return token?.takeIf { it.isNotBlank() }
        ?: throw BlueLinkException("Europe sign-in: CCS token exchange returned no access token")
}

/** Refresh the CCI set (`v2/auth/token-refresh`) and re-exchange the CCS token, which can't refresh alone. */
internal suspend fun EuApi.refreshCci(session: EuSession): EuSession {
    val deviceId = session.deviceId
    val body = buildString {
        append("{")
        append("\"accessToken\":\"").append(session.cci.cciAccessToken.orEmpty().removePrefix("Bearer ").trim()).append("\",")
        append("\"refreshToken\":\"").append(session.refresh.orEmpty()).append("\",")
        append("\"exchangeableAccessToken\":\"").append(session.cci.exchangeableToken.orEmpty()).append("\",")
        append("\"exchangeableRefreshToken\":\"").append(session.cci.exchangeableRefreshToken.orEmpty()).append("\",")
        append("\"nonCcsToken\":\"").append(session.cci.nonCcsToken.orEmpty()).append("\",")
        append("\"nonCcsRefreshToken\":\"").append(session.cci.nonCcsRefreshToken.orEmpty()).append("\",")
        append("\"idToken\":\"").append(session.cci.idToken.orEmpty()).append("\"")
        append("}")
    }
    // The signed route carries no token headers: the token set is in the body, which the signature covers.
    val data = cciAuthPost(
        signedPath = "/auth/v2/token-refresh",
        legacyService = "v2/auth/token-refresh",
        query = "",
        deviceId = deviceId,
        timezone = cciTimezoneOffset(),
        body = body,
    )
    val cciAccess = data.path("accessToken").str() ?: session.cci.cciAccessToken.orEmpty()
    val nonCcs = data.path("nonCcsToken").str() ?: session.cci.nonCcsToken.orEmpty()
    val exchangeable = data.path("exchangeableAccessToken").str() ?: session.cci.exchangeableToken.orEmpty()
    val ccs = ccsExchange(deviceId, cciAccess, nonCcs, exchangeable)
    return session.copy(
        // Bare token: the headers prepend "Bearer " ("Bearer Bearer" 403s).
        token = ccs.removePrefix("Bearer ").trim(),
        refresh = data.path("refreshToken").str() ?: session.refresh,
        cci = CciTokens(
            cciAccessToken = cciAccess,
            exchangeableToken = exchangeable,
            exchangeableRefreshToken = data.path("exchangeableRefreshToken").str() ?: session.cci.exchangeableRefreshToken,
            nonCcsToken = nonCcs,
            nonCcsRefreshToken = data.path("nonCcsRefreshToken").str() ?: session.cci.nonCcsRefreshToken,
            idToken = data.path("idToken").str() ?: session.cci.idToken,
        ),
    )
}

/** POST to the CCI API's `/domain/api/[service]` with the OneApp headers; [jsonBody] for the refresh call. */
internal suspend fun EuApi.cciPost(
    service: String,
    body: String?,
    query: String,
    deviceId: String,
    cciAccessToken: String? = null,
    nonCcsToken: String? = null,
    exchangeableToken: String? = null,
    jsonBody: Boolean = false,
): JsonObject {
    val builder = Request.Builder()
        .url("$cciApiUrl/domain/api/$service" + if (query.isNotBlank()) "?$query" else "")
        .post((body ?: "").toRequestBody(if (jsonBody) "application/json".toMediaType() else null))
        .header("client-id", cciPackageId)
        .header("client-name", cciClientName)
        .header("client-version", cciClientVersion)
        .header("client-os-code", "ios")
        .header("client-os-version", cciClientOsVersion)
        .header("client-device-id", deviceId)
        .header("client-device-model", "iPhone")
        .header("client-notification-provider-type", cciNotificationProvider)
        .header("locale", "EN")
        .header("timezone", cciTimezoneOffset())
        .header("Accept", "application/json")
        .header("Accept-Language", "en")
        .header("User-Agent", "okhttp/3.12.0")
    if (nonCcsToken != null) builder.header("Authentication", nonCcsToken)
    if (cciAccessToken != null) builder.header("authorization", "Bearer " + cciAccessToken.removePrefix("Bearer ").trim())
    if (exchangeableToken != null) {
        builder.header("exchangeable-token", exchangeableToken)
        builder.header("non-ccs-token", nonCcsToken ?: "")
    }
    return call(builder.build()) as? JsonObject
        ?: throw BlueLinkException("Europe sign-in: CCI returned a non-object response")
}

/** The current UTC offset of Europe/Berlin as "+HH:MM", which the CCI API expects. */
internal fun cciTimezoneOffset(): String {
    val offset = OffsetDateTime.now(ZoneId.of("Europe/Berlin")).offset
    val id = offset.id
    return when {
        id == "Z" -> "+00:00"
        id.length == 6 -> id          // already +HH:MM
        else -> id                    // e.g. +02:00
    }
}

/**
 * What a sign-in that came back without a code means, from where it redirected (as the reference library reads it): the server's own
 * error, a one-time consent still to give, or the login page again. A password longer than 20 characters gets a hint: some Europe
 * accounts only hold its first 20.
 */
internal fun EuApi.signinRejection(location: String, passwordLength: Int): String {
    val brandName = Brand.shortLabel(brand)
    val query = location.substringAfter('?', "")
    fun param(name: String) = query.split('&').firstOrNull { it.startsWith("$name=") }?.substringAfter('=')
        ?.let { java.net.URLDecoder.decode(it, "UTF-8") }
    val error = param("error")
    val description = param("error_description")
    return when {
        error != null && description?.trim()?.equals("invalid credentials", ignoreCase = true) == true ->
            "$brandName says the email or password is wrong."
        error != null -> "$brandName refused the sign-in: ${description ?: error}."
        location.contains("/web/v1/user/authorization", true) || location.contains("authorization", true) ->
            "$brandName needs a one-time consent in the official app or website first, then try again."
        else -> buildString {
            append("$brandName sent the sign-in back to its login page. Check your $brandName account email and password.")
            if (passwordLength > 20) append(" If your password is longer than 20 characters, try just its first 20: some accounts only keep those.")
        }
    }
}

/** The parameter names of [url]'s query, without their values, for the log. */
internal fun queryNames(url: String): String =
    url.substringAfter('?', "").split('&').filter { it.isNotBlank() }.joinToString(",") { it.substringBefore('=') }.ifBlank { "no query" }
