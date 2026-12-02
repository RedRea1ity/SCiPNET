package com.scponlinedb.android.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.scponlinedb.android.AppContainer
import com.scponlinedb.android.ui.auth.WikidotLoginScreen
import com.scponlinedb.android.ui.catalog.CatalogScreen
import com.scponlinedb.android.ui.catalog.CatalogViewModel
import com.scponlinedb.android.ui.components.BootSplashOverlay
import com.scponlinedb.android.ui.home.HomeScreen
import com.scponlinedb.android.ui.home.HomeViewModel
import com.scponlinedb.android.ui.reader.ReaderScreen
import com.scponlinedb.android.ui.reader.ReaderViewModel
import com.scponlinedb.android.ui.terminal.TerminalScreen
import com.scponlinedb.android.ui.terminal.TerminalViewModel
import com.scponlinedb.android.ui.theme.LocalScpPalette
import com.scponlinedb.android.ui.vault.VaultScreen
import com.scponlinedb.android.ui.vault.VaultViewModel

private sealed class MainTab(val route: String, val label: String, val icon: ImageVector) {
    data object Home : MainTab("home", "检索", Icons.Default.Search)
    data object Catalog : MainTab("catalog", "目录", Icons.Default.FormatListNumbered)
    data object Vault : MainTab("vault", "资料库", Icons.Default.FolderSpecial)
    data object Terminal : MainTab("terminal", "终端", Icons.Default.Terminal)

    companion object {
        val all = listOf(Home, Catalog, Vault, Terminal)
    }
}

private object Routes {
    const val READER = "reader?site={site}&slug={slug}"
    const val WIKIDOT_LOGIN = "wikidot_login"

    fun reader(site: String, slug: String): String =
        "reader?site=${Uri.encode(site)}&slug=${Uri.encode(slug)}"
}

@Composable
fun AppNavigation(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = MainTab.all.any { it.route == currentRoute }
    val palette = LocalScpPalette.current

    var showBootSplash by rememberSaveable { mutableStateOf(true) }
    var pendingTagFilter by remember { mutableStateOf<Pair<String, String>?>(null) }

    val homeViewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.Factory(
            repository = container.repository,
            settingsRepository = container.settingsRepository,
            authManager = container.authManager
        )
    )
    val catalogViewModel: CatalogViewModel = viewModel(
        factory = CatalogViewModel.Factory(
            repository = container.repository,
            cacheManager = container.cacheManager,
            settingsRepository = container.settingsRepository
        )
    )
    val vaultViewModel: VaultViewModel = viewModel(
        factory = VaultViewModel.Factory(
            repository = container.repository,
            cacheManager = container.cacheManager
        )
    )
    val terminalViewModel: TerminalViewModel = viewModel(
        factory = TerminalViewModel.Factory(
            repository = container.repository,
            cacheManager = container.cacheManager,
            settingsRepository = container.settingsRepository,
            authManager = container.authManager,
            gitHubUpdater = container.gitHubUpdater
        )
    )

    val openArticle: (String, String) -> Unit = { site, slug ->
        navController.navigate(Routes.reader(site, slug))
    }

    val openWikidotLogin: () -> Unit = {
        navController.navigate(Routes.WIKIDOT_LOGIN)
    }

    Scaffold(
        containerColor = palette.bgApp,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.bgSurface)
                        .navigationBarsPadding()
                ) {
                    HorizontalDivider(color = palette.border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MainTab.all.forEach { tab ->
                            val selected = currentRoute == tab.route
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clickable {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.55f)
                                        .height(2.dp)
                                        .background(if (selected) palette.crimson else palette.bgSurface)
                                )
                                Column(
                                    modifier = Modifier.padding(top = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (selected) palette.crimson else palette.inkMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) palette.crimson else palette.inkMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            NavHost(
                navController = navController,
                startDestination = MainTab.Home.route,
                enterTransition = { EnterTransition.None },
                exitTransition = { ExitTransition.None },
                popEnterTransition = { EnterTransition.None },
                popExitTransition = { ExitTransition.None }
            ) {
                composable(MainTab.Home.route) {
                    HomeScreen(
                        viewModel = homeViewModel,
                        pendingTagFilter = pendingTagFilter,
                        onConsumePendingTag = { pendingTagFilter = null },
                        onOpenArticle = openArticle,
                        onOpenWikidotLogin = openWikidotLogin
                    )
                }

                composable(MainTab.Catalog.route) {
                    CatalogScreen(
                        viewModel = catalogViewModel,
                        onOpenArticle = openArticle
                    )
                }

                composable(MainTab.Vault.route) {
                    VaultScreen(
                        viewModel = vaultViewModel,
                        onOpenArticle = openArticle
                    )
                }

                composable(MainTab.Terminal.route) {
                    TerminalScreen(
                        viewModel = terminalViewModel,
                        onOpenWikidotLogin = openWikidotLogin,
                        onOpenArticle = openArticle
                    )
                }

                composable(
                    route = Routes.READER,
                    arguments = listOf(
                        navArgument("site") { type = NavType.StringType; defaultValue = "zh-cn" },
                        navArgument("slug") { type = NavType.StringType; defaultValue = "scp-173" }
                    )
                ) { entry ->
                    val site = entry.arguments?.getString("site") ?: "zh-cn"
                    val slug = entry.arguments?.getString("slug") ?: "scp-173"
                    val readerViewModel: ReaderViewModel = viewModel(
                        key = "reader:$site:$slug",
                        factory = ReaderViewModel.Factory(
                            initialSite = site,
                            initialSlug = slug,
                            repository = container.repository,
                            settingsRepository = container.settingsRepository
                        )
                    )
                    ReaderScreen(
                        viewModel = readerViewModel,
                        assetLoader = container.cacheManager.assetLoader,
                        apiClient = container.apiClient,
                        onNavigateBack = { navController.popBackStack() },
                        onNavigateToArticle = openArticle,
                        onOpenTerminalSettings = {
                            navController.navigate(MainTab.Terminal.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onOpenTagSearch = { tagSite, tag ->
                            pendingTagFilter = tagSite to tag
                            navController.navigate(MainTab.Home.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    inclusive = false
                                }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable(Routes.WIKIDOT_LOGIN) {
                    WikidotLoginScreen(
                        authManager = container.authManager,
                        onLoginFinished = { navController.popBackStack() },
                        onBack = { navController.popBackStack() },
                        onOpenTerminalSettings = {
                            navController.navigate(MainTab.Terminal.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        }
    }

    AnimatedVisibility(
        visible = showBootSplash,
        enter = EnterTransition.None,
        exit = fadeOut(
            animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)
        ) + scaleOut(
            targetScale = 1.03f,
            animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)
        )
    ) {
        BootSplashOverlay(onFinished = { showBootSplash = false })
    }
}
