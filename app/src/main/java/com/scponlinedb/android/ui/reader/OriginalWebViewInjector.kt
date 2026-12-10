package com.scponlinedb.android.ui.reader

/**
 * Generates safe, idempotent JavaScript injected into the Original Wikidot WebView.
 * Preserves complex SCP CSS themes (Black Highlighter, Basalt, ACS, custom themes)
 * while fixing mobile grid/viewport overflow, providing GPU-safe luminance-aware dark adaptation
 * (without root CSS filter:invert that drops images on tall WebView pages), robust multi-step
 * image recovery with native OkHttp proxy fallback, optional chrome simplification,
 * collapsible toggling with count feedback, scroll sync, and metadata/discussion extraction.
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
                var isWikidotPage = !!(
                  document.getElementById('page-content') ||
                  document.getElementById('container-wrap') ||
                  document.getElementById('main-content')
                );

                function bindScrollAndMeta(alreadyDark) {
                  if (window.ScpNativeBridge && window.ScpNativeBridge.onPageMeta) {
                    var titleEl = document.querySelector('#page-title');
                    var title = titleEl ? titleEl.textContent.trim() : document.title.replace(/\s*-\s*SCP.*$/i, '').trim();
                    var rateEl = document.querySelector('.page-rate-widget-box .number, .rate-points .number, .creditRate .number');
                    var rating = '';
                    if (rateEl) {
                      var rm = rateEl.textContent.match(/[+-]?\d+/);
                      if (rm) rating = rm[0];
                    }
                    var discussBtn = document.querySelector('#discuss-button, a[href*="/forum/t-"]');
                    var discussUrl = '';
                    var discussCount = '';
                    if (discussBtn) {
                      var dh = discussBtn.getAttribute('href') || '';
                      if (dh && dh.indexOf('/forum/t-') >= 0) {
                        try { discussUrl = new URL(dh, window.location.href).href; } catch (_) { discussUrl = dh; }
                      }
                      var dm = (discussBtn.textContent || '').match(/\((\d+)\)/);
                      if (dm) discussCount = dm[1];
                    }
                    window.ScpNativeBridge.onPageMeta(title || '', rating, !!alreadyDark, discussUrl, discussCount);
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
                }

                var vp = document.querySelector('meta[name="viewport"]');
                if (!isWikidotPage) {
                  // Standalone interactive HTML pages (/local--files/*.html, external interactive pages):
                  // do not force Wikidot chrome/background overrides; only ensure viewport if absent + bridge meta/scroll.
                  if (!vp) {
                    vp = document.createElement('meta');
                    vp.name = 'viewport';
                    vp.content = 'width=device-width, initial-scale=1.0, maximum-scale=3.0';
                    (document.head || document.documentElement).appendChild(vp);
                  }
                  bindScrollAndMeta(false);
                  return;
                }

                // Normalize viewport to prevent Android WebView overview zoom-out right-edge blank strips
                if (!vp) {
                  vp = document.createElement('meta');
                  vp.name = 'viewport';
                  (document.head || document.documentElement).appendChild(vp);
                }
                vp.content = 'width=device-width, initial-scale=1.0, maximum-scale=3.0';

                var PROXY_BASE = 'https://appassets.androidplatform.net/img-proxy?url=';
                var styleId = 'scp-online-db-enhancements';

                function parseRgb(str) {
                  if (!str) return null;
                  var m = str.match(/rgba?\((\d+),\s*(\d+),\s*(\d+)(?:,\s*([\d.]+))?\)/i);
                  if (!m) return null;
                  var a = m[4] !== undefined ? parseFloat(m[4]) : 1;
                  if (a < 0.15) return null;
                  return { r: parseInt(m[1], 10), g: parseInt(m[2], 10), b: parseInt(m[3], 10), a: a };
                }

                function rgbLum(c) {
                  return (0.299 * c.r + 0.587 * c.g + 0.114 * c.b) / 255;
                }

                function restoreDarkDomOverrides() {
                  var adapted = document.querySelectorAll('[data-scp-dark-adapted="1"]');
                  for (var i = 0; i < adapted.length; i++) {
                    var el = adapted[i];
                    if (el.hasAttribute('data-scp-orig-bg')) {
                      var obg = el.getAttribute('data-scp-orig-bg');
                      if (obg) el.style.backgroundColor = obg; else el.style.removeProperty('background-color');
                      el.removeAttribute('data-scp-orig-bg');
                    }
                    if (el.hasAttribute('data-scp-orig-color')) {
                      var ocol = el.getAttribute('data-scp-orig-color');
                      if (ocol) el.style.color = ocol; else el.style.removeProperty('color');
                      el.removeAttribute('data-scp-orig-color');
                    }
                    if (el.hasAttribute('data-scp-orig-border')) {
                      var obd = el.getAttribute('data-scp-orig-border');
                      if (obd) el.style.borderColor = obd; else el.style.removeProperty('border-color');
                      el.removeAttribute('data-scp-orig-border');
                    }
                    el.removeAttribute('data-scp-dark-adapted');
                  }
                  var paperImgs = document.querySelectorAll('img.scp-dark-paper-img');
                  for (var j = 0; j < paperImgs.length; j++) {
                    paperImgs[j].classList.remove('scp-dark-paper-img');
                  }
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
                      return rgbLum(rgb) < 0.36;
                    }
                  }
                  return false;
                }

                var styleEl = document.getElementById(styleId);
                if (!styleEl) {
                  styleEl = document.createElement('style');
                  styleEl.id = styleId;
                  (document.head || document.documentElement).appendChild(styleEl);
                }

                // Clear our overrides before probing so detectDarkThemePage sees the true author palette
                styleEl.textContent = '';
                restoreDarkDomOverrides();
                var oldFb = document.getElementById('scp-fallback-typography');
                if (oldFb) oldFb.remove();

                var pageAlreadyDark = detectDarkThemePage();
                var applyDarkAdapt = ${isDarkTheme} && ${smartDarkAdapt} && !pageAlreadyDark;
                window.__scpApplyDarkAdapt = applyDarkAdapt;

                var rules = [];

                // Force strict full-width containment so BHL/Basalt/custom CSS never overflows or leaves a right blank strip.
                // Exclude img/svg/canvas/video/picture from min-width:0 so flex/grid image containers never collapse images to 0px.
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
                  '#page-content *:not(table):not(thead):not(tbody):not(tr):not(td):not(th):not(pre):not(code):not(img):not(svg):not(canvas):not(video):not(picture):not(iframe) {' +
                  '  max-width: 100% !important;' +
                  '  min-width: 0 !important;' +
                  '  box-sizing: border-box !important;' +
                  '}' +
                  '.anom-bar-container, .anom-bar, .anom-bar > *, .bottom-box, .top-box, .text-part, ' +
                  '.scp-image-block, .blockquote, blockquote, .code, .yui-navset {' +
                  '  max-width: 100% !important;' +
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
                  '}' +
                  '#main-content .page-tags a {' +
                  '  margin-right: 6px;' +
                  '  display: inline-block;' +
                  '}' +
                  '.collapsible-block-link {' +
                  '  cursor: pointer;' +
                  '}' +
                  'iframe[src*="credit:backmodule"], iframe[src*="credit%3abackmodule"] {' +
                  '  pointer-events: none !important;' +
                  '  opacity: 0 !important;' +
                  '}' +
                  '#u-credit-view .fader, #u-credit-otherwise .fader {' +
                  '  pointer-events: auto !important;' +
                  '  cursor: pointer !important;' +
                  '}' +
                  '#u-credit-view .modalcontainer, #u-credit-otherwise .modalcontainer {' +
                  '  max-width: calc(100vw - 24px) !important;' +
                  '  max-height: 82vh !important;' +
                  '  height: auto !important;' +
                  '  pointer-events: none !important;' +
                  '}' +
                  '#u-credit-view .modalbox, #u-credit-otherwise .modalbox {' +
                  '  position: relative !important;' +
                  '  width: 100% !important;' +
                  '  max-height: 80vh !important;' +
                  '  overflow-y: auto !important;' +
                  '  pointer-events: auto !important;' +
                  '  box-sizing: border-box !important;' +
                  '}' +
                  '#odialog-container .owindow, .owindow {' +
                  '  max-width: calc(100vw - 20px) !important;' +
                  '  width: auto !important;' +
                  '  min-width: min(280px, calc(100vw - 24px)) !important;' +
                  '  left: 50% !important;' +
                  '  transform: translateX(-50%) !important;' +
                  '  max-height: 84vh !important;' +
                  '  overflow-y: auto !important;' +
                  '  box-sizing: border-box !important;' +
                  '}' +
                  '.scp-native-modal-close {' +
                  '  position: absolute !important;' +
                  '  top: 8px !important;' +
                  '  right: 8px !important;' +
                  '  z-index: 9999 !important;' +
                  '  width: 32px !important;' +
                  '  height: 32px !important;' +
                  '  line-height: 28px !important;' +
                  '  text-align: center !important;' +
                  '  padding: 0 !important;' +
                  '  border-radius: 4px !important;' +
                  '  border: 1px solid #9E1420 !important;' +
                  '  background: rgba(158, 20, 32, 0.92) !important;' +
                  '  color: #FFFFFF !important;' +
                  '  font-size: 18px !important;' +
                  '  font-weight: 700 !important;' +
                  '  cursor: pointer !important;' +
                  '  box-shadow: 0 2px 6px rgba(0,0,0,0.28) !important;' +
                  '}' +
                  '.scp-native-modal-back {' +
                  '  display: inline-block !important;' +
                  '  margin: 6px auto 2px !important;' +
                  '  padding: 5px 14px !important;' +
                  '  border-radius: 4px !important;' +
                  '  border: 1px solid #9E1420 !important;' +
                  '  background: #9E1420 !important;' +
                  '  color: #FFFFFF !important;' +
                  '  font-size: 12px !important;' +
                  '  font-weight: 600 !important;' +
                  '  cursor: pointer !important;' +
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

                if (!pageAlreadyDark && ${simplifyChrome} && !applyDarkAdapt) {
                  rules.push(
                    'body, #container-wrap, #container-wrap-wrap { background-image: none !important; background-color: #ffffff !important; }'
                  );
                }

                // GPU-safe dynamic dark adaptation (NEVER puts filter:invert on <html> or <img>,
                // avoiding Android WebView GPU texture-limit image blanking & double-inversion bugs)
                if (applyDarkAdapt) {
                  rules.push(
                    'html, body, #container-wrap-wrap, #container-wrap, #content-wrap, #main-content, #page-content {' +
                    '  background-color: #111318 !important;' +
                    '  background-image: none !important;' +
                    '  color: #DFE3EA !important;' +
                    '}' +
                    '#page-title, h1, h2, h3, h4, h5, h6 {' +
                    '  color: #F0F3F8 !important;' +
                    '  border-color: #2E3544 !important;' +
                    '}' +
                    '#page-content a, #page-options-container a, .page-tags a, #breadcrumbs a, #action-area a {' +
                    '  color: #EE636E !important;' +
                    '}' +
                    'blockquote, .blockquote, .yui-content, .collapsible-block, .scp-image-block, .scp-image-caption, ' +
                    '.code, pre, .footnotes-footer, .footer-wikiwalk-nav, #toc, .hovertip, .owindow, .content-panel, ' +
                    '.page-rate-widget-box, .forum-thread-box .description-block, .post .head, .post .content {' +
                    '  background-color: #181C24 !important;' +
                    '  border-color: #2E3544 !important;' +
                    '  color: #DFE3EA !important;' +
                    '}' +
                    '.yui-nav li a { background-color: #1C212B !important; color: #AEB6C4 !important; border-color: #2E3544 !important; }' +
                    '.yui-nav li.selected a { background-color: #9E1420 !important; color: #FFFFFF !important; border-color: #D6323F !important; }' +
                    'table, td { background-color: #151921 !important; border-color: #2E3544 !important; color: #DFE3EA !important; }' +
                    'th { background-color: #202634 !important; border-color: #364052 !important; color: #F0F3F8 !important; }' +
                    'hr { border-color: #2E3544 !important; background-color: #2E3544 !important; }' +
                    'input, textarea, select { background-color: #141820 !important; color: #E6E9EE !important; border-color: #394352 !important; }' +
                    '#page-content img, .scp-image-block img {' +
                    '  mix-blend-mode: normal !important;' +
                    '  opacity: 1 !important;' +
                    '}' +
                    'img.scp-dark-paper-img {' +
                    '  background-color: rgba(244, 243, 238, 0.92) !important;' +
                    '  border-radius: 3px;' +
                    '}'
                  );
                }

                styleEl.textContent = rules.join('\n');

                function darkenLightRgb(c) {
                  // Preserve subtle tint while shifting light surfaces cleanly into dark archival range
                  var lum = rgbLum(c);
                  var targetLum = 0.11 + (1 - Math.min(1, lum)) * 0.16;
                  var avg = (c.r + c.g + c.b) / 3;
                  var sat = 0.45;
                  var r = Math.round(Math.max(18, Math.min(58, (targetLum * 255) + (c.r - avg) * sat)));
                  var g = Math.round(Math.max(20, Math.min(62, (targetLum * 255) + (c.g - avg) * sat)));
                  var b = Math.round(Math.max(24, Math.min(68, (targetLum * 255) + (c.b - avg) * sat)));
                  return 'rgb(' + r + ',' + g + ',' + b + ')';
                }

                function liftDarkTextRgb(c) {
                  var maxCh = Math.max(c.r, c.g, c.b);
                  var minCh = Math.min(c.r, c.g, c.b);
                  if (maxCh - minCh < 26) return '#DFE3EA';
                  var boost = 0.56;
                  var r = Math.round(c.r + (255 - c.r) * boost);
                  var g = Math.round(c.g + (255 - c.g) * boost);
                  var b = Math.round(c.b + (255 - c.b) * boost);
                  return 'rgb(' + r + ',' + g + ',' + b + ')';
                }

                function applyDarkPaperBackingIfNeeded(im) {
                  if (!window.__scpApplyDarkAdapt) return;
                  if (im.closest('.printuser, .page-rate-widget-box, #header')) return;
                  var src = (im.getAttribute('data-scp-orig-src') || im.getAttribute('src') || '').toLowerCase();
                  var isLikelyTransparent = /\.(png|svg|gif)(\?|#|$)/i.test(src) || !!im.closest('.scp-image-block');
                  if (isLikelyTransparent && (im.naturalWidth === 0 || (im.naturalWidth > 28 && im.naturalHeight > 28))) {
                    im.classList.add('scp-dark-paper-img');
                  }
                }

                function applyDarkDomAdaptation() {
                  if (!window.__scpApplyDarkAdapt) return;
                  var els = document.querySelectorAll(
                    '#main-content [style], #main-content div, #main-content blockquote, #main-content section, ' +
                    '#main-content span, #main-content p, #main-content td, #main-content th, ' +
                    '#action-area [style], .hovertip, .owindow'
                  );
                  for (var i = 0; i < els.length; i++) {
                    var el = els[i];
                    if (el.tagName === 'IMG' || el.tagName === 'SVG' || el.tagName === 'VIDEO' || el.tagName === 'CANVAS') continue;
                    var cs = window.getComputedStyle(el);
                    if (cs.display === 'none') continue;
                    var touched = false;
                    var bg = parseRgb(cs.backgroundColor);
                    if (bg && rgbLum(bg) > 0.55) {
                      if (!el.hasAttribute('data-scp-orig-bg')) {
                        el.setAttribute('data-scp-orig-bg', el.style.backgroundColor || '');
                      }
                      el.style.setProperty('background-color', darkenLightRgb(bg), 'important');
                      touched = true;
                    }
                    var fg = parseRgb(cs.color);
                    if (fg && rgbLum(fg) < 0.42) {
                      if (!el.hasAttribute('data-scp-orig-color')) {
                        el.setAttribute('data-scp-orig-color', el.style.color || '');
                      }
                      el.style.setProperty('color', liftDarkTextRgb(fg), 'important');
                      touched = true;
                    }
                    if (touched) {
                      el.setAttribute('data-scp-dark-adapted', '1');
                    }
                  }
                }

                applyDarkDomAdaptation();

                // Normalize legacy SCP image hosts, hydrate lazy images, catch ALREADY-FAILED images,
                // and run a clean multi-step fallback queue ending in our local OkHttp image proxy.
                function normalizeLegacyImgUrl(url) {
                  if (!url) return '';
                  var u = url.trim();
                  if (u.indexOf('//') === 0) u = 'https:' + u;
                  u = u.replace(/^https?:\/\/(?:www\.)?(?:scp-wiki\.net|scpwiki\.com)\/local--files\//i, 'https://scp-wiki.wdfiles.com/local--files/');
                  u = u.replace(/^https?:\/\/(?:www\.)?scp-wiki-cn\.org\/local--files\//i, 'https://scp-wiki-cn.wdfiles.com/local--files/');
                  return u;
                }

                function buildImageFallbackQueue(origUrl) {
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
                  var norm = normalizeLegacyImgUrl(origUrl);
                  if (norm !== origUrl) add(norm, 'no-referrer');
                  if (norm.indexOf('http://') === 0) {
                    add('https://' + norm.substring(7), 'no-referrer');
                  } else if (norm.indexOf('https://') === 0) {
                    add('http://' + norm.substring(8), 'no-referrer');
                  }
                  var wd = norm.match(/^https?:\/\/([a-z0-9-]+)\.wdfiles\.com(\/local--files\/.*)$/i);
                  if (wd) {
                    add('https://' + wd[1] + '.wikidot.com' + wd[2], 'no-referrer');
                    add('http://' + wd[1] + '.wdfiles.com' + wd[2], 'no-referrer');
                  }
                  var wk = norm.match(/^https?:\/\/([a-z0-9-]+)\.wikidot\.com(\/local--files\/.*)$/i);
                  if (wk) {
                    add('https://' + wk[1] + '.wdfiles.com' + wk[2], 'no-referrer');
                    add('http://' + wk[1] + '.wdfiles.com' + wk[2], 'no-referrer');
                  }
                  add(norm, 'origin-when-cross-origin');
                  add(PROXY_BASE + encodeURIComponent(norm), 'no-referrer');
                  return list;
                }

                function showImgRetryBadge(im) {
                  if (im.__scpFallbackEl) {
                    im.__scpFallbackEl.style.display = 'block';
                    return;
                  }
                  var alt = (im.getAttribute('alt') || '图片资源').trim();
                  var badge = document.createElement('div');
                  badge.style.cssText = 'padding:8px 10px;margin:6px 0;border:1px dashed #6E7685;border-radius:4px;font-size:12px;color:#9AA3B2;background:rgba(128,128,128,0.10);text-align:center;cursor:pointer;';
                  badge.textContent = '[ ' + alt + ' 加载失败 · 点击重试 ]';
                  badge.addEventListener('click', function() {
                    badge.style.display = 'none';
                    im.style.removeProperty('display');
                    var orig = im.getAttribute('data-scp-orig-src') || im.getAttribute('src') || '';
                    im.src = PROXY_BASE + encodeURIComponent(normalizeLegacyImgUrl(orig)) + '&t=' + Date.now();
                  });
                  im.__scpFallbackEl = badge;
                  im.style.setProperty('display', 'none', 'important');
                  if (im.parentNode) im.parentNode.insertBefore(badge, im.nextSibling);
                }

                function advanceImgFallback(im) {
                  var orig = im.getAttribute('data-scp-orig-src') || im.getAttribute('src') || '';
                  if (!im.__scpQueue) {
                    im.__scpQueue = buildImageFallbackQueue(orig);
                    im.__scpStep = 0;
                  }
                  if (im.__scpStep < im.__scpQueue.length) {
                    var next = im.__scpQueue[im.__scpStep++];
                    try { im.referrerPolicy = next.ref; } catch (_) {}
                    im.src = next.url;
                    return;
                  }
                  showImgRetryBadge(im);
                }

                function repairImages(root) {
                  var scope = root || document;
                  var imgs = scope.querySelectorAll('img');
                  for (var i = 0; i < imgs.length; i++) {
                    var im = imgs[i];
                    var rawAttr = im.getAttribute('src') ||
                      im.getAttribute('data-src') ||
                      im.getAttribute('data-original') ||
                      im.getAttribute('data-lazy-src') || '';
                    if (!rawAttr) continue;

                    if (!im.getAttribute('data-scp-orig-src')) {
                      var resolved = '';
                      try { resolved = new URL(rawAttr, window.location.href).href; } catch (_) { resolved = rawAttr; }
                      im.setAttribute('data-scp-orig-src', normalizeLegacyImgUrl(resolved));
                    }

                    var normNow = normalizeLegacyImgUrl(rawAttr);
                    if (!im.getAttribute('src') || normNow !== rawAttr) {
                      im.setAttribute('src', normNow);
                    }
                    try { im.loading = 'eager'; } catch (_) {}

                    if (!im.__scpErrBound) {
                      im.__scpErrBound = true;
                      (function(targetImg) {
                        targetImg.addEventListener('load', function() {
                          if (targetImg.__scpFallbackEl) targetImg.__scpFallbackEl.style.display = 'none';
                          targetImg.style.removeProperty('display');
                          applyDarkPaperBackingIfNeeded(targetImg);
                        });
                        targetImg.addEventListener('error', function() {
                          advanceImgFallback(targetImg);
                        });
                      })(im);
                    }

                    if (im.complete) {
                      if (im.naturalWidth === 0) {
                        advanceImgFallback(im);
                      } else {
                        applyDarkPaperBackingIfNeeded(im);
                      }
                    }
                  }
                }

                repairImages(document);

                    if (!window.__scpIsHelperIframeSrc) {
                      window.__scpIsHelperIframeSrc = function(src) {
                        var ls = (src || '').toLowerCase();
                        return ls.indexOf('styleframe') >= 0 ||
                          ls.indexOf('interwiki') >= 0 ||
                          ls.indexOf('credit%3abackmodule') >= 0 ||
                          ls.indexOf('credit:backmodule') >= 0 ||
                          ls.indexOf('iframe-resize') >= 0 ||
                          ls.indexOf('wd-adunit') >= 0 ||
                          ls.indexOf('nitropay') >= 0;
                      };
                    }

                    function hydrateRevealedIframes(container) {
                      if (!container || !container.querySelectorAll) return;
                      var iframes = container.querySelectorAll('iframe');
                      for (var i = 0; i < iframes.length; i++) {
                        (function(f) {
                          var rawSrc = f.getAttribute('src') || '';
                          if (!rawSrc || window.__scpIsHelperIframeSrc(rawSrc)) return;
                          if (!f.__scpErrCard || f.__scpErrCard.style.display === 'none') {
                            f.style.removeProperty('display');
                          }
                          setTimeout(function() {
                            if (f.offsetParent === null) return;
                            var h = f.getBoundingClientRect().height || 0;
                            if (h < 40) {
                              f.style.minHeight = '220px';
                              if (!f.getAttribute('data-scp-revealed-reload')) {
                                f.setAttribute('data-scp-revealed-reload', '1');
                                var curSrc = f.getAttribute('src');
                                if (curSrc) f.setAttribute('src', curSrc);
                              }
                            }
                          }, 180);
                        })(iframes[i]);
                      }
                    }
                    window.__scpHydrateRevealedIframes = hydrateRevealedIframes;

                    function closeTargetModal() {
                      var sy = window.scrollY || document.documentElement.scrollTop || 0;
                      try {
                        window.location.replace('#_scp_closed');
                      } catch (_) {}
                      if (document.querySelector('#u-credit-view:target, #u-credit-otherwise:target, :target')) {
                        try { window.location.hash = '_scp_closed'; } catch (_) {}
                      }
                      window.scrollTo(0, sy);
                      if (typeof requestAnimationFrame === 'function') {
                        requestAnimationFrame(function() { window.scrollTo(0, sy); });
                      }
                    }

                    function closeOwindows() {
                      try {
                        if (window.OZONE && window.OZONE.dialog && typeof window.OZONE.dialog.cleanAll === 'function') {
                          window.OZONE.dialog.cleanAll();
                        }
                      } catch (_) {}
                      var wins = document.querySelectorAll('#odialog-container .owindow, .owindow, .odialog-shader');
                      for (var i = 0; i < wins.length; i++) {
                        wins[i].style.display = 'none';
                      }
                    }

                    function ensureCloseButton(host, onClose) {
                      if (!host || host.querySelector(':scope > .scp-native-modal-close')) return;
                      var cs = window.getComputedStyle(host);
                      if (cs.position === 'static') {
                        host.style.position = 'relative';
                      }
                      var btn = document.createElement('button');
                      btn.type = 'button';
                      btn.className = 'scp-native-modal-close';
                      btn.setAttribute('aria-label', '关闭弹窗');
                      btn.textContent = '×';
                      btn.addEventListener('click', function(ev) {
                        ev.preventDefault();
                        ev.stopPropagation();
                        onClose();
                      });
                      host.appendChild(btn);
                    }

                    function patchCreditModals() {
                      var modals = document.querySelectorAll('#u-credit-view, #u-credit-otherwise');
                      for (var i = 0; i < modals.length; i++) {
                        (function(modal) {
                          if (!modal.__scpCreditCloseBound) {
                            modal.__scpCreditCloseBound = true;
                            modal.addEventListener('click', function(ev) {
                              if (ev.target === modal ||
                                  (ev.target.classList && (ev.target.classList.contains('fader') || ev.target.classList.contains('modalcontainer')))) {
                                ev.preventDefault();
                                closeTargetModal();
                              }
                            });
                          }
                          var fader = modal.querySelector('.fader');
                          if (fader && !fader.__scpFaderBound) {
                            fader.__scpFaderBound = true;
                            fader.addEventListener('click', function(ev) {
                              ev.preventDefault();
                              closeTargetModal();
                            });
                          }
                          var box = modal.querySelector('.modalbox');
                          if (box) {
                            ensureCloseButton(box, closeTargetModal);
                          }
                          var backWrap = modal.querySelector('.credit-back');
                          if (backWrap &&
                              backWrap.querySelector('iframe[src*="credit:backmodule"], iframe[src*="credit%3abackmodule"]') &&
                              !backWrap.querySelector('.scp-native-modal-back')) {
                            var backBtn = document.createElement('button');
                            backBtn.type = 'button';
                            backBtn.className = 'scp-native-modal-back';
                            backBtn.textContent = '返回';
                            backBtn.addEventListener('click', function(ev) {
                              ev.preventDefault();
                              ev.stopPropagation();
                              closeTargetModal();
                            });
                            backWrap.appendChild(backBtn);
                          }
                        })(modals[i]);
                      }
                    }

                    function patchOwindows() {
                      var shaders = document.querySelectorAll('.odialog-shader');
                      for (var i = 0; i < shaders.length; i++) {
                        if (!shaders[i].__scpShaderBound) {
                          shaders[i].__scpShaderBound = true;
                          shaders[i].addEventListener('click', function(ev) {
                            ev.preventDefault();
                            closeOwindows();
                          });
                        }
                      }
                      var wins = document.querySelectorAll('#odialog-container .owindow, .owindow');
                      for (var j = 0; j < wins.length; j++) {
                        if (window.getComputedStyle(wins[j]).display !== 'none') {
                          ensureCloseButton(wins[j], closeOwindows);
                        }
                      }
                    }

                    function patchActiveTargetOverlay() {
                      var targetEl = document.querySelector(':target');
                      if (!targetEl) return;
                      if (targetEl.id === 'u-credit-view' || targetEl.id === 'u-credit-otherwise') return;
                      var cs = window.getComputedStyle(targetEl);
                      if (cs.position !== 'fixed' || cs.display === 'none') return;
                      if (!targetEl.__scpTargetOverlayBound) {
                        targetEl.__scpTargetOverlayBound = true;
                        targetEl.addEventListener('click', function(ev) {
                          if (ev.target === targetEl) {
                            ev.preventDefault();
                            closeTargetModal();
                          }
                        });
                      }
                      var innerBox = targetEl.querySelector('.modalbox, .content-panel, .blockquote, > div') || targetEl;
                      ensureCloseButton(innerBox, closeTargetModal);
                    }

                    function installPopupCloseResilience() {
                      patchCreditModals();
                      patchOwindows();
                      patchActiveTargetOverlay();

                      window.__scpCloseActivePopups = function() {
                        // 1. Visible Wikidot .owindow / #odialog-container modal
                        var visibleOwins = document.querySelectorAll('#odialog-container .owindow, .owindow');
                        for (var i = 0; i < visibleOwins.length; i++) {
                          if (window.getComputedStyle(visibleOwins[i]).display !== 'none') {
                            closeOwindows();
                            return true;
                          }
                        }
                        // 2. Active #u-credit-view:target / #u-credit-otherwise:target / fixed :target modal
                        var activeTarget = document.querySelector(':target');
                        if (activeTarget) {
                          var tcs = window.getComputedStyle(activeTarget);
                          if (activeTarget.id === 'u-credit-view' ||
                              activeTarget.id === 'u-credit-otherwise' ||
                              (tcs.position === 'fixed' && tcs.display !== 'none')) {
                            closeTargetModal();
                            return true;
                          }
                        }
                        // 3. Visible .hovertip
                        var tips = document.querySelectorAll('.hovertip');
                        for (var j = 0; j < tips.length; j++) {
                          var hcs = window.getComputedStyle(tips[j]);
                          if (hcs.display !== 'none' && hcs.visibility !== 'hidden' && parseFloat(hcs.opacity || '1') > 0.05) {
                            tips[j].style.display = 'none';
                            return true;
                          }
                        }
                        // 4. Full-screen position:fixed overlay inside #page-content
                        var vw = window.innerWidth || document.documentElement.clientWidth || 360;
                        var vh = window.innerHeight || document.documentElement.clientHeight || 640;
                        var fixedNodes = document.querySelectorAll('#page-content *');
                        for (var k = 0; k < fixedNodes.length; k++) {
                          var fn = fixedNodes[k];
                          var fcs = window.getComputedStyle(fn);
                          if (fcs.position === 'fixed' && fcs.display !== 'none' && parseFloat(fcs.opacity || '1') > 0.05) {
                            var r = fn.getBoundingClientRect();
                            if (r.width >= vw * 0.65 && r.height >= vh * 0.65) {
                              fn.style.setProperty('display', 'none', 'important');
                              return true;
                            }
                          }
                        }
                        return false;
                      };

                      if (!window.__scpPopupListenersBound) {
                        window.__scpPopupListenersBound = true;
                        window.addEventListener('hashchange', function() {
                          patchCreditModals();
                          patchActiveTargetOverlay();
                        });
                      }
                    }

                    function installWikidotInteractionFallback() {
                      if (!window.WIKIDOT) window.WIKIDOT = {};
                      if (!window.WIKIDOT.page) window.WIKIDOT.page = {};
                      if (!window.WIKIDOT.page.utils) window.WIKIDOT.page.utils = {};
                      if (typeof window.WIKIDOT.page.utils.scrollToReference !== 'function') {
                        window.WIKIDOT.page.utils.scrollToReference = function(id) {
                          var target = id ? document.getElementById(id) : null;
                          if (target && target.scrollIntoView) {
                            target.scrollIntoView({ behavior: 'smooth', block: 'center' });
                          }
                        };
                      }

                      if (window.__scpInteractFallbackBound) return;
                      window.__scpInteractFallbackBound = true;

                      document.addEventListener('click', function(e) {
                        var link = e.target && e.target.closest ? e.target.closest('.collapsible-block-link') : null;
                        if (link) {
                          var block = link.closest('.collapsible-block');
                          if (block) {
                            var folded = block.querySelector(':scope > .collapsible-block-folded');
                            var unfolded = block.querySelector(':scope > .collapsible-block-unfolded');
                            if (folded && unfolded) {
                              var wasHidden = window.getComputedStyle(unfolded).display === 'none';
                              setTimeout(function() {
                                var stillHidden = window.getComputedStyle(unfolded).display === 'none';
                                if (stillHidden === wasHidden) {
                                  folded.style.display = wasHidden ? 'none' : 'block';
                                  unfolded.style.display = wasHidden ? 'block' : 'none';
                                }
                                if (window.getComputedStyle(unfolded).display !== 'none') {
                                  hydrateRevealedIframes(unfolded);
                                }
                              }, 60);
                            }
                          }
                          return;
                        }

                        var tabLink = e.target && e.target.closest ? e.target.closest('.yui-nav > li > a') : null;
                        if (tabLink) {
                          var li = tabLink.parentElement;
                          var navset = li ? li.closest('.yui-navset') : null;
                          if (li && navset) {
                            var wasSelected = li.classList.contains('selected');
                            setTimeout(function() {
                              var lis = Array.prototype.slice.call(navset.querySelectorAll(':scope > .yui-nav > li'));
                              var panels = Array.prototype.slice.call(navset.querySelectorAll(':scope > .yui-content > div'));
                              var idx = lis.indexOf(li);
                              if (!wasSelected && !li.classList.contains('selected') && idx >= 0 && panels.length === lis.length) {
                                for (var i = 0; i < lis.length; i++) {
                                  lis[i].classList.toggle('selected', i === idx);
                                  panels[i].style.display = (i === idx) ? 'block' : 'none';
                                }
                              }
                              var activeIdx = -1;
                              for (var j = 0; j < lis.length; j++) {
                                if (lis[j].classList.contains('selected')) { activeIdx = j; break; }
                              }
                              if (activeIdx >= 0 && panels[activeIdx]) {
                                hydrateRevealedIframes(panels[activeIdx]);
                              }
                            }, 60);
                          }
                          return;
                        }

                        var closeAnchor = e.target && e.target.closest ? e.target.closest('a[href="###"], a[href="#_"], a[href="#"]') : null;
                        if (closeAnchor) {
                          var parentModal = closeAnchor.closest('#u-credit-view, #u-credit-otherwise, .modalbox, :target');
                          if (parentModal) {
                            var mcs = window.getComputedStyle(parentModal);
                            if (parentModal.classList.contains('modalbox') || mcs.position === 'fixed') {
                              e.preventDefault();
                              closeTargetModal();
                              return;
                            }
                          }
                        }
                      }, true);
                    }

                    installWikidotInteractionFallback();
                    installPopupCloseResilience();

                    if (!window.__scpMutationBound) {
                      window.__scpMutationBound = true;
                      var mutTimer = null;
                      var mainHost = document.getElementById('main-content') || document.body;
                      if (mainHost && typeof MutationObserver !== 'undefined') {
                        var mo = new MutationObserver(function() {
                          if (mutTimer) clearTimeout(mutTimer);
                          mutTimer = setTimeout(function() {
                            repairImages(mainHost);
                            applyDarkDomAdaptation();
                            patchCreditModals();
                            patchOwindows();
                            patchActiveTargetOverlay();
                          }, 180);
                        });
                        mo.observe(document.body || mainHost, { childList: true, subtree: true });
                      }
                    }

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

                // Batched zero-thrashing mobile layout repair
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
                    if (el.closest('#u-credit-view, #u-credit-otherwise, .modalcontainer, .modalbox, .owindow, #odialog-container')) continue;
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

                // Auto-fallback for slow/collapsed [[html]] iframe tabs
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

                bindScrollAndMeta(pageAlreadyDark);
              } catch (e) {}
            })();
        """.trimIndent()
    }

    /**
     * Toggles all Wikidot collapsible blocks and HTML5 <details> elements inside the article
     * and returns the count of affected blocks so the UI can show clear feedback.
     */
    fun buildToggleCollapsiblesScript(expand: Boolean): String = """
        (function() {
          var count = 0;
          var blocks = document.querySelectorAll('.collapsible-block');
          for (var i = 0; i < blocks.length; i++) {
            var folded = blocks[i].querySelector(':scope > .collapsible-block-folded');
            var unfolded = blocks[i].querySelector(':scope > .collapsible-block-unfolded');
            if (folded && unfolded) {
              folded.style.display = ${if (expand) "'none'" else "'block'"};
              unfolded.style.display = ${if (expand) "'block'" else "'none'"};
              ${if (expand) "if (window.__scpHydrateRevealedIframes) window.__scpHydrateRevealedIframes(unfolded);" else ""}
              count++;
            }
          }
          var details = document.querySelectorAll('#page-content details, .reader-body details');
          for (var j = 0; j < details.length; j++) {
            details[j].open = ${if (expand) "true" else "false"};
            count++;
          }
          return count;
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
     * Handles genuine sub-frame iframe load failures strictly by exact URL (or Wikidot [[html]] hash)
     * matching — NEVER by host-only matching, so an unrelated image/CSS/font failure on wdfiles.com
     * can never kill healthy interactive [[html]] or local--code modules.
     * Hidden helper frames (styleFrame/interwiki/credit:backmodule) are hidden quietly; visible
     * interactive modules auto-retry once before showing an interactive retry + browser-open bar.
     */
    fun buildIsolateFailedIframeScript(failingUrl: String, errorDesc: String = ""): String {
        val escaped = failingUrl
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\n", "")
            .replace("\r", "")
        val escapedErr = errorDesc
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\n", "")
            .replace("\r", "")
        return """
            (function() {
              try {
                var target = '$escaped';
                var errDesc = '$escapedErr';
                if (!target) return;

                var tUrl = null;
                try { tUrl = new URL(target, window.location.href); } catch (_) { return; }
                var tHost = (tUrl.hostname || '').toLowerCase();
                var tPath = (tUrl.pathname || '').replace(/\/+$/, '');
                if (!tPath || tPath === '/') return;

                // Extract Wikidot [[html]] hash when /<slug>/html/<hash> redirects to /local--html/<slug>/<hash>/...
                var tHashMatch = tPath.match(/\/(?:local--)?html\/[^/]+\/([a-f0-9-]{12,})/i) ||
                  tPath.match(/\/html\/([a-f0-9-]{12,})/i);
                var tHash = tHashMatch ? tHashMatch[1].toLowerCase() : '';

                var frames = document.querySelectorAll('iframe');
                for (var i = 0; i < frames.length; i++) {
                  var f = frames[i];
                  var rawSrc = f.getAttribute('src') || '';
                  if (!rawSrc) continue;
                  var fUrl = null;
                  try { fUrl = new URL(rawSrc, window.location.href); } catch (_) { continue; }
                  var fHost = (fUrl.hostname || '').toLowerCase();
                  var fPath = (fUrl.pathname || '').replace(/\/+$/, '');

                  var exactMatch = (fHost === tHost && fPath === tPath);
                  var hashMatch = !!(tHash && fPath.toLowerCase().indexOf(tHash) >= 0);
                  if (!exactMatch && !hashMatch) continue;

                  var lowerSrc = rawSrc.toLowerCase();
                  var isHelperOrHidden = lowerSrc.indexOf('styleframe') >= 0 ||
                    lowerSrc.indexOf('interwiki') >= 0 ||
                    lowerSrc.indexOf('credit%3abackmodule') >= 0 ||
                    lowerSrc.indexOf('credit:backmodule') >= 0 ||
                    lowerSrc.indexOf('iframe-resize') >= 0 ||
                    lowerSrc.indexOf('wd-adunit') >= 0 ||
                    lowerSrc.indexOf('nitropay') >= 0;

                  if (isHelperOrHidden) {
                    f.style.setProperty('display', 'none', 'important');
                    continue;
                  }

                  // Avoid double-triggering while an automatic retry is already in flight
                  var retryingAt = parseInt(f.getAttribute('data-scp-iframe-retrying-at') || '0', 10);
                  if (retryingAt > 0 && (Date.now() - retryingAt) < 4500) {
                    continue;
                  }

                  if (!f.__scpLoadBound) {
                    f.__scpLoadBound = true;
                    (function(frameEl) {
                      frameEl.addEventListener('load', function() {
                        frameEl.removeAttribute('data-scp-iframe-retrying-at');
                        if (frameEl.__scpErrCard) frameEl.__scpErrCard.style.display = 'none';
                        frameEl.style.removeProperty('display');
                      });
                    })(f);
                  }

                  var retryCount = parseInt(f.getAttribute('data-scp-iframe-retry') || '0', 10);
                  if (retryCount === 0) {
                    f.setAttribute('data-scp-iframe-retry', '1');
                    f.setAttribute('data-scp-iframe-retrying-at', String(Date.now()));
                    var origHref = f.getAttribute('data-scp-orig-iframe-src') || fUrl.href;
                    f.setAttribute('data-scp-orig-iframe-src', origHref);
                    if (origHref.indexOf('https://') === 0 && origHref.toLowerCase().indexOf('wdfiles.com/') >= 0) {
                      f.src = 'http://' + origHref.substring(8);
                    } else if (origHref.indexOf('http://') === 0) {
                      f.src = 'https://' + origHref.substring(7);
                    } else {
                      f.src = origHref;
                    }
                    continue;
                  }

                  f.removeAttribute('data-scp-iframe-retrying-at');
                  f.style.setProperty('display', 'none', 'important');

                  if (f.__scpErrCard) {
                    f.__scpErrCard.style.display = 'block';
                    continue;
                  }

                  var card = document.createElement('div');
                  card.style.cssText = 'margin:8px 0;padding:10px 12px;border:1px dashed #8A93A2;border-radius:4px;font-size:12px;color:#8D94A2;background:rgba(128,128,128,0.09);line-height:1.55;';
                  var msg = document.createElement('div');
                  msg.style.cssText = 'font-family:monospace;margin-bottom:8px;';
                  msg.textContent = '// 互动模块 [' + (fHost || tHost) + '] 暂不可达' + (errDesc ? ' (' + errDesc + ')' : '');
                  card.appendChild(msg);

                  var btnRow = document.createElement('div');
                  btnRow.style.cssText = 'display:flex;flex-wrap:wrap;gap:8px;';

                  var retryBtn = document.createElement('button');
                  retryBtn.type = 'button';
                  retryBtn.textContent = '重试加载模块';
                  retryBtn.style.cssText = 'padding:5px 10px;border:1px solid #9E1420;border-radius:3px;background:#9E1420;color:#fff;font-size:12px;font-weight:600;cursor:pointer;';
                  (function(frameEl, cardEl, fallbackHref) {
                    retryBtn.addEventListener('click', function() {
                      cardEl.style.display = 'none';
                      frameEl.style.removeProperty('display');
                      frameEl.setAttribute('data-scp-iframe-retry', '1');
                      frameEl.setAttribute('data-scp-iframe-retrying-at', String(Date.now()));
                      frameEl.src = fallbackHref;
                    });
                  })(f, card, f.getAttribute('data-scp-orig-iframe-src') || fUrl.href);
                  btnRow.appendChild(retryBtn);

                  var extBtn = document.createElement('button');
                  extBtn.type = 'button';
                  extBtn.textContent = '浏览器独立打开';
                  extBtn.style.cssText = 'padding:5px 10px;border:1px solid #6E7685;border-radius:3px;background:transparent;color:inherit;font-size:12px;cursor:pointer;';
                  (function(openHref) {
                    extBtn.addEventListener('click', function() {
                      if (window.ScpNativeBridge && window.ScpNativeBridge.openExternalUrl) {
                        window.ScpNativeBridge.openExternalUrl(openHref);
                      }
                    });
                  })(f.getAttribute('data-scp-orig-iframe-src') || fUrl.href);
                  btnRow.appendChild(extBtn);

                  card.appendChild(btnRow);
                  f.__scpErrCard = card;
                  if (f.parentNode) f.parentNode.insertBefore(card, f.nextSibling);
                }
              } catch (e) {}
            })();
        """.trimIndent()
    }
}
