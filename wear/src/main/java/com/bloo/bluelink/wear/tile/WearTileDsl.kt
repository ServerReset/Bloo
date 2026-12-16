package com.bloo.bluelink.wear

import android.content.Context
import androidx.concurrent.futures.CallbackToFutureAdapter
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.ContainerDimension
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.DimensionBuilders.sp
import androidx.wear.protolayout.DimensionBuilders.wrap
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.LayoutElementBuilders.LayoutElement
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.tiles.TileBuilders
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import com.bloo.bluelink.data.SnapshotStore
import kotlinx.coroutines.launch
import com.bloo.bluelink.suspendRunCatching

/*
 * The tile's building blocks (a tile cannot use Compose), so [BlooTileService]'s layout reads as its tree.
 * Sizes are dp (sp for text), colours ARGB ints.
 */

/** A single line of text. */
internal fun tileText(value: String, size: Float, color: Int, bold: Boolean = false): LayoutElement =
    LayoutElementBuilders.Text.Builder()
        .setText(value)
        .setFontStyle(
            LayoutElementBuilders.FontStyle.Builder()
                .setSize(sp(size))
                .setColor(argb(color))
                .apply { if (bold) setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD) }
                .build(),
        )
        .setMaxLines(1)
        // ELLIPSIZE_END, not its replacement ELLIPSIZE: older tile renderers treat an unknown mode as cut mid-letter.
        .setOverflow(@Suppress("DEPRECATION") LayoutElementBuilders.TEXT_OVERFLOW_ELLIPSIZE_END)
        .build()

/** Empty space of [width] by [height] dp (either may be 0). */internal fun tileSpace(width: Float = 0f, height: Float = 0f): LayoutElement =
    LayoutElementBuilders.Spacer.Builder().apply {
        if (width > 0f) setWidth(dp(width))
        if (height > 0f) setHeight(dp(height))
    }.build()

/** Children stacked on top of each other, centred (a hub over a grid over a ring). */
internal fun tileBox(
    vararg children: LayoutElement,
    width: ContainerDimension = expand(),
    height: ContainerDimension = expand(),
    modifiers: ModifiersBuilders.Modifiers? = null,
): LayoutElement =
    LayoutElementBuilders.Box.Builder()
        .setWidth(width)
        .setHeight(height)
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
        .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
        .apply { modifiers?.let { setModifiers(it) }; children.forEach { addContent(it) } }
        .build()

/** Children top to bottom, centred. */
internal fun tileColumn(
    vararg children: LayoutElement,
    width: ContainerDimension = wrap(),
    height: ContainerDimension = wrap(),
    modifiers: ModifiersBuilders.Modifiers? = null,
): LayoutElement =
    LayoutElementBuilders.Column.Builder()
        .setWidth(width)
        .setHeight(height)
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
        .apply { modifiers?.let { setModifiers(it) }; children.forEach { addContent(it) } }
        .build()

/** Children left to right. */
internal fun tileRow(
    vararg children: LayoutElement,
    width: ContainerDimension = expand(),
    height: ContainerDimension = expand(),
): LayoutElement =
    LayoutElementBuilders.Row.Builder()
        .setWidth(width)
        .setHeight(height)
        .apply { children.forEach { addContent(it) } }
        .build()

/** Per-corner radii: each of [topLeft], [topRight], [bottomRight], [bottomLeft] in dp. */
internal fun tileCorners(topLeft: Float, topRight: Float, bottomRight: Float, bottomLeft: Float): ModifiersBuilders.Corner {
    fun r(v: Float) = ModifiersBuilders.CornerRadius.Builder(dp(v), dp(v)).build()
    return ModifiersBuilders.Corner.Builder()
        .setTopLeftRadius(r(topLeft)).setTopRightRadius(r(topRight))
        .setBottomRightRadius(r(bottomRight)).setBottomLeftRadius(r(bottomLeft))
        .build()
}

/** A single radius on every corner, in dp. */
internal fun tileCorner(radius: Float): ModifiersBuilders.Corner =
    ModifiersBuilders.Corner.Builder().setRadius(dp(radius)).build()

/** Background, rim, tap, spoken description and padding for one element; each is optional. */
internal fun tileModifiers(
    background: Int? = null,
    corner: ModifiersBuilders.Corner? = null,
    border: Int? = null,
    clickableId: String? = null,
    onClick: ActionBuilders.Action? = null,
    description: String? = null,
    padding: Float? = null,
): ModifiersBuilders.Modifiers =
    ModifiersBuilders.Modifiers.Builder().apply {
        if (background != null) {
            setBackground(
                ModifiersBuilders.Background.Builder().setColor(argb(background)).apply { corner?.let { setCorner(it) } }.build(),
            )
        }
        if (border != null) setBorder(ModifiersBuilders.Border.Builder().setWidth(dp(1f)).setColor(argb(border)).build())
        if (clickableId != null && onClick != null) {
            setClickable(ModifiersBuilders.Clickable.Builder().setId(clickableId).setOnClick(onClick).build())
        }
        if (description != null) setSemantics(ModifiersBuilders.Semantics.Builder().setContentDescription(description).build())
        if (padding != null) setPadding(ModifiersBuilders.Padding.Builder().setAll(dp(padding)).build())
    }.build()

/** Reads the phone's accent and the tile's snapshot, in that order. Both tiles start here. */
internal suspend fun loadTileSnapshot(context: Context): SnapshotStore.SnapshotData? {
    // The phone's accent, read before anything is drawn (the tile has no Compose theme to carry it).
    WearAccent.load(context)
    return suspendRunCatching { SnapshotStore(context).current() }.getOrNull()
}

/** The car a tile shows: the one chosen for tiles, else the phone's selected car; null with no snapshot or no car. */
internal suspend fun loadTileCar(context: Context): com.bloo.bluelink.data.VehicleSnapshot? =
    loadTileSnapshot(context)?.let { WearTileCar.pick(context.applicationContext, it.vehicles) ?: it.selected }

/** The display's real short side in dp, so a tile is sized from it rather than stretched; [fallback] when the request has none. */
internal fun androidx.wear.tiles.RequestBuilders.TileRequest.tileSide(fallback: Float): Float =
    deviceConfiguration.let { minOf(it.screenWidthDp, it.screenHeightDp).toFloat() }.takeIf { it > 0f } ?: fallback

/** A tile of one [layout], redrawn about every [freshnessMs] while it is on screen. */
internal fun tileWithLayout(resourcesVersion: String, freshnessMs: Long, layout: androidx.wear.protolayout.LayoutElementBuilders.LayoutElement) =
    androidx.wear.tiles.TileBuilders.Tile.Builder()
        .setResourcesVersion(resourcesVersion)
        .setFreshnessIntervalMillis(freshnessMs)
        .setTileTimeline(androidx.wear.protolayout.TimelineBuilders.Timeline.fromLayoutElement(layout))
        .build()

/**
 * A tap that opens the watch app, on the face control [actionKey] (and, when a quarter was pressed, its [slot]) so the app runs
 * exactly what a press on the face would. With neither, it just opens the app.
 */
internal fun Context.tileLaunch(actionKey: String? = null, slot: Int? = null): ActionBuilders.Action {
    val activity = ActionBuilders.AndroidActivity.Builder()
        .setPackageName(packageName)
        .setClassName(WearMainActivity::class.java.name)
    if (actionKey != null) {
        activity.addKeyToExtraMapping(
            WearMainActivity.EXTRA_ACTION,
            ActionBuilders.AndroidStringExtra.Builder().setValue(actionKey).build(),
        )
    }
    if (slot != null) {
        activity.addKeyToExtraMapping(
            WearMainActivity.EXTRA_SLOT,
            ActionBuilders.AndroidIntExtra.Builder().setValue(slot).build(),
        )
    }
    return ActionBuilders.LaunchAction.Builder().setAndroidActivity(activity.build()).build()
}

/**
 * Answers a tile request with [build], or with [fallback] when it throws: whatever happens the request is answered, because
 * an unset completer leaves the tile spinning for good. [name] only labels the future.
 */
internal fun answerTile(
    scope: CoroutineScope,
    name: String,
    fallback: () -> TileBuilders.Tile,
    build: suspend () -> TileBuilders.Tile,
): ListenableFuture<TileBuilders.Tile> =
    CallbackToFutureAdapter.getFuture { completer ->
        scope.launch {
            val tile = try {
                build()
            } catch (t: Throwable) {
                // The fallback is itself a last resort, not a guarantee: if it fails too, answer with an empty
                // tile rather than leave the request unanswered (an unset completer spins the tile for good).
                runCatching { fallback() }.getOrElse { TileBuilders.Tile.Builder().build() }
            }
            completer.set(tile)
        }
        name
    }

/** A click on [id] that runs [action] (a tile press can only launch the app). */
internal fun clickable(id: String, action: ActionBuilders.Action): ModifiersBuilders.Clickable =
    ModifiersBuilders.Clickable.Builder().setId(id).setOnClick(action).build()

/** [child] centred in whatever room its parent gives it. */
internal fun centered(child: LayoutElement): LayoutElement =
    LayoutElementBuilders.Box.Builder()
        .setWidth(expand())
        .setHeight(expand())
        .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
        .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
        .addContent(child)
        .build()
