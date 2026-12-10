package com.scponlinedb.android.data.network

import com.scponlinedb.android.data.importer.FavoriteImporter
import com.scponlinedb.android.data.model.CatalogEntry
import com.scponlinedb.android.data.model.OriginBranch
import com.scponlinedb.android.data.model.ScpArticle
import com.scponlinedb.android.data.model.SiteRegistry
import com.scponlinedb.android.data.model.SmartQueryIntent
import com.scponlinedb.android.ui.catalog.CatalogRangeHelper
import com.scponlinedb.android.ui.reader.CleanHtmlTemplate
import com.scponlinedb.android.ui.reader.OriginalWebViewInjector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScpHtmlParserTest {

    @Test
    fun `resolveSmartQuery decouples Chinese site from CN and global origin branches`() {
        // Pure number on zh-cn opens EN main translation on zh-cn
        val q1 = ScpHtmlParser.resolveSmartQuery("173", "zh-cn")
        assertEquals(SmartQueryIntent.OpenArticle("zh-cn", "scp-173"), q1)

        // CN original infix
        val q2 = ScpHtmlParser.resolveSmartQuery("CN-001", "en")
        assertEquals(SmartQueryIntent.OpenArticle("zh-cn", "scp-cn-001"), q2)

        // Japanese branch suffix & prefix while browsing zh-cn (stays on zh-cn for Chinese translation!)
        val q3 = ScpHtmlParser.resolveSmartQuery("040-JP", "zh-cn")
        assertEquals(SmartQueryIntent.OpenArticle("zh-cn", "scp-040-jp"), q3)
        val q4 = ScpHtmlParser.resolveSmartQuery("JP-40", "zh-cn")
        assertEquals(SmartQueryIntent.OpenArticle("zh-cn", "scp-040-jp"), q4)

        // Russian / German branch codes while on EN main route to their native branch sites
        val q5 = ScpHtmlParser.resolveSmartQuery("1001-RU", "en")
        assertEquals(SmartQueryIntent.OpenArticle("ru", "scp-1001-ru"), q5)
        val q6 = ScpHtmlParser.resolveSmartQuery("DE-001", "en")
        assertEquals(SmartQueryIntent.OpenArticle("de", "scp-001-de"), q6)

        // Full international URLs detect exact reading site
        val q7 = ScpHtmlParser.resolveSmartQuery("https://scp-jp.wikidot.com/scp-040-jp", "zh-cn")
        assertEquals(SmartQueryIntent.OpenArticle("jp", "scp-040-jp"), q7)
        val q8 = ScpHtmlParser.resolveSmartQuery("https://scp-wiki-de.wikidot.com/scp-001-de", "zh-cn")
        assertEquals(SmartQueryIntent.OpenArticle("de", "scp-001-de"), q8)

        // Free keywords fall through to search
        val q9 = ScpHtmlParser.resolveSmartQuery("逆模因部", "zh-cn")
        assertEquals(SmartQueryIntent.SearchKeyword("zh-cn", "逆模因部"), q9)
    }

    @Test
    fun `OriginBranch detects branch accurately without conflating zh-cn site`() {
        assertEquals(OriginBranch.MAIN, OriginBranch.detectFromSlug("scp-173", "zh-cn"))
        assertEquals(OriginBranch.CN, OriginBranch.detectFromSlug("scp-cn-1000", "zh-cn"))
        assertEquals(OriginBranch.JP, OriginBranch.detectFromSlug("scp-040-jp", "zh-cn"))
        assertEquals(OriginBranch.RU, OriginBranch.detectFromSlug("scp-1001-ru", "zh-cn"))
        assertEquals(OriginBranch.DE, OriginBranch.detectFromSlug("scp-001-de", "zh-cn"))
        assertEquals(OriginBranch.FR, OriginBranch.detectFromSlug("scp-001-fr", "zh-cn"))
        assertEquals(OriginBranch.KO, OriginBranch.detectFromSlug("scp-001-ko", "zh-cn"))
        assertEquals(OriginBranch.PL, OriginBranch.detectFromSlug("scp-pl-001", "zh-cn"))
        assertEquals(OriginBranch.ZH_TR, OriginBranch.detectFromSlug("scp-zh-001", "zh-cn"))

        // Parallel switching targets native origin site from zh-cn, and back to zh-cn from native site
        assertEquals(SiteRegistry.JP, SiteRegistry.parallelTargetSite("zh-cn", "scp-040-jp"))
        assertEquals(SiteRegistry.RU, SiteRegistry.parallelTargetSite("zh-cn", "scp-1001-ru"))
        assertEquals(SiteRegistry.DE, SiteRegistry.parallelTargetSite("zh-cn", "scp-001-de"))
        assertEquals(SiteRegistry.EN, SiteRegistry.parallelTargetSite("zh-cn", "scp-173"))
        assertEquals(SiteRegistry.INT, SiteRegistry.parallelTargetSite("zh-cn", "scp-cn-001"))
        assertEquals(SiteRegistry.ZH_CN, SiteRegistry.parallelTargetSite("jp", "scp-040-jp"))
    }

    @Test
    fun `parseArticleHtml extracts metadata, TOC, and complex CSS themes`() {
        val html = """
            <html>
              <head>
                <title>SCP-5000 - SCP基金会</title>
                <style>@import url(https://scp-wiki-cn.wdfiles.com/local--code/theme%3Ablack-highlighter-theme/1);</style>
              </head>
              <body>
                <div id="page-title">SCP-5000</div>
                <div class="page-rate-widget-box"><span class="number">+3420</span></div>
                <div id="page-content">
                  <div class="anom-bar-container">ACS</div>
                  <h2>特殊收容措施</h2>
                  <p>测试正文<a class="footnoteref" onclick="WIKIDOT.page.utils.scrollToReference('footnote-1')">1</a></p>
                  <img src="/local--files/scp-5000/suit.jpg" />
                  <a href="/scp-055">SCP-055</a>
                  <div class="footnote-footer"><a onclick="WIKIDOT.page.utils.scrollToReference('footnoteref-1')">1</a>. 脚注</div>
                </div>
                <div class="page-tags"><a>scp</a><a>keter</a><a>_hidden</a></div>
              </body>
            </html>
        """.trimIndent()

        val article = ScpHtmlParser.parseArticleHtml(
            rawHtml = html,
            site = "zh-cn",
            slug = "scp-5000",
            url = "https://scp-wiki-cn.wikidot.com/scp-5000"
        )

        assertEquals("SCP-5000", article.title)
        assertEquals(3420, article.rating)
        assertEquals(listOf("scp", "keter"), article.tags)
        assertFalse(article.notFound)
        assertTrue(article.hasComplexCss)
        assertEquals(1, article.toc.size)
        assertEquals("特殊收容措施", article.toc.first().text)
        assertEquals(listOf("https://scp-wiki-cn.wikidot.com/local--files/scp-5000/suit.jpg"), article.images)
        assertTrue(article.cleanHtml.contains("data-scp-slug=\"scp-055\""))
        assertTrue(article.cleanHtml.contains("data-footnote-target=\"footnote-1\""))
    }

    @Test
    fun `parseWikidotLoginStatus distinguishes signed-in vs signed-out and ignores body printuser`() {
        val signedOutHtml = """
            <html><body>
              <div id="login-status">
                <a class="login-status-sign-in" href="javascript:;" onclick="WIKIDOT.page.listeners.loginClick(event)">登录</a>
              </div>
              <div id="page-content">
                <span class="printuser"><a href="http://www.wikidot.com/user:info/some-author">SomeAuthor</a></span>
              </div>
            </body></html>
        """.trimIndent()
        val outState = ScpHtmlParser.parseWikidotLoginStatus(signedOutHtml)
        assertNotNull(outState)
        assertFalse(outState!!.loggedIn)
        assertNull(outState.username)

        val signedInHtml = """
            <html><body>
              <div id="login-status">
                <span class="printuser avatarhover">
                  <a href="https://www.wikidot.com/user:info/dr-clefs">
                    <img src="//www.wikidot.com/avatar.php?userid=123" />
                  </a>
                  <a href="https://www.wikidot.com/user:info/dr-clefs">DrClefs</a>
                </span>
                <a id="my-account" href="https://www.wikidot.com/account:activity">我的账户</a>
                <a onclick="WIKIDOT.page.listeners.logoutClick(event)">退出</a>
              </div>
            </body></html>
        """.trimIndent()
        val inState = ScpHtmlParser.parseWikidotLoginStatus(signedInHtml)
        assertNotNull(inState)
        assertTrue(inState!!.loggedIn)
        assertEquals("DrClefs", inState.username)
        assertEquals("dr-clefs", inState.userSlug)
        assertEquals("https://www.wikidot.com/avatar.php?userid=123", inState.avatarUrl)
    }

    @Test
    fun `parseSeriesCatalogHtml parses international hub and filters by origin branch`() {
        val html = """
            <html><body>
              <div id="page-title">SCP国际翻译中心</div>
              <div id="page-content">
                <h2>日本分部</h2>
                <ul>
                  <li><a href="/scp-040-jp">SCP-040-JP</a> - 有只猫在这里</li>
                </ul>
                <h2>俄语分部</h2>
                <ul>
                  <li><a href="/scp-1001-ru">SCP-1001-RU</a> - 俄分测试条目</li>
                </ul>
                <h2>德语分部</h2>
                <ul>
                  <li><a href="/scp-001-de">SCP-001-DE</a> - 德分提案</li>
                </ul>
              </div>
            </body></html>
        """.trimIndent()

        val (_, entries) = ScpHtmlParser.parseSeriesCatalogHtml(html, "zh-cn", "scp-international")
        assertEquals(3, entries.size)
        assertEquals(1, entries.count { it.originBranch == OriginBranch.JP })
        assertEquals(1, entries.count { it.originBranch == OriginBranch.RU })
        assertEquals(1, entries.count { it.originBranch == OriginBranch.DE })
    }

    @Test
    fun `CatalogRangeHelper builds 100-item buckets and GitHubUpdater compares versions`() {
        val entries = listOf(
            CatalogEntry("zh-cn", "scp-001", "SCP-001", "001", "001到099", false),
            CatalogEntry("zh-cn", "scp-099", "SCP-099", "099", "001到099", false),
            CatalogEntry("zh-cn", "scp-100", "SCP-100", "100", "100到199", false),
            CatalogEntry("zh-cn", "scp-173", "SCP-173", "173", "100到199", false),
            CatalogEntry("zh-cn", "scp-999", "SCP-999", "999", "900到999", false)
        )
        val buckets = CatalogRangeHelper.buildBuckets(entries)
        assertEquals(listOf("001-099", "100-199", "900-999"), buckets.map { it.label })
        assertTrue(CatalogRangeHelper.matchesBucket(entries[2], 100))
        assertFalse(CatalogRangeHelper.matchesBucket(entries[0], 100))

        assertTrue(GitHubUpdater.isNewerVersion("v1.0.5", "1.0.4"))
        assertFalse(GitHubUpdater.isNewerVersion("1.0.4", "1.0.4"))
        assertFalse(GitHubUpdater.isNewerVersion("v1.0.3", "1.0.4"))
    }

    @Test
    fun `resolveSmartQuery parses tag queries and page-tags URLs`() {
        assertEquals(
            SmartQueryIntent.SearchTags("zh-cn", listOf("模因")),
            ScpHtmlParser.resolveSmartQuery("#模因", "zh-cn")
        )
        assertEquals(
            SmartQueryIntent.SearchTags("zh-cn", listOf("原创", "keter")),
            ScpHtmlParser.resolveSmartQuery("#原创 #Keter", "zh-cn")
        )
        assertEquals(
            SmartQueryIntent.SearchTags("zh-cn", listOf("逆模因")),
            ScpHtmlParser.resolveSmartQuery("https://scp-wiki-cn.wikidot.com/system:page-tags/tag/%E9%80%86%E6%A8%A1%E5%9B%A0", "zh-cn")
        )
        assertEquals(
            "zh-cn" to "jonathan-ball-s-proposal",
            ScpHtmlParser.detectSiteFromUrl("https://scp-wiki-cn.wdfiles.com/jonathan-ball-s-proposal")
        )
        assertEquals("原创", ScpHtmlParser.extractTagFromPageTagsSlug("system:page-tags/tag/%E5%8E%9F%E5%88%9B"))
    }

    @Test
    fun `parsePageTagsCloud deduplicates and sorts by weight descending`() {
        val html = """
            <html><body><div id="page-content">
              <a class="tag" style="font-size: 95%" href="/system:page-tags/tag/safe">safe</a>
              <a class="tag" style="font-size: 210%" href="/system:page-tags/tag/%E5%8E%9F%E5%88%9B">原创</a>
              <a class="tag" style="font-size: 140%" href="/system:page-tags/tag/safe">safe</a>
              <a class="tag" style="font-size: 180%" href="/system:page-tags/tag/_cc">_cc</a>
            </div></body></html>
        """.trimIndent()
        val parsed = ScpHtmlParser.parsePageTagsCloud(html)
        assertEquals(listOf("原创", "safe"), parsed.map { it.tag })
        assertEquals(140f, parsed[1].weight)
    }

    @Test
    fun `parseArticleHtml detects head module css, preserves toc ids, and falls back static 001 tab`() {
        val bigHeadCss = ".canon-block { display: grid; padding: 1rem; }\n".repeat(25)
        val html = """
            <html>
              <head>
                <style>@import url(https://scp-wiki-cn.wdfiles.com/local--code/theme%3Aad-astra/1);</style>
                <style>$bigHeadCss</style>
              </head>
              <body>
                <div id="page-title">SCP-001</div>
                <div id="page-content">
                  <h1 id="toc0">最高机密</h1>
                  <div class="yui-navset">
                    <ul class="yui-nav">
                      <li class="selected"><a href="javascript:;"><em>随机</em></a></li>
                      <li><a href="javascript:;"><em>按时间</em></a></li>
                    </ul>
                    <div class="yui-content">
                      <div id="wiki-tab-0-0"><iframe src="/scp-001/html/test"></iframe></div>
                      <div id="wiki-tab-0-1" style="display:none">
                        <p><a href="/p1">1</a><a href="/p2">2</a><a href="/p3">3</a><a href="/p4">4</a><a href="/p5">5</a></p>
                      </div>
                    </div>
                  </div>
                </div>
              </body>
            </html>
        """.trimIndent()

        val article = ScpHtmlParser.parseArticleHtml(
            rawHtml = html,
            site = "zh-cn",
            slug = "scp-001",
            url = "https://scp-wiki-cn.wikidot.com/scp-001"
        )
        assertTrue(article.hasComplexCss)
        assertEquals("toc0", article.toc.first().id)
        assertTrue(article.cleanHtml.contains("""<li class="selected"><a href="javascript:;"><em>按时间</em></a></li>"""))
    }

    @Test
    fun `parseArticleHtml extracts discussion link, legacy image rewrite, and footnote fallback`() {
        val html = """
            <html><body>
              <div id="page-title">SCP-173</div>
              <div id="page-content">
                <p>正文<sup class="footnoteref"><a id="footnoteref-1" class="footnoteref" href="#footnote-1">1</a></sup></p>
                <img src="http://www.scp-wiki.net/local--files/scp-173/SCP-173.jpg" />
                <img data-src="http://scp-wiki-cn.org/local--files/scp-cn-1000/a.png" />
                <div class="footnotes-footer">
                  <div class="footnote-footer" id="footnote-1"><a href="javascript:;">1</a>. 测试脚注内容</div>
                </div>
              </div>
              <div id="page-options-bottom">
                <a id="discuss-button" href="/forum/t-14023828/scp-173">讨论 (521)</a>
              </div>
            </body></html>
        """.trimIndent()
        val article = ScpHtmlParser.parseArticleHtml(
            rawHtml = html,
            site = "zh-cn",
            slug = "scp-173",
            url = "https://scp-wiki-cn.wikidot.com/scp-173"
        )
        assertEquals("https://scp-wiki-cn.wikidot.com/forum/t-14023828/scp-173", article.discussionUrl)
        assertEquals(521, article.commentCount)
        assertTrue(article.images.contains("https://scp-wiki.wdfiles.com/local--files/scp-173/SCP-173.jpg"))
        assertTrue(article.images.contains("https://scp-wiki-cn.wdfiles.com/local--files/scp-cn-1000/a.png"))
        assertTrue(article.cleanHtml.contains("""data-footnote-target="footnote-1""""))
    }

    @Test
    fun `parseForumThreadHtml extracts nested replies and pager metadata`() {
        val html = """
            <html><body>
              <div id="thread-container-posts">
                <div class="pager"><span class="pager-no">page 1 of 4</span><span class="current">1</span><a href="#">2</a></div>
                <div class="post-container">
                  <div class="post" id="post-100">
                    <div class="long">
                      <div class="head">
                        <div class="title">Re: SCP-173</div>
                        <div class="info"><span class="printuser"><a href="#">AgentA</a></span> <span class="odate">2026-12-01</span></div>
                      </div>
                      <div class="content"><p>经典条目！</p></div>
                    </div>
                  </div>
                  <div class="post-container">
                    <div class="post" id="post-101">
                      <div class="long">
                        <div class="head">
                          <div class="title">Re: SCP-173</div>
                          <div class="info"><span class="printuser"><a href="#">AgentB</a></span> <span class="odate">2026-12-02</span></div>
                        </div>
                        <div class="content"><blockquote><p>引用</p></blockquote><p>赞同</p></div>
                      </div>
                    </div>
                  </div>
                </div>
              </div>
            </body></html>
        """.trimIndent()
        val parsed = ScpHtmlParser.parseForumThreadHtml(
            rawHtml = html,
            threadUrl = "https://scp-wiki-cn.wikidot.com/forum/t-14023828/scp-173",
            requestedPage = 1
        )
        assertEquals("14023828", parsed.threadId)
        assertEquals(1, parsed.currentPage)
        assertEquals(4, parsed.totalPages)
        assertEquals(2, parsed.comments.size)
        assertEquals("AgentA", parsed.comments[0].author)
        assertEquals(0, parsed.comments[0].depth)
        assertEquals("AgentB", parsed.comments[1].author)
        assertEquals(1, parsed.comments[1].depth)
        assertTrue(parsed.comments[1].bodyText.contains("> 引用"))
    }

    @Test
    fun `FavoriteImporter parses YeLuo style JSON and plain text lists`() {
        val jsonBackup = """
            {
              "likeBoxes": [{"id": 2, "name": "神作收藏"}],
              "likes": [
                {"link": "/scp-173", "title": "SCP-173 - 雕像", "boxId": 2},
                {"link": "https://scp-wiki-cn.wikidot.com/scp-cn-1000", "title": "SCP-CN-1000", "like": 1},
                {"link": "/scp-999", "title": "未收藏", "like": 0}
              ]
            }
        """.trimIndent()
        val fromJson = FavoriteImporter.parsePlainText(jsonBackup)
        assertEquals(2, fromJson.size)
        assertEquals("scp-173", fromJson[0].slug)
        assertEquals("神作收藏", fromJson[0].groupName)
        assertEquals("scp-cn-1000", fromJson[1].slug)

        val fromText = FavoriteImporter.parsePlainText(
            """
            SCP-096 羞涩的人
            https://scp-wiki.wikidot.com/scp-3001
            /scp-cn-2000 混沌理论
            """.trimIndent()
        )
        assertEquals(3, fromText.size)
        assertEquals("en", fromText[1].site)
        assertEquals("scp-3001", fromText[1].slug)

        val htmlSlugJson = """
            {
              "types": [{"type_id": 5, "type_name": "最爱文档"}],
              "likes": [
                {"url": "/scp-cn-1990.html", "name": "SCP-CN-1990", "type_id": 5},
                {"url": "https://scp-wiki-cn.wikidot.com/scp-cn-3000.htm", "name": "众节点永垂不朽", "type_id": 5}
              ]
            }
        """.trimIndent()
        val fromHtmlSlug = FavoriteImporter.parsePlainText(htmlSlugJson)
        assertEquals(2, fromHtmlSlug.size)
        assertEquals("scp-cn-1990", fromHtmlSlug[0].slug)
        assertEquals("scp-cn-3000", fromHtmlSlug[1].slug)
    }

    @Test
    fun `reader scripts guard standalone interactive pages, collapsibles, and popup close controls`() {
        val enhancement = OriginalWebViewInjector.buildEnhancementScript(
            isDarkTheme = true,
            smartDarkAdapt = true,
            simplifyChrome = true,
            fontSizeSp = 16,
            lineHeight = 1.6f
        )
        assertTrue(enhancement.contains("isWikidotPage"))
        assertTrue(enhancement.contains("collapsible-block-link"))
        assertTrue(enhancement.contains("yui-nav"))
        assertTrue(enhancement.contains("__scpCloseActivePopups"))
        assertTrue(enhancement.contains("credit:backmodule"))
        assertTrue(enhancement.contains(".closest('#u-credit-view"))

        val isolate = OriginalWebViewInjector.buildIsolateFailedIframeScript(
            failingUrl = "https://scp-wiki-cn.wikidot.com/scp-cn-1990/html/abc1234567890",
            errorDesc = "ERR_CONNECTION_TIMED_OUT"
        )
        assertFalse(isolate.contains("offsetHeight <= 4"))
        assertFalse(isolate.contains("getComputedStyle(f).display === 'none'"))

        val cleanHtml = CleanHtmlTemplate.render(
            article = ScpArticle(
                site = "zh-cn",
                slug = "scp-173",
                url = "https://scp-wiki-cn.wikidot.com/scp-173",
                title = "SCP-173",
                rating = 100,
                tags = emptyList(),
                breadcrumbs = emptyList(),
                notFound = false,
                hasComplexCss = false,
                toc = emptyList(),
                images = emptyList(),
                excerpt = "",
                cleanHtml = "<p>正文</p>",
                rawHtml = "",
                fetchedAt = 0L
            ),
            isDark = false,
            fontSizeSp = 16,
            lineHeight = 1.6f
        )
        assertTrue(cleanHtml.contains("__scpCloseActivePopups"))
    }
}
