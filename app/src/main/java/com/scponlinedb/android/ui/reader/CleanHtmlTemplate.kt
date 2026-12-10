package com.scponlinedb.android.ui.reader

import com.scponlinedb.android.data.model.ScpArticle
import com.scponlinedb.android.ui.theme.DarkScpPalette
import com.scponlinedb.android.ui.theme.LightScpPalette
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

/**
 * Generates self-contained archival HTML for Clean Reader Mode with full dark/light
 * RAISA styling, interactive collapsibles, YUI tabsets, footnote jumps, and native bridge hooks.
 */
object CleanHtmlTemplate {

    private fun Color.toCssHex(): String = String.format("#%06X", 0xFFFFFF and this.toArgb())

    private fun esc(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    fun render(
        article: ScpArticle,
        isDark: Boolean,
        fontSizeSp: Int,
        lineHeight: Float
    ): String {
        val p = if (isDark) DarkScpPalette else LightScpPalette
        val bgApp = p.bgApp.toCssHex()
        val bgSurface = p.bgSurface.toCssHex()
        val bgElevated = p.bgElevated.toCssHex()
        val border = p.border.toCssHex()
        val borderStrong = p.borderStrong.toCssHex()
        val ink = p.inkPrimary.toCssHex()
        val inkSec = p.inkSecondary.toCssHex()
        val inkMuted = p.inkMuted.toCssHex()
        val crimson = p.crimson.toCssHex()
        val green = p.statusGreen.toCssHex()
        val crimsonSoft = if (isDark) "rgba(214, 50, 63, 0.16)" else "rgba(158, 20, 32, 0.09)"
        val greenSoft = if (isDark) "rgba(54, 163, 96, 0.16)" else "rgba(27, 122, 67, 0.10)"

        val breadcrumbsHtml = if (article.breadcrumbs.isNotEmpty()) {
            val links = article.breadcrumbs.joinToString(" <span class=\"sep\">/</span> ") { b ->
                """<a href="javascript:;" data-scp-site="${esc(b.site)}" data-scp-slug="${esc(b.slug)}">${esc(b.text)}</a>"""
            }
            """<nav class="breadcrumbs">$links</nav>"""
        } else ""

        val ratingHtml = article.rating?.let { r ->
            val sign = if (r >= 0) "+$r" else "$r"
            """<span class="pill rating">评分 $sign</span>"""
        } ?: ""

        val cacheBadgeHtml = when {
            article.fromCache -> """<span class="pill cached">离线档案</span>"""
            article.isCached -> """<span class="pill cached">已缓存</span>"""
            else -> ""
        }

        val tagsHtml = if (article.tags.isNotEmpty()) {
            val chips = article.tags.joinToString("") { tag ->
                """<button type="button" class="tag-chip" data-tag="${esc(tag)}">#${esc(tag)}</button>"""
            }
            """<div class="tags-row">$chips</div>"""
        } else ""

        val complexCssBanner = if (article.hasComplexCss) {
            """
            <div class="complex-banner">
              <div class="complex-banner-text">
                <strong>检测到复杂版式 / 交互组件</strong>
                <span>该条目包含自定义 CSS 主题、ACS 分级栏或内嵌脚本模块，建议使用原版渲染引擎查看完整效果。</span>
              </div>
              <button type="button" class="switch-btn" data-action="switch-original">切换原版渲染</button>
            </div>
            """.trimIndent()
        } else ""

        val commentCountLabel = article.commentCount?.let { "共 $it 条讨论" } ?: "查看 Wikidot 讨论串与读者评论"
        val commentBtnLabel = article.commentCount?.let { "查看评论 ($it)" } ?: "查看评论"
        val bottomCommentsCard = """
            <section class="discussion-card">
              <div class="discussion-card-info">
                <strong>文档讨论区 // DISCUSSION</strong>
                <span>$commentCountLabel</span>
              </div>
              <div class="discussion-card-actions">
                <button type="button" class="switch-btn" data-action="open-comments">$commentBtnLabel</button>
                <button type="button" class="ghost-btn" data-action="switch-original">原版页面</button>
              </div>
            </section>
        """.trimIndent()

        return """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=3.0" />
<title>${esc(article.title)}</title>
<style>
  :root {
    --bg: $bgApp;
    --surface: $bgSurface;
    --elevated: $bgElevated;
    --border: $border;
    --border-strong: $borderStrong;
    --ink: $ink;
    --ink-sec: $inkSec;
    --ink-muted: $inkMuted;
    --crimson: $crimson;
    --crimson-soft: $crimsonSoft;
    --green: $green;
    --green-soft: $greenSoft;
    --font-size: ${fontSizeSp}px;
    --line-height: $lineHeight;
  }
  * { box-sizing: border-box; }
  html, body {
    margin: 0; padding: 0;
    background: var(--bg);
    color: var(--ink);
    font-family: -apple-system, BlinkMacSystemFont, "Noto Sans CJK SC", "PingFang SC", sans-serif;
    font-size: var(--font-size);
    line-height: var(--line-height);
    -webkit-font-smoothing: antialiased;
    word-break: break-word;
  }
  article.dossier {
    max-width: 780px;
    margin: 0 auto;
    padding: 18px 16px 88px;
  }
  header.dossier-header {
    border-top: 3px solid var(--crimson);
    border-bottom: 1px solid var(--border-strong);
    padding: 14px 0 14px;
    margin-bottom: 20px;
  }
  .breadcrumbs {
    font-size: 12px;
    color: var(--ink-muted);
    margin-bottom: 8px;
    line-height: 1.5;
  }
  .breadcrumbs a { color: var(--ink-sec); text-decoration: none; }
  .breadcrumbs .sep { margin: 0 3px; opacity: 0.6; }
  h1.doc-title {
    margin: 0 0 10px;
    font-size: 1.55em;
    line-height: 1.28;
    font-weight: 800;
    letter-spacing: -0.01em;
    color: var(--ink);
  }
  .meta-row {
    display: flex; flex-wrap: wrap; gap: 6px; align-items: center;
    font-family: ui-monospace, "SFMono-Regular", Menlo, Consolas, monospace;
    font-size: 11.5px;
  }
  .pill {
    padding: 2px 7px; border-radius: 3px;
    border: 1px solid var(--border);
    background: var(--surface);
    color: var(--ink-sec);
  }
  .pill.branch {
    background: var(--crimson-soft);
    border-color: var(--crimson);
    color: var(--crimson);
    font-weight: 700;
  }
  .pill.rating { color: var(--green); background: var(--green-soft); border-color: var(--green); font-weight: 700; }
  .pill.cached { color: var(--green); border-color: var(--green); }
  .tags-row { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 10px; }
  .tag-chip {
    padding: 3px 8px; border-radius: 3px;
    border: 1px solid var(--border);
    background: var(--surface);
    color: var(--ink-sec);
    font-size: 11.5px;
    font-family: ui-monospace, monospace;
  }
  .complex-banner {
    display: flex; flex-direction: column; gap: 10px;
    padding: 12px 14px; margin-bottom: 18px;
    border: 1px solid var(--crimson);
    border-left: 4px solid var(--crimson);
    border-radius: 4px;
    background: var(--crimson-soft);
    font-size: 13px;
  }
  .complex-banner-text { display: flex; flex-direction: column; gap: 3px; }
  .complex-banner-text strong { color: var(--crimson); }
  .complex-banner-text span { color: var(--ink-sec); font-size: 12.5px; line-height: 1.5; }
  .switch-btn, .scp-inline-switch-btn {
    align-self: flex-start;
    padding: 6px 12px;
    border: none; border-radius: 3px;
    background: var(--crimson); color: #fff;
    font-weight: 600; font-size: 12.5px;
  }
  .reader-body p { margin: 0 0 1em; }
  .reader-body h1, .reader-body h2, .reader-body h3, .reader-body h4 {
    margin: 1.4em 0 0.6em; line-height: 1.35; font-weight: 700; color: var(--ink);
  }
  .reader-body h1 { font-size: 1.35em; border-bottom: 1px solid var(--border); padding-bottom: 5px; }
  .reader-body h2 { font-size: 1.2em; }
  .reader-body h3 { font-size: 1.08em; }
  .reader-body a { color: var(--crimson); text-decoration: none; border-bottom: 1px dotted var(--crimson); }
  .reader-body hr { border: none; border-top: 1px solid var(--border-strong); margin: 22px 0; }
  .reader-body blockquote {
    margin: 14px 0; padding: 12px 14px;
    border: 1px solid var(--border);
    border-left: 3px solid var(--crimson);
    border-radius: 3px;
    background: var(--surface);
  }
  .reader-body blockquote > :last-child { margin-bottom: 0; }
  .reader-body pre, .reader-body code {
    font-family: ui-monospace, Menlo, Consolas, monospace;
    font-size: 0.88em;
    background: var(--surface);
  }
  .reader-body code { padding: 1px 5px; border: 1px solid var(--border); border-radius: 3px; }
  .reader-body pre { padding: 12px; overflow-x: auto; border: 1px solid var(--border); border-radius: 4px; }
  .reader-body pre code { border: none; padding: 0; background: transparent; }
  .reader-body img {
    max-width: 100%;
    height: auto;
    border-radius: 3px;
    mix-blend-mode: normal !important;
  }
  ${if (isDark) ".reader-body img.scp-img-paper { background-color: rgba(244, 243, 238, 0.92); padding: 2px; }" else ""}
  .reader-body .scp-image-block {
    margin: 16px auto; max-width: 100%;
    border: 1px solid var(--border-strong);
    background: var(--surface);
    border-radius: 4px; overflow: hidden;
  }
  .reader-body .scp-image-block img { display: block; width: 100%; border-radius: 0; }
  .reader-body .scp-img-fallback {
    display: flex; align-items: center; justify-content: center; gap: 6px;
    padding: 10px 12px; margin: 8px 0;
    border: 1px dashed var(--border-strong); border-radius: 4px;
    background: var(--surface); color: var(--ink-muted);
    font-size: 12.5px; cursor: pointer; text-align: center;
  }
  .reader-body sup.footnoteref {
    line-height: 0;
    vertical-align: super;
  }
  .reader-body sup.footnoteref a.footnoteref,
  .reader-body a[data-footnote-target],
  .reader-body .fnnum {
    display: inline-block;
    padding: 0 4px;
    margin: 0 1px;
    border: 1px solid var(--crimson);
    border-radius: 3px;
    background: var(--crimson-soft);
    color: var(--crimson) !important;
    font-size: 0.78em;
    font-weight: 700;
    line-height: 1.35;
    text-decoration: none;
    cursor: pointer;
  }
  .reader-body .fncon { display: none; }
  .scp-fn-backdrop {
    position: fixed; inset: 0; z-index: 9998;
    background: rgba(0, 0, 0, ${if (isDark) "0.35" else "0.14"});
    display: none;
  }
  .scp-fn-backdrop.visible { display: block; }
  .scp-fn-popover {
    position: fixed; z-index: 9999;
    max-width: min(360px, calc(100vw - 24px));
    min-width: 220px;
    max-height: 55vh;
    overflow-y: auto;
    border: 1px solid var(--border-strong);
    border-top: 3px solid var(--crimson);
    border-radius: 5px;
    background: var(--surface);
    color: var(--ink);
    box-shadow: 0 10px 28px rgba(0, 0, 0, ${if (isDark) "0.55" else "0.22"});
    padding: 10px 12px;
    font-size: 0.88em;
    line-height: 1.6;
    display: none;
  }
  .scp-fn-popover.visible { display: block; }
  .scp-fn-popover-head {
    display: flex; align-items: center; justify-content: space-between; gap: 8px;
    padding-bottom: 6px; margin-bottom: 8px;
    border-bottom: 1px solid var(--border);
    font-family: ui-monospace, Menlo, Consolas, monospace;
    font-size: 11.5px;
  }
  .scp-fn-popover-title { color: var(--crimson); font-weight: 700; }
  .scp-fn-popover-actions { display: flex; align-items: center; gap: 8px; }
  .scp-fn-btn {
    border: 1px solid var(--border); background: var(--bg);
    color: var(--ink-sec); border-radius: 3px;
    padding: 2px 7px; font-size: 11px; cursor: pointer;
  }
  .scp-fn-popover-body p { margin: 0 0 6px; }
  .scp-fn-popover-body p:last-child { margin-bottom: 0; }
  .scp-fn-popover-body a { color: var(--crimson); text-decoration: none; border-bottom: 1px dotted var(--crimson); }
  .discussion-card {
    margin-top: 28px;
    padding: 13px 14px;
    border: 1px solid var(--border-strong);
    border-left: 3px solid var(--crimson);
    border-radius: 4px;
    background: var(--surface);
    display: flex;
    flex-direction: column;
    gap: 10px;
  }
  .discussion-card-info { display: flex; flex-direction: column; gap: 2px; }
  .discussion-card-info strong {
    font-size: 13px;
    color: var(--ink);
    font-family: ui-monospace, Menlo, Consolas, monospace;
  }
  .discussion-card-info span { font-size: 12px; color: var(--ink-sec); }
  .discussion-card-actions { display: flex; flex-wrap: wrap; gap: 8px; align-items: center; }
  .ghost-btn {
    padding: 6px 12px;
    border: 1px solid var(--border-strong);
    border-radius: 3px;
    background: var(--bg);
    color: var(--ink);
    font-weight: 600;
    font-size: 12.5px;
  }
  .reader-body .scp-image-caption {
    padding: 8px 10px; font-size: 0.84em; text-align: center;
    color: var(--ink-sec); border-top: 1px solid var(--border);
  }
  .reader-body .scp-image-caption p { margin: 0; }
  .reader-body .collapsible-block {
    margin: 14px 0; padding: 10px 12px;
    border: 1px solid var(--border);
    border-radius: 4px;
    background: var(--surface);
  }
  .reader-body .collapsible-block-link {
    display: inline-block; color: var(--crimson); font-weight: 700;
    border-bottom: none; padding: 2px 0;
  }
  .reader-body .collapsible-block-unfolded-link {
    margin-bottom: 10px; padding-bottom: 6px; border-bottom: 1px dashed var(--border);
  }
  .reader-body .yui-navset { margin: 16px 0; }
  .reader-body .yui-nav {
    list-style: none; padding: 0; margin: 0;
    display: flex; flex-wrap: wrap; gap: 4px;
    border-bottom: 1px solid var(--border-strong);
  }
  .reader-body .yui-nav li a {
    display: block; padding: 7px 12px;
    border: 1px solid transparent; border-bottom: none;
    border-radius: 3px 3px 0 0;
    color: var(--ink-sec); font-size: 0.9em;
  }
  .reader-body .yui-nav li a em { font-style: normal; }
  .reader-body .yui-nav li.selected a {
    background: var(--surface); border-color: var(--border-strong);
    color: var(--crimson); font-weight: 700;
  }
  .reader-body .yui-content {
    padding: 14px; background: var(--surface);
    border: 1px solid var(--border-strong); border-top: none;
    border-radius: 0 0 4px 4px;
  }
  .reader-body table { width: 100%; border-collapse: collapse; margin: 14px 0; font-size: 0.9em; display: block; overflow-x: auto; }
  .reader-body th, .reader-body td { border: 1px solid var(--border-strong); padding: 7px 9px; text-align: left; }
  .reader-body th { background: var(--elevated); font-weight: 700; }
  .reader-body table:has(#toc) { display: block; border: none; margin: 12px 0; overflow: visible; }
  .reader-body table:has(#toc) tr, .reader-body table:has(#toc) td { display: block; border: none; padding: 0; }
  .reader-body #toc {
    width: 100%; padding: 12px 14px;
    border: 1px solid var(--border-strong); border-left: 3px solid var(--crimson);
    border-radius: 4px; background: var(--surface);
  }
  .reader-body #toc .title { font-weight: 700; margin-bottom: 6px; color: var(--ink); }
  .reader-body #toc #toc-action-bar { float: right; font-size: 0.85em; }
  .reader-body #toc-list > div { margin: 4px 0 !important; }
  .reader-body .list-pages-box { clear: both; }
  .reader-body .pager {
    display: flex; flex-wrap: wrap; gap: 6px; align-items: center;
    margin: 12px 0 4px; font-size: 0.85em;
  }
  .reader-body .pager .pager-no { margin-right: 4px; opacity: 0.8; }
  .reader-body .pager .current {
    padding: 2px 8px; border-radius: 3px;
    background: var(--crimson); color: #fff !important; font-weight: 700;
  }
  .reader-body .pager .target a {
    display: inline-block; padding: 2px 8px; border-radius: 3px;
    border: 1px solid var(--border-strong); border-bottom: 1px solid var(--border-strong);
    text-decoration: none;
  }
  @media screen and (max-width: 680px) {
    .reader-body div[style*="float"] {
      float: none !important;
      width: 100% !important;
      max-width: 100% !important;
      height: auto !important;
      margin-left: 0 !important;
      margin-right: 0 !important;
      clear: both !important;
    }
  }
  .reader-body .footnotes-footer {
    margin-top: 26px; padding-top: 12px;
    border-top: 1px solid var(--border);
    font-size: 0.88em; color: var(--ink-sec);
  }
  .reader-body .footnotes-footer .title { font-weight: 700; color: var(--ink); margin-bottom: 6px; }
  .reader-body .footer-wikiwalk-nav {
    margin-top: 26px; padding: 10px 12px; text-align: center;
    background: var(--surface); border: 1px solid var(--border); border-radius: 4px; font-weight: 600;
  }
  .reader-body .scp-iframe-notice {
    margin: 14px 0; padding: 12px;
    border: 1px dashed var(--crimson); border-radius: 4px;
    background: var(--crimson-soft);
    display: flex; flex-direction: column; gap: 8px; font-size: 13px;
  }
  footer.license-footer {
    margin-top: 32px; padding-top: 14px;
    border-top: 1px solid var(--border);
    font-size: 11.5px; color: var(--ink-muted);
    font-family: ui-monospace, monospace;
    line-height: 1.6;
  }
  footer.license-footer a { color: var(--ink-sec); }
</style>
</head>
<body>
  <article class="dossier">
    <header class="dossier-header">
      $breadcrumbsHtml
      <h1 class="doc-title">${esc(article.title)}</h1>
      <div class="meta-row">
        <span class="pill branch">${esc(com.scponlinedb.android.data.model.SiteRegistry.get(article.site).shortBadge)}</span>
        <span class="pill">${esc(article.originBranch.shortLabel)}</span>
        <span class="pill">/${esc(article.slug)}</span>
        $ratingHtml
        $cacheBadgeHtml
      </div>
      $tagsHtml
    </header>
    $complexCssBanner
    <div class="reader-body">${article.cleanHtml}</div>
    $bottomCommentsCard
    <footer class="license-footer">
      <div>SOURCE: <a href="${esc(article.url)}">${esc(article.url)}</a></div>
      <div>LICENSE: CC BY-SA 3.0 · SCP Foundation Wiki</div>
    </footer>
  </article>
  <div id="scp-fn-backdrop" class="scp-fn-backdrop"></div>
  <div id="scp-fn-popover" class="scp-fn-popover" role="dialog" aria-live="polite">
    <div class="scp-fn-popover-head">
      <span id="scp-fn-title" class="scp-fn-popover-title">脚注</span>
      <div class="scp-fn-popover-actions">
        <button type="button" id="scp-fn-jump" class="scp-fn-btn">定位底部</button>
        <button type="button" id="scp-fn-close" class="scp-fn-btn">关闭</button>
      </div>
    </div>
    <div id="scp-fn-body" class="scp-fn-popover-body"></div>
  </div>
<script>
(function() {
  var PROXY_BASE = 'https://appassets.androidplatform.net/img-proxy?url=';

  function buildImageCandidates(origUrl) {
    if (!origUrl || origUrl.indexOf('data:') === 0 || origUrl.indexOf('https://appassets.androidplatform.net/') === 0) {
      return [];
    }
    var list = [];
    function add(u, ref) {
      if (!u) return;
      for (var i = 0; i < list.length; i++) {
        if (list[i].url === u && list[i].ref === ref) return;
      }
      list.push({ url: u, ref: ref });
    }
    var altProto = origUrl.indexOf('https://') === 0
      ? 'http://' + origUrl.substring(8)
      : (origUrl.indexOf('http://') === 0 ? 'https://' + origUrl.substring(7) : '');
    if (altProto) add(altProto, 'no-referrer');
    var wd = origUrl.match(/^https?:\/\/([a-z0-9-]+)\.wdfiles\.com(\/local--files\/.*)$/i);
    if (wd) {
      add('https://' + wd[1] + '.wikidot.com' + wd[2], 'no-referrer');
      add('http://' + wd[1] + '.wdfiles.com' + wd[2], 'no-referrer');
    }
    var wk = origUrl.match(/^https?:\/\/([a-z0-9-]+)\.wikidot\.com(\/local--files\/.*)$/i);
    if (wk) {
      add('https://' + wk[1] + '.wdfiles.com' + wk[2], 'no-referrer');
      add('http://' + wk[1] + '.wdfiles.com' + wk[2], 'no-referrer');
    }
    add(origUrl, 'origin-when-cross-origin');
    add(PROXY_BASE + encodeURIComponent(origUrl), 'no-referrer');
    return list;
  }

  function applyDarkPaperBacking(im) {
    if (!${isDark}) return;
    if (im.closest('.printuser')) return;
    var src = (im.getAttribute('data-orig-src') || im.getAttribute('src') || '').toLowerCase();
    var isLikelyTransparent = /\.(png|svg|gif)(\?|#|$)/i.test(src) || !!im.closest('.scp-image-block');
    if (isLikelyTransparent && (im.naturalWidth === 0 || (im.naturalWidth > 28 && im.naturalHeight > 28))) {
      im.classList.add('scp-img-paper');
    }
  }

  function showImageFallback(im) {
    if (im.__scpFallbackEl) {
      im.__scpFallbackEl.style.display = 'flex';
      return;
    }
    var alt = (im.getAttribute('alt') || '图片资源').trim();
    var box = document.createElement('div');
    box.className = 'scp-img-fallback';
    box.textContent = '[ ' + alt + ' 加载失败 · 点击重试 ]';
    box.addEventListener('click', function() {
      box.style.display = 'none';
      im.style.display = '';
      im.__scpStep = 0;
      var orig = im.getAttribute('data-orig-src') || im.getAttribute('src') || '';
      im.src = PROXY_BASE + encodeURIComponent(orig) + '&t=' + Date.now();
    });
    im.__scpFallbackEl = box;
    im.style.display = 'none';
    if (im.parentNode) im.parentNode.insertBefore(box, im.nextSibling);
  }

  function advanceImageFallback(im) {
    var orig = im.getAttribute('data-orig-src') || im.getAttribute('src') || '';
    if (!im.__scpQueue) {
      im.__scpQueue = buildImageCandidates(orig);
      im.__scpStep = 0;
    }
    if (im.__scpStep < im.__scpQueue.length) {
      var next = im.__scpQueue[im.__scpStep++];
      try { im.referrerPolicy = next.ref; } catch (_) {}
      im.src = next.url;
      return;
    }
    showImageFallback(im);
  }

  document.querySelectorAll('.reader-body img').forEach(function(im) {
    if (!im.getAttribute('data-orig-src')) {
      im.setAttribute('data-orig-src', im.getAttribute('src') || im.getAttribute('data-src') || '');
    }
    im.referrerPolicy = 'no-referrer';
    im.loading = 'eager';
    im.addEventListener('load', function() {
      if (im.__scpFallbackEl) im.__scpFallbackEl.style.display = 'none';
      im.style.display = '';
      applyDarkPaperBacking(im);
    });
    im.addEventListener('error', function() {
      advanceImageFallback(im);
    });
    if (im.complete) {
      if (im.naturalWidth === 0) {
        advanceImageFallback(im);
      } else {
        applyDarkPaperBacking(im);
      }
    }
  });

  // Prevent fixed-height link boxes (e.g. canon hubs with height:30em) from overflowing & overlapping
  document.querySelectorAll('.reader-body div[style]').forEach(function(el) {
    if (el.style.height && el.style.height !== 'auto' && el.scrollHeight > el.clientHeight + 6 && el.querySelector('a, li, p')) {
      el.style.height = 'auto';
      el.style.overflow = 'visible';
    }
  });

  if (${isDark}) {
    function parseRgbColor(str) {
      var m = str && str.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?\)/i);
      if (!m) return null;
      var a = m[4] !== undefined ? parseFloat(m[4]) : 1;
      return { r: parseInt(m[1], 10), g: parseInt(m[2], 10), b: parseInt(m[3], 10), a: a };
    }
    function rgbLum(c) {
      return (0.299 * c.r + 0.587 * c.g + 0.114 * c.b) / 255;
    }
    function effectiveBgLum(el) {
      var cur = el;
      while (cur && cur !== document.documentElement) {
        var bg = parseRgbColor(window.getComputedStyle(cur).backgroundColor);
        if (bg && bg.a >= 0.25) return rgbLum(bg);
        cur = cur.parentElement;
      }
      return 0.08;
    }
    function liftColorForDarkBg(c) {
      // Lift dark inline ink colors (e.g. #0000FF blue on SCP-2998/offset/1) while keeping hue clear
      var maxCh = Math.max(c.r, c.g, c.b);
      var minCh = Math.min(c.r, c.g, c.b);
      if (maxCh - minCh < 25) return '#E2E5EB';
      var boost = 0.52;
      var nr = Math.round(c.r + (255 - c.r) * boost);
      var ng = Math.round(c.g + (255 - c.g) * boost);
      var nb = Math.round(c.b + (255 - c.b) * boost);
      return 'rgb(' + nr + ',' + ng + ',' + nb + ')';
    }

    document.querySelectorAll('.reader-body [style]').forEach(function(el) {
      var bg = parseRgbColor(window.getComputedStyle(el).backgroundColor);
      if (bg && bg.a >= 0.25) {
        var bgLum = rgbLum(bg);
        if (bgLum > 0.55) {
          var fg = parseRgbColor(window.getComputedStyle(el).color);
          var fgLum = fg ? rgbLum(fg) : 1;
          if (fgLum > 0.45) {
            el.style.color = '#1B1C20';
            el.querySelectorAll('*').forEach(function(ch) {
              if (!ch.style.color) ch.style.color = '#1B1C20';
            });
          }
          return;
        }
      }
      if (el.style.color) {
        var effBg = effectiveBgLum(el);
        var fg2 = parseRgbColor(window.getComputedStyle(el).color);
        if (effBg < 0.35 && fg2 && rgbLum(fg2) < 0.38) {
          el.style.color = liftColorForDarkBg(fg2);
        }
      }
    });
  }

  document.querySelectorAll('.yui-navset').forEach(function(navset) {
    var lis = Array.from(navset.querySelectorAll(':scope > .yui-nav > li'));
    var panels = Array.from(navset.querySelectorAll(':scope > .yui-content > div'));
    if (!lis.length || !panels.length) return;
    var activeIdx = lis.findIndex(function(li) { return li.classList.contains('selected'); });
    if (activeIdx < 0) activeIdx = 0;
    lis.forEach(function(li, i) { li.classList.toggle('selected', i === activeIdx); });
    panels.forEach(function(p, i) { p.style.display = i === activeIdx ? 'block' : 'none'; });
  });

  var fnBackdrop = document.getElementById('scp-fn-backdrop');
  var fnPopover = document.getElementById('scp-fn-popover');
  var fnTitle = document.getElementById('scp-fn-title');
  var fnBody = document.getElementById('scp-fn-body');
  var fnJump = document.getElementById('scp-fn-jump');
  var fnClose = document.getElementById('scp-fn-close');
  var activeFnTrigger = null;
  var activeFnTargetId = null;

  function closeFootnotePopover() {
    if (fnPopover) fnPopover.classList.remove('visible');
    if (fnBackdrop) fnBackdrop.classList.remove('visible');
    activeFnTrigger = null;
    activeFnTargetId = null;
  }

  window.__scpCloseActivePopups = function() {
    if (fnPopover && fnPopover.classList.contains('visible')) {
      closeFootnotePopover();
      return true;
    }
    return false;
  };

  function showFootnotePopover(triggerEl, label, htmlContent, targetId) {
    if (!fnPopover || !fnBody) return;
    if (activeFnTrigger === triggerEl && fnPopover.classList.contains('visible')) {
      closeFootnotePopover();
      return;
    }
    activeFnTrigger = triggerEl;
    activeFnTargetId = targetId || null;
    fnTitle.textContent = label ? ('脚注 #' + label) : '备注 / Footnote';
    fnBody.innerHTML = htmlContent;
    if (fnJump) fnJump.style.display = targetId ? 'inline-block' : 'none';

    fnPopover.style.visibility = 'hidden';
    fnPopover.classList.add('visible');
    if (fnBackdrop) fnBackdrop.classList.add('visible');

    var rect = triggerEl.getBoundingClientRect();
    var vw = window.innerWidth || document.documentElement.clientWidth || 360;
    var vh = window.innerHeight || document.documentElement.clientHeight || 640;
    var pw = fnPopover.offsetWidth || 280;
    var ph = fnPopover.offsetHeight || 120;

    var left = Math.max(12, Math.min(vw - pw - 12, rect.left + rect.width / 2 - pw / 2));
    var top = rect.bottom + 8;
    if (top + ph > vh - 16) {
      top = Math.max(12, rect.top - ph - 8);
    }
    fnPopover.style.left = Math.round(left) + 'px';
    fnPopover.style.top = Math.round(top) + 'px';
    fnPopover.style.visibility = 'visible';
  }

  if (fnBackdrop) fnBackdrop.addEventListener('click', closeFootnotePopover);
  if (fnClose) fnClose.addEventListener('click', closeFootnotePopover);
  if (fnJump) {
    fnJump.addEventListener('click', function() {
      var id = activeFnTargetId;
      closeFootnotePopover();
      if (id) {
        var el = document.getElementById(id);
        if (el) el.scrollIntoView({ behavior: 'smooth', block: 'center' });
      }
    });
  }

  function extractFootnoteHtml(targetEl) {
    var clone = targetEl.cloneNode(true);
    var backLink = clone.querySelector('a[data-footnote-back], a:first-child');
    if (backLink && /^\d+$/.test((backLink.textContent || '').trim())) {
      var nextSib = backLink.nextSibling;
      backLink.remove();
      if (nextSib && nextSib.nodeType === 3) {
        nextSib.textContent = nextSib.textContent.replace(/^\s*[\.\):：]\s*/, '');
      }
    }
    return clone.innerHTML.trim();
  }

  document.addEventListener('click', function(e) {
    var commentsBtn = e.target.closest('[data-action="open-comments"]');
    if (commentsBtn) {
      e.preventDefault();
      if (window.ScpNativeBridge && window.ScpNativeBridge.openComments) {
        window.ScpNativeBridge.openComments();
      }
      return;
    }

    var switchBtn = e.target.closest('[data-action="switch-original"]');
    if (switchBtn) {
      e.preventDefault();
      if (window.ScpNativeBridge) window.ScpNativeBridge.switchToOriginal();
      return;
    }

    var tagBtn = e.target.closest('.tag-chip[data-tag]');
    if (tagBtn) {
      e.preventDefault();
      if (window.ScpNativeBridge) window.ScpNativeBridge.onTagClick(tagBtn.getAttribute('data-tag'));
      return;
    }

    // Collapsible blocks
    var collLink = e.target.closest('.collapsible-block-link');
    if (collLink) {
      e.preventDefault();
      var block = collLink.closest('.collapsible-block');
      if (block) {
        var folded = block.querySelector(':scope > .collapsible-block-folded');
        var unfolded = block.querySelector(':scope > .collapsible-block-unfolded');
        if (folded && unfolded) {
          var isCurrentlyFolded = unfolded.style.display === 'none' || window.getComputedStyle(unfolded).display === 'none';
          folded.style.display = isCurrentlyFolded ? 'none' : 'block';
          unfolded.style.display = isCurrentlyFolded ? 'block' : 'none';
        }
      }
      return;
    }

    // YUI tabs
    var tabLink = e.target.closest('.yui-nav > li > a');
    if (tabLink) {
      e.preventDefault();
      var li = tabLink.parentElement;
      var navset = li.closest('.yui-navset');
      if (navset) {
        var lis = Array.from(navset.querySelectorAll(':scope > .yui-nav > li'));
        var panels = Array.from(navset.querySelectorAll(':scope > .yui-content > div'));
        var idx = lis.indexOf(li);
        if (idx >= 0) {
          lis.forEach(function(item, i) { item.classList.toggle('selected', i === idx); });
          panels.forEach(function(panel, i) { panel.style.display = i === idx ? 'block' : 'none'; });
        }
      }
      return;
    }

    // Footnotes: show floating popover note instead of jumping straight to bottom
    var fnRef = e.target.closest('a[data-footnote-target], a.footnoteref');
    if (fnRef) {
      e.preventDefault();
      var targetId = fnRef.getAttribute('data-footnote-target');
      if (!targetId) {
        var refId = fnRef.id || '';
        if (refId.indexOf('footnoteref-') === 0) {
          targetId = 'footnote-' + refId.substring(12);
        } else {
          var num = (fnRef.textContent || '').trim();
          if (/^\d+$/.test(num)) targetId = 'footnote-' + num;
        }
      }
      var target = targetId ? document.getElementById(targetId) : null;
      if (target) {
        var noteHtml = extractFootnoteHtml(target);
        var labelNum = (fnRef.textContent || '').trim();
        showFootnotePopover(fnRef, labelNum, noteHtml, targetId);
      }
      return;
    }
    var fnNum = e.target.closest('.fnnum');
    if (fnNum) {
      var fnCon = fnNum.nextElementSibling;
      if (fnCon && fnCon.classList && fnCon.classList.contains('fncon')) {
        e.preventDefault();
        showFootnotePopover(fnNum, (fnNum.textContent || '').trim(), fnCon.innerHTML.trim(), null);
        return;
      }
    }
    var fnBack = e.target.closest('a[data-footnote-back]');
    if (fnBack) {
      e.preventDefault();
      var back = document.getElementById(fnBack.getAttribute('data-footnote-back'));
      if (back) back.scrollIntoView({ behavior: 'smooth', block: 'center' });
      return;
    }

    // In-page TOC / anchor jumps (#toc0, #toc1, etc.)
    var anchorLink = e.target.closest('a[href^="#"]');
    if (anchorLink && !anchorLink.hasAttribute('data-scp-slug')) {
      var hashId = (anchorLink.getAttribute('href') || '').substring(1);
      if (hashId) {
        var anchorTarget = document.getElementById(hashId);
        if (anchorTarget) {
          e.preventDefault();
          anchorTarget.scrollIntoView({ behavior: 'smooth', block: 'start' });
          return;
        }
      }
    }

    // Internal SCP links
    var scpLink = e.target.closest('a[data-scp-slug]');
    if (scpLink) {
      e.preventDefault();
      var sSite = scpLink.getAttribute('data-scp-site') || '${esc(article.site)}';
      var sSlug = scpLink.getAttribute('data-scp-slug');
      if (sSlug && window.ScpNativeBridge) {
        window.ScpNativeBridge.openInternalArticle(sSite, sSlug);
      }
    }
  });

  var scrollTimer = null;
  window.addEventListener('scroll', function() {
    if (scrollTimer) clearTimeout(scrollTimer);
    scrollTimer = setTimeout(function() {
      var y = window.scrollY || document.documentElement.scrollTop || 0;
      var maxY = Math.max(1, document.documentElement.scrollHeight - window.innerHeight);
      var ratio = Math.max(0, Math.min(1, y / maxY));
      if (window.ScpNativeBridge && window.ScpNativeBridge.onScrollProgress) {
        window.ScpNativeBridge.onScrollProgress(ratio);
      }
    }, 450);
  }, { passive: true });
})();
</script>
</body>
</html>
        """.trimIndent()
    }
}
