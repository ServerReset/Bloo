package com.bloo.bluelink.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The model's classification of a request ([intent], [time] "HH:MM", [car]); run like a typed command, so garbage does nothing. */
@Serializable
data class NaturalIntent(val intent: String = "none", val time: String? = null, val car: String? = null)

/** The intents the model may answer with. Anything else is treated as [NaturalIntent] "none". */
val NATURAL_INTENTS = setOf("climate_on", "climate_off", "lock", "unlock", "none")

/** The model prompt; asks for JSON with a 24-hour time, so no am/pm is guessed. */
fun naturalIntentPrompt(query: String, nowHhmm: String, carNames: List<String>): String = """
You classify a request about a car into JSON. Reply with the JSON object only.
Intents: climate_on (start the climate), climate_off (stop the climate), lock, unlock, none (anything else).
Reply shape: {"intent": "<one intent>", "time": "HH:MM" in 24-hour time or null, "car": "<one of the car names>" or null}
Use the 24-hour clock: 9 p.m. is "21:00", 9 in the morning is "09:00". Use null for time when the request names none.
Car names: ${carNames.joinToString(", ").ifBlank { "none" }}
Time now: $nowHhmm
Request: $query
""".trimIndent()


/** Reads the reply's JSON by its braces (surrounding prose ignored); unknown intents become "none"; null with no JSON. */
fun parseNaturalIntent(reply: String): NaturalIntent? {
    val start = reply.indexOf('{')
    val end = reply.lastIndexOf('}')
    if (start < 0 || end <= start) return null
    val parsed = runCatching { BlooLenientJson.decodeFromString<NaturalIntent>(reply.substring(start, end + 1)) }.getOrNull() ?: return null
    val intent = parsed.intent.trim().lowercase()
    return NaturalIntent(
        intent = if (intent in NATURAL_INTENTS) intent else "none",
        time = parsed.time?.trim()?.takeIf { parseClockMinute(it) != null },
        car = parsed.car?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) },
    )
}
