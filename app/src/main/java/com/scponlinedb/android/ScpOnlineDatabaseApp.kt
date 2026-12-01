package com.scponlinedb.android

import android.app.Application
import android.content.Context
import com.scponlinedb.android.data.cache.OfflineCacheManager
import com.scponlinedb.android.data.db.AppDatabase
import com.scponlinedb.android.data.network.GitHubUpdater
import com.scponlinedb.android.data.network.ScpApiClient
import com.scponlinedb.android.data.network.WebViewCookieJar
import com.scponlinedb.android.data.network.WikidotAuthManager
import com.scponlinedb.android.data.prefs.SettingsRepository
import com.scponlinedb.android.data.repository.ScpRepository

class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.build(context)
    val settingsRepository: SettingsRepository = SettingsRepository(context)
    val cookieJar: WebViewCookieJar = WebViewCookieJar()
    val apiClient: ScpApiClient = ScpApiClient(cookieJar)
    val authManager: WikidotAuthManager = WikidotAuthManager(apiClient, settingsRepository)
    val gitHubUpdater: GitHubUpdater = GitHubUpdater(context, apiClient)
    val cacheManager: OfflineCacheManager = OfflineCacheManager(
        context = context,
        cacheDao = database.articleCacheDao(),
        apiClient = apiClient
    )
    val repository: ScpRepository = ScpRepository(
        apiClient = apiClient,
        cacheManager = cacheManager,
        favoriteDao = database.favoriteDao(),
        historyDao = database.historyDao(),
        seriesCacheDao = database.seriesCacheDao(),
        settingsRepository = settingsRepository
    )
}

class ScpOnlineDatabaseApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
