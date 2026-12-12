package com.bloo.bluelink.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Everything a car's status answer reports, as readable "Group › Field" to value pairs, for every region and brand alike: each answers
 * in its own shape and names, and only some of it has a place in the app's own panels, so the rest is kept here and shown in full.
 * Anything that places or identifies the car or the person (position, VIN, ids, keys, names, addresses) and timestamps are left out.
 */
object ReportedFacts {
    private val PRIVATE = Regex("(?i)(^lat|^lon|^lng|latitude|longitude|coord|geo|vin|vehicleid|regid|carid|token|key$|nickname|address|email|phone|plate|^id$|uuid|sid$|userid)")
    private val TIMESTAMP = Regex("^(\\d{12,14}|\\d{4}-\\d{2}-\\d{2}.*|\\d{10}(\\.\\d+)?)$")
    // Compiled once: words() runs for every key of every status body.
    private val CAMEL = Regex("([a-z0-9])([A-Z])")
    private const val MAX_FACTS = 300
    private const val MAX_DEPTH = 6

    /** [root] flattened, in the order the car sent it. */
    fun flatten(root: JsonObject?): Map<String, String> {
        if (root == null) return emptyMap()
        val out = LinkedHashMap<String, String>()
        fun walk(el: kotlinx.serialization.json.JsonElement, path: List<String>, depth: Int) {
            if (out.size >= MAX_FACTS || depth > MAX_DEPTH) return
            when (el) {
                is JsonObject -> for ((k, v) in el) { if (!PRIVATE.containsMatchIn(k)) walk(v, path + k, depth + 1) }
                is JsonArray -> el.forEachIndexed { i, v -> if (i < 8) walk(v, path + "${i + 1}", depth + 1) }
                is JsonPrimitive -> {
                    val raw = el.contentOrNull?.trim().orEmpty()
                    if (raw.isEmpty() || raw == "null" || TIMESTAMP.matches(raw) || raw.length > 40) return
                    val value = when (raw.lowercase()) { "true" -> "Yes"; "false" -> "No"; else -> raw }
                    out[label(path)] = value
                }
                else -> Unit
            }
        }
        walk(root, emptyList(), 0)
        return out
    }

    /** "evStatus", "batteryStatus" → "Ev status › Battery status". */
    fun label(path: List<String>): String = path.joinToString(" › ") { words(it) }

    private fun words(key: String): String {
        val spaced = key.replace(CAMEL, "$1 $2").replace('_', ' ').lowercase()
        return spaced.replaceFirstChar { it.uppercase() }
    }

    /** The group a flattened label sits under: its first part ("Ev status"). */
    fun groupOf(label: String): String = label.substringBefore(" › ")
}

/** One core figure picked out of what the car reported, ready to show: what it is and its value. */
data class CoreFact(val label: String, val value: String)

/**
 * The few figures from a car's full report worth showing, found by what their fields are called (every region names them its own
 * way): tire pressures, battery health, charging power, outside temperature, distance to the next service. Everything else the car
 * sends is left out: it is detail nobody reads at a glance.
 */
object CoreFacts {
    private data class Rule(val label: String, val match: (String) -> Boolean, val unit: String = "", val plausible: (Double) -> Boolean = { true })

    private fun has(key: String, vararg words: String) = words.all { key.contains(it, ignoreCase = true) }

    private val rules = listOf(
        Rule("Front left tire", { has(it, "pressure") && (has(it, "front left") || has(it, "fl")) }, plausible = { it in 10.0..500.0 }),
        Rule("Front right tire", { has(it, "pressure") && (has(it, "front right") || has(it, "fr")) }, plausible = { it in 10.0..500.0 }),
        Rule("Rear left tire", { has(it, "pressure") && (has(it, "rear left") || has(it, "rl")) }, plausible = { it in 10.0..500.0 }),
        Rule("Rear right tire", { has(it, "pressure") && (has(it, "rear right") || has(it, "rr")) }, plausible = { it in 10.0..500.0 }),
        Rule("Battery health", { has(it, "soh") || has(it, "state of health") }, unit = "%", plausible = { it in 1.0..100.0 }),
        Rule("Charging power", { (has(it, "charg") && has(it, "power")) && !has(it, "limit") }, unit = " kW", plausible = { it in 0.5..400.0 }),
        Rule("Outside", { (has(it, "outside") || has(it, "ambient") || has(it, "exterior")) && has(it, "temp") }, unit = "°", plausible = { it in -50.0..60.0 }),
        Rule("Next service", { has(it, "service") && (has(it, "remain") || has(it, "distance") || has(it, "mile") || has(it, "km")) }, plausible = { it in 1.0..100000.0 }),
    )

    /** The core figures in [reported], at most one per kind, in a fixed order. */
    fun pick(reported: Map<String, String>): List<CoreFact> = rules.mapNotNull { rule ->
        reported.entries.firstNotNullOfOrNull { (key, value) ->
            val n = value.toDoubleOrNull() ?: return@firstNotNullOfOrNull null
            if (rule.match(key) && rule.plausible(n)) CoreFact(rule.label, (if (n % 1.0 == 0.0) n.toLong().toString() else "%.1f".format(n)) + rule.unit) else null
        }
    }
}
