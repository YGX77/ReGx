package com.regx.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.regx.source.youtube.InnerTube
import com.regx.ui.LocalScreenEnv
import com.regx.ui.components.TopBar
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxType

private const val SIGN_IN_URL =
    "https://accounts.google.com/ServiceLogin?ltmpl=music&service=youtube&passive=true&continue=https%3A%2F%2Fmusic.youtube.com%2F"

/**
 * Google's own sign-in page in a WebView. You type your details into Google's page; ReGx never sees
 * them. Once Google sends you to music.youtube.com, ReGx keeps that site's cookies (encrypted, see
 * CookieVault) and clears the WebView's copy.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SignInScreen() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    var loading by remember { mutableStateOf(true) }
    var done by remember { mutableStateOf(false) }

    // Start from a clean session so an old half-finished sign-in can't get in the way.
    DisposableEffect(Unit) {
        CookieManager.getInstance().removeAllCookies(null)
        onDispose { CookieManager.getInstance().apply { removeAllCookies(null); flush() } }
    }

    Column(Modifier.fillMaxSize().background(c.bg).padding(top = env.contentPadding.calculateTopPadding())) {
        TopBar("Sign in to YouTube Music", onBack = { env.nav.back() })
        Text(
            "Sign in on Google's page below. Your password goes only to Google; ReGx keeps the YouTube Music session on this phone, encrypted.",
            style = ReGxType.body14, color = c.textMuted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = c.accent, trackColor = c.surface)
        Box(Modifier.fillMaxSize()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        CookieManager.getInstance().setAcceptCookie(true)
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) { loading = true }
                            override fun onPageFinished(view: WebView, url: String?) {
                                loading = false
                                if (done || url == null || !url.startsWith(InnerTube.ORIGIN)) return
                                val cookies = CookieManager.getInstance().getCookie(InnerTube.ORIGIN)
                                if (InnerTube.sapisid(cookies) != null) {
                                    done = true
                                    env.container.account.signIn(cookies)
                                    env.toast("Signed in. Syncing your library…")
                                    env.nav.back()
                                }
                            }
                            // Keep Google and YouTube pages in here; anything else opens nowhere.
                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                val host = request.url.host.orEmpty()
                                return !(host.endsWith("google.com") || host.endsWith("youtube.com") || host.endsWith("gstatic.com") || host.endsWith("google.co") || host.contains(".google."))
                            }
                        }
                        loadUrl(SIGN_IN_URL)
                    }
                },
                onRelease = { it.stopLoading(); it.destroy() },
            )
        }
    }
}
