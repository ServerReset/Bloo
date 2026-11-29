package com.bloo.bluelink.data

/**
 * What differs between the three Europe brands on their shared CCAPI backend: the app identity the Stamp header is built from, the
 * sign-in hosts, and the OneApp / CCI client the sign-in presents. Everything else about Europe (the endpoints, the CCS2 status, the
 * commands) is the same for all three, which is why one [EuApi] serves them.
 *
 * Values from hyundai_kia_connect_api KiaUvoApiEU.py (its per-brand block in `__init__`), the reference [EuApi] was ported from.
 */
data class EuBrandConfig(
    /** The CCAPI application id, sent as `ccsp-application-id` and folded into the Stamp. */
    val appId: String,
    /** The Stamp's XOR seed, base64 (see [EuStamp]). */
    val cfb: String,
    /** The identity server the sign-in form and token calls go to. */
    val loginFormHost: String,
    /** The push service the device registers as. */
    val pushType: String,
    val oneAppClientId: String,
    val oneAppRedirectUri: String,
    val cciApiUrl: String,
    val cciPackageId: String,
    val cciClientName: String,
    val cciClientOsVersion: String,
    val cciNotificationProvider: String,
    /**
     * Whether a connector-fastening state of 0 means the cable is out. True for Hyundai, whose CCS2 profile tracks the cable with it;
     * Kia and Genesis read 0 for a plugged, idle connector as well, so there 0 is "unknown", not "unplugged".
     */
    val fasteningZeroMeansUnplugged: Boolean,
    /** The brand as the OneApp names itself in `X-Brand` and `client-name` ("Hyundai" -> "HyundaiEU"). */
    val oneAppBrand: String,
    /**
     * The OneApp's X-Fingerprint signing constants (secret, piece, suffix, in that order). They rotate with app releases;
     * these are the Android 1.4.0 ones the reference library verified live. See [EuCciFingerprint].
     */
    val fingerprintKey: List<String>,
) {
    val cciClientVersion: String get() = "1.3.3"

    companion object {
        val HYUNDAI = EuBrandConfig(
            appId = "014d2225-8495-4735-812d-2616334fd15d",
            cfb = "RFtoRq/vDXJmRndoZaZQyfOot7OrIqGVFj96iY2WL3yyH5Z/pUvlUhqmCxD2t+D65SQ=",
            loginFormHost = "https://idpconnect-eu.hyundai.com",
            pushType = "GCM",
            oneAppClientId = "4f4953b5-02e1-4dbc-8599-87e983ee1be5",
            oneAppRedirectUri = "https://oneapp.hyundai.com/redirect",
            cciApiUrl = "https://cci-api-eu.hyundai.com",
            cciPackageId = "com.hyundai.oneapp.eu",
            cciClientName = "hyundai",
            cciClientOsVersion = "18.7",
            cciNotificationProvider = "APNS",
            fasteningZeroMeansUnplugged = true,
            oneAppBrand = "Hyundai",
            fingerprintKey = listOf("OsZDfDuCyVX", "yfqjCoA2JbX", "2MrLpGwNBC"),
        )

        val KIA = EuBrandConfig(
            appId = "a2b8469b-30a3-4361-8e13-6fceea8fbe74",
            cfb = "wLTVxwidmH8CfJYBWSnHD6E0huk0ozdiuygB4hLkM5XCgzAL1Dk5sE36d/bx5PFMbZs=",
            loginFormHost = "https://idpconnect-eu.kia.com",
            pushType = "APNS",
            oneAppClientId = "01b36c86-79e8-486c-8009-15f2ad88d670",
            oneAppRedirectUri = "https://oneapp.kia.com/redirect",
            cciApiUrl = "https://cci-api-eu.kia.com",
            cciPackageId = "com.kia.oneapp.eu",
            cciClientName = "kia",
            cciClientOsVersion = "27",
            cciNotificationProvider = "IOS_APPSTORE",
            fasteningZeroMeansUnplugged = false,
            oneAppBrand = "Kia",
            fingerprintKey = listOf("yb4Z1n2nlKe", "ukNilE7QEdb", "KB34nStPVa"),
        )

        val GENESIS = EuBrandConfig(
            appId = "f11f2b86-e0e7-4851-90df-5600b01d8b70",
            cfb = "RFtoRq/vDXJmRndoZaZQyYo3/qFLtVReW8P7utRPcc0ZxOzOELm9mexvviBk/qqIp4A=",
            loginFormHost = "https://idpconnect-eu.genesis.com",
            pushType = "GCM",
            oneAppClientId = "50e3b8b0-ced5-43b7-8a42-f86ac92fe50e",
            oneAppRedirectUri = "https://oneapp.genesis.com/redirect",
            cciApiUrl = "https://cci-api-eu.genesis.com",
            cciPackageId = "com.genesis.oneapp.eu",
            cciClientName = "genesis",
            cciClientOsVersion = "18.7",
            cciNotificationProvider = "APNS",
            fasteningZeroMeansUnplugged = false,
            oneAppBrand = "Genesis",
            fingerprintKey = listOf("SGcyufLERcZ", "g8d7THY41KO", "8l1fHRfZZb"),
        )

        /** The configuration for a Europe [brand]. */
        fun of(brand: Brand): EuBrandConfig = when (brand) {
            Brand.HYUNDAI_EU -> HYUNDAI
            Brand.KIA_EU -> KIA
            Brand.GENESIS_EU -> GENESIS
            else -> throw IllegalArgumentException("$brand is not a Europe brand")
        }
    }
}
