package com.scponlinedb.android.ui.vault

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
    val palette = LocalScpPalette.current

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "离线档案 (${cacheStats.count})",
        "收藏夹 (${favorites.size})",
        "阅读记录 (${history.size})"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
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
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "本地档案库",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "SQLite 离线索引 · 已占用 ${formatByteSize(cacheStats.totalBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                }
                if (selectedTab == 2 && history.isNotEmpty()) {
                    TextButton(onClick = { viewModel.clearHistory() }) {
                        Text("清空历史", color = palette.crimson, style = MaterialTheme.typography.labelMedium)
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
                            message = "在阅读任意文档时点击“收藏”，即可将其固定在此处方便随时调阅。"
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
