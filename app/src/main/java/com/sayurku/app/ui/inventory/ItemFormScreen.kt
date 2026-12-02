package com.sayurku.app.ui.inventory

import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sayurku.app.domain.model.DefaultUnits
import com.sayurku.app.ui.viewmodel.InventoryViewModel
import kotlinx.coroutines.launch

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class,
    ExperimentalFoundationApi::class
)
@Composable
fun ItemFormScreen(
    itemId: String?,
    viewModel: InventoryViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.formState.collectAsState()
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()

    val stockFocusRequester = remember { FocusRequester() }
    val unitPriceFocusRequester = remember { FocusRequester() }
    val bundlePriceFocusRequester = remember { FocusRequester() }
    val bundleSizeFocusRequester = remember { FocusRequester() }
    val notesFocusRequester = remember { FocusRequester() }

    LaunchedEffect(itemId) {
        if (itemId != null) {
            viewModel.loadItemForEdit(itemId)
        } else {
            viewModel.prepareNewItemForm()
        }
    }

    LaunchedEffect(state.saveSuccess) {
        if (state.saveSuccess) {
            onNavigateBack()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (itemId == null) "Tambah Barang Sayur" else "Edit Barang Sayur",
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
                tonalElevation = 3.dp,
                modifier = Modifier.imePadding()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    state.errorMessage?.let { error ->
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            viewModel.submitItemForm()
                        },
                        enabled = !state.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = if (state.isSaving) "Menyimpan..." else "Simpan Barang",
                            style = MaterialTheme.typography.titleMedium
                        )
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
            val nameRequester = remember { BringIntoViewRequester() }
            OutlinedTextField(
                value = state.name,
                onValueChange = { v -> viewModel.updateForm { it.copy(name = v) } },
                label = { Text("Nama Barang * (contoh: Bayam)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { stockFocusRequester.requestFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(nameRequester)
                    .onFocusEvent { if (it.isFocused) coroutineScope.launch { nameRequester.bringIntoView() } }
            )

            OutlinedTextField(
                value = state.category,
                onValueChange = { v -> viewModel.updateForm { it.copy(category = v) } },
                label = { Text("Kategori (contoh: Sayuran Daun, Umbi)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Pilih Satuan Dasar *",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DefaultUnits.list.forEach { unitOption ->
                    FilterChip(
                        selected = !state.isCustomUnit && state.unit.equals(unitOption, ignoreCase = true),
                        onClick = {
                            viewModel.updateForm {
                                it.copy(isCustomUnit = false, unit = unitOption)
                            }
                        },
                        label = { Text(unitOption) }
                    )
                }
                FilterChip(
                    selected = state.isCustomUnit,
                    onClick = {
                        viewModel.updateForm { it.copy(isCustomUnit = true) }
                    },
                    label = { Text("Satuan Lainnya") }
                )
            }

            if (state.isCustomUnit) {
                OutlinedTextField(
                    value = state.customUnitText,
                    onValueChange = { v -> viewModel.updateForm { it.copy(customUnitText = v) } },
                    label = { Text("Tulis Satuan Sendiri (contoh: keranjang)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val stockBring = remember { BringIntoViewRequester() }
            OutlinedTextField(
                value = state.initialStockText,
                onValueChange = { v ->
                    viewModel.updateForm { it.copy(initialStockText = v.filter(Char::isDigit)) }
                },
                label = { Text("Stok Awal *") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(onNext = { unitPriceFocusRequester.requestFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(stockFocusRequester)
                    .bringIntoViewRequester(stockBring)
                    .onFocusEvent { if (it.isFocused) coroutineScope.launch { stockBring.bringIntoView() } }
            )

            val priceBring = remember { BringIntoViewRequester() }
            OutlinedTextField(
                value = state.unitPriceText,
                onValueChange = { v ->
                    viewModel.updateUnitPrice(v)
                },
                label = { Text("Harga Jual Satuan (Rp) *") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(onNext = { bundlePriceFocusRequester.requestFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(unitPriceFocusRequester)
                    .bringIntoViewRequester(priceBring)
                    .onFocusEvent { if (it.isFocused) coroutineScope.launch { priceBring.bringIntoView() } }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val bundleBring = remember { BringIntoViewRequester() }
                OutlinedTextField(
                    value = state.bundlePriceText,
                    onValueChange = { v ->
                        viewModel.updateBundlePrice(v)
                    },
                    label = { Text("Harga Paket (Rp)") },
                    placeholder = {
                        Text(
                            if (state.isBundlePriceManual) "manual"
                            else "otomatis"
                        )
                    },
                    supportingText = {
                        Text(
                            if (state.isBundlePriceManual) {
                                "Harga manual"
                            } else {
                                "Dihitung otomatis dari harga satuan x isi paket"
                            }
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onNext = { bundleSizeFocusRequester.requestFocus() }),
                    modifier = Modifier
                        .weight(1.3f)
                        .focusRequester(bundlePriceFocusRequester)
                        .bringIntoViewRequester(bundleBring)
                        .onFocusEvent { if (it.isFocused) coroutineScope.launch { bundleBring.bringIntoView() } }
                )

                OutlinedTextField(
                    value = state.bundleSizeText,
                    onValueChange = { v ->
                        viewModel.updateBundleSize(v)
                    },
                    label = { Text("Isi Paket") },
                    supportingText = {
                        Text(
                            if (state.isBundlePriceManual) "Harga paket diisi manual"
                            else "Harga paket mengikuti jumlah ini"
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onNext = { notesFocusRequester.requestFocus() }),
                    modifier = Modifier
                        .weight(0.7f)
                        .focusRequester(bundleSizeFocusRequester)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = state.costPriceText,
                    onValueChange = { v ->
                        viewModel.updateForm { it.copy(costPriceText = v.filter(Char::isDigit)) }
                    },
                    label = { Text("Harga Modal (Opsional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )

                OutlinedTextField(
                    value = state.lowStockThresholdText,
                    onValueChange = { v ->
                        viewModel.updateForm { it.copy(lowStockThresholdText = v.filter(Char::isDigit)) }
                    },
                    label = { Text("Batas Menipis") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }

            val notesBring = remember { BringIntoViewRequester() }
            OutlinedTextField(
                value = state.notes,
                onValueChange = { v -> viewModel.updateForm { it.copy(notes = v) } },
                label = { Text("Keterangan Tambahan (Opsional)") },
                minLines = 2,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(notesFocusRequester)
                    .bringIntoViewRequester(notesBring)
                    .onFocusEvent { if (it.isFocused) coroutineScope.launch { notesBring.bringIntoView() } }
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
