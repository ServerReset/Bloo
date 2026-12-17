package com.bloo.bluelink.data

/**
 * A supported telematics brand and its host + OAuth client. Genesis US shares Hyundai's backend shape; values come
 * from the community reverse-engineering projects referenced in [Models].
 */
enum class Brand(
    val code: String,
    val baseUrl: String,
    val host: String,
    val clientId: String,
    val clientSecret: String,
    val label: String,
) {
    HYUNDAI(
        code = "H",
        baseUrl = "https://api.telematics.hyundaiusa.com",
        host = "api.telematics.hyundaiusa.com",
        clientId = "m66129Bb-em93-SPAHYN-bZ91-am4540zp19920",
        clientSecret = "v558o935-6nne-423i-baa8",
        label = "Hyundai",
    ),
    GENESIS(
        code = "G",
        baseUrl = "https://api.genesis.telematics.hyundaiusa.com",
        host = "api.genesis.telematics.hyundaiusa.com",
        clientId = "3020afa2-30ff-412a-aa51-d28fbe901e10",
        clientSecret = "KUy49XxPzLpLuoK0xhBC77W6VXhmtQR9iQhmIFjjoY4IpxsV",
        label = "Genesis",
    ),

    /** Kia US: a separate backend (api.owners.kia.com, "Kia Connect") served by [KiaUsaApi]/[KiaRepository]. */
    KIA(
        code = "K",
        baseUrl = "https://api.owners.kia.com",
        host = "api.owners.kia.com",
        clientId = "SPACL716-APL",
        clientSecret = "sydnat-9kykci-Kuhtep-h5nK",
        label = "Kia",
    ),

    /** The three Canada brands share one backend ([CanadaApi]/[CanadaRepository]) and client, differing only by host. */
    HYUNDAI_CA(
        // Region-distinct code: brandIndicator is our own tag (repositories overwrite the wire value), and
        // Brand.fromIndicator uses it to route every command to the right backend.
        code = "HCA",
        baseUrl = "https://mybluelink.ca/tods/api",
        host = "mybluelink.ca",
        clientId = "HATAHSPACA0232141ED9722C67715A0B",
        clientSecret = "CLISCR01AHSPA",
        label = "Hyundai (Canada)",
    ),
    GENESIS_CA(
        code = "GCA",
        baseUrl = "https://genesisconnect.ca/tods/api",
        host = "genesisconnect.ca",
        // Genesis's own app keys, as the Genesis CA app and the reference client send them (see CanadaApi.apiHeaders).
        clientId = "HATAGSPACA0232141ED9722C67715A0B",
        clientSecret = "CLISCR01AGSPA",
        label = "Genesis (Canada)",
    ),
    KIA_CA(
        code = "KCA",
        baseUrl = "https://kiaconnect.ca/tods/api",
        host = "kiaconnect.ca",
        clientId = "HATAHSPACA0232141ED9722C67715A0B",
        clientSecret = "CLISCR01AHSPA",
        label = "Kia (Canada)",
    ),

    /** Hyundai Europe on CCAPI ("CCS2") via [EuApi]/[EuRepository]; Kia/Genesis EU share it (differences in [EuBrandConfig]). */
    HYUNDAI_EU(
        code = "HEU",
        baseUrl = "https://prd.eu-ccapi.hyundai.com:8080",
        host = "prd.eu-ccapi.hyundai.com",
        clientId = "6d477c38-3ca4-4cf3-9557-2a1929a94654",
        // From hyundai_kia_connect_api KiaUvoApiEU.py; base64("$clientId:$clientSecret") is its BASIC_AUTHORIZATION (see EuApi.login).
        clientSecret = "KUy49XxPzLpLuoK0xhBC77W6VXhmtQR9iQhmIFjjoY4IpxsV",
        label = "Hyundai (Europe)",
    ),

    /**
     * Kia Europe: CCAPI on Kia's host, signed in via OneApp ([EuBrandConfig]); from KiaUvoApiEU.py (BRAND_KIA).
     * The secret only serves the legacy OAuth refresh, which OneApp sessions never use.
     */
    KIA_EU(
        code = "KEU",
        baseUrl = "https://prd.eu-ccapi.kia.com:8080",
        host = "prd.eu-ccapi.kia.com",
        clientId = "fdc85c00-0a2f-4c64-bcb4-2cfb1500730a",
        clientSecret = "secret",
        label = "Kia (Europe)",
    ),

    /** Genesis Europe: CCAPI on port 443, not 8080; from KiaUvoApiEU.py (BRAND_GENESIS); secret as for [KIA_EU]. */
    GENESIS_EU(
        code = "GEU",
        baseUrl = "https://prd-eu-ccapi.genesis.com",
        host = "prd-eu-ccapi.genesis.com",
        clientId = "3020afa2-30ff-412a-aa51-d28fbe901e10",
        clientSecret = "secret",
        label = "Genesis (Europe)",
    );

    /** Where an owner resets a forgotten password (or, where the brand has no such page, its owners area). */
    val forgotPasswordUrl: String get() = when (this) {
        HYUNDAI -> "https://owners.hyundaiusa.com/us/en/forgot-password"
        GENESIS -> "https://owners.genesis.com/us/en/forgot-password.html"
        KIA -> "https://owners.kia.com/us/en/kia-owner-portal.html"
        HYUNDAI_CA -> "https://www.hyundaicanada.com/en/owners-section"
        GENESIS_CA -> "https://www.genesis.com/ca/en/support/contact-us.html"
        KIA_CA -> "https://www.kia.ca/en/owners"
        HYUNDAI_EU -> "https://www.hyundai.com/eu/en/owners.html"
        // Europe's sites redirect to the visitor's country; the account pages differ per country, so the root it is.
        KIA_EU -> "https://www.kia.com/eu/"
        GENESIS_EU -> "https://www.genesis.com/eu/"
    }

    /** False only for Kia US, whose commands aren't PIN-gated. */
    val requiresPin: Boolean get() = this != KIA

    /** Whether sign-in itself is blocked without a PIN. */
    val pinRequiredToSignIn: Boolean get() = requiresPin && !isEurope

    /** True for the three Canada brands ([CanadaApi]/[CanadaRepository]). */
    val isCanada: Boolean get() = this == HYUNDAI_CA || this == GENESIS_CA || this == KIA_CA

    /**
     * The one place a brand decides a feature; screens ask by feature, not brand. On only once verified for that backend.
     * Lazy per enum entry: this is read from composition (pebbles, settings cards) and a fresh BrandCapabilities
     * object per read was pure garbage.
     */
    val capabilities: BrandCapabilities by lazy { when (this) {
        HYUNDAI -> BrandCapabilities(surroundView = true, surround3D = true, chargeLimits = true)
        // Canada: charge limits are set-only (current targets are not read on Canadian cars).
        HYUNDAI_CA -> BrandCapabilities(
            inAppCharging = true, store = true, surroundView = true, surround3D = true,
            chargeLimitsSetOnly = true, chargePortAndPreconditioning = true,
        )
        GENESIS -> BrandCapabilities(surroundView = true, surround3D = true, chargeLimits = true)
        // Kia US's own API has charge limits only.
        KIA -> BrandCapabilities(chargeLimits = true, seatControlsOnGen5WEv = true)
        HYUNDAI_EU, KIA_EU, GENESIS_EU -> BrandCapabilities(chargeLimits = true)
        GENESIS_CA, KIA_CA -> BrandCapabilities(
            inAppCharging = true, store = true, surroundView = true, surround3D = true,
            chargeLimitsSetOnly = true, chargePortAndPreconditioning = true,
        )
    } }

    /** True for the Europe (CCAPI/CCS2) brands, served by [EuApi]/[EuRepository]. */
    val isEurope: Boolean get() = this == HYUNDAI_EU || this == KIA_EU || this == GENESIS_EU

    /**
     * Whether an optimistic climate guess may be written for this brand (see [com.bloo.bluelink.data.CarCommandRunner.optimistic]).
     * False for Europe even though its GSPA status can report the state (the HVAC blower level): that read is best effort, and
     * [com.bloo.bluelink.data.SnapshotStore] keeps the last value when a field is null -- so on a car that doesn't report it,
     * an unconfirmable guess would survive forever (a climate button lit permanently).
     */
    val reportsClimateState: Boolean get() = !isEurope

    /** Whether this brand's backend can return trip history at all. */
    val supportsTrips: Boolean get() = this == HYUNDAI || this == GENESIS

    companion object {
        /** The sign-in regions, as the keys the login pickers select by. */
        const val REGION_US = "US"
        const val REGION_CA = "CA"
        const val REGION_EU = "EU"

        /** The brands offered for a sign-in region, in display order. */
        fun brandsForRegion(region: String): List<Brand> = when (region) {
            REGION_CA -> listOf(HYUNDAI_CA, GENESIS_CA, KIA_CA)
            REGION_EU -> listOf(HYUNDAI_EU, GENESIS_EU, KIA_EU)
            else -> listOf(HYUNDAI, GENESIS, KIA)
        }

        /** Label without its region suffix, for a region-scoped picker: "Hyundai (Canada)" -> "Hyundai". */
        fun shortLabel(brand: Brand): String =
            brand.label.removeSuffix(" (Canada)").removeSuffix(" (Europe)")

        /** Reverse of each brand's `code`; how every command path re-derives a saved [Vehicle]'s backend. */
        fun fromIndicator(indicator: String?): Brand = when {
            indicator == HYUNDAI_CA.code -> HYUNDAI_CA
            indicator == GENESIS_CA.code -> GENESIS_CA
            indicator == KIA_CA.code -> KIA_CA
            indicator == HYUNDAI_EU.code -> HYUNDAI_EU
            indicator == KIA_EU.code -> KIA_EU
            indicator == GENESIS_EU.code -> GENESIS_EU
            indicator.equals("G", ignoreCase = true) -> GENESIS
            indicator.equals("K", ignoreCase = true) -> KIA
            else -> HYUNDAI
        }
    }
}

/** The telematics brand a vehicle belongs to. */
val Vehicle.brand: Brand get() = Brand.fromIndicator(brandIndicator)

/** The telematics brand a stored car belongs to (no [Vehicle] built just to ask). */
val VehicleSnapshot.brand: Brand get() = Brand.fromIndicator(brandIndicator)

/** Brand-specific apps, sites and phone numbers - the single source of truth. */
data class BrandLinks(
    /** Play Store package of the official companion app. */
    val appPackage: String,
    /** Short app name ("Bluelink"), used as "<name> app" / "Open the <name> app". */
    val appName: String,
    val ownersUrl: String,
    val dealerLabel: String,
    val dealerUrl: String,
    val manualsUrl: String,
    /** Online service-appointment scheduler. */
    val serviceScheduleUrl: String,
    /** 24/7 roadside-assistance line, digits only. */
    val roadsidePhone: String,
    /** Connected-car content store (Features on Demand: themes, lighting…). */
    val storeUrl: String,
) {
    val playStoreUrl: String get() = "https://play.google.com/store/apps/details?id=$appPackage"
}

// One BrandLinks per brand: the getter used to build a new object (nine strings) on every read, and it is
// read from composition.
private val linksCache = java.util.concurrent.ConcurrentHashMap<Brand, BrandLinks>()

val Brand.links: BrandLinks
    get() = linksCache.getOrPut(this) { when (this) {
        Brand.HYUNDAI -> BrandLinks(
            appPackage = "com.stationdm.bluelink",
            appName = "Bluelink",
            ownersUrl = "https://owners.hyundaiusa.com/us/en",
            dealerLabel = "Find a dealer",
            dealerUrl = "https://www.hyundaiusa.com/us/en/dealer-locator",
            manualsUrl = "https://owners.hyundaiusa.com/us/en/resources",
            serviceScheduleUrl = "https://owners.hyundaiusa.com/us/en/page/schedule-service",
            roadsidePhone = "8002437766",
            storeUrl = "https://commerce.hyundai.com/us/en/commerce/fod",
        )
        Brand.GENESIS -> BrandLinks(
            appPackage = "com.stationdm.genesis",
            appName = "Genesis",
            ownersUrl = "https://owners.genesis.com/us/en/",
            dealerLabel = "Find a retailer",
            dealerUrl = "https://www.genesis.com/us/en/find-a-retailer.html",
            manualsUrl = "https://owners.genesis.com/us/en/resources.html",
            serviceScheduleUrl = "https://owners.genesis.com/us/en/page/schedule-service.html",
            roadsidePhone = "8443409741",
            storeUrl = "https://owners.genesis.com/us/en/page/connected-services.html",
        )
        Brand.KIA -> BrandLinks(
            appPackage = "com.myuvo.link",
            appName = "Kia Access",
            ownersUrl = "https://owners.kia.com/us/en/kia-owner-portal.html",
            dealerLabel = "Find a dealer",
            dealerUrl = "https://www.kia.com/us/en/find-a-dealer",
            manualsUrl = "https://www.kia.com/us/en/owners",
            serviceScheduleUrl = "https://owners.kia.com/us/en/service-page/schedule-service.html",
            roadsidePhone = "8003334542",
            storeUrl = "https://owners.kia.com/us/en/kiaConnectStore/themes.html",
        )
        Brand.HYUNDAI_CA -> BrandLinks(
            appPackage = "com.stationdm.bluelink",
            appName = "Bluelink",
            ownersUrl = "https://www.hyundaicanada.com/en/owners-section",
            dealerLabel = "Find a dealer",
            dealerUrl = "https://www.hyundaicanada.com/en/showroom/find-a-dealer",
            manualsUrl = "https://www.hyundaicanada.com/en/owners-section/manuals-and-warranties",
            serviceScheduleUrl = "https://www.hyundaicanada.com/en/owners-section/schedule-service",
            roadsidePhone = "8002689958",
            storeUrl = "https://commerce.hyundai.com/us/en/commerce/fod",
        )
        Brand.GENESIS_CA -> BrandLinks(
            appPackage = "com.stationdm.genesis",
            appName = "Genesis",
            ownersUrl = "https://www.genesis.com/ca/en/owners/",
            dealerLabel = "Find a retailer",
            dealerUrl = "https://www.genesis.com/ca/en/retailer-locator.html",
            manualsUrl = "https://www.genesis.com/ca/en/support/faq.html",
            serviceScheduleUrl = "https://www.genesis.com/ca/en/owners/owners-experience/roadside-assistance.html",
            roadsidePhone = "8444364333",
            storeUrl = "https://owners.genesis.com/us/en/page/connected-services.html",
        )
        Brand.KIA_CA -> BrandLinks(
            appPackage = "com.myuvo.link",
            appName = "Kia Access",
            ownersUrl = "https://www.kia.ca/en/owners",
            dealerLabel = "Find a dealer",
            dealerUrl = "https://www.kia.ca/en/dealers",
            manualsUrl = "https://www.kia.ca/en/owners/manuals-and-guides",
            serviceScheduleUrl = "https://www.kia.ca/en/owners/kia-ownership/24-hour-roadside-assistance",
            roadsidePhone = "8664445421",
            storeUrl = "https://owners.kia.com/us/en/kiaConnectStore/themes.html",
        )
        // Europe: links use the site root (it redirects by country; deep paths differ per country).
        // Roadside numbers are per-country, so blank; callers guard empty phones.
        Brand.HYUNDAI_EU -> BrandLinks(
            appPackage = "com.hyundai.bluelink.eu",
            appName = "Bluelink",
            ownersUrl = "https://www.hyundai.com/eu",
            dealerLabel = "Find a dealer",
            dealerUrl = "https://www.hyundai.com/eu",
            manualsUrl = "https://www.hyundai.com/eu",
            serviceScheduleUrl = "https://www.hyundai.com/eu",
            roadsidePhone = "",
            storeUrl = "https://www.hyundai.com/eu",
        )
        // Kia/Genesis Europe: the OneApp package is also the CCI client id the sign-in presents.
        Brand.KIA_EU -> BrandLinks(
            appPackage = "com.kia.oneapp.eu",
            appName = "Kia",
            ownersUrl = "https://www.kia.com/eu/",
            dealerLabel = "Find a dealer",
            dealerUrl = "https://www.kia.com/eu/",
            manualsUrl = "https://www.kia.com/eu/",
            serviceScheduleUrl = "https://www.kia.com/eu/",
            roadsidePhone = "",
            storeUrl = "https://www.kia.com/eu/",
        )
        Brand.GENESIS_EU -> BrandLinks(
            appPackage = "com.genesis.oneapp.eu",
            appName = "Genesis",
            ownersUrl = "https://www.genesis.com/eu/",
            dealerLabel = "Find a studio",
            dealerUrl = "https://www.genesis.com/eu/",
            manualsUrl = "https://www.genesis.com/eu/",
            serviceScheduleUrl = "https://www.genesis.com/eu/",
            roadsidePhone = "",
            storeUrl = "https://www.genesis.com/eu/",
        )
    } }

/** Whether the head unit supports the connected-car store (Features on Demand). */
val Vehicle.supportsConnectedStore: Boolean
    get() = brand == Brand.KIA || (!brand.isCanada && !brand.isEurope && (generation.trim().toIntOrNull() ?: 0) >= 3)

/** An older Gen5W (pre-ccNC) Hyundai/Genesis US head unit (generation < 3); an unknown generation is assumed modern. */
val Vehicle.isGen5W: Boolean
    get() = brand != Brand.KIA && !brand.isCanada && !brand.isEurope && (generation.trim().toIntOrNull() ?: 3) < 3

/** Hyundai/Genesis US: the only API that reports a real head-unit generation, so [isGen5W] can vary. */
val Vehicle.platformOverridable: Boolean
    get() = brand != Brand.KIA && !brand.isCanada && !brand.isEurope

/** Horn & lights (rcs/rhl/light, rcs/rhl/hnl) exist only on the Hyundai/Genesis US API. */
val Brand.supportsHornLights: Boolean
    get() = this != Brand.KIA && !isCanada && !isEurope

/** [Brand.supportsHornLights] for a [Vehicle]. */
val Vehicle.supportsHornLights: Boolean
    get() = brand.supportsHornLights

/** What an account can do in the app, one flag per feature; all off until verified for a backend. */
data class BrandCapabilities(
    /** Public chargers, charging history, paid charging and trip planning with charging stops (the in-app charging API). */
    val inAppCharging: Boolean = false,
    /** The Bluelink Store for features on demand, opened in the app. */
    val store: Boolean = false,
    /** Asking the car for surround-view photos, and reading the stored sets. */
    val surroundView: Boolean = false,
    /** The 3D surroundings built from those photos. */
    val surround3D: Boolean = false,
    /** Charge limits that also show the car's current targets. */
    val chargeLimits: Boolean = false,
    /** Charge limits that are only set: the car's current targets are not read. */
    val chargeLimitsSetOnly: Boolean = false,
    /** Opening and closing the charge port, and battery preconditioning. */
    val chargePortAndPreconditioning: Boolean = false,
    /**
     * Seat heat and cooling on a Gen 5W electric car. Hidden by default there, because the car's status never reports the seats; on only where
     * the brand's own app is known to control them (a Kia EV6 owner confirmed it), so the user's seat setup then shows.
     */
    val seatControlsOnGen5WEv: Boolean = false,
)
