package com.scponlinedb.android.data.cache

import android.content.Context
import androidx.webkit.WebViewAssetLoader
import com.scponlinedb.android.data.db.ArticleCacheDao
import com.scponlinedb.android.data.db.CacheStats
import com.scponlinedb.android.data.db.CachedArticleEntity
import com.scponlinedb.android.data.db.CachedArticleSummary
import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.data.model.BatchDownloadState
import com.scponlinedb.android.data.model.BreadcrumbItem
import com.scponlinedb.android.data.model.CatalogEntry
import com.scponlinedb.android.data.model.ScpArticle
import com.scponlinedb.android.data.model.TocItem
import com.scponlinedb.android.data.network.ScpApiClient
import com.scponlinedb.android.data.network.ScpHtmlParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jsoup.Jsoup
import java.io.File
import java.net.URI
import java.security.MessageDigest

class OfflineCacheManager(
    context: Context,
    private val cacheDao: ArticleCacheDao,
    private val apiClient: ScpApiClient
) {
    companion object {
        const val ASSET_HOST = "appassets.androidplatform.net"
        const val ASSET_PATH_PREFIX = "/offline-assets/"
        const val ASSET_BASE_URL = "https://$ASSET_HOST$ASSET_PATH_PREFIX"
    }

    private val json = Json { ignoreUnknownKeys = true }
    private val assetsDir: File = File(context.filesDir, "offline-assets").apply { mkdirs() }
    private val batchScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var batchJob: Job? = null

    private val _batchState = MutableStateFlow(BatchDownloadState())
    val batchState: StateFlow<BatchDownloadState> = _batchState.asStateFlow()

    val assetLoader: WebViewAssetLoader = WebViewAssetLoader.Builder()
        .setDomain(ASSET_HOST)
        .addPathHandler(ASSET_PATH_PREFIX, WebViewAssetLoader.InternalStoragePathHandler(context, assetsDir))
        .build()

    fun observeSummaries(query: String = ""): Flow<List<CachedArticleSummary>> =
        if (query.isBlank()) cacheDao.observeSummaries() else cacheDao.searchSummaries(query.trim())

    fun observeStats(): Flow<CacheStats> = cacheDao.observeStats()

    suspend fun isCached(site: String, slug: String): Boolean =
        cacheDao.exists(ScpHtmlParser.articleKey(site, slug))

    suspend fun getCachedArticle(site: String, slug: String): ScpArticle? = withContext(Dispatchers.IO) {
        val entity = cacheDao.getByKey(ScpHtmlParser.articleKey(site, slug)) ?: return@withContext null
        val tags = runCatching { json.decodeFromString<List<String>>(entity.tagsJson) }.getOrDefault(emptyList())
        val breadcrumbs = runCatching { json.decodeFromString<List<BreadcrumbItem>>(entity.breadcrumbsJson) }.getOrDefault(emptyList())
        val toc = runCatching { json.decodeFromString<List<TocItem>>(entity.tocJson) }.getOrDefault(emptyList())
        val images = runCatching { json.decodeFromString<List<String>>(entity.imagesJson) }.getOrDefault(emptyList())
        val baseUrl = runCatching {
            val u = URI(entity.url)
            "${u.scheme}://${u.host}"
        }.getOrDefault(com.scponlinedb.android.data.model.SiteRegistry.get(entity.site).defaultBaseUrl)
        val (discussionUrl, commentCount) = ScpHtmlParser.extractDiscussionInfo(entity.rawHtml, baseUrl)
        ScpArticle(
            site = entity.site,
            slug = entity.slug,
            url = entity.url,
            title = entity.title,
            rating = entity.rating,
            tags = tags,
            breadcrumbs = breadcrumbs,
            notFound = false,
            hasComplexCss = entity.hasComplexCss,
            toc = toc,
            images = images,
            excerpt = entity.excerpt,
            cleanHtml = entity.cleanHtml,
            rawHtml = entity.rawHtml,
            fetchedAt = entity.cachedAt,
            fromCache = true,
            isCached = true,
            discussionUrl = discussionUrl,
            commentCount = commentCount
        )
    }

    suspend fun saveArticle(article: ScpArticle, downloadImages: Boolean = true): ScpArticle =
        withContext(Dispatchers.IO) {
            if (article.notFound) return@withContext article
            val site = com.scponlinedb.android.data.model.SiteRegistry.normalizeSiteId(article.site)
            val slug = ScpHtmlParser.normalizeSlug(article.slug)
            val key = ScpHtmlParser.articleKey(site, slug)

            var localizedCleanHtml = article.cleanHtml
            var localizedRawHtml = article.rawHtml
            val assetMap = linkedMapOf<String, String>()
            var assetBytes = 0L

            if (downloadImages && article.images.isNotEmpty()) {
                val targets = article.images.take(30)
                val downloads = coroutineScope {
                    targets.map { url ->
                        async { url to downloadImageAsset(url) }
                    }.awaitAll()
                }
                downloads.forEach { (url, result) ->
                    if (result != null) {
                        assetMap[url] = "$ASSET_BASE_URL${result.first}"
                        assetBytes += result.second
                    }
                }
                if (assetMap.isNotEmpty()) {
                    val frag = Jsoup.parseBodyFragment(localizedCleanHtml)
                    frag.select("img").forEach { img ->
                        val orig = img.attr("data-orig-src").ifBlank { img.attr("src") }
                        val localUrl = assetMap[orig]
                        if (localUrl != null) {
                            img.attr("src", localUrl)
                        }
                    }
                    localizedCleanHtml = frag.body().html()
                    assetMap.forEach { (remote, local) ->
                        localizedRawHtml = localizedRawHtml.replace(remote, local)
                    }
                }
            }

            val now = System.currentTimeMillis()
            val tagsJson = json.encodeToString(article.tags)
            val breadcrumbsJson = json.encodeToString(article.breadcrumbs)
            val tocJson = json.encodeToString(article.toc)
            val imagesJson = json.encodeToString(article.images)
            val assetMapJson = json.encodeToString(assetMap)
            val textBytes = localizedCleanHtml.toByteArray().size.toLong() +
                localizedRawHtml.toByteArray().size.toLong()

            cacheDao.upsert(
                CachedArticleEntity(
                    articleKey = key,
                    site = site,
                    slug = slug,
                    url = article.url,
                    title = article.title,
                    rating = article.rating,
                    tagsJson = tagsJson,
                    breadcrumbsJson = breadcrumbsJson,
                    tocJson = tocJson,
                    imagesJson = imagesJson,
                    assetMapJson = assetMapJson,
                    hasComplexCss = article.hasComplexCss,
                    excerpt = article.excerpt,
                    cleanHtml = localizedCleanHtml,
                    rawHtml = localizedRawHtml,
                    imageCount = assetMap.size,
                    sizeBytes = textBytes + assetBytes,
                    cachedAt = now
                )
            )
            article.copy(
                cleanHtml = localizedCleanHtml,
                rawHtml = localizedRawHtml,
                isCached = true
            )
        }

    suspend fun deleteCached(site: String, slug: String) = withContext(Dispatchers.IO) {
        cacheDao.deleteByKey(ScpHtmlParser.articleKey(site, slug))
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        cacheDao.clearAll()
        assetsDir.listFiles()?.forEach { it.delete() }
    }

    fun startBatchDownload(
        site: String,
        seriesSlug: String,
        entries: List<CatalogEntry>,
        limit: Int,
        skipCached: Boolean,
        downloadImages: Boolean,
        settings: AppSettings
    ) {
        if (_batchState.value.running) return
        val targets = entries.filterNot { it.unwritten }.take(limit.coerceIn(1, 300))
        if (targets.isEmpty()) return

        batchJob = batchScope.launch {
            _batchState.value = BatchDownloadState(
                running = true,
                site = site,
                seriesSlug = seriesSlug,
                total = targets.size
            )
            var done = 0
            var downloaded = 0
            var skipped = 0
            var failed = 0

            try {
                for (entry in targets) {
                    val targetSite = entry.site.ifBlank { site }
                    _batchState.value = _batchState.value.copy(currentTitle = entry.code)

                    if (skipCached && isCached(targetSite, entry.slug)) {
                        skipped++
                        done++
                        _batchState.value = _batchState.value.copy(
                            done = done,
                            skipped = skipped
                        )
                        continue
                    }

                    var ok = false
                    for (attempt in 0 until 2) {
                        val fetched = runCatching {
                            apiClient.fetchArticle(targetSite, entry.slug, settings)
                        }.getOrNull()
                        if (fetched != null && !fetched.notFound) {
                            saveArticle(fetched, downloadImages = downloadImages)
                            downloaded++
                            ok = true
                            break
                        }
                        if (attempt == 0) delay(500L)
                    }
                    if (!ok) failed++
                    done++
                    _batchState.value = _batchState.value.copy(
                        done = done,
                        downloaded = downloaded,
                        failed = failed
                    )
                    delay(220L)
                }
            } catch (_: CancellationException) {
                // cancelled cleanly by user
            } finally {
                _batchState.value = _batchState.value.copy(
                    running = false,
                    currentTitle = ""
                )
            }
        }
    }

    fun cancelBatchDownload() {
        batchJob?.cancel()
        batchJob = null
        _batchState.value = _batchState.value.copy(running = false, currentTitle = "")
    }

    private suspend fun downloadImageAsset(imgUrl: String): Pair<String, Long>? {
        val hash = sha1(imgUrl)
        val existing = assetsDir.listFiles()?.firstOrNull { it.name.startsWith("$hash.") }
        if (existing != null && existing.length() > 0L) {
            return existing.name to existing.length()
        }
        val (bytes, contentType) = apiClient.downloadBytes(imgUrl) ?: return null
        val ext = guessExtension(imgUrl, contentType)
        val filename = "$hash.$ext"
        val file = File(assetsDir, filename)
        file.writeBytes(bytes)
        return filename to bytes.size.toLong()
    }

    private fun guessExtension(url: String, contentType: String): String {
        val pathExt = runCatching {
            val path = URI(url).path.orEmpty()
            Regex("\\.([a-z0-9]{2,5})$", RegexOption.IGNORE_CASE).find(path)?.groupValues?.getOrNull(1)?.lowercase()
        }.getOrNull()
        if (!pathExt.isNullOrBlank()) return pathExt
        return when {
            contentType.contains("png", ignoreCase = true) -> "png"
            contentType.contains("jpeg", ignoreCase = true) || contentType.contains("jpg", ignoreCase = true) -> "jpg"
            contentType.contains("webp", ignoreCase = true) -> "webp"
            contentType.contains("gif", ignoreCase = true) -> "gif"
            contentType.contains("svg", ignoreCase = true) -> "svg"
            else -> "bin"
        }
    }

    private fun sha1(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-1").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
