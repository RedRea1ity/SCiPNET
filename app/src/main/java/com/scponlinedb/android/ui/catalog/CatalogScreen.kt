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
import com.scponlinedb.android.data.model.SiteRegistry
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
    val activeSite = SiteRegistry.get(settings.activeSite)
    var showBatchPanel by remember { mutableStateOf(false) }

    val availableOrigins = remember(activeSite.id) {
        activeSite.series.map { it.originBranch }.distinct()
    }
    val seriesInSelectedOrigin = remember(activeSite.id, state.selectedOrigin) {
        activeSite.series.filter { it.originBranch == state.selectedOrigin }
    }
    val rangeBuckets = remember(state.entries) {
        CatalogRangeHelper.buildBuckets(state.entries)
    }

    val filteredEntries = remember(state.entries, state.selectedRangeStart, state.filterQuery) {
        val q = state.filterQuery.trim().lowercase()
        state.entries.filter { entry ->
            CatalogRangeHelper.matchesBucket(entry, state.selectedRangeStart) &&
                (q.isEmpty() ||
                    entry.code.lowercase().contains(q) ||
                    entry.subtitle.lowercase().contains(q) ||
                    entry.slug.lowercase().contains(q))
        }
    }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "全球分部与系列目录",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.inkPrimary
                    )
                    Text(
                        text = "阅读站: ${activeSite.displayName} · 分部: ${state.selectedOrigin.shortLabel} · ${filteredEntries.size} 条",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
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

            // Row 1: Reading Wiki Site Selector (all 13 sites)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "站点",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.inkMuted
                )
                SiteRegistry.list().forEach { site ->
                    val selected = site.id == activeSite.id
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (selected) palette.crimson else palette.bgApp)
                            .border(1.dp, if (selected) palette.crimson else palette.border, RoundedCornerShape(3.dp))
                            .clickable { viewModel.switchSite(site.id) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = site.shortBadge,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else palette.inkSecondary
                        )
                    }
                }
            }

            // Row 2: Origin Branch Filter (separating EN translation vs CN original vs JP/RU/DE/FR/KO...)
            if (availableOrigins.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "分部",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                    availableOrigins.forEach { origin ->
                        val selected = origin == state.selectedOrigin
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (selected) palette.crimsonSoft else palette.bgApp)
                                .border(1.dp, if (selected) palette.crimson else palette.border, RoundedCornerShape(3.dp))
                                .clickable { viewModel.selectOriginBranch(origin) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = origin.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) palette.crimson else palette.inkSecondary
                            )
                        }
                    }
                }
            }

            // Row 3: Series Picker inside selected origin branch
            if (seriesInSelectedOrigin.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "系列",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                    seriesInSelectedOrigin.forEach { series ->
                        val selected = series == state.selectedSeries
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (selected) palette.bgElevated else palette.bgApp)
                                .border(1.dp, if (selected) palette.borderStrong else palette.border, RoundedCornerShape(3.dp))
                                .clickable { viewModel.selectSeries(series) }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = series.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) palette.inkPrimary else palette.inkSecondary
                            )
                        }
                    }
                }
            }

            // Row 4: Main-site style 100-entry sub-ranges (001-099, 100-199, 200-299, ...)
            if (rangeBuckets.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "分段",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkMuted
                    )
                    val allSelected = state.selectedRangeStart == null
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (allSelected) palette.crimson else palette.bgApp)
                            .border(1.dp, if (allSelected) palette.crimson else palette.border, RoundedCornerShape(3.dp))
                            .clickable { viewModel.selectRangeBucket(null) }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "全部",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (allSelected) Color.White else palette.inkSecondary
                        )
                    }
                    rangeBuckets.forEach { bucket ->
                        val selected = state.selectedRangeStart == bucket.start
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (selected) palette.crimsonSoft else palette.bgApp)
                                .border(1.dp, if (selected) palette.crimson else palette.border, RoundedCornerShape(3.dp))
                                .clickable { viewModel.selectRangeBucket(bucket.start) }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = bucket.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) palette.crimson else palette.inkSecondary
                            )
                        }
                    }
                }
            }

            // Local filter input
            OutlinedTextField(
                value = state.filterQuery,
                onValueChange = { viewModel.onFilterChange(it) },
                placeholder = { Text("在当前列表过滤编号或标题...", style = MaterialTheme.typography.bodySmall) },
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
                    .padding(horizontal = 12.dp, vertical = 6.dp)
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
                        message = state.error ?: "请检查网络或镜像源设置；部分独立镜像站（如俄分原站）可能受 Cloudflare 保护，可切回「中文站」查阅对应分部中译，或直接用原版网页模式打开。",
                        primaryLabel = "重新加载",
                        onPrimaryClick = { viewModel.refreshSeries() },
                        secondaryLabel = if (activeSite.id != SiteRegistry.ZH_CN.id) "切回中文站" else null,
                        onSecondaryClick = { viewModel.switchSite(SiteRegistry.ZH_CN.id) }
                    )
                }
            }

            filteredEntries.isEmpty() -> {
                Box(modifier = Modifier.padding(14.dp)) {
                    DossierMessageBox(
                        title = "暂无可展示条目",
                        message = "当前筛选条件下未找到匹配档案。"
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
