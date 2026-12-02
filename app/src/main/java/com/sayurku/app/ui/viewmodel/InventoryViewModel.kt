package com.sayurku.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sayurku.app.data.entity.StockMovementEntity
import com.sayurku.app.data.entity.VegetableItemEntity
import com.sayurku.app.data.repository.InventoryRepository
import com.sayurku.app.domain.model.StockStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StockFilterOption(val label: String) {
    ALL("Semua Barang"),
    AVAILABLE("Tersedia"),
    LOW_STOCK("Stok Menipis"),
    OUT_OF_STOCK("Habis")
}

data class ItemFormUiState(
    val editingItemId: String? = null,
    val name: String = "",
    val category: String = "Sayuran Daun",
    val photoUri: String? = null,
    val initialStockText: String = "",
    val unit: String = "ikat",
    val customUnitText: String = "",
    val isCustomUnit: Boolean = false,
    val costPriceText: String = "",
    val unitPriceText: String = "",
    val bundlePriceText: String = "",
    val bundleSizeText: String = "1",
    /**
     * True once the shopkeeper edits the bundle price by hand. While false the
     * field is kept in sync with `unitPrice x bundleSize`.
     */
    val isBundlePriceManual: Boolean = false,
    val lowStockThresholdText: String = "10",
    val notes: String = "",
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val saveSuccess: Boolean = false
)

class InventoryViewModel(
    private val repository: InventoryRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(StockFilterOption.ALL)
    val selectedFilter: StateFlow<StockFilterOption> = _selectedFilter.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _formState = MutableStateFlow(ItemFormUiState())
    val formState: StateFlow<ItemFormUiState> = _formState.asStateFlow()

    val allItems: StateFlow<List<VegetableItemEntity>> = repository.observeAllItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredItems: StateFlow<List<VegetableItemEntity>> = combine(
        allItems,
        _searchQuery,
        _selectedFilter
    ) { items, query, filter ->
        val trimmed = query.trim().lowercase()
        items.filter { item ->
            val matchesQuery = trimmed.isEmpty() ||
                item.name.lowercase().contains(trimmed) ||
                item.category.lowercase().contains(trimmed)

            val status = item.stockStatus()
            val matchesFilter = when (filter) {
                StockFilterOption.ALL -> true
                StockFilterOption.AVAILABLE -> status == StockStatus.AVAILABLE
                StockFilterOption.LOW_STOCK -> status == StockStatus.LOW_STOCK
                StockFilterOption.OUT_OF_STOCK -> status == StockStatus.OUT_OF_STOCK
            }
            matchesQuery && matchesFilter
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allMovements: StateFlow<List<StockMovementEntity>> = repository.observeAllMovements()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            repository.seedDefaultVegetablesIfEmpty()
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateFilter(filter: StockFilterOption) {
        _selectedFilter.value = filter
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun prepareNewItemForm() {
        _formState.value = ItemFormUiState()
    }

    fun loadItemForEdit(itemId: String) {
        viewModelScope.launch {
            val item = repository.getItemById(itemId) ?: return@launch
            val standardUnits = listOf("kg", "g", "ikat", "buah", "bungkus", "paket", "karung", "pcs")
            val isCustom = item.unit.lowercase() !in standardUnits
            _formState.value = ItemFormUiState(
                editingItemId = item.id,
                name = item.name,
                category = item.category,
                photoUri = item.photoUri,
                initialStockText = item.initialStock.toString(),
                unit = if (isCustom) "custom" else item.unit.lowercase(),
                customUnitText = if (isCustom) item.unit else "",
                isCustomUnit = isCustom,
                costPriceText = item.costPrice?.toString().orEmpty(),
                unitPriceText = item.unitPrice.toString(),
                bundlePriceText = if (item.bundlePrice > 0L) item.bundlePrice.toString() else "",
                bundleSizeText = item.bundleSize.coerceAtLeast(1L).toString(),
                lowStockThresholdText = item.lowStockThreshold.toString(),
                notes = item.notes
            )
        }
    }

    /** Keeps the bundle price derived from unit price x bundle size. */
    private fun ItemFormUiState.withDerivedBundlePrice(): ItemFormUiState {
        if (isBundlePriceManual) return this
        val unit = unitPriceText.trim().toLongOrNull()
        val size = bundleSizeText.trim().toLongOrNull()
        if (unit == null || size == null || size < 2L) {
            // Nothing sensible to derive yet (a bundle of 1 is just the unit
            // price, so leave the field alone).
            return this
        }
        return copy(bundlePriceText = (unit * size).toString())
    }

    /**
     * Editing the unit price recomputes the bundle price automatically, so
     * entering only the unit price and the bundle size is enough.
     */
    fun updateUnitPrice(value: String) {
        _formState.update {
            it.copy(unitPriceText = value.filter(Char::isDigit)).withDerivedBundlePrice()
        }
    }

    /**
     * Editing the bundle size recomputes the bundle price. This is the hook that
     * fires when the "Isi Paket" field is filled in.
     */
    fun updateBundleSize(value: String) {
        _formState.update {
            it.copy(bundleSizeText = value.filter(Char::isDigit)).withDerivedBundlePrice()
        }
    }

    /** An explicit bundle price wins and stops the automatic recalculation. */
    fun updateBundlePrice(value: String) {
        _formState.update {
            it.copy(
                bundlePriceText = value.filter(Char::isDigit),
                isBundlePriceManual = value.isNotEmpty()
            )
        }
    }

    /** Restores automatic calculation (used by the "hitung otomatis" action). */
    fun resetBundlePriceToAuto() {
        _formState.update { it.copy(isBundlePriceManual = false).withDerivedBundlePrice() }
    }

    fun updateForm(transform: (ItemFormUiState) -> ItemFormUiState) {
        _formState.update { transform(it).copy(errorMessage = null) }
    }

    fun submitItemForm() {
        val current = _formState.value
        if (current.isSaving) return

        val resolvedUnit = if (current.isCustomUnit) {
            current.customUnitText.trim()
        } else {
            current.unit.trim()
        }

        val initialStock = current.initialStockText.trim().toLongOrNull()
        val unitPrice = current.unitPriceText.trim().toLongOrNull()
        val bundlePrice = current.bundlePriceText.trim().ifEmpty { "0" }.toLongOrNull()
        val bundleSize = current.bundleSizeText.trim().ifEmpty { "1" }.toLongOrNull()
        val costPrice = current.costPriceText.trim().takeIf { it.isNotEmpty() }?.toLongOrNull()
        val lowThreshold = current.lowStockThresholdText.trim().ifEmpty { "10" }.toLongOrNull()

        when {
            current.name.trim().isEmpty() -> {
                _formState.update { it.copy(errorMessage = "Nama barang wajib diisi.") }
                return
            }
            resolvedUnit.isEmpty() -> {
                _formState.update { it.copy(errorMessage = "Satuan barang wajib dipilih atau diisi.") }
                return
            }
            initialStock == null || initialStock < 0L -> {
                _formState.update { it.copy(errorMessage = "Stok awal harus angka 0 atau lebih.") }
                return
            }
            unitPrice == null || unitPrice < 0L -> {
                _formState.update { it.copy(errorMessage = "Harga satuan harus angka valid dan tidak negatif.") }
                return
            }
            bundlePrice == null || bundlePrice < 0L -> {
                _formState.update { it.copy(errorMessage = "Harga paket tidak boleh negatif.") }
                return
            }
            bundleSize == null || bundleSize < 1L -> {
                _formState.update { it.copy(errorMessage = "Isi paket minimal 1 satuan.") }
                return
            }
            lowThreshold == null || lowThreshold < 0L -> {
                _formState.update { it.copy(errorMessage = "Batas stok menipis tidak boleh negatif.") }
                return
            }
        }

        viewModelScope.launch {
            _formState.update { it.copy(isSaving = true, errorMessage = null) }
            val result = repository.saveItem(
                existingId = current.editingItemId,
                name = current.name,
                category = current.category,
                photoUri = current.photoUri,
                initialStockInput = initialStock,
                unit = resolvedUnit,
                costPrice = costPrice,
                unitPrice = unitPrice,
                bundlePrice = bundlePrice,
                bundleSize = bundleSize,
                lowStockThreshold = lowThreshold,
                notes = current.notes
            )
            result.fold(
                onSuccess = { saved ->
                    _formState.update { it.copy(isSaving = false, saveSuccess = true) }
                    _feedbackMessage.value = "Barang \"${saved.name}\" berhasil disimpan."
                },
                onFailure = { err ->
                    _formState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = err.message ?: "Gagal menyimpan barang."
                        )
                    }
                }
            )
        }
    }

    fun adjustStock(itemId: String, delta: Long, note: String) {
        viewModelScope.launch {
            repository.adjustStock(itemId, delta, note).fold(
                onSuccess = { updated ->
                    val action = if (delta > 0L) "ditambah ${delta}" else "dikurangi ${-delta}"
                    _feedbackMessage.value = "Stok ${updated.name} $action ${updated.unit}."
                },
                onFailure = { err ->
                    _feedbackMessage.value = err.message ?: "Gagal mengubah stok."
                }
            )
        }
    }

    fun deleteItem(item: VegetableItemEntity) {
        viewModelScope.launch {
            repository.deleteItem(item.id).fold(
                onSuccess = {
                    _feedbackMessage.value = "Barang \"${item.name}\" telah dihapus."
                },
                onFailure = { err ->
                    _feedbackMessage.value = err.message ?: "Gagal menghapus barang."
                }
            )
        }
    }

    companion object {
        fun factory(repository: InventoryRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return InventoryViewModel(repository) as T
                }
            }
    }
}
