package com.sayurku.app.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sayurku.app.data.dao.OrderWithItems
import com.sayurku.app.data.repository.OrderRepository
import com.sayurku.app.domain.model.OrderStatus
import com.sayurku.app.domain.model.PaymentStatus
import com.sayurku.app.domain.model.ReceiptData
import com.sayurku.app.domain.model.ReceiptImageFormat
import com.sayurku.app.domain.model.StoreProfileSnapshot
import com.sayurku.app.ui.theme.SayurThemeExtras
import com.sayurku.app.ui.viewmodel.OrderViewModel
import com.sayurku.app.utils.CurrencyFormatter
import com.sayurku.app.utils.ReceiptImageGenerator
import com.sayurku.app.utils.ReceiptShareManager
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class DateFilterOption(val label: String) {
    ALL("Semua Tanggal"),
    TODAY("Hari Ini"),
    LAST_7_DAYS("7 Hari Terakhir")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    orderViewModel: OrderViewModel,
    orderRepository: OrderRepository,
    storeProfile: StoreProfileSnapshot = StoreProfileSnapshot(),
    onOpenReceipt: (String) -> Unit,
    onEditOrder: (String) -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val allOrders by orderViewModel.ordersWithItems.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var dateFilter by remember { mutableStateOf(DateFilterOption.ALL) }
    var statusFilter by remember { mutableStateOf<OrderStatus?>(null) }

    var detailTarget by remember { mutableStateOf<OrderWithItems?>(null) }
    var cancelTarget by remember { mutableStateOf<OrderWithItems?>(null) }
    var deleteTarget by remember { mutableStateOf<OrderWithItems?>(null) }
    var paymentTarget by remember { mutableStateOf<OrderWithItems?>(null) }

    val imageGenerator = remember(context) { ReceiptImageGenerator(context) }
    val shareManager = remember(context) { ReceiptShareManager(context) }
    val dateFormatter = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("id", "ID")) }

    val filteredOrders = remember(allOrders, searchQuery, dateFilter, statusFilter) {
        val q = searchQuery.trim().lowercase()
        val now = System.currentTimeMillis()
        val startToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val sevenDaysAgo = now - 7L * 24L * 60L * 60L * 1000L

        allOrders.filter { owi ->
            val order = owi.order
            val matchesQuery = q.isEmpty() ||
                order.orderNumber.lowercase().contains(q) ||
                order.customerName.lowercase().contains(q)

            val matchesDate = when (dateFilter) {
                DateFilterOption.ALL -> true
                DateFilterOption.TODAY -> order.orderDateMillis >= startToday
                DateFilterOption.LAST_7_DAYS -> order.orderDateMillis >= sevenDaysAgo
            }

            val matchesStatus = statusFilter == null || order.orderStatus == statusFilter
            matchesQuery && matchesDate && matchesStatus
        }
    }

    suspend fun shareOrPrintOrder(owi: OrderWithItems, isPrint: Boolean) {
        val data = ReceiptData.fromOrderWithItems(
            orderWithItems = owi,
            storeProfile = storeProfile,
            formatter = CurrencyFormatter::formatRupiah,
            dateFormatter = { millis: Long -> dateFormatter.format(Date(millis)) }
        )
        val bitmap = imageGenerator.generateBitmap(
            receipt = data,
            formatRupiah = CurrencyFormatter::formatRupiah
        )
        if (isPrint) {
            shareManager.printReceiptBitmap(bitmap, "Struk_${data.orderNumber}").getOrThrow()
        } else {
            val file = imageGenerator.saveReceiptImage(
                receipt = data,
                format = ReceiptImageFormat.PNG,
                formatRupiah = CurrencyFormatter::formatRupiah
            ).getOrThrow()
            shareManager.shareImageGeneral(file, ReceiptImageFormat.PNG.mimeType, "Struk ${data.orderNumber}").getOrThrow()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari nomor INV atau nama pelanggan...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Hapus pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            // Filter Tanggal
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(DateFilterOption.entries) { opt ->
                    FilterChip(
                        selected = dateFilter == opt,
                        onClick = { dateFilter = opt },
                        label = { Text(opt.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Filter Status Pesanan
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("Semua Status") }
                    )
                }
                items(OrderStatus.entries) { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = if (statusFilter == st) null else st },
                        label = { Text(st.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (filteredOrders.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tidak ada transaksi yang sesuai filter.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredOrders, key = { it.order.id }) { owi ->
                        HistoryTransactionCard(
                            owi = owi,
                            dateText = dateFormatter.format(Date(owi.order.orderDateMillis)),
                            onDetail = { detailTarget = owi },
                            onReceipt = { onOpenReceipt(owi.order.id) },
                            onShareAgain = {
                                scope.launch {
                                    runCatching { shareOrPrintOrder(owi, isPrint = false) }
                                        .onFailure { snackbarHostState.showSnackbar(it.message ?: "Gagal bagikan ulang.") }
                                }
                            },
                            onPrintAgain = {
                                scope.launch {
                                    runCatching { shareOrPrintOrder(owi, isPrint = true) }
                                        .onFailure { snackbarHostState.showSnackbar(it.message ?: "Gagal cetak ulang.") }
                                }
                            },
                            onUpdatePayment = { paymentTarget = owi },
                            onCancelOrder = { cancelTarget = owi },
                            onEdit = { onEditOrder(owi.order.id) },
                            onDelete = { deleteTarget = owi }
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    detailTarget?.let { owi ->
        ModalBottomSheet(onDismissRequest = { detailTarget = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Detail Pesanan ${owi.order.orderNumber}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text("Pelanggan: ${owi.order.customerName}")
                Text("Status Pesanan: ${owi.order.orderStatus.label}")
                Text("Status Pembayaran: ${owi.order.paymentStatus.label}")
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                owi.items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${item.itemNameSnapshot} (${item.quantity} ${item.unit})")
                        Text(CurrencyFormatter.formatRupiah(item.subtotal), fontWeight = FontWeight.SemiBold)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Total Belanja: ${CurrencyFormatter.formatRupiah(owi.order.totalAmount)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    paymentTarget?.let { owi ->
        PaymentStatusDialog(
            owi = owi,
            onDismiss = { paymentTarget = null },
            onConfirm = { newOrderStatus, newPayStatus, paidVal ->
                scope.launch {
                    orderRepository.updateOrderStatusAndPayment(
                        orderId = owi.order.id,
                        newOrderStatus = newOrderStatus,
                        newPaymentStatus = newPayStatus,
                        newPaidAmountInput = paidVal
                    ).fold(
                        onSuccess = {
                            snackbarHostState.showSnackbar("Status pesanan & pembayaran diperbarui.")
                        },
                        onFailure = { err ->
                            snackbarHostState.showSnackbar(err.message ?: "Gagal memperbarui status.")
                        }
                    )
                    paymentTarget = null
                }
            }
        )
    }

    deleteTarget?.let { owi ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus dari Riwayat?") },
            text = {
                Text(
                    "Pesanan ${owi.order.orderNumber} akan dihapus permanen dari riwayat. " +
                        "Jika pesanan ini masih memegang stok, stok akan dikembalikan " +
                        "secara otomatis. Tindakan ini tidak dapat dibatalkan."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = owi.order.id
                        deleteTarget = null
                        orderViewModel.deleteOrder(id)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Ya, Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Batal")
                }
            }
        )
    }
    cancelTarget?.let { owi ->
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text("Batalkan Pesanan ${owi.order.orderNumber}?") },
            text = {
                Text("Stok yang sebelumnya dialokasikan untuk pesanan ini akan dikembalikan otomatis ke stok tersedia.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = owi.order.id
                        cancelTarget = null
                        scope.launch {
                            orderRepository.cancelOrder(id).fold(
                                onSuccess = {
                                    snackbarHostState.showSnackbar("Pesanan dibatalkan & stok dikembalikan.")
                                },
                                onFailure = { err ->
                                    snackbarHostState.showSnackbar(err.message ?: "Gagal membatalkan pesanan.")
                                }
                            )
                        }
                    }
                ) {
                    Text("Ya, Batalkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) {
                    Text("Kembali")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryTransactionCard(
    owi: OrderWithItems,
    dateText: String,
    onDetail: () -> Unit,
    onReceipt: () -> Unit,
    onShareAgain: () -> Unit,
    onPrintAgain: () -> Unit,
    onUpdatePayment: () -> Unit,
    onCancelOrder: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val order = owi.order
    val statusColors = SayurThemeExtras.statusColors
    val isCancelled = order.orderStatus == OrderStatus.CANCELLED

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = order.orderNumber,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isCancelled) statusColors.dangerContainer else MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = order.orderStatus.label,
                        color = if (isCancelled) statusColors.onDangerContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = "Pelanggan: ${order.customerName}  •  $dateText",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Bayar: ${order.paymentStatus.label}",
                    style = MaterialTheme.typography.labelLarge,
                    color = statusColors.info
                )
                Text(
                    text = CurrencyFormatter.formatRupiah(order.totalAmount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onDetail,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Detail", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = onReceipt,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("Struk", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = onShareAgain,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Bagikan Ulang", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = onPrintAgain,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Cetak Ulang", style = MaterialTheme.typography.labelMedium)
                }

                if (!isCancelled) {
                    OutlinedButton(
                        onClick = onUpdatePayment,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Status/Bayar", style = MaterialTheme.typography.labelMedium)
                    }

                    OutlinedButton(
                        onClick = onCancelOrder,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.Default.Cancel,
                            contentDescription = null,
                            tint = statusColors.danger,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Batalkan", style = MaterialTheme.typography.labelMedium, color = statusColors.danger)
                    }
                }

                // Editing works for every order, including cancelled ones -
                // that is how a mistakenly cancelled order gets corrected.
                OutlinedButton(
                    onClick = onEdit,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit", style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = onDelete,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = null,
                        tint = statusColors.danger,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Hapus", style = MaterialTheme.typography.labelMedium, color = statusColors.danger)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaymentStatusDialog(
    owi: OrderWithItems,
    onDismiss: () -> Unit,
    onConfirm: (OrderStatus, PaymentStatus, Long) -> Unit
) {
    var orderStatus by remember { mutableStateOf(owi.order.orderStatus) }
    var paymentStatus by remember { mutableStateOf(owi.order.paymentStatus) }
    var paidText by remember { mutableStateOf(owi.order.paidAmount.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Perbarui Status ${owi.order.orderNumber}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Total: ${CurrencyFormatter.formatRupiah(owi.order.totalAmount)}", fontWeight = FontWeight.Bold)
                Text("Status Pesanan:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OrderStatus.entries.filter { it != OrderStatus.CANCELLED }.forEach { st ->
                        FilterChip(
                            selected = orderStatus == st,
                            onClick = { orderStatus = st },
                            label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("Status Pembayaran:", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentStatus.entries.forEach { ps ->
                        FilterChip(
                            selected = paymentStatus == ps,
                            onClick = { paymentStatus = ps },
                            label = { Text(ps.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                if (paymentStatus == PaymentStatus.PARTIALLY_PAID) {
                    OutlinedTextField(
                        value = paidText,
                        onValueChange = { paidText = it.filter(Char::isDigit) },
                        label = { Text("Nominal Dibayar (Rp)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val paidVal = paidText.toLongOrNull() ?: 0L
                    onConfirm(orderStatus, paymentStatus, paidVal)
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
