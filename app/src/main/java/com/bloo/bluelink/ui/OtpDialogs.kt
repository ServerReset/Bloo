package com.bloo.bluelink.ui

import com.bloo.bluelink.data.KiaOtpUi
import com.bloo.bluelink.data.CanadaOtpUi

import com.bloo.uicommon.DsText


import com.bloo.uicommon.LabeledField

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Lock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.GlassAlertDialog

// --- One-time-code dialogs for the region-specific sign-in challenges ---

/**
 * Kia sign-in verification: pick where the one-time code goes (email/text), then enter it. Shown
 * over the login form while a Kia OTP challenge is open.
 */
@Composable
internal fun KiaOtpDialog(otp: KiaOtpUi, loading: Boolean, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    var code by remember(otp.sentTo) { mutableStateOf("") }
    // Shared GlassAlertDialog shell with stacked full-width buttons.
    GlassAlertDialog(
        onDismissRequest = { if (!loading) vm.kiaCancelOtp() },
        icon = AppIcons.Lock,
        title = if (otp.sentTo == null) strings.verifyItsYou else strings.enterYourCode,
        text = {
            if (otp.sentTo == null) {
                DsText(strings.kiaOtpWhere)
                if (otp.challenge.hasEmail) {
                    MorphTextButton(
                        text = strings.emailOption + (otp.challenge.email?.let { " · $it" } ?: ""),
                        onClick = { vm.kiaSendOtp("EMAIL") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !loading,
                    )
                }
                if (otp.challenge.hasSms) {
                    MorphTextButton(
                        text = strings.textMessageOption + (otp.challenge.sms?.let { " · $it" } ?: ""),
                        onClick = { vm.kiaSendOtp("SMS") },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !loading,
                    )
                }
            } else {
                DsText(
                    if (otp.sentTo == "SMS") strings.otpTexted
                    else strings.otpEmailed,
                )
                OtpCodeField(code) { code = it }
            }
        },
        buttons = {
            // Verify shown only once a code's been sent; Cancel always. Stacked full-width (primary
            // on top) per the shell's convention.
            OtpButtons(loading, code, showVerify = otp.sentTo != null, onVerify = { vm.kiaVerifyOtp(code) }, onCancel = vm::kiaCancelOtp)
        },
    )
}

/**
 * Canada sign-in verification: unlike [KiaOtpDialog] there is no destination to pick, since the
 * code is already sent (see AppViewModel.loginCanada), so it goes straight to code entry.
 */
@Composable
internal fun CanadaOtpDialog(otp: CanadaOtpUi, loading: Boolean, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    var code by remember(otp.challenge) { mutableStateOf("") }
    GlassAlertDialog(
        onDismissRequest = { if (!loading) vm.canadaCancelOtp() },
        icon = AppIcons.Lock,
        title = strings.enterYourCode,
        text = {
            DsText(
                otp.challenge.email?.let { strings.otpCanadaEmailedToTpl.replace("%1\$s", it) }
                    ?: strings.otpCanadaEmailed,
            )
            OtpCodeField(code) { code = it }
        },
        buttons = {
            OtpButtons(loading, code, showVerify = true, onVerify = { vm.canadaVerifyOtp(code) }, onCancel = vm::canadaCancelOtp)
        },
    )
}

/**
 * The one-time-code field shared by [KiaOtpDialog] and [CanadaOtpDialog]; callers hoist `code`
 * since Verify reads it.
 */
@Composable
internal fun OtpCodeField(code: String, onCodeChange: (String) -> Unit) {
    LabeledField(code, onCodeChange, com.bloo.bluelink.ui.strings.LocalBlooStrings.current.codeLabel, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
}

/** The one-time-code dialog's buttons, stacked full-width with the primary on top: Verify (once a code was sent) and Cancel. */
@Composable
private fun OtpButtons(loading: Boolean, code: String, showVerify: Boolean, onVerify: () -> Unit, onCancel: () -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    if (showVerify) {
        MorphTextButton(
            text = strings.verifyButton, onClick = onVerify, modifier = Modifier.fillMaxWidth(),
            enabled = !loading && code.isNotBlank(), pending = loading, emphasis = ButtonEmphasis.Confirm,
        )
    }
    MorphTextButton(strings.cancel, onCancel, enabled = !loading, modifier = Modifier.fillMaxWidth())
}
