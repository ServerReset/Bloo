package com.bloo.bluelink.data

import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.Request

/**
 * The three Europe brands share one [EuApi]; everything that tells them apart is [EuBrandConfig]. These pin each brand's values to
 * the reference (hyundai_kia_connect_api KiaUvoApiEU.py), check the stamp each brand sends decodes back to its own app id, and that
 * the request headers and sign-in hosts follow the brand rather than defaulting to Hyundai's.
 */
class EuBrandConfigTest {

    private val euBrands = listOf(Brand.HYUNDAI_EU, Brand.KIA_EU, Brand.GENESIS_EU)

    @Test
    fun `every Europe brand has its own config and nothing else has one`() {
        assertEquals(EuBrandConfig.HYUNDAI, EuBrandConfig.of(Brand.HYUNDAI_EU))
        assertEquals(EuBrandConfig.KIA, EuBrandConfig.of(Brand.KIA_EU))
        assertEquals(EuBrandConfig.GENESIS, EuBrandConfig.of(Brand.GENESIS_EU))
        Brand.entries.filterNot { it.isEurope }.forEach { brand ->
            assertFailsWith<IllegalArgumentException>(brand.name) { EuBrandConfig.of(brand) }
        }
        assertEquals(euBrands, Brand.entries.filter { it.isEurope })
    }

    @Test
    fun `brand values match the reference`() {
        with(EuBrandConfig.KIA) {
            assertEquals("a2b8469b-30a3-4361-8e13-6fceea8fbe74", appId)
            assertEquals("https://idpconnect-eu.kia.com", loginFormHost)
            assertEquals("APNS", pushType)
            assertEquals("01b36c86-79e8-486c-8009-15f2ad88d670", oneAppClientId)
            assertEquals("https://oneapp.kia.com/redirect", oneAppRedirectUri)
            assertEquals("https://cci-api-eu.kia.com", cciApiUrl)
            assertEquals("com.kia.oneapp.eu", cciPackageId)
            assertEquals("kia", cciClientName)
            assertEquals("27", cciClientOsVersion)
            assertEquals("IOS_APPSTORE", cciNotificationProvider)
        }
        with(EuBrandConfig.GENESIS) {
            assertEquals("f11f2b86-e0e7-4851-90df-5600b01d8b70", appId)
            assertEquals("https://idpconnect-eu.genesis.com", loginFormHost)
            assertEquals("GCM", pushType)
            assertEquals("50e3b8b0-ced5-43b7-8a42-f86ac92fe50e", oneAppClientId)
            assertEquals("https://oneapp.genesis.com/redirect", oneAppRedirectUri)
            assertEquals("https://cci-api-eu.genesis.com", cciApiUrl)
            assertEquals("com.genesis.oneapp.eu", cciPackageId)
            assertEquals("genesis", cciClientName)
            assertEquals("APNS", cciNotificationProvider)
        }
        // Hyundai keeps exactly what the stamp code always used.
        assertEquals(EuStamp.APP_ID, EuBrandConfig.HYUNDAI.appId)
        assertEquals(EuStamp.CFB, EuBrandConfig.HYUNDAI.cfb)
        // Backend hosts and service ids.
        assertEquals("https://prd.eu-ccapi.kia.com:8080", Brand.KIA_EU.baseUrl)
        assertEquals("fdc85c00-0a2f-4c64-bcb4-2cfb1500730a", Brand.KIA_EU.clientId)
        assertEquals("https://prd-eu-ccapi.genesis.com", Brand.GENESIS_EU.baseUrl) // 443, unlike the others
        assertEquals("3020afa2-30ff-412a-aa51-d28fbe901e10", Brand.GENESIS_EU.clientId)
    }

    @Test
    fun `each brand's stamp decodes back to its own app id and time`() {
        // The stamp is the CFB XOR "appId:seconds"; XORing it with the same CFB must give the plain text back, in full (the CFB
        // is longer than the text, so nothing is cut off).
        for (config in listOf(EuBrandConfig.HYUNDAI, EuBrandConfig.KIA, EuBrandConfig.GENESIS)) {
            val seconds = 1_764_400_000L
            val stamp = Base64.getDecoder().decode(EuStamp.generate(config.appId, config.cfb, seconds))
            val cfb = Base64.getDecoder().decode(config.cfb)
            val plain = String(ByteArray(stamp.size) { (stamp[it].toInt() xor cfb[it].toInt()).toByte() })
            assertEquals("${config.appId}:$seconds", plain)
        }
    }

    @Test
    fun `request headers carry the brand's service and application ids`() {
        for (brand in euBrands) {
            val api = EuApi(brand)
            val request = with(api) { Request.Builder().url("https://example.com/").apiHeaders() }.build()
            assertEquals(brand.clientId, request.header("ccsp-service-id"), brand.name)
            assertEquals(EuBrandConfig.of(brand).appId, request.header("ccsp-application-id"), brand.name)
            assertEquals(brand.host, request.header("Host"), brand.name)
            val stamp = Base64.getDecoder().decode(request.header("Stamp")!!)
            val cfb = Base64.getDecoder().decode(EuBrandConfig.of(brand).cfb)
            val plain = String(ByteArray(stamp.size) { (stamp[it].toInt() xor cfb[it].toInt()).toByte() })
            assertTrue(plain.startsWith(EuBrandConfig.of(brand).appId + ":"), brand.name)
            assertEquals(EuBrandConfig.of(brand).loginFormHost, api.loginFormHost)
            assertEquals(EuBrandConfig.of(brand).cciApiUrl, api.cciApiUrl)
        }
    }

    private fun fastening(state: Int) = buildJsonObject {
        putJsonObject("Green") {
            putJsonObject("ChargingInformation") {
                putJsonObject("ConnectorFastening") { put("State", state) }
            }
        }
    }

    @Test
    fun `a fastening state of 0 means unplugged only on Hyundai`() {
        assertEquals(0, EuApi(Brand.HYUNDAI_EU).parseStatus(fastening(0)).evStatus?.batteryPlugin)
        // Kia and Genesis read 0 for a plugged, idle connector too, so 0 is unknown there.
        assertNull(EuApi(Brand.KIA_EU).parseStatus(fastening(0)).evStatus?.batteryPlugin)
        assertNull(EuApi(Brand.GENESIS_EU).parseStatus(fastening(0)).evStatus?.batteryPlugin)
        for (brand in euBrands) {
            assertEquals(EvStatus.PLUG_TYPE_UNKNOWN, EuApi(brand).parseStatus(fastening(1)).evStatus?.batteryPlugin, brand.name)
        }
    }

    @Test
    fun `the Europe brands are listed, round-trip and share Europe's rules`() {
        // The picker lists them in the same order as every region (Hyundai, Genesis, Kia), so a region switch moves no button.
        assertEquals(listOf(Brand.HYUNDAI_EU, Brand.GENESIS_EU, Brand.KIA_EU), Brand.brandsForRegion(Brand.REGION_EU))
        for (brand in euBrands) {
            assertEquals(brand, Brand.fromIndicator(brand.code))
            assertTrue(brand.capabilities.chargeLimits, brand.name)
        }
        assertEquals(euBrands.size, euBrands.map { it.code }.toSet().size)
        assertEquals(Brand.entries.size, Brand.entries.map { it.code }.toSet().size)
        assertEquals("Kia", Brand.shortLabel(Brand.KIA_EU))
        assertEquals("Genesis", Brand.shortLabel(Brand.GENESIS_EU))
    }
}
