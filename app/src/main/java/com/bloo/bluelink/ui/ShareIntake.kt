package com.bloo.bluelink.ui

import androidx.core.net.toUri
import com.bloo.uicommon.ConfirmCancelButtons
import com.bloo.uicommon.DialogButton
import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.ListButton

import com.bloo.bluelink.data.UiState


import com.bloo.uicommon.BodyMediumText

import com.bloo.bluelink.data.readUriText
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.settingsBackupProblem
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.MotionMedium
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MotionShort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.update
import com.bloo.uicommon.GlassAlertDialog

// Things shared INTO Bloo from another app's share sheet: a picture (set as a car's photo, through the same crop step as
// Settings' "Change photo") or a settings file (imported, after a confirm, through the same import as Settings' "Restore").
// MainActivity hands the share to [offerSharedFile]; [ShareIntakeHost] shows the steps.

private val JsonTypes = setOf("application/json", "text/json")

/**
 * Whether an "Open with Bloo" intent is one we can read: a file URI (content or file) whose type
 * Bloo takes. Pure string work, so it is unit-tested.
 */
internal fun acceptsOpenWith(uri: String?, mime: String?): Boolean {
    val scheme = uri?.substringBefore("://")?.lowercase()
    return (scheme == "content" || scheme == "file") && acceptsShare(listOf(mime.orEmpty()))
}

/** Whether content of these MIME types is something Bloo takes (see [offerSharedFile]). Pure, so it is unit-tested. */
internal fun acceptsShare(mimeTypes: List<String>): Boolean = mimeTypes.any {
    val type = it.lowercase()
    type.startsWith("image/") || type in JsonTypes
}

/**
 * A drop target for the whole app: on ChromeOS, DeX or any desktop window a photo or a settings
 * file can be dragged onto Bloo, and it takes the same path as a share.
 */
@Composable
fun Modifier.shareDropTarget(vm: AppViewModel): Modifier {
    val context = LocalContext.current
    val target = remember(vm, context) {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                val drop = event.toAndroidDragEvent()
                val clip = drop.clipData ?: return false
                val item = (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }.firstOrNull() ?: return false
                val mime = clip.description?.let { d -> if (d.mimeTypeCount > 0) d.getMimeType(0) else null }
                vm.offerSharedFile(item, mime ?: context.contentResolver.getType(item))
                return true
            }
        }
    }
    return dragAndDropTarget(
        shouldStartDragAndDrop = { event ->
            val clip = event.toAndroidDragEvent().clipData
            // API 37 dropped the no-arg getMimeType: read every type the clip declares.
            clip != null && acceptsShare((0 until (clip.description?.mimeTypeCount ?: 0)).mapNotNull { clip.description?.getMimeType(it) })
        },
        target = target,
    )
}

/** Takes a share that arrived with [mime] and starts the step it needs. Anything else is refused, with a reason. */
fun AppViewModel.offerSharedFile(uri: Uri, mime: String?) {
    val type = mime.orEmpty().lowercase()
    when {
        type.startsWith("image/") -> _state.update { it.copy(sharedImageUri = uri.toString(), sharedImageVin = null) }
        type in JsonTypes -> viewModelScope.launch {
            // Checked now, not at import: a file that is not a Bloo backup is said so at once, and never offered for import.
            val json = withContext(Dispatchers.IO) {
                getApplication<android.app.Application>().readUriText(uri)
            }
            val problem = if (json == null) strings().couldntReadFile else settingsStore.settingsBackupProblem(json)
            if (problem != null) {
                AppLog.log("⚠ Shared settings file refused: $problem")
                showError(problem)
                return@launch
            }
            _state.update { it.copy(sharedSettingsUri = uri.toString()) }
        }
        else -> showError(strings().shareTakePhotoOrSettings)
    }
}


/** Picks the car a shared picture is for; the crop step then runs for it. */
internal fun AppViewModel.chooseSharedImageCar(vin: String) = _state.update { it.copy(sharedImageVin = vin) }

internal fun AppViewModel.endSharedImage() = _state.update { it.copy(sharedImageUri = null, sharedImageVin = null) }

internal fun AppViewModel.endSharedSettings() = _state.update { it.copy(sharedSettingsUri = null) }

/**
 * The share steps, drawn over the app: a picture asks which car it is for (straight to the crop when there is only one), then
 * crops and saves it; a settings file asks to be confirmed, then imports.
 */
@Composable
internal fun ShareIntakeHost(vm: AppViewModel, stateHolder: State<UiState>) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    val imageUri by remember { derivedStateOf { stateHolder.value.sharedImageUri } }
    val imageVin by remember { derivedStateOf { stateHolder.value.sharedImageVin } }
    val settingsUri by remember { derivedStateOf { stateHolder.value.sharedSettingsUri } }
    val vehicles by remember { derivedStateOf { stateHolder.value.vehicles } }

    // Acted on once per share, not on every recomposition: a picture with no car to put it on says so, one car takes it.
    LaunchedEffect(imageUri, imageVin, vehicles) {
        val pending = imageUri ?: return@LaunchedEffect
        when {
            vehicles.isEmpty() -> {
                vm.endSharedImage()
                vm.showError(strings.signInFirstShare)
            }
            imageVin == null && vehicles.size == 1 -> vm.chooseSharedImageCar(vehicles.first().vin)
        }
    }

    val chosen = imageVin
    val uri = imageUri
    if (uri != null && chosen == null && vehicles.size > 1) {
        SharedCarChooser(
            vehicles = vehicles,
            onPick = { vm.chooseSharedImageCar(it.vin) },
            onDismiss = { vm.endSharedImage() },
        )
    }

    val crop = if (uri != null && chosen != null) chosen to uri else null
    AnimatedVisibility(visible = crop != null, enter = fadeIn(tween(MotionMedium)), exit = fadeOut(tween(MotionShort))) {
        if (crop != null) {
            CropScreen(
                vin = crop.first,
                uriString = crop.second,
                onCancel = { vm.endSharedImage() },
                onSave = { path ->
                    vm.setVehicleImage(crop.first, path)
                    vm.endSharedImage()
                },
            )
        }
    }

    val settings = settingsUri
    if (settings != null) {
        GlassAlertDialog(
            onDismissRequest = { vm.endSharedSettings() },
            icon = AppIcons.Settings,
            title = strings.importSettingsTitle,
            text = {
                BodyMediumText(
                    strings.importSettingsBody,
                )
            },
            buttons = {
                ConfirmCancelButtons(
                    strings.importButton,
                    onConfirm = {
                        vm.endSharedSettings()
                        vm.importSettings(context, settings.toUri())
                    },
                    onCancel = { vm.endSharedSettings() },
                    confirmEmphasis = ButtonEmphasis.Tonal,
                    cancel = strings.cancel,
                )
            },
        )
    }
}

/**
 * The cars a shared picture can go to: one row each, with the car's name and its model. The VIN stays off the screen;
 * nothing here needs it.
 */
@Composable
private fun SharedCarChooser(vehicles: List<Vehicle>, onPick: (Vehicle) -> Unit, onDismiss: () -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        icon = AppIcons.DirectionsCar,
        title = strings.usePhotoForTitle,
        text = {
            DsCaption(strings.pickCarForPhoto)
            vehicles.forEach { v ->
                ListButton(
                    title = v.name.ifBlank { v.model },
                    subtitle = v.model.ifBlank { null },
                    icon = AppIcons.DirectionsCar,
                    onClick = { onPick(v) },
                )
            }
        },
        buttons = { DialogButton(strings.cancel, onDismiss) },
    )
}
