package com.sayurku.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

sealed class SayurRoute(val route: String) {
    data object Dashboard : SayurRoute("dashboard")
    data object Inventory : SayurRoute("inventory")
    data object Orders : SayurRoute("orders")
    data object History : SayurRoute("history")
    data object Settings : SayurRoute("settings")

    data object ItemForm : SayurRoute("item_form?itemId={itemId}") {
        fun createRoute(itemId: String? = null): String =
            if (itemId != null) "item_form?itemId=$itemId" else "item_form"
    }

    data object OrderForm : SayurRoute("order_form?orderId={orderId}") {
        fun createRoute(orderId: String? = null): String =
            if (orderId != null) "order_form?orderId=$orderId" else "order_form"
    }

    data object ReceiptPreview : SayurRoute("receipt_preview/{orderId}") {
        fun createRoute(orderId: String): String = "receipt_preview/$orderId"
    }

    data object BackupRestore : SayurRoute("backup_restore")
}

enum class TopLevelDestination(
    val route: SayurRoute,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(
        route = SayurRoute.Dashboard,
        label = "Beranda",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    STOCK(
        route = SayurRoute.Inventory,
        label = "Stok",
        selectedIcon = Icons.Filled.Inventory2,
        unselectedIcon = Icons.Outlined.Inventory2
    ),
    ORDERS(
        route = SayurRoute.Orders,
        label = "Pesanan",
        selectedIcon = Icons.Filled.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong
    ),
    HISTORY(
        route = SayurRoute.History,
        label = "Riwayat",
        selectedIcon = Icons.Filled.Assessment,
        unselectedIcon = Icons.Outlined.Assessment
    ),
    SETTINGS(
        route = SayurRoute.Settings,
        label = "Pengaturan",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings
    )
}
