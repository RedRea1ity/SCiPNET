package com.scponlinedb.android.ui.vault

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scponlinedb.android.ui.components.DossierItemRow
import com.scponlinedb.android.ui.components.DossierMessageBox
import com.scponlinedb.android.ui.components.formatByteSize
import com.scponlinedb.android.ui.theme.LocalScpPalette
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

private val vaultJson = Json { ignoreUnknownKeys = true }

@Composable
fun VaultScreen(
    viewModel: VaultViewModel,
    onOpenArticle: (site: String, slug: String) -> Unit
) {
    val cachedArticles by viewModel.cachedArticles.collectAsState()
    val cacheStats by viewModel.cacheStats.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val history by viewModel.history.collectAsState()
    val offlineQuery by viewModel.offlineQuery.collectAsState()
    val statusNotice by viewModel.statusNotice.collectAsState()
    val importing by viewModel.importing.collectAsState()
    val palette = LocalScpPalette.current
    val context = LocalContext.current

    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) }
    var showImportDialog by remember { mutableStateOf(false) }
    var pasteInput by remember { mutableStateOf("") }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            showImportDialog = false
            viewModel.importFavoritesFromUri(context, uri)
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportFavoritesToUri(context, uri)
        }
    }

    LaunchedEffect(statusNotice) {
        val msg = statusNotice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeNotice()
    }

    val tabs = listOf(
        "离线档案 (${cacheStats.count})",
        "收藏夹 (${favorites.size})",
        "阅读记录 (${history.size})"
    )

    Scaffold(
        containerColor = palette.bgApp,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(palette.bgApp)
                .statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.bgSurface)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(palette.crimson)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "本地档案库",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "SQLite 离线索引 · 已占用 ${formatByteSize(cacheStats.totalBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    when (selectedTab) {
                        1 -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(palette.crimsonSoft)
                                        .border(1.dp, palette.crimson, RoundedCornerShape(4.dp))
                                        .clickable(enabled = !importing) { showImportDialog = true }
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Default.FileUpload,
                                        contentDescription = "导入收藏",
                                        tint = palette.crimson,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (importing) "导入中" else "导入",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.crimson
                                    )
                                }
                                if (favorites.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(palette.bgApp)
                                            .border(1.dp, palette.borderStrong, RoundedCornerShape(4.dp))
                                            .clickable {
                                                exportFileLauncher.launch("SCiPNET-favorites-backup.json")
                                            }
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.FileDownload,
                                            contentDescription = "导出备份",
                                            tint = palette.inkSecondary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "导出",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.inkPrimary
                                        )
                                    }
                                }
                            }
                        }

                        2 -> {
                            if (history.isNotEmpty()) {
                                TextButton(onClick = { viewModel.clearHistory() }) {
                                    Text("清空历史", color = palette.crimson, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                // Segmented tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.bgApp)
                        .border(1.dp, palette.border, RoundedCornerShape(4.dp))
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    tabs.forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (active) palette.crimson else Color.Transparent)
                                .clickable { selectedTab = idx }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else palette.inkSecondary
                            )
                        }
                    }
                }

                if (selectedTab == 0) {
                    OutlinedTextField(
                        value = offlineQuery,
                        onValueChange = { viewModel.onOfflineQueryChange(it) },
                        placeholder = { Text("在离线档案中检索标题、编号、标签或摘要...", style = MaterialTheme.typography.bodySmall) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.crimson,
                            unfocusedBorderColor = palette.border,
                            focusedContainerColor = palette.bgInput,
                            unfocusedContainerColor = palette.bgInput,
                            focusedTextColor = palette.inkPrimary,
                            unfocusedTextColor = palette.inkPrimary
                        ),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .padding(bottom = 10.dp)
                    )
                }
                HorizontalDivider(color = palette.border)
            }

            when (selectedTab) {
                0 -> {
                    if (cachedArticles.isEmpty()) {
                        Box(modifier = Modifier.padding(14.dp)) {
                            DossierMessageBox(
                                title = if (offlineQuery.isBlank()) "暂无离线档案" else "未找到匹配的离线档案",
                                message = "阅读任意文档时点击顶部“离线”，或在“目录”页使用按系列批量离线下载功能，即可建立可断网查阅的本地库。"
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(cachedArticles, key = { it.articleKey }) { item ->
                                val tags = remember(item.tagsJson) {
                                    runCatching { vaultJson.decodeFromString<List<String>>(item.tagsJson) }.getOrDefault(emptyList())
                                }
                                DossierItemRow(
                                    site = item.site,
                                    slug = item.slug,
                                    title = item.title,
                                    subtitle = item.excerpt,
                                    rating = item.rating,
                                    tags = tags,
                                    metaLine = "/${item.slug} · ${formatByteSize(item.sizeBytes)} · 图 ${item.imageCount}" +
                                        if (item.hasComplexCss) " · 复杂CSS" else "",
                                    trailing = {
                                        IconButton(
                                            onClick = { viewModel.deleteCached(item.site, item.slug) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "删除缓存",
                                                tint = palette.inkMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    onClick = { onOpenArticle(item.site, item.slug) }
                                )
                            }
                        }
                    }
                }

                1 -> {
                    if (favorites.isEmpty()) {
                        Box(modifier = Modifier.padding(14.dp)) {
                            DossierMessageBox(
                                title = "收藏夹为空",
                                message = "在阅读任意文档时点击“收藏”，或直接导入叶落纷飞（ylf 3.x / 4.x：SCP.db / SCP_name.db）及 info.free.scp 备份数据库（.db / .zip）、JSON 或 SCP 编号清单。",
                                primaryLabel = "导入收藏（支持叶lf全版本）",
                                onPrimaryClick = { showImportDialog = true }
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(favorites, key = { it.articleKey }) { fav ->
                                DossierItemRow(
                                    site = fav.site,
                                    slug = fav.slug,
                                    title = fav.title,
                                    subtitle = fav.note,
                                    rating = fav.rating,
                                    metaLine = "/${fav.slug} · 分组: ${fav.groupName}",
                                    trailing = {
                                        IconButton(
                                            onClick = { viewModel.removeFavorite(fav.site, fav.slug) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "移出收藏",
                                                tint = palette.inkMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    onClick = { onOpenArticle(fav.site, fav.slug) }
                                )
                            }
                        }
                    }
                }

                else -> {
                    if (history.isEmpty()) {
                        Box(modifier = Modifier.padding(14.dp)) {
                            DossierMessageBox(
                                title = "暂无阅读记录",
                                message = "你查阅过的条目及滚动阅读进度都会自动保存在本地。"
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(history, key = { it.articleKey }) { h ->
                                val pct = (h.scrollRatio * 100f).roundToInt()
                                DossierItemRow(
                                    site = h.site,
                                    slug = h.slug,
                                    title = h.title,
                                    subtitle = h.subtitle,
                                    rating = h.rating,
                                    metaLine = "/${h.slug} · 阅读进度 $pct%",
                                    trailing = {
                                        IconButton(
                                            onClick = { viewModel.deleteHistoryItem(h.site, h.slug) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "删除记录",
                                                tint = palette.inkMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    onClick = { onOpenArticle(h.site, h.slug) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = palette.bgSurface,
            shape = RoundedCornerShape(6.dp),
            title = {
                Text(
                    text = "导入收藏（支持叶lf全版本）",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.inkPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "自动识别并合并导入，不会覆盖现有收藏：",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "• 叶落纷飞（ylf 3.x / 4.x：SCP.db / SCP_name.db）及 info.free.scp 备份数据库（.db / .sqlite / .zip）\n• SCiPNET / SCP-Flutter / 通用 JSON 收藏备份（.json）\n• XML 配置备份或 SCP 编号/网址纯文本清单（.txt / .csv）",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                    Button(
                        onClick = { importFileLauncher.launch(arrayOf("*/*")) },
                        enabled = !importing,
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.crimson),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (importing) "正在解析文件..." else "选择备份文件 (.db / .zip / .json / .txt)")
                    }

                    HorizontalDivider(color = palette.border)

                    Text(
                        text = "或直接粘贴编号、链接或 JSON 文本：",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                    OutlinedTextField(
                        value = pasteInput,
                        onValueChange = { pasteInput = it },
                        placeholder = {
                            Text(
                                "例如：\nSCP-173\nSCP-CN-1000\nhttps://scp-wiki-cn.wikidot.com/scp-096",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkMuted
                            )
                        },
                        minLines = 3,
                        maxLines = 5,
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
            },
            confirmButton = {
                OutlinedButton(
                    onClick = {
                        val txt = pasteInput.trim()
                        if (txt.isNotEmpty()) {
                            showImportDialog = false
                            pasteInput = ""
                            viewModel.importFavoritesFromText(txt)
                        }
                    },
                    enabled = pasteInput.isNotBlank() && !importing,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, palette.crimson)
                ) {
                    Text("从文本导入", color = palette.crimson)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("取消", color = palette.inkSecondary)
                }
            }
        )
    }
}
