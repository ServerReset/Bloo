package com.bloo.bluelink.ui

import androidx.core.net.toUri
import com.bloo.uicommon.FullScreenDialog
import com.bloo.uicommon.DsNote


import com.bloo.uicommon.SheetLoading

import com.bloo.bluelink.data.brand
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.bloo.bluelink.data.StoreAccess
import com.bloo.bluelink.data.links
import com.bloo.bluelink.data.Vehicle
import com.bloo.bluelink.suspendRunCatching
import com.bloo.uicommon.GapSection

/** Cookie the store reads its token from (the official app's name for it). */
private const val STORE_COOKIE = "t"

/** Added to the WebView's user agent: the store page looks for it, as it does in the official app. */
private const val STORE_UA_SUFFIX = "_CCS_APP_AOS"

/**
 * The Bluelink Store (features on demand), opened as the official app does: a per-car token set as a cookie, then the
 * store page in a full-screen WebView.
 */
@Composable
internal fun CarStoreDialog(vm: AppViewModel, v: Vehicle, onDismiss: () -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    var access by remember(v.vin) { mutableStateOf<StoreAccess?>(null) }
    var error by remember(v.vin) { mutableStateOf<String?>(null) }
    LaunchedEffect(v.vin) {
        suspendRunCatching { vm.canadaRepo(v.brand).storeAccess(v) }
            .onSuccess { access = it }
            .onFailure { error = it.message ?: strings.carStoreOpenError }
    }
    FullScreenDialog(title = strings.carStore, onDismiss = onDismiss, closeLabel = strings.close, edgeToEdge = true) {
        DsNote(strings.carStoreNote, modifier = Modifier.padding(horizontal = GapSection))
        val token = access
        val failure = error
        when {
            failure != null -> DsNote(failure, isError = true, modifier = Modifier.padding(horizontal = GapSection))
            token == null -> SheetLoading()
            else -> CarStoreWeb(
                url = token.rerouteUrl ?: v.brand.links.storeUrl,
                access = token,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

// The car-store pages (sign-in, checkout) do not work without JavaScript; this WebView loads
// only the store URL it is handed, and mixed content is refused below.
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun CarStoreWeb(url: String, access: StoreAccess, modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                settings.userAgentString = settings.userAgentString + STORE_UA_SUFFIX
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val u = request.url
                        if (u.scheme == "https" || u.scheme == "http") return false
                        // tel:, mailto: and the like go to whatever handles them.
                        try {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: ActivityNotFoundException) {
                        }
                        return true
                    }
                }
            }
        },
        update = { view ->
            if (view.tag != url) {
                view.tag = url
                val cookies = CookieManager.getInstance()
                cookies.setAcceptCookie(true)
                cookies.setAcceptThirdPartyCookies(view, true)
                setStoreCookie(cookies, url, access)
                cookies.flush()
                view.loadUrl(url)
            }
        },
        onRelease = { it.destroy() },
    )
}

/** The cookie the official app sets: t=<token>;Max-Age=<expiresIn>;Domain=<host>; Path=/ on scheme://host. */
private fun setStoreCookie(cookies: CookieManager, url: String, access: StoreAccess) {
    val u = runCatching { url.toUri() }.getOrNull() ?: return
    val host = u.host ?: return
    val age = access.expiresIn?.let { ";Max-Age=$it" }.orEmpty()
    cookies.setCookie("${u.scheme ?: "https"}://$host", "$STORE_COOKIE=${access.token}$age;Domain=$host; Path=/")
}

