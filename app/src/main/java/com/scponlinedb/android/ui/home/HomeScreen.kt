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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.scponlinedb.android.data.model.BranchRegistry
import com.scponlinedb.android.ui.components.DossierItemRow
import com.scponlinedb.android.ui.components.DossierMessageBox
import com.scponlinedb.android.ui.components.ScpEmblem
import com.scponlinedb.android.ui.components.SectionRuleHeader
import com.scponlinedb.android.ui.theme.LocalScpPalette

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
    val branch = BranchRegistry.get(settings.activeSite)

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
        // Authoritative Foundation Database Top Bar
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
                    ScpEmblem(size = 30.dp)
                    Column {
                        Text(
                            text = "SCP Online Database",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "SECURE · CONTAIN · PROTECT",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.crimson
                        )
                    }
                }

                // Account status indicator pill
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
                        text = if (authState.loggedIn) authState.username.orEmpty() else "登录 Wikidot",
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
            // Terminal Query & Branch Control Panel
            item {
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "档案检索与编号直达",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.inkPrimary
                            )
                            // Branch switcher CN / EN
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
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = b.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) Color.White else palette.inkSecondary
                                        )
                                    }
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
                                        text = "输入 173、CN-001、网址 或 关键词...",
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
                            if (branch.hasOriginalSeries) {
                                QuickRandomButton(
                                    label = "随机中分原创",
                                    onClick = { viewModel.rollRandom("cn-original", onOpenArticle) }
                                )
                            }
                            QuickRandomButton(
                                label = "随机外围故事",
                                onClick = { viewModel.rollRandom("tale", onOpenArticle) }
                            )
                            QuickRandomButton(
                                label = "随机搞笑 -J",
                                onClick = { viewModel.rollRandom("joke", onOpenArticle) }
                            )
                        }

                        // Quick tags
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            branch.quickTags.forEach { qt ->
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
                                        .clickable { viewModel.searchByTag(branch.id, qt.tag) }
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
                                message = "可尝试更换关键词，或直接输入完整 SCP 编号（如 173、CN-001）。"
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
                        title = "${branch.displayName} · 档案索引",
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
