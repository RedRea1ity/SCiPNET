package com.scponlinedb.android.data.repository

import com.scponlinedb.android.data.cache.OfflineCacheManager
import com.scponlinedb.android.data.db.FavoriteDao
import com.scponlinedb.android.data.db.FavoriteEntity
import com.scponlinedb.android.data.db.HistoryDao
import com.scponlinedb.android.data.db.HistoryEntity
import com.scponlinedb.android.data.db.SeriesCacheDao
import com.scponlinedb.android.data.db.SeriesCacheEntity
import com.scponlinedb.android.data.importer.FavoriteImportResult
import com.scponlinedb.android.data.importer.ImportedFavorite
import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.data.model.CatalogEntry
import com.scponlinedb.android.data.model.ConnectivityResult
import com.scponlinedb.android.data.model.ForumThreadPage
import com.scponlinedb.android.data.model.ScpArticle
import com.scponlinedb.android.data.model.SearchPageItem
import com.scponlinedb.android.data.model.SeriesCatalog
import com.scponlinedb.android.data.model.SiteRegistry
import com.scponlinedb.android.data.model.SiteTagInfo
import com.scponlinedb.android.data.network.ScpApiClient
import com.scponlinedb.android.data.network.ScpHtmlParser
import com.scponlinedb.android.data.prefs.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ScpRepository(
    private val apiClient: ScpApiClient,
    private val cacheManager: OfflineCacheManager,
    private val favoriteDao: FavoriteDao,
    private val historyDao: HistoryDao,
    private val seriesCacheDao: SeriesCacheDao,
    private val settingsRepository: SettingsRepository
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val tagCloudCache = java.util.concurrent.ConcurrentHashMap<String, List<SiteTagInfo>>()

    fun observeFavorites(): Flow<List<FavoriteEntity>> = favoriteDao.observeAll()

    fun observeIsFavorite(site: String, slug: String): Flow<Boolean> =
        favoriteDao.observeIsFavorite(ScpHtmlParser.articleKey(site, slug))

    fun observeHistory(): Flow<List<HistoryEntity>> = historyDao.observeRecent()

    suspend fun getSavedScrollRatio(site: String, slug: String): Float =
        historyDao.getByKey(ScpHtmlParser.articleKey(site, slug))?.scrollRatio ?: 0f

    suspend fun loadArticle(
        site: String,
        slug: String,
        forceOnline: Boolean = false,
        preferCache: Boolean = true
    ): ScpArticle = withContext(Dispatchers.IO) {
        val siteId = SiteRegistry.normalizeSiteId(site)
        val normalizedSlug = ScpHtmlParser.normalizeSlug(slug)
        val cached = cacheManager.getCachedArticle(siteId, normalizedSlug)
        if (!forceOnline && preferCache && cached != null) {
            return@withContext cached
        }

        val settings = settingsRepository.current()
        try {
            val fresh = apiClient.fetchArticle(siteId, normalizedSlug, settings)
            val alreadyCached = cached != null
            if (!fresh.notFound && settings.autoCacheOnRead) {
                return@withContext cacheManager.saveArticle(fresh, downloadImages = true)
            }
            fresh.copy(isCached = alreadyCached)
        } catch (e: Exception) {
            if (cached != null) {
                return@withContext cached.copy(offlineFallback = true)
            }
            throw e
        }
    }

    suspend fun saveArticleOffline(article: ScpArticle, downloadImages: Boolean = true): ScpArticle =
        cacheManager.saveArticle(article, downloadImages = downloadImages)

    suspend fun deleteArticleOffline(site: String, slug: String) =
        cacheManager.deleteCached(SiteRegistry.normalizeSiteId(site), slug)

    suspend fun toggleFavorite(
        site: String,
        slug: String,
        title: String,
        rating: Int?,
        groupName: String = "默认分组",
        note: String = ""
    ): Boolean = withContext(Dispatchers.IO) {
        val siteId = SiteRegistry.normalizeSiteId(site)
        val key = ScpHtmlParser.articleKey(siteId, slug)
        val existing = favoriteDao.getByKey(key)
        if (existing != null) {
            favoriteDao.deleteByKey(key)
            false
        } else {
            favoriteDao.upsert(
                FavoriteEntity(
                    articleKey = key,
                    site = siteId,
                    slug = ScpHtmlParser.normalizeSlug(slug),
                    title = title,
                    rating = rating,
                    groupName = groupName,
                    note = note,
                    addedAt = System.currentTimeMillis()
                )
            )
            true
        }
    }

    suspend fun removeFavorite(site: String, slug: String) {
        favoriteDao.deleteByKey(ScpHtmlParser.articleKey(site, slug))
    }

    suspend fun currentSettings(): AppSettings = settingsRepository.current()

    suspend fun importFavorites(
        sourceFormat: String,
        items: List<ImportedFavorite>
    ): FavoriteImportResult = withContext(Dispatchers.IO) {
        var added = 0
        var updated = 0
        val now = System.currentTimeMillis()
        items.forEachIndexed { idx, item ->
            val siteId = SiteRegistry.normalizeSiteId(item.site)
            val slug = ScpHtmlParser.normalizeSlug(item.slug)
            val key = ScpHtmlParser.articleKey(siteId, slug)
            val existing = favoriteDao.getByKey(key)
            if (existing == null) {
                favoriteDao.upsert(
                    FavoriteEntity(
                        articleKey = key,
                        site = siteId,
                        slug = slug,
                        title = item.title.ifBlank { slug.uppercase() },
                        rating = item.rating,
                        groupName = item.groupName.ifBlank { "叶lf导入" },
                        note = item.note,
                        addedAt = item.addedAt ?: (now - idx)
                    )
                )
                added++
            } else {
                val mergedTitle = if (existing.title.equals(existing.slug, ignoreCase = true) &&
                    !item.title.equals(slug, ignoreCase = true) &&
                    item.title.isNotBlank()
                ) item.title else existing.title
                val mergedGroup = if (existing.groupName == "默认分组" &&
                    item.groupName.isNotBlank() &&
                    item.groupName != "默认分组"
                ) item.groupName else existing.groupName
                val mergedNote = existing.note.ifBlank { item.note }
                favoriteDao.upsert(
                    existing.copy(
                        title = mergedTitle,
                        rating = existing.rating ?: item.rating,
                        groupName = mergedGroup,
                        note = mergedNote
                    )
                )
                updated++
            }
        }
        FavoriteImportResult(
            sourceFormat = sourceFormat,
            totalParsed = items.size,
            addedCount = added,
            updatedCount = updated
        )
    }

    suspend fun recordHistory(
        site: String,
        slug: String,
        title: String,
        subtitle: String,
        rating: Int?
    ) = withContext(Dispatchers.IO) {
        val siteId = SiteRegistry.normalizeSiteId(site)
        val key = ScpHtmlParser.articleKey(siteId, slug)
        val prevRatio = historyDao.getByKey(key)?.scrollRatio ?: 0f
        historyDao.upsert(
            HistoryEntity(
                articleKey = key,
                site = siteId,
                slug = ScpHtmlParser.normalizeSlug(slug),
                title = title,
                subtitle = subtitle,
                rating = rating,
                scrollRatio = prevRatio,
                lastReadAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateScrollProgress(site: String, slug: String, ratio: Float) {
        historyDao.updateScroll(
            key = ScpHtmlParser.articleKey(site, slug),
            ratio = ratio.coerceIn(0f, 1f),
            timestamp = System.currentTimeMillis()
        )
    }

    suspend fun deleteHistoryItem(site: String, slug: String) {
        historyDao.deleteByKey(ScpHtmlParser.articleKey(site, slug))
    }

    suspend fun clearHistory() {
        historyDao.clearAll()
    }

    suspend fun loadSeriesCatalog(
        site: String,
        seriesSlug: String,
        forceRefresh: Boolean = false
    ): SeriesCatalog = withContext(Dispatchers.IO) {
        val siteId = SiteRegistry.normalizeSiteId(site)
        val cleanSlug = ScpHtmlParser.normalizeSlug(seriesSlug)
        val key = "$siteId:$cleanSlug"
        val cached = seriesCacheDao.getByKey(key)
        if (!forceRefresh && cached != null) {
            val items = runCatching { json.decodeFromString<List<CatalogEntry>>(cached.itemsJson) }.getOrNull()
            if (!items.isNullOrEmpty()) {
                return@withContext SeriesCatalog(
                    site = cached.site,
                    seriesSlug = cached.seriesSlug,
                    title = cached.title,
                    items = items,
                    updatedAt = cached.updatedAt
                )
            }
        }
        val settings = settingsRepository.current()
        try {
            val fresh = apiClient.fetchSeriesCatalog(siteId, cleanSlug, settings)
            seriesCacheDao.upsert(
                SeriesCacheEntity(
                    cacheKey = key,
                    site = fresh.site,
                    seriesSlug = fresh.seriesSlug,
                    title = fresh.title,
                    itemsJson = json.encodeToString(fresh.items),
                    updatedAt = fresh.updatedAt
                )
            )
            fresh
        } catch (e: Exception) {
            if (cached != null) {
                val items = runCatching { json.decodeFromString<List<CatalogEntry>>(cached.itemsJson) }.getOrDefault(emptyList())
                return@withContext SeriesCatalog(
                    site = cached.site,
                    seriesSlug = cached.seriesSlug,
                    title = cached.title,
                    items = items,
                    updatedAt = cached.updatedAt
                )
            }
            throw e
        }
    }

    suspend fun searchPages(site: String, keyword: String): List<SearchPageItem> =
        apiClient.searchPages(site, keyword, settingsRepository.current())

    suspend fun searchByTag(site: String, tag: String, limit: Int = 35): List<SearchPageItem> =
        apiClient.searchByTags(site, listOf(tag), limit, settingsRepository.current())

    suspend fun searchByTags(site: String, tags: List<String>, limit: Int = 35): List<SearchPageItem> =
        apiClient.searchByTags(site, tags, limit, settingsRepository.current())

    suspend fun loadSiteTagCloud(site: String, forceRefresh: Boolean = false): List<SiteTagInfo> {
        val siteId = SiteRegistry.normalizeSiteId(site)
        if (!forceRefresh) {
            tagCloudCache[siteId]?.let { if (it.isNotEmpty()) return it }
        }
        val fetched = apiClient.fetchSiteTagCloud(siteId, settingsRepository.current())
        if (fetched.isNotEmpty()) {
            tagCloudCache[siteId] = fetched
        }
        return fetched
    }

    suspend fun getRandomPage(site: String, category: String = "scp"): SearchPageItem =
        apiClient.getRandomPage(site, category, settingsRepository.current())

    suspend fun getDiscoverPages(site: String, sortKey: String = "RATING", tag: String = "scp", limit: Int = 20): List<SearchPageItem> =
        apiClient.getDiscoverPages(site, sortKey, tag, limit, settingsRepository.current())

    suspend fun testConnectivity(): List<ConnectivityResult> =
        apiClient.testConnectivity(settingsRepository.current())

    suspend fun loadForumComments(site: String, discussionUrl: String, pageNo: Int = 1): ForumThreadPage =
        apiClient.fetchForumComments(site, discussionUrl, pageNo, settingsRepository.current())
}
