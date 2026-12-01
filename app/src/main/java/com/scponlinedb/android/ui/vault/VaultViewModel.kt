package com.scponlinedb.android.ui.vault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.scponlinedb.android.data.cache.OfflineCacheManager
import com.scponlinedb.android.data.db.CacheStats
import com.scponlinedb.android.data.db.CachedArticleSummary
import com.scponlinedb.android.data.db.FavoriteEntity
import com.scponlinedb.android.data.db.HistoryEntity
import com.scponlinedb.android.data.repository.ScpRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class VaultViewModel(
    private val repository: ScpRepository,
    private val cacheManager: OfflineCacheManager
) : ViewModel() {

    private val _offlineQuery = MutableStateFlow("")
    val offlineQuery: StateFlow<String> = _offlineQuery.asStateFlow()

    val cachedArticles: StateFlow<List<CachedArticleSummary>> = _offlineQuery
        .flatMapLatest { q -> cacheManager.observeSummaries(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cacheStats: StateFlow<CacheStats> = cacheManager.observeStats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CacheStats(0, 0L))

    val favorites: StateFlow<List<FavoriteEntity>> = repository.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<HistoryEntity>> = repository.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onOfflineQueryChange(q: String) {
        _offlineQuery.value = q
    }

    fun deleteCached(site: String, slug: String) {
        viewModelScope.launch { repository.deleteArticleOffline(site, slug) }
    }

    fun removeFavorite(site: String, slug: String) {
        viewModelScope.launch { repository.removeFavorite(site, slug) }
    }

    fun deleteHistoryItem(site: String, slug: String) {
        viewModelScope.launch { repository.deleteHistoryItem(site, slug) }
    }

    fun clearHistory() {
        viewModelScope.launch { repository.clearHistory() }
    }

    class Factory(
        private val repository: ScpRepository,
        private val cacheManager: OfflineCacheManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VaultViewModel(repository, cacheManager) as T
        }
    }
}
