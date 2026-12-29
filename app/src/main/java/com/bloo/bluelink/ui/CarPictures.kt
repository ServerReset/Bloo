package com.bloo.bluelink.ui

import com.bloo.uicommon.PanelShape
import com.bloo.uicommon.DialogButton
import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.DsButton
import com.bloo.uicommon.DsButtonTone




import com.bloo.uicommon.BodyMediumText

import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import com.bloo.bluelink.data.Vehicle
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapHairline
import androidx.compose.foundation.layout.padding
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.PhotoTile
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import com.bloo.uicommon.GlassAlertDialog

private val NonAlnum = Regex("[^a-z0-9]+")

/** One bundled car picture: which model it is, which colour, and the asset it is read from. */
internal data class CarPicture(val group: String, val colour: String, val url: String)

/**
 * Car cut-outs bundled in assets/cars, one per model and paint. The catalogue is read off file names
 * (`car-ioniq-5-n-atlas-white-matte.webp`), so adding a picture is dropping in a file.
 */
internal object CarPictures {
    private const val DIR = "cars"
    const val URL_PREFIX = "file:///android_asset/$DIR/"

    private val models = listOf("ioniq-5", "ioniq-6", "ioniq-9", "ev6", "ev9")
    private val variants = mapOf("n" to " N", "original" to " (original)", "facelift" to " (facelift)")

    @Volatile private var cached: List<CarPicture>? = null

    fun all(context: Context): List<CarPicture> = cached ?: load(context).also { cached = it }

    private fun load(context: Context): List<CarPicture> =
        (runCatching { context.assets.list(DIR) }.getOrNull().orEmpty()).mapNotNull { file ->
            val slug = file.substringBeforeLast('.')
            val rest = slug.removePrefix("car-")
            val model = models.firstOrNull { rest.startsWith("$it-") } ?: return@mapNotNull null
            var tail = rest.removePrefix("$model-")
            var label = model.replace("-", " ").uppercase()
            variants.entries.firstOrNull { tail.startsWith("${it.key}-") }?.let {
                label += it.value
                tail = tail.removePrefix("${it.key}-")
            }
            CarPicture(label, colourName(tail), URL_PREFIX + file)
        }.sortedWith(compareBy({ it.group }, { it.colour }))

    private fun colourName(slug: String): String =
        slug.split('-').joinToString(" ") { if (it == "with") it else it.replaceFirstChar(Char::titlecase) }

    /** The group that fits [v] best (a car called "IONIQ 5" opens on the IONIQ 5), or null when none does. */
    fun groupFor(v: Vehicle, pictures: List<CarPicture>): String? {
        fun squash(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
        val said = squash("${v.model} ${v.name}")
        val wantsN = said.contains("ioniq5n")
        return pictures.map { it.group }.distinct()
            .filter { said.contains(squash(it.substringBefore(" (").removeSuffix(" N"))) }
            .minByOrNull { g -> if (g.endsWith(" N") == wantsN && "(" !in g) 0 else 1 }
    }
}

/**
 * The bundled picture of this car, or null unless model and colour are known well enough (whole or contained colour
 * name; plain preferred over matte unless the car says matte). Wrong paint is worse than none, so no guess is made.
 */
internal fun matchCarPicture(model: String, name: String, colour: String?, pictures: List<CarPicture>): CarPicture? {
    fun squash(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
    fun words(s: String) = s.lowercase().split(NonAlnum).filter { it.isNotEmpty() && it != "matte" }.toSet()
    val wanted = colour?.let(::squash)?.takeIf { it.isNotEmpty() } ?: return null
    val wantedWords = words(colour)
    val said = squash("$model $name")
    val wantsN = said.contains("ioniq5n")
    val wantsMatte = wanted.contains("matte")
    val scored = pictures
        .filter { said.contains(squash(it.group.substringBefore(" (").removeSuffix(" N"))) }
        .filter { (it.group.contains(" N")) == wantsN }
        .mapNotNull { p ->
            val c = squash(p.colour)
            val shared = words(p.colour).intersect(wantedWords).size
            val score = when {
                c == wanted -> 4
                c.removeSuffix("matte") == wanted.removeSuffix("matte") && (wantsMatte == c.endsWith("matte")) -> 4
                c.contains(wanted) || wanted.contains(c) -> 3
                // "Glacial White" for "Glacial White Pearl": two shared words is the same paint, one ("white") is not.
                shared >= 2 -> 2
                else -> 0
            }
            if (score == 0) null else Triple(p, score, if ("(" in p.group) 0 else 1)
        }
    val best = scored.maxOfOrNull { it.second } ?: return null
    val top = scored.filter { it.second == best }
    // A loose match must be unique: two paints fitting equally (a bare "BLUE") means the account has not said which.
    if (best < 4 && top.map { it.first.colour }.distinct().size > 1) return null
    return top.maxWithOrNull(compareBy<Triple<CarPicture, Int, Int>> { it.third }.thenBy { if (wantsMatte == it.first.colour.endsWith("Matte")) 1 else 0 })?.first
}

/** A cut-out picture is drawn whole against the pebble (not cropped, not frosted): a PNG the user chose, or a bundled one. */
internal fun isCutoutPhoto(url: String): Boolean =
    url.endsWith(".png", ignoreCase = true) || url.startsWith(CarPictures.URL_PREFIX)

/** The button that opens the picture chooser for [v], and the chooser itself. */
@Composable
internal fun CarPictureButton(v: Vehicle, current: String?, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    var open by remember { mutableStateOf(false) }
    DsButton(strings.pickCarPicture, onClick = { open = true })
    if (open) CarPictureDialog(v, current, onPick = { vm.setVehicleImage(v.vin, it); open = false }, onDismiss = { open = false })
}

@Composable
private fun CarPictureDialog(v: Vehicle, current: String?, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    val pictures = remember { CarPictures.all(context) }
    val groups = remember(pictures) { pictures.map { it.group }.distinct() }
    var group by remember {
        mutableStateOf(pictures.firstOrNull { it.url == current }?.group ?: CarPictures.groupFor(v, pictures) ?: groups.firstOrNull())
    }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        icon = AppIcons.DirectionsCar,
        title = strings.carPictureTitle,
        text = {
            if (pictures.isEmpty()) BodyMediumText(strings.noBundledPictures)
            else CarPictureGrid(pictures, groups, group, current, { group = it }, onPick)
        },
        buttons = { DialogButton(strings.close, onDismiss) },
    )
}

@Composable
private fun CarPictureGrid(
    pictures: List<CarPicture>,
    groups: List<String>,
    group: String?,
    current: String?,
    onGroup: (String) -> Unit,
    onPick: (String) -> Unit,
) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
        DsCaption(strings.chooseModelPaint)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(GapRow)) {
            groups.forEach { g ->
                DsButton(g, onClick = { onGroup(g) }, tone = if (g == group) DsButtonTone.Confirm else DsButtonTone.Tonal)
            }
        }
        val shown = remember(pictures, group) { pictures.filter { it.group == group } }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxWidth().height(com.bloo.uicommon.BlooSize.CarPicturePager),
            horizontalArrangement = Arrangement.spacedBy(GapRow),
            verticalArrangement = Arrangement.spacedBy(GapRow),
        ) {
            items(shown, key = { it.url }) { p ->
                Column(
                    Modifier.clip(PanelShape).selectable(selected = p.url == current, role = Role.RadioButton) { onPick(p.url) },
                    verticalArrangement = Arrangement.spacedBy(com.bloo.uicommon.BlooSize.MicroGap),
                ) {
                    AsyncImage(model = p.url, contentDescription = strings.pictureInColourTpl.replace("%1\$s", p.group).replace("%2\$s", p.colour), contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(com.bloo.uicommon.BlooSize.CarPictureThumb))
                    DsCaption(p.colour + if (p.url == current) " ✓" else "", modifier = Modifier.padding(start = GapRow, end = GapRow, bottom = GapHairline))
                }
            }
        }
    }
}

/** A car's photo in the shared [PhotoTile], or the car glyph without one; used by map pins, cluster chips and pointers. */
@Composable
internal fun CarPhotoTile(
    photo: String?,
    tint: Color,
    contentDescription: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    size: DpSize = com.bloo.uicommon.BlooSize.PhotoTileSize,
    selected: Boolean = false,
    glyphSize: Dp = com.bloo.uicommon.ButtonIconSize,
) {
    PhotoTile(
        hasPhoto = photo != null,
        glyph = AppIcons.DirectionsCar,
        tint = tint,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier,
        size = size,
        selected = selected,
        glyphSize = glyphSize,
        photo = { tileModifier ->
            AsyncImage(
                model = rememberPhotoModel(photo!!),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = tileModifier,
            )
        },
    )
}
