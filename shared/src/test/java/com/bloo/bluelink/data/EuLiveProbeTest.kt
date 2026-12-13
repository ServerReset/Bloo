package com.bloo.bluelink.data

import java.io.File
import kotlinx.coroutines.runBlocking
import okhttp3.Request
import org.junit.Assume.assumeTrue
import kotlin.test.Test
import kotlin.test.fail

/**
 * A live check of every Europe brand against its real servers, with no account: it proves each brand's configuration is one the
 * servers accept, as far as a sign-in can go without a real password.
 *
 *  1. Device registration: needs the brand's service id, application id and a valid Stamp, and the right host and port. A wrong
 *     value in any of them is refused; success returns a device id.
 *  2. The OneApp authorize page, with the brand's OneApp client id and redirect: an unknown client or redirect is an error page,
 *     and a WAF block says "abusing".
 *  3. The whole sign-in with a made-up address and password: it must get past the login key and reach the password check, so the
 *     only acceptable failure is a credential rejection.
 *
 * Skipped unless BLOO_LIVE_EU is set; run by the eu-live job in .github/workflows/screens.yml. The CI log is public, so it reports
 * only brand names, steps and HTTP codes.
 */
class EuLiveProbeTest {

    @Test
    fun `every Europe brand reaches the password check on its live servers`() {
        assumeTrue(System.getenv("BLOO_LIVE_EU") != null)
        val report = StringBuilder()
        val failures = mutableListOf<String>()
        fun line(s: String) { report.appendLine(s); println(s) }

        for (brand in listOf(Brand.HYUNDAI_EU, Brand.KIA_EU, Brand.GENESIS_EU)) {
            val api = EuApi(brand)
            val deviceId = runCatching { runBlocking { api.register() } }
            if (deviceId.isSuccess && deviceId.getOrNull().orEmpty().isNotBlank()) {
                line("$brand register: PASS (device id issued)")
            } else {
                line("$brand register: FAIL ${deviceId.exceptionOrNull()?.message}")
                failures += "$brand register"
            }

            val authorizeUrl = "${api.loginFormHost}/auth/api/v2/user/oauth2/authorize" +
                "?response_type=code&client_id=${api.oneAppClientId}&redirect_uri=${api.oneAppRedirectUri}" +
                "&lang=en&state=ccsp&country=gb"
            val (authCode, body) = runCatching {
                api.client.newCall(Request.Builder().url(authorizeUrl).build()).execute().use { it.code to it.body.string() }
            }.getOrElse { -1 to (it.message ?: "") }
            val authorizeOk = authCode == 200 && !body.contains("abusing", true) &&
                !body.contains("invalid_client", true) && !body.contains("invalid client", true) &&
                !(body.contains("redirect_uri", true) && body.contains("mismatch", true))
            line("$brand authorize: ${if (authorizeOk) "PASS" else "FAIL"} (HTTP $authCode)")
            if (!authorizeOk) failures += "$brand authorize"

            // The signed code exchange with a made-up code: a good signature gets past the gate to a code error; a bad one is
            // refused by the gate itself (9035/9036/9037). This checks each brand's signing constants live (issue #11).
            val signed = runCatching {
                api.cciSignedPost("/auth/v1/token", "code=bloo-probe-not-a-code", deviceId.getOrNull() ?: "x", cciTimezoneOffset())
            }.getOrNull()
            val signatureOk = signed != null && !EuCciFingerprint.isGateRejection(signed.status, signed.body) && signed.status in 200..499
            val code = signed?.body?.let { Regex("\"code\"\\s*:\\s*\"?(\\d+)").find(it)?.groupValues?.get(1) }
            line("$brand signed exchange: ${if (signatureOk) "PASS" else "FAIL"} (HTTP ${signed?.status}, code $code)")
            if (!signatureOk) failures += "$brand signature"

            val signIn = runCatching {
                runBlocking { api.loginCci("bloo.probe.nobody@example.com", "not-a-real-password-1", deviceId.getOrNull() ?: "x", null) }
            }
            val message = signIn.exceptionOrNull()?.message.orEmpty()
            val reachedPasswordCheck = signIn.isFailure &&
                listOf("check your", "rejected", "wrong", "refused", "login page").any { message.contains(it, true) }
            line("$brand sign-in with a made-up account: ${if (reachedPasswordCheck) "PASS" else "FAIL"} ($message)")
            if (!reachedPasswordCheck) failures += "$brand sign-in"
        }

        File("build/eu-live.txt").apply { parentFile?.mkdirs() }.writeText(report.toString())
        if (failures.isNotEmpty()) fail("Europe live probe failed: $failures")
    }
}
