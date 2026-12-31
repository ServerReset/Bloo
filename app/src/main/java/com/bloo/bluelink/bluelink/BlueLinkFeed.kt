package com.bloo.bluelink.bluelink

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * The last mirrored Blue Link notifications, kept in Bloo's own storage so they can be read in the app even when Bloo cannot post them
 * (notifications off). Newest first, at most [MAX]; nothing leaves the phone.
 */
object BlueLinkFeed {
    private const val FILE = "bluelink_feed.json"
    const val MAX = 30

    data class Item(val fromPackage: String, val title: String?, val text: String?, val atMs: Long)

    fun read(context: Context): List<Item> = runCatching {
        val array = JSONArray(context.filesDir.resolve(FILE).takeIf { it.exists() }?.readText() ?: "[]")
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Item(o.getString("pkg"), o.optString("title").ifEmpty { null }, o.optString("text").ifEmpty { null }, o.getLong("at"))
        }
    }.getOrDefault(emptyList())

    @Synchronized
    fun add(context: Context, fromPackage: String, title: String?, text: String?, now: Long = System.currentTimeMillis()) {
        val kept = (listOf(Item(fromPackage, title, text, now)) + read(context)).take(MAX)
        val array = JSONArray()
        kept.forEach { item ->
            array.put(JSONObject().put("pkg", item.fromPackage).put("title", item.title.orEmpty()).put("text", item.text.orEmpty()).put("at", item.atMs))
        }
        runCatching { context.filesDir.resolve(FILE).writeText(array.toString()) }
    }
}
