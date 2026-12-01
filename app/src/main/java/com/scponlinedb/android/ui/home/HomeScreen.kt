package com.scponlinedb.android.ui.home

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.scponlinedb.android.data.model.SiteRegistry
import com.scponlinedb.android.ui.components.DossierItemRow
import com.scponlinedb.android.ui.components.DossierMessageBox
import com.scponlinedb.android.ui.components.ScpEmblem
import com.scponlinedb.android.ui.components.SectionRuleHeader
import com.scponlinedb.android.ui.theme.LocalScpPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    pendingTagFilter: Pair<String, String>?,
    onConsumePendingTag: () -> Unit,
    onOpenArticle: (site: String, slug: String) -> Unit,
    onOpenWikidotLogin: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val authState by viewModel.authState.collectAsState()
    val palette = LocalScpPalette.current
    val activeSite = SiteRegistry.get(settings.activeSite)
    var showSitePicker by remember { mutableStateOf(false) }

    LaunchedEffect(pendingTagFilter) {
        if (pendingTagFilter != null) {
            viewModel.searchByTag(pendingTagFilter.first, pendingTagFilter.second)
            onConsumePendingTag()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bgApp)
            .statusBarsPadding()
    ) {
        // Canonical SCiPNET // RAISA Header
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ScpEmblem(size = 32.dp)
                    Column {
                        Text(
                            text = "SCiPNET // RAISA",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "FOUNDATION ARCHIVE TERMINAL · 基金会档案终端",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.crimson
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.bgApp)
                        .border(1.dp, palette.border, RoundedCornerShape(4.dp))
                        .clickable(onClick = onOpenWikidotLogin)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (authState.loggedIn) palette.statusGreen else palette.inkMuted)
                    )
                    Text(
                        text = if (authState.loggedIn) authState.username.orEmpty() else "登录",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkPrimary
                    )
                }
            }
            HorizontalDivider(color = palette.border)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Query & Reading-Site Control Panel
            item {
                Surface(
                    color = palette.bgSurface,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "当前站点 · ${activeSite.displayName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.inkPrimary,
                                modifier = Modifier.weight(1f)
                            )

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(palette.crimsonSoft)
                                    .border(1.dp, palette.crimson, RoundedCornerShape(4.dp))
                                    .clickable { showSitePicker = true }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.Language,
                                    contentDescription = "切换语言站点",
                                    tint = palette.crimson,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "全部站点 (13)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.crimson
                                )
                            }
                        }

                        // Quick site chips (top 7 popular sites)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            listOf(
                                SiteRegistry.ZH_CN,
                                SiteRegistry.EN,
                                SiteRegistry.JP,
                                SiteRegistry.RU,
                                SiteRegistry.DE,
                                SiteRegistry.FR,
                                SiteRegistry.KO,
                                SiteRegistry.ZH_TR,
                                SiteRegistry.INT
                            ).forEach { site ->
                                val selected = site.id == activeSite.id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (selected) palette.crimson else palette.bgApp)
                                        .border(1.dp, if (selected) palette.crimson else palette.border, RoundedCornerShape(3.dp))
                                        .clickable { viewModel.switchBranch(site.id) }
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = state.queryInput,
                                onValueChange = { viewModel.onQueryChange(it) },
                                placeholder = {
                                    Text(
                                        text = "173 / CN-001 / 040-JP / 1001-RU / 001-DE / 关键词",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkMuted
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = null,
                                        tint = palette.inkMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = {
                                    if (state.queryInput.isNotEmpty() || state.searchResults != null) {
                                        IconButton(onClick = { viewModel.clearSearch() }) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = "清除",
                                                tint = palette.inkMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { viewModel.submitQuery(onOpenArticle) }),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = palette.crimson,
                                    unfocusedBorderColor = palette.border,
                                    focusedContainerColor = palette.bgInput,
                                    unfocusedContainerColor = palette.bgInput,
                                    focusedTextColor = palette.inkPrimary,
                                    unfocusedTextColor = palette.inkPrimary
                                ),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.weight(1f)
                            )

                            Button(
                                onClick = { viewModel.submitQuery(onOpenArticle) },
                                shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.crimson),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                            ) {
                                Text("调阅", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        // Quick random actions
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QuickRandomButton(
                                label = if (state.rollingRandom) "抽取中..." else "随机 SCP",
                                onClick = { viewModel.rollRandom("scp", onOpenArticle) }
                            )
                            if (activeSite.id == SiteRegistry.ZH_CN.id) {
                                QuickRandomButton(
                                    label = "随机中分原创",
                                    onClick = { viewModel.rollRandom("cn-original", onOpenArticle) }
                                )
                                QuickRandomButton(
                                    label = "随机日分中译",
                                    onClick = { viewModel.rollRandom("jp", onOpenArticle) }
                                )
                                QuickRandomButton(
                                    label = "随机俄分中译",
                                    onClick = { viewModel.rollRandom("ru", onOpenArticle) }
                                )
                                QuickRandomButton(
                                    label = "随机德分中译",
                                    onClick = { viewModel.rollRandom("de", onOpenArticle) }
                                )
                            }
                            if (activeSite.tagMap.containsKey("tale")) {
                                QuickRandomButton(
                                    label = "随机外围故事",
                                    onClick = { viewModel.rollRandom("tale", onOpenArticle) }
                                )
                            }
                        }

                        // Quick tags
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            activeSite.quickTags.forEach { qt ->
                                val selected = state.activeTag == qt.tag
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(if (selected) palette.crimsonSoft else palette.bgApp)
                                        .border(
                                            1.dp,
                                            if (selected) palette.crimson else palette.border,
                                            RoundedCornerShape(3.dp)
                                        )
                                        .clickable { viewModel.searchByTag(activeSite.id, qt.tag) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "#${qt.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) palette.crimson else palette.inkSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Search / Tag Results Section
            if (state.searching || state.searchResults != null || state.searchError != null) {
                item {
                    SectionRuleHeader(
                        title = if (state.activeTag != null) "标签检索：#${state.activeTag}" else "检索结果",
                        trailing = {
                            Text(
                                text = "返回榜单",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.crimson,
                                modifier = Modifier.clickable { viewModel.clearSearch() }
                            )
                        }
                    )
                }

                when {
                    state.searching -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = palette.crimson, strokeWidth = 2.dp)
                            }
                        }
                    }

                    state.searchError != null -> {
                        item {
                            DossierMessageBox(
                                title = "检索接口异常",
                                message = state.searchError ?: "无法连接检索服务",
                                primaryLabel = "重试",
                                onPrimaryClick = { viewModel.submitQuery(onOpenArticle) }
                            )
                        }
                    }

                    state.searchResults.isNullOrEmpty() -> {
                        item {
                            DossierMessageBox(
                                title = "未检索到匹配档案",
                                message = "可尝试更换关键词，或直接输入完整分部编号（如 173、CN-001、040-JP、1001-RU、001-DE）。"
                            )
                        }
                    }

                    else -> {
                        items(state.searchResults.orEmpty(), key = { "${it.site}:${it.slug}" }) { item ->
                            DossierItemRow(
                                site = item.site,
                                slug = item.slug,
                                title = item.title,
                                subtitle = item.subtitle,
                                rating = item.rating,
                                tags = item.tags,
                                onClick = { onOpenArticle(item.site, item.slug) }
                            )
                        }
                    }
                }
            } else {
                // Discover Feed Section
                item {
                    SectionRuleHeader(
                        title = "${activeSite.displayName} · 档案榜单",
                        trailing = {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SortChip(
                                    label = "高分排行",
                                    selected = state.discoverSort == "RATING",
                                    onClick = { viewModel.setDiscoverSort("RATING") }
                                )
                                SortChip(
                                    label = "最新发布",
                                    selected = state.discoverSort == "CREATED_AT",
                                    onClick = { viewModel.setDiscoverSort("CREATED_AT") }
                                )
                            }
                        }
                    )
                }

                when {
                    state.discoverLoading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = palette.crimson, strokeWidth = 2.dp)
                            }
                        }
                    }

                    state.discoverError != null -> {
                        item {
                            DossierMessageBox(
                                title = "发现榜单暂不可达",
                                message = state.discoverError ?: "请检查网络状态或前往终端页检测节点连通性。",
                                primaryLabel = "重新拉取",
                                onPrimaryClick = { viewModel.loadDiscover() }
                            )
                        }
                    }

                    else -> {
                        items(state.discoverItems, key = { "${it.site}:${it.slug}" }) { item ->
                            DossierItemRow(
                                site = item.site,
                                slug = item.slug,
                                title = item.title,
                                subtitle = item.subtitle,
                                rating = item.rating,
                                tags = item.tags,
                                onClick = { onOpenArticle(item.site, item.slug) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSitePicker) {
        ModalBottomSheet(
            onDismissRequest = { showSitePicker = false },
            containerColor = palette.bgSurface,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "选择阅读维基站点（全球分部节点）",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary
                )
                Text(
                    text = "阅读站点决定你阅读的语言版本；在「中文维基站」下可同时查阅主站中译、中分原创及日/俄/德/法/韩等全部国际分部中译。",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
                HorizontalDivider(color = palette.border)
                LazyColumn(
                    modifier = Modifier.height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(SiteRegistry.list(), key = { it.id }) { site ->
                        val selected = site.id == activeSite.id
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.switchBranch(site.id)
                                    showSitePicker = false
                                },
                            color = if (selected) palette.crimsonSoft else palette.bgApp,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, if (selected) palette.crimson else palette.border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${site.displayName} (${site.shortBadge})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) palette.crimson else palette.inkPrimary
                                    )
                                    Text(
                                        text = site.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.inkMuted
                                    )
                                }
                                if (selected) {
                                    Text(
                                        text = "ACTIVE",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.crimson
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickRandomButton(label: String, onClick: () -> Unit) {
    val palette = LocalScpPalette.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(palette.bgElevated)
            .border(1.dp, palette.border, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(Icons.Default.Casino, contentDescription = null, tint = palette.crimson, modifier = Modifier.size(14.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = palette.inkPrimary)
    }
}

@Composable
private fun SortChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalScpPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(if (selected) palette.crimson else palette.bgSurface)
            .border(1.dp, if (selected) palette.crimson else palette.border, RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Color.White else palette.inkSecondary
        )
    }
}
