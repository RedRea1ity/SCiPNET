package com.scponlinedb.android.ui.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scponlinedb.android.data.model.BranchRegistry
import com.scponlinedb.android.ui.components.DossierItemRow
import com.scponlinedb.android.ui.components.DossierMessageBox
import com.scponlinedb.android.ui.theme.LocalScpPalette

@Composable
fun CatalogScreen(
    viewModel: CatalogViewModel,
    onOpenArticle: (site: String, slug: String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val batchState by viewModel.batchState.collectAsState()
    val palette = LocalScpPalette.current
    val branch = BranchRegistry.get(settings.activeSite)
    var showBatchPanel by remember { mutableStateOf(false) }

    val filteredEntries = remember(state.entries, state.filterQuery) {
        val q = state.filterQuery.trim().lowercase()
        if (q.isEmpty()) state.entries
        else state.entries.filter {
            it.code.lowercase().contains(q) ||
                it.subtitle.lowercase().contains(q) ||
                it.slug.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgApp)
            .statusBarsPadding()
    ) {
        // Header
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
                        text = "系列档案目录",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "${branch.displayName} · 共 ${filteredEntries.size} 条记录",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Quick branch switch
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(palette.bgApp)
                            .border(1.dp, palette.border, RoundedCornerShape(4.dp))
                            .padding(2.dp)
                    ) {
                        BranchRegistry.list().forEach { b ->
                            val active = b.id == branch.id
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (active) palette.crimson else Color.Transparent)
                                    .clickable { viewModel.switchBranch(b.id) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = b.code,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else palette.inkSecondary
                                )
                            }
                        }
                    }

                    IconButton(onClick = { showBatchPanel = !showBatchPanel }) {
                        Icon(
                            Icons.Default.CloudDownload,
                            contentDescription = "批量离线",
                            tint = if (showBatchPanel || batchState.running) palette.crimson else palette.inkSecondary
                        )
                    }

                    IconButton(onClick = { viewModel.refreshSeries() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "刷新目录", tint = palette.inkSecondary)
                    }
                }
            }

            // Series selector strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                branch.series.forEach { series ->
                    val selected = series.slug == state.selectedSeriesSlug
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (selected) palette.crimson else palette.bgApp)
                            .border(1.dp, if (selected) palette.crimson else palette.border, RoundedCornerShape(4.dp))
                            .clickable { viewModel.selectSeries(series.slug) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = series.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) Color.White else palette.inkSecondary
                        )
                    }
                }
            }

            // Local filter input
            OutlinedTextField(
                value = state.filterQuery,
                onValueChange = { viewModel.onFilterChange(it) },
                placeholder = { Text("在当前系列目录中过滤编号或标题...", style = MaterialTheme.typography.bodySmall) },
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

            // Batch offline download drawer
            if (showBatchPanel || batchState.running) {
                Surface(
                    color = palette.bgElevated,
                    border = BorderStroke(1.dp, palette.border),
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 10.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "按系列分批离线下载（含断点跳过）",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.crimson
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(20, 50, 100, 200).forEach { count ->
                                val active = state.batchCount == count
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (active) palette.crimson else palette.bgSurface)
                                        .border(1.dp, if (active) palette.crimson else palette.border, RoundedCornerShape(3.dp))
                                        .clickable { viewModel.setBatchCount(count) }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${count}篇",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) Color.White else palette.inkSecondary
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = state.batchSkipCached,
                                    onCheckedChange = { viewModel.setBatchSkipCached(it) }
                                )
                                Text("跳过已缓存", style = MaterialTheme.typography.bodySmall, color = palette.inkPrimary)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = state.batchDownloadImages,
                                    onCheckedChange = { viewModel.setBatchDownloadImages(it) }
                                )
                                Text("下载配图", style = MaterialTheme.typography.bodySmall, color = palette.inkPrimary)
                            }
                        }

                        if (batchState.running || batchState.total > 0) {
                            val progress = if (batchState.total > 0) batchState.done.toFloat() / batchState.total else 0f
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp),
                                color = palette.crimson,
                                trackColor = palette.border
                            )
                            Text(
                                text = "进度 ${batchState.done}/${batchState.total} · 新增 ${batchState.downloaded} · 跳过 ${batchState.skipped} · 失败 ${batchState.failed}" +
                                    if (batchState.currentTitle.isNotBlank()) " · 正在拉取 ${batchState.currentTitle}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.inkSecondary
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (batchState.running) {
                                OutlinedButton(
                                    onClick = { viewModel.cancelBatchDownload() },
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(1.dp, palette.crimson)
                                ) {
                                    Text("停止下载", color = palette.crimson)
                                }
                            } else {
                                Button(
                                    onClick = { viewModel.startBatchDownload() },
                                    enabled = state.entries.isNotEmpty(),
                                    shape = RoundedCornerShape(4.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.crimson)
                                ) {
                                    Text("开始批量离线")
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = palette.border)
        }

        // Catalog content
        when {
            state.loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = palette.crimson, strokeWidth = 2.dp)
                }
            }

            state.error != null -> {
                Box(modifier = Modifier.padding(14.dp)) {
                    DossierMessageBox(
                        title = "系列目录获取失败",
                        message = state.error ?: "请检查网络或镜像源设置",
                        primaryLabel = "重新加载",
                        onPrimaryClick = { viewModel.refreshSeries() }
                    )
                }
            }

            filteredEntries.isEmpty() -> {
                Box(modifier = Modifier.padding(14.dp)) {
                    DossierMessageBox(
                        title = "目录为空",
                        message = "当前筛选条件下没有匹配的条目。"
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredEntries, key = { "${it.site}:${it.slug}" }) { entry ->
                        DossierItemRow(
                            site = entry.site,
                            slug = entry.slug,
                            title = entry.code,
                            subtitle = entry.subtitle.ifBlank { if (entry.unwritten) "[未撰写槽位]" else "" },
                            metaLine = listOfNotNull(
                                "/${entry.slug}",
                                entry.section.takeIf { it.isNotBlank() }
                            ).joinToString(" · "),
                            dimmed = entry.unwritten,
                            onClick = { onOpenArticle(entry.site, entry.slug) }
                        )
                    }
                }
            }
        }
    }
}
