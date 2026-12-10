package com.bloo.uicommon

/** One glass clarity level the user can pick. */
class GlassStop(val name: String, val transparency: Float, val ultra: Boolean = false)

/** The clarity levels, the same for the phone and the watch (the watch is sent the chosen value). */
val GlassStops = listOf(
    GlassStop("Frosted", 0.25f),
    GlassStop("Medium", 0.7f),
    GlassStop("Soft clear", 0.8f),
    GlassStop("Clear", 0.9f),
    GlassStop("Crystal", 1f),
    GlassStop("Ultra", 1f, ultra = true),
)

/** The stop closest to a stored [transparency] (older versions stored free values). */
fun nearestGlassStop(transparency: Float): Int =
    GlassStops.indices.filter { !GlassStops[it].ultra }.minByOrNull { kotlin.math.abs(GlassStops[it].transparency - transparency) } ?: 1
