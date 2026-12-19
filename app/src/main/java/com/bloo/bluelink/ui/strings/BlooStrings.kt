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
    // Onboarding setup step
    val setupNotifTitle: String,
    val setupNotifBody: String,
    val setupNotifOpenSettings: String,
    val setupNotifTurnOn: String,
    val setupBioTitle: String,
    val setupBioBody: String,
    val setupBioTurnOn: String,
    val setupScreenLockTitle: String,
    val setupScreenLockBody: String,
    val setupSyncTitle: String,
    val setupSyncBodyOn: String,
    val setupSyncBodyOff: String,
    val setupSyncButton: String,
    val bioPromptTitle: String,
    val bioPromptSubtitle: String,
    val bioPromptOffTitle: String,
    val bioPromptOffSubtitle: String,
    val bioVerifyFailedStillOn: String,
    val bioVerifyFailedNotOn: String,
    // Onboarding tips step
    val tipSwipeTitle: String,
    val tipSwipeDesc: String,
    val tipTapTitle: String,
    val tipTapDesc: String,
    val tipRefreshTitle: String,
    val tipRefreshDesc: String,
    val tipKeyboardTitle: String,
    val tipKeyboardDesc: String,
    val tipTuneTitle: String,
    val tipTuneDesc: String,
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
    setupNotifTitle = "Notifications",
    setupNotifBody = "Charge status, car alerts and app updates need this.",
    setupNotifOpenSettings = "Open notification settings",
    setupNotifTurnOn = "Turn on notifications",
    setupBioTitle = "Biometric lock",
    setupBioBody = "Require your biometrics to open Bloo.",
    setupBioTurnOn = "Turn on biometric lock",
    setupScreenLockTitle = "Screen lock",
    setupScreenLockBody = "Set a screen lock on your phone. Bloo uses it.",
    setupSyncTitle = "Sync across devices",
    setupSyncBodyOn = "Settings and photos back up to Google Drive.",
    setupSyncBodyOff = "Keep settings and photos the same on every device.",
    setupSyncButton = "Set up Drive sync",
    bioPromptTitle = "Enable app lock",
    bioPromptSubtitle = "Confirm to require your phone's lock when opening Bloo",
    bioPromptOffTitle = "Turn off app lock",
    bioPromptOffSubtitle = "Confirm to stop requiring it",
    bioVerifyFailedStillOn = "Couldn't verify it's you. The lock is still on.",
    bioVerifyFailedNotOn = "Couldn't verify it's you. The lock wasn't turned on.",
    tipSwipeTitle = "Swipe between cars",
    tipSwipeDesc = "Swipe the top row or hero card to change cars.",
    tipTapTitle = "Tap to expand, hold to reorder",
    tipTapDesc = "Tap a pebble for details. Hold to rearrange.",
    tipRefreshTitle = "Hold to refresh",
    tipRefreshDesc = "Hold refresh to pull the latest status.",
    tipKeyboardTitle = "Keyboard shortcuts",
    tipKeyboardDesc = "Ctrl + / lists keyboard shortcuts.",
    tipTuneTitle = "Tune it anytime",
    tipTuneDesc = "Car setup is in Settings, per car.",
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
    setupNotifTitle = "Notificaciones",
    setupNotifBody = "La carga, las alertas del vehículo y las actualizaciones de la app lo necesitan.",
    setupNotifOpenSettings = "Abrir ajustes de notificaciones",
    setupNotifTurnOn = "Activar notificaciones",
    setupBioTitle = "Bloqueo biométrico",
    setupBioBody = "Exige tus datos biométricos para abrir Bloo.",
    setupBioTurnOn = "Activar bloqueo biométrico",
    setupScreenLockTitle = "Bloqueo de pantalla",
    setupScreenLockBody = "Configura un bloqueo de pantalla en tu teléfono. Bloo lo usa.",
    setupSyncTitle = "Sincronizar entre dispositivos",
    setupSyncBodyOn = "Los ajustes y las fotos se respaldan en Google Drive.",
    setupSyncBodyOff = "Mantén los ajustes y las fotos iguales en todos tus dispositivos.",
    setupSyncButton = "Configurar sincronización con Drive",
    bioPromptTitle = "Activar bloqueo de la app",
    bioPromptSubtitle = "Confirma para exigir el bloqueo del teléfono al abrir Bloo",
    bioPromptOffTitle = "Desactivar bloqueo de la app",
    bioPromptOffSubtitle = "Confirma para dejar de exigirlo",
    bioVerifyFailedStillOn = "No se pudo verificar tu identidad. El bloqueo sigue activado.",
    bioVerifyFailedNotOn = "No se pudo verificar tu identidad. El bloqueo no se activó.",
    tipSwipeTitle = "Desliza entre vehículos",
    tipSwipeDesc = "Desliza la fila superior o la tarjeta principal para cambiar de vehículo.",
    tipTapTitle = "Toca para expandir, mantén para reordenar",
    tipTapDesc = "Toca una tarjeta para ver detalles. Mantén para reordenar.",
    tipRefreshTitle = "Mantén para actualizar",
    tipRefreshDesc = "Mantén para actualizar y obtener el último estado.",
    tipKeyboardTitle = "Atajos de teclado",
    tipKeyboardDesc = "Ctrl + / muestra los atajos de teclado.",
    tipTuneTitle = "Ajústalo cuando quieras",
    tipTuneDesc = "La configuración del vehículo está en Ajustes, por vehículo.",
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
