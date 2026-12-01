package com.scponlinedb.android.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.data.model.SearchPageItem
import com.scponlinedb.android.data.model.SiteTagInfo
import com.scponlinedb.android.data.model.SmartQueryIntent
import com.scponlinedb.android.data.model.WikidotAuthState
import com.scponlinedb.android.data.network.ScpHtmlParser
import com.scponlinedb.android.data.network.WikidotAuthManager
import com.scponlinedb.android.data.prefs.SettingsRepository
import com.scponlinedb.android.data.repository.ScpRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val queryInput: String = "",
    val activeTags: List<String> = emptyList(),
    val searchResults: List<SearchPageItem>? = null,
    val searching: Boolean = false,
    val searchError: String? = null,
    val discoverSort: String = "RATING",
    val discoverItems: List<SearchPageItem> = emptyList(),
    val discoverLoading: Boolean = false,
    val discoverError: String? = null,
    val rollingRandom: Boolean = false,
    val siteTags: List<SiteTagInfo> = emptyList(),
    val siteTagsSite: String = "",
    val siteTagsLoading: Boolean = false,
    val siteTagsError: String? = null
) {
    val activeTag: String? get() = activeTags.firstOrNull()
}

class HomeViewModel(
    private val repository: ScpRepository,
    private val settingsRepository: SettingsRepository,
    private val authManager: WikidotAuthManager
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val authState: StateFlow<WikidotAuthState> = authManager.authState

    fun refreshAuthStatus() {
        viewModelScope.launch {
            authManager.checkAuthStatus(force = true)
        }
    }

    fun logoutWikidot() {
        authManager.logout()
    }

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var discoverJob: Job? = null
    private var searchJob: Job? = null
    private var tagCloudJob: Job? = null

    init {
        viewModelScope.launch {
            settings
                .map { it.activeSite }
                .distinctUntilChanged()
                .collect { site ->
                    loadDiscover(site = site, sortKey = _uiState.value.discoverSort)
                }
        }
    }

    fun onQueryChange(value: String) {
        _uiState.update { it.copy(queryInput = value) }
        if (value.isBlank() && _uiState.value.activeTags.isEmpty()) {
            _uiState.update { it.copy(searchResults = null, searchError = null) }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                queryInput = "",
                activeTags = emptyList(),
                searchResults = null,
                searching = false,
                searchError = null
            )
        }
    }

    fun switchBranch(siteId: String) {
        viewModelScope.launch {
            settingsRepository.setActiveSite(siteId)
            clearSearch()
        }
    }

    fun submitQuery(onOpenArticle: (site: String, slug: String) -> Unit) {
        val currentSettings = settings.value
        val intent = ScpHtmlParser.resolveSmartQuery(
            input = _uiState.value.queryInput,
            activeSite = currentSettings.activeSite,
            settings = currentSettings
        )
        when (intent) {
            is SmartQueryIntent.OpenArticle -> {
                onOpenArticle(intent.site, intent.slug)
            }

            is SmartQueryIntent.SearchTags -> {
                searchByTags(intent.site, intent.tags)
            }

            is SmartQueryIntent.SearchKeyword -> {
                if (intent.keyword.isBlank()) return
                executeKeywordSearch(intent.site, intent.keyword)
            }
        }
    }

    private fun executeKeywordSearch(site: String, keyword: String) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeTags = emptyList(),
                    searching = true,
                    searchError = null
                )
            }
            try {
                val results = repository.searchPages(site, keyword)
                _uiState.update {
                    it.copy(searchResults = results, searching = false, searchError = null)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        searchResults = emptyList(),
                        searching = false,
                        searchError = e.message ?: "检索请求失败"
                    )
                }
            }
        }
    }

    fun searchByTag(site: String, tag: String) {
        searchByTags(site, listOf(tag))
    }

    fun searchByTags(site: String, tags: List<String>) {
        val cleanTags = tags.map { it.trim().trimStart('#').lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(6)
        if (cleanTags.isEmpty()) {
            clearSearch()
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    queryInput = cleanTags.joinToString(" ") { t -> "#$t" },
                    activeTags = cleanTags,
                    searching = true,
                    searchError = null
                )
            }
            try {
                val results = repository.searchByTags(site, cleanTags, limit = 35)
                _uiState.update {
                    it.copy(searchResults = results, searching = false, searchError = null)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        searchResults = emptyList(),
                        searching = false,
                        searchError = e.message ?: "标签检索失败"
                    )
                }
            }
        }
    }

    fun removeActiveTag(tag: String) {
        val remaining = _uiState.value.activeTags.filterNot { it.equals(tag, ignoreCase = true) }
        if (remaining.isEmpty()) {
            clearSearch()
        } else {
            searchByTags(settings.value.activeSite, remaining)
        }
    }

    fun loadSiteTags(forceRefresh: Boolean = false) {
        val site = settings.value.activeSite
        val st = _uiState.value
        if (!forceRefresh && st.siteTagsSite == site && st.siteTags.isNotEmpty()) return
        tagCloudJob?.cancel()
        tagCloudJob = viewModelScope.launch {
            _uiState.update { it.copy(siteTagsLoading = true, siteTagsError = null) }
            try {
                val list = repository.loadSiteTagCloud(site, forceRefresh = forceRefresh)
                _uiState.update {
                    it.copy(
                        siteTags = list,
                        siteTagsSite = site,
                        siteTagsLoading = false,
                        siteTagsError = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        siteTagsLoading = false,
                        siteTagsError = e.message ?: "站点标签云拉取失败"
                    )
                }
            }
        }
    }

    fun setDiscoverSort(sortKey: String) {
        if (_uiState.value.discoverSort == sortKey && _uiState.value.discoverItems.isNotEmpty()) return
        _uiState.update { it.copy(discoverSort = sortKey) }
        loadDiscover(settings.value.activeSite, sortKey)
    }

    fun loadDiscover(site: String = settings.value.activeSite, sortKey: String = _uiState.value.discoverSort) {
        discoverJob?.cancel()
        discoverJob = viewModelScope.launch {
            _uiState.update { it.copy(discoverLoading = true, discoverError = null) }
            try {
                val items = repository.getDiscoverPages(site = site, sortKey = sortKey, tag = "scp", limit = 20)
                _uiState.update {
                    it.copy(discoverItems = items, discoverLoading = false, discoverError = null)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        discoverLoading = false,
                        discoverError = e.message ?: "Crom 发现榜单加载失败"
                    )
                }
            }
        }
    }

    fun rollRandom(category: String, onOpenArticle: (site: String, slug: String) -> Unit) {
        if (_uiState.value.rollingRandom) return
        viewModelScope.launch {
            _uiState.update { it.copy(rollingRandom = true) }
            try {
                val page = repository.getRandomPage(settings.value.activeSite, category)
                onOpenArticle(page.site, page.slug)
            } finally {
                _uiState.update { it.copy(rollingRandom = false) }
            }
        }
    }

    class Factory(
        private val repository: ScpRepository,
        private val settingsRepository: SettingsRepository,
        private val authManager: WikidotAuthManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository, settingsRepository, authManager) as T
        }
    }
}
