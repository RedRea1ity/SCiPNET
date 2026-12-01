package com.scponlinedb.android.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.data.model.ReadingEnginePreference
import com.scponlinedb.android.data.model.SiteRegistry
import com.scponlinedb.android.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "scipnet_settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val ACTIVE_SITE = stringPreferencesKey("active_site")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val READING_ENGINE = stringPreferencesKey("reading_engine")
        val FONT_SIZE_SP = intPreferencesKey("font_size_sp")
        val LINE_HEIGHT = floatPreferencesKey("line_height")
        val ORIGINAL_SIMPLIFY_CHROME = booleanPreferencesKey("original_simplify_chrome")
        val ORIGINAL_SMART_DARK_ADAPT = booleanPreferencesKey("original_smart_dark_adapt")
        val AUTO_CACHE_ON_READ = booleanPreferencesKey("auto_cache_on_read")
        val ZH_CN_BASE_URL = stringPreferencesKey("zh_cn_base_url")
        val EN_BASE_URL = stringPreferencesKey("en_base_url")
        val CROM_API_URL = stringPreferencesKey("crom_api_url")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            activeSite = SiteRegistry.normalizeSiteId(prefs[Keys.ACTIVE_SITE]),
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            readingEngine = ReadingEnginePreference.fromKey(prefs[Keys.READING_ENGINE]),
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 16).coerceIn(13, 24),
            lineHeight = (prefs[Keys.LINE_HEIGHT] ?: 1.75f).coerceIn(1.4f, 2.2f),
            originalSimplifyChrome = prefs[Keys.ORIGINAL_SIMPLIFY_CHROME] ?: true,
            originalSmartDarkAdapt = prefs[Keys.ORIGINAL_SMART_DARK_ADAPT] ?: true,
            autoCacheOnRead = prefs[Keys.AUTO_CACHE_ON_READ] ?: false,
            zhCnBaseUrl = prefs[Keys.ZH_CN_BASE_URL]?.ifBlank { null } ?: SiteRegistry.ZH_CN.defaultBaseUrl,
            enBaseUrl = prefs[Keys.EN_BASE_URL]?.ifBlank { null } ?: SiteRegistry.EN.defaultBaseUrl,
            cromApiUrl = prefs[Keys.CROM_API_URL]?.ifBlank { null } ?: "https://api.crom.avn.sh/graphql"
        )
    }

    suspend fun current(): AppSettings = settingsFlow.first()

    suspend fun setActiveSite(site: String) {
        context.settingsDataStore.edit { it[Keys.ACTIVE_SITE] = SiteRegistry.normalizeSiteId(site) }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.storageKey }
    }

    suspend fun setReadingEngine(engine: ReadingEnginePreference) {
        context.settingsDataStore.edit { it[Keys.READING_ENGINE] = engine.storageKey }
    }

    suspend fun setFontSize(sizeSp: Int) {
        context.settingsDataStore.edit { it[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(13, 24) }
    }

    suspend fun setLineHeight(lineHeight: Float) {
        context.settingsDataStore.edit { it[Keys.LINE_HEIGHT] = lineHeight.coerceIn(1.4f, 2.2f) }
    }

    suspend fun setOriginalSimplifyChrome(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.ORIGINAL_SIMPLIFY_CHROME] = enabled }
    }

    suspend fun setOriginalSmartDarkAdapt(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.ORIGINAL_SMART_DARK_ADAPT] = enabled }
    }

    suspend fun setAutoCacheOnRead(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_CACHE_ON_READ] = enabled }
    }

    suspend fun setMirrorUrls(zhCnUrl: String, enUrl: String, cromUrl: String) {
        context.settingsDataStore.edit {
            it[Keys.ZH_CN_BASE_URL] = zhCnUrl.trim().trimEnd('/').ifBlank { SiteRegistry.ZH_CN.defaultBaseUrl }
            it[Keys.EN_BASE_URL] = enUrl.trim().trimEnd('/').ifBlank { SiteRegistry.EN.defaultBaseUrl }
            it[Keys.CROM_API_URL] = cromUrl.trim().ifBlank { "https://api.crom.avn.sh/graphql" }
        }
    }
}
