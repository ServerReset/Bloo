package com.bloo.bluelink.ui

import com.bloo.bluelink.data.CarCommandIds
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.ui.graphics.vector.ImageVector
import com.bloo.bluelink.data.CarLabels
import com.bloo.bluelink.data.Vehicle
import com.bloo.uicommon.AppIcons

/** Command index for search: a command palette of vehicle and app actions, complementing SettingsIndex. */

internal enum class CommandCategory {
    LOCK, CHARGING, CLIMATE, LIGHTS, HORN, ENGINE, TRUNK, INFO
}

/** One executable command: its action, aliases, category, and whether it is per-vehicle or app-wide. */
internal data class CommandMetadata(
    val id: String,
    val title: String,
    val description: String,
    val category: CommandCategory,
    val icon: ImageVector,
    val keywords: String,
    val aliases: List<String> = emptyList(),
    val requiresArg: Boolean = false,
    val argLabel: String = "",
    /** Vehicle-specific or app-wide */
    val perVehicle: Boolean = true,
    /** Optional: whether this command applies to a given vehicle */
    val isAvailable: (Vehicle) -> Boolean = { true },
)

/** All available commands in the system, organized for searching and presentation. Titles/descriptions localized; ids/keywords canonical. */
internal fun commandCatalog(strings: com.bloo.bluelink.ui.strings.BlooStrings): List<CommandMetadata> = listOf(
    // LOCK COMMANDS
    CommandMetadata(
        id = CarCommandIds.LOCK, title = strings.lockAction, description = strings.cmdLockDesc, category = CommandCategory.LOCK,
        icon = AppIcons.Lock, keywords = "lock secure close",
        aliases = listOf("lock up", "lock the car", "secure the car"),
    ),
    CommandMetadata(
        id = CarCommandIds.UNLOCK, title = strings.unlockAction, description = strings.cmdUnlockDesc, category = CommandCategory.LOCK,
        icon = AppIcons.Lock, keywords = "unlock open let in",
        aliases = listOf("unlock the car", "open the car", "let me in"),
    ),

    // CHARGING COMMANDS
    CommandMetadata(
        id = CarCommandIds.CHARGE_ON, title = strings.cmdStartCharging, description = strings.cmdStartChargingDesc,
        category = CommandCategory.CHARGING, icon = AppIcons.Bolt, keywords = "start charging begin charge on",
        aliases = listOf("start charge", "charge the car", "plug in"),
    ),
    CommandMetadata(
        id = CarCommandIds.CHARGE_OFF, title = strings.cmdStopCharging, description = strings.cmdStopChargingDesc,
        category = CommandCategory.CHARGING, icon = AppIcons.Bolt, keywords = "stop charging end unplug halt",
        aliases = listOf("stop charge", "unplug the car", "cancel charging"),
    ),
    CommandMetadata(
        id = "charge_limit", title = strings.cmdSetChargeLimit, description = strings.cmdChargeLimitDesc,
        category = CommandCategory.CHARGING, icon = AppIcons.Bolt, keywords = "charge limit set target percent",
        aliases = listOf("charge to", "set charge target"), requiresArg = true, argLabel = strings.percentageArgLabel,
    ),

    // CLIMATE COMMANDS
    CommandMetadata(
        id = CarCommandIds.CLIMATE_ON,
        title = strings.cmdStartClimate,
        description = strings.cmdStartClimateDesc,
        category = CommandCategory.CLIMATE,
        icon = Icons.Filled.AcUnit,
        keywords = "start climate ac heat cool",
        aliases = listOf(
            "start ac", "turn on climate", "start heating", "start cooling",
            "warm up the car", "cool down the car", "turn on ac"
        ),
    ),
    CommandMetadata(
        id = CarCommandIds.CLIMATE_OFF, title = strings.stopClimate, description = strings.cmdStopClimateDesc,
        category = CommandCategory.CLIMATE, icon = Icons.Filled.AcUnit, keywords = "stop climate ac heat cool off",
        aliases = listOf("stop ac", "turn off climate", "turn off heat"),
    ),
    CommandMetadata(
        id = CarCommandIds.CLIMATE_SMART, title = strings.smartClimate, description = strings.cmdSmartClimateDesc,
        category = CommandCategory.CLIMATE, icon = Icons.Filled.AcUnit, keywords = "smart climate smart ac",
        aliases = listOf("start smart climate", "smart climate on"),
    ),
    CommandMetadata(
        id = CarCommandIds.DEFROST, title = strings.rowDefrost, description = strings.cmdDefrostDesc,
        category = CommandCategory.CLIMATE, icon = Icons.Filled.AcUnit,
        keywords = "defrost demist clear windscreen deice",
        aliases = listOf("defog windows", "clear ice", "defog the car"),
    ),

    // LIGHTS COMMANDS
    CommandMetadata(
        id = CarCommandIds.LIGHTS, title = strings.flashLightsDesc, description = strings.cmdFlashLightsDesc,
        category = CommandCategory.LIGHTS, icon = Icons.AutoMirrored.Filled.VolumeUp,
        keywords = "flash lights blink headlights", aliases = listOf("flash headlights", "blink lights", "lights on"),
    ),

    // HORN COMMANDS
    CommandMetadata(
        id = CarCommandIds.HORN, title = strings.cmdSoundHorn, description = strings.cmdSoundHornDesc,
        category = CommandCategory.HORN, icon = Icons.AutoMirrored.Filled.VolumeUp, keywords = "horn honk beep sound",
        aliases = listOf("honk", "beep", "find my car"),
    ),

    // ENGINE COMMANDS (future expansion)
    CommandMetadata(
        id = "engine_start", title = strings.cmdStartEngine, description = strings.cmdStartEngineDesc,
        category = CommandCategory.ENGINE, icon = AppIcons.Bolt, keywords = "start engine begin run fire up",
        aliases = listOf("start the car", "remote start"),
    ),
    CommandMetadata(
        id = "engine_stop", title = strings.cmdStopEngine, description = strings.cmdStopEngineDesc,
        category = CommandCategory.ENGINE, icon = AppIcons.Bolt, keywords = "stop engine kill turn off",
        aliases = listOf("stop the car"),
    ),

    // TRUNK COMMANDS (future expansion)
    CommandMetadata(
        id = "trunk_open",
        title = strings.cmdOpenTrunk,
        description = strings.cmdOpenTrunkDesc,
        category = CommandCategory.TRUNK,
        icon = AppIcons.Lock,
        keywords = "open trunk pop boot",
        aliases = listOf("open the trunk", "pop the trunk"),
    ),
)

/** The command word splitter, separate from [RxSearchTokens] because `%` matters in a query ("charge to 80%"). */
private val RxCommandWords = Regex("[^a-z0-9]+")

/** How well a command matches a query, by partial matching on title, keywords and aliases. */
internal fun commandSearchScore(query: String, command: CommandMetadata, fuzzy: Boolean = false): Int? {
    val q = query.lowercase()
    val titleLower = command.title.lowercase()

    // Check exact matches and prefix matches first
    if (titleLower == q) return 1000
    if (titleLower.startsWith(q)) return 800

    // Check keywords
    val keywordsLower = command.keywords.lowercase()
    if (q in keywordsLower) return 600
    if (keywordsLower.startsWith(q)) return 500

    // Check aliases
    for (alias in command.aliases) {
        val aliasLower = alias.lowercase()
        if (aliasLower == q) return 750
        if (aliasLower.startsWith(q)) return 700
        if (q in aliasLower) return 550
    }

    // Partial matching
    if (q in titleLower) return 400
    for (alias in command.aliases) {
        if (q in alias.lowercase()) return 350
    }

    // Word-boundary matching ("start" matches "start climate", not "restart"). RxCommandWords is precompiled: this is the
    // innermost search loop.
    val words = (command.title + " " + command.keywords + " " + command.aliases.joinToString(" "))
        .lowercase()
        .split(RxCommandWords)

    for (word in words) {
        if (word.startsWith(q) && word.length > q.length) return 300
    }

    // Fuzzy matching as fallback
    if (fuzzy) {
        if (hasFuzzyWord(titleLower, q)) return 150
        if (hasFuzzyWord(keywordsLower, q)) return 100
    }

    return null
}

/** Commands available on at least one of the given vehicles (or app-wide). */
internal fun getAvailableCommands(vehicles: List<Vehicle>, strings: com.bloo.bluelink.ui.strings.BlooStrings): List<CommandMetadata> {
    if (vehicles.isEmpty()) return emptyList()

    return commandCatalog(strings).filter { command ->
        // Available if app-wide or available on at least one vehicle.
        !command.perVehicle || vehicles.any { command.isAvailable(it) }
    }
}

/** Get commands that match the query, sorted by relevance. */
internal fun searchCommands(query: String, vehicles: List<Vehicle>, fuzzy: Boolean = false, strings: com.bloo.bluelink.ui.strings.BlooStrings): List<CommandMetadata> {
    val available = getAvailableCommands(vehicles, strings)
    val tokens = searchTokens(query)

    if (tokens.isEmpty()) return available

    val scored = available.mapNotNull { cmd ->
        // All tokens must match (AND logic, same as settings search)
        var totalScore = 0
        for (token in tokens) {
            val score = commandSearchScore(token, cmd, fuzzy) ?: return@mapNotNull null
            totalScore += score
        }
        cmd to totalScore
    }

    return scored.sortedByDescending { it.second }.map { it.first }
}
