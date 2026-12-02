package com.sayurku.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sayurku.app.SayurKuApplication
import com.sayurku.app.data.backup.BackupRestoreManager
import com.sayurku.app.data.repository.InventoryRepository
import com.sayurku.app.data.repository.OrderRepository
import com.sayurku.app.data.repository.SettingsRepository
import com.sayurku.app.domain.model.StoreSettingsBackup
import com.sayurku.app.ui.dashboard.DashboardScreen
import com.sayurku.app.ui.history.HistoryScreen
import com.sayurku.app.ui.inventory.InventoryScreen
import com.sayurku.app.ui.inventory.ItemFormScreen
import com.sayurku.app.ui.orders.OrderFormScreen
import com.sayurku.app.ui.orders.OrdersScreen
import com.sayurku.app.ui.receipts.ReceiptPreviewScreen
import com.sayurku.app.ui.settings.BackupRestoreScreen
import com.sayurku.app.ui.settings.SettingsScreen
import com.sayurku.app.ui.viewmodel.DashboardViewModel
import com.sayurku.app.ui.viewmodel.InventoryViewModel
import com.sayurku.app.ui.viewmodel.OrderViewModel
import com.sayurku.app.ui.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SayurMainShell(
    settingsRepository: SettingsRepository,
    navController: NavHostController = rememberNavController()
) {
    val context = LocalContext.current
    val app = context.applicationContext as SayurKuApplication

    val inventoryRepository = remember(app) { InventoryRepository(app.database) }
    val orderRepository = remember(app) { OrderRepository(app.database) }
    val backupRestoreManager = remember(app) { BackupRestoreManager(app, app.database) }

    val dashboardViewModel: DashboardViewModel = viewModel(
        factory = DashboardViewModel.factory(inventoryRepository, orderRepository)
    )
    val inventoryViewModel: InventoryViewModel = viewModel(
        factory = InventoryViewModel.factory(inventoryRepository)
    )
    val orderViewModel: OrderViewModel = viewModel(
        factory = OrderViewModel.factory(orderRepository, inventoryRepository)
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(settingsRepository)
    )

    val storeSettings by settingsViewModel.persistedSettings.collectAsState()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val topLevelRoutes = TopLevelDestination.entries.map { it.route.route }.toSet()
    val showBottomBar = currentDestination?.route in topLevelRoutes

    val currentTitle = when (currentDestination?.route) {
        SayurRoute.Dashboard.route -> storeSettings.storeName.ifBlank { "SayurKu" }
        SayurRoute.Inventory.route -> "Daftar Stok"
        SayurRoute.Orders.route -> "Pesanan Pelanggan"
        SayurRoute.History.route -> "Riwayat Transaksi"
        SayurRoute.Settings.route -> "Pengaturan Toko"
        else -> storeSettings.storeName.ifBlank { "SayurKu" }
    }

    val showFab = currentDestination?.route == SayurRoute.Inventory.route ||
        currentDestination?.route == SayurRoute.Orders.route

    Scaffold(
        topBar = {
            if (showBottomBar) {
                TopAppBar(
                    title = {
                        Text(
                            text = currentTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
            }
        },
        floatingActionButton = {
            if (showFab) {
                val isStockScreen = currentDestination?.route == SayurRoute.Inventory.route
                FloatingActionButton(
                    onClick = {
                        if (isStockScreen) {
                            navController.navigate(SayurRoute.ItemForm.createRoute())
                        } else {
                            orderViewModel.startNewOrder()
                            navController.navigate(SayurRoute.OrderForm.createRoute())
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(
                        imageVector = if (isStockScreen) Icons.Default.Add else Icons.Default.AddShoppingCart,
                        contentDescription = if (isStockScreen) "Tambah Barang" else "Buat Pesanan"
                    )
                }
            }
        },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevelDestination.entries.forEach { destination ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.route == destination.route.route
                        } == true

                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(destination.route.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                    contentDescription = destination.label
                                )
                            },
                            label = {
                                Text(
                                    text = destination.label,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        SayurNavHost(
            navController = navController,
            storeSettings = storeSettings,
            settingsRepository = settingsRepository,
            backupRestoreManager = backupRestoreManager,
            orderRepository = orderRepository,
            dashboardViewModel = dashboardViewModel,
            inventoryViewModel = inventoryViewModel,
            orderViewModel = orderViewModel,
            settingsViewModel = settingsViewModel,
            modifier = Modifier.padding(innerPadding)
        )
    }
}

@Composable
fun SayurNavHost(
    navController: NavHostController,
    storeSettings: StoreSettingsBackup,
    settingsRepository: SettingsRepository,
    backupRestoreManager: BackupRestoreManager,
    orderRepository: OrderRepository,
    dashboardViewModel: DashboardViewModel,
    inventoryViewModel: InventoryViewModel,
    orderViewModel: OrderViewModel,
    settingsViewModel: SettingsViewModel,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = SayurRoute.Dashboard.route,
        modifier = modifier
    ) {
        composable(SayurRoute.Dashboard.route) {
            DashboardScreen(
                viewModel = dashboardViewModel,
                onAddStockClick = { navController.navigate(SayurRoute.ItemForm.createRoute()) },
                onCreateOrderClick = {
                    orderViewModel.startNewOrder()
                    navController.navigate(SayurRoute.OrderForm.createRoute())
                },
                onOpenInventoryClick = { navController.navigate(SayurRoute.Inventory.route) },
                onOpenOrdersClick = { navController.navigate(SayurRoute.Orders.route) },
                onOpenHistoryClick = { navController.navigate(SayurRoute.History.route) },
                onOpenBackupClick = { navController.navigate(SayurRoute.BackupRestore.route) }
            )
        }
        composable(SayurRoute.Inventory.route) {
            InventoryScreen(
                viewModel = inventoryViewModel,
                onEditItem = { id -> navController.navigate(SayurRoute.ItemForm.createRoute(id)) }
            )
        }
        composable(SayurRoute.Orders.route) {
            OrdersScreen(
                viewModel = orderViewModel,
                onCreateOrder = {
                    orderViewModel.startNewOrder()
                    navController.navigate(SayurRoute.OrderForm.createRoute())
                },
                onOpenReceipt = { orderId ->
                    navController.navigate(SayurRoute.ReceiptPreview.createRoute(orderId))
                },
                onEditOrder = { orderId ->
                    orderViewModel.startEditOrder(orderId)
                    navController.navigate(SayurRoute.OrderForm.createRoute(orderId))
                }
            )
        }
        composable(SayurRoute.History.route) {
            HistoryScreen(
                orderViewModel = orderViewModel,
                orderRepository = orderRepository,
                storeProfile = storeSettings.toReceiptProfile(),
                onOpenReceipt = { orderId ->
                    navController.navigate(SayurRoute.ReceiptPreview.createRoute(orderId))
                },
                onEditOrder = { orderId ->
                    orderViewModel.startEditOrder(orderId)
                    navController.navigate(SayurRoute.OrderForm.createRoute(orderId))
                }
            )
        }
        composable(SayurRoute.Settings.route) {
            SettingsScreen(
                viewModel = settingsViewModel,
                onOpenBackupRestore = { navController.navigate(SayurRoute.BackupRestore.route) }
            )
        }
        composable(
            route = SayurRoute.ItemForm.route,
            arguments = listOf(
                navArgument("itemId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val itemId = backStackEntry.arguments?.getString("itemId")
            ItemFormScreen(
                itemId = itemId,
                viewModel = inventoryViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(
            route = SayurRoute.OrderForm.route,
            arguments = listOf(
                navArgument("orderId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) {
            OrderFormScreen(
                viewModel = orderViewModel,
                onNavigateBack = { navController.popBackStack() },
                onOrderSavedOpenReceipt = { savedOrderId ->
                    navController.navigate(SayurRoute.ReceiptPreview.createRoute(savedOrderId)) {
                        popUpTo(SayurRoute.Orders.route)
                    }
                },
                onOrderDeleted = { navController.popBackStack() }
            )
        }
        composable(
            route = SayurRoute.ReceiptPreview.route,
            arguments = listOf(navArgument("orderId") { type = NavType.StringType })
        ) { backStackEntry ->
            val orderId = backStackEntry.arguments?.getString("orderId").orEmpty()
            ReceiptPreviewScreen(
                orderId = orderId,
                orderRepository = orderRepository,
                storeProfile = storeSettings.toReceiptProfile(),
                paperSize = storeSettings.receiptPaperSize,
                imageQuality = storeSettings.receiptImageQuality,
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(SayurRoute.BackupRestore.route) {
            BackupRestoreScreen(
                backupRestoreManager = backupRestoreManager,
                settingsRepository = settingsRepository,
                currentStoreSettings = storeSettings,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}

private fun StoreSettingsBackup.toReceiptProfile() =
    com.sayurku.app.domain.model.StoreProfileSnapshot(
        storeName = storeName,
        tagline = tagline,
        address = address,
        whatsapp = whatsapp,
        logoUri = logoUri,
        thankYouMessage = thankYouMessage,
        dateFormatPattern = dateFormatPattern
    )
