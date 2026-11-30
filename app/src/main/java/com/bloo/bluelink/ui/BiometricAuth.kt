package com.bloo.bluelink.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/** Walks the Context wrapper chain to find the hosting FragmentActivity. */
fun Context.findFragmentActivity(): FragmentActivity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is FragmentActivity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/** The activity whose biometric prompt is on screen, if any. See [showBiometricPrompt]. */
private var inFlight: java.lang.ref.WeakReference<FragmentActivity>? = null

fun showBiometricPrompt(
    activity: FragmentActivity,
    title: String,
    subtitle: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
    /**
     * Only what the vault's key accepts: a STRONG biometric or the device credential. A weak biometric (most face unlocks)
     * passes the prompt but does not unseal the vault.
     */
    strong: Boolean = false,
) {
    // One prompt at a time, so the lock never stacks two; the guard clears on success, failure, cancel or a gone activity.
    val showing = inFlight?.get()
    if (showing != null && !showing.isDestroyed && !showing.isFinishing) {
        onError("A prompt is already open")
        return
    }
    inFlight = java.lang.ref.WeakReference(activity)
    val done = { inFlight = null }
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt = BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                DebugProbe.mark("prompt: passed")
                done()
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                DebugProbe.mark("prompt: ended without passing ($errorCode)")
                done()
                onError(errString.toString())
            }
        },
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)
        // No negative button: DEVICE_CREDENTIAL does not allow one (the prompt offers the device lock itself).
        .setAllowedAuthenticators(
            (if (strong) BiometricManager.Authenticators.BIOMETRIC_STRONG else BiometricManager.Authenticators.BIOMETRIC_WEAK) or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL,
        )
        .build()
    DebugProbe.mark("prompt: shown (title=\"$title\" strong=$strong)")
    prompt.authenticate(info)
}

/** [showBiometricPrompt] as a suspending call: true once the person passes it, false if they cancel or it fails. */
suspend fun awaitBiometricPrompt(activity: FragmentActivity, title: String, subtitle: String, strong: Boolean = false): Boolean =
    kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        showBiometricPrompt(
            activity = activity,
            title = title,
            subtitle = subtitle,
            onSuccess = { if (cont.isActive) cont.resumeWith(Result.success(true)) },
            onError = { if (cont.isActive) cont.resumeWith(Result.success(false)) },
            strong = strong,
        )
    }
