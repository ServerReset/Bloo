package com.bloo.bluelink.wear

import com.bloo.uicommon.AppIcons
import androidx.compose.ui.graphics.vector.ImageVector
import com.bloo.bluelink.data.CarAction
import com.bloo.bluelink.data.ClimateRequest
import com.bloo.bluelink.data.VehicleSnapshot
import com.bloo.bluelink.data.chargeLeftLabel
import com.bloo.bluelink.data.supportsHornLights

/**
 * One control that can sit in a quarter of the watch face. The registry below is the single list the face and
 * the chooser both read, so adding a control is one entry here.
 */
/** What a control acts on: the headings of the chooser, in the order they appear. */
internal enum class FaceGroup(val title: String, val icon: ImageVector) {
    Doors("Doors", AppIcons.Lock),
    Climate("Climate", AppIcons.Thermostat),
    Charging("Charging", AppIcons.Bolt),
    LightsAndHorn("Lights and horn", AppIcons.Flash),
    Car("Car", AppIcons.DirectionsCar),
}

internal data class FaceControl(
    /** What is stored in the wearer's choice; never change one. */
    val key: String,
    /** The heading it sits under in the chooser (the controls are grouped by what they act on). */
    val group: FaceGroup,
    /** A few words under its name in the chooser: what it does. */
    val hint: String = "",
    /** The name in the chooser (the quarter's own label may change with the car's state). */
    val choice: String,
    /** The word on the quarter, from the car's state ("Lock" or "Unlock"). */
    val label: (VehicleSnapshot, WearStrings) -> String,
    val icon: (VehicleSnapshot) -> ImageVector,
    /** The command it sends, as the app's own action name. */
    val action: String,
    /** False leaves the quarter quiet for a car that cannot do it (no battery, no horn). */
    val available: (VehicleSnapshot) -> Boolean = { true },
    /** Lit while the thing it controls is on. */
    val active: (VehicleSnapshot) -> Boolean = { false },
    /** Opens the car, so it asks once more first. */
    val confirm: (VehicleSnapshot) -> Boolean = { false },
    /** The climate settings the command carries (a saved preset's); null for a control that has none. */
    val request: ((VehicleSnapshot) -> ClimateRequest?)? = null,
    /**
     * True when the wearer has to choose first (a quarter set to a climate preset this car no longer has, or none
     * picked); the page then shows the list instead of failing.
     */
    val needsChoice: (VehicleSnapshot) -> Boolean = { false },
)

internal object WearFaceControls {
    const val NONE = "none"

    fun all(strings: WearStrings): List<FaceControl> = listOf(
        FaceControl(
            key = "lock", group = FaceGroup.Doors, hint = strings.lockHint, choice = strings.lockUnlockChoice,
            label = { car, s -> if (car.locked == true) s.unlockWord else s.lockWord },
            icon = { if (it.locked == true) AppIcons.LockOpen else AppIcons.Lock },
            action = CarAction.TOGGLE_LOCK,
            confirm = { it.locked == true },
        ),
        FaceControl(
            key = "lock_only", group = FaceGroup.Doors, hint = strings.lockOnlyHint, choice = strings.lockWord, label = { _, s -> s.lockWord }, icon = { AppIcons.Lock },
            action = CarAction.LOCK, active = { it.locked == true },
        ),
        FaceControl(
            key = "unlock_only", group = FaceGroup.Doors, hint = strings.unlockOnlyHint, choice = strings.unlockWord, label = { _, s -> s.unlockWord }, icon = { AppIcons.LockOpen },
            action = CarAction.UNLOCK, confirm = { true },
        ),
        FaceControl(
            key = "climate", group = FaceGroup.Climate, hint = strings.climateStopHint, choice = strings.climateToggleChoice,
            label = { car, s -> if (car.climateOn == true) s.climateOffWord else s.climateWord },
            icon = { AppIcons.Climate }, action = CarAction.TOGGLE_CLIMATE, active = { it.climateOn == true },
        ),
        FaceControl(
            key = "climate_on", group = FaceGroup.Climate, hint = strings.climateOnHint, choice = strings.climateOnWord, label = { _, s -> s.climateOnWord }, icon = { AppIcons.Climate },
            action = CarAction.CLIMATE_ON, active = { it.climateOn == true },
        ),
        FaceControl(
            key = "climate_off", group = FaceGroup.Climate, hint = strings.climateStopHint, choice = strings.climateOffWord, label = { _, s -> s.climateOffWord }, icon = { AppIcons.Close },
            action = CarAction.CLIMATE_OFF,
        ),
        FaceControl(
            key = "climate_smart", group = FaceGroup.Climate, hint = strings.smartClimateHint, choice = strings.smartClimateWord,
            label = { car, s -> if (car.climateOn == true) s.climateOffWord else s.smartClimateWord },
            icon = { AppIcons.SmartClimate }, action = CarAction.CLIMATE_SMART, active = { it.climateOn == true },
        ),
        // Opens the climate preset list and the quarter then holds the pick; stored as itself only before that.
        FaceControl(
            key = CLIMATE_PICK, group = FaceGroup.Climate, hint = strings.climatePresetHint, choice = strings.climatePresetChoice, label = { _, s -> s.climateWord }, icon = { AppIcons.Thermostat },
            action = CarAction.CLIMATE_ON, active = { it.climateOn == true }, needsChoice = { true },
        ),
        FaceControl(
            key = "charge", group = FaceGroup.Charging, hint = strings.climateStopHint, choice = strings.chargeToggleChoice,
            label = { car, s -> if (car.charging == true) s.stopChargeWord else s.chargeWord },
            icon = { AppIcons.Bolt }, action = CarAction.TOGGLE_CHARGE,
            available = { it.hasBattery }, active = { it.charging == true },
        ),
        FaceControl(
            key = "charge_on", group = FaceGroup.Charging, hint = strings.chargeOnHint, choice = strings.chargeWord, label = { _, s -> s.chargeWord }, icon = { AppIcons.Bolt },
            action = CarAction.CHARGE_ON, available = { it.hasBattery }, active = { it.charging == true },
        ),
        FaceControl(
            key = "charge_off", group = FaceGroup.Charging, hint = strings.chargeOffHint, choice = strings.stopChargeWord, label = { _, s -> s.stopChargeWord }, icon = { AppIcons.Close },
            action = CarAction.CHARGE_OFF, available = { it.hasBattery },
        ),
        FaceControl(
            key = "flash", group = FaceGroup.LightsAndHorn, hint = strings.flashHint, choice = strings.flashWord, label = { _, s -> s.flashWord }, icon = { AppIcons.Flash },
            action = CarAction.FLASH_LIGHTS, available = { it.toVehicle().supportsHornLights },
        ),
        FaceControl(
            key = "horn", group = FaceGroup.LightsAndHorn, hint = strings.hornHint, choice = strings.hornChoice, label = { _, s -> s.hornWord }, icon = { AppIcons.Notifications },
            action = CarAction.HORN_AND_LIGHTS, available = { it.toVehicle().supportsHornLights },
        ),
        FaceControl(
            key = "refresh", group = FaceGroup.Car, hint = strings.refreshHint, choice = strings.refreshChoice, label = { _, s -> s.refreshWord }, icon = { AppIcons.Refresh },
            action = CarAction.REFRESH,
        ),
    )

    /** What each quarter holds until the wearer chooses: the four everyday controls. */
    val defaults = listOf("lock", "climate", "charge", "flash")

    /** The chooser entry that leads to the list of climate presets; see the control of this key. */
    const val CLIMATE_PICK = "climate_pick"

    /** Smart climate's stored key (it is chosen from the preset list, not from the quarter chooser). */
    const val CLIMATE_SMART_KEY = "climate_smart"

    /** A stored choice that is one of the phone's climate presets is "preset:" and its id; the controls below are built from it. */
    const val PRESET_PREFIX = "preset:"

    /**
     * Starts one saved climate preset ([WearPresets]), built on demand from the stored id since presets belong to
     * the phone. A missing one asks which to use ([FaceControl.needsChoice]) instead of failing.
     */
    private fun presetControl(id: String, strings: WearStrings) = FaceControl(
        key = PRESET_PREFIX + id,
        group = FaceGroup.Climate,
        choice = strings.presetChoiceTpl.replace("%1\$s", WearPresets.findAny(id)?.name ?: strings.climateWord),
        label = { car, s -> WearPresets.find(car.vin, id)?.name ?: s.climateWord },
        icon = { AppIcons.Thermostat },
        action = CarAction.CLIMATE_ON,
        active = { it.climateOn == true },
        request = { WearPresets.find(it.vin, id)?.request },
        needsChoice = { WearPresets.find(it.vin, id) == null },
    )

    fun byKey(key: String, strings: WearStrings = WearStringsEn): FaceControl? =
        all(strings).firstOrNull { it.key == key }
            ?: key.takeIf { it.startsWith(PRESET_PREFIX) && it.length > PRESET_PREFIX.length }?.let { presetControl(it.removePrefix(PRESET_PREFIX), strings) }

    /**
     * The fixed controls this car can do. Presets aren't listed individually: "Climate preset…" opens their own list.
     */
    fun choicesFor(car: VehicleSnapshot, strings: WearStrings): List<FaceControl> =
        all(strings).filter { it.available(car) && it.key != CLIMATE_SMART_KEY }

    /**
     * The line under a quarter's name: what its control is doing for the car now. Lock shows the lock state, charging
     * shows the time left (else the charge limit) and climate shows that it runs. Blank when the car reports nothing for it.
     */
    fun detail(key: String, car: VehicleSnapshot, strings: WearStrings): String = when {
        key.startsWith("lock") || key.startsWith("unlock") -> car.locked?.let { if (it) strings.lockedWord else strings.unlockedWord }.orEmpty()
        key.startsWith("charge") -> (if (car.charging == true) car.chargeLeftLabel() else null)
            ?: car.chargeLimitPct?.let { "$it%" }.orEmpty()
        key.startsWith("climate") || key.startsWith(PRESET_PREFIX) -> if (car.climateOn == true) strings.climateRunningWord else ""
        else -> ""
    }

    /** Whether a stored key is one of the climate ones that the "Climate preset…" entry stands for. */
    fun isClimatePick(key: String) = key == CLIMATE_PICK || key == CLIMATE_SMART_KEY || key.startsWith(PRESET_PREFIX)
}


/** A face group's heading in [strings] (the enum titles stay canonical data). */
internal fun faceGroupTitle(group: FaceGroup, strings: WearStrings): String = when (group) {
    FaceGroup.Doors -> strings.groupDoors
    FaceGroup.Climate -> strings.groupClimate
    FaceGroup.Charging -> strings.groupCharging
    FaceGroup.LightsAndHorn -> strings.groupLightsHorn
    FaceGroup.Car -> strings.groupCar
}
