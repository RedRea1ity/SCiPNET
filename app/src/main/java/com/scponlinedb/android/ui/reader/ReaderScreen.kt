package com.scponlinedb.android.ui.reader

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewFeature
import androidx.webkit.WebSettingsCompat
import coil.compose.AsyncImage
import com.scponlinedb.android.BuildConfig
import com.scponlinedb.android.data.model.ActiveRenderMode
import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.data.model.ForumComment
import com.scponlinedb.android.data.model.SiteRegistry
import com.scponlinedb.android.data.network.ScpApiClient
import com.scponlinedb.android.data.network.ScpHtmlParser
import com.scponlinedb.android.ui.components.DossierMessageBox
import com.scponlinedb.android.ui.components.OriginBranchBadge
import com.scponlinedb.android.ui.components.RatingBadge
import com.scponlinedb.android.ui.components.SiteBadge
import com.scponlinedb.android.ui.components.WikidotConnectionErrorView
import com.scponlinedb.android.ui.components.WikidotErrorInfo
import com.scponlinedb.android.ui.theme.LocalScpPalette
import com.scponlinedb.android.ui.theme.isDarkThemeResolved
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

private enum class JsDialogKind { ALERT, CONFIRM, PROMPT, BEFORE_UNLOAD }

private class JsDialogRequest(
    val kind: JsDialogKind,
    val message: String,
    val defaultValue: String = "",
    private val jsResult: JsResult? = null,
    private val jsPromptResult: JsPromptResult? = null
) {
    private val consumed = AtomicBoolean(false)

    fun confirm(promptValue: String = "") {
        if (!consumed.compareAndSet(false, true)) return
        if (jsPromptResult != null) {
            jsPromptResult.confirm(promptValue)
        } else {
            jsResult?.confirm()
        }
    }

    fun cancel() {
        if (!consumed.compareAndSet(false, true)) return
        jsPromptResult?.cancel()
        jsResult?.cancel()
    }
}

private val BLOCKED_TRACKER_HOSTS = setOf(
    "stats.g.doubleclick.net",
    "doubleclick.net",
    "google-analytics.com",
    "www.google-analytics.com",
    "googletagmanager.com",
    "www.googletagmanager.com",
    "googlesyndication.com",
    "pagead2.googlesyndication.com",
    "nitropay.com",
    "cdn.nitropay.com",
    "s.nitropay.com",
    "quantserve.com",
    "edge.quantserve.com",
    "pixel.quantserve.com",
    "scorecardresearch.com",
    "sb.scorecardresearch.com",
    "connect.facebook.net"
)

private val OFFSET_BADGE_REGEX = Regex("/offset/(\\d+)", RegexOption.IGNORE_CASE)
private val PAGE_BADGE_REGEX = Regex("/p/(\\d+)", RegexOption.IGNORE_CASE)

private val NON_HTML_ASSET_EXT_REGEX = Regex(
    """\.(?:png|jpe?g|gif|webp|avif|bmp|ico|svg|css|m?js|map|json|woff2?|ttf|otf|eot|mp3|ogg|wav|m4a|flac|mp4|webm|pdf)(?:[?#].*)?$""",
    RegexOption.IGNORE_CASE
)

private fun isLikelyNonHtmlAssetUrl(url: String): Boolean =
    NON_HTML_ASSET_EXT_REGEX.containsMatchIn(url)

private fun isBlockedTrackerHost(host: String?): Boolean {
    val h = host?.lowercase() ?: return false
    return BLOCKED_TRACKER_HOSTS.any { blocked -> h == blocked || h.endsWith(".$blocked") }
}

private fun iterationBadgeLabel(slug: String): String? {
    OFFSET_BADGE_REGEX.find(slug)?.groupValues?.getOrNull(1)?.let { return "迭代 #$it" }
    PAGE_BADGE_REGEX.find(slug)?.groupValues?.getOrNull(1)?.let { return "第 $it 页" }
    return null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    viewModel: ReaderViewModel,
    assetLoader: WebViewAssetLoader,
    apiClient: ScpApiClient,
    onNavigateBack: () -> Unit,
    onNavigateToArticle: (site: String, slug: String) -> Unit,
    onOpenTerminalSettings: () -> Unit,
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
    var webError by remember(state.site, state.loadVersion, state.activeMode) { mutableStateOf<WikidotErrorInfo?>(null) }
    var showAppearanceSheet by remember { mutableStateOf(false) }
    var showTocSheet by remember { mutableStateOf(false) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var jsDialog by remember { mutableStateOf<JsDialogRequest?>(null) }
    var jsPromptInput by remember { mutableStateOf("") }
    var suppressJsDialogs by remember(state.site, state.slug, state.loadVersion) { mutableStateOf(false) }
    var popupWebView by remember { mutableStateOf<WebView?>(null) }
    var popupTitle by remember { mutableStateOf("交互窗口") }
    var popupUrl by remember { mutableStateOf("") }

    fun closePopupWindow() {
        popupWebView?.let { pwv ->
            pwv.stopLoading()
            pwv.destroy()
        }
        popupWebView = null
        popupTitle = "交互窗口"
        popupUrl = ""
    }

    fun requestJsDialog(req: JsDialogRequest) {
        if (suppressJsDialogs) {
            req.cancel()
            return
        }
        jsDialog?.cancel()
        jsPromptInput = req.defaultValue
        jsDialog = req
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeSnackbar()
    }

    BackHandler {
        val wv = webViewRef
        val activeJs = jsDialog
        val activePopup = popupWebView
        when {
            activeJs != null -> {
                activeJs.cancel()
                jsDialog = null
            }
            activePopup != null -> {
                if (activePopup.canGoBack()) {
                    activePopup.goBack()
                } else {
                    closePopupWindow()
                }
            }
            showFindBar -> {
                showFindBar = false
                wv?.clearMatches()
            }
            webError == null && wv != null -> {
                wv.evaluateJavascript(
                    "(function(){try{return !!(window.__scpCloseActivePopups && window.__scpCloseActivePopups());}catch(_){return false;}})()"
                ) { raw ->
                    val closed = raw?.trim()?.trim('"')?.equals("true", ignoreCase = true) == true
                    if (!closed) {
                        if (state.activeMode == ActiveRenderMode.ORIGINAL && wv.canGoBack()) {
                            wv.goBack()
                        } else {
                            onNavigateBack()
                        }
                    }
                }
            }
            else -> onNavigateBack()
        }
    }

    Scaffold(
        containerColor = palette.bgApp,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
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
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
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
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = state.title.ifBlank { state.slug.uppercase() },
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            iterationBadgeLabel(state.slug)?.let { iterLabel ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(palette.crimsonSoft)
                                        .border(1.dp, palette.crimson.copy(alpha = 0.65f), RoundedCornerShape(3.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = iterLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.crimson,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SiteBadge(siteId = state.site)
                            OriginBranchBadge(origin = state.originBranch)
                            state.rating?.let { RatingBadge(rating = it) }
                        }
                    }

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

                // Clean, non-wrapping action strip: concise chips on left, icon actions on right
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.bgApp)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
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
                            icon = Icons.AutoMirrored.Filled.Comment,
                            label = state.commentCount?.let { "评论($it)" } ?: "评论",
                            tint = if (state.commentsVisible) palette.crimson else palette.inkSecondary,
                            onClick = { viewModel.openComments() }
                        )
                        val parallelSite = SiteRegistry.parallelTargetSite(state.site, state.slug)
                        CompactBarAction(
                            icon = Icons.Default.SwapHoriz,
                            label = parallelSite.shortBadge,
                            tint = palette.inkSecondary,
                            onClick = { viewModel.switchBranchParallel() }
                        )
                        CompactBarAction(
                            icon = if (state.collapsiblesExpanded) Icons.Default.UnfoldLess else Icons.Default.UnfoldMore,
                            label = if (state.collapsiblesExpanded) "收起折叠" else "展开折叠",
                            tint = palette.inkSecondary,
                            onClick = {
                                val nextExpand = !state.collapsiblesExpanded
                                webViewRef?.evaluateJavascript(
                                    OriginalWebViewInjector.buildToggleCollapsiblesScript(nextExpand)
                                ) { raw ->
                                    val count = raw?.trim()?.trim('"')?.toIntOrNull() ?: 0
                                    if (count <= 0) {
                                        viewModel.setCollapsiblesExpanded(false)
                                        viewModel.showTransientMessage("当前文档没有可展开的折叠块")
                                    } else {
                                        viewModel.setCollapsiblesExpanded(nextExpand)
                                        viewModel.showTransientMessage(
                                            if (nextExpand) "已展开 $count 处折叠块" else "已收起 $count 处折叠块"
                                        )
                                    }
                                }
                            }
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (state.article?.toc?.isNotEmpty() == true && state.activeMode == ActiveRenderMode.CLEAN) {
                            CompactIconAction(
                                icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                                contentDescription = "大纲",
                                tint = palette.inkSecondary,
                                onClick = { showTocSheet = true }
                            )
                        }
                        CompactIconAction(
                            icon = Icons.Default.FindInPage,
                            contentDescription = "页内查找",
                            tint = if (showFindBar) palette.crimson else palette.inkSecondary,
                            onClick = {
                                showFindBar = !showFindBar
                                if (!showFindBar) webViewRef?.clearMatches()
                            }
                        )
                        CompactIconAction(
                            icon = Icons.Default.Refresh,
                            contentDescription = "刷新",
                            tint = palette.inkSecondary,
                            onClick = {
                                webError = null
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
                    WikidotConnectionErrorView(
                        error = WikidotErrorInfo(
                            errorCode = -1,
                            rawDescription = state.error ?: "请检查网络连接或镜像源配置",
                            failingUrl = state.url.ifBlank { "${settings.baseUrlFor(state.site)}/${state.slug}" }
                        ),
                        targetLabel = "${SiteRegistry.get(state.site).displayName} · /${state.slug}",
                        onRetry = { viewModel.refreshOnline() },
                        onSwitchToClean = null,
                        onOpenTerminalSettings = onOpenTerminalSettings,
                        onOpenExternal = {
                            val target = state.url.ifBlank { "${settings.baseUrlFor(state.site)}/${state.slug}" }
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))) }
                        }
                    )
                }

                state.article?.notFound == true && state.activeMode == ActiveRenderMode.CLEAN -> {
                    val other = SiteRegistry.parallelTargetSite(state.site, state.slug)
                    Box(modifier = Modifier.padding(16.dp)) {
                        DossierMessageBox(
                            title = "档案尚未归档 / 404",
                            message = "当前站点 (${SiteRegistry.get(state.site).displayName}) 未找到 /${state.slug}。",
                            primaryLabel = "前往 ${other.displayName} 查找",
                            onPrimaryClick = { viewModel.switchBranchParallel() },
                            secondaryLabel = "以原版网页打开",
                            onSecondaryClick = { viewModel.switchMode(ActiveRenderMode.ORIGINAL) }
                        )
                    }
                }

                else -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        ReaderWebViewHost(
                            site = state.site,
                            slug = state.slug,
                            url = state.url,
                            loadVersion = state.loadVersion,
                            article = state.article,
                            activeMode = state.activeMode,
                            settings = settings,
                            isDark = isDark,
                            savedScrollRatio = state.savedScrollRatio,
                            assetLoader = assetLoader,
                            apiClient = apiClient,
                            onWebViewReady = { webViewRef = it },
                            onProgressChanged = { webProgress = it },
                            onWebErrorChange = { webError = it },
                            onLiveSubRouteChanged = { liveUrl, liveSlug ->
                                viewModel.onLiveSubRouteChanged(liveUrl, liveSlug)
                            },
                            onOpenInternalArticle = { nextSite, nextSlug ->
                                val tagFromSlug = ScpHtmlParser.extractTagFromPageTagsSlug(nextSlug)
                                if (tagFromSlug != null) {
                                    onOpenTagSearch(nextSite, tagFromSlug)
                                } else {
                                    onNavigateToArticle(nextSite, nextSlug)
                                }
                            },
                            onSwitchToOriginal = {
                                viewModel.switchMode(ActiveRenderMode.ORIGINAL)
                            },
                            onOpenComments = {
                                viewModel.openComments()
                            },
                            onTagClick = { tag -> onOpenTagSearch(state.site, tag) },
                            onLivePageMeta = { title, rating, alreadyDark, discussUrl, discussCount ->
                                viewModel.onLivePageMeta(title, rating, alreadyDark, discussUrl, discussCount)
                            },
                            onScrollProgress = { ratio -> viewModel.onScrollProgress(ratio) },
                            onOpenExternalUrl = { extUrl ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(extUrl)))
                                }
                            },
                            onShowJsDialog = { req -> requestJsDialog(req) },
                            onResetJsSuppression = {
                                suppressJsDialogs = false
                                jsDialog?.cancel()
                                jsDialog = null
                            },
                            onOpenPopupWebView = { childWv, initialUrl ->
                                closePopupWindow()
                                popupTitle = "交互窗口"
                                popupUrl = initialUrl
                                popupWebView = childWv
                            },
                            onUpdatePopupMeta = { title, curUrl ->
                                if (title.isNotBlank()) popupTitle = title
                                if (curUrl.isNotBlank()) popupUrl = curUrl
                            },
                            onClosePopupWebView = { targetWv ->
                                if (targetWv == null || targetWv === popupWebView) {
                                    closePopupWindow()
                                } else {
                                    targetWv.stopLoading()
                                    targetWv.destroy()
                                }
                            }
                        )

                        val activeError = webError
                        if (activeError != null && state.activeMode == ActiveRenderMode.ORIGINAL) {
                            WikidotConnectionErrorView(
                                error = activeError,
                                targetLabel = "${SiteRegistry.get(state.site).displayName} · /${state.slug}",
                                onRetry = {
                                    webError = null
                                    val wv = webViewRef
                                    if (wv != null && state.url.isNotBlank()) {
                                        wv.loadUrl(state.url)
                                    } else {
                                        wv?.reload()
                                    }
                                },
                                onSwitchToClean = {
                                    webError = null
                                    viewModel.switchMode(ActiveRenderMode.CLEAN)
                                },
                                onOpenTerminalSettings = onOpenTerminalSettings,
                                onOpenExternal = {
                                    val target = activeError.failingUrl.ifBlank { state.url }
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))) }
                                }
                            )
                        }
                    }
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

    if (state.commentsVisible) {
        val commentsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.closeComments() },
            sheetState = commentsSheetState,
            containerColor = palette.bgSurface,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
        ) {
            CommentsSheetContent(
                state = state,
                onRefresh = { viewModel.loadCommentsPage(state.commentsPage?.currentPage ?: 1) },
                onSelectPage = { pageNo -> viewModel.loadCommentsPage(pageNo) },
                onOpenInOriginalWeb = {
                    val targetDiscussion = state.discussionUrl ?: state.commentsPage?.threadUrl
                    viewModel.closeComments()
                    viewModel.switchMode(ActiveRenderMode.ORIGINAL)
                    if (!targetDiscussion.isNullOrBlank()) {
                        webViewRef?.postDelayed({
                            webViewRef?.loadUrl(targetDiscussion)
                        }, 180L)
                    }
                },
                onOpenInBrowser = {
                    val target = state.discussionUrl ?: state.commentsPage?.threadUrl ?: state.url
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                    }
                }
            )
        }
    }

    val activeJsDialog = jsDialog
    if (activeJsDialog != null) {
        AlertDialog(
            onDismissRequest = {
                activeJsDialog.cancel()
                jsDialog = null
            },
            containerColor = palette.bgSurface,
            shape = RoundedCornerShape(6.dp),
            title = {
                Text(
                    text = when (activeJsDialog.kind) {
                        JsDialogKind.ALERT -> "页面提示"
                        JsDialogKind.CONFIRM -> "页面确认"
                        JsDialogKind.PROMPT -> "页面输入"
                        JsDialogKind.BEFORE_UNLOAD -> "离开确认"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (activeJsDialog.message.isNotBlank()) {
                        Text(
                            text = activeJsDialog.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.inkPrimary
                        )
                    }
                    if (activeJsDialog.kind == JsDialogKind.PROMPT) {
                        OutlinedTextField(
                            value = jsPromptInput,
                            onValueChange = { jsPromptInput = it },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.crimson,
                                unfocusedBorderColor = palette.border,
                                focusedContainerColor = palette.bgInput,
                                unfocusedContainerColor = palette.bgInput,
                                focusedTextColor = palette.inkPrimary,
                                unfocusedTextColor = palette.inkPrimary
                            ),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            suppressJsDialogs = true
                            activeJsDialog.cancel()
                            jsDialog = null
                        }
                    ) {
                        Text("屏蔽本页弹窗", color = palette.inkMuted)
                    }
                    if (activeJsDialog.kind != JsDialogKind.ALERT) {
                        TextButton(
                            onClick = {
                                activeJsDialog.cancel()
                                jsDialog = null
                            }
                        ) {
                            Text("取消", color = palette.inkSecondary)
                        }
                    }
                    Button(
                        onClick = {
                            activeJsDialog.confirm(jsPromptInput)
                            jsDialog = null
                        },
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.crimson)
                    ) {
                        Text("确定")
                    }
                }
            }
        )
    }

    val activePopupWebView = popupWebView
    if (activePopupWebView != null) {
        Dialog(
            onDismissRequest = { closePopupWindow() },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            BackHandler {
                if (activePopupWebView.canGoBack()) {
                    activePopupWebView.goBack()
                } else {
                    closePopupWindow()
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.bgApp)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.bgSurface)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(modifier = Modifier.weight(1f).padding(start = 6.dp)) {
                        Text(
                            text = popupTitle,
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (popupUrl.isNotBlank()) {
                            Text(
                                text = popupUrl,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    CompactIconAction(
                        icon = Icons.Default.Refresh,
                        contentDescription = "刷新弹窗",
                        tint = palette.inkSecondary,
                        onClick = { activePopupWebView.reload() }
                    )
                    CompactIconAction(
                        icon = Icons.Default.Public,
                        contentDescription = "浏览器打开",
                        tint = palette.inkSecondary,
                        onClick = {
                            val target = activePopupWebView.url ?: popupUrl
                            if (target.startsWith("http://", ignoreCase = true) ||
                                target.startsWith("https://", ignoreCase = true)
                            ) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                                }
                            }
                        }
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.crimson)
                            .clickable { closePopupWindow() }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "关闭交互窗口",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "关闭",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
                HorizontalDivider(color = palette.border)
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { activePopupWebView }
                )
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
    loadVersion: Int,
    article: com.scponlinedb.android.data.model.ScpArticle?,
    activeMode: ActiveRenderMode,
    settings: AppSettings,
    isDark: Boolean,
    savedScrollRatio: Float,
    assetLoader: WebViewAssetLoader,
    apiClient: ScpApiClient,
    onWebViewReady: (WebView) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onWebErrorChange: (WikidotErrorInfo?) -> Unit,
    onLiveSubRouteChanged: (String, String) -> Unit,
    onOpenInternalArticle: (String, String) -> Unit,
    onSwitchToOriginal: () -> Unit,
    onOpenComments: () -> Unit,
    onTagClick: (String) -> Unit,
    onLivePageMeta: (String, String, Boolean, String, String) -> Unit,
    onScrollProgress: (Float) -> Unit,
    onOpenExternalUrl: (String) -> Unit,
    onShowJsDialog: (JsDialogRequest) -> Unit,
    onResetJsSuppression: () -> Unit,
    onOpenPopupWebView: (WebView, String) -> Unit,
    onUpdatePopupMeta: (String, String) -> Unit,
    onClosePopupWebView: (WebView?) -> Unit
) {
    val palette = LocalScpPalette.current
    val lastRenderKey = remember { mutableStateOf("") }
    val failedIframeErrors = remember { linkedMapOf<String, String>() }
    val bridgeHolder = remember { mutableStateOf<NativeBridgeCallbacks?>(null) }

    bridgeHolder.value = NativeBridgeCallbacks(
        onOpenInternalArticle = onOpenInternalArticle,
        onSwitchToOriginal = onSwitchToOriginal,
        onOpenComments = onOpenComments,
        onTagClick = onTagClick,
        onLivePageMeta = onLivePageMeta,
        onScrollProgress = onScrollProgress,
        onOpenExternalUrl = onOpenExternalUrl,
        onShowJsDialog = onShowJsDialog,
        onResetJsSuppression = onResetJsSuppression,
        onOpenPopupWebView = onOpenPopupWebView,
        onUpdatePopupMeta = onUpdatePopupMeta,
        onClosePopupWebView = onClosePopupWebView
    )

    val renderKey = when (activeMode) {
        ActiveRenderMode.ORIGINAL -> "orig|$site|$loadVersion|${article?.fromCache}"
        ActiveRenderMode.CLEAN -> "clean|$site|$slug|${article?.fetchedAt}|$isDark|${settings.fontSizeSp}|${settings.lineHeight}"
    }

    var createdWebView by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            bridgeHolder.value?.onResetJsSuppression?.invoke()
            bridgeHolder.value?.onClosePopupWebView?.invoke(null)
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
        createdWebView?.setBackgroundColor(palette.bgApp.toArgb())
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
                setBackgroundColor(palette.bgApp.toArgb())

                settings.let { _ ->
                    this.settings.javaScriptEnabled = true
                    this.settings.domStorageEnabled = true
                    this.settings.databaseEnabled = true
                    this.settings.loadsImagesAutomatically = true
                    this.settings.blockNetworkImage = false
                    this.settings.allowContentAccess = true
                    this.settings.allowFileAccess = true
                    this.settings.useWideViewPort = false
                    this.settings.loadWithOverviewMode = false
                    this.settings.builtInZoomControls = true
                    this.settings.displayZoomControls = false
                    this.settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    this.settings.userAgentString = ScpApiClient.USER_AGENT
                    this.settings.mediaPlaybackRequiresUserGesture = false
                    this.settings.javaScriptCanOpenWindowsAutomatically = true
                    this.settings.setSupportMultipleWindows(true)
                    // 关闭 WebView 自带的算法压暗与旧版 ForceDark：深色适配由动态 CSS 注入层统一处理，
                    // 避免系统强制反色导致图片变黑/隐身或复杂主题配色走形。
                    if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                        WebSettingsCompat.setAlgorithmicDarkeningAllowed(this.settings, false)
                    }
                    @Suppress("DEPRECATION")
                    if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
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
                        fun openComments() {
                            post { bridgeHolder.value?.onOpenComments?.invoke() }
                        }

                        @JavascriptInterface
                        fun onTagClick(tag: String) {
                            post { bridgeHolder.value?.onTagClick?.invoke(tag) }
                        }

                        @JavascriptInterface
                        fun onPageMeta(
                            title: String,
                            rating: String,
                            alreadyDark: Boolean,
                            discussionUrl: String,
                            commentCount: String
                        ) {
                            post {
                                bridgeHolder.value?.onLivePageMeta?.invoke(
                                    title,
                                    rating,
                                    alreadyDark,
                                    discussionUrl,
                                    commentCount
                                )
                            }
                        }

                        @JavascriptInterface
                        fun onScrollProgress(ratio: Float) {
                            post { bridgeHolder.value?.onScrollProgress?.invoke(ratio) }
                        }

                        @JavascriptInterface
                        fun openExternalUrl(extUrl: String) {
                            if (extUrl.startsWith("http://", ignoreCase = true) ||
                                extUrl.startsWith("https://", ignoreCase = true)
                            ) {
                                post { bridgeHolder.value?.onOpenExternalUrl?.invoke(extUrl) }
                            }
                        }
                    },
                    "ScpNativeBridge"
                )

                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onProgressChanged(newProgress)
                    }

                    override fun onJsAlert(
                        view: WebView?,
                        url: String?,
                        message: String?,
                        result: JsResult?
                    ): Boolean {
                        bridgeHolder.value?.onShowJsDialog?.invoke(
                            JsDialogRequest(
                                kind = JsDialogKind.ALERT,
                                message = message.orEmpty(),
                                jsResult = result
                            )
                        ) ?: result?.cancel()
                        return true
                    }

                    override fun onJsConfirm(
                        view: WebView?,
                        url: String?,
                        message: String?,
                        result: JsResult?
                    ): Boolean {
                        bridgeHolder.value?.onShowJsDialog?.invoke(
                            JsDialogRequest(
                                kind = JsDialogKind.CONFIRM,
                                message = message.orEmpty(),
                                jsResult = result
                            )
                        ) ?: result?.cancel()
                        return true
                    }

                    override fun onJsPrompt(
                        view: WebView?,
                        url: String?,
                        message: String?,
                        defaultValue: String?,
                        result: JsPromptResult?
                    ): Boolean {
                        bridgeHolder.value?.onShowJsDialog?.invoke(
                            JsDialogRequest(
                                kind = JsDialogKind.PROMPT,
                                message = message.orEmpty(),
                                defaultValue = defaultValue.orEmpty(),
                                jsPromptResult = result
                            )
                        ) ?: result?.cancel()
                        return true
                    }

                    override fun onJsBeforeUnload(
                        view: WebView?,
                        url: String?,
                        message: String?,
                        result: JsResult?
                    ): Boolean {
                        bridgeHolder.value?.onShowJsDialog?.invoke(
                            JsDialogRequest(
                                kind = JsDialogKind.BEFORE_UNLOAD,
                                message = message.orEmpty().ifBlank { "页面请求确认离开当前视图。" },
                                jsResult = result
                            )
                        ) ?: result?.confirm()
                        return true
                    }

                    override fun onGeolocationPermissionsShowPrompt(
                        origin: String?,
                        callback: GeolocationPermissions.Callback?
                    ) {
                        callback?.invoke(origin, false, false)
                    }

                    override fun onCreateWindow(
                        view: WebView?,
                        isDialog: Boolean,
                        isUserGesture: Boolean,
                        resultMsg: android.os.Message?
                    ): Boolean {
                        val parentCtx = view?.context ?: return false
                        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                        lateinit var childWebView: WebView
                        childWebView = WebView(parentCtx).apply {
                            CookieManager.getInstance().setAcceptCookie(true)
                            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                            setBackgroundColor(palette.bgApp.toArgb())
                            this.settings.javaScriptEnabled = true
                            this.settings.domStorageEnabled = true
                            this.settings.databaseEnabled = true
                            this.settings.loadsImagesAutomatically = true
                            this.settings.blockNetworkImage = false
                            this.settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                            this.settings.userAgentString = ScpApiClient.USER_AGENT
                            this.settings.javaScriptCanOpenWindowsAutomatically = true
                            this.settings.setSupportMultipleWindows(true)
                            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                                WebSettingsCompat.setAlgorithmicDarkeningAllowed(this.settings, false)
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onReceivedTitle(v: WebView?, title: String?) {
                                    bridgeHolder.value?.onUpdatePopupMeta?.invoke(title.orEmpty(), v?.url.orEmpty())
                                }

                                override fun onCloseWindow(window: WebView?) {
                                    bridgeHolder.value?.onClosePopupWebView?.invoke(childWebView)
                                }

                                override fun onJsAlert(v: WebView?, u: String?, m: String?, r: JsResult?): Boolean {
                                    bridgeHolder.value?.onShowJsDialog?.invoke(
                                        JsDialogRequest(JsDialogKind.ALERT, m.orEmpty(), jsResult = r)
                                    ) ?: r?.cancel()
                                    return true
                                }

                                override fun onJsConfirm(v: WebView?, u: String?, m: String?, r: JsResult?): Boolean {
                                    bridgeHolder.value?.onShowJsDialog?.invoke(
                                        JsDialogRequest(JsDialogKind.CONFIRM, m.orEmpty(), jsResult = r)
                                    ) ?: r?.cancel()
                                    return true
                                }

                                override fun onJsPrompt(
                                    v: WebView?,
                                    u: String?,
                                    m: String?,
                                    d: String?,
                                    r: JsPromptResult?
                                ): Boolean {
                                    bridgeHolder.value?.onShowJsDialog?.invoke(
                                        JsDialogRequest(JsDialogKind.PROMPT, m.orEmpty(), d.orEmpty(), jsPromptResult = r)
                                    ) ?: r?.cancel()
                                    return true
                                }

                                override fun onGeolocationPermissionsShowPrompt(
                                    origin: String?,
                                    callback: GeolocationPermissions.Callback?
                                ) {
                                    callback?.invoke(origin, false, false)
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(
                                    v: WebView?,
                                    req: WebResourceRequest?
                                ): WebResourceResponse? {
                                    val reqUri = req?.url ?: return null
                                    if (isBlockedTrackerHost(reqUri.host)) {
                                        return WebResourceResponse("application/javascript", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                                    }
                                    return super.shouldInterceptRequest(v, req)
                                }

                                override fun shouldOverrideUrlLoading(
                                    v: WebView?,
                                    req: WebResourceRequest?
                                ): Boolean {
                                    val targetUrl = req?.url?.toString() ?: return false
                                    if (targetUrl.startsWith("javascript:", ignoreCase = true)) return false
                                    if (req?.isForMainFrame == false) return false
                                    val detected = ScpHtmlParser.detectSiteFromUrl(targetUrl, settings)
                                    if (!isDialog && detected != null) {
                                        val nextSlug = detected.second
                                        val isInteractiveSub = nextSlug.startsWith("local--") ||
                                            nextSlug.contains("/offset/") ||
                                            nextSlug.contains("/html/") ||
                                            nextSlug.contains("/p/") ||
                                            nextSlug.startsWith("fragment:")
                                        if (!isInteractiveSub) {
                                            bridgeHolder.value?.onClosePopupWebView?.invoke(childWebView)
                                            bridgeHolder.value?.onOpenInternalArticle?.invoke(detected.first, nextSlug)
                                            return true
                                        }
                                    }
                                    return false
                                }

                                override fun onPageStarted(v: WebView?, u: String?, fav: Bitmap?) {
                                    super.onPageStarted(v, u, fav)
                                    if (!u.isNullOrBlank() && u != "about:blank") {
                                        bridgeHolder.value?.onUpdatePopupMeta?.invoke(v?.title.orEmpty(), u)
                                    }
                                }

                                override fun onPageFinished(v: WebView?, u: String?) {
                                    super.onPageFinished(v, u)
                                    if (!u.isNullOrBlank() && u != "about:blank") {
                                        bridgeHolder.value?.onUpdatePopupMeta?.invoke(v?.title.orEmpty(), u)
                                    }
                                }
                            }
                        }
                        bridgeHolder.value?.onOpenPopupWebView?.invoke(childWebView, "")
                        transport.webView = childWebView
                        resultMsg.sendToTarget()
                        return true
                    }

                    override fun onCloseWindow(window: WebView?) {
                        bridgeHolder.value?.onClosePopupWebView?.invoke(window)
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
                        if (reqUri.path == "/img-proxy") {
                            val targetUrl = reqUri.getQueryParameter("url").orEmpty()
                            if (targetUrl.startsWith("http://", ignoreCase = true) ||
                                targetUrl.startsWith("https://", ignoreCase = true)
                            ) {
                                val fetched = apiClient.fetchImageWithFallbackBlocking(
                                    rawUrl = targetUrl,
                                    referer = url.ifBlank { "${settings.baseUrlFor(site)}/" }
                                )
                                if (fetched != null) {
                                    return WebResourceResponse(
                                        fetched.second,
                                        null,
                                        200,
                                        "OK",
                                        mapOf(
                                            "Access-Control-Allow-Origin" to "*",
                                            "Cache-Control" to "max-age=86400"
                                        ),
                                        ByteArrayInputStream(fetched.first)
                                    )
                                }
                            }
                            return WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                        }
                        return assetLoader.shouldInterceptRequest(reqUri)
                    }
                    // Short-circuit blocked third-party ad/analytics scripts so page load never stalls
                    if (isBlockedTrackerHost(reqUri.host)) {
                        return WebResourceResponse(
                            "application/javascript",
                            "UTF-8",
                            ByteArrayInputStream(ByteArray(0))
                        )
                    }
                    return super.shouldInterceptRequest(view, request)
                }

                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val targetUrl = request?.url?.toString() ?: return false
                    if (targetUrl.startsWith("javascript:", ignoreCase = true)) return false

                    // Never hijack sub-frame / iframe widget navigations (e.g. Wikidot [[html]] or styleFrame)
                    if (request?.isForMainFrame == false) return false

                    // Allow Wikidot authentication, forum, AJAX & popup flows inside Original WebView directly
                    if (activeMode == ActiveRenderMode.ORIGINAL &&
                        (targetUrl.contains("wikidot.com/default--flow", ignoreCase = true) ||
                            targetUrl.contains("wikidot.com/forum", ignoreCase = true) ||
                            targetUrl.contains("wdfiles.com/local--", ignoreCase = true))
                    ) {
                        return false
                    }

                    val detected = ScpHtmlParser.detectSiteFromUrl(targetUrl, settings)
                    if (detected != null && !detected.second.startsWith("local--files/")) {
                        val baseSlug = slug.substringBefore('/')
                        val nextSlug = detected.second
                        val nextBase = nextSlug.substringBefore('/')

                        // Intercept /system:page-tags/tag/<tag> links cleanly into native Tag Search
                        val clickedTag = ScpHtmlParser.extractTagFromPageTagsSlug(nextSlug)
                        if (clickedTag != null) {
                            onOpenInternalArticle(detected.first, nextSlug)
                            return true
                        }

                        // Keep multi-iteration, ListPages pagination, interactive /html/, and fragment sub-routes inside live Original WebView
                        if (activeMode == ActiveRenderMode.ORIGINAL &&
                            detected.first == site &&
                            (nextSlug == slug || nextBase == baseSlug ||
                                nextSlug.contains("/offset/") ||
                                nextSlug.contains("/p/") ||
                                nextSlug.contains("/html/") ||
                                nextSlug.contains("/norender/") ||
                                nextSlug.contains("/noredirect/") ||
                                nextSlug.startsWith("fragment:"))
                        ) {
                            return false
                        }

                        if (activeMode == ActiveRenderMode.CLEAN) {
                            onOpenInternalArticle(detected.first, nextSlug)
                            return true
                        }
                        if (detected.first != site || nextSlug != slug) {
                            onOpenInternalArticle(detected.first, nextSlug)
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

                override fun onPageStarted(view: WebView?, startedUrl: String?, favicon: Bitmap?) {
                    super.onPageStarted(view, startedUrl, favicon)
                    if (!startedUrl.isNullOrBlank() && startedUrl != "about:blank") {
                        onWebErrorChange(null)
                        failedIframeErrors.clear()
                        bridgeHolder.value?.onResetJsSuppression?.invoke()
                        if (activeMode == ActiveRenderMode.ORIGINAL) {
                            val detected = ScpHtmlParser.detectSiteFromUrl(startedUrl, settings)
                            if (detected != null && detected.first == site && !detected.second.startsWith("local--")) {
                                onLiveSubRouteChanged(startedUrl, detected.second)
                            }
                        }
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    val failingUrl = request?.url?.toString().orEmpty()
                    if (failingUrl.isBlank() || failingUrl == "about:blank") return
                    val code = error?.errorCode ?: -1
                    val desc = error?.description?.toString().orEmpty()

                    if (request?.isForMainFrame == true) {
                        if (activeMode == ActiveRenderMode.ORIGINAL) {
                            onWebErrorChange(
                                WikidotErrorInfo(
                                    errorCode = code,
                                    rawDescription = desc,
                                    failingUrl = failingUrl
                                )
                            )
                        }
                    } else if (view != null && activeMode == ActiveRenderMode.ORIGINAL) {
                        // Ignore aborted redirects, blocked ad trackers, and static assets (images/CSS/JS/fonts)
                        // so unrelated subresource errors never falsely isolate healthy interactive iframes.
                        val isAborted = desc.contains("ERR_ABORTED", ignoreCase = true) ||
                            code == WebViewClient.ERROR_UNKNOWN
                        if (!isAborted &&
                            !isBlockedTrackerHost(request?.url?.host) &&
                            !isLikelyNonHtmlAssetUrl(failingUrl)
                        ) {
                            failedIframeErrors[failingUrl] = desc
                            view.evaluateJavascript(
                                OriginalWebViewInjector.buildIsolateFailedIframeScript(failingUrl, desc),
                                null
                            )
                        }
                    }
                }

                override fun onPageCommitVisible(view: WebView?, committedUrl: String?) {
                    super.onPageCommitVisible(view, committedUrl)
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
                }

                override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                    super.onPageFinished(view, finishedUrl)
                    onProgressChanged(100)
                    if (view != null && activeMode == ActiveRenderMode.ORIGINAL) {
                        val script = OriginalWebViewInjector.buildEnhancementScript(
                            isDarkTheme = isDark,
                            smartDarkAdapt = settings.originalSmartDarkAdapt,
                            simplifyChrome = settings.originalSimplifyChrome,
                            fontSizeSp = settings.fontSizeSp,
                            lineHeight = settings.lineHeight
                        )
                        view.evaluateJavascript(script, null)
                        failedIframeErrors.forEach { (badIframe, errDesc) ->
                            view.evaluateJavascript(
                                OriginalWebViewInjector.buildIsolateFailedIframeScript(badIframe, errDesc),
                                null
                            )
                        }
                        view.postDelayed({
                            view.evaluateJavascript(script, null)
                        }, 450L)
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
    val onOpenComments: () -> Unit,
    val onTagClick: (String) -> Unit,
    val onLivePageMeta: (String, String, Boolean, String, String) -> Unit,
    val onScrollProgress: (Float) -> Unit,
    val onOpenExternalUrl: (String) -> Unit,
    val onShowJsDialog: (JsDialogRequest) -> Unit,
    val onResetJsSuppression: () -> Unit,
    val onOpenPopupWebView: (WebView, String) -> Unit,
    val onUpdatePopupMeta: (String, String) -> Unit,
    val onClosePopupWebView: (WebView?) -> Unit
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
            .padding(horizontal = 7.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(15.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            softWrap = false,
            color = tint
        )
    }
}

@Composable
private fun CompactIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(3.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(18.dp))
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
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(34.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(palette.bgInput)
                .border(1.dp, palette.border, RoundedCornerShape(4.dp))
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text("页内检索...", style = MaterialTheme.typography.bodySmall, color = palette.inkMuted)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                cursorBrush = SolidColor(palette.crimson),
                textStyle = MaterialTheme.typography.bodySmall.copy(color = palette.inkPrimary),
                modifier = Modifier.fillMaxWidth()
            )
        }
        CompactIconAction(Icons.Default.KeyboardArrowUp, "上一个", palette.inkPrimary, onPrev)
        CompactIconAction(Icons.Default.KeyboardArrowDown, "下一个", palette.inkPrimary, onNext)
        Text(
            text = "关闭",
            style = MaterialTheme.typography.labelMedium,
            color = palette.crimson,
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .clickable(onClick = onClose)
                .padding(horizontal = 6.dp, vertical = 6.dp)
        )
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
                        Text("原版深色模式智能适配", style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
                        val hint = if (state.pageAlreadyDark) {
                            "当前条目自身为暗色主题，已自动保留作者原始色彩"
                        } else {
                            "无滤镜动态深色渲染：亮色页面自动转深并保留图片原色与透明图可见性"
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

@Composable
private fun CommentsSheetContent(
    state: ReaderUiState,
    onRefresh: () -> Unit,
    onSelectPage: (Int) -> Unit,
    onOpenInOriginalWeb: () -> Unit,
    onOpenInBrowser: () -> Unit
) {
    val palette = LocalScpPalette.current
    val page = state.commentsPage
    val totalCount = state.commentCount ?: page?.totalCount

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = totalCount?.let { "文档讨论区 ($it)" } ?: "文档讨论区",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
                Text(
                    text = page?.let { "第 ${it.currentPage} / ${it.totalPages} 页 · Wikidot 实时讨论串" }
                        ?: "Wikidot 实时讨论串（支持切换原版发帖回复）",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenInOriginalWeb,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, palette.crimson),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "原版回复",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.crimson
                    )
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "刷新评论", tint = palette.inkSecondary)
                }
            }
        }

        HorizontalDivider(color = palette.border)

        when {
            state.commentsLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = palette.crimson,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "正在拉取 Wikidot 讨论串...",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkSecondary
                        )
                    }
                }
            }

            state.commentsError != null -> {
                DossierMessageBox(
                    title = "无法加载评论区",
                    message = state.commentsError,
                    primaryLabel = "重试加载",
                    onPrimaryClick = onRefresh,
                    secondaryLabel = "前往原版页面",
                    onSecondaryClick = onOpenInOriginalWeb
                )
            }

            page == null || page.comments.isEmpty() -> {
                DossierMessageBox(
                    title = "暂无评论内容",
                    message = "该页暂无公开回复，你可以前往原版讨论区查看或发表首条评论。",
                    primaryLabel = "打开原版讨论区",
                    onPrimaryClick = onOpenInOriginalWeb,
                    secondaryLabel = "浏览器打开",
                    onSecondaryClick = onOpenInBrowser
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(440.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(page.comments, key = { it.id }) { comment ->
                        ForumCommentCard(comment = comment)
                    }
                }

                if (page.totalPages > 1) {
                    HorizontalDivider(color = palette.border)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(
                            onClick = { onSelectPage((page.currentPage - 1).coerceAtLeast(1)) },
                            enabled = page.currentPage > 1 && !state.commentsLoading,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, palette.borderStrong),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("上一页", style = MaterialTheme.typography.labelMedium, color = palette.inkPrimary)
                        }
                        Text(
                            text = "第 ${page.currentPage} / ${page.totalPages} 页",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = palette.inkSecondary
                        )
                        Button(
                            onClick = { onSelectPage((page.currentPage + 1).coerceAtMost(page.totalPages)) },
                            enabled = page.currentPage < page.totalPages && !state.commentsLoading,
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.crimson),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("下一页", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForumCommentCard(comment: ForumComment) {
    val palette = LocalScpPalette.current
    val indentDp = (comment.depth.coerceIn(0, 3) * 12).dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentDp)
    ) {
        if (comment.depth > 0) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(24.dp)
                    .padding(top = 6.dp)
                    .background(palette.crimson.copy(alpha = 0.5f))
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Surface(
            modifier = Modifier.weight(1f),
            color = palette.bgApp,
            shape = RoundedCornerShape(4.dp),
            border = BorderStroke(1.dp, palette.border)
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!comment.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = comment.avatarUrl,
                            contentDescription = null,
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .border(1.dp, palette.border, CircleShape)
                        )
                    } else {
                        Icon(
                            Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = palette.inkMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = comment.author,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (comment.timestamp.isNotBlank()) {
                        Text(
                            text = comment.timestamp,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                            maxLines = 1
                        )
                    }
                }
                if (comment.title.isNotBlank() && !comment.title.startsWith("Re:", ignoreCase = true)) {
                    Text(
                        text = comment.title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.crimson
                    )
                }
                SelectionContainer {
                    Text(
                        text = comment.bodyText,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkPrimary
                    )
                }
            }
        }
    }
}
