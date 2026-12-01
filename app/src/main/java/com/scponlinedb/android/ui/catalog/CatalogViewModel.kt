package com.scponlinedb.android.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.scponlinedb.android.data.cache.OfflineCacheManager
import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.data.model.BatchDownloadState
import com.scponlinedb.android.data.model.BranchRegistry
import com.scponlinedb.android.data.model.CatalogEntry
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

data class CatalogUiState(
    val selectedSeriesSlug: String = "scp-series",
    val seriesTitle: String = "",
    val entries: List<CatalogEntry> = emptyList(),
    val filterQuery: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val batchCount: Int = 50,
    val batchSkipCached: Boolean = true,
    val batchDownloadImages: Boolean = false
)

class CatalogViewModel(
    private val repository: ScpRepository,
    private val cacheManager: OfflineCacheManager,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val batchState: StateFlow<BatchDownloadState> = cacheManager.batchState

    private val _uiState = MutableStateFlow(CatalogUiState())
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            settings
                .map { it.activeSite }
                .distinctUntilChanged()
                .collect { site ->
                    val defaultSlug = BranchRegistry.get(site).series.firstOrNull()?.slug ?: "scp-series"
                    _uiState.update { it.copy(selectedSeriesSlug = defaultSlug, filterQuery = "") }
                    loadSeries(site, defaultSlug, forceRefresh = false)
                }
        }
    }

    fun selectSeries(slug: String) {
        _uiState.update { it.copy(selectedSeriesSlug = slug, filterQuery = "") }
        loadSeries(settings.value.activeSite, slug, forceRefresh = false)
    }

    fun refreshSeries() {
        loadSeries(settings.value.activeSite, _uiState.value.selectedSeriesSlug, forceRefresh = true)
    }

    fun switchBranch(siteId: String) {
        viewModelScope.launch { settingsRepository.setActiveSite(siteId) }
    }

    fun onFilterChange(query: String) {
        _uiState.update { it.copy(filterQuery = query) }
    }

    fun setBatchCount(count: Int) {
        _uiState.update { it.copy(batchCount = count) }
    }

    fun setBatchSkipCached(skip: Boolean) {
        _uiState.update { it.copy(batchSkipCached = skip) }
    }

    fun setBatchDownloadImages(downloadImages: Boolean) {
        _uiState.update { it.copy(batchDownloadImages = downloadImages) }
    }

    fun startBatchDownload() {
        val st = _uiState.value
        val curSettings = settings.value
        cacheManager.startBatchDownload(
            site = curSettings.activeSite,
            seriesSlug = st.selectedSeriesSlug,
            entries = st.entries,
            limit = st.batchCount,
            skipCached = st.batchSkipCached,
            downloadImages = st.batchDownloadImages,
            settings = curSettings
        )
    }

    fun cancelBatchDownload() {
        cacheManager.cancelBatchDownload()
    }

    private fun loadSeries(site: String, seriesSlug: String, forceRefresh: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                val catalog = repository.loadSeriesCatalog(site, seriesSlug, forceRefresh = forceRefresh)
                _uiState.update {
                    it.copy(
                        seriesTitle = catalog.title,
                        entries = catalog.items,
                        loading = false,
                        error = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        error = e.message ?: "系列目录加载失败"
                    )
                }
            }
        }
    }

    class Factory(
        private val repository: ScpRepository,
        private val cacheManager: OfflineCacheManager,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CatalogViewModel(repository, cacheManager, settingsRepository) as T
        }
    }
}
