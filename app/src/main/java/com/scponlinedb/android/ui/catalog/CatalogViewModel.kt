package com.scponlinedb.android.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.scponlinedb.android.data.cache.OfflineCacheManager
import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.data.model.BatchDownloadState
import com.scponlinedb.android.data.model.CatalogEntry
import com.scponlinedb.android.data.model.OriginBranch
import com.scponlinedb.android.data.model.SeriesDefinition
import com.scponlinedb.android.data.model.SiteRegistry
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

data class CatalogRangeBucket(
    val start: Int,
    val end: Int,
    val label: String
)

data class CatalogUiState(
    val selectedOrigin: OriginBranch = OriginBranch.MAIN,
    val selectedSeries: SeriesDefinition = SiteRegistry.ZH_CN.series.first(),
    val seriesTitle: String = "",
    val entries: List<CatalogEntry> = emptyList(),
    val selectedRangeStart: Int? = null,
    val filterQuery: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val batchCount: Int = 50,
    val batchSkipCached: Boolean = true,
    val batchDownloadImages: Boolean = false
)

object CatalogRangeHelper {
    private val CODE_NUMBER_REGEX = Regex("""(\d{1,5})""")

    fun extractNumber(entry: CatalogEntry): Int? {
        val m = CODE_NUMBER_REGEX.find(entry.code) ?: CODE_NUMBER_REGEX.find(entry.slug) ?: return null
        return m.groupValues[1].toIntOrNull()
    }

    fun buildBuckets(entries: List<CatalogEntry>): List<CatalogRangeBucket> {
        val starts = entries.mapNotNull { extractNumber(it)?.let { n -> (n / 100) * 100 } }
            .distinct()
            .sorted()
        if (starts.size <= 1) return emptyList()
        return starts.map { s ->
            val e = s + 99
            val startLabel = if (s == 0) "001" else s.toString().padStart(3, '0')
            val endLabel = e.toString().padStart(3, '0')
            CatalogRangeBucket(start = s, end = e, label = "$startLabel-$endLabel")
        }
    }

    fun matchesBucket(entry: CatalogEntry, rangeStart: Int?): Boolean {
        if (rangeStart == null) return true
        val num = extractNumber(entry) ?: return false
        return num in rangeStart..(rangeStart + 99)
    }
}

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
                .collect { siteId ->
                    val site = SiteRegistry.get(siteId)
                    val firstSeries = site.series.first()
                    _uiState.update {
                        it.copy(
                            selectedOrigin = firstSeries.originBranch,
                            selectedSeries = firstSeries,
                            selectedRangeStart = null,
                            filterQuery = ""
                        )
                    }
                    loadSeries(site.id, firstSeries, forceRefresh = false)
                }
        }
    }

    fun selectOriginBranch(origin: OriginBranch) {
        val site = SiteRegistry.get(settings.value.activeSite)
        val firstInOrigin = site.series.firstOrNull { it.originBranch == origin } ?: return
        _uiState.update {
            it.copy(
                selectedOrigin = origin,
                selectedSeries = firstInOrigin,
                selectedRangeStart = null,
                filterQuery = ""
            )
        }
        loadSeries(site.id, firstInOrigin, forceRefresh = false)
    }

    fun selectSeries(series: SeriesDefinition) {
        _uiState.update {
            it.copy(
                selectedOrigin = series.originBranch,
                selectedSeries = series,
                selectedRangeStart = null,
                filterQuery = ""
            )
        }
        loadSeries(settings.value.activeSite, series, forceRefresh = false)
    }

    fun selectRangeBucket(rangeStart: Int?) {
        _uiState.update { it.copy(selectedRangeStart = rangeStart) }
    }

    fun refreshSeries() {
        loadSeries(settings.value.activeSite, _uiState.value.selectedSeries, forceRefresh = true)
    }

    fun switchSite(siteId: String) {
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
            seriesSlug = st.selectedSeries.slug,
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

    private fun loadSeries(siteId: String, series: SeriesDefinition, forceRefresh: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                val catalog = repository.loadSeriesCatalog(siteId, series.slug, forceRefresh = forceRefresh)
                val filteredByOrigin = if (series.filterOrigin != null) {
                    catalog.items.filter { it.originBranch == series.filterOrigin }
                } else {
                    catalog.items
                }
                _uiState.update {
                    it.copy(
                        seriesTitle = catalog.title,
                        entries = filteredByOrigin,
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
