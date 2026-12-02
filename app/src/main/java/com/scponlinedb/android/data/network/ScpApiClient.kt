package com.scponlinedb.android.data.network

import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.data.model.ConnectivityResult
import com.scponlinedb.android.data.model.ForumThreadPage
import com.scponlinedb.android.data.model.OriginBranch
import com.scponlinedb.android.data.model.ScpArticle
import com.scponlinedb.android.data.model.SearchPageItem
import com.scponlinedb.android.data.model.SeriesCatalog
import com.scponlinedb.android.data.model.SiteRegistry
import com.scponlinedb.android.data.model.SiteTagInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class ScpApiClient(
    val cookieJar: WebViewCookieJar
) {
    companion object {
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchRawHtml(url: String): Pair<Int, String> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .get()
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            response.code to body
        }
    }

    suspend fun downloadBytes(url: String, maxBytes: Long = 12L * 1024L * 1024L): Pair<ByteArray, String>? =
        withContext(Dispatchers.IO) {
            fetchImageWithFallbackBlocking(url, referer = null, maxBytes = maxBytes)
        }

    /**
     * Blocking image fetcher with multi-candidate fallback (legacy SCP domains, HTTP<->HTTPS,
     * wdfiles.com<->wikidot.com, and with/without Referer) used by WebView shouldInterceptRequest
     * proxy fallback and offline image localization.
     */
    fun fetchImageWithFallbackBlocking(
        rawUrl: String,
        referer: String? = null,
        maxBytes: Long = 12L * 1024L * 1024L
    ): Pair<ByteArray, String>? {
        val candidates = buildImageFallbackCandidates(rawUrl)
        val refererOptions = buildList {
            add(null)
            if (!referer.isNullOrBlank()) add(referer)
            add("https://scp-wiki-cn.wikidot.com/")
        }.distinct()

        for (candidate in candidates) {
            for (ref in refererOptions) {
                val fetched = runCatching {
                    val builder = Request.Builder()
                        .url(candidate)
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                        .get()
                    if (!ref.isNullOrBlank()) {
                        builder.header("Referer", ref)
                    }
                    okHttpClient.newCall(builder.build()).execute().use { response ->
                        if (!response.isSuccessful) return@use null
                        val contentType = response.header("Content-Type").orEmpty()
                        if (contentType.startsWith("text/html", ignoreCase = true)) return@use null
                        val body = response.body ?: return@use null
                        val contentLength = body.contentLength()
                        if (contentLength > maxBytes) return@use null
                        val bytes = body.bytes()
                        if (bytes.isEmpty() || bytes.size.toLong() > maxBytes) return@use null
                        val resolvedMime = normalizeImageMime(candidate, contentType, bytes)
                        bytes to resolvedMime
                    }
                }.getOrNull()
                if (fetched != null) return fetched
            }
        }
        return null
    }

    private fun buildImageFallbackCandidates(rawUrl: String): List<String> {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return emptyList()
        }
        val list = linkedSetOf<String>()
        val normalized = ScpHtmlParser.normalizeImageUrl(trimmed, "https://scp-wiki-cn.wikidot.com")
        list.add(normalized)
        list.add(trimmed)

        fun addSwaps(u: String) {
            if (u.startsWith("https://", ignoreCase = true)) {
                list.add("http://" + u.substring(8))
            } else if (u.startsWith("http://", ignoreCase = true)) {
                list.add("https://" + u.substring(7))
            }
            val wdMatch = Regex("""^(https?://)([a-z0-9-]+)\.wdfiles\.com(/local--files/.*)$""", RegexOption.IGNORE_CASE).find(u)
            if (wdMatch != null) {
                val sub = wdMatch.groupValues[2]
                val path = wdMatch.groupValues[3]
                list.add("https://$sub.wikidot.com$path")
                list.add("http://$sub.wikidot.com$path")
                list.add("http://$sub.wdfiles.com$path")
            }
            val wikiMatch = Regex("""^(https?://)([a-z0-9-]+)\.wikidot\.com(/local--files/.*)$""", RegexOption.IGNORE_CASE).find(u)
            if (wikiMatch != null) {
                val sub = wikiMatch.groupValues[2]
                val path = wikiMatch.groupValues[3]
                list.add("https://$sub.wdfiles.com$path")
                list.add("http://$sub.wdfiles.com$path")
            }
        }

        addSwaps(normalized)
        addSwaps(trimmed)
        return list.toList()
    }

    private fun normalizeImageMime(url: String, headerMime: String, bytes: ByteArray): String {
        val cleanHeader = headerMime.substringBefore(';').trim().lowercase()
        if (cleanHeader.startsWith("image/")) return cleanHeader
        // Sniff common image magic headers in case Wikidot serves application/octet-stream
        if (bytes.size >= 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            val b2 = bytes[2].toInt() and 0xFF
            val b3 = bytes[3].toInt() and 0xFF
            if (b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47) return "image/png"
            if (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF) return "image/jpeg"
            if (b0 == 0x47 && b1 == 0x49 && b2 == 0x46 && b3 == 0x38) return "image/gif"
            if (bytes.size >= 12 && b0 == 0x52 && b1 == 0x49 && b2 == 0x46 && b3 == 0x46 &&
                bytes[8].toInt().toChar() == 'W' && bytes[9].toInt().toChar() == 'E'
            ) return "image/webp"
        }
        val lowerPath = runCatching { URI(url).path.orEmpty().lowercase() }.getOrDefault("")
        return when {
            lowerPath.endsWith(".png") -> "image/png"
            lowerPath.endsWith(".jpg") || lowerPath.endsWith(".jpeg") -> "image/jpeg"
            lowerPath.endsWith(".webp") -> "image/webp"
            lowerPath.endsWith(".gif") -> "image/gif"
            lowerPath.endsWith(".svg") -> "image/svg+xml"
            else -> cleanHeader.ifBlank { "image/jpeg" }
        }
    }

    suspend fun fetchForumComments(
        siteId: String,
        discussionUrl: String,
        pageNo: Int = 1,
        settings: AppSettings
    ): ForumThreadPage = withContext(Dispatchers.IO) {
        val safePage = pageNo.coerceAtLeast(1)
        val threadId = ScpHtmlParser.extractForumThreadId(discussionUrl)
        val baseUrl = runCatching {
            val u = URI(discussionUrl)
            "${u.scheme}://${u.host}"
        }.getOrDefault(settings.baseUrlFor(siteId))

        // For page 1, load the full forum thread URL directly (gets title + stats + page 1 posts)
        if (safePage == 1) {
            val (code, html) = fetchRawHtml(discussionUrl)
            if (code in 200..299 && html.isNotBlank()) {
                val parsed = ScpHtmlParser.parseForumThreadHtml(html, discussionUrl, 1)
                if (parsed.comments.isNotEmpty() || threadId.isNullOrBlank()) {
                    return@withContext parsed
                }
            }
        }

        if (threadId.isNullOrBlank()) {
            throw IOException("无法解析 Wikidot 讨论串编号")
        }

        // Wikidot ForumViewThreadPostsModule AJAX call for page 2+ (or fallback)
        val token = "scp7token2026"
        val ajaxUrl = "${baseUrl.trimEnd('/')}/ajax-module-connector.php"
        val formBody = FormBody.Builder()
            .add("moduleName", "forum/ForumViewThreadPostsModule")
            .add("t", threadId)
            .add("pageNo", safePage.toString())
            .add("order", "")
            .add("wikidot_token7", token)
            .build()
        val request = Request.Builder()
            .url(ajaxUrl)
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .header("Referer", discussionUrl)
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Cookie", "wikidot_token7=$token")
            .post(formBody)
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("评论区加载失败 (HTTP ${response.code})")
            }
            val raw = response.body?.string().orEmpty()
            val bodyHtml = runCatching {
                json.parseToJsonElement(raw).jsonObject["body"]?.jsonPrimitive?.contentOrNull
            }.getOrNull() ?: raw
            if (bodyHtml.isBlank()) {
                throw IOException("评论区返回为空")
            }
            ScpHtmlParser.parseForumThreadHtml(bodyHtml, discussionUrl, safePage)
        }
    }

    suspend fun fetchArticle(siteId: String, rawSlug: String, settings: AppSettings): ScpArticle =
        withContext(Dispatchers.IO) {
            val site = SiteRegistry.get(siteId)
            val slug = ScpHtmlParser.normalizeSlug(rawSlug)
            val url = "${settings.baseUrlFor(site.id)}/$slug"
            val (code, html) = fetchRawHtml(url)
            val parsed = ScpHtmlParser.parseArticleHtml(
                rawHtml = html,
                site = site.id,
                slug = slug,
                url = url,
                settings = settings
            )
            if (code == 404) parsed.copy(notFound = true) else parsed
        }

    suspend fun fetchSeriesCatalog(siteId: String, seriesSlug: String, settings: AppSettings): SeriesCatalog =
        withContext(Dispatchers.IO) {
            val site = SiteRegistry.get(siteId)
            val slug = ScpHtmlParser.normalizeSlug(seriesSlug)
            val url = "${settings.baseUrlFor(site.id)}/$slug"
            val (code, html) = fetchRawHtml(url)
            if (code !in 200..299) {
                throw IOException("HTTP $code")
            }
            val (title, items) = ScpHtmlParser.parseSeriesCatalogHtml(html, site.id, slug, settings)
            SeriesCatalog(
                site = site.id,
                seriesSlug = slug,
                title = title,
                items = items,
                updatedAt = System.currentTimeMillis()
            )
        }

    private suspend fun cromQuery(
        query: String,
        variables: JsonObject,
        settings: AppSettings
    ): JsonObject = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("query", query)
            put("variables", variables)
        }.toString()
        val request = Request.Builder()
            .url(settings.cromApiUrl)
            .header("User-Agent", USER_AGENT)
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(JSON_MEDIA_TYPE))
            .build()
        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Crom API HTTP ${response.code}")
            }
            val raw = response.body?.string().orEmpty()
            val root = json.parseToJsonElement(raw).jsonObject
            val errors = root["errors"]?.jsonArray
            if (errors != null && errors.isNotEmpty()) {
                val msg = errors.first().jsonObject["message"]?.jsonPrimitive?.contentOrNull ?: "Crom GraphQL error"
                throw IOException(msg)
            }
            root["data"]?.jsonObject ?: throw IOException("Empty Crom data")
        }
    }

    private fun mapCromNode(node: JsonObject, fallbackSite: String, settings: AppSettings): SearchPageItem {
        val url = node["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val detected = ScpHtmlParser.detectSiteFromUrl(url, settings)
        val site = detected?.first ?: SiteRegistry.normalizeSiteId(fallbackSite)
        val slug = detected?.second ?: ScpHtmlParser.normalizeSlug(url)
        val info = node["wikidotInfo"] as? JsonObject
        val altTitles = node["alternateTitles"] as? JsonArray
        val altTitle = altTitles?.firstOrNull()?.jsonObject?.get("title")?.jsonPrimitive?.contentOrNull.orEmpty()
        val tags = (info?.get("tags") as? JsonArray)
            ?.mapNotNull { it.jsonPrimitive.contentOrNull }
            ?.filter { !it.startsWith("_") && !it.startsWith("crom:") }
            .orEmpty()
        return SearchPageItem(
            site = site,
            slug = slug,
            title = info?.get("title")?.jsonPrimitive?.contentOrNull?.ifBlank { null } ?: slug.uppercase(),
            subtitle = altTitle,
            rating = info?.get("rating")?.jsonPrimitive?.intOrNull,
            tags = tags,
            createdAt = info?.get("createdAt")?.jsonPrimitive?.contentOrNull
        )
    }

    suspend fun searchPages(siteId: String, keyword: String, settings: AppSettings): List<SearchPageItem> {
        val site = SiteRegistry.get(siteId)
        val q = keyword.trim()
        if (q.isEmpty()) return emptyList()

        val cromBase = site.cromBaseUrl
        if (cromBase != null) {
            val cromResult = runCatching {
                val data = cromQuery(
                    query = """
                        query Search(${'$'}q: String!, ${'$'}urls: [String!]) {
                          searchPages(query: ${'$'}q, filter: { anyBaseUrl: ${'$'}urls }) {
                            url
                            wikidotInfo { title rating tags createdAt }
                            alternateTitles { title }
                          }
                        }
                    """.trimIndent(),
                    variables = buildJsonObject {
                        put("q", q)
                        put("urls", JsonArray(listOf(JsonPrimitive(cromBase))))
                    },
                    settings = settings
                )
                (data["searchPages"] as? JsonArray)
                    ?.map { mapCromNode(it.jsonObject, site.id, settings) }
                    .orEmpty()
            }.getOrNull()

            if (!cromResult.isNullOrEmpty()) return cromResult
        }

        return runCatching {
            val encoded = URLEncoder.encode(q, "UTF-8")
            val url = "${settings.baseUrlFor(site.id)}/search:site/q/$encoded"
            val (_, html) = fetchRawHtml(url)
            ScpHtmlParser.parseWikidotSearchFallback(html, site.id, settings)
        }.getOrDefault(emptyList())
    }

    suspend fun searchByTag(
        siteId: String,
        tag: String,
        limit: Int = 30,
        settings: AppSettings
    ): List<SearchPageItem> = searchByTags(siteId, listOf(tag), limit, settings)

    suspend fun searchByTags(
        siteId: String,
        tags: List<String>,
        limit: Int = 35,
        settings: AppSettings
    ): List<SearchPageItem> {
        val site = SiteRegistry.get(siteId)
        val cleanTags = tags.map { it.trim().trimStart('#').lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(6)
        if (cleanTags.isEmpty()) return emptyList()

        val cromBase = site.cromBaseUrl
        if (cromBase != null) {
            val cromResult = runCatching {
                val varDecls = buildString {
                    append("${'$'}prefix: String!, ${'$'}first: Int!")
                    cleanTags.indices.forEach { idx -> append(", ${'$'}t$idx: String!") }
                }
                val andClauses = buildString {
                    append("{ url: { startsWith: ${'$'}prefix } }")
                    cleanTags.indices.forEach { idx ->
                        append(", { wikidotInfo: { tags: { eq: ${'$'}t$idx } } }")
                    }
                }
                val data = cromQuery(
                    query = """
                        query ByTags($varDecls) {
                          pages(
                            first: ${'$'}first,
                            sort: { key: RATING, order: DESC },
                            filter: { _and: [ $andClauses ] }
                          ) {
                            edges {
                              node {
                                url
                                wikidotInfo { title rating tags createdAt }
                                alternateTitles { title }
                              }
                            }
                          }
                        }
                    """.trimIndent(),
                    variables = buildJsonObject {
                        put("prefix", "$cromBase/")
                        put("first", limit)
                        cleanTags.forEachIndexed { idx, t -> put("t$idx", t) }
                    },
                    settings = settings
                )
                val edges = data["pages"]?.jsonObject?.get("edges") as? JsonArray ?: return@runCatching emptyList()
                edges.mapNotNull { edge ->
                    edge.jsonObject["node"]?.jsonObject?.let { mapCromNode(it, site.id, settings) }
                }
            }.getOrNull()

            if (cromResult != null) return cromResult
        }

        // Wikidot native fallback for single-tag queries or sites without Crom indexing
        val primaryTag = cleanTags.first()
        return runCatching {
            val encoded = URLEncoder.encode(primaryTag, "UTF-8").replace("+", "%20")
            val url = "${settings.baseUrlFor(site.id)}/system:page-tags/tag/$encoded"
            val (_, html) = fetchRawHtml(url)
            ScpHtmlParser.parseWikidotTagPagesFallback(html, site.id, primaryTag, settings).take(limit)
        }.getOrDefault(emptyList())
    }

    suspend fun fetchSiteTagCloud(siteId: String, settings: AppSettings): List<SiteTagInfo> =
        withContext(Dispatchers.IO) {
            val site = SiteRegistry.get(siteId)
            val url = "${settings.baseUrlFor(site.id)}/system:page-tags"
            val (code, html) = fetchRawHtml(url)
            if (code !in 200..299 || html.isBlank()) {
                throw IOException("标签中心加载失败 (HTTP $code)")
            }
            ScpHtmlParser.parsePageTagsCloud(html)
        }

    suspend fun getRandomPage(
        siteId: String,
        category: String = "scp",
        settings: AppSettings
    ): SearchPageItem {
        val site = SiteRegistry.get(siteId)
        val tags = site.tagMap[category] ?: listOf("scp")
        val cromBase = site.cromBaseUrl

        if (cromBase != null) {
            val cromRandom = runCatching {
                val data = cromQuery(
                    query = """
                        query Random(${'$'}urls: [String!], ${'$'}tags: [String!]) {
                          randomPage(filter: { anyBaseUrl: ${'$'}urls, allTags: ${'$'}tags }) {
                            page {
                              url
                              wikidotInfo { title rating tags createdAt }
                              alternateTitles { title }
                            }
                          }
                        }
                    """.trimIndent(),
                    variables = buildJsonObject {
                        put("urls", JsonArray(listOf(JsonPrimitive(cromBase))))
                        put("tags", JsonArray(tags.map { JsonPrimitive(it) }))
                    },
                    settings = settings
                )
                data["randomPage"]?.jsonObject?.get("page")?.jsonObject?.let {
                    mapCromNode(it, site.id, settings)
                }
            }.getOrNull()

            if (cromRandom != null) return cromRandom
        }

        val num = Random.nextInt(2, 3000)
        val padded = if (num < 1000) num.toString().padStart(3, '0') else num.toString()
        val slug = when {
            category == "cn-original" -> "scp-cn-$padded"
            site.primaryOrigin.suffixCode != null -> "scp-$padded-${site.primaryOrigin.suffixCode}"
            else -> "scp-$padded"
        }
        return SearchPageItem(
            site = site.id,
            slug = slug,
            title = slug.uppercase(),
            subtitle = "",
            rating = null,
            tags = tags
        )
    }

    suspend fun getDiscoverPages(
        siteId: String,
        sortKey: String = "RATING",
        tag: String = "scp",
        limit: Int = 20,
        settings: AppSettings
    ): List<SearchPageItem> {
        val site = SiteRegistry.get(siteId)
        val cromBase = site.cromBaseUrl ?: return emptyList()
        val validSort = if (sortKey == "CREATED_AT") "CREATED_AT" else "RATING"
        val effectiveTag = when {
            tag.isNotBlank() -> tag
            site.primaryOrigin == OriginBranch.MAIN -> "scp"
            else -> "scp"
        }
        val data = cromQuery(
            query = """
                query Discover(${'$'}prefix: String!, ${'$'}tag: String!, ${'$'}first: Int!) {
                  pages(
                    first: ${'$'}first,
                    sort: { key: $validSort, order: DESC },
                    filter: { url: { startsWith: ${'$'}prefix }, wikidotInfo: { tags: { eq: ${'$'}tag } } }
                  ) {
                    edges {
                      node {
                        url
                        wikidotInfo { title rating tags createdAt }
                        alternateTitles { title }
                      }
                    }
                  }
                }
            """.trimIndent(),
            variables = buildJsonObject {
                put("prefix", "$cromBase/")
                put("tag", effectiveTag)
                put("first", limit)
            },
            settings = settings
        )
        val edges = data["pages"]?.jsonObject?.get("edges") as? JsonArray ?: return emptyList()
        return edges.mapNotNull { edge ->
            edge.jsonObject["node"]?.jsonObject?.let { mapCromNode(it, site.id, settings) }
        }
    }

    suspend fun testConnectivity(settings: AppSettings): List<ConnectivityResult> = coroutineScope {
        val testSites = listOf(
            SiteRegistry.ZH_CN,
            SiteRegistry.EN,
            SiteRegistry.JP,
            SiteRegistry.DE,
            SiteRegistry.FR,
            SiteRegistry.KO,
            SiteRegistry.INT
        )
        val branchJobs = testSites.map { site ->
            async(Dispatchers.IO) {
                val url = "${settings.baseUrlFor(site.id)}/"
                val start = System.currentTimeMillis()
                try {
                    val req = Request.Builder()
                        .url(url)
                        .header("User-Agent", USER_AGENT)
                        .head()
                        .build()
                    okHttpClient.newCall(req).execute().use { res ->
                        ConnectivityResult(
                            key = site.id,
                            name = site.displayName,
                            code = site.shortBadge,
                            url = url,
                            ok = res.isSuccessful || res.code in 300..399,
                            statusCode = res.code,
                            latencyMs = System.currentTimeMillis() - start
                        )
                    }
                } catch (e: Exception) {
                    ConnectivityResult(
                        key = site.id,
                        name = site.displayName,
                        code = site.shortBadge,
                        url = url,
                        ok = false,
                        statusCode = 0,
                        latencyMs = System.currentTimeMillis() - start,
                        error = e.message ?: e.javaClass.simpleName
                    )
                }
            }
        }
        val cromJob = async(Dispatchers.IO) {
            val url = settings.cromApiUrl
            val start = System.currentTimeMillis()
            try {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .post("""{"query":"{ pages(first: 1) { edges { node { url } } } }"}""".toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                okHttpClient.newCall(req).execute().use { res ->
                    ConnectivityResult(
                        key = "crom",
                        name = "Crom GraphQL API",
                        code = "API",
                        url = url,
                        ok = res.isSuccessful,
                        statusCode = res.code,
                        latencyMs = System.currentTimeMillis() - start
                    )
                }
            } catch (e: Exception) {
                ConnectivityResult(
                    key = "crom",
                    name = "Crom GraphQL API",
                    code = "API",
                    url = url,
                    ok = false,
                    statusCode = 0,
                    latencyMs = System.currentTimeMillis() - start,
                    error = e.message ?: e.javaClass.simpleName
                )
            }
        }
        (branchJobs + cromJob).awaitAll()
    }
}
