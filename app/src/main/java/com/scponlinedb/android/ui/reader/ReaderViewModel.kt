package com.scponlinedb.android.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.scponlinedb.android.data.model.ActiveRenderMode
import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.data.model.ForumThreadPage
import com.scponlinedb.android.data.model.OriginBranch
import com.scponlinedb.android.data.model.ReadingEnginePreference
import com.scponlinedb.android.data.model.ScpArticle
import com.scponlinedb.android.data.model.SiteRegistry
import com.scponlinedb.android.data.network.ScpHtmlParser
import com.scponlinedb.android.data.prefs.SettingsRepository
import com.scponlinedb.android.data.repository.ScpRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReaderUiState(
    val site: String = SiteRegistry.ZH_CN.id,
    val slug: String = "scp-173",
    val url: String = "",
    val loadVersion: Int = 0,
    val title: String = "",
    val rating: Int? = null,
    val article: ScpArticle? = null,
    val activeMode: ActiveRenderMode = ActiveRenderMode.ORIGINAL,
    val loading: Boolean = true,
    val cachingInProgress: Boolean = false,
    val error: String? = null,
    val isFavorite: Boolean = false,
    val isCached: Boolean = false,
    val pageAlreadyDark: Boolean = false,
    val savedScrollRatio: Float = 0f,
    val collapsiblesExpanded: Boolean = false,
    val discussionUrl: String? = null,
    val commentCount: Int? = null,
    val commentsVisible: Boolean = false,
    val commentsLoading: Boolean = false,
    val commentsError: String? = null,
    val commentsPage: ForumThreadPage? = null,
    val snackbarMessage: String? = null
) {
    val originBranch: OriginBranch
        get() = OriginBranch.detectFromSlug(slug, site)
}

class ReaderViewModel(
    initialSite: String,
    initialSlug: String,
    private val repository: ScpRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _uiState = MutableStateFlow(
        ReaderUiState(
            site = SiteRegistry.normalizeSiteId(initialSite),
            slug = ScpHtmlParser.normalizeSlug(initialSlug),
            title = initialSlug.uppercase()
        )
    )
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var favoriteJob: Job? = null
    private var loadJob: Job? = null
    private var commentsJob: Job? = null
    @Volatile
    private var userOverrodeMode: Boolean = false

    companion object {
        private val INSTANT_ORIGINAL_SLUGS = setOf(
            "scp-001",
            "scp-cn-001",
            "scp-001-jp",
            "canon-hub",
            "canon-hub-cn",
            "tag-search",
            "system:page-tags",
            "system:page-tags-list"
        )
    }

    init {
        openArticle(initialSite, initialSlug)
    }

    fun openArticle(
        site: String,
        slug: String,
        forceOnline: Boolean = false,
        overrideMode: ActiveRenderMode? = null
    ) {
        val targetSite = SiteRegistry.normalizeSiteId(site)
        val cleanSlug = ScpHtmlParser.normalizeSlug(slug)
        val curSettings = settings.value
        val targetUrl = "${curSettings.baseUrlFor(targetSite)}/$cleanSlug"
        val baseSlug = cleanSlug.substringBefore('/')
        val preferInstantOriginal = overrideMode == null &&
            curSettings.readingEngine == ReadingEnginePreference.SMART_AUTO &&
            INSTANT_ORIGINAL_SLUGS.contains(baseSlug)

        userOverrodeMode = overrideMode != null
        observeFavoriteState(targetSite, cleanSlug)

        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val savedRatio = repository.getSavedScrollRatio(targetSite, cleanSlug)
            val initialMode = overrideMode ?: when {
                curSettings.readingEngine == ReadingEnginePreference.ORIGINAL_CSS -> ActiveRenderMode.ORIGINAL
                curSettings.readingEngine == ReadingEnginePreference.CLEAN_READER -> ActiveRenderMode.CLEAN
                preferInstantOriginal -> ActiveRenderMode.ORIGINAL
                else -> ActiveRenderMode.CLEAN
            }

            _uiState.update {
                it.copy(
                    site = targetSite,
                    slug = cleanSlug,
                    url = targetUrl,
                    loadVersion = it.loadVersion + 1,
                    title = cleanSlug.uppercase(),
                    rating = null,
                    article = null,
                    activeMode = initialMode,
                    loading = initialMode == ActiveRenderMode.CLEAN,
                    error = null,
                    pageAlreadyDark = false,
                    savedScrollRatio = savedRatio,
                    collapsiblesExpanded = false,
                    discussionUrl = null,
                    commentCount = null,
                    commentsVisible = false,
                    commentsLoading = false,
                    commentsError = null,
                    commentsPage = null
                )
            }

            try {
                val article = repository.loadArticle(
                    site = targetSite,
                    slug = cleanSlug,
                    forceOnline = forceOnline,
                    preferCache = !forceOnline
                )
                val resolvedMode = when {
                    userOverrodeMode -> _uiState.value.activeMode
                    overrideMode != null -> overrideMode
                    curSettings.readingEngine == ReadingEnginePreference.ORIGINAL_CSS -> ActiveRenderMode.ORIGINAL
                    curSettings.readingEngine == ReadingEnginePreference.CLEAN_READER -> ActiveRenderMode.CLEAN
                    preferInstantOriginal || article.hasComplexCss -> ActiveRenderMode.ORIGINAL
                    else -> ActiveRenderMode.CLEAN
                }
                _uiState.update { st ->
                    val liveNavigatedAway = st.activeMode == ActiveRenderMode.ORIGINAL && st.slug != cleanSlug
                    st.copy(
                        article = article,
                        url = if (liveNavigatedAway) st.url else article.url,
                        title = if (liveNavigatedAway) st.title else article.title,
                        rating = article.rating ?: st.rating,
                        discussionUrl = if (liveNavigatedAway) st.discussionUrl else (article.discussionUrl ?: st.discussionUrl),
                        commentCount = if (liveNavigatedAway) st.commentCount else (article.commentCount ?: st.commentCount),
                        activeMode = resolvedMode,
                        isCached = article.isCached || article.fromCache,
                        loading = false,
                        error = null,
                        snackbarMessage = when {
                            article.offlineFallback -> "网络不可用，已自动加载离线档案"
                            !userOverrodeMode && !preferInstantOriginal &&
                                curSettings.readingEngine == ReadingEnginePreference.SMART_AUTO &&
                                article.hasComplexCss -> "检测到复杂 CSS 版式，已自动启用原版渲染引擎"
                            else -> null
                        }
                    )
                }
                if (!article.notFound) {
                    repository.recordHistory(
                        site = article.site,
                        slug = article.slug,
                        title = article.title,
                        subtitle = article.excerpt.take(64),
                        rating = article.rating
                    )
                }
            } catch (e: Exception) {
                if (_uiState.value.activeMode == ActiveRenderMode.ORIGINAL ||
                    curSettings.readingEngine == ReadingEnginePreference.ORIGINAL_CSS ||
                    overrideMode == ActiveRenderMode.ORIGINAL ||
                    targetSite == SiteRegistry.RU.id
                ) {
                    _uiState.update {
                        it.copy(
                            activeMode = ActiveRenderMode.ORIGINAL,
                            loading = false,
                            error = null
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            loading = false,
                            error = e.message ?: "文档加载失败"
                        )
                    }
                }
            }
        }
    }

    private fun observeFavoriteState(site: String, slug: String) {
        favoriteJob?.cancel()
        favoriteJob = viewModelScope.launch {
            repository.observeIsFavorite(site, slug).collect { fav ->
                _uiState.update { it.copy(isFavorite = fav) }
            }
        }
    }

    fun switchMode(mode: ActiveRenderMode) {
        userOverrodeMode = true
        val st = _uiState.value
        if (mode == ActiveRenderMode.CLEAN && (st.article == null || st.article.slug != st.slug)) {
            openArticle(st.site, st.slug, overrideMode = ActiveRenderMode.CLEAN)
        } else {
            _uiState.update { it.copy(activeMode = mode, loading = false) }
        }
    }

    fun onLiveSubRouteChanged(liveUrl: String, liveSlug: String) {
        val cleanLive = ScpHtmlParser.normalizeSlug(liveSlug)
        val st = _uiState.value
        if (st.activeMode != ActiveRenderMode.ORIGINAL) return
        if (cleanLive == st.slug && liveUrl == st.url) return
        observeFavoriteState(st.site, cleanLive)
        _uiState.update {
            it.copy(
                slug = cleanLive,
                url = liveUrl.ifBlank { it.url }
            )
        }
    }

    fun switchBranchParallel() {
        val st = _uiState.value
        val target = SiteRegistry.parallelTargetSite(st.site, st.slug)
        openArticle(target.id, st.slug, overrideMode = st.activeMode)
    }

    fun refreshOnline() {
        openArticle(
            site = _uiState.value.site,
            slug = _uiState.value.slug,
            forceOnline = true,
            overrideMode = _uiState.value.activeMode
        )
    }

    fun toggleFavorite() {
        val state = _uiState.value
        viewModelScope.launch {
            val added = repository.toggleFavorite(
                site = state.site,
                slug = state.slug,
                title = state.title.ifBlank { state.slug.uppercase() },
                rating = state.rating
            )
            _uiState.update {
                it.copy(snackbarMessage = if (added) "已加入收藏夹" else "已移出收藏夹")
            }
        }
    }

    fun toggleOfflineCache() {
        val state = _uiState.value
        if (state.cachingInProgress) return
        viewModelScope.launch {
            if (state.isCached) {
                repository.deleteArticleOffline(state.site, state.slug)
                _uiState.update {
                    it.copy(isCached = false, snackbarMessage = "已移除该条目离线缓存")
                }
            } else {
                _uiState.update { it.copy(cachingInProgress = true) }
                try {
                    val target = state.article ?: repository.loadArticle(
                        site = state.site,
                        slug = state.slug,
                        forceOnline = true,
                        preferCache = false
                    )
                    val saved = repository.saveArticleOffline(target, downloadImages = true)
                    _uiState.update {
                        it.copy(
                            article = saved,
                            isCached = true,
                            cachingInProgress = false,
                            snackbarMessage = "已保存至离线档案（含图片本地化）"
                        )
                    }
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            cachingInProgress = false,
                            snackbarMessage = "离线缓存失败: ${e.message}"
                        )
                    }
                }
            }
        }
    }

    fun onLivePageMeta(
        title: String,
        ratingStr: String,
        pageAlreadyDark: Boolean,
        discussionUrl: String = "",
        commentCountStr: String = ""
    ) {
        val parsedRating = ratingStr.toIntOrNull()
        val parsedComments = commentCountStr.toIntOrNull()
        _uiState.update { st ->
            st.copy(
                title = title.ifBlank { st.title },
                rating = parsedRating ?: st.rating,
                pageAlreadyDark = pageAlreadyDark,
                discussionUrl = discussionUrl.takeIf { it.isNotBlank() } ?: st.discussionUrl,
                commentCount = parsedComments ?: st.commentCount
            )
        }
        val st = _uiState.value
        viewModelScope.launch {
            repository.recordHistory(
                site = st.site,
                slug = st.slug,
                title = st.title,
                subtitle = st.article?.excerpt?.take(64).orEmpty(),
                rating = st.rating
            )
        }
    }

    fun openComments() {
        val st = _uiState.value
        _uiState.update { it.copy(commentsVisible = true, commentsError = null) }
        val loaded = st.commentsPage
        if (loaded != null && loaded.threadUrl == st.discussionUrl && loaded.comments.isNotEmpty()) {
            return
        }
        loadCommentsPage(pageNo = 1)
    }

    fun closeComments() {
        _uiState.update { it.copy(commentsVisible = false) }
    }

    fun loadCommentsPage(pageNo: Int = 1) {
        commentsJob?.cancel()
        commentsJob = viewModelScope.launch {
            _uiState.update { it.copy(commentsLoading = true, commentsError = null) }
            try {
                val st = _uiState.value
                var threadUrl = st.discussionUrl ?: st.article?.discussionUrl
                if (threadUrl.isNullOrBlank()) {
                    val fresh = repository.loadArticle(
                        site = st.site,
                        slug = st.slug,
                        forceOnline = true,
                        preferCache = false
                    )
                    threadUrl = fresh.discussionUrl
                    _uiState.update {
                        it.copy(
                            discussionUrl = fresh.discussionUrl ?: it.discussionUrl,
                            commentCount = fresh.commentCount ?: it.commentCount
                        )
                    }
                }
                if (threadUrl.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            commentsLoading = false,
                            commentsError = "该条目暂未发现 Wikidot 讨论串，可在原版渲染模式页面底部点击「讨论」查看或创建。"
                        )
                    }
                    return@launch
                }
                val page = repository.loadForumComments(st.site, threadUrl, pageNo.coerceAtLeast(1))
                _uiState.update {
                    it.copy(
                        commentsLoading = false,
                        commentsError = null,
                        commentsPage = page,
                        commentCount = page.totalCount ?: it.commentCount
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        commentsLoading = false,
                        commentsError = e.message ?: "评论加载失败，请检查网络连接"
                    )
                }
            }
        }
    }

    fun onScrollProgress(ratio: Float) {
        val st = _uiState.value
        viewModelScope.launch {
            repository.updateScrollProgress(st.site, st.slug, ratio)
        }
    }

    fun toggleCollapsiblesExpanded(): Boolean {
        val next = !_uiState.value.collapsiblesExpanded
        _uiState.update { it.copy(collapsiblesExpanded = next) }
        return next
    }

    fun setCollapsiblesExpanded(expanded: Boolean) {
        _uiState.update { it.copy(collapsiblesExpanded = expanded) }
    }

    fun showTransientMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun setFontSize(sizeSp: Int) {
        viewModelScope.launch { settingsRepository.setFontSize(sizeSp) }
    }

    fun setLineHeight(lineHeight: Float) {
        viewModelScope.launch { settingsRepository.setLineHeight(lineHeight) }
    }

    fun setSimplifyChrome(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setOriginalSimplifyChrome(enabled) }
    }

    fun setSmartDarkAdapt(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setOriginalSmartDarkAdapt(enabled) }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    class Factory(
        private val initialSite: String,
        private val initialSlug: String,
        private val repository: ScpRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ReaderViewModel(initialSite, initialSlug, repository, settingsRepository) as T
        }
    }
}
