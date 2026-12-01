package com.scponlinedb.android.data.network

import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * Bridges OkHttp requests with Android WebView's persistent CookieManager so a single
 * official Wikidot sign-in authenticates both full-CSS WebViews and OkHttp API calls.
 */
class WebViewCookieJar : CookieJar {
    private val cookieManager: CookieManager?
        get() = runCatching { CookieManager.getInstance() }.getOrNull()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val cm = cookieManager ?: return
        val urlString = url.toString()
        cookies.forEach { cookie ->
            cm.setCookie(urlString, cookie.toString())
        }
        cm.flush()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val cm = cookieManager ?: return emptyList()
        val raw = cm.getCookie(url.toString()) ?: return emptyList()
        return raw.split(";")
            .mapNotNull { pair ->
                val trimmed = pair.trim()
                if (trimmed.isEmpty()) return@mapNotNull null
                Cookie.parse(url, trimmed)
            }
    }

    fun hasWikidotSessionCookie(): Boolean {
        val cm = cookieManager ?: return false
        val probeUrls = listOf(
            "https://www.wikidot.com/",
            "https://scp-wiki.wikidot.com/",
            "https://scp-wiki-cn.wikidot.com/"
        )
        return probeUrls.any { url ->
            val raw = cm.getCookie(url).orEmpty()
            raw.contains("WIKIDOT_SESSION_ID=", ignoreCase = true) ||
                raw.contains("wikidot_udsession_1=", ignoreCase = true) ||
                raw.contains("session", ignoreCase = true)
        }
    }

    fun clearWikidotCookies(onComplete: (() -> Unit)? = null) {
        val cm = cookieManager
        if (cm == null) {
            onComplete?.invoke()
            return
        }
        val domains = listOf(
            "https://www.wikidot.com/",
            "https://wikidot.com/",
            "https://scp-wiki.wikidot.com/",
            "https://scp-wiki-cn.wikidot.com/",
            "http://scp-wiki.wikidot.com/",
            "http://scp-wiki-cn.wikidot.com/"
        )
        domains.forEach { url ->
            val existing = cm.getCookie(url).orEmpty()
            existing.split(";").forEach { part ->
                val name = part.substringBefore("=").trim()
                if (name.isNotEmpty()) {
                    cm.setCookie(url, "$name=; Max-Age=0; path=/; domain=.wikidot.com")
                    cm.setCookie(url, "$name=; Max-Age=0; path=/")
                }
            }
        }
        cm.removeAllCookies {
            cm.flush()
            onComplete?.invoke()
        }
    }
}
