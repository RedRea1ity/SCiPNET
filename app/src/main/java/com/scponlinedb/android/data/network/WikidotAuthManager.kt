package com.scponlinedb.android.data.network

import com.scponlinedb.android.data.model.SiteRegistry
import com.scponlinedb.android.data.model.WikidotAuthState
import com.scponlinedb.android.data.prefs.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Manages unified Wikidot authentication across all Wikidot-hosted SCP sites
 * (中文站 / EN主站 / JP / DE / FR / KO / ZH-TR / INT etc.) using WebView's persistent
 * CookieManager bridged into OkHttp.
 */
class WikidotAuthManager(
    private val apiClient: ScpApiClient,
    private val settingsRepository: SettingsRepository
) {
    companion object {
        const val WIKIDOT_LOGIN_URL = "https://www.wikidot.com/default--flow/login__LoginPopupScreen"
    }

    private val _authState = MutableStateFlow(WikidotAuthState())
    val authState: StateFlow<WikidotAuthState> = _authState.asStateFlow()

    suspend fun checkAuthStatus(force: Boolean = false): WikidotAuthState = withContext(Dispatchers.IO) {
        val current = _authState.value
        val now = System.currentTimeMillis()
        if (!force && current.checkedAt > 0 && now - current.checkedAt < 15_000L) {
            return@withContext current
        }

        _authState.value = current.copy(checking = true)

        if (!apiClient.cookieJar.hasWikidotSessionCookie()) {
            val signedOut = WikidotAuthState(loggedIn = false, checkedAt = now, checking = false)
            _authState.value = signedOut
            return@withContext signedOut
        }

        val settings = settingsRepository.current()
        val activeUrl = "${settings.baseUrlFor(settings.activeSite)}/"
        val probeUrls = listOf(
            activeUrl,
            "${settings.baseUrlFor(SiteRegistry.ZH_CN.id)}/",
            "https://scp-wiki.wikidot.com/"
        ).filter { it.contains("wikidot.com", ignoreCase = true) }.distinct()

        for (url in probeUrls) {
            val parsed = runCatching {
                val (code, html) = apiClient.fetchRawHtml(url)
                if (code !in 200..299) return@runCatching null
                ScpHtmlParser.parseWikidotLoginStatus(html, System.currentTimeMillis())
            }.getOrNull()

            if (parsed != null) {
                val finalState = parsed.copy(checking = false)
                _authState.value = finalState
                return@withContext finalState
            }
        }

        val fallback = WikidotAuthState(loggedIn = false, checkedAt = System.currentTimeMillis(), checking = false)
        _authState.value = fallback
        fallback
    }

    fun logout() {
        apiClient.cookieJar.clearWikidotCookies {
            _authState.value = WikidotAuthState(
                loggedIn = false,
                checkedAt = System.currentTimeMillis(),
                checking = false
            )
        }
        _authState.value = WikidotAuthState(
            loggedIn = false,
            checkedAt = System.currentTimeMillis(),
            checking = false
        )
    }
}
