package com.xcluice.oreogem.ui

import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView

private const val UA =
    "Mozilla/5.0 (Linux; Android 10; Pixel 4) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

private fun parseCookies(raw: String?): Map<String, String> {
    val out = HashMap<String, String>()
    raw.orEmpty().split(";").forEach { part ->
        val i = part.indexOf('=')
        if (i > 0) out[part.substring(0, i).trim()] = part.substring(i + 1).trim()
    }
    return out
}

/** Google sign-in on Google's own page. The only WebView in the app; cookies are picked up automatically. */
@Composable
fun SignInScreen(onClose: () -> Unit, onCookies: (String, String, String) -> Unit) {
    val p = LocalP.current
    var web by remember { mutableStateOf<WebView?>(null) }
    var loading by remember { mutableStateOf(true) }
    var done by remember { mutableStateOf(false) }

    BackHandler {
        val w = web
        if (w != null && w.canGoBack()) w.goBack() else onClose()
    }
    DisposableEffect(Unit) {
        onDispose {
            try {
                web?.destroy()
            } catch (_: Exception) {
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(p.bg)
            .pressable { }
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Row(
            Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconBtn(onClick = onClose) { Icon(Icons.Filled.Close, "Close", tint = p.text) }
            Spacer(Modifier.width(6.dp))
            Text("Sign in with Google", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            Gem(28.dp, spinning = loading)
            Spacer(Modifier.width(14.dp))
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.userAgentString = UA
                        val cm = CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)
                        setBackgroundColor(android.graphics.Color.WHITE)
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                loading = true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                loading = false
                                if (done) return
                                val ck = parseCookies(CookieManager.getInstance().getCookie("https://gemini.google.com"))
                                val a = ck["__Secure-1PSID"]
                                if (!a.isNullOrBlank() && (url ?: "").contains("gemini.google.com")) {
                                    done = true
                                    CookieManager.getInstance().flush()
                                    onCookies(a, ck["__Secure-1PSIDTS"].orEmpty(), CookieManager.getInstance().getCookie("https://gemini.google.com").orEmpty())
                                }
                            }
                        }
                        loadUrl("https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fgemini.google.com%2Fapp&hl=en")
                        web = this
                    }
                }
            )
            if (loading) {
                val t = rememberInfiniteTransition(label = "bar")
                val x by t.animateFloat(
                    initialValue = -0.4f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
                    label = "barX"
                )
                Box(Modifier.fillMaxWidth().height(3.dp).background(p.high)) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.4f)
                            .height(3.dp)
                            .offset(x = (x * 360).dp)
                            .background(p.text)
                    )
                }
            }
        }
    }
}
