package com.scponlinedb.android.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.scponlinedb.android.data.model.SiteRegistry
import com.scponlinedb.android.data.model.WikidotAuthState
import com.scponlinedb.android.ui.components.DossierItemRow
import com.scponlinedb.android.ui.components.DossierMessageBox
import com.scponlinedb.android.ui.components.ScpEmblem
import com.scponlinedb.android.ui.components.SectionRuleHeader
import com.scponlinedb.android.ui.theme.LocalScpPalette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    var showTagCenter by remember { mutableStateOf(false) }
    var showAccountDialog by remember { mutableStateOf(false) }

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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ScpEmblem(size = 32.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SCiPNET // RAISA",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "ARCHIVE · 基金会档案终端",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.crimson,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                WikidotHeaderStatusButton(
                    authState = authState,
                    onClick = {
                        if (authState.loggedIn) {
                            showAccountDialog = true
                        } else {
                            onOpenWikidotLogin()
                        }
                    }
                )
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
                                        text = "编号(173/CN-001)、关键词或 #标签",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.inkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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

                        // Tag Center direct links right below search bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(palette.crimsonSoft)
                                    .border(1.dp, palette.crimson, RoundedCornerShape(4.dp))
                                    .clickable {
                                        showTagCenter = true
                                        viewModel.loadSiteTags()
                                    }
                                    .padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.LocalOffer,
                                    contentDescription = null,
                                    tint = palette.crimson,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "标签中心 / 组合筛选",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.crimson
                                )
                            }

                            TagCenterUrlChip(
                                label = "官方标签指导",
                                onClick = { onOpenArticle(activeSite.id, "tag-guide") }
                            )
                            TagCenterUrlChip(
                                label = "官方标签搜索",
                                onClick = { onOpenArticle(activeSite.id, "tag-search") }
                            )
                            TagCenterUrlChip(
                                label = "全站标签云",
                                onClick = { onOpenArticle(activeSite.id, "system:page-tags-list") }
                            )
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

                        // Expanded quick tags
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            activeSite.quickTags.forEach { qt ->
                                val selected = state.activeTags.any { it.equals(qt.tag, ignoreCase = true) }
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
                        title = if (state.activeTags.isNotEmpty()) {
                            "标签检索：${state.activeTags.joinToString(" + ") { "#$it" }}"
                        } else {
                            "检索结果"
                        },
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

                if (state.activeTags.isNotEmpty()) {
                    item {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            state.activeTags.forEach { tag ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(palette.crimsonSoft)
                                        .border(1.dp, palette.crimson, RoundedCornerShape(3.dp))
                                        .clickable { viewModel.removeActiveTag(tag) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "#$tag",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.crimson
                                    )
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "移除标签",
                                        tint = palette.crimson,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(palette.bgSurface)
                                    .border(1.dp, palette.border, RoundedCornerShape(3.dp))
                                    .clickable {
                                        showTagCenter = true
                                        viewModel.loadSiteTags()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "+ 叠加/更换标签",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkSecondary
                                )
                            }
                        }
                    }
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

    if (showTagCenter) {
        ModalBottomSheet(
            onDismissRequest = { showTagCenter = false },
            containerColor = palette.bgSurface,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
        ) {
            var filterInput by remember { mutableStateOf("") }
            var selectedTags by remember(state.activeTags) { mutableStateOf(state.activeTags) }

            val filteredTags = remember(state.siteTags, activeSite.quickTags, filterInput) {
                val baseList = if (state.siteTags.isNotEmpty()) {
                    state.siteTags.map { it.tag }
                } else {
                    activeSite.quickTags.map { it.tag }
                }
                val q = filterInput.trim().trimStart('#').lowercase()
                val matches = if (q.isEmpty()) baseList else baseList.filter { it.contains(q) }
                matches.take(160)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${activeSite.shortBadge} · 标签中心 (Tag Center)",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = if (state.siteTags.isNotEmpty()) {
                                "已同步全站 ${state.siteTags.size} 个标签 · 支持多标签精准组合"
                            } else {
                                "支持模糊过滤全站标签、多标签组合检索或直达官方标签页"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.inkMuted
                        )
                    }
                    IconButton(onClick = { viewModel.loadSiteTags(forceRefresh = true) }) {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = "刷新标签库",
                            tint = palette.inkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Official Wiki Tag Center pages
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TagCenterUrlChip(
                        label = "打开 /tag-guide (标签指导)",
                        onClick = {
                            showTagCenter = false
                            onOpenArticle(activeSite.id, "tag-guide")
                        }
                    )
                    TagCenterUrlChip(
                        label = "打开 /tag-search (官方搜索)",
                        onClick = {
                            showTagCenter = false
                            onOpenArticle(activeSite.id, "tag-search")
                        }
                    )
                    TagCenterUrlChip(
                        label = "打开 /system:page-tags-list",
                        onClick = {
                            showTagCenter = false
                            onOpenArticle(activeSite.id, "system:page-tags-list")
                        }
                    )
                }

                OutlinedTextField(
                    value = filterInput,
                    onValueChange = { filterInput = it },
                    placeholder = {
                        Text(
                            text = "搜索任意标签（如：逆模因、奇术、120站、深红之王）",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = palette.inkMuted,
                            modifier = Modifier.size(17.dp)
                        )
                    },
                    trailingIcon = {
                        if (filterInput.isNotEmpty()) {
                            IconButton(onClick = { filterInput = "" }) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "清空",
                                    tint = palette.inkMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    },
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
                    modifier = Modifier.fillMaxWidth()
                )

                // Selected tags bar
                if (selectedTags.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            selectedTags.forEach { tag ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(palette.crimson)
                                        .clickable { selectedTags = selectedTags - tag }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "#$tag ×",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = {
                                showTagCenter = false
                                viewModel.searchByTags(activeSite.id, selectedTags)
                            },
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.crimson),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("检索 (${selectedTags.size})", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                } else {
                    val customCandidate = filterInput.trim().trimStart('#').lowercase()
                    if (customCandidate.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                showTagCenter = false
                                viewModel.searchByTag(activeSite.id, customCandidate)
                            },
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, palette.crimson),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "直接检索标签 #$customCandidate",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.crimson
                            )
                        }
                    }
                }

                HorizontalDivider(color = palette.border)

                when {
                    state.siteTagsLoading && state.siteTags.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(color = palette.crimson, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                                Text(
                                    text = "正在同步 ${activeSite.displayName} 全站标签云...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.inkMuted
                                )
                            }
                        }
                    }

                    state.siteTagsError != null && state.siteTags.isEmpty() -> {
                        DossierMessageBox(
                            title = "全站标签拉取失败",
                            message = state.siteTagsError ?: "无法连接 /system:page-tags，仍可使用下方预设或手动输入 #标签 检索。",
                            primaryLabel = "重试同步",
                            onPrimaryClick = { viewModel.loadSiteTags(forceRefresh = true) }
                        )
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(270.dp)
                        ) {
                            item {
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    filteredTags.forEach { tag ->
                                        val isPicked = selectedTags.contains(tag)
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(if (isPicked) palette.crimsonSoft else palette.bgApp)
                                                .border(
                                                    1.dp,
                                                    if (isPicked) palette.crimson else palette.border,
                                                    RoundedCornerShape(3.dp)
                                                )
                                                .clickable {
                                                    selectedTags = if (isPicked) {
                                                        selectedTags - tag
                                                    } else if (selectedTags.size < 6) {
                                                        selectedTags + tag
                                                    } else {
                                                        selectedTags
                                                    }
                                                }
                                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                        ) {
                                            Text(
                                                text = "#$tag",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isPicked) palette.crimson else palette.inkPrimary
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
    }

    if (showAccountDialog) {
        WikidotAccountDialog(
            authState = authState,
            onDismiss = { showAccountDialog = false },
            onRefresh = { viewModel.refreshAuthStatus() },
            onSwitchAccount = {
                showAccountDialog = false
                onOpenWikidotLogin()
            },
            onLogout = {
                showAccountDialog = false
                viewModel.logoutWikidot()
            }
        )
    }
}

@Composable
private fun WikidotHeaderStatusButton(
    authState: WikidotAuthState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalScpPalette.current
    val displayName = authState.username?.trim().orEmpty().ifBlank { "已登录" }
    val label = when {
        authState.loggedIn -> displayName
        authState.checking -> "校验中"
        else -> "登录 Wikidot"
    }
    val containerColor = if (authState.loggedIn) palette.statusGreenSoft else palette.bgApp
    val borderColor = if (authState.loggedIn) palette.statusGreen.copy(alpha = 0.45f) else palette.borderStrong
    val dotColor = when {
        authState.loggedIn -> palette.statusGreen
        authState.checking -> palette.clearanceAmber
        else -> palette.inkMuted
    }
    val textColor = if (authState.loggedIn) palette.statusGreen else palette.inkPrimary

    Row(
        modifier = modifier
            .widthIn(max = 136.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
            fontWeight = if (authState.loggedIn) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WikidotAccountDialog(
    authState: WikidotAuthState,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onSwitchAccount: () -> Unit,
    onLogout: () -> Unit
) {
    val palette = LocalScpPalette.current
    val displayName = authState.username?.trim().orEmpty().ifBlank { "已登录账号" }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.bgSurface,
        shape = RoundedCornerShape(6.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (authState.loggedIn) palette.statusGreen else palette.inkMuted)
                )
                Text(
                    text = if (authState.loggedIn) "Wikidot 账号在线" else "Wikidot 会话已离线",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.inkPrimary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!authState.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = authState.avatarUrl,
                            contentDescription = "Wikidot Avatar",
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .border(1.dp, palette.borderStrong, CircleShape)
                        )
                    } else {
                        Icon(
                            Icons.Default.AccountCircle,
                            contentDescription = null,
                            tint = if (authState.loggedIn) palette.statusGreen else palette.inkMuted,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (authState.loggedIn) displayName else "未登录",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = if (authState.loggedIn) {
                                "全球 Wikidot 分部共享会话 · 支持原版模式评分与讨论"
                            } else {
                                "当前 Cookie 会话已失效，请重新登录 Wikidot"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onRefresh,
                        enabled = !authState.checking,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, palette.borderStrong),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (authState.checking) "校验中..." else "刷新状态",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.inkPrimary
                        )
                    }
                    OutlinedButton(
                        onClick = onSwitchAccount,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, palette.crimson),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (authState.loggedIn) "切换 / 重登" else "重新登录",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.crimson
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = palette.inkPrimary)
            }
        },
        dismissButton = {
            if (authState.loggedIn) {
                TextButton(onClick = onLogout) {
                    Text("退出登录", color = palette.statusRed)
                }
            }
        }
    )
}

@Composable
private fun TagCenterUrlChip(label: String, onClick: () -> Unit) {
    val palette = LocalScpPalette.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(palette.bgApp)
            .border(1.dp, palette.border, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.inkPrimary
        )
        Icon(
            Icons.Default.OpenInNew,
            contentDescription = null,
            tint = palette.inkMuted,
            modifier = Modifier.size(11.dp)
        )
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
