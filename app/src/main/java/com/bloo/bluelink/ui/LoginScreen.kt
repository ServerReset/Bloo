package com.bloo.bluelink.ui

import com.bloo.uicommon.blooScrollbar
import com.bloo.uicommon.safeBottomInsets
import com.bloo.uicommon.safeTopInsets
import com.bloo.uicommon.BlooLogo

import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.DsSegmented

import com.bloo.uicommon.DsText
import com.bloo.uicommon.DsTextRole
import com.bloo.uicommon.DsButton
import com.bloo.uicommon.DsButtonTone
import com.bloo.uicommon.DsActionList

import com.bloo.uicommon.GlassSurface

import com.bloo.uicommon.DsWordmark

import com.bloo.uicommon.BlooTextField
import com.bloo.uicommon.PinField
import com.bloo.uicommon.RevealToggle



import com.bloo.uicommon.ExpandVisibility

import com.bloo.uicommon.copyText

import com.bloo.uicommon.UiAction
import com.bloo.uicommon.GapHero
import com.bloo.uicommon.GapHairline
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.filled.Fingerprint
import com.bloo.uicommon.segmentsOf
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetPasswordOption
import androidx.credentials.PasswordCredential
import androidx.credentials.exceptions.NoCredentialException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bloo.bluelink.data.Brand
import com.bloo.bluelink.data.brand
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.max
import kotlinx.coroutines.flow.first
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.MotionLong
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapSection
import com.bloo.uicommon.SegmentOption
import com.bloo.bluelink.ui.strings.LanguagePicker
import com.bloo.bluelink.perf.TrackRecompositions
import com.bloo.bluelink.data.LogReport
import kotlinx.coroutines.CancellationException
import androidx.compose.foundation.layout.fillMaxHeight
import com.bloo.uicommon.ExpressiveShapes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

private const val SignInAutofillDelayMs = 800L

/**
 * Sign-in form for every brand (US, Canada, Europe) on one screen. Field state is local until
 * [onLogin] fires, so switching brands keeps typed values. Only email and password are autofill fields.
 */
@Composable
internal fun LoginScreen(
    loading: Boolean,
    onLogin: (String, String, String, Brand) -> Unit,
    onCancel: (() -> Unit)? = null,
    /**
     * Offers the update flow on the logged-out screen too, since the normal surface lives in
     * Settings behind sign-in.
     */
    onCheckForUpdates: () -> Unit = {},
    /** Unlocks Bloo with the fingerprint sensor; null when the device has no biometrics. */
    onFingerprint: (() -> Unit)? = null,
    updateChecking: Boolean = false,
    /**
     * Set once a check finds a newer build; the button then reads "Update available" and opens the
     * release page.
     */
    updateAvailableUrl: String? = null,
    /** Shows a short toast line (the same one the Settings copy actions use). */
    onInfo: (String) -> Unit = {},
    /** The stored language preference, for the picker on this screen: a signed-out person has
     * no Settings to change it in, and the welcome step's picker is behind sign-in. */
    languagePreference: String = "system",
    onLanguageChange: (String) -> Unit = {},
    /** The app-wide haze state the toasts and the status strip sample: the form below is its source. */
    hazeState: HazeState,
) {
    TrackRecompositions("LoginScreen")
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var showPin by remember { mutableStateOf(false) }
    // Region picks which brands the picker offers (Canadian ones use a different backend,
    // CanadaApi); switching resets `brand`.
    var region by remember { mutableStateOf("US") }
    var brand by remember { mutableStateOf(Brand.HYUNDAI) }
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current
    // The height the sign-in form takes, measured as it lays out; the single-column logo takes what the form leaves.
    var formHeight by remember { mutableStateOf(com.bloo.uicommon.BlooSize.Zero) }
    // LocalWindowInfo, not LocalConfiguration: containerSize is the app's window, correct in
    // multi-window.
    val shortScreen = with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.height.toDp() < com.bloo.uicommon.BlooSize.ShortScreenMaxHeight
    }
    // A tablet, a foldable open, a desktop window, a phone on its side: two columns instead of one tall one (from 600 dp, the
    // medium width class).
    val wide = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() >= com.bloo.uicommon.BlooSize.WideLayoutMinWidth }
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val focus = LocalFocusManager.current

    // --- Password managers -----------------------------------------------------------------------------------------------
    // Only email and password carry an autofill type, so a manager fills and saves exactly those two. Sign in marks the form
    // submitted: coming back from the attempt cancels the save (wrong password); leaving while submitted commits it.
    val autofill = remember(context) { context.getSystemService(android.view.autofill.AutofillManager::class.java) }
    var submitted by remember { mutableStateOf(false) }
    var attempted by remember { mutableStateOf(false) }
    LaunchedEffect(loading) {
        if (loading) {
            attempted = true
        } else if (attempted && submitted) {
            attempted = false
            submitted = false
            runCatching { autofill?.cancel() }
        }
    }
    DisposableEffect(Unit) {
        onDispose { if (submitted) runCatching { autofill?.commit() } }
    }
    val submit = {
        if (!loading) {
            focus.clearFocus()
            submitted = true
            onLogin(email, password, pin, brand)
        }
    }

    // The saved login via Credential Manager: one sheet, one tap fills both fields. Asked once on open (the screen only shows
    // when signed out) and again by the button; a cancelled sheet or nothing saved is not an error.
    val scope = rememberCoroutineScope()
    var savedNote by remember { mutableStateOf<String?>(null) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    suspend fun fillFromManager(quiet: Boolean) {
        val credential = try {
            CredentialManager.create(context)
                .getCredential(context.findActivity(), GetCredentialRequest(listOf(GetPasswordOption())))
                .credential
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            if (!quiet) savedNote = strings.noSavedSignIn
            return
        } catch (e: Exception) {
            return
        }
        if (credential is PasswordCredential) {
            email = credential.id
            password = credential.password
            savedNote = null
        }
    }
    LaunchedEffect(Unit) {
        if (!askedOnce) {
            askedOnce = true
            delay(SignInAutofillDelayMs)
            fillFromManager(quiet = true)
        }
    }

    // Brand-specific copy
    val emailLabel = when (brand) {
        Brand.HYUNDAI, Brand.HYUNDAI_CA, Brand.HYUNDAI_EU -> strings.bluelinkEmail
        Brand.GENESIS, Brand.GENESIS_CA, Brand.GENESIS_EU -> strings.genesisEmail
        Brand.KIA, Brand.KIA_CA, Brand.KIA_EU -> strings.kiaConnectEmail
    }

    // One screen, no scrolling: the sign-in form fits on a normal phone. Only a very short window scrolls, so nothing is cut off.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    if (onCancel != null) BackHandler { onCancel() }

    Box(Modifier.fillMaxSize().hazeSource(hazeState)) {
        AnimatedVisibility(
            visible = shown,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(tween(MotionLong)) + slideInVertically(tween(MotionLong)) { it / 8 },
        ) {
            // The room left after the bars and the keyboard: the single-column logo sizes itself to what the form leaves.
            BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
            // Read once here: the logo size below sits in a nested layout where the box's own maxHeight is not in implicit scope.
            val availableHeight = maxHeight
            // The bars' insets: content pads by these INSIDE its scroll, so at rest it clears the
            // bars but scrolling carries it behind them (frosted by the app-wide status strip on
            // top, dissolved by the bottom veil below).
            val topInset = safeTopInsets.asPaddingValues().calculateTopPadding()
            val bottomInset = safeBottomInsets.asPaddingValues().calculateBottomPadding()
            val visibleHeight = maxHeight - topInset - bottomInset - GapHairline - GapGroup
            // Scrolls on a short window, or when even the smallest logo would not leave the form its full height.
            val cramped = !wide && formHeight + GapGroup * 3 + com.bloo.uicommon.BlooSize.LoginLogoMin * 1.5f > visibleHeight
            val formScroll = androidx.compose.foundation.rememberScrollState()
            Column(
                Modifier
                    .fillMaxSize()
                    .then(if (shortScreen || cramped) Modifier.blooScrollbar(formScroll).verticalScroll(formScroll) else Modifier)
                    .padding(start = GapSection, end = GapSection, top = topInset + if (wide) GapGroup else GapHairline, bottom = bottomInset + GapGroup),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = if (!shortScreen && !cramped) Arrangement.Center else Arrangement.spacedBy(GapGroup),
            ) {
                val cardPad = if (wide) GapGroup else GapRow
                val regionCard: @Composable () -> Unit = {
                    // Where the account lives, and which brand: two rows of segments.
                    GlassSurface(shape = ExpressiveShapes.extraLarge, hazeState = hazeState, modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopStart) {
                        Column(Modifier.fillMaxWidth().padding(cardPad), verticalArrangement = Arrangement.spacedBy(GapRow)) {
                            DsSegmented(
                                options = segmentsOf("US" to strings.regionUS, "CA" to strings.regionCA, "EU" to strings.regionEU),
                                selectedKey = region,
                                onSelect = { key ->
                                    region = key
                                    brand = Brand.brandsForRegion(key).first()
                                },
                            )
                            DsSegmented(
                                options = Brand.brandsForRegion(region).map { b -> SegmentOption(b.name, Brand.shortLabel(b), null) },
                                selectedKey = brand.name,
                                onSelect = { key -> brand = Brand.valueOf(key) },
                            )
                            LanguagePicker(preference = languagePreference, onSelect = onLanguageChange, showLayoutDirection = false, collapsible = true)
                        }
                    }
                }
                val loginCard: @Composable () -> Unit = {
                    // Your login: the fields, the PIN when the brand wants one, the button, and the saved-login shortcut.
                    GlassSurface(shape = ExpressiveShapes.extraLarge, hazeState = hazeState, modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopStart) {
                        Column(Modifier.fillMaxWidth().padding(cardPad), verticalArrangement = Arrangement.spacedBy(GapRow)) {
                            onFingerprint?.let { unlock ->
                                DsButton(
                                    label = strings.unlockFingerprint,
                                    onClick = unlock,
                                    modifier = Modifier.fillMaxWidth(),
                                    icon = Icons.Filled.Fingerprint,
                                )
                            }
                            AnimatedVisibility(visible = savedNote != null) {
                                DsCaption(savedNote.orEmpty())
                            }

                            BlooTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { DsText(emailLabel) },
                                singleLine = true,
                                leadingIcon = if (com.bloo.uicommon.roomForTextIsNarrow()) null else { { com.bloo.uicommon.BlooIcon(Icons.Filled.MailOutline, size = com.bloo.uicommon.IconSize.Row) } },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                                keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                                modifier = Modifier.fillMaxWidth().semantics {
                                    contentType = ContentType.Username + ContentType.EmailAddress
                                },
                            )
                            BlooTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { DsText(strings.passwordLabel) },
                                singleLine = true,
                                leadingIcon = if (com.bloo.uicommon.roomForTextIsNarrow()) null else { { com.bloo.uicommon.BlooIcon(AppIcons.Lock, size = com.bloo.uicommon.IconSize.Row) } },
                                trailingIcon = { RevealToggle(showPassword, strings.hideThingTpl.format(strings.passwordLabel), strings.showThingTpl.format(strings.passwordLabel)) { showPassword = !showPassword } },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                // Next to the PIN when the brand has one, else Go signs in from the keyboard.
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = if (brand.requiresPin) ImeAction.Next else ImeAction.Go,
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focus.moveFocus(FocusDirection.Down) },
                                    onGo = { submit() },
                                ),
                                modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Password },
                            )

                            ExpandVisibility(brand.requiresPin, from = Alignment.Bottom) {
                                Column(verticalArrangement = Arrangement.spacedBy(GapRow)) {
                                    PinField(
                                        value = pin,
                                        onValueChange = { pin = it },
                                        label = if (brand.pinRequiredToSignIn) strings.servicePin else strings.servicePinOptional,
                                        digitsOnly = false,
                                        revealed = showPin,
                                        // An icon like the email and password above, so the three fields' text lines up.
                                        leadingIcon = { com.bloo.uicommon.BlooIcon(Icons.Filled.VpnKey, size = com.bloo.uicommon.IconSize.Row) },
                                        trailingIcon = { RevealToggle(showPin, strings.hideThingTpl.format(strings.servicePin), strings.showThingTpl.format(strings.servicePin)) { showPin = !showPin } },
                                        onDone = { submit() },
                                    )
                                    if (!brand.pinRequiredToSignIn) {
                                        DsCaption(strings.servicePinCaption)
                                    }
                                }
                            }

                            DsButton(
                                label = strings.signInToTpl.replace("%1\$s", brand.label),
                                onClick = { submit() },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !loading,
                                pending = loading,
                                tone = DsButtonTone.Confirm,
                            )
                        }
                    }
                }
                val privacyCard: @Composable () -> Unit = {
                    // The privacy promise, in full, on the screen where the credentials are typed.
                    GlassSurface(shape = ExpressiveShapes.extraLarge, hazeState = hazeState, modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopStart) {
                        CredentialsPrivacyNote(brand.label, modifier = Modifier.padding(cardPad))
                    }
                }
                val quietActions: @Composable () -> Unit = {
                    // The quiet things last, on one row.
                    DsActionList(actions = buildList {
                        add(UiAction(strings.forgotPassword) { openUrl(context, brand.forgotPasswordUrl) })
                        add(UiAction(strings.savedSignIn, Icons.Filled.VpnKey) { scope.launch { fillFromManager(quiet = false) } })
                        // Private details stay out (keepPrivate = false): this copy is for someone who cannot sign in to send a log.
                        add(UiAction(strings.copyLogs, quiet = true) {
                            scope.launch {
                                val whole = clipboard.copyText(strings.blooReport, LogReport.build(context, keepPrivate = false), leftOutTemplate = strings.clipLeftOutTpl)
                                onInfo(if (whole) strings.logsCopied else strings.logsCopiedShort)
                            }
                        })
                        if (onCancel != null) add(UiAction(strings.cancel, onClick = onCancel))
                        add(
                            UiAction(
                                label = when {
                                    updateChecking -> strings.checking
                                    updateAvailableUrl != null -> strings.updateAvailable
                                    else -> strings.checkForUpdates
                                },
                                icon = if (updateAvailableUrl != null) Icons.AutoMirrored.Filled.OpenInNew else Icons.Filled.SystemUpdate,
                                enabled = !updateChecking,
                                pending = updateChecking,
                                quiet = true,
                            ) {
                                val url = updateAvailableUrl
                                if (url != null) openUrl(context, url) else onCheckForUpdates()
                            },
                        )
                    })
                }
                if (wide) {
                    // A large display: the app on the left, the sign-in on the right, side by side and centred.
                    Row(
                        Modifier.fillMaxWidth().widthIn(max = com.bloo.uicommon.BlooSize.LoginWideRowMaxWidth).height(availableHeight),
                        horizontalArrangement = Arrangement.spacedBy(GapHero),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Both columns scroll when a large font scale (or a short foldable) makes them taller than the
                        // screen: centred by the Box when they fit, top-aligned and scrollable when they do not.
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            val brandScroll = androidx.compose.foundation.rememberScrollState()
                            Column(
                                Modifier.blooScrollbar(brandScroll).verticalScroll(brandScroll).padding(top = topInset + GapGroup, bottom = bottomInset + GapGroup),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(GapSection),
                            ) {
                                LoginHero(modifier = Modifier.fillMaxWidth(), large = true, logoSize = if (shortScreen) com.bloo.uicommon.BlooSize.HeroLogoMedium else com.bloo.uicommon.BlooSize.HeroLogoLarge)
                                DsText(
                                    strings.loginHeroSubtitle,
                                    role = DsTextRole.Intro,
                                    color = scheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier.widthIn(max = com.bloo.uicommon.BlooSize.FormColumnMaxWidth),
                                )
                                Box(Modifier.widthIn(max = com.bloo.uicommon.BlooSize.LoginPrivacyMaxWidth)) { privacyCard() }
                            }
                        }
                        Box(
                            Modifier.width(com.bloo.uicommon.BlooSize.HairlineStroke).height(com.bloo.uicommon.BlooSize.SigninDividerHeight)
                                .background(scheme.outlineVariant.copy(alpha = com.bloo.uicommon.BlooAlpha.Panel)),
                        )
                        val wideScroll = androidx.compose.foundation.rememberScrollState()
                        Column(
                            Modifier.weight(1f).widthIn(max = com.bloo.uicommon.BlooSize.LoginWideFormMaxWidth).fillMaxHeight().blooScrollbar(wideScroll).verticalScroll(wideScroll).padding(top = topInset + GapGroup, bottom = bottomInset + GapGroup),
                            verticalArrangement = Arrangement.spacedBy(GapGroup),
                        ) {
                            regionCard()
                            loginCard()
                            quietActions()
                        }
                    }
                } else {
                    // The logo and name side by side. Logo layout is 1.5x its size (BlooLogo's halo), so the size is the room left
                    // after the form (and the gaps) divided by 1.5, clamped to [MinLogoSize, MaxLogoSize].
                    val logoSize = ((visibleHeight - GapGroup * 3 - formHeight) / 1.5f).coerceIn(com.bloo.uicommon.BlooSize.LoginLogoMin, com.bloo.uicommon.BlooSize.LoginLogoMax)
                    Column(
                        Modifier.fillMaxWidth().widthIn(max = com.bloo.uicommon.BlooSize.FormColumnMaxWidth),
                        verticalArrangement = Arrangement.spacedBy(GapRow),
                    ) {
                        // The app's logo and name: the only decoration on the screen.
                        LoginHero(
                            modifier = Modifier.fillMaxWidth().graphicsLayer { translationX = -logoSize.toPx() / 4f; translationY = -logoSize.toPx() / 4f },
                            logoSize = logoSize,
                            sideBySide = true,
                        )
                        Column(
                            Modifier.fillMaxWidth().onSizeChanged { formHeight = with(density) { it.height.toDp() } },
                            verticalArrangement = Arrangement.spacedBy(GapRow),
                        ) {
                            regionCard()
                            loginCard()
                            privacyCard()
                            quietActions()
                        }
                    }
                }
            }
            // Rows dissolve into the veil as they scroll behind the navigation bar, mirroring
            // the search panel's edge fades (SearchLayer); the top edge is the app-wide strip.
            val loginVeil = MaterialTheme.colorScheme.surface.copy(
                alpha = if (com.bloo.uicommon.canBlurBackdrops()) com.bloo.uicommon.BlooGlass.SearchScrimFrosted else com.bloo.uicommon.BlooGlass.SearchScrimSolid,
            )
            Box(
                Modifier.fillMaxWidth().height(com.bloo.uicommon.BlooSize.SearchFadeHeight)
                    .padding(top = maxHeight - com.bloo.uicommon.BlooSize.SearchFadeHeight)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, loginVeil))),
            )
            }
        }
        // The hero wordmark draws under the status bar (no top inset, deliberate); the app-wide
        // status strip (StatusBarScrim, Screens) frosts it like every other screen.
    }
}

/** The smallest the sign-in logo gets on a cramped screen; below it the form scrolls rather than shrinking further. */
/** The sign-in logo's largest size: deliberately smaller than the lock/welcome mark, so the
 * whole form (language row included) fits one phone screen without scrolling. */

/**
 * The hero: the app's own logo in its circle (see [BlooLogo]), springing in and breathing, over the app's name in the classic serif.
 * [large] for a large display's left column and the lock screen, where it is the whole of one side. [sideBySide] puts the name to the
 * right of the logo instead of under it.
 */
@Composable
internal fun LoginHero(
    modifier: Modifier = Modifier,
    large: Boolean = false,
    logoSize: Dp = if (large) com.bloo.uicommon.BlooSize.HeroLogoLarge else com.bloo.uicommon.BlooSize.HeroLogoMedium,
    sideBySide: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val name: @Composable () -> Unit = {
        DsWordmark(large = large, color = scheme.onSurface)
    }
    if (sideBySide) {
        Row(
            modifier,
            horizontalArrangement = Arrangement.spacedBy(GapRow, Alignment.Start),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BlooLogo(size = logoSize)
            name()
        }
    } else {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (large) GapSection else com.bloo.uicommon.BlooSize.Zero)) {
            BlooLogo(size = logoSize)
            name()
        }
    }
}

/** The Activity under a (possibly wrapped) context: the Credential Manager needs one to show its sheet. */
private fun android.content.Context.findActivity(): android.app.Activity {
    var c: android.content.Context = this
    while (c is android.content.ContextWrapper) {
        if (c is android.app.Activity) return c
        c = c.baseContext
    }
    return this as android.app.Activity
}
