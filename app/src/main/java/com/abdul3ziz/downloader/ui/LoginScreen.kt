package com.abdul3ziz.downloader.ui

import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.abdul3ziz.downloader.R

/**
 * Optional sign-in on the site's own page. The app never sees the password: it only reads the
 * resulting cookies when the user taps "Done", and stores them privately for that site.
 */
@Composable
fun LoginScreen(req: LoginRequest, vm: MainVM) {
    val cs = MaterialTheme.colorScheme
    var web by remember { mutableStateOf<WebView?>(null) }
    var crashed by remember { mutableStateOf(false) }
    var started by remember { mutableStateOf(false) }
    var stalled by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableStateOf(0) }
    val platform = remember(req.domain) { com.abdul3ziz.downloader.engine.Platforms.byDomain(req.domain) }
    val pname = platform?.name(java.util.Locale.getDefault().language == "ar") ?: req.domain
    var progress by remember { mutableStateOf(0) }

    BackHandler {
        val w = web
        if (w != null && w.canGoBack()) w.goBack() else vm.cancelLogin()
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(cs.surfaceContainer).clickable { vm.cancelLogin() },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.Close, null) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.login_page_title, req.domain),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
                )
                Text(stringResource(R.string.login_hint), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            GradientButton(
                stringResource(R.string.done), null,
                onClick = { web?.let { vm.finishLogin(collectCookies(it, req)) } },
                modifier = Modifier.width(84.dp), height = 44.dp
            )
        }
        if (!started) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SoftCard(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AppLogo(Modifier.size(72.dp))
                        Text(
                            stringResource(R.string.login_intro_title, pname),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Text(
                            stringResource(R.string.login_intro_body, pname),
                            style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        GradientButton(
                            stringResource(R.string.login_continue, pname), null,
                            onClick = { started = true }, modifier = Modifier.fillMaxWidth()
                        )
                        OutlineButton(stringResource(R.string.not_now), null, { vm.cancelLogin() }, Modifier.fillMaxWidth())
                    }
                }
            }
            return@Column
        }
        if (progress in 1..99) androidx.compose.material3.LinearProgressIndicator(
            progress = { progress / 100f }, modifier = Modifier.fillMaxWidth()
        )
        if (crashed) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(stringResource(R.string.login_crashed), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                GradientButton(stringResource(R.string.retry), null, onClick = { crashed = false })
            }
            return@Column
        }
        androidx.compose.runtime.LaunchedEffect(started, reloadKey) {
            stalled = false
            kotlinx.coroutines.delay(20_000)
            web?.evaluateJavascript("(document.body?document.body.innerText.length:0)+''") { v ->
                if ((v?.trim('"')?.toIntOrNull() ?: 0) < 60) stalled = true
            }
        }
        if (stalled) {
            val wv = remember { runCatching { android.webkit.WebView.getCurrentWebViewPackage()?.versionName }.getOrNull() ?: "?" }
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.login_stalled, wv), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlineButton(stringResource(R.string.reload), null, {
                        stalled = false; reloadKey++; web?.loadUrl(req.startUrl)
                    }, Modifier.weight(1f))
                    OutlineButton(stringResource(R.string.login_skip), null, { vm.cancelLogin() }, Modifier.weight(1f))
                }
            }
        }
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { c ->
                WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    @Suppress("DEPRECATION")
                    settings.databaseEnabled = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.javaScriptCanOpenWindowsAutomatically = true
                    settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    settings.userAgentString = LoginUa.forDomain(settings.userAgentString, req.domain)
                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    webChromeClient = object : android.webkit.WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) { progress = newProgress }
                    }
                    webViewClient = object : WebViewClient() {
                        // If the renderer dies (memory/crash) Android would kill the whole app unless we handle it.
                        override fun onRenderProcessGone(view: WebView?, detail: android.webkit.RenderProcessGoneDetail?): Boolean {
                            web = null
                            crashed = true
                            return true
                        }
                    }
                    loadUrl(req.startUrl)
                    web = this
                }
            },
            onRelease = { runCatching { it.destroy() } }
        )
    }
}

private fun collectCookies(w: WebView, req: LoginRequest): String {
    val cm = CookieManager.getInstance()
    cm.flush()
    val urls = listOfNotNull(w.url, "https://www.${req.domain}", "https://${req.domain}", req.startUrl)
    val map = linkedMapOf<String, String>()
    urls.forEach { u ->
        cm.getCookie(u)?.split(";")?.forEach { part ->
            val t = part.trim(); val i = t.indexOf('=')
            if (i > 0) map[t.substring(0, i)] = t.substring(i + 1)
        }
    }
    return map.entries.joinToString("; ") { "${it.key}=${it.value}" }
}

/** User-agent used for the sign-in page. */
object LoginUa {
    /**
     * Some sites hide their login form when they see the "; wv" WebView marker. For those sites we
     * present the same browser engine as a normal mobile browser. Google/YouTube are left untouched:
     * they deliberately block sign-in inside embedded views and we do not try to get around that.
     */
    fun forDomain(ua: String, domain: String): String =
        if (domain in setOf("tiktok.com", "instagram.com", "facebook.com", "x.com")) strip(ua) else ua

    fun strip(ua: String) = ua.replace("; wv)", ")").replace(Regex("Version/\\d+\\.\\d+ "), "")
}
