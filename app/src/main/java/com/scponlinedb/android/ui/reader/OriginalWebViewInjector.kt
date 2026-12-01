package com.scponlinedb.android.ui.reader

/**
 * Generates safe, idempotent JavaScript injected into the Original Wikidot WebView.
 * Preserves complex SCP CSS themes (Black Highlighter, Basalt, ACS, custom themes)
 * while providing luminance-aware dark adaptation, optional chrome simplification,
 * collapsible toggling, scroll sync, and live page metadata extraction.
 */
object OriginalWebViewInjector {

    fun buildEnhancementScript(
        isDarkTheme: Boolean,
        smartDarkAdapt: Boolean,
        simplifyChrome: Boolean,
        fontSizeSp: Int,
        lineHeight: Float
    ): String {
        val safeFont = fontSizeSp.coerceIn(13, 24)
        val safeLine = lineHeight.coerceIn(1.4f, 2.2f)
        return """
            (function() {
              try {
                // Ensure mobile viewport exists without overriding custom theme viewports
                if (!document.querySelector('meta[name="viewport"]')) {
                  var vp = document.createElement('meta');
                  vp.name = 'viewport';
                  vp.content = 'width=device-width, initial-scale=1.0, maximum-scale=3.0';
                  (document.head || document.documentElement).appendChild(vp);
                }

                // Compute luminance of background to avoid inverting already-dark SCP themes
                function parseRgb(str) {
                  if (!str) return null;
                  var m = str.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?\)/i);
                  if (!m) return null;
                  var a = m[4] !== undefined ? parseFloat(m[4]) : 1;
                  if (a < 0.15) return null;
                  return [parseInt(m[1], 10), parseInt(m[2], 10), parseInt(m[3], 10)];
                }

                function detectDarkThemePage() {
                  var targets = [
                    document.getElementById('main-content'),
                    document.getElementById('content-wrap'),
                    document.getElementById('container-wrap'),
                    document.body,
                    document.documentElement
                  ];
                  for (var i = 0; i < targets.length; i++) {
                    var el = targets[i];
                    if (!el) continue;
                    var rgb = parseRgb(window.getComputedStyle(el).backgroundColor);
                    if (rgb) {
                      var lum = (0.299 * rgb[0] + 0.587 * rgb[1] + 0.114 * rgb[2]) / 255;
                      return lum < 0.36;
                    }
                  }
                  return false;
                }

                var styleId = 'scp-online-db-enhancements';
                var styleEl = document.getElementById(styleId);
                if (!styleEl) {
                  styleEl = document.createElement('style');
                  styleEl.id = styleId;
                  (document.head || document.documentElement).appendChild(styleEl);
                }

                // Clear prior inversion briefly before sampling true background color
                styleEl.textContent = '';
                var pageAlreadyDark = detectDarkThemePage();
                var applyDarkInvert = ${isDarkTheme} && ${smartDarkAdapt} && !pageAlreadyDark;

                var rules = [];

                // Responsive mobile reading guardrails (non-destructive for complex CSS)
                rules.push(
                  'html, body { max-width: 100vw; overflow-x: hidden; -webkit-text-size-adjust: 100%; }' +
                  '#page-content img { max-width: 100%; height: auto; }' +
                  '#page-content table { max-width: 100%; }'
                )

                // Always drop ad slots — they never belong in a reading view and
                // some creatives paint a large translucent block over the article.
                rules.push(
                  '[id^="wad-"], [id*="nitro"], [id^="google_ads"], ins.adsbygoogle, ' +
                  '#header-extra-div-1, #header-extra-div-2, #header-extra-div-3, ' +
                  '.wd-adunit, #ad-container, #bottom-area, #skrollr-body > .ad-slot {' +
                  '  display: none !important;' +
                  '}'
                );

                // Gentle font-size scaling only when user moves off default 16sp
                if (${safeFont} !== 16) {
                  rules.push(
                    '#page-content p, #page-content li, #page-content blockquote {' +
                    '  font-size: ${safeFont}px;' +
                    '  line-height: ${safeLine};' +
                    '}'
                  );
                }

                // Optional chrome simplification (keeps rating & page-options usable for logged-in accounts!)
                if (${simplifyChrome}) {
                  rules.push(
                    '#header, #side-bar, #footer, #license-area, #navi-bar, #navi-bar-shadow, ' +
                    '.wd-adunit, #footer-bar, #extrac-div-1, #extrac-div-2, #extrac-div-3, ' +
                    '#top-bar, #search-top-box {' +
                    '  display: none !important;' +
                    '}' +
                    // Sigma-9 (SCP-CN 默认主题) 的 #container-wrap 顶部带一条深色装饰带：
                    // 网页版靠 #content-wrap 的上外边距把正文推到深色带下方，而我们把外边距
                    // 归零后正文正好压在深色带上，浅色下看起来像"半透明黑块盖住正文"，
                    // 深色反色后又变成浅粉色脏块。这里直接把该装饰图去掉。
                    (pageAlreadyDark ? '' : '#container-wrap { background-image: none !important; }') +
                    '#content-wrap {' +
                    '  margin: 0 auto !important;' +
                    '  padding: 12px 14px 48px !important;' +
                    '  width: 100% !important;' +
                    '  max-width: 100% !important;' +
                    '  box-sizing: border-box !important;' +
                    '}' +
                    '#main-content {' +
                    '  margin: 0 auto !important;' +
                    '  padding: 0 !important;' +
                    '  width: 100% !important;' +
                    '  max-width: 100% !important;' +
                    '}'
                  );
                }

                if (applyDarkInvert) {
                  rules.push(
                    'html {' +
                    '  filter: invert(0.90) hue-rotate(180deg) !important;' +
                    '  background-color: #0e1013 !important;' +
                    '}' +
                    'img, video, canvas, iframe, picture, svg {' +
                    '  filter: invert(1) hue-rotate(180deg) !important;' +
                    '}'
                  );
                }

                styleEl.textContent = rules.join('\n');

                // Report live page metadata to Android container
                if (window.ScpNativeBridge && window.ScpNativeBridge.onPageMeta) {
                  var titleEl = document.querySelector('#page-title');
                  var title = titleEl ? titleEl.textContent.trim() : document.title.replace(/\s*-\s*SCP.*$/i, '').trim();
                  var rateEl = document.querySelector('.page-rate-widget-box .number, .rate-points .number, .creditRate .number');
                  var rating = '';
                  if (rateEl) {
                    var rm = rateEl.textContent.match(/[+-]?\d+/);
                    if (rm) rating = rm[0];
                  }
                  window.ScpNativeBridge.onPageMeta(title || '', rating, pageAlreadyDark);
                }

                // Install single scroll progress listener
                if (!window.__scpScrollBound) {
                  window.__scpScrollBound = true;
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
                }
              } catch (e) {}
            })();
        """.trimIndent()
    }

    fun buildToggleCollapsiblesScript(expand: Boolean): String = """
        (function() {
          var blocks = document.querySelectorAll('.collapsible-block');
          for (var i = 0; i < blocks.length; i++) {
            var folded = blocks[i].querySelector(':scope > .collapsible-block-folded');
            var unfolded = blocks[i].querySelector(':scope > .collapsible-block-unfolded');
            if (folded && unfolded) {
              folded.style.display = ${if (expand) "'none'" else "'block'"};
              unfolded.style.display = ${if (expand) "'block'" else "'none'"};
            }
          }
        })();
    """.trimIndent()

    fun buildScrollRestoreScript(ratio: Float): String {
        val clamped = ratio.coerceIn(0f, 1f)
        return """
            (function() {
              var maxY = Math.max(1, document.documentElement.scrollHeight - window.innerHeight);
              var target = Math.round(maxY * $clamped);
              if (target > 40) window.scrollTo(0, target);
            })();
        """.trimIndent()
    }
}
