package com.scponlinedb.android.ui.reader

/**
 * Generates safe, idempotent JavaScript injected into the Original Wikidot WebView.
 * Preserves complex SCP CSS themes (Black Highlighter, Basalt, ACS, custom themes)
 * while fixing mobile grid/viewport overflow, providing luminance-aware dark adaptation,
 * optional chrome simplification, collapsible toggling, scroll sync, and metadata extraction.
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
                // Normalize viewport to prevent Android WebView overview zoom-out right-edge blank strips
                var vp = document.querySelector('meta[name="viewport"]');
                if (!vp) {
                  vp = document.createElement('meta');
                  vp.name = 'viewport';
                  (document.head || document.documentElement).appendChild(vp);
                }
                vp.content = 'width=device-width, initial-scale=1.0, maximum-scale=3.0';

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

                styleEl.textContent = '';
                var oldFb = document.getElementById('scp-fallback-typography');
                if (oldFb) oldFb.remove();
                var pageAlreadyDark = detectDarkThemePage();
                var applyDarkInvert = ${isDarkTheme} && ${smartDarkAdapt} && !pageAlreadyDark;

                var rules = [];

                // Force strict full-width containment so BHL/Basalt/custom CSS never overflows or leaves a right blank strip
                rules.push(
                  'html, body {' +
                  '  width: 100% !important;' +
                  '  max-width: 100vw !important;' +
                  '  min-width: 0 !important;' +
                  '  margin: 0 !important;' +
                  '  padding: 0 !important;' +
                  '  overflow-x: hidden !important;' +
                  '  box-sizing: border-box !important;' +
                  '  -webkit-text-size-adjust: 100% !important;' +
                  '}' +
                  '#skrollr-body, #container-wrap-wrap, #container-wrap, #container {' +
                  '  width: 100% !important;' +
                  '  max-width: 100vw !important;' +
                  '  min-width: 0 !important;' +
                  '  margin: 0 !important;' +
                  '  padding: 0 !important;' +
                  '  overflow-x: hidden !important;' +
                  '  box-sizing: border-box !important;' +
                  '  grid-template-columns: none !important;' +
                  '}' +
                  '#content-wrap {' +
                  '  grid-template-columns: none !important;' +
                  '  max-width: 100vw !important;' +
                  '  min-width: 0 !important;' +
                  '  overflow-x: hidden !important;' +
                  '  box-sizing: border-box !important;' +
                  '}' +
                  '#main-content {' +
                  '  max-width: 100% !important;' +
                  '  min-width: 0 !important;' +
                  '  box-sizing: border-box !important;' +
                  '  overflow-x: hidden !important;' +
                  '}' +
                  '#page-content {' +
                  '  width: 100% !important;' +
                  '  max-width: 100% !important;' +
                  '  min-width: 0 !important;' +
                  '  margin-left: 0 !important;' +
                  '  margin-right: 0 !important;' +
                  '  box-sizing: border-box !important;' +
                  '  overflow-wrap: break-word !important;' +
                  '  word-wrap: break-word !important;' +
                  '}' +
                  '#page-content *:not(table):not(thead):not(tbody):not(tr):not(td):not(th):not(pre):not(code) {' +
                  '  max-width: 100% !important;' +
                  '  min-width: 0 !important;' +
                  '  box-sizing: border-box !important;' +
                  '}' +
                  '.anom-bar-container, .anom-bar, .anom-bar > *, .bottom-box, .top-box, .text-part, ' +
                  '.scp-image-block, .blockquote, blockquote, .code, .yui-navset {' +
                  '  max-width: 100% !important;' +
                  '  min-width: 0 !important;' +
                  '  margin-left: 0 !important;' +
                  '  margin-right: 0 !important;' +
                  '  left: auto !important;' +
                  '  right: auto !important;' +
                  '  box-sizing: border-box !important;' +
                  '}' +
                  '#page-content img {' +
                  '  max-width: 100% !important;' +
                  '  height: auto !important;' +
                  '}' +
                  '#page-content video, #page-content canvas, #page-content svg, #page-content iframe {' +
                  '  max-width: 100% !important;' +
                  '}' +
                  '#page-content iframe.html-block-iframe {' +
                  '  width: 100% !important;' +
                  '}' +
                  '#page-content pre {' +
                  '  display: block;' +
                  '  max-width: 100% !important;' +
                  '  overflow-x: auto !important;' +
                  '}' +
                  '#page-content .list-pages-box {' +
                  '  clear: both;' +
                  '}'
                );

                if (${safeFont} !== 16) {
                  rules.push(
                    '#page-content p, #page-content li, #page-content blockquote {' +
                    '  font-size: ${safeFont}px;' +
                    '  line-height: ${safeLine};' +
                    '}'
                  );
                }

                if (${simplifyChrome}) {
                  rules.push(
                    '#header, #side-bar, #footer, #license-area, #navi-bar, #navi-bar-shadow, .close-menu, ' +
                    '.wd-adunit, [id^="wad-"], [id*="nitro"], #footer-bar, ' +
                    '#extrac-div-1, #extrac-div-2, #extrac-div-3, #header-extra-div-1, #header-extra-div-2, #header-extra-div-3 {' +
                    '  display: none !important;' +
                    '  pointer-events: none !important;' +
                    '}' +
                    '#content-wrap {' +
                    '  display: block !important;' +
                    '  margin: 0 !important;' +
                    '  padding: 8px 10px 48px !important;' +
                    '  width: 100% !important;' +
                    '  max-width: 100vw !important;' +
                    '  min-height: 0 !important;' +
                    '  box-sizing: border-box !important;' +
                    '}' +
                    '#main-content {' +
                    '  display: block !important;' +
                    '  margin: 0 !important;' +
                    '  padding: 0 !important;' +
                    '  width: 100% !important;' +
                    '  max-width: 100% !important;' +
                    '  float: none !important;' +
                    '  left: 0 !important;' +
                    '  right: 0 !important;' +
                    '  box-sizing: border-box !important;' +
                    '}'
                  );
                }

                if (!pageAlreadyDark && ${simplifyChrome}) {
                  rules.push(
                    'body, #container-wrap, #container-wrap-wrap { background-image: none !important; background-color: #ffffff !important; }'
                  );
                }

                if (applyDarkInvert) {
                  rules.push(
                    'html {' +
                    '  filter: invert(0.90) hue-rotate(180deg) !important;' +
                    '  background-color: #0e1013 !important;' +
                    '}' +
                    'img, video, canvas, iframe:not(.html-block-iframe), svg:not(svg svg) {' +
                    '  filter: invert(1) hue-rotate(180deg) !important;' +
                    '}'
                  );
                }

                styleEl.textContent = rules.join('\n');

                // Ensure embedded/lazy/hotlink/HTTP wdfiles images load cleanly inside Android WebView
                (function fixImages() {
                  var imgs = document.querySelectorAll('img');
                  for (var i = 0; i < imgs.length; i++) {
                    var im = imgs[i];
                    var src = im.getAttribute('src') || (im.dataset && im.dataset.src) || '';
                    if (src.indexOf('http://') === 0 && src.toLowerCase().indexOf('wdfiles.com/') >= 0) {
                      src = 'https://' + src.substring(7);
                      im.setAttribute('src', src);
                    } else if (src && !im.getAttribute('src')) {
                      im.src = src;
                    }
                    try { im.loading = 'eager'; } catch (_) {}
                    try { im.referrerPolicy = 'no-referrer'; } catch (_) {}
                    if (!im.__scpErrBound) {
                      im.__scpErrBound = true;
                      im.addEventListener('error', function() {
                        var cur = this.getAttribute('src') || '';
                        var count = parseInt(this.getAttribute('data-scp-retry') || '0', 10);
                        if (count === 0) {
                          this.setAttribute('data-scp-retry', '1');
                          if (cur.indexOf('http://') === 0) {
                            this.src = 'https://' + cur.substring(7);
                            return;
                          }
                          if (cur.indexOf('https://') === 0 && cur.toLowerCase().indexOf('wdfiles.com/') >= 0) {
                            this.referrerPolicy = 'no-referrer';
                            var sep = cur.indexOf('?') >= 0 ? '&' : '?';
                            this.src = cur + sep + '_scp_r=1';
                            return;
                          }
                        } else if (count === 1 && cur.indexOf('https://') === 0 && cur.toLowerCase().indexOf('wdfiles.com/') >= 0) {
                          this.setAttribute('data-scp-retry', '2');
                          this.src = 'http://' + cur.substring(8);
                          return;
                        }
                        if (!this.getAttribute('data-scp-fallback-applied')) {
                          this.setAttribute('data-scp-fallback-applied', '1');
                          this.style.setProperty('display', 'none', 'important');
                          var alt = (this.getAttribute('alt') || '图片资源').trim();
                          var badge = document.createElement('div');
                          badge.style.cssText = 'padding:8px 10px;margin:4px 0;border:1px dashed #6E7685;border-radius:3px;font-size:12px;color:#8D94A2;background:rgba(128,128,128,0.08);text-align:center;';
                          badge.textContent = '[ 图片资源暂不可达: ' + alt + ' ]';
                          if (this.parentNode) this.parentNode.insertBefore(badge, this.nextSibling);
                        }
                      });
                    }
                  }
                })();

                // Provide clean readable baseline only when site CSS failed to load completely
                (function repairBrokenChromeAndCss() {
                  var activeRuleGroups = 0;
                  try {
                    for (var s = 0; s < document.styleSheets.length; s++) {
                      var sheet = document.styleSheets[s];
                      var ownerId = sheet.ownerNode ? (sheet.ownerNode.id || '') : '';
                      if (ownerId === styleId || ownerId === 'scp-fallback-typography') continue;
                      var href = sheet.href || '';
                      if (href.indexOf('sigma') >= 0 || href.indexOf('wdfiles') >= 0 || href.indexOf('cloudfront') >= 0 || href.indexOf('wikidot') >= 0 || href.indexOf('github.io') >= 0) {
                        activeRuleGroups++;
                      } else if (!href) {
                        try {
                          if (sheet.cssRules && sheet.cssRules.length > 0) activeRuleGroups++;
                        } catch (_) {}
                      }
                    }
                  } catch (_) {}
                  if (activeRuleGroups === 0 && !document.getElementById('scp-fallback-typography')) {
                    var fb = document.createElement('style');
                    fb.id = 'scp-fallback-typography';
                    fb.textContent =
                      'body, #container-wrap, #main-content { font-family: -apple-system, "Noto Sans SC", sans-serif !important; line-height: 1.72 !important; ' +
                      (${isDarkTheme} ? 'background-color: #111318 !important; color: #E2E5EB !important;' : 'background-color: #F6F4EF !important; color: #1B1D22 !important;') +
                      '}' +
                      '#page-content { padding: 4px 2px !important; }' +
                      'a { color: ' + (${isDarkTheme} ? '#F05D68' : '#9E1420') + ' !important; }' +
                      'blockquote { border-left: 3px solid #9E1420; padding: 10px 12px; margin: 12px 0; background: ' + (${isDarkTheme} ? '#191C24' : '#ECE8DF') + '; }';
                    (document.head || document.documentElement).appendChild(fb);
                  }
                })();

                // Batched zero-thrashing mobile layout repair:
                // 1) Un-float cramped side-by-side desktop boxes (e.g. canon hub width:48% height:30em float:left/right)
                // 2) Release rigid fixed heights on overflowing text/link containers to prevent vertical link overlap
                // 3) Clamp horizontal overflows and make wide data tables scrollable without breaking display:contents
                (function repairMobileLayout() {
                  var vw = window.innerWidth || document.documentElement.clientWidth || 0;
                  if (vw <= 0) return;

                  var floatedBoxes = [];
                  var crampedHeightBoxes = [];
                  var overflowWidthNodes = [];
                  var wideTables = [];

                  var nodes = document.querySelectorAll('#main-content, #page-content, #page-content > *, #page-content div, #page-content blockquote, #page-content section');
                  for (var k = 0; k < nodes.length; k++) {
                    var el = nodes[k];
                    if (el.tagName === 'TABLE' || el.tagName === 'PRE') continue;
                    var cs = window.getComputedStyle(el);
                    if (cs.display === 'none' || cs.display === 'contents') continue;
                    var pos = cs.position;
                    if (pos === 'fixed' || pos === 'absolute') continue;

                    var rect = el.getBoundingClientRect();
                    if (rect.width <= 0 && rect.height <= 0) continue;

                    var fl = cs.cssFloat || cs.float;
                    if (vw < 680 && (fl === 'left' || fl === 'right')) {
                      var hasLinkList = !!el.querySelector('a, ul, ol, .list-pages-box, p');
                      var isImageBox = el.classList && (el.classList.contains('scp-image-block') || el.classList.contains('image-container'));
                      if (hasLinkList && !isImageBox && rect.width < vw * 0.78) {
                        floatedBoxes.push(el);
                      }
                    }

                    var inlineH = el.style && el.style.height;
                    var hasFixedHeight = !!(inlineH && inlineH !== 'auto' && inlineH !== '100%' && inlineH !== '0px');
                    var oy = cs.overflowY;
                    if ((hasFixedHeight || (el.clientHeight > 40 && el.scrollHeight > el.clientHeight + 10)) &&
                        oy !== 'auto' && oy !== 'scroll' && oy !== 'hidden' &&
                        el.scrollHeight > el.clientHeight + 8 &&
                        el.querySelector('a, li, p')) {
                      crampedHeightBoxes.push(el);
                    }

                    if (rect.width > vw + 1 || rect.right > vw + 1) {
                      overflowWidthNodes.push(el);
                    }
                  }

                  var tables = document.querySelectorAll('#page-content table');
                  for (var t = 0; t < tables.length; t++) {
                    var tb = tables[t];
                    var tcs = window.getComputedStyle(tb);
                    if (tcs.display === 'contents' || tcs.display === 'none') continue;
                    if (tb.scrollWidth > vw + 2 || tb.getBoundingClientRect().width > vw + 2) {
                      wideTables.push(tb);
                    }
                  }

                  // Single write pass (avoids layout thrashing)
                  for (var a = 0; a < floatedBoxes.length; a++) {
                    var fbEl = floatedBoxes[a];
                    fbEl.style.setProperty('float', 'none', 'important');
                    fbEl.style.setProperty('width', '100%', 'important');
                    fbEl.style.setProperty('max-width', '100%', 'important');
                    fbEl.style.setProperty('height', 'auto', 'important');
                    fbEl.style.setProperty('margin-left', '0', 'important');
                    fbEl.style.setProperty('margin-right', '0', 'important');
                    fbEl.style.setProperty('clear', 'both', 'important');
                    fbEl.style.setProperty('box-sizing', 'border-box', 'important');
                  }
                  for (var b = 0; b < crampedHeightBoxes.length; b++) {
                    var chEl = crampedHeightBoxes[b];
                    chEl.style.setProperty('height', 'auto', 'important');
                    chEl.style.setProperty('max-height', 'none', 'important');
                    chEl.style.setProperty('overflow', 'visible', 'important');
                  }
                  for (var c = 0; c < overflowWidthNodes.length; c++) {
                    var ovEl = overflowWidthNodes[c];
                    ovEl.style.setProperty('max-width', '100%', 'important');
                    ovEl.style.setProperty('margin-left', '0', 'important');
                    ovEl.style.setProperty('margin-right', '0', 'important');
                    ovEl.style.setProperty('left', 'auto', 'important');
                    ovEl.style.setProperty('right', 'auto', 'important');
                    ovEl.style.setProperty('box-sizing', 'border-box', 'important');
                  }
                  for (var d = 0; d < wideTables.length; d++) {
                    var wt = wideTables[d];
                    wt.style.setProperty('display', 'block', 'important');
                    wt.style.setProperty('max-width', '100%', 'important');
                    wt.style.setProperty('overflow-x', 'auto', 'important');
                  }
                })();

                // Auto-fallback for slow/collapsed [[html]] iframe tabs (e.g. SCP-001 random-order iframe blocked on mobile data)
                (function ensureSlowIframeTabFallback() {
                  var navsets = document.querySelectorAll('.yui-navset');
                  for (var n = 0; n < navsets.length; n++) {
                    (function(navset) {
                      if (navset.__scpTabGuardBound) return;
                      navset.__scpTabGuardBound = true;
                      var nav = navset.querySelector(':scope > .yui-nav');
                      var content = navset.querySelector(':scope > .yui-content');
                      if (!nav || !content) return;
                      var lis = Array.prototype.slice.call(nav.querySelectorAll(':scope > li'));
                      var panels = Array.prototype.slice.call(content.querySelectorAll(':scope > div'));
                      if (lis.length < 2 || panels.length !== lis.length) return;

                      var activeIdx = 0;
                      for (var i = 0; i < lis.length; i++) {
                        if (lis[i].classList.contains('selected')) { activeIdx = i; break; }
                      }
                      var activePanel = panels[activeIdx];
                      var iframe = activePanel.querySelector('iframe.html-block-iframe');
                      if (!iframe || activePanel.querySelectorAll('a[href]').length >= 5) return;

                      var staticIdx = -1;
                      for (var j = 0; j < panels.length; j++) {
                        if (j === activeIdx) continue;
                        if (!panels[j].querySelector('iframe.html-block-iframe') && panels[j].querySelectorAll('a[href]').length >= 10) {
                          staticIdx = j;
                          break;
                        }
                      }
                      if (staticIdx < 0) return;

                      var userInteracted = false;
                      nav.addEventListener('click', function() { userInteracted = true; }, { passive: true });
                      setTimeout(function() {
                        if (userInteracted) return;
                        var h = iframe.getBoundingClientRect().height || iframe.offsetHeight || 0;
                        if (h < 80) {
                          var targetLink = lis[staticIdx].querySelector('a');
                          if (targetLink) {
                            targetLink.click();
                          } else {
                            for (var p = 0; p < lis.length; p++) {
                              lis[p].classList.toggle('selected', p === staticIdx);
                              panels[p].style.display = (p === staticIdx) ? 'block' : 'none';
                            }
                          }
                        }
                      }, 2200);
                    })(navsets[n]);
                  }
                })();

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

    /**
     * Replaces or hides sub-frame iframes (e.g. styleFrame, interwiki, credit:backmodule)
     * that failed to load so Chromium's default gray "Webpage not available" robot error
     * never leaks inside the article body.
     */
    fun buildIsolateFailedIframeScript(failingUrl: String): String {
        val escaped = failingUrl
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\n", "")
            .replace("\r", "")
        return """
            (function() {
              try {
                var target = '$escaped';
                var pathPart = target.replace(/^https?:\/\/[^/]+/i, '').split('?')[0];
                var hostPart = (target.match(/^https?:\/\/([^/]+)/i) || [,'wdfiles.com'])[1];
                var frames = document.querySelectorAll('iframe');
                for (var i = 0; i < frames.length; i++) {
                  var f = frames[i];
                  var src = f.getAttribute('src') || '';
                  var match = (pathPart && src.indexOf(pathPart) >= 0) || (src.indexOf(hostPart) >= 0);
                  if (!match) continue;
                  var isStyleOrHidden = src.indexOf('styleFrame') >= 0 ||
                    src.indexOf('interwiki') >= 0 ||
                    window.getComputedStyle(f).display === 'none' ||
                    f.offsetHeight <= 4;
                  f.style.setProperty('display', 'none', 'important');
                  if (!isStyleOrHidden && !f.getAttribute('data-scp-iframe-isolated')) {
                    f.setAttribute('data-scp-iframe-isolated', '1');
                    var note = document.createElement('div');
                    note.style.cssText = 'margin:6px 0;padding:7px 10px;border:1px dashed #6E7685;border-radius:3px;font-family:monospace;font-size:11.5px;color:#8D94A2;background:rgba(128,128,128,0.08);';
                    note.textContent = '// 内嵌扩展模块 [' + hostPart + '] 暂不可达 · 已由 SCiPNET 安全隔离';
                    if (f.parentNode) f.parentNode.insertBefore(note, f.nextSibling);
                  }
                }
              } catch (e) {}
            })();
        """.trimIndent()
    }
}
