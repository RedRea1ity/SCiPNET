package com.scponlinedb.android.ui.vault

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.scponlinedb.android.data.cache.OfflineCacheManager
import com.scponlinedb.android.data.db.CacheStats
import com.scponlinedb.android.data.db.CachedArticleSummary
import com.scponlinedb.android.data.db.FavoriteEntity
import com.scponlinedb.android.data.db.HistoryEntity
import com.scponlinedb.android.data.importer.FavoriteImporter
import com.scponlinedb.android.data.repository.ScpRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class VaultViewModel(
    private val repository: ScpRepository,
    private val cacheManager: OfflineCacheManager
) : ViewModel() {

    private val _offlineQuery = MutableStateFlow("")
    val offlineQuery: StateFlow<String> = _offlineQuery.asStateFlow()

    private val _statusNotice = MutableStateFlow<String?>(null)
    val statusNotice: StateFlow<String?> = _statusNotice.asStateFlow()

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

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

    fun importFavoritesFromUri(context: Context, uri: Uri) {
        if (_importing.value) return
        val appContext = context.applicationContext
        viewModelScope.launch {
            _importing.value = true
            try {
                val settings = repository.currentSettings()
                val (format, items) = withContext(Dispatchers.IO) {
                    FavoriteImporter.importFromUri(appContext, uri, settings)
                }
                if (items.isEmpty()) {
                    _statusNotice.value = "未能从文件中识别出收藏记录（请确认选择的是叶lf 19版 .db/.zip 或 JSON/文本备份）"
                } else {
                    val result = repository.importFavorites(format, items)
                    _statusNotice.value = "已从${result.sourceFormat}导入 ${result.totalParsed} 条（新增 ${result.addedCount}，去重合并 ${result.updatedCount}）"
                }
            } catch (e: Exception) {
                _statusNotice.value = "导入失败：${e.message ?: e.javaClass.simpleName}"
            } finally {
                _importing.value = false
            }
        }
    }

    fun importFavoritesFromText(rawText: String) {
        if (_importing.value) return
        viewModelScope.launch {
            _importing.value = true
            try {
                val settings = repository.currentSettings()
                val items = withContext(Dispatchers.IO) {
                    FavoriteImporter.parsePlainText(rawText, settings)
                }
                if (items.isEmpty()) {
                    _statusNotice.value = "未识别到有效的 SCP 编号、链接或 JSON 收藏条目"
                } else {
                    val result = repository.importFavorites("文本粘贴", items)
                    _statusNotice.value = "已导入 ${result.totalParsed} 条收藏（新增 ${result.addedCount}，去重合并 ${result.updatedCount}）"
                }
            } catch (e: Exception) {
                _statusNotice.value = "文本解析失败：${e.message}"
            } finally {
                _importing.value = false
            }
        }
    }

    fun exportFavoritesToUri(context: Context, uri: Uri) {
        val list = favorites.value
        if (list.isEmpty()) {
            _statusNotice.value = "收藏夹为空，暂无可导出数据"
            return
        }
        val appContext = context.applicationContext
        viewModelScope.launch {
            try {
                val jsonText = withContext(Dispatchers.IO) {
                    val payload = FavoriteImporter.exportFavoritesJson(list)
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("无法写入目标文件")
                    payload
                }
                if (jsonText.isNotEmpty()) {
                    _statusNotice.value = "已导出 ${list.size} 条收藏备份（JSON）"
                }
            } catch (e: Exception) {
                _statusNotice.value = "导出失败：${e.message}"
            }
        }
    }

    fun consumeNotice() {
        _statusNotice.value = null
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
