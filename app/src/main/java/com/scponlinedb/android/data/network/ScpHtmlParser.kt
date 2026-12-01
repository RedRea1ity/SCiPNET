package com.scponlinedb.android.data.network

import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.data.model.BranchRegistry
import com.scponlinedb.android.data.model.BreadcrumbItem
import com.scponlinedb.android.data.model.CatalogEntry
import com.scponlinedb.android.data.model.ScpArticle
import com.scponlinedb.android.data.model.SearchPageItem
import com.scponlinedb.android.data.model.SmartQueryIntent
import com.scponlinedb.android.data.model.TocItem
import com.scponlinedb.android.data.model.WikidotAuthState
import org.jsoup.Jsoup
import java.net.URI

object ScpHtmlParser {

    private val PURE_NUMBER_REGEX = Regex("^\\d{1,5}$")
    private val CN_SHORT_REGEX = Regex("^(?:scp[-\\s]?)?cn[-\\s]?(\\d{1,5}(?:-[a-z0-9]+)?)$", RegexOption.IGNORE_CASE)
    private val SCP_CODE_REGEX = Regex("^scp[-\\s]?([a-z]{2,3}[-\\s])?(\\d{1,5}(?:-[a-z0-9]+)?)$", RegexOption.IGNORE_CASE)
    private val MAIN_SERIES_ITEM_REGEX = Regex("^scp-([a-z]{2,3}-)?\\d+", RegexOption.IGNORE_CASE)
    private val RATING_NUMBER_REGEX = Regex("[+-]?\\d+")
    private val FOOTNOTE_TARGET_REGEX = Regex("footnote-\\d+")
    private val FOOTNOTE_BACK_REGEX = Regex("footnoteref-\\d+")
    private val USER_SLUG_REGEX = Regex("user:info/([^/?#]+)", RegexOption.IGNORE_CASE)
    private val CUSTOM_THEME_IMPORT_REGEX = Regex(
        """@import\s+url\([^)]*(?:theme:|component:(?!theme/code/1\b|colstyle\b)|black-highlighter|basalt|bedrock|bhl)[^)]*\)""",
        RegexOption.IGNORE_CASE
    )

    fun normalizeSlug(raw: String?): String {
        if (raw.isNullOrBlank()) return "main"
        val cleaned = raw.trim()
            .substringBefore('#')
            .substringBefore('?')
            .trim('/')
            .lowercase()
        return cleaned.ifEmpty { "main" }
    }

    fun articleKey(site: String, slug: String): String =
        "${site.lowercase()}:${normalizeSlug(slug)}"

    fun detectSiteFromUrl(rawUrl: String, settings: AppSettings = AppSettings()): Pair<String, String>? {
        return runCatching {
            val uri = URI(rawUrl)
            val host = uri.host?.lowercase() ?: return null
            for (branch in BranchRegistry.list()) {
                val customHost = runCatching { URI(settings.baseUrlFor(branch.id)).host?.lowercase() }.getOrNull().orEmpty()
                val matched = host == customHost || branch.hostMatchers.any { matcher ->
                    host == matcher || host.endsWith(".$matcher")
                }
                if (matched) {
                    return branch.id to normalizeSlug(uri.path)
                }
            }
            null
        }.getOrNull()
    }

    fun resolveAbsoluteUrl(href: String?, baseUrl: String): String {
        if (href.isNullOrBlank()) return ""
        val trimmed = href.trim()
        if (trimmed.startsWith("javascript:", ignoreCase = true) ||
            trimmed.startsWith("#") ||
            trimmed.startsWith("data:", ignoreCase = true)
        ) {
            return trimmed
        }
        if (trimmed.startsWith("//")) {
            return "https:$trimmed"
        }
        return runCatching {
            URI("${baseUrl.trimEnd('/')}/").resolve(trimmed).toString()
        }.getOrDefault(trimmed)
    }

    fun resolveSmartQuery(
        input: String,
        activeSite: String,
        settings: AppSettings = AppSettings()
    ): SmartQueryIntent {
        val q = input.trim()
        if (q.isEmpty()) return SmartQueryIntent.SearchKeyword(activeSite, "")

        if (q.startsWith("http://", ignoreCase = true) || q.startsWith("https://", ignoreCase = true)) {
            val detected = detectSiteFromUrl(q, settings)
            if (detected != null) {
                return SmartQueryIntent.OpenArticle(detected.first, detected.second)
            }
        }

        if (PURE_NUMBER_REGEX.matches(q)) {
            val padded = if (q.length < 3) q.padStart(3, '0') else q
            return SmartQueryIntent.OpenArticle(activeSite, "scp-$padded")
        }

        CN_SHORT_REGEX.matchEntire(q)?.let { match ->
            val rest = match.groupValues[1].lowercase()
            val numPart = rest.substringBefore('-')
            val suffix = if (rest.contains('-')) "-${rest.substringAfter('-')}" else ""
            val padded = if (numPart.length < 3) numPart.padStart(3, '0') else numPart
            return SmartQueryIntent.OpenArticle("cn", "scp-cn-$padded$suffix")
        }

        SCP_CODE_REGEX.matchEntire(q)?.let { match ->
            val branchPrefix = match.groupValues[1].trim().trimEnd('-').lowercase()
            val rest = match.groupValues[2].lowercase()
            val numPart = rest.substringBefore('-')
            val suffix = if (rest.contains('-')) "-${rest.substringAfter('-')}" else ""
            val padded = if (numPart.length < 3) numPart.padStart(3, '0') else numPart
            return if (branchPrefix.isNotEmpty()) {
                val targetSite = if (branchPrefix == "cn") "cn" else activeSite
                SmartQueryIntent.OpenArticle(targetSite, "scp-$branchPrefix-$padded$suffix")
            } else {
                SmartQueryIntent.OpenArticle(activeSite, "scp-$padded$suffix")
            }
        }

        if (q.startsWith("/") && !q.contains(' ')) {
            return SmartQueryIntent.OpenArticle(activeSite, normalizeSlug(q))
        }

        return SmartQueryIntent.SearchKeyword(activeSite, q)
    }

    fun parseArticleHtml(
        rawHtml: String,
        site: String,
        slug: String,
        url: String,
        settings: AppSettings = AppSettings(),
        nowMs: Long = System.currentTimeMillis()
    ): ScpArticle {
        val baseUrl = settings.baseUrlFor(site)
        val doc = Jsoup.parse(rawHtml, baseUrl)

        val pageTitle = doc.selectFirst("#page-title")?.text()?.trim().orEmpty()
            .ifEmpty {
                doc.selectFirst("title")?.text()
                    ?.replace(Regex("\\s*-\\s*SCP.*$", RegexOption.IGNORE_CASE), "")
                    ?.trim()
                    .orEmpty()
            }
            .ifEmpty { slug.uppercase() }

        val createLink = doc.select("a#create-page-button, a[onclick*=createPage]").isNotEmpty()
        val contentEl = doc.selectFirst("#page-content")
        val bodyTextLower = contentEl?.text()?.lowercase().orEmpty()
        val notFound = createLink ||
            contentEl == null ||
            bodyTextLower.contains("this page doesn't exist yet") ||
            bodyTextLower.contains("此页面尚不存在") ||
            bodyTextLower.contains("这个页面还不存在")

        val ratingText = doc.selectFirst(".page-rate-widget-box .number, .rate-points .number, .creditRate .number")
            ?.text()?.trim().orEmpty()
        val rating = RATING_NUMBER_REGEX.find(ratingText)?.value?.toIntOrNull()

        val tags = doc.select(".page-tags a")
            .map { it.text().trim() }
            .filter { it.isNotEmpty() && !it.startsWith("_") }
            .distinct()

        val breadcrumbs = doc.select("#breadcrumbs a").mapNotNull { el ->
            val href = el.attr("href")
            val text = el.text().trim()
            if (text.isEmpty() || href.isEmpty()) return@mapNotNull null
            val abs = resolveAbsoluteUrl(href, baseUrl)
            val detected = detectSiteFromUrl(abs, settings)
            BreadcrumbItem(
                text = text,
                site = detected?.first ?: site,
                slug = detected?.second ?: normalizeSlug(href)
            )
        }

        if (contentEl == null) {
            return ScpArticle(
                site = site,
                slug = slug,
                url = url,
                title = pageTitle,
                rating = rating,
                tags = tags,
                breadcrumbs = breadcrumbs,
                notFound = true,
                hasComplexCss = false,
                toc = emptyList(),
                images = emptyList(),
                excerpt = "",
                cleanHtml = "",
                rawHtml = rawHtml,
                fetchedAt = nowMs
            )
        }

        // Detect complex custom SCP CSS / themes / interactive blocks before cleaning
        val headStyles = doc.head().select("style").joinToString("\n") { it.data() }
        val headLinks = doc.head().select("link[rel=stylesheet]").joinToString("\n") { it.attr("href") }
        val hasCustomTheme = CUSTOM_THEME_IMPORT_REGEX.containsMatchIn(headStyles) ||
            headLinks.contains("theme:", ignoreCase = true) ||
            headLinks.contains("black-highlighter", ignoreCase = true)

        val iframeCount = contentEl.select("iframe.html-block-iframe, iframe").size
        val mediaInteractiveCount = contentEl.select("canvas, audio, video").size
        val inlineStyleChars = contentEl.select("style").sumOf { it.data().length }
        val hasAcsBar = contentEl.select(".anom-bar-container, .acs-hybrid-text-bar, .classification-header").isNotEmpty()
        val hasComplexCss = iframeCount > 0 ||
            mediaInteractiveCount > 0 ||
            inlineStyleChars > 600 ||
            hasCustomTheme ||
            hasAcsBar

        // Remove non-body widgets & inline style/script for Clean Reader mode
        contentEl.select(
            "script, style, .page-rate-widget-box, .creditRate, #u-credit-view, #u-credit-otherwise, " +
                ".rate-box-with-credit-button, .heritage-rating-module, .modalcontainer, .modalbox"
        ).remove()

        // Footnote references
        contentEl.select("a.footnoteref").forEach { el ->
            val onclick = el.attr("onclick")
            FOOTNOTE_TARGET_REGEX.find(onclick)?.let { match ->
                el.attr("data-footnote-target", match.value)
            }
            el.attr("href", "javascript:;")
            el.removeAttr("onclick")
        }

        // Footnote backlinks
        contentEl.select(".footnote-footer a").forEach { el ->
            val onclick = el.attr("onclick")
            FOOTNOTE_BACK_REGEX.find(onclick)?.let { match ->
                el.attr("data-footnote-back", match.value)
                el.attr("href", "javascript:;")
                el.removeAttr("onclick")
            }
        }

        // Collapsibles
        contentEl.select(".collapsible-block-link").forEach { el ->
            el.attr("href", "javascript:;")
            el.removeAttr("onclick")
        }

        // Images
        val imageSet = linkedSetOf<String>()
        contentEl.select("img").forEach { img ->
            val rawSrc = img.attr("src").ifBlank { img.attr("data-src") }
            if (rawSrc.isBlank()) return@forEach
            val absSrc = resolveAbsoluteUrl(rawSrc, baseUrl)
            img.attr("src", absSrc)
            img.attr("data-orig-src", absSrc)
            img.attr("loading", "lazy")
            img.attr("referrerpolicy", "no-referrer")
            if (absSrc.startsWith("http://") || absSrc.startsWith("https://")) {
                imageSet.add(absSrc)
            }
        }

        // Links
        contentEl.select("a").forEach { anchor ->
            if (anchor.hasClass("collapsible-block-link") ||
                anchor.hasClass("footnoteref") ||
                anchor.hasAttr("data-footnote-back")
            ) {
                return@forEach
            }
            if (anchor.parents().any { it.hasClass("yui-nav") }) {
                anchor.attr("href", "javascript:;")
                anchor.removeAttr("onclick")
                return@forEach
            }
            val rawHref = anchor.attr("href")
            if (rawHref.isBlank() || rawHref.startsWith("#") || rawHref.startsWith("javascript:", ignoreCase = true)) {
                return@forEach
            }
            val absHref = resolveAbsoluteUrl(rawHref, baseUrl)
            anchor.attr("href", absHref)
            val detected = detectSiteFromUrl(absHref, settings)
            if (detected != null && !detected.second.startsWith("local--files/")) {
                anchor.attr("data-scp-site", detected.first)
                anchor.attr("data-scp-slug", detected.second)
            }
        }

        // Replace embedded iframes with clean switch-to-original prompt
        contentEl.select("iframe").forEach { iframe ->
            iframe.replaceWith(
                Jsoup.parseBodyFragment(
                    """<div class="scp-iframe-notice"><span>此区域包含交互式 HTML/脚本模块，纯净模式无法完整执行。</span><button type="button" class="scp-inline-switch-btn" data-action="switch-original">切换原版渲染</button></div>"""
                ).body().child(0)
            )
        }

        // TOC extraction
        val toc = mutableListOf<TocItem>()
        var headingIndex = 0
        contentEl.select("h1, h2, h3, h4").forEach { heading ->
            val text = heading.text().trim()
            if (text.isEmpty() || text.length > 100) return@forEach
            val id = "scp-toc-${headingIndex++}"
            heading.attr("id", id)
            val level = heading.tagName().removePrefix("h").toIntOrNull() ?: 2
            toc.add(TocItem(id = id, level = level, text = text))
        }

        val excerpt = contentEl.text().replace(Regex("\\s+"), " ").trim().take(180)

        return ScpArticle(
            site = site,
            slug = slug,
            url = url,
            title = pageTitle,
            rating = rating,
            tags = tags,
            breadcrumbs = breadcrumbs,
            notFound = notFound,
            hasComplexCss = hasComplexCss,
            toc = toc,
            images = imageSet.toList(),
            excerpt = excerpt,
            cleanHtml = contentEl.html(),
            rawHtml = rawHtml,
            fetchedAt = nowMs
        )
    }

    fun parseSeriesCatalogHtml(
        rawHtml: String,
        site: String,
        seriesSlug: String,
        settings: AppSettings = AppSettings()
    ): Pair<String, List<CatalogEntry>> {
        val baseUrl = settings.baseUrlFor(site)
        val slug = normalizeSlug(seriesSlug)
        val doc = Jsoup.parse(rawHtml, baseUrl)
        val content = doc.selectFirst("#page-content") ?: return slug to emptyList()

        val items = mutableListOf<CatalogEntry>()
        val seen = hashSetOf<String>()
        var currentSection = ""

        content.select("h1, h2, h3, li, .content-panel p").forEach { el ->
            val tag = el.tagName().lowercase()
            if (tag == "h1" || tag == "h2" || tag == "h3") {
                val txt = el.text().trim()
                if (txt.isNotEmpty() && txt.length < 80) {
                    currentSection = txt
                }
                return@forEach
            }
            val firstLink = el.children().firstOrNull { it.tagName() == "a" } ?: el.selectFirst("a") ?: return@forEach
            val href = firstLink.attr("href")
            if (href.isBlank() || href.startsWith("#") || href.startsWith("javascript:", ignoreCase = true)) {
                return@forEach
            }
            val abs = resolveAbsoluteUrl(href, baseUrl)
            val detected = detectSiteFromUrl(abs, settings) ?: return@forEach
            val itemSlug = detected.second

            if (itemSlug.isEmpty() ||
                itemSlug == slug ||
                itemSlug.startsWith("scp-series") ||
                itemSlug.startsWith("system:") ||
                itemSlug.startsWith("forum:") ||
                itemSlug.startsWith("local--")
            ) {
                return@forEach
            }

            if (slug.startsWith("scp-series") && !MAIN_SERIES_ITEM_REGEX.containsMatchIn(itemSlug)) {
                return@forEach
            }

            if (!seen.add(itemSlug)) return@forEach

            val code = firstLink.text().trim().ifEmpty { itemSlug.uppercase() }
            val clone = el.clone()
            clone.select("ul, ol").remove()
            val fullText = clone.text().replace(Regex("\\s+"), " ").trim()
            val subtitle = if (fullText.startsWith(code)) {
                fullText.removePrefix(code).trimStart(' ', '-', '–', '—', ':', '：').trim()
            } else {
                fullText
            }
            val unwritten = firstLink.hasClass("newpage")

            items.add(
                CatalogEntry(
                    site = detected.first,
                    slug = itemSlug,
                    code = code,
                    subtitle = subtitle,
                    section = currentSection,
                    unwritten = unwritten
                )
            )
        }

        val title = doc.selectFirst("#page-title")?.text()?.trim().orEmpty().ifEmpty { slug }
        return title to items
    }

    /**
     * Strict login-status parser ported from toydream525/scp-archive-desktop auth-service.js.
     * Inspects strictly inside #login-status so author credit blocks in article bodies never false-trigger.
     */
    fun parseWikidotLoginStatus(rawHtml: String, nowMs: Long = System.currentTimeMillis()): WikidotAuthState? {
        val doc = Jsoup.parse(rawHtml)
        val status = doc.selectFirst("#login-status") ?: return null
        val statusHtml = status.html()

        val hasSignInBtn = status.select(
            ".login-status-sign-in, .login-status-create-account, a[href*=login__LoginPopupScreen]"
        ).isNotEmpty() || statusHtml.contains("WIKIDOT.page.listeners.loginClick")
        if (hasSignInBtn) {
            return WikidotAuthState(loggedIn = false, checkedAt = nowMs)
        }

        val hasSignedInControls = status.select("#my-account, #account-topbutton").isNotEmpty() ||
            statusHtml.contains("WIKIDOT.page.listeners.logoutClick")
        val userLink = status.select(".printuser a[href*=user:info/]").lastOrNull()

        if (hasSignedInControls && userLink != null) {
            val username = userLink.text().trim()
            val href = userLink.attr("href")
            val slugMatch = USER_SLUG_REGEX.find(href)?.groupValues?.getOrNull(1)
            val rawAvatar = status.selectFirst(".printuser img")?.attr("src")?.takeIf { it.isNotBlank() }
            val avatarUrl = when {
                rawAvatar == null -> null
                rawAvatar.startsWith("//") -> "https:$rawAvatar"
                else -> rawAvatar
            }
            val profileUrl = href.ifBlank {
                slugMatch?.let { "https://www.wikidot.com/user:info/$it" }
            }
            return WikidotAuthState(
                loggedIn = true,
                username = username.ifEmpty { slugMatch ?: "Wikidot User" },
                userSlug = slugMatch ?: username,
                avatarUrl = avatarUrl,
                profileUrl = profileUrl,
                checkedAt = nowMs
            )
        }

        return WikidotAuthState(loggedIn = false, checkedAt = nowMs)
    }

    fun parseWikidotSearchFallback(
        rawHtml: String,
        site: String,
        settings: AppSettings = AppSettings()
    ): List<SearchPageItem> {
        val baseUrl = settings.baseUrlFor(site)
        val doc = Jsoup.parse(rawHtml, baseUrl)
        return doc.select(".search-results .item").mapNotNull { item ->
            val link = item.selectFirst(".title a") ?: return@mapNotNull null
            val href = link.attr("href")
            if (href.isBlank()) return@mapNotNull null
            val abs = resolveAbsoluteUrl(href, baseUrl)
            val detected = detectSiteFromUrl(abs, settings) ?: return@mapNotNull null
            val title = link.text().trim().ifEmpty { detected.second.uppercase() }
            val preview = item.selectFirst(".preview")?.text()?.replace(Regex("\\s+"), " ")?.trim().orEmpty().take(140)
            SearchPageItem(
                site = detected.first,
                slug = detected.second,
                title = title,
                subtitle = preview,
                rating = null,
                tags = emptyList()
            )
        }
    }
}
