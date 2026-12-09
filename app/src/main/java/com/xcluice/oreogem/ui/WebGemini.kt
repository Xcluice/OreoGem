package com.xcluice.oreogem.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat

private const val WEB_UA =
    "Mozilla/5.0 (Linux; Android 10; Pixel 4) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

private const val NO_TAP_JS =
    "(function(){var s=document.createElement('style');s.innerHTML='*{-webkit-tap-highlight-color:transparent !important;}';document.head.appendChild(s);})()"

private fun isGoogleHost(h: String) =
    h.endsWith("google.com") || h.endsWith("gstatic.com") || h.endsWith("googleusercontent.com") ||
        h.endsWith("googleapis.com") || h.endsWith("gemini.google")

/** The real Gemini website, full screen, with the app's own chrome kept out of the way. */
@Composable
fun GeminiWeb(active: Boolean, onSettings: () -> Unit) {
    val p = LocalP.current
    val ctx = LocalContext.current
    var web by remember { mutableStateOf<WebView?>(null) }
    var canBack by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var pendingChooser by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var pendingPerm by remember { mutableStateOf<PermissionRequest?>(null) }

    val chooser = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        pendingChooser?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(r.resultCode, r.data))
        pendingChooser = null
    }
    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val req = pendingPerm
        if (req != null) {
            try {
                if (ok) req.grant(req.resources) else req.deny()
            } catch (_: Exception) {
            }
        }
        pendingPerm = null
    }

    BackHandler(enabled = active && canBack) { web?.goBack() }
    DisposableEffect(Unit) {
        onDispose {
            try {
                web?.destroy()
            } catch (_: Exception) {
            }
        }
    }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
                .navigationBarsPadding()
        ) {
            AndroidView(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                factory = { c ->
                    WebView(c).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.userAgentString = WEB_UA
                        settings.setSupportMultipleWindows(false)
                        settings.allowFileAccess = false
                        val cm = android.webkit.CookieManager.getInstance()
                        cm.setAcceptCookie(true)
                        cm.setAcceptThirdPartyCookies(this, true)
                        setBackgroundColor(p.bg.toArgb())
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(v: WebView?, req: WebResourceRequest?): Boolean {
                                val u = req?.url ?: return false
                                val scheme = u.scheme.orEmpty()
                                if ((scheme == "http" || scheme == "https") && isGoogleHost(u.host.orEmpty())) return false
                                try {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, u))
                                } catch (_: Exception) {
                                }
                                return true
                            }

                            override fun onPageStarted(v: WebView?, url: String?, f: Bitmap?) {
                                loading = true
                                failed = false
                            }

                            override fun onPageFinished(v: WebView?, url: String?) {
                                loading = false
                                v?.evaluateJavascript(NO_TAP_JS, null)
                                canBack = v?.canGoBack() == true
                            }

                            override fun doUpdateVisitedHistory(v: WebView?, url: String?, isReload: Boolean) {
                                canBack = v?.canGoBack() == true
                            }

                            override fun onReceivedError(v: WebView?, r: WebResourceRequest?, e: WebResourceError?) {
                                if (r?.isForMainFrame == true) {
                                    failed = true
                                    loading = false
                                }
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onShowFileChooser(
                                w: WebView?,
                                cb: ValueCallback<Array<Uri>>?,
                                params: FileChooserParams?
                            ): Boolean {
                                pendingChooser?.onReceiveValue(null)
                                pendingChooser = cb
                                return try {
                                    chooser.launch(params!!.createIntent())
                                    true
                                } catch (_: Exception) {
                                    pendingChooser = null
                                    cb?.onReceiveValue(null)
                                    false
                                }
                            }

                            override fun onPermissionRequest(request: PermissionRequest?) {
                                if (request == null) return
                                if (request.resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) {
                                    val has = ContextCompat.checkSelfPermission(c, Manifest.permission.RECORD_AUDIO) ==
                                        PackageManager.PERMISSION_GRANTED
                                    if (has) {
                                        request.grant(request.resources)
                                    } else {
                                        pendingPerm = request
                                        micPerm.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                } else {
                                    request.deny()
                                }
                            }
                        }
                        loadUrl("https://gemini.google.com/app")
                        web = this
                    }
                }
            )
        }

        if (loading) {
            val t = rememberInfiniteTransition(label = "wbar")
            val x by t.animateFloat(
                initialValue = -0.4f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
                label = "wbarX"
            )
            Box(Modifier.statusBarsPadding().fillMaxWidth().height(3.dp).background(p.high)) {
                Box(
                    Modifier
                        .fillMaxWidth(0.4f)
                        .height(3.dp)
                        .offset(x = (x * 360).dp)
                        .background(p.text)
                )
            }
        }

        AnimatedVisibility(visible = failed, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(p.bg), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
                    Gem(64.dp)
                    Spacer(Modifier.height(18.dp))
                    Text("Couldn't load Gemini", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Text("Check your connection and try again.", color = p.dim, fontSize = 14.sp)
                    Spacer(Modifier.height(20.dp))
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(p.text)
                            .pressable {
                                failed = false
                                web?.reload()
                            }
                            .padding(horizontal = 26.dp, vertical = 13.dp)
                    ) { Text("Retry", color = p.bg, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
                }
            }
        }

        // Slim edge handle on the right: tap for OreoGem settings.
        Box(
            Modifier
                .align(Alignment.CenterEnd)
                .size(width = 24.dp, height = 84.dp)
                .pressable(onClick = onSettings),
            contentAlignment = Alignment.CenterEnd
        ) {
            Box(
                Modifier
                    .padding(end = 3.dp)
                    .size(width = 4.dp, height = 36.dp)
                    .clip(CircleShape)
                    .background(p.dim.copy(alpha = 0.45f))
            )
        }
    }
}
