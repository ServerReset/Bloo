package com.bloo.bluelink.ui

import com.bloo.bluelink.data.KiaOtpUi
import com.bloo.bluelink.data.CanadaOtpUi

import com.bloo.bluelink.data.AppLog
import com.bloo.bluelink.data.BlueLinkRepository
import com.bloo.bluelink.data.Brand
import com.bloo.bluelink.data.CanadaAuth
import com.bloo.bluelink.data.Credentials
import com.bloo.bluelink.data.EuRepository
import com.bloo.bluelink.data.KiaAuth
import com.bloo.bluelink.data.maskEmail
import kotlinx.coroutines.flow.update

// --- Sign-in: brand logins, one-time-code steps, add-account --

/** Sign in (or add another account). Multiple brands can be active at once. */
fun AppViewModel.login(username: String, password: String, pin: String, brand: Brand) {
    if (username.isBlank() || password.isBlank() || (pin.isBlank() && brand.pinRequiredToSignIn)) {
        postMessage(if (brand.pinRequiredToSignIn) "Email, password and PIN are all required" else "Email and password are required")
        return
    }
    if (brand == Brand.KIA) {
        loginKia(username.trim(), password, pin.trim())
        return
    }
    if (brand.isCanada) {
        loginCanada(username.trim(), password, pin.trim(), brand)
        return
    }
    if (brand.isEurope) {
        loginEurope(username.trim(), password, pin.trim(), brand)
        return
    }
    launchBusy {
        (repoFor(brand) as BlueLinkRepository).login(username.trim(), password, pin.trim())
        credentialStore.save(Credentials(username.trim(), password, pin.trim(), brand))
        AppLog.log("Signed in as ${maskEmail(username.trim())} (${brand.label})")
        finishSignIn()
        loadGarageInternal()
    }
}

/** Europe (Hyundai Bluelink EU) sign-in: single-step like Hyundai/Genesis US, against [EuRepository]. */
private fun AppViewModel.loginEurope(username: String, password: String, pin: String, brand: Brand) {
    launchBusy {
        (repoFor(brand) as EuRepository).login(username, password, pin)
        credentialStore.save(Credentials(username, password, pin, brand))
        AppLog.log("Signed in as ${maskEmail(username)} (${brand.label})")
        finishSignIn()
        loadGarageInternal()
    }
}

/**
 * Step 1 of Kia login. Kia either logs straight in ([KiaAuth.LoggedIn]) or demands a one-time code
 * ([KiaAuth.OtpRequired]), depending on the account.
 */
private fun AppViewModel.loginKia(username: String, password: String, pin: String) {
    launchBusy {
        when (val auth = kiaRepo().startLogin(username, password, pin)) {
            is KiaAuth.LoggedIn -> {
                kiaPending = null
                finishKiaLogin(Credentials(username, password, pin, Brand.KIA))
            }
            is KiaAuth.OtpRequired -> {
                kiaPending = Credentials(username, password, pin, Brand.KIA)
                AppLog.log("Kia requires a one-time code (email: ${auth.hasEmail}, sms: ${auth.hasSms})")
                _state.update { it.copy(kiaOtp = KiaOtpUi(auth)) }
            }
        }
    }
}

/** Send the Kia one-time code to the chosen destination ("EMAIL"/"SMS"). */
fun AppViewModel.kiaSendOtp(notifyType: String) {
    val otp = _state.value.kiaOtp ?: return
    launchBusy {
        kiaRepo().sendOtp(otp.challenge, notifyType)
        AppLog.log("Kia one-time code sent via $notifyType")
        _state.update { it.copy(kiaOtp = otp.copy(sentTo = notifyType)) }
    }
}

/** Verify the Kia one-time code and finish signing in. */
fun AppViewModel.kiaVerifyOtp(code: String) {
    val otp = _state.value.kiaOtp ?: return
    val creds = kiaPending ?: return
    val typed = codeOrComplain(code) ?: return
    launchBusy {
        kiaRepo().verifyOtp(creds.email, creds.password, creds.pin, typed, otp.challenge)
        kiaPending = null
        _state.update { it.copy(kiaOtp = null) }
        finishKiaLogin(creds)
    }
}

/** Backs out of the Kia OTP challenge, dropping the never-persisted credentials. */
fun AppViewModel.kiaCancelOtp() {
    kiaPending = null
    _state.update { it.copy(kiaOtp = null) }
}

private suspend fun AppViewModel.finishKiaLogin(creds: Credentials) {
    credentialStore.save(creds)
    AppLog.log("Signed in as ${maskEmail(creds.email)} (Kia)")
    finishSignIn()
    loadGarageInternal()
}

/** Step 1 of Canada login: attempt sign-in with username/password. */
private fun AppViewModel.loginCanada(username: String, password: String, pin: String, brand: Brand) {
    launchBusy {
        when (val auth = canadaRepo(brand).startLogin(username, password, pin)) {
            is CanadaAuth.LoggedIn -> {
                canadaPending = null
                finishCanadaLogin(Credentials(username, password, pin, brand))
            }
            is CanadaAuth.OtpRequired -> {
                canadaPending = Credentials(username, password, pin, brand)
                canadaRepo(brand).sendOtp(auth)
                AppLog.log("${brand.label} requires a one-time code (email)")
                _state.update { it.copy(canadaOtp = CanadaOtpUi(auth, brand)) }
            }
        }
    }
}

/** Verify the Canada one-time code and finish signing in. */
fun AppViewModel.canadaVerifyOtp(code: String) {
    val otp = _state.value.canadaOtp ?: return
    val creds = canadaPending ?: return
    val typed = codeOrComplain(code) ?: return
    launchBusy {
        canadaRepo(otp.brand).verifyOtp(creds.email, creds.pin, typed, otp.challenge)
        canadaPending = null
        _state.update { it.copy(canadaOtp = null) }
        finishCanadaLogin(creds)
    }
}

/** Backs out of the Canada OTP challenge, dropping the never-persisted credentials. */
fun AppViewModel.canadaCancelOtp() {
    canadaPending = null
    _state.update { it.copy(canadaOtp = null) }
}

/** Finishes a fully authenticated Canada login (direct or after [canadaVerifyOtp]); same shape as [finishKiaLogin]. */
private suspend fun AppViewModel.finishCanadaLogin(creds: Credentials) {
    credentialStore.save(creds)
    AppLog.log("Signed in as ${maskEmail(creds.email)} (${creds.brand.label})")
    finishSignIn()
    loadGarageInternal()
}

/** Shows the login form over a loaded garage, to sign into another brand without losing the first. */
fun AppViewModel.beginAddAccount() = _state.update { it.copy(addingAccount = true) }

fun AppViewModel.cancelAddAccount() = _state.update { s ->
    // Arrived by backing out of the biometric prompt: "Cancel" must re-lock, not return to the loaded garage.
    if (s.lockedToLogin) { _locked.value = true; s.copy(addingAccount = false, lockedToLogin = false) }
    else s.copy(addingAccount = false)
}

/**
 * After any sign-in: record the accounts and leave the form. If reached by backing out of the lock screen, return to
 * LOCKED: signing into any account must not be a way past the owner's biometric or PIN.
 */
internal fun AppViewModel.finishSignIn() {
    val accounts = credentialStore.loadAll()
    _accounts.value = accounts
    _locked.value = _locked.value || _state.value.lockedToLogin
    _state.update { it.copy(addingAccount = false, lockedToLogin = false) }
}

/** The one-time code as typed, or null (after saying so) when it is blank. */
private fun AppViewModel.codeOrComplain(code: String): String? = code.trim().ifBlank {
    showError("Enter the code you received.")
    null
}
