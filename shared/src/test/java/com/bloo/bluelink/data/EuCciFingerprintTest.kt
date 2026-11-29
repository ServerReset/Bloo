package com.bloo.bluelink.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pins the Europe sign-in signature (GitHub issue #11) to vectors computed independently from the reference library's formula
 * (HMAC-SHA256, key = identity + brand constants, message = identity + os version + timestamp + whitespace-free body).
 */
class EuCciFingerprintTest {

    private val kiaIdentity = mapOf(
        "client-id" to "com.kia.oneapp.eu",
        "client-name" to "KiaEU",
        "client-version" to "1.4.0",
        "client-os-code" to "android",
        "client-os-version" to "14",
        "X-Timestamp" to "1764400000000",
    )

    @Test
    fun `the signature matches the reference for an empty body`() {
        assertEquals(
            "890c77cd2be1e97ab98493f5b757a4ff25dffcbb536bc1747fe40620896b077f",
            EuCciFingerprint.sign(kiaIdentity, EuBrandConfig.KIA.fingerprintKey),
        )
    }

    @Test
    fun `the signature covers the body without its whitespace`() {
        assertEquals(
            "a2df8c3055358f8eb67574467bcb7240954df2e16d5d1a87a25e6ecce2658ebc",
            EuCciFingerprint.sign(kiaIdentity, EuBrandConfig.KIA.fingerprintKey, "{\"a\": 1,\n \"b\":\"x y\"}"),
        )
    }

    @Test
    fun `header names are matched without regard to case`() {
        val upper = kiaIdentity.mapKeys { it.key.uppercase() }
        assertEquals(
            EuCciFingerprint.sign(kiaIdentity, EuBrandConfig.KIA.fingerprintKey),
            EuCciFingerprint.sign(upper, EuBrandConfig.KIA.fingerprintKey),
        )
    }

    @Test
    fun `the signed headers carry each brand's OneApp identity and a signature over them`() {
        for (config in listOf(EuBrandConfig.HYUNDAI, EuBrandConfig.KIA, EuBrandConfig.GENESIS)) {
            val h = EuCciFingerprint.headers(config, deviceId = "dev-1", timezone = "+01:00", nowMillis = 1_764_400_000_000)
            assertEquals(config.cciPackageId, h["client-id"])
            assertEquals(config.oneAppBrand + "EU", h["client-name"])
            assertEquals(config.oneAppBrand, h["X-Brand"])
            assertEquals("1764400000000", h["X-Timestamp"])
            assertEquals(EuCciFingerprint.sign(h - "X-Fingerprint", config.fingerprintKey), h["X-Fingerprint"])
            assertTrue(h["App-Request-Id"]!!.endsWith("_dev1_AOS"))
        }
    }

    @Test
    fun `only the gate's own codes count as a signature refusal`() {
        assertTrue(EuCciFingerprint.isGateRejection(400, """{"code":9036,"message":"bad"}"""))
        assertTrue(EuCciFingerprint.isGateRejection(401, """{"code":"9035"}"""))
        assertFalse(EuCciFingerprint.isGateRejection(400, """{"code":9013}"""))
        assertFalse(EuCciFingerprint.isGateRejection(500, """{"code":9036}"""))
        assertFalse(EuCciFingerprint.isGateRejection(400, "not json"))
    }
}
