package com.scponlinedb.android.data.model

import kotlinx.serialization.Serializable

enum class ThemeMode(val storageKey: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    DARK("dark", "深色终端"),
    LIGHT("light", "浅色档案");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

enum class ReadingEnginePreference(val storageKey: String, val label: String, val description: String) {
    SMART_AUTO("auto", "智能适配", "复杂 CSS/交互条目自动用原版引擎，常规条目用纯净引擎"),
    ORIGINAL_CSS("original", "原版渲染", "始终使用完整 Wikidot 页面渲染，100% 保留复杂版式与投票"),
    CLEAN_READER("clean", "纯净阅读", "极速排版、大纲导航与离线优先，遇到复杂版式时一键切换");

    companion object {
        fun fromKey(key: String?): ReadingEnginePreference =
            entries.firstOrNull { it.storageKey == key } ?: SMART_AUTO
    }
}

enum class ActiveRenderMode {
    ORIGINAL,
    CLEAN
}

data class AppSettings(
    val activeSite: String = SiteRegistry.ZH_CN.id,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val readingEngine: ReadingEnginePreference = ReadingEnginePreference.SMART_AUTO,
    val fontSizeSp: Int = 16,
    val lineHeight: Float = 1.75f,
    val originalSimplifyChrome: Boolean = true,
    val originalSmartDarkAdapt: Boolean = true,
    val autoCacheOnRead: Boolean = false,
    val zhCnBaseUrl: String = SiteRegistry.ZH_CN.defaultBaseUrl,
    val enBaseUrl: String = SiteRegistry.EN.defaultBaseUrl,
    val cromApiUrl: String = "https://api.crom.avn.sh/graphql"
) {
    fun baseUrlFor(siteId: String): String {
        val normalized = SiteRegistry.normalizeSiteId(siteId)
        val raw = when (normalized) {
            SiteRegistry.ZH_CN.id -> zhCnBaseUrl
            SiteRegistry.EN.id -> enBaseUrl
            else -> SiteRegistry.get(normalized).defaultBaseUrl
        }
        return raw.trim().trimEnd('/').ifEmpty { SiteRegistry.get(normalized).defaultBaseUrl }
    }
}

@Serializable
data class TocItem(
    val id: String,
    val level: Int,
    val text: String
)

@Serializable
data class BreadcrumbItem(
    val text: String,
    val site: String,
    val slug: String
)

data class ScpArticle(
    val site: String,
    val slug: String,
    val url: String,
    val title: String,
    val rating: Int?,
    val tags: List<String>,
    val breadcrumbs: List<BreadcrumbItem>,
    val notFound: Boolean,
    val hasComplexCss: Boolean,
    val toc: List<TocItem>,
    val images: List<String>,
    val excerpt: String,
    val cleanHtml: String,
    val rawHtml: String,
    val fetchedAt: Long,
    val fromCache: Boolean = false,
    val isCached: Boolean = false,
    val offlineFallback: Boolean = false,
    val discussionUrl: String? = null,
    val commentCount: Int? = null
) {
    val originBranch: OriginBranch
        get() = OriginBranch.detectFromSlug(slug, site)
}

data class ForumComment(
    val id: String,
    val title: String,
    val author: String,
    val avatarUrl: String?,
    val timestamp: String,
    val bodyText: String,
    val depth: Int = 0
)

data class ForumThreadPage(
    val threadUrl: String,
    val threadId: String?,
    val threadTitle: String,
    val currentPage: Int,
    val totalPages: Int,
    val totalCount: Int?,
    val comments: List<ForumComment>
)

@Serializable
data class CatalogEntry(
    val site: String,
    val slug: String,
    val code: String,
    val subtitle: String,
    val section: String,
    val unwritten: Boolean
) {
    val originBranch: OriginBranch
        get() = OriginBranch.detectFromSlug(slug, site)
}

data class SeriesCatalog(
    val site: String,
    val seriesSlug: String,
    val title: String,
    val items: List<CatalogEntry>,
    val updatedAt: Long
)

data class SearchPageItem(
    val site: String,
    val slug: String,
    val title: String,
    val subtitle: String,
    val rating: Int?,
    val tags: List<String>,
    val createdAt: String? = null
) {
    val originBranch: OriginBranch
        get() = OriginBranch.detectFromSlug(slug, site)
}

data class WikidotAuthState(
    val loggedIn: Boolean = false,
    val username: String? = null,
    val userSlug: String? = null,
    val avatarUrl: String? = null,
    val profileUrl: String? = null,
    val checkedAt: Long = 0L,
    val checking: Boolean = false
)

data class ConnectivityResult(
    val key: String,
    val name: String,
    val code: String,
    val url: String,
    val ok: Boolean,
    val statusCode: Int,
    val latencyMs: Long,
    val error: String? = null
)

data class BatchDownloadState(
    val running: Boolean = false,
    val site: String = SiteRegistry.ZH_CN.id,
    val seriesSlug: String = "",
    val total: Int = 0,
    val done: Int = 0,
    val downloaded: Int = 0,
    val skipped: Int = 0,
    val failed: Int = 0,
    val currentTitle: String = ""
)

data class SiteTagInfo(
    val tag: String,
    val weight: Float = 100f
)

sealed interface SmartQueryIntent {
    data class OpenArticle(val site: String, val slug: String) : SmartQueryIntent
    data class SearchKeyword(val site: String, val keyword: String) : SmartQueryIntent
    data class SearchTags(val site: String, val tags: List<String>) : SmartQueryIntent
}
