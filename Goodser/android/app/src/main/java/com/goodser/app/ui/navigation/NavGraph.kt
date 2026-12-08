package com.goodser.app.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.goodser.app.data.api.RetrofitClient
import com.goodser.app.data.api.SessionEvents
import com.goodser.app.ui.AppViewModel
import com.goodser.app.ui.SyncEventBus
import com.goodser.app.ui.auth.LoginScreen
import com.goodser.app.ui.auth.RegisterScreen
import com.goodser.app.ui.inbound.*
import com.goodser.app.ui.export.ExportScreen
import com.goodser.app.ui.inventory.InventoryListScreen
import com.goodser.app.ui.inventory.ProductDetailScreen
import com.goodser.app.ui.inventory.ProductEditScreen
import com.goodser.app.ui.outbound.*
import com.goodser.app.ui.returns.ReturnsScreen
import com.goodser.app.ui.scan.RecognitionReviewScreen
import com.goodser.app.ui.scan.ScanScreen
import com.goodser.app.ui.settings.*
import com.goodser.app.ui.taxonomy.*
import com.goodser.app.ui.theme.Primary
import com.goodser.app.ui.theme.PrimaryLight
import com.goodser.app.ui.theme.TextSecondary
import com.goodser.app.util.TokenManager
import kotlinx.coroutines.launch

@Composable
fun GoodserNavGraph() {
    val context = LocalContext.current
    val tokenManager = remember { TokenManager(context) }
    val navController = rememberNavController()
    val appViewModel: AppViewModel = viewModel()
    val appState by appViewModel.state.collectAsState()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    var startDest by remember { mutableStateOf<String?>(null) }
    var sessionExpired by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        RetrofitClient.init(tokenManager)
        val loggedIn = tokenManager.getAccessToken() != null
        val remembered = tokenManager.getRememberMe()
        startDest = if (loggedIn && remembered) Screen.Inventory.route else Screen.Login.route
        // 启动时按服务器列表顺序检查，第一个可用的成为当前服务器
        RetrofitClient.checkServers(force = true)
        if (loggedIn) {
            appViewModel.loadInventories()
        }
    }

    val showBottomBar = currentRoute != null && bottomNavItems.any { it.screen.route == currentRoute }

    val ready = startDest != null

    if (!ready) return

    LaunchedEffect(Unit) {
        SessionEvents.expired.collect { message ->
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
            sessionExpired = true
            val route = navController.currentDestination?.route
            if (route == Screen.Login.route || route == Screen.Register.route) {
                return@collect
            }
            // 保留当前页面在返回栈中，登录成功后直接回到该页面
            navController.navigate(Screen.Login.route) {
                launchSingleTop = true
            }
        }
    }

    // 登录失效后停留在登录页，按返回直接退出应用，避免回到未授权的页面
    BackHandler(enabled = sessionExpired && currentRoute == Screen.Login.route) {
        (context as? android.app.Activity)?.moveTaskToBack(true)
    }

    fun finishAuthentication() {
        appViewModel.loadInventories()
        SyncEventBus.notifyRefresh()
        val previousRoute = navController.previousBackStackEntry?.destination?.route
        val canReturnToPrevious = sessionExpired &&
            previousRoute != null &&
            previousRoute != Screen.Login.route &&
            previousRoute != Screen.Register.route
        sessionExpired = false
        if (canReturnToPrevious) {
            navController.popBackStack()
        } else {
            navController.navigate(Screen.Inventory.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomNavItems.forEach { item ->
                        NavigationBarItem(
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == item.screen.route) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label
                                )
                            },
                            label = { Text(item.label) },
                            selected = currentRoute == item.screen.route,
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Primary,
                                selectedTextColor = Primary,
                                indicatorColor = PrimaryLight,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary
                            ),
                            onClick = {
                                navController.navigate(item.screen.route) {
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
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDest!!,
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            composable(Screen.Login.route) {
                LoginScreen(
                    onLoginSuccess = { finishAuthentication() },
                    onNavigateToRegister = {
                        navController.navigate(Screen.Register.route)
                    }
                )
            }
            composable(Screen.Register.route) {
                RegisterScreen(
                    onRegisterSuccess = { finishAuthentication() },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Inventory.route) {
                InventoryListScreen(
                    appViewModel = appViewModel,
                    onProductClick = { productId ->
                        navController.navigate(Screen.ProductDetail.createRoute(productId))
                    },
                    onScan = { navController.navigate(Screen.Scan.route) },
                    onExport = { navController.navigate(Screen.Export.route) },
                    onSeries = { navController.navigate(Screen.Series.route) },
                    onCatalogs = { navController.navigate(Screen.Catalogs.route) },
                    onCombos = { navController.navigate(Screen.Combos.route) },
                    onBundles = { navController.navigate(Screen.Bundles.route) }
                )
            }
            composable(Screen.Scan.route) {
                ScanScreen(
                    inventoryId = appState.currentInventory?.id ?: "",
                    inventoryName = appState.currentInventory?.name ?: "",
                    onBack = { navController.popBackStack() },
                    onProductClick = { productId ->
                        navController.navigate(Screen.ProductDetail.createRoute(productId))
                    },
                    onReview = { jobId ->
                        navController.navigate(Screen.RecognitionReview.createRoute(jobId))
                    }
                )
            }
            composable(
                Screen.RecognitionReview.route,
                arguments = listOf(navArgument("jobId") { type = NavType.StringType })
            ) {
                val jobId = it.arguments?.getString("jobId") ?: ""
                RecognitionReviewScreen(
                    jobId = jobId,
                    onBack = { navController.popBackStack() },
                    onProductClick = { productId ->
                        navController.navigate(Screen.ProductDetail.createRoute(productId))
                    }
                )
            }
            composable(Screen.Export.route) {
                ExportScreen(
                    inventoryId = appState.currentInventory?.id ?: "",
                    inventoryName = appState.currentInventory?.name ?: "",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Series.route) {
                SeriesScreen(
                    inventoryId = appState.currentInventory?.id ?: "",
                    inventoryName = appState.currentInventory?.name ?: "",
                    onBack = { navController.popBackStack() },
                    onOpenSeries = { series ->
                        navController.navigate(
                            Screen.SeriesDetail.createRoute(series.seriesId, series.seriesName)
                        )
                    }
                )
            }
            composable(
                Screen.SeriesDetail.route,
                arguments = listOf(
                    navArgument("seriesId") { type = NavType.StringType },
                    navArgument("name") { type = NavType.StringType; defaultValue = "" }
                )
            ) {
                SeriesDetailScreen(
                    inventoryId = appState.currentInventory?.id ?: "",
                    seriesId = it.arguments?.getString("seriesId") ?: "",
                    seriesName = it.arguments?.getString("name") ?: "",
                    onBack = { navController.popBackStack() },
                    onProductClick = { productId ->
                        navController.navigate(Screen.ProductDetail.createRoute(productId))
                    }
                )
            }
            composable(Screen.Catalogs.route) {
                CatalogScreen(
                    inventoryId = appState.currentInventory?.id ?: "",
                    inventoryName = appState.currentInventory?.name ?: "",
                    onBack = { navController.popBackStack() },
                    onOpenCatalog = { catalog ->
                        navController.navigate(
                            Screen.CatalogDetail.createRoute(catalog.id, catalog.title)
                        )
                    }
                )
            }
            composable(
                Screen.CatalogDetail.route,
                arguments = listOf(
                    navArgument("catalogId") { type = NavType.StringType },
                    navArgument("name") { type = NavType.StringType; defaultValue = "" }
                )
            ) {
                CatalogDetailScreen(
                    catalogId = it.arguments?.getString("catalogId") ?: "",
                    catalogName = it.arguments?.getString("name") ?: "",
                    onBack = { navController.popBackStack() },
                    onProductClick = { productId ->
                        navController.navigate(Screen.ProductDetail.createRoute(productId))
                    }
                )
            }
            composable(Screen.Combos.route) {
                CombosScreen(
                    inventoryId = appState.currentInventory?.id ?: "",
                    inventoryName = appState.currentInventory?.name ?: "",
                    onBack = { navController.popBackStack() },
                    onOpenCombo = { comboId ->
                        navController.navigate(Screen.ComboEdit.createRoute(comboId))
                    },
                    onCreateCombo = {
                        navController.navigate(Screen.ComboEdit.createRoute(null))
                    }
                )
            }
            composable(
                Screen.ComboEdit.route,
                arguments = listOf(navArgument("comboId") { type = NavType.StringType })
            ) {
                val rawId = it.arguments?.getString("comboId") ?: Screen.ComboEdit.NEW_FLAG
                ComboEditScreen(
                    comboId = if (rawId == Screen.ComboEdit.NEW_FLAG) null else rawId,
                    inventoryId = appState.currentInventory?.id ?: "",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Bundles.route) {
                BundlesScreen(
                    inventoryId = appState.currentInventory?.id ?: "",
                    inventoryName = appState.currentInventory?.name ?: "",
                    onBack = { navController.popBackStack() },
                    onOpenBundle = { bundleId ->
                        navController.navigate(Screen.BundleEdit.createRoute(bundleId))
                    },
                    onCreateBundle = {
                        navController.navigate(Screen.BundleEdit.createRoute(null))
                    },
                    onOpenPools = {
                        navController.navigate(Screen.BundlePools.route)
                    }
                )
            }
            composable(Screen.BundlePools.route) {
                BundlePoolsScreen(
                    inventoryId = appState.currentInventory?.id ?: "",
                    inventoryName = appState.currentInventory?.name ?: "",
                    onBack = { navController.popBackStack() },
                    onOpenPool = { poolId ->
                        navController.navigate(Screen.BundlePoolEdit.createRoute(poolId))
                    },
                    onCreatePool = {
                        navController.navigate(Screen.BundlePoolEdit.createRoute(null))
                    }
                )
            }
            composable(
                Screen.BundlePoolEdit.route,
                arguments = listOf(navArgument("poolId") { type = NavType.StringType })
            ) {
                val rawId = it.arguments?.getString("poolId") ?: Screen.BundlePoolEdit.NEW_FLAG
                BundlePoolEditScreen(
                    poolId = if (rawId == Screen.BundlePoolEdit.NEW_FLAG) null else rawId,
                    inventoryId = appState.currentInventory?.id ?: "",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                Screen.BundleEdit.route,
                arguments = listOf(navArgument("bundleId") { type = NavType.StringType })
            ) {
                val rawId = it.arguments?.getString("bundleId") ?: Screen.BundleEdit.NEW_FLAG
                BundleEditScreen(
                    bundleId = if (rawId == Screen.BundleEdit.NEW_FLAG) null else rawId,
                    inventoryId = appState.currentInventory?.id ?: "",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Stats.route) {
                StatsScreen(
                    inventoryId = appState.currentInventory?.id ?: "",
                    inventoryName = appState.currentInventory?.name ?: "",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Maintenance.route) {
                MaintenanceScreen(
                    inventoryId = appState.currentInventory?.id ?: "",
                    inventoryName = appState.currentInventory?.name ?: "",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Returns.route) {
                ReturnsScreen(
                    inventoryId = appState.currentInventory?.id ?: "",
                    inventoryName = appState.currentInventory?.name ?: "",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                Screen.ProductDetail.route,
                arguments = listOf(navArgument("productId") { type = NavType.StringType })
            ) {
                val productId = it.arguments?.getString("productId") ?: ""
                ProductDetailScreen(
                    productId = productId,
                    currentInventoryId = appState.currentInventory?.id ?: "",
                    onBack = { navController.popBackStack() },
                    onEdit = { id ->
                        navController.navigate(Screen.ProductEdit.createRoute(id))
                    }
                )
            }
            composable(
                Screen.ProductEdit.route,
                arguments = listOf(navArgument("productId") { type = NavType.StringType })
            ) {
                val rawId = it.arguments?.getString("productId") ?: Screen.ProductEdit.NEW_FLAG
                val productId = if (rawId == Screen.ProductEdit.NEW_FLAG) null else rawId
                ProductEditScreen(
                    productId = productId,
                    currentInventoryId = appState.currentInventory?.id ?: "",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Outbound.route) {
                OutboundListScreen(
                    currentInventoryId = appState.currentInventory?.id ?: "",
                    onOrderClick = { orderId ->
                        navController.navigate(Screen.OutboundDetail.createRoute(orderId))
                    },
                    onCreateOutbound = { navController.navigate(Screen.CreateOutbound.route) },
                    onCreateReserve = { navController.navigate(Screen.CreateReserve.route) },
                    onReturns = { navController.navigate(Screen.Returns.route) }
                )
            }
            composable(
                Screen.OutboundDetail.route,
                arguments = listOf(navArgument("orderId") { type = NavType.StringType })
            ) {
                val orderId = it.arguments?.getString("orderId") ?: ""
                OutboundDetailScreen(
                    orderId = orderId,
                    onBack = { navController.popBackStack() },
                    inventoryId = appState.currentInventory?.id ?: "",
                    onProductClick = { productId ->
                        navController.navigate(Screen.ProductDetail.createRoute(productId))
                    }
                )
            }
            composable(Screen.CreateOutbound.route) {
                CreateOutboundScreen(
                    currentInventoryId = appState.currentInventory?.id ?: "",
                    currentInventoryName = appState.currentInventory?.name ?: "",
                    onBack = { navController.popBackStack() },
                    onBundleOutbound = { navController.navigate(Screen.OutboundBundle.route) },
                    onComboOutbound = { navController.navigate(Screen.OutboundCombo.route) }
                )
            }
            composable(Screen.OutboundBundle.route) {
                BundleOutboundScreen(
                    inventoryId = appState.currentInventory?.id ?: "",
                    inventoryName = appState.currentInventory?.name ?: "",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.OutboundCombo.route) {
                ComboOutboundScreen(
                    inventoryId = appState.currentInventory?.id ?: "",
                    inventoryName = appState.currentInventory?.name ?: "",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.CreateReserve.route) {
                CreateReserveScreen(
                    currentInventoryId = appState.currentInventory?.id ?: "",
                    currentInventoryName = appState.currentInventory?.name ?: "",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Inbound.route) {
                InboundHomeScreen(
                    currentInventoryId = appState.currentInventory?.id ?: "",
                    onSingle = { navController.navigate(Screen.InboundSingle.route) },
                    onBatch = { navController.navigate(Screen.InboundBatch.route) },
                    onSearch = { navController.navigate(Screen.InboundSearch.route) },
                    onRecognize = { navController.navigate(Screen.Scan.route) },
                    onViewLogs = { navController.navigate(Screen.InboundLogs.route) },
                    onLogClick = { logId -> navController.navigate(Screen.InboundLogDetail.createRoute(logId)) }
                )
            }
            composable(Screen.InboundLogs.route) {
                InboundLogsScreen(
                    currentInventoryId = appState.currentInventory?.id ?: "",
                    onBack = { navController.popBackStack() },
                    onLogClick = { logId ->
                        navController.navigate(Screen.InboundLogDetail.createRoute(logId))
                    }
                )
            }
            composable(
                Screen.InboundLogDetail.route,
                arguments = listOf(navArgument("logId") { type = NavType.StringType })
            ) {
                val logId = it.arguments?.getString("logId") ?: ""
                InboundLogDetailScreen(
                    logId = logId,
                    currentInventoryId = appState.currentInventory?.id ?: "",
                    onBack = { navController.popBackStack() },
                    onProductClick = { productId ->
                        navController.navigate(Screen.ProductDetail.createRoute(productId))
                    }
                )
            }
            composable(Screen.InboundSingle.route) {
                InboundSingleScreen(
                    currentInventoryId = appState.currentInventory?.id ?: "",
                    currentInventoryName = appState.currentInventory?.name ?: "",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.InboundBatch.route) {
                InboundBatchScreen(
                    currentInventoryId = appState.currentInventory?.id ?: "",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.InboundSearch.route) {
                InboundSearchScreen(
                    currentInventoryId = appState.currentInventory?.id ?: "",
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Settings.route) {
                SettingsScreen(
                    onTags = { navController.navigate(Screen.Tags.route) },
                    onStatusCodes = { navController.navigate(Screen.StatusCodes.route) },
                    onServerConfig = { navController.navigate(Screen.ServerConfig.route) },
                    onStats = { navController.navigate(Screen.Stats.route) },
                    onReturns = { navController.navigate(Screen.Returns.route) },
                    onDictionaries = { navController.navigate(Screen.Dictionaries.route) },
                    onMaintenance = { navController.navigate(Screen.Maintenance.route) },
                    onLogout = {
                        sessionExpired = false
                        navController.navigate(Screen.Login.route) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }
            composable(Screen.Tags.route) {
                TagManagementScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.StatusCodes.route) {
                StatusCodeScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.Dictionaries.route) {
                DictionaryScreen(onBack = { navController.popBackStack() })
            }
            composable(Screen.ServerConfig.route) {
                ServerConfigScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
