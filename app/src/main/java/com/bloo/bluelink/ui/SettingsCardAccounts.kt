package com.bloo.bluelink.ui

import com.bloo.bluelink.data.UiState

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton
import com.bloo.uicommon.DsButtonTone
import com.bloo.uicommon.DsActionList

import com.bloo.uicommon.IconLeadRow

import com.bloo.uicommon.outlinedPanel

import com.bloo.uicommon.PinField

import com.bloo.bluelink.design.DsCard

import com.bloo.uicommon.UiAction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.Credentials
import com.bloo.uicommon.rememberConfirmArm
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.ButtonEmphasis
import com.bloo.uicommon.SecretRow

/**
 * The "Accounts" card: one panel per signed-in account (each brand has its own sign-in, and Hyundai
 * and Genesis can both be signed in), then the way to add another.
 */
@Composable
internal fun AccountsCardContent(state: UiState, vm: AppViewModel) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val status = when (accounts.size) {
        0 -> strings.noAccountsStatus
        1 -> strings.oneAccountStatus
        else -> strings.accountsCountTpl.replace("%1\$s", accounts.size.toString())
    }
    DsCard(strings.accountsTitle, Icons.Filled.Person, vm, status = status) {
        Column(verticalArrangement = Arrangement.spacedBy(GapGroup)) {
            if (accounts.isEmpty()) DsText(strings.notSignedIn, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // "Add another account" rides in the LAST account's button row, next to its Sign out.
            accounts.forEachIndexed { i, creds -> AccountPanel(creds, vm, addAnother = i == accounts.lastIndex) }
            if (accounts.isEmpty()) {
                DsButton(strings.signInButton, onClick = { vm.beginAddAccount() }, icon = Icons.Filled.PersonAdd, tone = DsButtonTone.Confirm)
            }
            if (accounts.any { it.brand.requiresPin }) DsText(strings.wrongPinCaption, role = DsTextRole.Caption)
            // The promise about where the password lives, said here too, so it is found where the accounts are.
            CredentialsPrivacyNote(brandLabel = null)
        }
    }
}

/** One signed-in account: who it is, its password and service PIN, and signing it out. */
@Composable
private fun AccountPanel(creds: Credentials, vm: AppViewModel, addAnother: Boolean) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val signOut = rememberConfirmArm()
    Column(Modifier.fillMaxWidth().outlinedPanel(com.bloo.uicommon.BlooSize.MicroGap14), verticalArrangement = Arrangement.spacedBy(GapRow)) {
        IconLeadRow(
            Icons.Filled.Person,
            tint = MaterialTheme.colorScheme.primary,
            title = creds.brand.label,
            subtitle = creds.email,
        )
        SecretRow(strings.passwordLabel, creds.password, strings.hideThingTpl.format(strings.passwordLabel), strings.showThingTpl.format(strings.passwordLabel))
        // Kia US has no service PIN; its commands are session-keyed.
        var pin by remember(creds.brand, creds.pin) { mutableStateOf(creds.pin) }
        if (creds.brand.requiresPin) {
            PinField(pin, { pin = it }, label = strings.servicePin, digitsOnly = false)
        }
        DsActionList(actions = buildList {
            if (creds.brand.requiresPin && pin.isNotBlank() && pin != creds.pin) add(UiAction(strings.updatePinAction, emphasis = ButtonEmphasis.Confirm, onClick = { vm.updatePin(creds.brand, pin) }))
            add(UiAction(if (signOut.armed) strings.tapAgainConfirm else strings.signOutAction, emphasis = ButtonEmphasis.Deny, onClick = { if (signOut.armed) vm.logout(creds.brand) else signOut.arm() }))
            if (addAnother) add(UiAction(strings.addAnotherAccount, icon = Icons.Filled.PersonAdd, onClick = { vm.beginAddAccount() }))
        })
    }
}
