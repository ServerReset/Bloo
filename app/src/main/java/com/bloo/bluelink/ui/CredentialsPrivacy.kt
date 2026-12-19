package com.bloo.bluelink.ui

import com.bloo.uicommon.DsActionList

import com.bloo.uicommon.DsCaption

import com.bloo.uicommon.BodySmallText

import androidx.compose.material.icons.filled.Close
import android.content.Context
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.LaunchedEffect
import com.bloo.bluelink.data.PrivacyCopy
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.bloo.uicommon.AppIcons
import com.bloo.uicommon.GapGroup
import com.bloo.uicommon.GapRow
import com.bloo.uicommon.MorphTextButton
import com.bloo.uicommon.PrimaryTextStyle
import com.bloo.uicommon.ButtonLabelStyle
import com.bloo.uicommon.RevealText
import androidx.compose.ui.text.style.TextOverflow
import com.bloo.uicommon.SecondaryTextStyle

/**
 * What happens to credentials, shared by the sign-in screen and Accounts card so the promise cannot drift. [brandLabel]
 * names who receives the password (null for "your manufacturer"). The policy opens in the app in one tap.
 */
@Composable
internal fun CredentialsPrivacyNote(brandLabel: String?, modifier: Modifier = Modifier) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    var reading by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GapRow)) {
        com.bloo.uicommon.TitleRow(
            strings.privacyTitle,
            color = scheme.onSurface,
            leading = { com.bloo.uicommon.BlooIcon(AppIcons.Lock, size = com.bloo.uicommon.IconSize.Button, tint = scheme.primary) },
        )
        DsCaption(strings.privacyCaptionTpl.replace("%1\$s", brandLabel ?: strings.yourManufacturer))
        com.bloo.uicommon.DsActionList(actions = 
            listOf(
                com.bloo.uicommon.UiAction(strings.readPrivacyPolicy, AppIcons.Lock) { reading = true },
                com.bloo.uicommon.UiAction(strings.openInBrowser, Icons.AutoMirrored.Filled.OpenInNew, quiet = true) { openPrivacyPage(context, styled = true) },
            ),
        )
    }
    if (reading) PrivacyPolicyViewer(onClose = { reading = false })
}

/**
 * The policy set for reading in the app: the site's own document with its page chrome dropped, in the app's colours, at a comfortable
 * size and line spacing, with margins and a readable width on a large screen. JavaScript stays off: the policy is a document.
 */
private fun themedPage(html: String, text: Color, muted: Color, link: Color, rule: Color): String {
    val style = "<style>" +
        "html,body{background:transparent!important;color:${text.hexCode()}!important;margin:0}" +
        "body{font:16px/1.6 -apple-system,Roboto,'Google Sans',sans-serif;padding:8px 20px 24px;max-width:720px;margin:0 auto}" +
        "h1{font-size:26px;line-height:1.25;margin:12px 0 8px}h2{font-size:19px;margin:28px 0 6px}h3{font-size:16px;margin:20px 0 4px}" +
        "p,li{color:${text.hexCode()}}small,.muted{color:${muted.hexCode()}}" +
        "a{color:${link.hexCode()}!important;text-decoration:none;font-weight:600}" +
        "hr{border:0;border-top:1px solid ${rule.hexCode()};margin:24px 0}" +
        "header,nav,footer{display:none!important}" +
        "</style>"
    return if ("</head>" in html) html.replace("</head>", "$style</head>") else style + html
}

/** Opens the policy in a browser, styled or plain HTML; falls back to plain HTML if the styled page cannot open. */
internal fun openPrivacyPage(context: Context, styled: Boolean) {
    val target = if (styled) PrivacyCopy.STYLED_URL else PrivacyCopy.PLAIN_URL
    if (!context.openExternalUrl(target)) context.openExternalUrl(PrivacyCopy.PLAIN_URL)
}

/**
 * The privacy policy, full screen: a title bar with Close, the document below it (the last copy pulled from the site, or the bundled
 * one, refreshed when online so it still reads offline), and the browser link as an ordinary action at the foot.
 */
@Composable
internal fun PrivacyPolicyViewer(onClose: () -> Unit) {
    val strings = com.bloo.bluelink.ui.strings.LocalBlooStrings.current
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var html by remember { mutableStateOf(PrivacyCopy.local(context)) }
    LaunchedEffect(Unit) { PrivacyCopy.pull(context.applicationContext)?.let { html = it } }
    val page = remember(html, scheme) { themedPage(html, scheme.onSurface, scheme.onSurfaceVariant, scheme.primary, scheme.outlineVariant) }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = scheme.surface) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                com.bloo.uicommon.TitleRow(
                    strings.privacyPolicyTitle,
                    modifier = Modifier.padding(horizontal = GapGroup, vertical = GapRow),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                ) {
                    com.bloo.uicommon.MorphIconButton(onClick = onClose, description = strings.close) {
                        com.bloo.uicommon.BlooIcon(Icons.Filled.Close, size = com.bloo.uicommon.IconSize.Feature)
                    }
                }
                AndroidView(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = false
                            webViewClient = WebViewClient()
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        }
                    },
                    // Reload only when the text changes, so a recomposition does not restart the page.
                    update = { view ->
                        if (view.tag != page) {
                            view.tag = page
                            view.loadDataWithBaseURL(null, page, "text/html", "utf-8", null)
                        }
                    },
                )
                com.bloo.uicommon.DsActionList(actions = 
                    listOf(com.bloo.uicommon.UiAction(strings.openInBrowser, Icons.AutoMirrored.Filled.OpenInNew) { openPrivacyPage(context, styled = true) }),
                    modifier = Modifier.padding(horizontal = GapGroup, vertical = GapRow),
                )
            }
        }
    }
}
