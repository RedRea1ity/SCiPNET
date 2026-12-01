package com.scponlinedb.android.data.network

import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.data.model.BreadcrumbItem
import com.scponlinedb.android.data.model.CatalogEntry
import com.scponlinedb.android.data.model.OriginBranch
import com.scponlinedb.android.data.model.ScpArticle
import com.scponlinedb.android.data.model.SearchPageItem
import com.scponlinedb.android.data.model.SiteRegistry
import com.scponlinedb.android.data.model.SiteTagInfo
import com.scponlinedb.android.data.model.SmartQueryIntent
import com.scponlinedb.android.data.model.TocItem
import com.scponlinedb.android.data.model.WikidotAuthState
import org.jsoup.Jsoup
import java.net.URI
import java.net.URLDecoder

object ScpHtmlParser {

    private const val SUFFIX_BRANCHES = "jp|ru|de|fr|ko|zh|pl|it|es|pt|th|cs|vn|ua|int"

    private val PURE_NUMBER_REGEX = Regex("^\\d{1,5}$")
    private val CN_INFIX_INPUT_REGEX = Regex("^(?:scp[-\\s]?)?cn[-\\s]?(\\d{1,5}(?:-[a-z0-9]+)?)$", RegexOption.IGNORE_CASE)
    private val SUFFIX_INPUT_REGEX = Regex(
        "^(?:scp[-\\s]?)?(\\d{1,5})[-\\s]?($SUFFIX_BRANCHES)(?:-(j|ex|arc|d))?$",
        RegexOption.IGNORE_CASE
    )
    private val PREFIX_BRANCH_INPUT_REGEX = Regex(
        "^(?:scp[-\\s]?)?($SUFFIX_BRANCHES)[-\\s]?(\\d{1,5})(?:-(j|ex|arc|d))?$",
        RegexOption.IGNORE_CASE
    )
    private val MAIN_SCP_CODE_REGEX = Regex("^scp[-\\s]?(\\d{1,5})(?:-(j|ex|arc|d))?$", RegexOption.IGNORE_CASE)
    private val MAIN_SERIES_ITEM_REGEX = Regex("^scp-(?:(?:cn|pl|zh)-)?\\d+", RegexOption.IGNORE_CASE)
    private val RATING_NUMBER_REGEX = Regex("[+-]?\\d+")
    private val FOOTNOTE_TARGET_REGEX = Regex("footnote-\\d+")
    private val FOOTNOTE_BACK_REGEX = Regex("footnoteref-\\d+")
    private val USER_SLUG_REGEX = Regex("user:info/([^/?#]+)", RegexOption.IGNORE_CASE)
    private val PAGE_TAG_SLUG_REGEX = Regex("^system:page-tags/tag/([^/?#]+)", RegexOption.IGNORE_CASE)
    private val TAG_FONT_SIZE_REGEX = Regex("""font-size:\s*([\d.]+)""", RegexOption.IGNORE_CASE)
    private val CUSTOM_THEME_IMPORT_REGEX = Regex(
        """@import\s+url\([^)]*(?:(?:theme|component)(?::|%3a)(?!theme/code/1\b|colstyle\b)|black-highlighter|basalt|bedrock|bhl)[^)]*\)""",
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
        "${SiteRegistry.normalizeSiteId(site)}:${normalizeSlug(slug)}"

    fun detectSiteFromUrl(rawUrl: String, settings: AppSettings = AppSettings()): Pair<String, String>? {
        return runCatching {
            val uri = URI(rawUrl)
            val host = uri.host?.lowercase() ?: return null
            val rawPath = uri.path.orEmpty()
            for (site in SiteRegistry.list()) {
                val customHost = runCatching { URI(settings.baseUrlFor(site.id)).host?.lowercase() }.getOrNull().orEmpty()
                val matched = host == customHost || site.hostMatchers.any { matcher ->
                    host == matcher || host.endsWith(".$matcher")
                }
                if (matched) {
                    return site.id to normalizeSlug(rawPath)
                }
            }
            // Also map top-frame relative links escaped from Wikidot [[html]] iframes hosted on *.wdfiles.com
            if (host.endsWith(".wdfiles.com")) {
                val slug = normalizeSlug(rawPath)
                if (!slug.startsWith("local--") && !slug.startsWith("common--") && slug != "main") {
                    val sub = host.removeSuffix(".wdfiles.com")
                    val matchedSite = SiteRegistry.list().firstOrNull { site ->
                        site.hostMatchers.any { it.startsWith("$sub.") }
                    }
                    if (matchedSite != null) {
                        return matchedSite.id to slug
                    }
                }
            }
            null
        }.getOrNull()
    }

    fun extractTagFromPageTagsSlug(slug: String): String? {
        val m = PAGE_TAG_SLUG_REGEX.find(slug.trim().trim('/')) ?: return null
        val encoded = m.groupValues[1]
        return runCatching {
            URLDecoder.decode(encoded, "UTF-8").trim().lowercase()
        }.getOrNull()?.takeIf { it.isNotEmpty() && !it.startsWith("_") }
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
        val resolved = runCatching {
            URI("${baseUrl.trimEnd('/')}/").resolve(trimmed).toString()
        }.getOrDefault(trimmed)
        return upgradeWdfilesToHttps(resolved)
    }

    private fun upgradeWdfilesToHttps(url: String): String {
        return if (url.startsWith("http://", ignoreCase = true) &&
            (url.contains(".wdfiles.com/", ignoreCase = true) || url.contains("//wdfiles.com/", ignoreCase = true))
        ) {
            "https://" + url.substring(7)
        } else {
            url
        }
    }

    private fun padScpNumber(num: String): String =
        if (num.length < 3) num.padStart(3, '0') else num

    /**
     * Resolves user input into either direct article open or full-site search:
     * - Full URL -> detected site + slug
     * - "173" / "SCP-173" -> activeSite + "scp-173"
     * - "CN-001" / "SCP-CN-1000" -> "zh-cn" (or activeSite if INT) + "scp-cn-001"
     * - "040-JP" / "JP-040" / "SCP-040-JP" -> activeSite (if zh-cn/int/jp) else jp + "scp-040-jp"
     * - "1001-RU" / "RU-1001" / "001-DE" / "DE-001" / "001-FR" / "001-KO" ... -> normalized suffix slug!
     */
    fun resolveSmartQuery(
        input: String,
        activeSite: String,
        settings: AppSettings = AppSettings()
    ): SmartQueryIntent {
        val currentSite = SiteRegistry.normalizeSiteId(activeSite)
        val q = input.trim()
        if (q.isEmpty()) return SmartQueryIntent.SearchKeyword(currentSite, "")

        if (q.startsWith("http://", ignoreCase = true) || q.startsWith("https://", ignoreCase = true)) {
            val detected = detectSiteFromUrl(q, settings)
            if (detected != null) {
                val tagFromUrl = extractTagFromPageTagsSlug(detected.second)
                if (tagFromUrl != null) {
                    return SmartQueryIntent.SearchTags(detected.first, listOf(tagFromUrl))
                }
                return SmartQueryIntent.OpenArticle(detected.first, detected.second)
            }
        }

        // Direct tag query: "#模因" or "#原创 #keter" or "tag:模因"
        if (q.startsWith("#") || q.startsWith("tag:", ignoreCase = true)) {
            val cleaned = if (q.startsWith("tag:", ignoreCase = true)) q.substring(4) else q
            val tags = cleaned
                .split(Regex("[\\s,，+]+"))
                .map { it.trim().trimStart('#').lowercase() }
                .filter { it.isNotEmpty() }
                .distinct()
            if (tags.isNotEmpty()) {
                return SmartQueryIntent.SearchTags(currentSite, tags)
            }
        }

        if (PURE_NUMBER_REGEX.matches(q)) {
            return SmartQueryIntent.OpenArticle(currentSite, "scp-${padScpNumber(q)}")
        }

        CN_INFIX_INPUT_REGEX.matchEntire(q)?.let { match ->
            val rest = match.groupValues[1].lowercase()
            val numPart = rest.substringBefore('-')
            val suffix = if (rest.contains('-')) "-${rest.substringAfter('-')}" else ""
            val targetSite = if (currentSite == SiteRegistry.INT.id) SiteRegistry.INT.id else SiteRegistry.ZH_CN.id
            return SmartQueryIntent.OpenArticle(targetSite, "scp-cn-${padScpNumber(numPart)}$suffix")
        }

        SUFFIX_INPUT_REGEX.matchEntire(q)?.let { match ->
            val num = padScpNumber(match.groupValues[1])
            val branchCode = match.groupValues[2].lowercase()
            val extra = match.groupValues[3].lowercase().takeIf { it.isNotEmpty() }?.let { "-$it" }.orEmpty()
            val origin = OriginBranch.bySuffix(branchCode)
            val targetSite = when {
                currentSite == SiteRegistry.ZH_CN.id || currentSite == SiteRegistry.INT.id -> currentSite
                origin != null -> origin.nativeSiteId
                else -> currentSite
            }
            return SmartQueryIntent.OpenArticle(targetSite, "scp-$num-$branchCode$extra")
        }

        PREFIX_BRANCH_INPUT_REGEX.matchEntire(q)?.let { match ->
            val branchCode = match.groupValues[1].lowercase()
            val num = padScpNumber(match.groupValues[2])
            val extra = match.groupValues[3].lowercase().takeIf { it.isNotEmpty() }?.let { "-$it" }.orEmpty()
            val origin = OriginBranch.bySuffix(branchCode)
            val targetSite = when {
                currentSite == SiteRegistry.ZH_CN.id || currentSite == SiteRegistry.INT.id -> currentSite
                origin != null -> origin.nativeSiteId
                else -> currentSite
            }
            return SmartQueryIntent.OpenArticle(targetSite, "scp-$num-$branchCode$extra")
        }

        MAIN_SCP_CODE_REGEX.matchEntire(q)?.let { match ->
            val num = padScpNumber(match.groupValues[1])
            val extra = match.groupValues[2].lowercase().takeIf { it.isNotEmpty() }?.let { "-$it" }.orEmpty()
            return SmartQueryIntent.OpenArticle(currentSite, "scp-$num$extra")
        }

        if (q.startsWith("/") && !q.contains(' ')) {
            return SmartQueryIntent.OpenArticle(currentSite, normalizeSlug(q))
        }

        return SmartQueryIntent.SearchKeyword(currentSite, q)
    }

    fun parseArticleHtml(
        rawHtml: String,
        site: String,
        slug: String,
        url: String,
        settings: AppSettings = AppSettings(),
        nowMs: Long = System.currentTimeMillis()
    ): ScpArticle {
        val siteId = SiteRegistry.normalizeSiteId(site)
        val baseUrl = settings.baseUrlFor(siteId)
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
                site = detected?.first ?: siteId,
                slug = detected?.second ?: normalizeSlug(href)
            )
        }

        if (contentEl == null) {
            return ScpArticle(
                site = siteId,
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
        val headStyleElements = doc.head().select("style")
        val headStyles = headStyleElements.joinToString("\n") { it.data() }
        val headLinks = doc.head().select("link[rel=stylesheet]").joinToString("\n") { it.attr("href") }
        val hasCustomTheme = CUSTOM_THEME_IMPORT_REGEX.containsMatchIn(headStyles) ||
            headLinks.contains("theme:", ignoreCase = true) ||
            headLinks.contains("theme%3a", ignoreCase = true) ||
            headLinks.contains("black-highlighter", ignoreCase = true)

        // Wikidot lifts [[module CSS]] blocks into <head><style>; exclude standard site boilerplate styles
        val customHeadStyleChars = headStyleElements.sumOf { styleEl ->
            val css = styleEl.data()
            val isBoilerplate = css.contains("common--theme/base/css/style.css", ignoreCase = true) ||
                css.contains("user:info/adminbright", ignoreCase = true) ||
                (css.contains(".alt-block-0") && css.length < 300)
            if (isBoilerplate) 0 else css.length
        }

        val iframeCount = contentEl.select("iframe.html-block-iframe, iframe").size
        val mediaInteractiveCount = contentEl.select("canvas, audio, video").size
        val inlineStyleChars = contentEl.select("style").sumOf { it.data().length } + customHeadStyleChars
        val hasAcsBar = contentEl.select(".anom-bar-container, .acs-hybrid-text-bar, .classification-header").isNotEmpty()
        val hasComplexCss = iframeCount > 0 ||
            mediaInteractiveCount > 0 ||
            inlineStyleChars > 600 ||
            hasCustomTheme ||
            hasAcsBar

        contentEl.select(
            "script, style, .page-rate-widget-box, .creditRate, #u-credit-view, #u-credit-otherwise, " +
                ".rate-box-with-credit-button, .heritage-rating-module, .modalcontainer, .modalbox"
        ).remove()

        contentEl.select("a.footnoteref").forEach { el ->
            val onclick = el.attr("onclick")
            FOOTNOTE_TARGET_REGEX.find(onclick)?.let { match ->
                el.attr("data-footnote-target", match.value)
            }
            el.attr("href", "javascript:;")
            el.removeAttr("onclick")
        }

        contentEl.select(".footnote-footer a").forEach { el ->
            val onclick = el.attr("onclick")
            FOOTNOTE_BACK_REGEX.find(onclick)?.let { match ->
                el.attr("data-footnote-back", match.value)
                el.attr("href", "javascript:;")
                el.removeAttr("onclick")
            }
        }

        contentEl.select(".collapsible-block-link").forEach { el ->
            el.attr("href", "javascript:;")
            el.removeAttr("onclick")
        }

        val imageSet = linkedSetOf<String>()
        contentEl.select("img").forEach { img ->
            val rawSrc = img.attr("src").ifBlank { img.attr("data-src") }
            if (rawSrc.isBlank()) return@forEach
            val absSrc = resolveAbsoluteUrl(rawSrc, baseUrl)
            img.attr("src", absSrc)
            img.attr("data-orig-src", absSrc)
            img.attr("loading", "eager")
            img.attr("referrerpolicy", "no-referrer")
            if (absSrc.startsWith("http://") || absSrc.startsWith("https://")) {
                imageSet.add(absSrc)
            }
        }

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

        contentEl.select("iframe").forEach { iframe ->
            iframe.replaceWith(
                Jsoup.parseBodyFragment(
                    """<div class="scp-iframe-notice"><span>此区域包含交互式 HTML/脚本模块，纯净模式无法完整执行。</span><button type="button" class="scp-inline-switch-btn" data-action="switch-original">切换原版渲染</button></div>"""
                ).body().child(0)
            )
        }

        // If a YUI tabview's default active tab only had an iframe (e.g. SCP-001 random-order tab)
        // while a sibling tab has rich static links (e.g. SCP-001 chronological list), prefer the static tab in Clean Mode.
        contentEl.select(".yui-navset").forEach { navset ->
            val lis = navset.select("> .yui-nav > li")
            val panels = navset.select("> .yui-content > div")
            if (lis.size >= 2 && panels.size == lis.size) {
                val activeIdx = lis.indexOfFirst { it.hasClass("selected") }.takeIf { it >= 0 } ?: 0
                val activePanel = panels[activeIdx]
                val activeOnlyIframe = activePanel.select(".scp-iframe-notice").isNotEmpty() &&
                    activePanel.select("a[data-scp-slug]").size < 3
                if (activeOnlyIframe) {
                    val bestStaticIdx = panels.indices.firstOrNull { idx ->
                        idx != activeIdx &&
                            panels[idx].select(".scp-iframe-notice").isEmpty() &&
                            panels[idx].select("a[data-scp-slug]").size >= 5
                    }
                    if (bestStaticIdx != null) {
                        lis.forEachIndexed { idx, li ->
                            if (idx == bestStaticIdx) li.addClass("selected") else li.removeClass("selected")
                        }
                        panels.forEachIndexed { idx, panel ->
                            if (idx == bestStaticIdx) panel.removeAttr("style") else panel.attr("style", "display:none")
                        }
                    }
                }
            }
        }

        val toc = mutableListOf<TocItem>()
        var headingIndex = 0
        contentEl.select("h1, h2, h3, h4").forEach { heading ->
            val text = heading.text().trim()
            if (text.isEmpty() || text.length > 100) return@forEach
            val id = heading.id().ifBlank {
                val generated = "scp-toc-${headingIndex++}"
                heading.attr("id", generated)
                generated
            }
            val level = heading.tagName().removePrefix("h").toIntOrNull() ?: 2
            toc.add(TocItem(id = id, level = level, text = text))
        }

        val excerpt = contentEl.text().replace(Regex("\\s+"), " ").trim().take(180)

        return ScpArticle(
            site = siteId,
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
        val siteId = SiteRegistry.normalizeSiteId(site)
        val baseUrl = settings.baseUrlFor(siteId)
        val slug = normalizeSlug(seriesSlug)
        val doc = Jsoup.parse(rawHtml, baseUrl)
        val content = doc.selectFirst("#page-content") ?: return slug to emptyList()

        val items = mutableListOf<CatalogEntry>()
        val seen = hashSetOf<String>()
        var currentSection = ""

        val isStrictScpSeries = slug.startsWith("scp-series") ||
            slug.startsWith("scp-serie") ||
            slug.startsWith("scp-list") ||
            slug.startsWith("liste-") ||
            slug.startsWith("lista-") ||
            slug.startsWith("serie-scp") ||
            slug.startsWith("series-1-")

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

            if (isStrictScpSeries && !MAIN_SERIES_ITEM_REGEX.containsMatchIn(itemSlug)) {
                return@forEach
            }

            // For /scp-international, keep SCP entries (scp-xxx-jp, scp-xxx-ru, etc.) cleanly
            if (slug == "scp-international" && !itemSlug.startsWith("scp-")) {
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
        val siteId = SiteRegistry.normalizeSiteId(site)
        val baseUrl = settings.baseUrlFor(siteId)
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

    /**
     * Parses Wikidot /system:page-tags cloud links into a popularity-sorted unique tag list.
     */
    fun parsePageTagsCloud(rawHtml: String): List<SiteTagInfo> {
        val doc = Jsoup.parse(rawHtml)
        val bestByTag = linkedMapOf<String, Float>()
        val anchors = doc.select("a.tag, #page-content a[href*='/system:page-tags/tag/']")
        for (a in anchors) {
            val rawText = a.text().trim().lowercase()
            val hrefTag = extractTagFromPageTagsSlug(
                a.attr("href").trim().substringAfter("://").substringAfter('/', "").ifEmpty { a.attr("href") }
            )
            val tag = (hrefTag ?: rawText).trim().lowercase()
            if (tag.isEmpty() || tag.startsWith("_") || tag.length > 48) continue
            val style = a.attr("style")
            val weight = TAG_FONT_SIZE_REGEX.find(style)?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 100f
            val prev = bestByTag[tag]
            if (prev == null || weight > prev) {
                bestByTag[tag] = weight
            }
        }
        return bestByTag.entries
            .map { (tag, weight) -> SiteTagInfo(tag = tag, weight = weight) }
            .sortedWith(compareByDescending<SiteTagInfo> { it.weight }.thenBy { it.tag })
    }

    fun parseWikidotTagPagesFallback(
        rawHtml: String,
        site: String,
        tag: String,
        settings: AppSettings = AppSettings()
    ): List<SearchPageItem> {
        val siteId = SiteRegistry.normalizeSiteId(site)
        val baseUrl = settings.baseUrlFor(siteId)
        val doc = Jsoup.parse(rawHtml, baseUrl)
        val seen = hashSetOf<String>()
        return doc.select("#tagged-pages-list a, .pages-list-item .title a").mapNotNull { link ->
            val href = link.attr("href")
            if (href.isBlank() || href.startsWith("#")) return@mapNotNull null
            val abs = resolveAbsoluteUrl(href, baseUrl)
            val detected = detectSiteFromUrl(abs, settings) ?: return@mapNotNull null
            if (!seen.add(detected.second)) return@mapNotNull null
            SearchPageItem(
                site = detected.first,
                slug = detected.second,
                title = link.text().trim().ifEmpty { detected.second.uppercase() },
                subtitle = "",
                rating = null,
                tags = listOf(tag)
            )
        }
    }
}
