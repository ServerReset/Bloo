package com.bloo.bluelink.ui.strings

/**
 * Every user-visible string lives in ONE [BlooStrings] record per language: English is the
 * default, Spanish ships alongside, and the setting picks which record the UI reads through
 * [LocalBlooStrings]. Adding a language is one more record plus one [Language] case; migrating
 * a screen is swapping its literals for the record's fields. The welcome flow and the language
 * selector itself are migrated; the rest of the app follows screen by screen.
 */

/** A language the app can speak. [SYSTEM] follows the device locale (Spanish devices get Spanish). */
enum class Language(val prefValue: String) {
    SYSTEM("system"),
    ENGLISH("en"),
    SPANISH("es");

    companion object {
        fun fromPref(value: String?): Language = entries.firstOrNull { it.prefValue == value } ?: SYSTEM
    }
}

/** Resolves a stored preference to the language to speak, given the device's language tag. */
fun resolveLanguage(preference: String, systemLanguage: String): Language = when (preference) {
    Language.ENGLISH.prefValue -> Language.ENGLISH
    Language.SPANISH.prefValue -> Language.SPANISH
    else -> if (systemLanguage.startsWith("es")) Language.SPANISH else Language.ENGLISH
}

/** All user-visible strings for one language. English is the source text; Spanish mirrors it field for field. */
data class BlooStrings(
    // Welcome / onboarding
    val welcomeTitle: String,
    val welcomeSubtitle: String,
    val tipLiveStatusTitle: String,
    val tipLiveStatusDesc: String,
    val tipClimateTitle: String,
    val tipClimateDesc: String,
    val tipLockTitle: String,
    val tipLockDesc: String,
    val tipFindTitle: String,
    val tipFindDesc: String,
    val tipWidgetsTitle: String,
    val tipWidgetsDesc: String,
    val tipCarsTitle: String,
    val tipCarsDesc: String,
    val nextDismiss: String,
    val nextDone: String,
    val nextEnter: String,
    val nextGetStarted: String,
    val nextNext: String,
    // Settings: language
    val languageTitle: String,
    val languageSystem: String,
)

val StringsEn = BlooStrings(
    welcomeTitle = "Welcome to Bloo",
    welcomeSubtitle = "Lock, climate and charge for your car.",
    tipLiveStatusTitle = "Live status",
    tipLiveStatusDesc = "Charge, range, locks and trips, from the car.",
    tipClimateTitle = "Remote climate",
    tipClimateDesc = "Start climate with a preset or smart climate.",
    tipLockTitle = "Lock and unlock",
    tipLockDesc = "Lock, unlock and check doors from anywhere.",
    tipFindTitle = "Find your car",
    tipFindDesc = "A map with your car and your phone.",
    tipWidgetsTitle = "Widgets and a watch",
    tipWidgetsDesc = "Home-screen widgets and a Wear OS watch.",
    tipCarsTitle = "Several cars",
    tipCarsDesc = "Several accounts, every car in one place.",
    nextDismiss = "Dismiss",
    nextDone = "Done",
    nextEnter = "Enter Bloo",
    nextGetStarted = "Get started",
    nextNext = "Next",
    languageTitle = "Language",
    languageSystem = "System",
)

val StringsEs = BlooStrings(
    welcomeTitle = "Te damos la bienvenida a Bloo",
    welcomeSubtitle = "Bloqueo, climatización y carga para tu vehículo.",
    tipLiveStatusTitle = "Estado en vivo",
    tipLiveStatusDesc = "Carga, autonomía, bloqueos y viajes, desde el vehículo.",
    tipClimateTitle = "Climatización remota",
    tipClimateDesc = "Arranca la climatización con un preajuste o con la climatización inteligente.",
    tipLockTitle = "Bloquear y desbloquear",
    tipLockDesc = "Bloquea, desbloquea y revisa las puertas desde cualquier lugar.",
    tipFindTitle = "Encuentra tu vehículo",
    tipFindDesc = "Un mapa con tu vehículo y tu teléfono.",
    tipWidgetsTitle = "Widgets y un reloj",
    tipWidgetsDesc = "Widgets para la pantalla de inicio y un reloj Wear OS.",
    tipCarsTitle = "Varios vehículos",
    tipCarsDesc = "Varias cuentas, todos tus vehículos en un solo lugar.",
    nextDismiss = "Descartar",
    nextDone = "Listo",
    nextEnter = "Entrar a Bloo",
    nextGetStarted = "Comenzar",
    nextNext = "Siguiente",
    languageTitle = "Idioma",
    languageSystem = "Sistema",
)

/** The strings for a resolved [language]. */
fun stringsFor(language: Language): BlooStrings = when (language) {
    Language.SPANISH -> StringsEs
    Language.ENGLISH, Language.SYSTEM -> StringsEn
}

/** The active language's strings, provided once at the app root. */
val LocalBlooStrings = androidx.compose.runtime.staticCompositionLocalOf { StringsEn }
