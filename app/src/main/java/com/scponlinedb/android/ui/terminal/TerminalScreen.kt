package com.scponlinedb.android.ui.terminal

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.scponlinedb.android.BuildConfig
import com.scponlinedb.android.data.model.ReadingEnginePreference
import com.scponlinedb.android.data.model.SiteRegistry
import com.scponlinedb.android.data.model.ThemeMode
import com.scponlinedb.android.data.network.GitHubUpdater
import com.scponlinedb.android.ui.components.SectionRuleHeader
import com.scponlinedb.android.ui.components.formatByteSize
import com.scponlinedb.android.ui.theme.LocalScpPalette
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun TerminalScreen(
    viewModel: TerminalViewModel,
    onOpenWikidotLogin: () -> Unit,
    onOpenArticle: (site: String, slug: String) -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val authState by viewModel.authState.collectAsState()
    val cacheStats by viewModel.cacheStats.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val palette = LocalScpPalette.current
    val context = LocalContext.current

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var cnUrlInput by remember(settings.zhCnBaseUrl) { mutableStateOf(settings.zhCnBaseUrl) }
    var enUrlInput by remember(settings.enBaseUrl) { mutableStateOf(settings.enBaseUrl) }
    var cromUrlInput by remember(settings.cromApiUrl) { mutableStateOf(settings.cromApiUrl) }
    var showClearCacheDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.statusNotice) {
        val msg = uiState.statusNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeNotice()
    }

    Scaffold(
        containerColor = palette.bgApp,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.bgSurface)
                    .statusBarsPadding()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(palette.crimson)
                )
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        text = "SCiPNET 终端控制与认证",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "SCiPNET // RAISA v${BuildConfig.VERSION_NAME} · Foundation Mobile Terminal",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                }
                HorizontalDivider(color = palette.border)
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Wikidot Account Card
                item {
                    SectionRuleHeader(title = "Wikidot 统一账号直登")
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = palette.bgSurface,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (!authState.avatarUrl.isNullOrBlank()) {
                                    AsyncImage(
                                        model = authState.avatarUrl,
                                        contentDescription = "Wikidot Avatar",
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .border(1.dp, palette.borderStrong, CircleShape)
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.AccountCircle,
                                        contentDescription = null,
                                        tint = if (authState.loggedIn) palette.statusGreen else palette.inkMuted,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (authState.loggedIn) authState.username.orEmpty() else "未认证访客状态",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.inkPrimary
                                    )
                                    Text(
                                        text = if (authState.loggedIn) {
                                            "会话有效（主站与中文分部通用）· 可在原版模式直接评分与回复"
                                        } else {
                                            "使用官方 Wikidot 页面登录，客户端绝不读取或保存密码"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkSecondary
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = onOpenWikidotLogin,
                                    shape = RoundedCornerShape(4.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.crimson)
                                ) {
                                    Text(if (authState.loggedIn) "切换 / 重登账号" else "直登 Wikidot")
                                }
                                OutlinedButton(
                                    onClick = { viewModel.refreshAuthStatus() },
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(1.dp, palette.borderStrong)
                                ) {
                                    Text(
                                        text = if (authState.checking) "检测中..." else "校验状态",
                                        color = palette.inkPrimary
                                    )
                                }
                                if (authState.loggedIn) {
                                    OutlinedButton(
                                        onClick = { viewModel.logoutWikidot() },
                                        shape = RoundedCornerShape(4.dp),
                                        border = BorderStroke(1.dp, palette.statusRed)
                                    ) {
                                        Text("退出", color = palette.statusRed)
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Theme Appearance (Light / Dark / System)
                item {
                    SectionRuleHeader(title = "深浅色外观模式")
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = palette.bgSurface,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ThemeMode.entries.forEach { mode ->
                                    val selected = settings.themeMode == mode
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(if (selected) palette.crimson else palette.bgApp)
                                            .border(1.dp, if (selected) palette.crimson else palette.border, RoundedCornerShape(4.dp))
                                            .clickable { viewModel.setThemeMode(mode) }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) Color.White else palette.inkPrimary
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "同步作用于终端界面、状态栏、纯净阅读器及原版网页智能深色适配。",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkMuted
                            )
                        }
                    }
                }

                // 3. Reading Engine & Complex CSS Strategy
                item {
                    SectionRuleHeader(title = "阅读引擎与复杂 CSS 适配策略")
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = palette.bgSurface,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ReadingEnginePreference.entries.forEach { pref ->
                                val selected = settings.readingEngine == pref
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { viewModel.setReadingEngine(pref) },
                                    color = if (selected) palette.crimsonSoft else palette.bgApp,
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(1.dp, if (selected) palette.crimson else palette.border)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = pref.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (selected) palette.crimson else palette.inkPrimary
                                        )
                                        Text(
                                            text = pref.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkSecondary
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = palette.border)

                            SettingSwitchRow(
                                title = "原版模式精简原站页眉与侧边栏",
                                subtitle = "专注移动端正文阅读，同时保留 Wikidot 评分与讨论操作区",
                                checked = settings.originalSimplifyChrome,
                                onCheckedChange = { viewModel.setOriginalSimplifyChrome(it) }
                            )
                            SettingSwitchRow(
                                title = "原版深色模式智能适配",
                                subtitle = "自动检测页面亮度：暗色 SCP 主题原样保留，亮色页面无滤镜动态深色渲染并保护图片可见性",
                                checked = settings.originalSmartDarkAdapt,
                                onCheckedChange = { viewModel.setOriginalSmartDarkAdapt(it) }
                            )
                            SettingSwitchRow(
                                title = "阅读时自动缓存离线档案",
                                subtitle = "在线打开条目后自动保存正文与图片至本地 SQLite 离线库",
                                checked = settings.autoCacheOnRead,
                                onCheckedChange = { viewModel.setAutoCacheOnRead(it) }
                            )
                        }
                    }
                }

                // 4. Mirror URLs & Connectivity Diagnostics
                item {
                    SectionRuleHeader(title = "数据源镜像与节点测速")
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = palette.bgSurface,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MirrorTextField("中文维基站地址 (scp-wiki-cn)", cnUrlInput) { cnUrlInput = it }
                            MirrorTextField("英文主站地址 (scp-wiki)", enUrlInput) { enUrlInput = it }
                            MirrorTextField("Crom GraphQL API", cromUrlInput) { cromUrlInput = it }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.saveMirrors(cnUrlInput, enUrlInput, cromUrlInput) },
                                    shape = RoundedCornerShape(4.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.crimson)
                                ) {
                                    Text("保存配置")
                                }
                                OutlinedButton(
                                    onClick = { viewModel.resetMirrors() },
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(1.dp, palette.borderStrong)
                                ) {
                                    Text("恢复默认", color = palette.inkPrimary)
                                }
                                OutlinedButton(
                                    onClick = { viewModel.runConnectivityTest() },
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(1.dp, palette.borderStrong)
                                ) {
                                    Text(
                                        if (uiState.testingConnectivity) "测速中..." else "连通测速",
                                        color = palette.inkPrimary
                                    )
                                }
                            }

                            if (uiState.connectivityResults.isNotEmpty()) {
                                HorizontalDivider(color = palette.border)
                                uiState.connectivityResults.forEach { res ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(palette.bgApp)
                                            .border(1.dp, palette.border, RoundedCornerShape(3.dp))
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${res.code} · ${res.name}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.inkPrimary
                                        )
                                        Text(
                                            text = if (res.ok) "HTTP ${res.statusCode} · ${res.latencyMs}ms" else (res.error ?: "不可达"),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (res.ok) palette.statusGreen else palette.statusRed
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Storage & Attribution
                item {
                    SectionRuleHeader(title = "存储管理与开源声明")
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = palette.bgSurface,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, palette.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("离线档案库占用", style = MaterialTheme.typography.titleSmall, color = palette.inkPrimary)
                                    Text(
                                        "${cacheStats.count} 篇档案 · ${formatByteSize(cacheStats.totalBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkMuted
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showClearCacheDialog = true },
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(1.dp, palette.statusRed)
                                ) {
                                    Text("清空离线库", color = palette.statusRed)
                                }
                            }

                            HorizontalDivider(color = palette.border)

                            // GitHub Releases self-update bar
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = "版本更新 · v${BuildConfig.VERSION_NAME}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = palette.inkPrimary
                                        )
                                        val releaseInfo = uiState.latestRelease
                                        val subText = when {
                                            uiState.downloadingUpdate ->
                                                "正在从 GitHub 拉取新版本 (${(uiState.updateProgress * 100).toInt()}%)..."
                                            uiState.checkingUpdate ->
                                                "正在查询 ${GitHubUpdater.GITHUB_OWNER}/${GitHubUpdater.GITHUB_REPO}..."
                                            releaseInfo != null && releaseInfo.hasUpdate ->
                                                "发现新版本 ${releaseInfo.tagName}（点击右侧立即拉取安装）"
                                            releaseInfo != null ->
                                                "已是最新（GitHub 最新 ${releaseInfo.tagName}）"
                                            uiState.updateError != null ->
                                                uiState.updateError!!
                                            else ->
                                                "从 GitHub Releases (${GitHubUpdater.GITHUB_OWNER}/${GitHubUpdater.GITHUB_REPO}) 拉取最新版本"
                                        }
                                        Text(
                                            text = subText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (releaseInfo?.hasUpdate == true) palette.crimson else palette.inkMuted
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (uiState.latestRelease?.hasUpdate == true &&
                                            !uiState.latestRelease?.apkDownloadUrl.isNullOrBlank()
                                        ) {
                                            Button(
                                                onClick = { viewModel.downloadAndInstallLatest() },
                                                enabled = !uiState.downloadingUpdate,
                                                shape = RoundedCornerShape(4.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = palette.crimson),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = if (uiState.downloadingUpdate) "下载中" else "拉取更新",
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.checkForUpdates() },
                                            enabled = !uiState.checkingUpdate && !uiState.downloadingUpdate,
                                            shape = RoundedCornerShape(4.dp),
                                            border = BorderStroke(1.dp, palette.borderStrong),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = if (uiState.checkingUpdate) "检查中" else "检查更新",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.inkPrimary
                                            )
                                        }
                                    }
                                }

                                if (uiState.downloadingUpdate) {
                                    LinearProgressIndicator(
                                        progress = { uiState.updateProgress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp),
                                        color = palette.crimson,
                                        trackColor = palette.border
                                    )
                                }
                            }

                            HorizontalDivider(color = palette.border)

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "作者：",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                                Text(
                                    text = "红现实",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.crimson,
                                    textDecoration = TextDecoration.Underline,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .clickable {
                                            if (Random.nextFloat() < 0.45f) {
                                                onOpenArticle(SiteRegistry.ZH_CN.id, "scp-3001")
                                            } else {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("休谟读数 1.00 Hm · 现实基准稳定（再点试试？）")
                                                }
                                            }
                                        }
                                        .padding(horizontal = 3.dp, vertical = 1.dp)
                                )
                                Text(
                                    text = "· 使用 Antigravity（反重力）构建",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.inkSecondary
                                )
                            }

                            Text(
                                text = "GitHub 仓库：${GitHubUpdater.REPO_HTML_URL}（点击查看源码与历史版本）",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.crimson,
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .clickable {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_VIEW, Uri.parse(GitHubUpdater.REPO_HTML_URL))
                                            )
                                        }
                                    }
                                    .padding(vertical = 2.dp)
                            )

                            Text(
                                text = "SCiPNET // RAISA 客户端源码以 MIT 协议开源并发布至 GitHub，架构设计参考自开源项目 toydream525/scp-archive-desktop。所有 SCP 基金会文档内容、术语与徽标衍生素材均遵循 CC BY-SA 3.0 协议；全球各分部检索与随机接口由社区维护的 Crom API 提供支持。",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            containerColor = palette.bgSurface,
            title = { Text("确认清空离线档案库？", color = palette.inkPrimary) },
            text = { Text("将删除全部已缓存的 ${cacheStats.count} 篇文档与本地图片，不会影响你的收藏夹和登录态。", color = palette.inkSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showClearCacheDialog = false
                    viewModel.clearAllCache()
                }) {
                    Text("确认清空", color = palette.statusRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) {
                    Text("取消", color = palette.inkSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalScpPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = palette.inkPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.inkMuted)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun MirrorTextField(label: String, value: String, onValueChange: (String) -> Unit) {
    val palette = LocalScpPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodySmall.copy(
            fontFamily = FontFamily.Monospace,
            color = palette.inkPrimary
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = palette.crimson,
            unfocusedBorderColor = palette.border,
            focusedContainerColor = palette.bgInput,
            unfocusedContainerColor = palette.bgInput
        ),
        shape = RoundedCornerShape(4.dp),
        modifier = Modifier.fillMaxWidth()
    )
}
