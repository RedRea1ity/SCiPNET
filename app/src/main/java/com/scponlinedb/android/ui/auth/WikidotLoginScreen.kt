package com.scponlinedb.android.ui.auth

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.scponlinedb.android.data.network.ScpApiClient
import com.scponlinedb.android.data.network.WikidotAuthManager
import com.scponlinedb.android.ui.components.WikidotConnectionErrorView
import com.scponlinedb.android.ui.components.WikidotErrorInfo
import com.scponlinedb.android.ui.theme.LocalScpPalette
import kotlinx.coroutines.launch

/**
 * Embedded official Wikidot sign-in screen sharing persistent WebView CookieManager
 * across both EN/CN branches and OkHttp requests. Passwords are entered strictly on
 * wikidot.com and never read or stored by the application.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WikidotLoginScreen(
    authManager: WikidotAuthManager,
    onLoginFinished: () -> Unit,
    onBack: () -> Unit,
    onOpenTerminalSettings: () -> Unit
) {
    val palette = LocalScpPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var completed by remember { mutableStateOf(false) }
    var loginError by remember { mutableStateOf<WikidotErrorInfo?>(null) }

    fun verifyAndCompleteIfSignedIn() {
        if (completed) return
        CookieManager.getInstance().flush()
        scope.launch {
            val status = authManager.checkAuthStatus(force = true)
            if (status.loggedIn && !completed) {
                completed = true
                onLoginFinished()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            CookieManager.getInstance().flush()
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            scope.launch { authManager.checkAuthStatus(force = true) }
        }
    }

    Scaffold(
        containerColor = palette.bgApp,
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.bgSurface)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = palette.inkPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Wikidot 账号直登",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "官方加密登录 · 全球 Wikidot 分部共享会话 · 不存储密码",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    }
                    IconButton(onClick = {
                        loginError = null
                        webViewRef?.reload()
                    }) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新", tint = palette.inkSecondary)
                    }
                    TextButton(onClick = { verifyAndCompleteIfSignedIn() }) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = palette.crimson)
                        Text("验证", color = palette.crimson)
                    }
                }
                if (progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = palette.crimson,
                        trackColor = palette.border
                    )
                } else {
                    HorizontalDivider(color = palette.border)
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        webViewRef = this
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.userAgentString = ScpApiClient.USER_AGENT

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                progress = newProgress
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                if (!url.isNullOrBlank() && url != "about:blank") {
                                    loginError = null
                                }
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    val failingUrl = request.url?.toString().orEmpty()
                                    if (failingUrl.isNotBlank() && failingUrl != "about:blank") {
                                        loginError = WikidotErrorInfo(
                                            errorCode = error?.errorCode ?: -1,
                                            rawDescription = error?.description?.toString().orEmpty(),
                                            failingUrl = failingUrl
                                        )
                                    }
                                }
                            }

                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                return false
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                progress = 100
                                val currentUrl = url.orEmpty()
                                if (currentUrl.contains("wikidot.com", ignoreCase = true) &&
                                    !currentUrl.contains("login__LoginPopupScreen", ignoreCase = true) &&
                                    !currentUrl.contains("oauth", ignoreCase = true) &&
                                    !currentUrl.contains("captcha", ignoreCase = true)
                                ) {
                                    verifyAndCompleteIfSignedIn()
                                } else if (currentUrl.contains("login__LoginPopupScreen", ignoreCase = true)) {
                                    view?.evaluateJavascript(
                                        """(function(){return !document.querySelector('input[type=password]') && /already logged in|successfully logged in|you are logged in|你已经登录/i.test(document.body ? document.body.innerText : '');})();"""
                                    ) { result ->
                                        if (result == "true") {
                                            verifyAndCompleteIfSignedIn()
                                        }
                                    }
                                }
                            }
                        }

                        loadUrl(WikidotAuthManager.WIKIDOT_LOGIN_URL)
                    }
                }
            )

            val activeLoginError = loginError
            if (activeLoginError != null) {
                WikidotConnectionErrorView(
                    error = activeLoginError,
                    targetLabel = "Wikidot 统一认证中心",
                    onRetry = {
                        loginError = null
                        webViewRef?.loadUrl(WikidotAuthManager.WIKIDOT_LOGIN_URL)
                    },
                    onSwitchToClean = null,
                    onOpenTerminalSettings = onOpenTerminalSettings,
                    onOpenExternal = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(WikidotAuthManager.WIKIDOT_LOGIN_URL))
                            )
                        }
                    }
                )
            }
        }
    }
}
