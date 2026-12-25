package com.bloo.bluelink

import androidx.core.net.toUri
import android.app.PendingIntent

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.brand
import com.bloo.bluelink.data.IntentExtras
import com.bloo.bluelink.data.links
import com.bloo.bluelink.data.privatePrefs

/** App-icon long-press shortcuts: per-car quick actions and navigation. */
object Shortcuts {
    const val ACTION = "com.bloo.bluelink.action.SHORTCUT"
    const val EXTRA_VIN = IntentExtras.VIN
    const val EXTRA_CMD = "cmd"
    private const val EXTRA_KEY = "key"

    /**
     * This install's own mark on the shortcuts it makes. The launcher must be able to start the app's activity, so any app can; and a
     * VIN, readable through a windscreen, is no secret. Only an intent carrying this key may run a car command (see [commandIn]).
     */
    private fun key(context: Context): String {
        val prefs = context.privatePrefs("shortcuts")
        return prefs.getString(EXTRA_KEY, null)
            ?: java.util.UUID.randomUUID().toString().also { prefs.edit().putString(EXTRA_KEY, it).apply() }
    }

    /** The command a shortcut [intent] may run: the one it asks for when Bloo made it, and only "open" when anyone else did. */
    fun commandIn(context: Context, intent: Intent): String? {
        val asked = intent.getStringExtra(EXTRA_CMD) ?: return null
        return if (intent.getStringExtra(EXTRA_KEY) == key(context)) asked else "open"
    }

    /** Selectable per-car shortcut actions (toggles + open), in priority order. */
    val ACTIONS = listOf("doors", "climate", "open")

    /**
     * The one intent every tap on a Bloo notification or widget fires: the app, on the car's card in the garage (the car is
     * selected and the garage shown; a locked app waits for its unlock first, as a shortcut does). Without a [vin] it opens the
     * garage on whichever car was last selected. The data uri makes each car's intent distinct, because Android treats two intents
     * that differ only in extras as the same one -- two notifications for two cars would otherwise share a tap.
     */
    fun openCardIntent(context: Context, vin: String?): Intent {
        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        if (vin.isNullOrBlank()) return intent.setData("bloo://garage".toUri())
        return intent
            .setAction(ACTION)
            .setData("bloo://car/${android.net.Uri.encode(vin)}".toUri())
            .putExtra(EXTRA_VIN, vin)
            .putExtra(EXTRA_CMD, "open")
    }

    /** The tap for a notification or widget that has no car of its own: the app, on the garage. */
    fun openCardPendingIntent(context: Context, vin: String?, requestCode: Int = 0): PendingIntent =
        PendingIntent.getActivity(
            context, requestCode, openCardIntent(context, vin),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Label for a shortcut command in the in-app picker (not the OS-shown [label]). */
    fun actionLabel(cmd: String): String = when (cmd) {
        "doors" -> "Lock / unlock"
        "climate" -> "Climate"
        "open" -> "Open"
        else -> cmd.replaceFirstChar { it.uppercase() }
    }

    /** Short verb + car name used as a shortcut's visible label. */
    private fun label(context: Context, cmd: String, name: String): Pair<String, String> {
        val s = com.bloo.bluelink.ui.strings.stringsFor(
            com.bloo.bluelink.ui.strings.resolveLanguage("system", context.resources.configuration.locales[0]?.language ?: ""),
        )
        return when (cmd) {
            "doors" -> s.shortcutDoorsWord to s.shortcutLockUnlockTpl.replace("%1\$s", name)
            "climate" -> s.shortcutClimateWord to s.shortcutClimateTpl.replace("%1\$s", name)
            else -> name.take(10) to s.shortcutOpenTpl.replace("%1\$s", name)
        }
    }

    /** The stable shortcut id, for the OS and [refresh]'s [enabled] set; must match [carShortcut]/[oemShortcut]. */
    private fun id(cmd: String, vin: String) = "${cmd}_$vin"

    /**
     * Rebuild the dynamic shortcut set for the current cars. [enabled] is the set of "cmd_vin" ids
     * the user wants shown; null means show them all. An "Open <brand> app" shortcut is always
     * offered per signed-in brand.
     */
    fun refresh(context: Context, vehicles: List<Vehicle>, enabled: Set<String>? = null) {
        runCatching {
            val max = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context).coerceAtLeast(4)
            val items = ArrayList<ShortcutInfoCompat>()
            // "Open the <brand> app" comes first (one per distinct brand) so it's never the entry
            // dropped when a launcher caps the shortcut count.
            vehicles.distinctBy { it.brand }.forEach { v ->
                items += oemShortcut(context, v)
            }
            vehicles.forEach { v ->
                ACTIONS.forEach { cmd ->
                    if (enabled == null || id(cmd, v.vin) in enabled) items += carShortcut(context, v, cmd)
                }
            }
            ShortcutManagerCompat.setDynamicShortcuts(context, items.take(max))
            // Ones the person pinned to the home screen stay there when they leave the list above, and only this brings them up to date.
            val pinned = ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_PINNED).map { it.id }.toSet()
            val all = vehicles.distinctBy { it.brand }.map { oemShortcut(context, it) } +
                vehicles.flatMap { v -> ACTIONS.map { carShortcut(context, v, it) } }
            ShortcutManagerCompat.updateShortcuts(context, all.filter { it.id in pinned })
        }
    }

    /** Builds the shortcut for one car+command pair (e.g. "Doors · lock/unlock <car>"). */
    private fun carShortcut(context: Context, v: Vehicle, cmd: String): ShortcutInfoCompat {
        val (short, long) = label(context, cmd, v.name)
        val icon = when (cmd) {
            "doors" -> R.drawable.ic_shortcut_lock
            "climate" -> R.drawable.ic_shortcut_climate
            else -> R.drawable.ic_shortcut_car
        }
        return shortcut(context, "${cmd}_${v.vin}", v.vin, cmd, short, long, icon)
    }

    /** The "Open the <brand> app" shortcut, built from any car of that brand. */
    private fun oemShortcut(context: Context, v: Vehicle): ShortcutInfoCompat {
        val name = v.brand.links.appName
        val s = com.bloo.bluelink.ui.strings.stringsFor(
            com.bloo.bluelink.ui.strings.resolveLanguage("system", context.resources.configuration.locales[0]?.language ?: ""),
        )
        return shortcut(context, "bluelink_${v.brand.name}", v.vin, "bluelink", name, s.openBrandAppTpl.replace("%1\$s", name), R.drawable.ic_shortcut_car)
    }

    /** Wraps vin+cmd into the [ACTION] intent [MainActivity.handleShortcutIntent] parses, as a [ShortcutInfoCompat]. */
    private fun shortcut(
        context: Context,
        id: String,
        vin: String,
        cmd: String,
        shortLabel: String,
        longLabel: String,
        icon: Int,
    ): ShortcutInfoCompat {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = ACTION
            putExtra(EXTRA_VIN, vin)
            putExtra(EXTRA_CMD, cmd)
            putExtra(EXTRA_KEY, key(context))
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return ShortcutInfoCompat.Builder(context, id)
            .setShortLabel(shortLabel)
            .setLongLabel(longLabel)
            .setIcon(IconCompat.createWithResource(context, icon))
            .setIntent(intent)
            .build()
    }
}
