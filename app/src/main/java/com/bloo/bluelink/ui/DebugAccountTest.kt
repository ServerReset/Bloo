package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UpdateInfo

import kotlinx.coroutines.flow.update
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bloo.bluelink.BuildConfig
import com.bloo.bluelink.data.Brand
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * DEBUG-ONLY hooks for the emulator real-account test (.github/realtest.sh via DebugFixturesReceiver), which cannot
 * read the screen, so it drives the app through these and reads "BlooTest" log lines. The CI log is public, so those
 * lines carry states and counts, never a car's name, VIN or place.
 */
internal object DebugProbe {
    fun mark(message: String) {
        // Anything shaped like a VIN is taken out here too, whoever wrote the line.
        if (BuildConfig.DEBUG) android.util.Log.i("BlooTest", message.replace(Regex("[A-HJ-NPR-Z0-9]{17}"), "<vin>"))
    }
}

internal sealed interface DebugAccountCommand {
    class Login(val user: String, val password: String, val pin: String, val brand: Brand) : DebugAccountCommand
    class Reauth(val user: String, val password: String, val pin: String, val brand: Brand) : DebugAccountCommand
    object AppLockOn : DebugAccountCommand
    object LockCar : DebugAccountCommand
    object FinishOnboarding : DebugAccountCommand
    /** AutoLock on (dry run: it never sends a command, 5 s countdown) or off for the first car, through the app's own settings path. */
    class AutoLock(val on: Boolean) : DebugAccountCommand
    /** A made-up newer build on offer, so the screenshots always show the update card and its dot (a real one depends on timing). */
    object OfferUpdate : DebugAccountCommand
}

internal object DebugAccountTest {
    val commands = MutableSharedFlow<DebugAccountCommand>(extraBufferCapacity = 4)

    /** Set by the screenshot run's made-up update: the app's own check, finding nothing newer, must not take it away mid-run. */
    @Volatile var offerPinned = false
}

/** Runs the test's commands against the app and logs each change of the app's state, with every car's name and VIN taken out. */
@Composable
internal fun DebugAccountTestHost(vm: AppViewModel) {
    if (!BuildConfig.DEBUG) return
    val context = LocalContext.current
    val state = vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        DebugAccountTest.commands.collect { c ->
            when (c) {
                is DebugAccountCommand.Login -> {
                    DebugProbe.mark("command: sign in")
                    vm.login(c.user, c.password, c.pin, c.brand)
                }
                is DebugAccountCommand.Reauth -> {
                    DebugProbe.mark("command: restart sign-in (bootReauth=${state.value.bootReauth})")
                    vm.reauthAfterRestart(c.user, c.password, c.pin, c.brand, context.findFragmentActivity())
                }
                DebugAccountCommand.AppLockOn -> {
                    DebugProbe.mark("command: app lock on (device lock usable=${vm.canUseBiometrics()})")
                    vm.setBiometricLock(true)
                }
                is DebugAccountCommand.AutoLock -> {
                    // On for the first car; off for every car (the debug trigger may have turned it on for another).
                    val cars = if (c.on) listOfNotNull(state.value.vehicles.firstOrNull()) else state.value.vehicles
                    DebugProbe.mark("command: AutoLock ${if (c.on) "on (dry run)" else "off"} (${cars.size} car(s))")
                    cars.forEach {
                        vm.setAutoLockConfig(
                            it.vin,
                            com.bloo.bluelink.autolock.AutoLockConfig(
                                enabled = c.on, deviceAddress = "00:00:00:00:00:00", deviceName = "debug", graceSeconds = 5, dryRun = true,
                            ),
                        )
                    }
                }
                DebugAccountCommand.FinishOnboarding -> {
                    DebugProbe.mark("command: finish the first-run pages")
                    vm.finishOnboarding()
                }
                DebugAccountCommand.OfferUpdate -> {
                    DebugProbe.mark("command: offer a made-up update")
                    DebugAccountTest.offerPinned = true
                    val run = com.bloo.bluelink.data.WorkflowRun(runNumber = 99_999, htmlUrl = "https://example.invalid/", displayTitle = "Build #99999")
                    vm._updateAvailable.value = UpdateInfo(run)
                    vm._updateProgress.update { it.copy(tileDismissed = false) }
                }
                DebugAccountCommand.LockCar -> {
                    val car = state.value.vehicles.firstOrNull()
                    DebugProbe.mark("command: lock the first car (${if (car == null) "no car" else "car found"})")
                    car?.let { vm.lock(it) }
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        snapshotFlow {
            val s = state.value
            var message = vm.message.value?.text.orEmpty()
            for (v in s.vehicles) {
                if (v.name.isNotBlank()) message = message.replace(v.name, "<car>")
                message = message.replace(v.vin, "<vin>")
            }
            for (place in s.placeNames.values) if (place.toString().isNotBlank()) message = message.replace(place.toString(), "<place>")
            // An email address, and any run of digits long enough to be a PIN, a coordinate or a phone number.
            message = message.replace(Regex("[^\\s@]+@[^\\s@]+"), "<email>").replace(Regex("\\d{4,}"), "<n>")
            val pending = vm.pending.value.map { it.substringAfterLast(':') }.sorted()
            val awaiting = vm.awaitingCar.value.map { it.substringAfterLast(':') }.sorted()
            "state: screen=${s.screen::class.simpleName} locked=${vm.locked.value} bootReauth=${s.bootReauth} cars=${s.vehicles.size} " +
                "pending=$pending awaitingCar=$awaiting otp=${s.kiaOtp != null || s.canadaOtp != null} message=\"$message\""
        }.distinctUntilChanged().collect { DebugProbe.mark(it.replace(Regex("[A-HJ-NPR-Z0-9]{17}"), "<vin>")) }
    }
}
