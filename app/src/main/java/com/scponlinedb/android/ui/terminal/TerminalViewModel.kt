package com.scponlinedb.android.ui.terminal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.scponlinedb.android.data.cache.OfflineCacheManager
import com.scponlinedb.android.data.db.CacheStats
import com.scponlinedb.android.data.model.AppSettings
import com.scponlinedb.android.data.model.ConnectivityResult
import com.scponlinedb.android.data.model.ReadingEnginePreference
import com.scponlinedb.android.data.model.SiteRegistry
import com.scponlinedb.android.data.model.ThemeMode
import com.scponlinedb.android.data.model.WikidotAuthState
import com.scponlinedb.android.data.network.GitHubReleaseInfo
import com.scponlinedb.android.data.network.GitHubUpdater
import com.scponlinedb.android.data.network.WikidotAuthManager
import com.scponlinedb.android.data.prefs.SettingsRepository
import com.scponlinedb.android.data.repository.ScpRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TerminalUiState(
    val testingConnectivity: Boolean = false,
    val connectivityResults: List<ConnectivityResult> = emptyList(),
    val checkingUpdate: Boolean = false,
    val downloadingUpdate: Boolean = false,
    val updateProgress: Float = 0f,
    val latestRelease: GitHubReleaseInfo? = null,
    val updateError: String? = null,
    val statusNotice: String? = null
)

class TerminalViewModel(
    private val repository: ScpRepository,
    private val cacheManager: OfflineCacheManager,
    private val settingsRepository: SettingsRepository,
    private val authManager: WikidotAuthManager,
    private val gitHubUpdater: GitHubUpdater
) : ViewModel() {

    val settings: StateFlow<AppSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val authState: StateFlow<WikidotAuthState> = authManager.authState

    val cacheStats: StateFlow<CacheStats> = cacheManager.observeStats()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CacheStats(0, 0L))

    private val _uiState = MutableStateFlow(TerminalUiState())
    val uiState: StateFlow<TerminalUiState> = _uiState.asStateFlow()

    fun refreshAuthStatus() {
        viewModelScope.launch {
            val st = authManager.checkAuthStatus(force = true)
            _uiState.update {
                it.copy(
                    statusNotice = if (st.loggedIn) "已验证 Wikidot 登录态：${st.username}" else "当前未登录 Wikidot 账号"
                )
            }
        }
    }

    fun logoutWikidot() {
        authManager.logout()
        _uiState.update { it.copy(statusNotice = "已清除 Wikidot 会话并退出登录") }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setReadingEngine(engine: ReadingEnginePreference) {
        viewModelScope.launch { settingsRepository.setReadingEngine(engine) }
    }

    fun setOriginalSimplifyChrome(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setOriginalSimplifyChrome(enabled) }
    }

    fun setOriginalSmartDarkAdapt(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setOriginalSmartDarkAdapt(enabled) }
    }

    fun setAutoCacheOnRead(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoCacheOnRead(enabled) }
    }

    fun setFontSize(sizeSp: Int) {
        viewModelScope.launch { settingsRepository.setFontSize(sizeSp) }
    }

    fun setLineHeight(lineHeight: Float) {
        viewModelScope.launch { settingsRepository.setLineHeight(lineHeight) }
    }

    fun saveMirrors(cnUrl: String, enUrl: String, cromUrl: String) {
        viewModelScope.launch {
            settingsRepository.setMirrorUrls(cnUrl, enUrl, cromUrl)
            _uiState.update { it.copy(statusNotice = "镜像与接口配置已保存") }
        }
    }

    fun resetMirrors() {
        saveMirrors(
            cnUrl = SiteRegistry.ZH_CN.defaultBaseUrl,
            enUrl = SiteRegistry.EN.defaultBaseUrl,
            cromUrl = "https://api.crom.avn.sh/graphql"
        )
    }

    fun runConnectivityTest() {
        if (_uiState.value.testingConnectivity) return
        viewModelScope.launch {
            _uiState.update { it.copy(testingConnectivity = true) }
            val results = repository.testConnectivity()
            _uiState.update {
                it.copy(testingConnectivity = false, connectivityResults = results)
            }
        }
    }

    fun clearAllCache() {
        viewModelScope.launch {
            cacheManager.clearAll()
            _uiState.update { it.copy(statusNotice = "已清空全部离线档案与本地图片缓存") }
        }
    }

    fun checkForUpdates() {
        if (_uiState.value.checkingUpdate || _uiState.value.downloadingUpdate) return
        viewModelScope.launch {
            _uiState.update { it.copy(checkingUpdate = true, updateError = null) }
            gitHubUpdater.checkLatestRelease()
                .onSuccess { info ->
                    _uiState.update {
                        it.copy(
                            checkingUpdate = false,
                            latestRelease = info,
                            updateError = null,
                            statusNotice = if (info.hasUpdate) {
                                "发现 GitHub 新版本 ${info.tagName}"
                            } else {
                                "当前已是最新版本（GitHub 最新为 ${info.tagName}）"
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            checkingUpdate = false,
                            updateError = err.message ?: "检查更新失败",
                            statusNotice = "检查更新失败：${err.message ?: "网络异常"}"
                        )
                    }
                }
        }
    }

    fun downloadAndInstallLatest() {
        val release = _uiState.value.latestRelease ?: return
        val apkUrl = release.apkDownloadUrl
        if (apkUrl.isNullOrBlank()) {
            _uiState.update { it.copy(statusNotice = "该 Release 未附带 APK 安装包，请前往 GitHub 页面下载") }
            return
        }
        if (_uiState.value.downloadingUpdate) return
        viewModelScope.launch {
            _uiState.update { it.copy(downloadingUpdate = true, updateProgress = 0f, updateError = null) }
            gitHubUpdater.downloadApk(
                url = apkUrl,
                fileName = release.apkFileName ?: "SCiPNET-${release.tagName}.apk",
                onProgress = { progress ->
                    _uiState.update { it.copy(updateProgress = progress) }
                }
            ).onSuccess { apkFile ->
                val launched = gitHubUpdater.installApk(apkFile)
                _uiState.update {
                    it.copy(
                        downloadingUpdate = false,
                        statusNotice = if (launched) {
                            "已下载 ${release.tagName}，正在唤起系统安装器"
                        } else {
                            "请先授予“安装未知应用”权限，再点击安装"
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        downloadingUpdate = false,
                        updateError = err.message ?: "下载失败",
                        statusNotice = "下载新版本失败：${err.message ?: "网络异常"}"
                    )
                }
            }
        }
    }

    fun consumeNotice() {
        _uiState.update { it.copy(statusNotice = null) }
    }

    class Factory(
        private val repository: ScpRepository,
        private val cacheManager: OfflineCacheManager,
        private val settingsRepository: SettingsRepository,
        private val authManager: WikidotAuthManager,
        private val gitHubUpdater: GitHubUpdater
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TerminalViewModel(repository, cacheManager, settingsRepository, authManager, gitHubUpdater) as T
        }
    }
}
