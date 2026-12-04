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
        val spaced = key.replace(Regex("([a-z0-9])([A-Z])"), "$1 $2").replace('_', ' ').lowercase()
        return spaced.replaceFirstChar { it.uppercase() }
    }

    /** The group a flattened label sits under: its first part ("Ev status"). */
    fun groupOf(label: String): String = label.substringBefore(" › ")
}
