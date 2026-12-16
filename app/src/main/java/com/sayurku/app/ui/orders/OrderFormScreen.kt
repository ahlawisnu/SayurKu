package com.sayurku.app.ui.orders

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sayurku.app.data.entity.VegetableItemEntity
import com.sayurku.app.domain.model.DiscountType
import com.sayurku.app.domain.model.OrderStatus
import com.sayurku.app.domain.model.PaymentStatus
import com.sayurku.app.domain.model.PricingMode
import com.sayurku.app.domain.usecase.CalculatedOrderLine
import com.sayurku.app.ui.theme.SayurThemeExtras
import com.sayurku.app.ui.viewmodel.OrderViewModel
import com.sayurku.app.utils.CurrencyFormatter
import kotlinx.coroutines.launch

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class,
    ExperimentalFoundationApi::class
)
@Composable
fun OrderFormScreen(
    viewModel: OrderViewModel,
    onNavigateBack: () -> Unit,
    onOrderSavedOpenReceipt: (String) -> Unit,
    onOrderDeleted: () -> Unit = {}
) {
    val state by viewModel.formState.collectAsState()
    val summary by viewModel.calculationSummary.collectAsState()
    val pickerItems by viewModel.filteredPickerVegetables.collectAsState()

    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    var showItemPickerSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val feedback by viewModel.feedbackMessage.collectAsState()

    // Surface one-shot messages (a deleted order, skipped lines, ...).
    LaunchedEffect(feedback) {
        val message = feedback
        if (message != null) {
            viewModel.consumeFeedbackMessage()
            snackbarHostState.showSnackbar(message)
        }
    }

    // Leaving the editor after a successful delete is handled by the caller
    // through this state flag.
    LaunchedEffect(state.deletedOrderId) {
        if (state.deletedOrderId != null) {
            viewModel.consumeDeletedOrderId()
            onOrderDeleted()
        }
    }

    LaunchedEffect(state.savedOrderId) {
        val orderId = state.savedOrderId
        if (orderId != null) {
            viewModel.consumeSavedOrderId()
            onOrderSavedOpenReceipt(orderId)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (state.isEditing) "Edit Pesanan" else "Buat Pesanan Baru",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 4.dp,
                modifier = Modifier.imePadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Total Pembayaran",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CurrencyFormatter.formatRupiah(summary.totalAmount),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (summary.discountAmount > 0L) {
                            Text(
                                text = "Hemat ${CurrencyFormatter.formatRupiah(summary.discountAmount)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SayurThemeExtras.statusColors.info,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    state.errorMessage?.let { err ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onNavigateBack,
                            modifier = Modifier
                                .weight(0.38f)
                                .height(50.dp)
                        ) {
                            Text("Batal")
                        }
                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                viewModel.saveOrder()
                            },
                            enabled = !state.isSaving,
                            modifier = Modifier
                                .weight(0.62f)
                                .height(50.dp)
                        ) {
                            Text(if (state.isSaving) "Menyimpan..." else "Simpan Pesanan")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Data Pelanggan
            OutlinedTextField(
                value = state.customerName,
                onValueChange = viewModel::updateCustomerName,
                label = { Text("Nama Pelanggan (contoh: Budi)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = state.customerWhatsapp,
                onValueChange = viewModel::updateCustomerWhatsapp,
                label = { Text("Nomor WhatsApp (Opsional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth()
            )

            // Tombol Tambah Barang
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Daftar Barang Pesanan",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Button(onClick = { showItemPickerSheet = true }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("TAMBAH BARANG")
                }
            }

            if (summary.lines.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Belum ada barang dipilih. Tekan TAMBAH BARANG untuk menandai barang terlebih dahulu.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                summary.lines.forEach { line ->
                    OrderLineCard(
                        line = line,
                        onChangeQuantity = { newQty -> viewModel.updateDraftQuantity(line.draftId, newQty) },
                        onChangePricingMode = { mode -> viewModel.updateDraftPricingMode(line.draftId, mode) },
                        onChangeCustomPrice = { price -> viewModel.updateDraftCustomPrice(line.draftId, price) },
                        onRemove = { viewModel.removeDraftItem(line.draftId) }
                    )
                }
            }

            // Diskon Otomatis
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Diskon Pesanan",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DiscountType.entries.forEach { dtype ->
                            FilterChip(
                                selected = state.discountType == dtype,
                                onClick = { viewModel.updateDiscountType(dtype) },
                                label = { Text(dtype.label) }
                            )
                        }
                    }

                    if (state.discountType != DiscountType.NONE) {
                        val discBring = remember { BringIntoViewRequester() }
                        OutlinedTextField(
                            value = state.discountInputText,
                            onValueChange = viewModel::updateDiscountInputText,
                            label = {
                                Text(
                                    if (state.discountType == DiscountType.PERCENTAGE) "Persentase Diskon (%)"
                                    else "Nominal Diskon (Rp)"
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .bringIntoViewRequester(discBring)
                                .onFocusEvent { if (it.isFocused) coroutineScope.launch { discBring.bringIntoView() } }
                        )
                    }

                    HorizontalDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Subtotal Pesanan", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = CurrencyFormatter.formatRupiah(summary.subtotal),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Potongan Diskon", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "- ${CurrencyFormatter.formatRupiah(summary.discountAmount)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = SayurThemeExtras.statusColors.info
                        )
                    }
                }
            }

            // Status Pesanan & Pembayaran
            Text(
                text = "Status Pesanan & Pembayaran",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OrderStatus.entries.forEach { status ->
                    FilterChip(
                        selected = state.orderStatus == status,
                        onClick = { viewModel.updateOrderStatus(status) },
                        label = { Text(status.label) }
                    )
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentStatus.entries.forEach { pStatus ->
                    FilterChip(
                        selected = state.paymentStatus == pStatus,
                        onClick = { viewModel.updatePaymentStatus(pStatus) },
                        label = { Text(pStatus.label) }
                    )
                }
            }

            if (state.paymentStatus == PaymentStatus.PARTIALLY_PAID) {
                OutlinedTextField(
                    value = state.paidAmountText,
                    onValueChange = viewModel::updatePaidAmountText,
                    label = { Text("Jumlah Sudah Dibayar (Rp)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val notesBring = remember { BringIntoViewRequester() }
            OutlinedTextField(
                value = state.notes,
                onValueChange = viewModel::updateNotes,
                label = { Text("Catatan Pesanan (Opsional)") },
                minLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(notesBring)
                    .onFocusEvent { if (it.isFocused) coroutineScope.launch { notesBring.bringIntoView() } }
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showItemPickerSheet) {
        VegetablePickerSheet(
            items = pickerItems,
            searchQuery = state.pickerSearchQuery,
            onSearchChange = viewModel::updatePickerSearch,
            onAddSelected = { vegetables ->
                vegetables.forEach(viewModel::addVegetableToOrder)
                showItemPickerSheet = false
            },
            onDismiss = { showItemPickerSheet = false }
        )
    }

    if (state.showStockExceedConfirmation) {
        AlertDialog(
            onDismissRequest = viewModel::dismissStockExceedDialog,
            title = { Text("Stok Tidak Mencukupi") },
            text = {
                Text("Jumlah pesanan melebihi stok tersedia pada beberapa barang. Tetap lanjutkan menyimpan pesanan?")
            },
            confirmButton = {
                Button(onClick = viewModel::confirmSaveOrderExceedingStock) {
                    Text("Tetap Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissStockExceedDialog) {
                    Text("Periksa Kembali")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderLineCard(
    line: CalculatedOrderLine,
    onChangeQuantity: (Long) -> Unit,
    onChangePricingMode: (PricingMode) -> Unit,
    onChangeCustomPrice: (Long) -> Unit,
    onRemove: () -> Unit
) {
    val statusColors = SayurThemeExtras.statusColors
    var customPriceText by remember(line.draftId, line.appliedPrice) {
        mutableStateOf(line.appliedPrice.toString())
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = line.itemName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Stok tersedia: ${line.availableStock} ${line.unit}  •  Terpakai: ${line.baseUnitQuantity} ${line.unit}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (line.exceedsAvailableStock) statusColors.danger else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Hapus item",
                        tint = statusColors.danger
                    )
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PricingMode.entries.forEach { mode ->
                    val label = if (mode == PricingMode.BUNDLE && line.bundleSize > 1L) {
                        "Paket (${line.bundleSize} ${line.unit})"
                    } else {
                        mode.label
                    }
                    FilterChip(
                        selected = line.pricingMode == mode,
                        onClick = { onChangePricingMode(mode) },
                        label = { Text(label) }
                    )
                }
            }

            if (line.pricingMode == PricingMode.CUSTOM) {
                OutlinedTextField(
                    value = customPriceText,
                    onValueChange = { raw ->
                        val digits = raw.filter(Char::isDigit)
                        customPriceText = digits
                        onChangeCustomPrice(digits.toLongOrNull() ?: 0L)
                    },
                    label = { Text("Harga Khusus (Rp)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = { onChangeQuantity((line.quantity - 1L).coerceAtLeast(1L)) }) {
                        Icon(Icons.Default.Remove, contentDescription = "Kurangi jumlah")
                    }
                    Text(
                        text = "${line.quantity} ${if (line.pricingMode == PricingMode.BUNDLE) "paket" else line.unit}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { onChangeQuantity(line.quantity + 1L) }) {
                        Icon(Icons.Default.Add, contentDescription = "Tambah jumlah")
                    }
                }

                Text(
                    text = CurrencyFormatter.formatRupiah(line.subtotal),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VegetablePickerSheet(
    items: List<VegetableItemEntity>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onAddSelected: (List<VegetableItemEntity>) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedIds by remember { mutableStateOf(setOf<String>()) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tandai Barang",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (selectedIds.isNotEmpty()) {
                    TextButton(onClick = { selectedIds = emptySet() }) {
                        Text("Hapus Tanda")
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { query ->
                    selectedIds = emptySet()
                    onSearchChange(query)
                },
                placeholder = { Text("Cari nama barang...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items, key = { it.id }) { veg ->
                    val selected = veg.id in selectedIds
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedIds = if (selected) {
                                    selectedIds - veg.id
                                } else {
                                    selectedIds + veg.id
                                }
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = selected,
                                onCheckedChange = { checked ->
                                    selectedIds = if (checked) {
                                        selectedIds + veg.id
                                    } else {
                                        selectedIds - veg.id
                                    }
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = veg.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Stok: ${veg.availableStock} ${veg.unit}  •  Satuan: ${CurrencyFormatter.formatRupiah(veg.unitPrice)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (veg.bundlePrice > 0L && veg.bundleSize > 1L) {
                                    Text(
                                        text = "Paket: ${CurrencyFormatter.formatRupiah(veg.bundlePrice)} / ${veg.bundleSize} ${veg.unit}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val selectedItems = items.filter { it.id in selectedIds }
                    if (selectedItems.isNotEmpty()) onAddSelected(selectedItems)
                },
                enabled = selectedIds.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    if (selectedIds.isEmpty()) "Tandai Barang Terlebih Dahulu"
                    else "Tambahkan ${selectedIds.size} Barang"
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
