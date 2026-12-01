package com.scponlinedb.android.ui.reader

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewFeature
import androidx.webkit.WebSettingsCompat
import com.scponlinedb.android.BuildConfig
import com.scponlinedb.android.data.model.ActiveRenderMode
import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.data.model.BranchRegistry
import com.scponlinedb.android.data.network.ScpApiClient
import com.scponlinedb.android.data.network.ScpHtmlParser
import com.scponlinedb.android.ui.components.BranchTagBadge
import com.scponlinedb.android.ui.components.DossierMessageBox
import com.scponlinedb.android.ui.components.RatingBadge
import com.scponlinedb.android.ui.theme.LocalScpPalette
import com.scponlinedb.android.ui.theme.isDarkThemeResolved
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    assetLoader: WebViewAssetLoader,
    onNavigateBack: () -> Unit,
    onOpenTagSearch: (site: String, tag: String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val palette = LocalScpPalette.current
    val isDark = isDarkThemeResolved(settings.themeMode)
    val context = LocalContext.current

    val snackbarHostState = remember { SnackbarHostState() }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webProgress by remember { mutableIntStateOf(0) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showTocSheet by remember { mutableStateOf(false) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeSnackbar()
    }

    BackHandler {
        val wv = webViewRef
        if (showFindBar) {
            showFindBar = false
            wv?.clearMatches()
        } else if (state.activeMode == ActiveRenderMode.ORIGINAL && wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onNavigateBack()
        }
    }

    Scaffold(
        containerColor = palette.bgApp,
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "返回",
                            tint = palette.inkPrimary
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = state.title.ifBlank { state.slug.uppercase() },
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            BranchTagBadge(code = state.site)
                            Text(
                                text = "/${state.slug}",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            state.rating?.let { RatingBadge(rating = it) }
                        }
                    }

                    // Toggle Original CSS vs Clean Reader mode
                    ModeTogglePill(
                        activeMode = state.activeMode,
                        onToggle = { nextMode -> viewModel.switchMode(nextMode) }
                    )

                    IconButton(onClick = { showAppearanceSheet = true }) {
                        Icon(
                            imageVector = Icons.Default.TextFields,
                            contentDescription = "阅读设置",
                            tint = palette.inkPrimary
                        )
                    }
                }

                // Secondary compact dossier action strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.bgApp)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        CompactBarAction(
                            icon = if (state.isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            label = if (state.isFavorite) "已藏" else "收藏",
                            tint = if (state.isFavorite) palette.crimson else palette.inkSecondary,
                            onClick = { viewModel.toggleFavorite() }
                        )
                        CompactBarAction(
                            icon = if (state.isCached) Icons.Default.CloudDone else Icons.Default.CloudDownload,
                            label = if (state.cachingInProgress) "缓存中" else if (state.isCached) "已离线" else "离线",
                            tint = if (state.isCached) palette.statusGreen else palette.inkSecondary,
                            onClick = { viewModel.toggleOfflineCache() }
                        )
                        CompactBarAction(
                            icon = Icons.Default.SwapHoriz,
                            label = "${state.site.uppercase()}⇄${BranchRegistry.otherBranch(state.site).code}",
                            tint = palette.inkSecondary,
                            onClick = { viewModel.switchBranchParallel() }
                        )
                        CompactBarAction(
                            icon = if (state.collapsiblesExpanded) Icons.Default.UnfoldLess else Icons.Default.UnfoldMore,
                            label = if (state.collapsiblesExpanded) "全收起" else "全展开",
                            tint = palette.inkSecondary,
                            onClick = {
                                val expand = viewModel.toggleCollapsiblesExpanded()
                                webViewRef?.evaluateJavascript(
                                    OriginalWebViewInjector.buildToggleCollapsiblesScript(expand),
                                    null
                                )
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (state.article?.toc?.isNotEmpty() == true && state.activeMode == ActiveRenderMode.CLEAN) {
                            CompactBarAction(
                                icon = Icons.Default.FormatListBulleted,
                                label = "大纲",
                                tint = palette.inkSecondary,
                                onClick = { showTocSheet = true }
                            )
                        }
                        CompactBarAction(
                            icon = Icons.Default.FindInPage,
                            label = "查找",
                            tint = if (showFindBar) palette.crimson else palette.inkSecondary,
                            onClick = {
                                showFindBar = !showFindBar
                                if (!showFindBar) webViewRef?.clearMatches()
                            }
                        )
                        CompactBarAction(
                            icon = Icons.Default.Refresh,
                            label = "刷新",
                            tint = palette.inkSecondary,
                            onClick = {
                                if (state.activeMode == ActiveRenderMode.ORIGINAL) {
                                    webViewRef?.reload()
                                } else {
                                    viewModel.refreshOnline()
                                }
                            }
                        )
                    }
                }

                if (showFindBar) {
                    FindInPageBar(
                        query = findQuery,
                        onQueryChange = { q ->
                            findQuery = q
                            if (q.isNotBlank()) webViewRef?.findAllAsync(q) else webViewRef?.clearMatches()
                        },
                        onPrev = { webViewRef?.findNext(false) },
                        onNext = { webViewRef?.findNext(true) },
                        onClose = {
                            showFindBar = false
                            findQuery = ""
                            webViewRef?.clearMatches()
                        }
                    )
                }

                if (webProgress in 1..99 || state.loading) {
                    LinearProgressIndicator(
                        progress = { if (state.loading) 0.4f else webProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = palette.crimson,
                        trackColor = palette.border
                    )
                } else {
                    HorizontalDivider(color = palette.border, thickness = 1.dp)
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(palette.bgApp)
        ) {
            when {
                state.loading && state.activeMode == ActiveRenderMode.CLEAN -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            color = palette.crimson,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "RETRIEVING DOSSIER // ${state.slug.uppercase()}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary
                        )
                    }
                }

                state.error != null && state.activeMode == ActiveRenderMode.CLEAN -> {
                    Box(modifier = Modifier.padding(16.dp)) {
                        DossierMessageBox(
                            title = "档案获取失败",
                            message = state.error ?: "请检查网络连接或镜像源配置",
                            primaryLabel = "重试加载",
                            onPrimaryClick = { viewModel.refreshOnline() },
                            secondaryLabel = "尝试原版网页模式",
                            onSecondaryClick = { viewModel.switchMode(ActiveRenderMode.ORIGINAL) }
                        )
                    }
                }

                state.article?.notFound == true && state.activeMode == ActiveRenderMode.CLEAN -> {
                    val other = BranchRegistry.otherBranch(state.site)
                    Box(modifier = Modifier.padding(16.dp)) {
                        DossierMessageBox(
                            title = "档案尚未归档 / 404",
                            message = "当前分部 (${state.site.uppercase()}) 未找到 /${state.slug}。",
                            primaryLabel = "切换至 ${other.displayName} 查找",
                            onPrimaryClick = { viewModel.switchBranchParallel() },
                            secondaryLabel = "以原版网页打开",
                            onSecondaryClick = { viewModel.switchMode(ActiveRenderMode.ORIGINAL) }
                        )
                    }
                }

                else -> {
                    ReaderWebViewHost(
                        site = state.site,
                        slug = state.slug,
                        url = state.url,
                        article = state.article,
                        activeMode = state.activeMode,
                        settings = settings,
                        isDark = isDark,
                        savedScrollRatio = state.savedScrollRatio,
                        assetLoader = assetLoader,
                        onWebViewReady = { webViewRef = it },
                        onProgressChanged = { webProgress = it },
                        onOpenInternalArticle = { nextSite, nextSlug ->
                            viewModel.openArticle(nextSite, nextSlug)
                        },
                        onSwitchToOriginal = {
                            viewModel.switchMode(ActiveRenderMode.ORIGINAL)
                        },
                        onTagClick = { tag -> onOpenTagSearch(state.site, tag) },
                        onLivePageMeta = { title, rating, alreadyDark ->
                            viewModel.onLivePageMeta(title, rating, alreadyDark)
                        },
                        onScrollProgress = { ratio -> viewModel.onScrollProgress(ratio) },
                        onOpenExternalUrl = { extUrl ->
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(extUrl)))
                            }
                        }
                    )
                }
            }
        }
    }

    if (showAppearanceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAppearanceSheet = false },
            containerColor = palette.bgSurface,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
        ) {
            ReaderSettingsSheet(
                state = state,
                settings = settings,
                isDark = isDark,
                onModeSelect = { viewModel.switchMode(it) },
                onFontSizeChange = { viewModel.setFontSize(it) },
                onLineHeightChange = { viewModel.setLineHeight(it) },
                onSimplifyChromeChange = { viewModel.setSimplifyChrome(it) },
                onSmartDarkAdaptChange = { viewModel.setSmartDarkAdapt(it) },
                onOpenInBrowser = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(state.url)))
                    }
                }
            )
        }
    }

    if (showTocSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTocSheet = false },
            containerColor = palette.bgSurface,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "文档大纲 / TOC",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = palette.border)
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(state.article?.toc.orEmpty()) { toc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showTocSheet = false
                                    webViewRef?.evaluateJavascript(
                                        "document.getElementById('${toc.id}')?.scrollIntoView({behavior:'smooth',block:'start'});",
                                        null
                                    )
                                }
                                .padding(
                                    start = ((toc.level - 1).coerceAtLeast(0) * 14).dp,
                                    top = 10.dp,
                                    bottom = 10.dp,
                                    end = 8.dp
                                )
                        ) {
                            Text(
                                text = toc.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.inkPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        HorizontalDivider(color = palette.border.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun ReaderWebViewHost(
    site: String,
    slug: String,
    url: String,
    article: com.scponlinedb.android.data.model.ScpArticle?,
    activeMode: ActiveRenderMode,
    settings: AppSettings,
    isDark: Boolean,
    savedScrollRatio: Float,
    assetLoader: WebViewAssetLoader,
    onWebViewReady: (WebView) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onOpenInternalArticle: (String, String) -> Unit,
    onSwitchToOriginal: () -> Unit,
    onTagClick: (String) -> Unit,
    onLivePageMeta: (String, String, Boolean) -> Unit,
    onScrollProgress: (Float) -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val lastRenderKey = remember { mutableStateOf("") }
    val bridgeHolder = remember { mutableStateOf<NativeBridgeCallbacks?>(null) }

    bridgeHolder.value = NativeBridgeCallbacks(
        onOpenInternalArticle = onOpenInternalArticle,
        onSwitchToOriginal = onSwitchToOriginal,
        onTagClick = onTagClick,
        onLivePageMeta = onLivePageMeta,
        onScrollProgress = onScrollProgress
    )

    val renderKey = when (activeMode) {
        ActiveRenderMode.ORIGINAL -> "orig|$site|$slug|$url|${article?.fromCache}|${article?.fetchedAt}"
        ActiveRenderMode.CLEAN -> "clean|$site|$slug|${article?.fetchedAt}|$isDark|${settings.fontSizeSp}|${settings.lineHeight}"
    }

    var createdWebView by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            createdWebView?.apply {
                stopLoading()
                removeJavascriptInterface("ScpNativeBridge")
                destroy()
            }
        }
    }

    // Dynamically re-inject Original CSS enhancements when dark mode / font / chrome toggles change
    LaunchedEffect(
        activeMode,
        isDark,
        settings.originalSmartDarkAdapt,
        settings.originalSimplifyChrome,
        settings.fontSizeSp,
        settings.lineHeight
    ) {
        if (activeMode == ActiveRenderMode.ORIGINAL) {
            createdWebView?.evaluateJavascript(
                OriginalWebViewInjector.buildEnhancementScript(
                    isDarkTheme = isDark,
                    smartDarkAdapt = settings.originalSmartDarkAdapt,
                    simplifyChrome = settings.originalSimplifyChrome,
                    fontSizeSp = settings.fontSizeSp,
                    lineHeight = settings.lineHeight
                ),
                null
            )
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                createdWebView = this
                onWebViewReady(this)

                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                settings.let { _ ->
                    this.settings.javaScriptEnabled = true
                    this.settings.domStorageEnabled = true
                    this.settings.databaseEnabled = true
                    this.settings.useWideViewPort = true
                    this.settings.loadWithOverviewMode = true
                    this.settings.builtInZoomControls = true
                    this.settings.displayZoomControls = false
                    this.settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    this.settings.userAgentString = ScpApiClient.USER_AGENT
                    this.settings.mediaPlaybackRequiresUserGesture = false
                    // 关闭 WebView 自带的算法压暗：深色适配由注入层按背景亮度统一处理，
                    // 否则 Android 13+ 会二次反色，复杂主题的配色会彻底走形。
                    if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                        WebSettingsCompat.setAlgorithmicDarkeningAllowed(this.settings, false)
                    } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
                        WebSettingsCompat.setForceDark(this.settings, WebSettingsCompat.FORCE_DARK_OFF)
                    }
                }
                if (BuildConfig.DEBUG) {
                    WebView.setWebContentsDebuggingEnabled(true)
                }

                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun openInternalArticle(nextSite: String, nextSlug: String) {
                            post { bridgeHolder.value?.onOpenInternalArticle?.invoke(nextSite, nextSlug) }
                        }

                        @JavascriptInterface
                        fun switchToOriginal() {
                            post { bridgeHolder.value?.onSwitchToOriginal?.invoke() }
                        }

                        @JavascriptInterface
                        fun onTagClick(tag: String) {
                            post { bridgeHolder.value?.onTagClick?.invoke(tag) }
                        }

                        @JavascriptInterface
                        fun onPageMeta(title: String, rating: String, alreadyDark: Boolean) {
                            post { bridgeHolder.value?.onLivePageMeta?.invoke(title, rating, alreadyDark) }
                        }

                        @JavascriptInterface
                        fun onScrollProgress(ratio: Float) {
                            post { bridgeHolder.value?.onScrollProgress?.invoke(ratio) }
                        }
                    },
                    "ScpNativeBridge"
                )

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onProgressChanged(newProgress)
                    }
                }
            }
        },
        update = { webView ->
            webView.webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): WebResourceResponse? {
                    val reqUri = request?.url ?: return null
                    if (reqUri.host == com.scponlinedb.android.data.cache.OfflineCacheManager.ASSET_HOST) {
                        return assetLoader.shouldInterceptRequest(reqUri)
                    }
                    return super.shouldInterceptRequest(view, request)
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val targetUrl = request?.url?.toString() ?: return false
                    if (targetUrl.startsWith("javascript:", ignoreCase = true)) return false

                    // Allow Wikidot authentication, forum, AJAX & popup flows inside Original WebView directly
                    if (activeMode == ActiveRenderMode.ORIGINAL &&
                        (targetUrl.contains("wikidot.com/default--flow", ignoreCase = true) ||
                            targetUrl.contains("wikidot.com/forum", ignoreCase = true) ||
                            targetUrl.contains("wdfiles.com", ignoreCase = true))
                    ) {
                        return false
                    }

                    val detected = ScpHtmlParser.detectSiteFromUrl(targetUrl, settings)
                    if (detected != null && !detected.second.startsWith("local--files/")) {
                        if (activeMode == ActiveRenderMode.CLEAN) {
                            onOpenInternalArticle(detected.first, detected.second)
                            return true
                        }
                        // In Original Mode, let WebView navigate directly for same-branch interactive flows
                        // while still supporting cross-page history tracking
                        if (detected.first != site || detected.second != slug) {
                            onOpenInternalArticle(detected.first, detected.second)
                            return true
                        }
                        return false
                    }

                    if (activeMode == ActiveRenderMode.CLEAN &&
                        (targetUrl.startsWith("http://") || targetUrl.startsWith("https://"))
                    ) {
                        onOpenExternalUrl(targetUrl)
                        return true
                    }
                    return false
                }

                override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                    super.onPageFinished(view, finishedUrl)
                    onProgressChanged(100)
                    if (view != null && activeMode == ActiveRenderMode.ORIGINAL) {
                        view.evaluateJavascript(
                            OriginalWebViewInjector.buildEnhancementScript(
                                isDarkTheme = isDark,
                                smartDarkAdapt = settings.originalSmartDarkAdapt,
                                simplifyChrome = settings.originalSimplifyChrome,
                                fontSizeSp = settings.fontSizeSp,
                                lineHeight = settings.lineHeight
                            ),
                            null
                        )
                    }
                    if (view != null && savedScrollRatio > 0.03f) {
                        view.postDelayed({
                            view.evaluateJavascript(
                                OriginalWebViewInjector.buildScrollRestoreScript(savedScrollRatio),
                                null
                            )
                        }, 350L)
                    }
                }
            }

            if (lastRenderKey.value != renderKey) {
                lastRenderKey.value = renderKey
                when (activeMode) {
                    ActiveRenderMode.ORIGINAL -> {
                        if (article != null && article.fromCache && article.rawHtml.isNotBlank()) {
                            webView.loadDataWithBaseURL(
                                article.url.ifBlank { url },
                                article.rawHtml,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        } else if (url.isNotBlank()) {
                            webView.loadUrl(url)
                        }
                    }

                    ActiveRenderMode.CLEAN -> {
                        if (article != null && !article.notFound) {
                            val html = CleanHtmlTemplate.render(
                                article = article,
                                isDark = isDark,
                                fontSizeSp = settings.fontSizeSp,
                                lineHeight = settings.lineHeight
                            )
                            webView.loadDataWithBaseURL(
                                article.url.ifBlank { settings.baseUrlFor(site) + "/" },
                                html,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        }
                    }
                }
            }
        }
    )
}

private data class NativeBridgeCallbacks(
    val onOpenInternalArticle: (String, String) -> Unit,
    val onSwitchToOriginal: () -> Unit,
    val onTagClick: (String) -> Unit,
    val onLivePageMeta: (String, String, Boolean) -> Unit,
    val onScrollProgress: (Float) -> Unit
)

@Composable
private fun ModeTogglePill(
    activeMode: ActiveRenderMode,
    onToggle: (ActiveRenderMode) -> Unit
) {
    val palette = LocalScpPalette.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(palette.bgApp)
            .border(1.dp, palette.border, RoundedCornerShape(4.dp))
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModeSegment(
            label = "原版",
            selected = activeMode == ActiveRenderMode.ORIGINAL,
            onClick = { onToggle(ActiveRenderMode.ORIGINAL) }
        )
        ModeSegment(
            label = "纯净",
            selected = activeMode == ActiveRenderMode.CLEAN,
            onClick = { onToggle(ActiveRenderMode.CLEAN) }
        )
    }
}

@Composable
private fun ModeSegment(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalScpPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (selected) palette.crimson else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (selected) Color.White else palette.inkSecondary
        )
    }
}

@Composable
private fun CompactBarAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(15.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}

@Composable
private fun FindInPageBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    val palette = LocalScpPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.bgElevated)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("页内检索...", style = MaterialTheme.typography.bodySmall) },
            singleLine = true,
            modifier = Modifier.weight(1f),
            textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.inkPrimary)
        )
        IconButton(onClick = onPrev) {
            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "上一个", tint = palette.inkPrimary)
        }
        IconButton(onClick = onNext) {
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "下一个", tint = palette.inkPrimary)
        }
        TextButton(onClick = onClose) {
            Text("关闭", color = palette.crimson)
        }
    }
}

@Composable
private fun ReaderSettingsSheet(
    state: ReaderUiState,
    settings: AppSettings,
    isDark: Boolean,
    onModeSelect: (ActiveRenderMode) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onSimplifyChromeChange: (Boolean) -> Unit,
    onSmartDarkAdaptChange: (Boolean) -> Unit,
    onOpenInBrowser: () -> Unit
) {
    val palette = LocalScpPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("阅读引擎与版式控制", style = MaterialTheme.typography.titleMedium, color = palette.inkPrimary)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            EngineChoiceCard(
                title = "原版渲染引擎",
                subtitle = "100% 适配复杂 CSS / ACS / 投票评论",
                selected = state.activeMode == ActiveRenderMode.ORIGINAL,
                onClick = { onModeSelect(ActiveRenderMode.ORIGINAL) },
                modifier = Modifier.weight(1f)
            )
            EngineChoiceCard(
                title = "纯净阅读引擎",
                subtitle = "极速排版 / 目录大纲 / 离线优先",
                selected = state.activeMode == ActiveRenderMode.CLEAN,
                onClick = { onModeSelect(ActiveRenderMode.CLEAN) },
                modifier = Modifier.weight(1f)
            )
        }

        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("正文字号", style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                Text("${settings.fontSizeSp} px", style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary)
            }
            Slider(
                value = settings.fontSizeSp.toFloat(),
                onValueChange = { onFontSizeChange(it.roundToInt()) },
                valueRange = 13f..24f,
                steps = 10,
                colors = SliderDefaults.colors(thumbColor = palette.crimson, activeTrackColor = palette.crimson)
            )
        }

        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("行距倍率", style = MaterialTheme.typography.bodyMedium, color = palette.inkSecondary)
                Text(String.format("%.2f", settings.lineHeight), style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary)
            }
            Slider(
                value = settings.lineHeight,
                onValueChange = { onLineHeightChange((it * 20f).roundToInt() / 20f) },
                valueRange = 1.4f..2.2f,
                colors = SliderDefaults.colors(thumbColor = palette.crimson, activeTrackColor = palette.crimson)
            )
        }

        if (state.activeMode == ActiveRenderMode.ORIGINAL) {
            HorizontalDivider(color = palette.border)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("隐藏原站侧边栏与页眉", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                    Text("聚焦正文阅读，同时保留 Wikidot 评分与讨论操作区", style = MaterialTheme.typography.bodySmall, color = palette.inkMuted)
                }
                Switch(checked = settings.originalSimplifyChrome, onCheckedChange = onSimplifyChromeChange)
            }
            if (isDark) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("深色模式智能反色", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                        val hint = if (state.pageAlreadyDark) {
                            "当前条目自身为暗色主题，已自动保留作者原始色彩"
                        } else {
                            "自动跳过暗色版式，仅对亮色 Wikidot 页面柔和护眼反色"
                        }
                        Text(hint, style = MaterialTheme.typography.bodySmall, color = palette.inkMuted)
                    }
                    Switch(checked = settings.originalSmartDarkAdapt, onCheckedChange = onSmartDarkAdaptChange)
                }
            }
        }

        HorizontalDivider(color = palette.border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenInBrowser)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Public, contentDescription = null, tint = palette.inkSecondary, modifier = Modifier.size(18.dp))
            Text("在系统浏览器中打开原始链接", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
        }
    }
}

@Composable
private fun EngineChoiceCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalScpPalette.current
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = if (selected) palette.crimsonSoft else palette.bgApp,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, if (selected) palette.crimson else palette.border)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) palette.crimson else palette.inkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
        }
    }
}
