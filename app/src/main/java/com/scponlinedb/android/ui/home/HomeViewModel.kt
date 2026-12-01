package com.scponlinedb.android.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.data.model.SearchPageItem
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
    val activeTag: String? = null,
    val searchResults: List<SearchPageItem>? = null,
    val searching: Boolean = false,
    val searchError: String? = null,
    val discoverSort: String = "RATING",
    val discoverItems: List<SearchPageItem> = emptyList(),
    val discoverLoading: Boolean = false,
    val discoverError: String? = null,
    val rollingRandom: Boolean = false
)

class HomeViewModel(
    private val repository: ScpRepository,
    private val settingsRepository: SettingsRepository,
    authManager: WikidotAuthManager
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val authState: StateFlow<WikidotAuthState> = authManager.authState

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var discoverJob: Job? = null
    private var searchJob: Job? = null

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
        if (value.isBlank() && _uiState.value.activeTag == null) {
            _uiState.update { it.copy(searchResults = null, searchError = null) }
        }
    }

    fun clearSearch() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                queryInput = "",
                activeTag = null,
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
                    activeTag = null,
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
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    queryInput = "#$tag",
                    activeTag = tag,
                    searching = true,
                    searchError = null
                )
            }
            try {
                val results = repository.searchByTag(site, tag, limit = 30)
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
